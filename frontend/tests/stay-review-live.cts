const {roleEndpoint, loginPath} = require("./support/live-routes.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"),
  path = require("node:path");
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
assert.notEqual(manifest.dbPort, 3306);
const fixture = JSON.parse(
  fs.readFileSync(path.join(run, "fixture.json"), "utf8"),
);
const out = path.join(root, "frontend/test-results/stay-review-live");
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(
  path.join(out, "report.json"),
  JSON.stringify({ stage: "RUNNING" }),
);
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
  const r = await request(endpoint, method, body, token),
    j = await r.json();
  assert.ok(r.ok, `${method} ${endpoint}: ${r.status} ${j.message}`);
  return j.data;
}
const login = async (email, password = "Password123!") =>
  (await api("auth/login", "POST", { email, password })).accessToken;
(async () => {
  const stamp = Date.now(),
    email = `stay-${stamp}@example.test`,
    password = "StayTest123!";
  const guestUser = await api("auth/register", "POST", {
    email,
    password,
    fullName: "Khách kiểm tra lưu trú",
  });
  const guest = await login(email, password),
    partner = await login("partner@staynest.vn"),
    admin = await login("admin@staynest.vn");
  const propertyId = Number(fixture.propertyId);
  const today = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Ho_Chi_Minh",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
  const day = (offset) =>
    new Date(Date.parse(today) + offset * 86400000).toISOString().slice(0, 10);
  const checkInPassed = Date.now() >= Date.parse(today + "T14:00:00+07:00");
  function seed(kind, status, start, end) {
    const key = `stay-review-${stamp}-${kind}`;
    return Number(
      sql(`START TRANSACTION;
      INSERT INTO bookings(adults,check_in_date,check_out_date,children,currency,discount_amount,original_price,total_price,check_in_at,check_out_at,created_at,property_id,user_id,status,contact_phone,idempotency_key,request_hash,contact_name,contact_email)
      VALUES(2,'${start}','${end}',0,'VND',0,0,0,'${start} 07:00:00','${end} 05:00:00',UTC_TIMESTAMP(6),${propertyId},${Number(guestUser.id)},'${status}','0900000000','${key}',REPEAT('a',64),'Stay fixture','${email}');
      SET @new=LAST_INSERT_ID();
      INSERT INTO booking_details(price_per_night,quantity,stay_date,booking_id,rate_plan_id,room_type_id) VALUES(0,1,'${start}',@new,${Number(fixture.ratePlanId)},${Number(fixture.roomTypeId)});
      INSERT INTO booking_policy_snapshots(free_cancel_before_hours,is_refundable,penalty_percent,booking_id,cancellation_policy_id,created_at,policy_name)
      SELECT free_cancel_before_hours,is_refundable,penalty_percent,@new,cancellation_policy_id,UTC_TIMESTAMP(6),policy_name FROM booking_policy_snapshots WHERE booking_id=2;
      SELECT @new; COMMIT;`),
    );
  }
  const current = seed("current", "CONFIRMED", today, day(1));
  const finishing = seed("finish", "CHECKED_IN", day(-1), today);
  const absent = seed("absent", "CONFIRMED", day(-1), today);
  const inventoryBefore = sql(
    `SELECT stay_date,total_rooms,rooms_available FROM room_availability WHERE room_type_id=${Number(fixture.roomTypeId)} ORDER BY stay_date`,
  );
  const checks = [],
    errors = [];
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  async function session(email, password, next) {
    const c = await browser.newContext({
        viewport: { width: 1440, height: 1000 },
        locale: "vi-VN",
      }),
      p = await c.newPage();
    p.on("pageerror", (e) => errors.push(e.message));
    await p.goto(
      manifest.frontendUrl + loginPath(next) + "?next=" + encodeURIComponent(next),
    );
    await p.getByLabel("Email", { exact: true }).fill(email);
    await p.getByLabel("Mật khẩu", { exact: true }).fill(password);
    await p.getByRole("button", { name: "Đăng nhập", exact: true }).click();
    await p.waitForURL(manifest.frontendUrl + next);
    return { c, p };
  }
  try {
    assert.equal(
      (
        await request(
          `bookings/${finishing}/complete`,
          "POST",
          undefined,
          guest,
        )
      ).status,
      403,
    );
    assert.equal(
      (
        await request(
          "reviews",
          "POST",
          { bookingId: current, rating: 5, comment: "Không hợp lệ" },
          guest,
        )
      ).status,
      400,
    );
    checks.push("Guest cannot operate stays or review a non-completed booking");
    const { c: pc, p: pp } = await session(
      "partner@staynest.vn",
      "Password123!",
      `/partner/bookings/${current}`,
    );
    const checkResponse = pp.waitForResponse(
      (r) =>
        r.url().endsWith(`/bookings/${current}/check-in`) &&
        r.request().method() === "POST",
    );
    await pp
      .getByRole("button", { name: "Xác nhận khách nhận phòng", exact: true })
      .click();
    assert.equal((await checkResponse).status(), checkInPassed ? 200 : 409);
    if (checkInPassed) {
      await pp
        .getByRole("button", { name: "Hoàn tất lưu trú", exact: true })
        .waitFor();
      const early = pp.waitForResponse(
        (r) =>
          r.url().endsWith(`/bookings/${current}/complete`) &&
          r.request().method() === "POST",
      );
      await pp
        .getByRole("button", { name: "Hoàn tất lưu trú", exact: true })
        .click();
      assert.equal((await early).status(), 409);
    }
    checks.push(
      checkInPassed
        ? "Partner check-in succeeds in time window; early completion returns409"
        : "Partner early check-in returns409 before14:00",
    );
    await pp.goto(manifest.frontendUrl + `/partner/bookings/${absent}`);
    const noShow = pp.waitForResponse(
      (r) =>
        r.url().endsWith(`/bookings/${absent}/no-show`) &&
        r.request().method() === "POST",
    );
    await pp
      .getByRole("button", { name: "Xác nhận khách không đến", exact: true })
      .click();
    assert.equal((await noShow).status(), 200);
    assert.equal(
      (await api(`bookings/${absent}`, "GET", undefined, partner)).status,
      "NO_SHOW",
    );
    await pp.goto(manifest.frontendUrl + `/partner/bookings/${finishing}`);
    const complete = pp.waitForResponse(
      (r) =>
        r.url().endsWith(`/bookings/${finishing}/complete`) &&
        r.request().method() === "POST",
    );
    await pp
      .getByRole("button", { name: "Hoàn tất lưu trú", exact: true })
      .click();
    assert.equal((await complete).status(), 200);
    assert.equal(
      (await api(`bookings/${finishing}`, "GET", undefined, partner)).status,
      "COMPLETED",
    );
    assert.equal(
      sql(
        `SELECT stay_date,total_rooms,rooms_available FROM room_availability WHERE room_type_id=${Number(fixture.roomTypeId)} ORDER BY stay_date`,
      ),
      inventoryBefore,
    );
    checks.push(
      "Partner no-show and completion after checkout persist through API; operations do not alter inventory",
    );
    const { c: gc, p: gp } = await session(
      email,
      password,
      `/bookings/${finishing}`,
    );
    await gp
      .getByRole("link", { name: "Viết hoặc xem đánh giá", exact: true })
      .click();
    await gp.locator(".review-form").waitFor();
    await gp.getByLabel(/^Lượt lưu trú/).selectOption(String(finishing));
    await gp.getByLabel(/^Điểm của bạn/).selectOption("4");
    const comment = `Phòng sạch và phục vụ tốt ${stamp}`;
    await gp.locator(".review-form textarea").fill(comment);
    await gp.getByRole("button", { name: "Gửi đánh giá", exact: true }).click();
    await gp.getByText("Đã đăng đánh giá của bạn.", { exact: true }).waitFor();
    await gp.getByText(comment, { exact: true }).waitFor();
    assert.equal(
      (
        await request(
          "reviews",
          "POST",
          { bookingId: finishing, rating: 4, comment },
          guest,
        )
      ).status,
      409,
    );
    const summary = await api(`reviews/property/${propertyId}`),
      review = summary.reviews.content.find((r) => r.bookingId === finishing);
    assert.ok(review);
    assert.equal(review.rating, 4);
    checks.push(
      "Completed booking links to real review form; post succeeds once and duplicate returns409",
    );
    await pp.goto(manifest.frontendUrl + `/partner/reviews?propertyId=${propertyId}`);
    const card = pp.locator(".review-card").filter({ hasText: comment });
    await card
      .getByRole("button", { name: "Phản hồi khách", exact: true })
      .click();
    const draft = `Cảm ơn bạn đã chia sẻ trải nghiệm ${stamp}.`;
    await card.locator("form textarea").fill(draft);
    await api(
      `reviews/${review.id}/response`,
      "PATCH",
      { response: "Phản hồi từ ca trực khác", version: review.version },
      admin,
    );
    const conflict = pp.waitForResponse(
      (r) =>
        r.url().endsWith(`/reviews/${review.id}/response`) &&
        r.request().method() === "PATCH",
    );
    await card
      .getByRole("button", { name: "Lưu phản hồi", exact: true })
      .click();
    assert.equal((await conflict).status(), 409);
    await card
      .getByRole("button", { name: "Tải phản hồi mới nhất", exact: true })
      .click();
    await card.getByText("Phản hồi từ ca trực khác", { exact: true }).waitFor();
    assert.equal(await card.locator("form textarea").inputValue(), draft);
    await card
      .getByRole("button", { name: "Lưu phản hồi", exact: true })
      .click();
    await card
      .locator(".owner-response p")
      .filter({ hasText: draft })
      .waitFor();
    await pp.screenshot({
      path: path.join(out, "partner-response.png"),
      fullPage: true,
    });
    await gp.reload();
    await gp.getByText(draft, { exact: true }).waitFor();
    await gp.getByLabel("Điểm đánh giá", { exact: true }).selectOption("4");
    await gp.getByText(comment, { exact: true }).waitFor();
    await gp.screenshot({
      path: path.join(out, "guest-review.png"),
      fullPage: true,
    });
    checks.push(
      "Real concurrent reply conflict reloads latest version, preserves draft, then saves and is visible to Guest",
    );
    const ranked = await api(
      `properties/search?city=Hanoi&checkIn=${fixture.checkInDate}&checkOut=${fixture.checkOutDate}&adults=2&children=0&rooms=1&sort=reviewRating,desc`,
    );
    const match = ranked.content.find((x) => x.id === propertyId);
    assert.ok(match);
    assert.equal(Number(match.reviewRating), 4);
    assert.ok(Number(match.reviewCount) >= 1);
    checks.push(
      "Search reviewRating sort reads the actual persisted review average/count",
    );
    assert.deepEqual(errors, []);
    await pc.close();
    await gc.close();
    fs.writeFileSync(
      path.join(out, "report.json"),
      JSON.stringify(
        {
          stage: "PASS",
          checks,
          fixtures: { current, finishing, absent },
          reviewId: review.id,
          pageErrors: errors,
          limitations: [
            "Initial CONFIRMED/CHECKED_IN rows are explicit historical SQL fixtures in isolated DB, not proof of create/payment end-to-end; no existing booking2 changed",
            "Clock is real; check-in branch depends on current Vietnam time; complete fixture checkout is today12:00",
          ],
        },
        null,
        2,
      ),
    );
    fs.rmSync(path.join(out, "failure.txt"), { force: true });
    console.log(JSON.stringify({ stage: "PASS", checks }, null, 2));
  } catch (e) {
    fs.writeFileSync(path.join(out, "failure.txt"), String(e.stack));
    for (const c of browser.contexts())
      for (const p of c.pages())
        await p
          .screenshot({
            path: path.join(
              out,
              `failure-${c === browser.contexts()[0] ? "partner" : "guest"}.png`,
            ),
            fullPage: true,
          })
          .catch(() => {});
    throw e;
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
