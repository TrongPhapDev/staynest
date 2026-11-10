const {roleEndpoint, loginPath} = require("./support/live-routes.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"),
  path = require("node:path");
if (process.env.STAYNEST_E2E_WRITE !== "isolated")
  throw new Error("Isolated opt-in required");
const root = path.resolve(__dirname, "../.."),
  run = fs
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
const m = JSON.parse(fs.readFileSync(path.join(run, "manifest.json"), "utf8"));
assert.equal(m.backendUrl, "http://127.0.0.1:18080");
assert.equal(m.frontendUrl, "http://127.0.0.1:13006");
assert.notEqual(m.dbPort, 3306);
const out = path.join(root, "frontend/test-results/catalog-inventory-live");
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(
  path.join(out, "report.json"),
  JSON.stringify({ stage: "RUNNING" }),
);
async function req(
  endpoint,
  method = "GET",
  body = undefined,
  token = undefined,
) {
  return fetch(m.backendUrl + "/api/v1/" + roleEndpoint(endpoint, method, body, token), {
    method,
    signal: AbortSignal.timeout(20000),
    headers: {
      ...(body === undefined ? {} : { "Content-Type": "application/json" }),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
}
async function api(
  endpoint,
  method = "GET",
  body = undefined,
  token = undefined,
) {
  const r = await req(endpoint, method, body, token),
    j = await r.json();
  assert.ok(r.ok, `${method} ${endpoint}: ${r.status} ${j.message}`);
  return j.data;
}
const login = async (email, password = "Password123!") =>
  (await api("auth/login", "POST", { email, password })).accessToken;
const today = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Asia/Ho_Chi_Minh",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
}).format(new Date());
const day = (n) =>
  new Date(Date.parse(today) + n * 86400000).toISOString().slice(0, 10);
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true }),
    errors = [],
    checks = [],
    stamp = Date.now();
  const owner = await login("partner@staynest.vn"),
    admin = await login("admin@staynest.vn");
  const name = `Chỗ nghỉ nghiệm thu ${stamp}`,
    roomName = `Phòng đôi ${stamp}`,
    policyName = `Chính sách ${stamp}`,
    rateName = `Gói linh hoạt ${stamp}`;
  let property, room, rate, policy, bookingId, guest;
  async function session(email, password, next) {
    const c = await browser.newContext({
        viewport: { width: 1440, height: 1000 },
        locale: "vi-VN",
      }),
      p = await c.newPage();
    p.on("pageerror", (e) => errors.push(e.message));
    p.on("dialog", (d) => d.accept());
    await p.goto(m.frontendUrl + loginPath(next) + "?next=" + encodeURIComponent(next));
    await p.getByLabel("Email", { exact: true }).fill(email);
    await p.getByLabel("Mật khẩu", { exact: true }).fill(password);
    await p.getByRole("button", { name: "Đăng nhập", exact: true }).click();
    await p.waitForURL(m.frontendUrl + next);
    return { c, p };
  }
  const write = async (p, endpoint, method, click) => {
    const pending = p.waitForResponse(
      (r) =>
        r.url().endsWith("/api/v1/" + (endpoint.startsWith("admin/") || endpoint.startsWith("partner/") ? endpoint : (new URL(p.url()).pathname.startsWith("/admin") ? "admin/" : new URL(p.url()).pathname.startsWith("/partner") ? "partner/" : "guest/") + endpoint)) &&
        r.request().method() === method,
    );
    await click();
    const r = await pending,
      j = await r.json();
    assert.ok(r.ok(), `${endpoint}: ${r.status()} ${j.message}`);
    return j.data;
  };
  const save = (p) =>
    p.getByRole("button", { name: "Lưu thông tin", exact: true }).click();
  const search = () =>
    `properties/search?${new URLSearchParams({ city: "Đà Lạt", checkIn: day(1), checkOut: day(3), adults: "2", children: "0", rooms: "1", size: "50", sort: "totalPrice,asc" })}`;
  try {
    const { c: ac, p: ap } = await session(
      "admin@staynest.vn",
      "Password123!",
      "/admin/policies",
    );
    await ap.getByRole("button", { name: /Thêm/ }).click();
    await ap.getByLabel(/^Tên chính sách/).fill(policyName);
    await ap.getByLabel(/^Miễn phí trước nhận phòng/).fill("24");
    await ap.getByLabel(/^Mức phạt/).fill("50");
    policy = await write(ap, "admin/cancellation-policies", "POST", () => save(ap));
    const { c: pc, p: pp } = await session(
      "partner@staynest.vn",
      "Password123!",
      "/partner",
    );
    await pp
      .getByRole("button", { name: "+ Thêm chỗ nghỉ", exact: true })
      .click();
    await pp.getByLabel(/^Tên chỗ nghỉ/).fill(name);
    await pp.getByLabel(/^Thành phố/).fill("Đà Lạt");
    await pp.getByLabel(/^Địa chỉ/).fill("Địa chỉ kiểm thử trong DB cô lập");
    property = await write(pp, "partner/properties", "POST", () => save(pp));
    assert.equal(property.status, "PENDING");
    assert.equal((await req(`public/properties/${property.id}`)).status, 404);
    assert.equal(
      (
        await req(
          `admin/properties/${property.id}/approve`,
          "POST",
          undefined,
          owner,
        )
      ).status,
      403,
    );
    checks.push(
      "Admin creates policy; Partner creates pending property through UI; public and self-approval blocked",
    );
    await pp.goto(m.frontendUrl + `/partner/properties/${property.id}`);
    await pp
      .getByRole("button", { name: "+ Thêm loại phòng", exact: true })
      .click();
    await pp.getByLabel(/^Tên loại phòng/).fill(roomName);
    await pp.getByLabel(/^Giá cơ bản/).fill("100000");
    room = await write(pp, "room-types", "POST", () => save(pp));
    await pp.getByRole("button", { name: "Gói giá", exact: true }).click();
    await pp
      .getByRole("button", { name: "+ Thêm gói giá", exact: true })
      .click();
    await pp.getByLabel(/^Tên gói giá/).fill(rateName);
    await pp
      .locator('[name="cancellationPolicyId"] option')
      .filter({ hasText: policyName })
      .waitFor({ state: "attached" });
    await pp.getByLabel(/^Chính sách hủy/).selectOption(String(policy.id));
    await pp.getByLabel(/^Điều chỉnh so với giá cơ bản/).fill("10");
    rate = await write(pp, "rate-plans", "POST", () => save(pp));
    checks.push(
      "Partner UI creates room and active rate with chosen policy and10% modifier",
    );
    await pp
      .getByRole("row")
      .filter({ hasText: rateName })
      .getByRole("button", { name: "Sửa", exact: true })
      .click();
    await pp.getByLabel(/^Tên gói giá/).fill(rateName + " đã sửa");
    const editedRate = await write(pp, `rate-plans/${rate.id}`, "PATCH", () =>
      save(pp),
    );
    assert.equal(editedRate.name, rateName + " đã sửa");
    assert.equal(editedRate.cancellationPolicyId, policy.id);
    await pp.getByRole("button", { name: "Đóng", exact: true }).last().click();
    await pp
      .locator("article.surface-card")
      .filter({ has: pp.getByRole("heading", { name: roomName, exact: true }) })
      .getByRole("button", { name: "Chỉnh sửa", exact: true })
      .click();
    await pp.getByLabel(/^Mô tả/).fill("Phòng được chỉnh qua màn hình Partner");
    const editedRoom = await write(pp, `room-types/${room.id}`, "PATCH", () =>
      save(pp),
    );
    assert.equal(
      editedRoom.description,
      "Phòng được chỉnh qua màn hình Partner",
    );
    checks.push(
      "Partner UI edits rate preserving policy and updates room details",
    );
    const inventoryURL =
      m.frontendUrl +
      `/partner/inventory?propertyId=${property.id}&roomTypeId=${room.id}`;
    const inventory = () =>
      api(
        `availability/mine?roomTypeId=${room.id}&from=${day(1)}&to=${day(3)}`,
        "GET",
        undefined,
        owner,
      );
    await pp.goto(inventoryURL);
    for (const n of [1, 2]) {
      await pp.getByLabel(`Tổng phòng ${day(n)}`, { exact: true }).fill("2");
      await pp
        .getByLabel(`Giá thay thế ${day(n)}`, { exact: true })
        .fill(n === 1 ? "125000" : "150000");
    }
    await write(pp, "availability/bulk", "PUT", () =>
      pp
        .getByRole("button", { name: "Lưu 2 ngày đã chỉnh", exact: true })
        .click(),
    );
    assert.equal((await inventory()).length, 2);
    assert.equal(
      (await api(search())).content.some((x) => x.id === property.id),
      false,
    );
    checks.push(
      "Partner bulk inventory saved via UI; unpublished property stays out of Search",
    );
    await ap.goto(m.frontendUrl + "/admin/properties");
    const moderated = ap
      .locator("section.surface-card")
      .filter({ has: ap.getByRole("heading", { name, exact: true }) });
    await moderated
      .getByRole("button", { name: "Từ chối", exact: true })
      .click();
    await moderated
      .getByLabel(/^Lý do từ chối/)
      .fill("Kiểm thử vòng gửi lại hồ sơ");
    await write(ap, `admin/properties/${property.id}/reject`, "POST", () =>
      moderated
        .getByRole("button", { name: "Xác nhận từ chối", exact: true })
        .click(),
    );
    await pp.goto(m.frontendUrl + "/partner");
    const owned = pp
      .locator("article.surface-card")
      .filter({ has: pp.getByRole("heading", { name, exact: true }) });
    await write(pp, `partner/properties/${property.id}/submit`, "POST", () =>
      owned.getByRole("button", { name: "Gửi duyệt", exact: true }).click(),
    );
    await ap.reload();
    await write(ap, `admin/properties/${property.id}/approve`, "POST", () =>
      moderated
        .getByRole("button", { name: "Duyệt chỗ nghỉ", exact: true })
        .click(),
    );
    const match = (await api(search())).content.find(
      (x) => x.id === property.id,
    );
    assert.ok(match);
    assert.equal(Number(match.totalPrice), 302500);
    checks.push(
      "Real Admin reject → Partner resubmit → Admin approve; Search total302500 VND includes two day overrides and10% rate",
    );
    await pp.goto(m.frontendUrl + "/partner");
    await owned.getByRole("button", { name: "Chỉnh sửa", exact: true }).click();
    await pp.getByLabel(/^Địa chỉ/).fill("Địa chỉ đã sửa cần duyệt lại");
    const changedProperty = await write(
      pp,
      `partner/properties/${property.id}`,
      "PATCH",
      () => save(pp),
    );
    assert.equal(changedProperty.status, "PENDING");
    assert.equal(
      (await api(search())).content.some((x) => x.id === property.id),
      false,
    );
    await ap.reload();
    await write(ap, `admin/properties/${property.id}/approve`, "POST", () =>
      moderated
        .getByRole("button", { name: "Duyệt chỗ nghỉ", exact: true })
        .click(),
    );
    checks.push(
      "Editing published address returns property to PENDING and removes it from Search until Admin reapproves",
    );
    const email = `catalog-${stamp}@example.test`,
      password = "CatalogTest123!";
    await api("auth/register", "POST", {
      email,
      password,
      fullName: "Khách nghiệm thu catalog",
    });
    guest = await login(email, password);
    const { c: gc, p: gp } = await session(email, password, "/bookings");
    await gp.goto(
      m.frontendUrl +
        `/search?${new URLSearchParams({ city: "Đà Lạt", checkIn: day(1), checkOut: day(3), adults: "2", children: "0", rooms: "1" })}`,
    );
    const card = gp.locator(".property-card").filter({ hasText: name });
    await card.getByRole("link", { name: "Xem chỗ nghỉ & phòng", exact: true }).click();
    const toggle = gp.getByRole("button", { name: "Xem gói giá", exact: true });
    if (await toggle.isVisible()) await toggle.click();
    await gp
      .getByRole("button", { name: "Chọn gói này", exact: true })
      .waitFor();
    for (const width of [1440, 390]) {
      await gp.setViewportSize({ width, height: 1000 });
      const bounds = await gp
        .locator(".rate-option")
        .first()
        .evaluate((el) => {
          const box = el.getBoundingClientRect();
          return Array.from(
            el.querySelectorAll("strong,button.blue-button"),
          ).map((node) => {
            const r = node.getBoundingClientRect();
            return {
              left: r.left,
              right: r.right,
              boxLeft: box.left,
              boxRight: box.right,
            };
          });
        });
      assert.ok(
        bounds.every(
          (r) => r.left >= r.boxLeft - 1 && r.right <= r.boxRight + 1,
        ),
        `rate price/button clipped at ${width}px`,
      );
      await gp.screenshot({
        path: path.join(out, `room-rate-${width}.png`),
        fullPage: true,
      });
    }
    await gp.setViewportSize({ width: 1440, height: 1000 });
    await gp.getByRole("button", { name: "Chọn gói này", exact: true }).click();
    await gp.getByRole("link", { name: "Tiếp tục đặt phòng", exact: true }).click();
    await gp.getByLabel("Số điện thoại", { exact: true }).fill("0900000000");
    await gp
      .getByRole("button", { name: "Tạo đơn & xem tổng tiền", exact: true })
      .click();
    await gp.waitForURL(/\/bookings\/\d+$/);
    bookingId = Number(gp.url().split("/").at(-1));
    const booking = await api(`bookings/${bookingId}`, "GET", undefined, guest);
    assert.equal(Number(booking.totalPrice), 302500);
    assert.equal(booking.status, "PENDING");
    assert.ok(
      (await inventory()).every(
        (x) => x.reservedRooms === 1 && x.roomsAvailable === 1,
      ),
    );
    checks.push(
      "Guest UI Search→room/rate→checkout creates real pending booking and reserves both nights once",
    );
    await pp.goto(inventoryURL);
    const before = await inventory();
    await pp.getByLabel(`Tổng phòng ${day(1)}`, { exact: true }).fill("0");
    await pp.getByLabel(`Tổng phòng ${day(2)}`, { exact: true }).fill("3");
    assert.equal(
      await pp
        .getByLabel(`Tổng phòng ${day(1)}`, { exact: true })
        .evaluate((el: HTMLInputElement) => el.validity.rangeUnderflow),
      true,
    );
    const rejected = await req(
      "availability/bulk",
      "PUT",
      {
        roomTypeId: room.id,
        items: before.map((x, i) => ({
          stayDate: x.stayDate,
          totalRooms: i === 0 ? 0 : 3,
          priceOverride: x.priceOverride,
          expectedVersion: x.version,
        })),
      },
      owner,
    );
    assert.equal(rejected.status, 409);
    assert.deepEqual(await inventory(), before);
    await pp
      .getByRole("button", { name: "Tải lại & bỏ thay đổi cũ", exact: true })
      .click();
    await pp.getByLabel(`Tổng phòng ${day(1)}`, { exact: true }).fill("4");
    await pp.getByLabel(`Tổng phòng ${day(2)}`, { exact: true }).fill("4");
    await api(
      "availability",
      "POST",
      {
        roomTypeId: room.id,
        stayDate: day(1),
        totalRooms: 3,
        priceOverride: 125000,
        expectedVersion: before[0].version,
      },
      owner,
    );
    const raced = await inventory();
    const conflict = pp.waitForResponse(
      (r) =>
        r.url().endsWith("/availability/bulk") &&
        r.request().method() === "PUT",
    );
    await pp
      .getByRole("button", { name: "Lưu 2 ngày đã chỉnh", exact: true })
      .click();
    assert.equal((await conflict).status(), 409);
    assert.deepEqual(await inventory(), raced);
    await pp
      .getByRole("alert")
      .filter({ hasText: "Chưa lưu bất kỳ ngày nào" })
      .waitFor();
    await pp.screenshot({
      path: path.join(out, "inventory-conflict.png"),
      fullPage: true,
    });
    checks.push(
      "Capacity below reserved rejects entire batch; stale version from real concurrent API write also rolls back second night",
    );
    await pp
      .getByRole("button", { name: "Tải lại & bỏ thay đổi cũ", exact: true })
      .click();
    await pp.getByLabel(`Tổng phòng ${day(1)}`, { exact: true }).fill("2");
    await write(pp, "availability/bulk", "PUT", () =>
      pp
        .getByRole("button", { name: "Lưu 1 ngày đã chỉnh", exact: true })
        .click(),
    );
    await gp
      .getByRole("button", { name: "Yêu cầu hủy đơn", exact: true })
      .click();
    await gp
      .getByLabel("Lý do hủy", { exact: true })
      .fill("Kết thúc nghiệm thu catalog và tồn kho");
    await write(gp, `bookings/${bookingId}/cancel`, "POST", () =>
      gp.getByRole("button", { name: "Xác nhận hủy đơn", exact: true }).click(),
    );
    assert.ok(
      (await inventory()).every(
        (x) =>
          x.totalRooms === 2 && x.roomsAvailable === 2 && x.reservedRooms === 0,
      ),
    );
    checks.push(
      "Partner reloads current version and saves; Guest cancellation releases both nights exactly",
    );
    await pp.setViewportSize({ width: 390, height: 844 });
    await pp.reload();
    await pp.getByLabel(`Tổng phòng ${day(1)}`, { exact: true }).waitFor();
    assert.equal(
      await pp.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
      true,
    );
    await pp.screenshot({
      path: path.join(out, "inventory-mobile.png"),
      fullPage: true,
    });
    await pp.goto(m.frontendUrl + "/partner");
    await write(pp, `partner/properties/${property.id}/deactivate`, "POST", () =>
      owned
        .getByRole("button", { name: "Ngừng hiển thị", exact: true })
        .click(),
    );
    assert.equal(
      (await api(search())).content.some((x) => x.id === property.id),
      false,
    );
    checks.push(
      "Mobile390px has no page overflow; Partner deactivation removes property from Search",
    );
    assert.deepEqual(errors, []);
    await ac.close();
    await pc.close();
    await gc.close();
    fs.writeFileSync(
      path.join(out, "report.json"),
      JSON.stringify(
        {
          stage: "PASS",
          checks,
          ids: {
            property: property.id,
            room: room.id,
            rate: rate.id,
            policy: policy.id,
            booking: bookingId,
          },
          pageErrors: errors,
          limitations: [
            "Native isolated database; no Docker or gateway transaction",
            "Two requests race through HTTP with stale version; not an exhaustive simultaneous lock/load benchmark",
            "Own test property retained INACTIVE, booking CANCELLED; no application database changed",
          ],
        },
        null,
        2,
      ),
    );
    fs.rmSync(path.join(out, "failure.txt"), { force: true });
    console.log(JSON.stringify({ stage: "PASS", checks }, null, 2));
  } catch (e) {
    fs.writeFileSync(path.join(out, "report.json"), JSON.stringify({ stage: "FAIL", checks, ids: { property: property?.id, booking: bookingId }, error: e.message }, null, 2));
    fs.writeFileSync(path.join(out, "failure.txt"), String(e.stack));
    let i = 0;
    for (const c of browser.contexts())
      for (const p of c.pages())
        await p
          .screenshot({
            path: path.join(out, `failure-${i++}.png`),
            fullPage: true,
          })
          .catch(() => {});
    throw e;
  } finally {
    if (bookingId && guest) {
      const b = await api(`bookings/${bookingId}`, "GET", undefined, guest);
      if (b.status === "PENDING")
        await api(
          `bookings/${bookingId}/cancel`,
          "POST",
          { reason: "Dọn đơn riêng sau kiểm thử" },
          guest,
        );
    }
    if (property) {
      const current = await api(`partner/properties/mine/${property.id}`, "GET", undefined, owner);
      if (current.status === "ACTIVE")
        await api(`partner/properties/${property.id}/deactivate`, "POST", undefined, owner);
    }
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
