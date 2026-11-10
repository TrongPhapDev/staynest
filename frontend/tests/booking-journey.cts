const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"),
  path = require("node:path");
const base = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:3000";
const out = path.resolve(__dirname, "../test-results/booking-journey");
fs.mkdirSync(out, { recursive: true });
const user = {
  id: 1,
  fullName: "Khách kiểm thử",
  email: "guest@example.test",
  role: "GUEST",
  avatarUrl: null,
};
const policy = {
  policyName: "Linh hoạt 48h",
  freeCancelBeforeHours: 48,
  penaltyPercent: 50,
  isRefundable: true,
  freeCancelDeadlineAt: "2026-11-08T07:00:00Z",
};
const booking = {
  id: 41,
  propertyId: 7,
  checkInDate: "2026-11-10",
  checkOutDate: "2026-11-12",
  checkInAt: "2026-11-10T07:00:00Z",
  checkOutAt: "2026-11-12T05:00:00Z",
  adults: 2,
  children: 1,
  totalPrice: 1400000,
  currency: "VND",
  originalPrice: 1400000,
  discountAmount: 0,
  status: "PENDING",
  expiresAt: new Date(Date.now() + 900000).toISOString(),
  contactName: user.fullName,
  contactEmail: user.email,
  contactPhone: "0900000000",
  details: [
    {
      roomTypeId: 11,
      ratePlanId: 22,
      stayDate: "2026-11-10",
      quantity: 1,
      pricePerNight: 700000,
    },
  ],
  policySnapshot: policy,
};
const pageOf = (content) => ({
  meta: { page: 0, pageSize: 10, totalPages: 1, totalElements: content.length },
  content,
});
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const checks = [];
  const errors = [];
  try {
    const context = await fixtureContext(browser, {
      viewport: { width: 390, height: 844 },
      locale: "vi-VN",
    });
    const page = await context.newPage();
    page.on("pageerror", (e) => errors.push(e.message));
    const state = {
      booking: { ...booking },
      accepted: null,
      attempts: [],
      readError: false,
      requests: [],
      writes: [],
    };
    await page.route("**/api/v1/**", async (route) => {
      const req = route.request(),
        url = new URL(req.url()),
        ep = canonicalFixturePath(url.pathname).replace("/api/v1/", "");
      state.requests.push(ep);
      if (req.method() !== "GET" && ep !== "auth/refresh")
        state.writes.push(ep);
      const send = (data, status = 200, message = "OK") =>
        route.fulfill({ status, json: { statusCode: status, data, message } });
      if (ep === "auth/refresh")
        return send({ accessToken: "fixture", expiresIn: 900, user });
      if (ep === "bookings/41")
        return state.readError
          ? send(null, 503, "Chưa đọc được đơn")
          : send(state.booking);
      if (ep === "bookings/999") return send(null, 404, "Không tìm thấy đơn");
      if (ep.startsWith("payments/booking/"))
        return send({
          bookingId: 41,
          bookingStatus: state.booking.status,
          acceptedPaymentId: state.accepted,
          attempts: pageOf(state.attempts),
        });
      if (ep === "bookings/my")
        return send(
          pageOf(url.searchParams.get("status") ? [] : [state.booking]),
        );
      if (ep === "public/properties/7") return send({ id: 7, name: "Cơ sở kiểm thử" });
      if (ep === "room-types/11")
        return send({ id: 11, propertyId: 7, name: "Phòng đôi" });
      if (ep === "rate-plans/22")
        return send({
          id: 22,
          roomTypeId: 11,
          name: "Gói linh hoạt",
          isRefundable: true,
          referenceNightlyPrice: 700000,
          cancellationPolicy: {
            name: "Linh hoạt 48h",
            freeCancelBeforeHours: 48,
            penaltyPercent: 50,
          },
        });
      return send(null, 404, "Fixture chưa định nghĩa");
    });
    await page.goto(
      base + "/payment/return?bookingId=41&vnp_ResponseCode=00&status=success",
    );
    await page
      .getByRole("heading", { name: "Đang chờ xác nhận thanh toán" })
      .waitFor();
    assert.equal(
      await page
        .getByRole("heading", { name: "Đơn đã xác nhận thanh toán" })
        .count(),
      0,
    );
    checks.push("Forged success query never marks a pending booking paid");
    state.booking = { ...booking, status: "CONFIRMED" };
    state.accepted = 5;
    await page
      .getByRole("button", { name: "Kiểm tra lại", exact: true })
      .click();
    await page
      .getByRole("heading", { name: "Đơn đã xác nhận thanh toán" })
      .waitFor();
    assert.match(
      await page.locator(".return-booking-summary").innerText(),
      /1\.400\.000/,
    );
    checks.push(
      "Return page reads authenticated booking/history and updates after server confirmation",
    );
    state.readError = true;
    await page
      .getByRole("button", { name: "Kiểm tra lại", exact: true })
      .click();
    await page.locator(".payment-return-card .error-box").waitFor();
    assert.equal(await page.locator(".return-success").count(), 0);
    state.readError = false;
    await page
      .getByRole("button", { name: "Kiểm tra lại", exact: true })
      .click();
    await page
      .getByRole("heading", { name: "Đơn đã xác nhận thanh toán" })
      .waitFor();
    checks.push(
      "Return read failure clears success view and supports deliberate retry",
    );
    state.booking = { ...booking, status: "EXPIRED" };
    state.accepted = null;
    await page
      .getByRole("button", { name: "Kiểm tra lại", exact: true })
      .click();
    await page.getByRole("heading", { name: "Đơn hết hạn" }).waitFor();
    assert.match(
      await page.locator(".return-booking-summary").innerText(),
      /đã bị trừ tiền/,
    );
    await page.screenshot({
      path: path.join(out, "return-expired-mobile.png"),
      fullPage: true,
    });
    checks.push(
      "Expired return explains stock release and charged-money follow-up without creating payment",
    );
    state.booking = { ...booking, totalPrice: 0, status: "CONFIRMED" };
    await page
      .getByRole("button", { name: "Kiểm tra lại", exact: true })
      .click();
    await page
      .getByRole("heading", { name: "Đơn 0đ đã được xác nhận" })
      .waitFor();
    checks.push("Zero-price confirmation is distinct from accepted payment");
    await page.goto(base + "/payment/return?bookingId=999&vnp_ResponseCode=00");
    await page.getByText("Không tìm thấy đơn", { exact: true }).waitFor();
    await page.goto(
      base + "/payment/return?bookingId=not-an-id&vnp_ResponseCode=00",
    );
    await page
      .getByRole("heading", { name: "Kiểm tra kết quả thanh toán" })
      .waitFor();
    assert.equal(await page.locator(".return-success").count(), 0);
    checks.push(
      "Foreign/missing/invalid booking reference never confirms payment from URL",
    );
    await page.goto(
      base +
        "/checkout?propertyId=7&roomTypeId=11&ratePlanId=22&checkIn=2026-11-10&checkOut=2026-11-12&rooms=1&adults=2&children=1&draft=policy-fixture",
    );
    await page.getByText(/Miễn phí trước giờ nhận phòng 48 giờ/).waitFor();
    assert.match(await page.locator(".checkout-policy").innerText(), /50%/);
    assert(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.screenshot({
      path: path.join(out, "checkout-policy-mobile.png"),
      fullPage: true,
    });
    checks.push(
      "Checkout displays API policy and child/night summary before creating booking",
    );
    await page.goto(
      base +
        "/checkout?propertyId=7&roomTypeId=11&ratePlanId=22&checkIn=2026-11-12&checkOut=2026-11-10&rooms=1&adults=2&draft=invalid-trip",
    );
    await page
      .getByText(
        "Ngày ở hoặc số khách/phòng không hợp lệ. Vui lòng quay lại chỗ nghỉ để chọn lại chuyến đi.",
      )
      .waitFor();
    assert(
      await page
        .getByRole("button", { name: "Tạo đơn & xem tổng tiền" })
        .isDisabled(),
    );
    assert(!((await page.locator('.checkout-summary').innerText()).includes('-2 đêm')));
    checks.push(
      "Malformed or reversed checkout dates cannot submit a booking from direct URL",
    );
    state.booking = { ...booking, status: "CONFIRMED" };
    await page.goto(base + "/bookings/41");
    await page.getByRole("button", { name: "Yêu cầu hủy đơn" }).click();
    await page.getByText("Kiểm tra trước khi xác nhận hủy").waitFor();
    assert.match(
      await page.locator(".cancellation-warning").innerText(),
      /Linh hoạt 48h/,
    );
    await page
      .getByRole("button", { name: "Giữ lại đơn", exact: true })
      .click();
    assert.equal(await page.locator(".cancel-form").count(), 0);
    checks.push(
      "Cancellation shows snapshotted policy and can be abandoned without mutation",
    );
    await page.goto(base + "/bookings");
    await page
      .getByRole("button", { name: "Chờ thanh toán", exact: true })
      .click();
    await page.getByRole("heading", { name: "Chưa có dữ liệu" }).waitFor();
    assert(state.requests.includes("bookings/my"));
    assert.equal(
      await page
        .getByRole("button", { name: "Chờ thanh toán", exact: true })
        .getAttribute("aria-pressed"),
      "true",
    );
    checks.push(
      "Guest booking tabs use backend status filter and show real empty state",
    );
    assert.deepEqual(state.writes, []);
    assert.deepEqual(errors, []);
    const result = {
      status: "PASS",
      checks,
      pageErrors: errors,
      writes: state.writes,
    };
    fs.writeFileSync(
      path.join(out, "result.json"),
      JSON.stringify(result, null, 2),
    );
    console.log(JSON.stringify(result, null, 2));
    await context.close();
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
