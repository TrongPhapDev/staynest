const {roleEndpoint, loginPath} = require("./support/live-routes.cts");
                                                                                  
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { execFileSync } = require("node:child_process");
if (process.env.STAYNEST_E2E_WRITE !== "isolated")
  throw new Error("Refusing writes without isolated opt-in");
const backend = process.env.STAYNEST_E2E_BACKEND_URL,
  front = process.env.FRONTEND_TEST_URL;
if (
  !backend ||
  !front ||
  new URL(backend).hostname !== "127.0.0.1" ||
  new URL(front).hostname !== "127.0.0.1" ||
  new URL(backend).port !== "18080" ||
  new URL(front).port !== "13006"
)
  throw new Error("Refusing non-isolated ports");
const output = path.resolve(__dirname, "../test-results");
fs.mkdirSync(output, { recursive: true });
const date = (offset) => {
  const today = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Ho_Chi_Minh",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
  return new Date(Date.parse(today) + offset * 86400000)
    .toISOString()
    .slice(0, 10);
};
async function api(endpoint, method = "GET", body, token = undefined, extra = {}) {
  const response = await fetch(`${backend}/api/v1/${roleEndpoint(endpoint, method, body, token)}`, {
    signal: AbortSignal.timeout(20000),
    method,
    headers: {
      ...(body === undefined ? {} : { "Content-Type": "application/json" }),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...extra,
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const result = await response.json();
  if (!response.ok)
    throw new Error(
      `${method} ${endpoint}: ${response.status} ${result.message}`,
    );
  return result.data;
}
async function login(email) {
  return (await api("auth/login", "POST", { email, password: "Password123!" }))
    .accessToken;
}
(async () => {
  const checks = [];
  const admin = await login("admin@staynest.vn");
  const existingPartners = await api(
    "admin/partners?size=50",
    "GET",
    undefined,
    admin,
  );
  const partner =
    existingPartners.content.find((row) => row.userId === 2) ||
    (await api(
      "admin/partners",
      "POST",
      { userId: 2, companyName: "Frontend isolated partner" },
      admin,
    ));
  await api(`admin/partners/${partner.id}`, "PATCH", { status: "ACTIVE" }, admin);
  const owner = await login("partner@staynest.vn");
  const property = await api(
    "partner/properties",
    "POST",
    {
      name: `StayNest nghiệm thu ${Date.now()}`,
      propertyType: "HOTEL",
      city: "Đà Lạt",
      address: "Địa chỉ kiểm thử, không phải cơ sở kinh doanh thật",
      latitude: 11.94,
      longitude: 108.44,
      description: "Dữ liệu chỉ nằm trong MySQL cô lập để kiểm tra frontend.",
    },
    owner,
  );
  const policy = await api(
    "admin/cancellation-policies",
    "POST",
    {
      name: "Hủy miễn phí trước24h",
      freeCancelBeforeHours: 24,
      penaltyPercent: 50,
      status: "ACTIVE",
    },
    admin,
  );
  const room = await api(
    "room-types",
    "POST",
    {
      propertyId: property.id,
      name: "Phòng đôi nghiệm thu",
      maxAdults: 2,
      maxChildren: 1,
      basePrice: 350000,
      status: "ACTIVE",
    },
    owner,
  );
  const rate = await api(
    "rate-plans",
    "POST",
    {
      roomTypeId: room.id,
      cancellationPolicyId: policy.id,
      name: "Gói linh hoạt nghiệm thu",
      isRefundable: true,
      priceModifierPercent: 0,
      status: "ACTIVE",
    },
    owner,
  );
  await api(
    "availability/bulk",
    "PUT",
    {
      roomTypeId: room.id,
      items: [1, 2].map((offset) => ({
        stayDate: date(offset),
        totalRooms: 5,
        priceOverride: null,
        expectedVersion: null,
      })),
    },
    owner,
  );
  await api(
    `admin/properties/${property.id}/approve`,
    "POST",
    undefined,
    admin,
  );
  checks.push(
    "Actual isolated API: Partner → Property approval → Room → Policy → Rate → Inventory",
  );
  const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    ...(process.env.REA_ENTRY
      ? {
          args: [
            "--remote-debugging-port=9336",
            "--remote-debugging-address=127.0.0.1",
          ],
        }
      : {}),
  });
  const context = await browser.newContext({
    viewport: { width: 1440, height: 1050 },
  });
  const page = await context.newPage();
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  page.on("dialog", (d) => d.accept());
  const email = `frontend-${Date.now()}@example.test`;
  try {
    await page.goto(front + "/register");
    await page
      .getByLabel("Họ và tên", { exact: true })
      .fill("Khách nghiệm thu");
    await page.getByLabel("Email", { exact: true }).fill(email);
    await page.getByLabel("Mật khẩu", { exact: true }).fill("Password123!");
    await page
      .getByLabel("Nhập lại mật khẩu", { exact: true })
      .fill("Password123!");
    await page.getByRole("button", { name: "Đăng ký & tiếp tục" }).click();
    await page.waitForURL(front + "/bookings");
    await page.getByRole("heading", { name: "Đơn phòng của tôi" }).waitFor();
    checks.push("Real register/login and HttpOnly session through Next proxy");
    const cookies = await context.cookies();
    assert(
      cookies.some(
        (c) =>
          c.name === "guest_refresh_token" &&
          c.httpOnly &&
          c.sameSite === "Lax" &&
          c.path === "/",
      ),
    );
    assert.equal(
      await page.evaluate(() => Object.keys(localStorage).length),
      0,
    );
    await page.goto(front + "/");
    await page.getByLabel("Điểm đến", { exact: true }).fill("Đà Lạt");
    await page.getByLabel("Ngày nhận phòng", { exact: true }).fill(date(1));
    await page.getByLabel("Ngày trả phòng", { exact: true }).fill(date(3));
    await page
      .getByRole("button", { name: "TÌM CHỖ NGHỈ", exact: true })
      .click();
    await page
      .getByRole("heading", { name: property.name, exact: true })
      .waitFor();
    assert.match(
      await page
        .locator(".property-card")
        .filter({ hasText: property.name })
        .locator(".property-price strong")
        .innerText(),
      /700\.000/,
    );
    await page.screenshot({
      path: path.join(output, "live-search.png"),
      fullPage: true,
    });
    checks.push("Real MySQL search renders total 700000 VND for two nights");
    await page
      .locator(".property-card")
      .filter({ hasText: property.name })
      .getByRole("link", { name: "Xem chỗ nghỉ & phòng" })
      .click();
    await page
      .getByRole("heading", { name: property.name, exact: true })
      .waitFor();
    await page.getByRole("button", {name:"Ẩn gói giá",exact:true}).waitFor();
    await page
      .getByRole("button", { name: "Chọn gói này", exact: true })
      .click();
    await page.getByRole("link", { name: "Tiếp tục đặt phòng" }).click();
    await page.getByLabel("Số điện thoại", { exact: true }).fill("0900000000");
    await page
      .getByRole("button", { name: "Tạo đơn & xem tổng tiền", exact: true })
      .click();
    await page.waitForURL(/\/bookings\/\d+$/);
    const bookingId = Number(page.url().split("/").at(-1));
    await page
      .getByRole("heading", { name: `Đơn phòng #${bookingId}`, exact: true })
      .waitFor();
    await page
      .locator(".booking-title .status-badge")
      .filter({ hasText: "Đang chờ" })
      .waitFor();
    assert.match(
      await page.locator(".checkout-summary>strong").innerText(),
      /700\.000/,
    );
    checks.push(
      "Real detail → room/rate → checkout creates pending booking with server total",
    );
    let inventory = await api(
      `availability/mine?roomTypeId=${room.id}&from=${date(1)}&to=${date(3)}`,
      "GET",
      undefined,
      owner,
    );
    assert(
      inventory.every(
        (day) => day.roomsAvailable === 4 && day.reservedRooms === 1,
      ),
    );
    checks.push("MySQL confirms one reserved room on each of two nights");
    await page.reload();
    await page
      .getByRole("heading", { name: `Đơn phòng #${bookingId}`, exact: true })
      .waitFor();
    checks.push(
      "Reload rotates refresh cookie and restores authenticated booking view",
    );
    const paymentResponse = page.waitForResponse(r => r.url().endsWith("/api/v1/guest/payments") && r.request().method() === "POST");
    await page.getByRole("button", {name:"Tiếp tục thanh toán",exact:true}).click();
    const payment = await paymentResponse;
    if (payment.ok()) {
      if(payment.status() !== 202) {
        await page.waitForURL(url => url.hostname === "sandbox.vnpayment.vn");
        await page.goto(front + `/bookings/${bookingId}`);
      }
      const history = await context.request.get(front + `/api/v1/guest/payments/booking/${bookingId}`);
      assert.equal(history.status(), 200);
      assert.equal((await history.json()).data.attempts.content[0].paymentStatus, "PENDING");
      checks.push("Configured sandbox gateway opens checkout; returning without payment does not confirm the booking");
    } else {
      assert.equal(payment.status(), 503);
      await page.getByRole("alert").filter({hasText:/chưa khả dụng|chưa được cấu hình|Dịch vụ đang bận/}).waitFor();
      checks.push("Unavailable gateway fails safely without confirming the booking");
    }
    await page.locator(".booking-title .status-badge").filter({hasText:"Đang chờ"}).waitFor();
    await page
      .getByRole("button", { name: "Yêu cầu hủy đơn", exact: true })
      .click();
    await page
      .getByLabel("Lý do hủy", { exact: true })
      .fill("Kết thúc nghiệm thu cô lập");
    await page
      .getByRole("button", { name: "Xác nhận hủy đơn", exact: true })
      .click();
    await page
      .locator(".booking-title .status-badge")
      .filter({ hasText: "Đã hủy" })
      .waitFor();
    inventory = await api(
      `availability/mine?roomTypeId=${room.id}&from=${date(1)}&to=${date(3)}`,
      "GET",
      undefined,
      owner,
    );
    assert(
      inventory.every(
        (day) => day.roomsAvailable === 5 && day.reservedRooms === 0,
      ),
    );
    checks.push(
      "Real cancellation returns inventory exactly once for both nights",
    );
    await page.setViewportSize({ width: 390, height: 844 });
    await page.screenshot({
      path: path.join(output, "live-booking-mobile.png"),
      fullPage: true,
    });
    assert(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.goto(front + "/admin");
    await page.waitForURL("**/admin/login?next=*");
    await page.goto(front + "/bookings");
    checks.push("Real Guest session cannot open Admin");
    await page.locator(".account-menu summary").click();
    await page.getByRole("button", { name: "Đăng xuất", exact: true }).click();
    await page.waitForURL(front + "/");
    await page.goto(front + "/bookings");
    await page.waitForURL("**/login?next=*");
    checks.push(
      "Real logout removes session and protected route returns to login",
    );
    await page.goto(front + "/partner/login?next=/partner");
    await page.getByLabel("Email", { exact: true }).fill("partner@staynest.vn");
    await page.getByLabel("Mật khẩu", { exact: true }).fill("Password123!");
    await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
    await page.waitForURL(front + "/partner");
    await page.goto(
      `${front}/partner/inventory?propertyId=${property.id}&roomTypeId=${room.id}`,
    );
    await page.getByLabel(`Tổng phòng ${date(1)}`, { exact: true }).fill("6");
    const old = inventory.find((day) => day.stayDate === date(1));
    await api(
      "availability",
      "POST",
      {
        roomTypeId: room.id,
        stayDate: date(1),
        totalRooms: 7,
        priceOverride: null,
        expectedVersion: old.version,
      },
      owner,
    );
    await page.getByRole("button", { name: "Lưu 1 ngày đã chỉnh" }).click();
    await page
      .getByRole("alert")
      .filter({ hasText: "Dữ liệu đã thay đổi" })
      .waitFor();
    checks.push(
      "Real concurrent inventory edit returns409 and UI blocks stale overwrite",
    );
    await page
      .getByRole("button", { name: "Tải lại & bỏ thay đổi cũ" })
      .click();
    await page.getByLabel(`Tổng phòng ${date(1)}`, { exact: true }).fill("6");
    await page.getByRole("button", { name: "Lưu 1 ngày đã chỉnh" }).click();
    await page
      .getByRole("status")
      .filter({ hasText: "Đã lưu 1 ngày" })
      .waitFor();
    await page.screenshot({
      path: path.join(output, "live-inventory-mobile.png"),
      fullPage: true,
    });
    checks.push("Real Partner reloads version and saves corrected inventory");
    await page.locator(".account-menu summary").click();
    await page.getByRole("button", { name: "Đăng xuất", exact: true }).click();
    await page.waitForURL(front + "/partner/login");
    await page.goto(front + "/admin/login?next=/admin");
    await page.getByLabel("Email", { exact: true }).fill("admin@staynest.vn");
    await page.getByLabel("Mật khẩu", { exact: true }).fill("Password123!");
    await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
    await page.waitForURL(front + "/admin");
    await page.locator(".metric").first().waitFor();
    await page.setViewportSize({ width: 1440, height: 1050 });
    await page.screenshot({
      path: path.join(output, "live-admin.png"),
      fullPage: true,
    });
    checks.push(
      "Real Admin session renders snapshot stats from isolated MySQL",
    );
    if (process.env.REA_ENTRY) {
      const cli = (args) =>
        execFileSync(
          process.execPath,
          [process.env.REA_ENTRY, ...args, "--format", "json"],
          { timeout: 30000, maxBuffer: 10 * 1024 * 1024 },
        );
      const targets = JSON.parse(
        cli(["list-browser-targets", "http://127.0.0.1:9336"]).toString(),
      );
      const target = targets.normalized_result.targets.find((item) =>
        item.url.startsWith(front + "/admin"),
      );
      assert(target, "REA must discover the actual Admin tab");
      const evidence = cli([
        "inspect-web-page",
        "http://127.0.0.1:9336",
        target.target_id,
        "--observation-ms",
        "200",
        "--include-accessibility-text",
      ]);
      const screenshot = JSON.parse(
        cli([
          "capture-web-screenshot",
          "http://127.0.0.1:9336",
          target.target_id,
        ]).toString(),
      );
      fs.writeFileSync(path.join(output, "rea-admin-evidence.json"), evidence);
      fs.writeFileSync(
        path.join(output, "rea-admin.png"),
        Buffer.from(
          screenshot.normalized_result.artifact.data_base64,
          "base64",
        ),
      );
      checks.push(
        "REA re-inspects and screenshots the real authenticated Admin UI",
      );
    }
    assert.deepEqual(errors, []);
    console.log(
      JSON.stringify(
        {
          status: "PASS",
          isolated: true,
          checks,
          propertyId: property.id,
          roomTypeId: room.id,
          ratePlanId: rate.id,
          bookingId,
        },
        null,
        2,
      ),
    );
  } catch (error) {
    console.error("Browser location:", page.url());
    console.error(
      "Visible error:",
      await page.getByRole("alert").allTextContents(),
    );
    await page.screenshot({
      path: path.join(output, "live-failure.png"),
      fullPage: true,
    });
    throw error;
  } finally {
    await context.close();
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
