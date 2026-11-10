const {roleEndpoint, loginPath} = require("./support/live-routes.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"),
  path = require("node:path");
const { createHash } = require("node:crypto");
const { execFileSync } = require("node:child_process");
if (process.env.STAYNEST_E2E_WRITE !== "isolated")
  throw new Error("Isolated opt-in required");
const root = path.resolve(__dirname, "../..");
const run = fs
  .readFileSync(
    path.join(root, "target/sandbox-verification-current.txt"),
    "utf8",
  )
  .trim();
assert.equal(
  path.dirname(run).toLowerCase(),
  path.join(root, "target").toLowerCase(),
);
assert.match(path.basename(run), /^sandbox-live-[a-f0-9]+$/);
const manifest = JSON.parse(
  fs.readFileSync(path.join(run, "manifest.json"), "utf8"),
);
assert.equal(manifest.backendUrl, "http://127.0.0.1:18080");
assert.equal(manifest.frontendUrl, "http://127.0.0.1:13006");
assert.equal(manifest.mediaEndpoint, "http://127.0.0.1:18333");
assert.notEqual(manifest.dbPort, 3306);
const fixture = JSON.parse(
  fs.readFileSync(path.join(run, "fixture.json"), "utf8"),
);
const out = path.join(root, "frontend/test-results/media-native-live");
fs.mkdirSync(out, { recursive: true });
const filePath = path.join(
  root,
  "backend/src/main/resources/seed-media/lobby.webp",
);
const image = fs.readFileSync(filePath);
const hash = (bytes) => createHash("sha256").update(bytes).digest("hex");
function sql(query) {
  return execFileSync(
    "C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe",
    [
      "--no-defaults",
      "--protocol=TCP",
      "--host=127.0.0.1",
      `--port=${manifest.dbPort}`,
      "--user=root",
      "--batch",
      "--skip-column-names",
      "staynest_sandbox_verify",
      `--execute=${query}`,
    ],
    { encoding: "utf8" },
  ).trim();
}
async function request(
  endpoint,
  method = "GET",
  body = undefined,
  token = undefined,
) {
  return fetch(manifest.backendUrl + "/api/v1/" + roleEndpoint(endpoint, method, body, token), {
    method,
    signal: AbortSignal.timeout(20000),
    headers: {
      ...(body === undefined || body instanceof FormData
        ? {}
        : { "Content-Type": "application/json" }),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body:
      body === undefined || body instanceof FormData
        ? body
        : JSON.stringify(body),
  });
}
async function api(
  endpoint,
  method = "GET",
  body = undefined,
  token = undefined,
) {
  const r = await request(endpoint, method, body, token),
    j = await r.json();
  assert.ok(r.ok, `${method} ${endpoint}: ${r.status} ${j.message}`);
  return j.data;
}
const login = async (email, password = "Password123!") =>
  (await api("auth/login", "POST", { email, password })).accessToken;
(async () => {
  const checks = [],
    errors = [],
    stamp = Date.now();
  let report;
  fs.writeFileSync(
    path.join(out, "report.json"),
    JSON.stringify({ stage: "RUNNING" }),
  );
  const email = `media-${stamp}@example.test`,
    password = "MediaTest123!";
  const user = await api("auth/register", "POST", {
    email,
    password,
    fullName: "Khách kiểm tra ảnh",
  });
  const guest = await login(email, password),
    partner = await login("partner@staynest.vn");
  const propertyId = fixture.propertyId;
  const original = await api(
    `properties/mine/${propertyId}/experience`,
    "GET",
    undefined,
    partner,
  );
  let galleryTouched = false;
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const context = await browser.newContext({
    viewport: { width: 1440, height: 1000 },
    locale: "vi-VN",
  });
  const p = await context.newPage();
  p.on("pageerror", (e) => errors.push(e.message));
  async function signIn(email, password, next) {
    await p.goto(
      manifest.frontendUrl + loginPath(next) + "?next=" + encodeURIComponent(next),
    );
    await p.getByLabel("Email", { exact: true }).fill(email);
    await p.getByLabel("Mật khẩu", { exact: true }).fill(password);
    await p.getByRole("button", { name: "Đăng nhập", exact: true }).click();
    await p.waitForURL(manifest.frontendUrl + next);
  }
  async function verifyBytes(url, token = undefined) {
    const r = await fetch(manifest.backendUrl + url, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
      signal: AbortSignal.timeout(20000),
    });
    assert.equal(r.status, 200);
    assert.equal(r.headers.get("content-type"), "image/webp");
    assert.equal(hash(Buffer.from(await r.arrayBuffer())), hash(image));
    assert.equal(r.headers.get("x-content-type-options"), "nosniff");
  }
  try {
    await signIn(email, password, "/account");
    await p
      .getByLabel("Chọn ảnh đại diện", { exact: true })
      .setInputFiles(filePath);
    await p
      .getByRole("status")
      .filter({ hasText: "Đã cập nhật ảnh đại diện" })
      .waitFor();
    const me = await api("auth/me", "GET", undefined, guest);
    assert.match(me.avatarUrl, /^\/api\/v1\/media\/\d+$/);
    const avatarId = Number(me.avatarUrl.split("/").at(-1));
    await verifyBytes(me.avatarUrl);
    assert.equal(
      sql(`SELECT avatar_asset_id FROM users WHERE id=${Number(user.id)}`),
      String(avatarId),
    );
    assert.equal(
      sql(`SELECT byte_size FROM media_assets WHERE id=${avatarId}`),
      String(image.length),
    );
    await p.reload();
    await p.locator(".profile-avatar img").waitFor();
    await p.waitForFunction(() => {
      const i = document.querySelector<HTMLImageElement>(".profile-avatar img");
      return !!i?.complete && i.naturalWidth > 0;
    });
    await p.screenshot({
      path: path.join(out, "avatar-loaded.png"),
      fullPage: true,
    });
    checks.push(
      "Browser multipart avatar upload persists metadata/FK in real MySQL; S3 bytes SHA-256 match; reload image decodes",
    );
    const forbidden = await request(
      "users/me/avatar",
      "PATCH",
      { assetId: avatarId },
      partner,
    );
    assert.equal(forbidden.status, 404);
    checks.push(
      "Another account cannot attach an avatar asset it does not own",
    );
    const countBefore = Number(sql("SELECT COUNT(*) FROM media_assets"));
    const bad = new FormData();
    bad.append(
      "file",
      new Blob(["not an image"], { type: "image/webp" }),
      "fake.webp",
    );
    assert.equal(
      (await request("users/me/avatar", "POST", bad, guest)).status,
      400,
    );
    assert.equal(Number(sql("SELECT COUNT(*) FROM media_assets")), countBefore);
    checks.push(
      "Forged image rejected from actual bytes without creating metadata",
    );
    await p
      .getByRole("button", { name: "Bỏ ảnh đại diện", exact: true })
      .click();
    await p
      .getByRole("status")
      .filter({ hasText: "Đã bỏ ảnh đại diện" })
      .waitFor();
    assert.equal(
      (await api("auth/me", "GET", undefined, guest)).avatarUrl,
      null,
    );
    assert.equal(
      sql(
        `SELECT avatar_asset_id IS NULL FROM users WHERE id=${Number(user.id)}`,
      ),
      "1",
    );
    assert.equal((await request(`media/${avatarId}`)).status, 404);
    await verifyBytes(me.avatarUrl, guest);
    checks.push(
      "Clear avatar unlinks FK, anonymous read becomes404; owner can still read until orphan cleanup grace",
    );
    await context.clearCookies();
    await signIn(
      "partner@staynest.vn",
      "Password123!",
      `/partner/properties/${propertyId}`,
    );
    const form = p.locator(".catalog-editor");
    await form.waitFor();
    await form.locator('input[type="file"]').setInputFiles(filePath);
    await p
      .getByText("Đã tải ảnh. Bấm Lưu nội dung để đưa vào thư viện.", {
        exact: true,
      })
      .waitFor();
    const caption = `Ảnh nghiệm thu ${stamp}`;
    await form
      .locator(".editor-photos>div")
      .last()
      .locator("input")
      .fill(caption);
    galleryTouched = true;
    await form
      .getByRole("button", { name: "Lưu nội dung", exact: true })
      .click();
    await p
      .locator(".content-manager>p[role=status]")
      .filter({ hasText: "Đã lưu nội dung" })
      .waitFor();
    const saved = await api(`properties/${propertyId}/experience`);
    const photo = saved.photos.find((x) => x.caption === caption);
    assert.ok(photo);
    await verifyBytes(photo.url);
    assert.equal(
      sql(
        `SELECT COUNT(*) FROM property_images WHERE property_id=${Number(propertyId)} AND asset_id=${Number(photo.id)}`,
      ),
      "1",
    );
    await p.reload();
    await p
      .locator(".editor-photos>div")
      .filter({ has: p.locator(`input[value="${caption}"]`) })
      .waitFor();
    await p.screenshot({
      path: path.join(out, "partner-gallery.png"),
      fullPage: true,
    });
    checks.push(
      "Real Partner upload/save/reload gallery, MySQL relationship and public S3 binary read match",
    );
    assert.deepEqual(errors, []);
    report = {
      stage: "PASS",
      checks,
      avatarId,
      galleryAssetId: photo.id,
      byteSize: image.length,
      sha256: hash(image),
      pageErrors: errors,
      limitations: [
        "No claim for cloud persistence, load, or physical orphan cleanup scheduler; detached asset retained for grace period",
      ],
    };
  } catch (e) {
    fs.writeFileSync(path.join(out, "failure.txt"), String(e.stack));
    await p
      .screenshot({ path: path.join(out, "failure.png"), fullPage: true })
      .catch(() => {});
    throw e;
  } finally {
    await api("users/me/avatar", "DELETE", undefined, guest);
    if (galleryTouched)
      await api(
        `properties/${propertyId}/experience`,
        "PUT",
        {
          photos: original.photos.map((x) => ({
            assetId: x.id,
            caption: x.caption,
          })),
          amenities: original.amenities.map((x) => x.code),
        },
        partner,
      );
    await browser.close();
  }
  assert.equal(
    (
      await api(
        `properties/mine/${propertyId}/experience`,
        "GET",
        undefined,
        partner,
      )
    ).photos.length,
    original.photos.length,
  );
  fs.writeFileSync(
    path.join(out, "report.json"),
    JSON.stringify({ ...report, restoredGallery: true }, null, 2),
  );
  fs.rmSync(path.join(out, "failure.txt"), { force: true });
  fs.rmSync(path.join(out, "failure.png"), { force: true });
  console.log(JSON.stringify({ stage: "PASS", checks }, null, 2));
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
