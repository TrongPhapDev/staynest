const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    const page = await fixturePage(browser, );
    let creates = 0,
      resumes = 0;
    const user = {
      id: 1,
      role: "GUEST",
      fullName: "Guest",
      email: "guest@example.test",
    };
    const booking = {
      id: 5,
      propertyId: 3,
      status: "PENDING",
      expiresAt: new Date(Date.now() + 600000).toISOString(),
      totalPrice: 1080000,
      originalPrice: 1080000,
      discountAmount: 0,
      currency: "VND",
      checkInDate: "2026-11-03",
      checkOutDate: "2026-11-05",
      adults: 2,
      children: 0,
      details: [],
      policySnapshot: {
        policyName: "Flexible",
        isRefundable: true,
        penaltyPercent: 50,
      },
    };
    const pending = {
      paymentId: 2,
      paymentMethod: "VNPAY",
      paymentStatus: "PENDING",
      amount: 1080000,
      currency: "VND",
    };
    let link = true;
    await page.route("https://sandbox.vnpayment.vn/**", (r) =>
      r.fulfill({ contentType: "text/html", body: "<h1>Sandbox fixture</h1>" }),
    );
    await page.route("**/api/v1/**", (r) => {
      let ep = canonicalFixturePath(new URL(r.request().url()).pathname).replace("/api/v1/", "");
      let data: any = {};
      if (ep === "auth/refresh")
        data = { user, accessToken: "fixture", expiresIn: 900 };
      else if (ep === "bookings/5") data = booking;
      else if (ep === "payments/booking/5/resume") {
        resumes++;
        data = {
          ...pending,
          paymentUrl: link
            ? "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?fixture=1"
            : null,
        };
      } else if (ep === "payments/booking/5")
        data = {
          bookingId: 5,
          attempts: {
            meta: { page: 0, totalPages: 1, totalElements: 1 },
            content: [pending],
          },
        };
      else if (ep === "payments") {
        creates++;
        return r.fulfill({ status: 409, json: { message: "must not create" } });
      }
      return r.fulfill({ json: { data } });
    });
    await page.goto(((process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006") + '/bookings/5'));
    await page
      .getByRole("button", { name: "Tiếp tục thanh toán", exact: true })
      .click();
    await page.getByRole("heading", { name: "Sandbox fixture" }).waitFor();
    assert.equal(creates, 0);
    assert.equal(resumes, 1);
    link = false;
    await page.goto(((process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006") + '/bookings/5'));
    await page
      .getByRole("button", { name: "Tiếp tục thanh toán", exact: true })
      .click();
    await page.getByText(/Chưa có liên kết thanh toán/).waitFor();
    assert.equal(creates, 0);
    assert.equal(resumes, 2);
    console.log(
      "PASS: existing PENDING URL resumed without new attempt; missing URL waits without duplicate",
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
