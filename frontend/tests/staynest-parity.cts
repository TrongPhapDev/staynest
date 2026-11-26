const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"),
  path = require("node:path");
const base = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13005";
const date = (n: number) =>
  new Date(Date.now() + n * 86400000).toISOString().slice(0, 10);
const meta = { page: 0, pageSize: 10, totalElements: 1, totalPages: 1 };
const property = {
  id: 7,
  name: "Chỗ nghỉ kiểm thử",
  city: "Đà Lạt",
  address: "Địa chỉ kiểm thử",
  description: "Mô tả cơ sở",
  latitude: 11.94,
  longitude: 108.44,
  starRating: 3,
};
const room = {
  id: 11,
  propertyId: 7,
  name: "Phòng đôi kiểm thử",
  description: "Chi tiết phòng kiểm thử",
  maxAdults: 2,
  maxChildren: 1,
  basePrice: 500000,
};
const rate = {
  id: 22,
  roomTypeId: 11,
  name: "Gói linh hoạt",
  referenceNightlyPrice: 500000,
  isRefundable: true,
  cancellationPolicy: {
    name: "Linh hoạt",
    freeCancelBeforeHours: 24,
    penaltyPercent: 50,
  },
};
const trip = new URLSearchParams({
  city: property.city,
  checkIn: date(1),
  checkOut: date(3),
  adults: "2",
  children: "0",
  rooms: "1",
});
const out = path.resolve(__dirname, "../test-results/staynest-parity");
fs.mkdirSync(out, { recursive: true });

(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const checks: string[] = [],
    errors: string[] = [],
    requests: string[] = [];
  const record = (text: string) => {
    checks.push(text);
    console.log(text);
  };
  const context = await fixtureContext(browser, {
    viewport: { width: 1440, height: 1000 },
  });
  const page = await context.newPage();
  page.on("pageerror", (e) => errors.push(e.message));
  const user = {
    id: 1,
    fullName: "Admin Test",
    email: "admin@example.test",
    role: "ADMIN",
    avatarUrl: null,
  };
  const booking = {
    id: 41,
    propertyId: 7,
    checkInDate: date(1),
    checkOutDate: date(3),
    checkInAt: date(1) + "T07:00:00Z",
    checkOutAt: date(3) + "T05:00:00Z",
    adults: 2,
    children: 0,
    contactName: "Khách Test",
    contactEmail: "guest@example.test",
    contactPhone: "0900000000",
    originalPrice: 1000000,
    discountAmount: 0,
    totalPrice: 1000000,
    currency: "VND",
    status: "PENDING",
    expiresAt: new Date(Date.now() + 900000).toISOString(),
    details: [
      {
        roomTypeId: 11,
        ratePlanId: 22,
        stayDate: date(1),
        quantity: 1,
        pricePerNight: 500000,
      },
    ],
    policySnapshot: {
      policyName: "Linh hoạt",
      freeCancelBeforeHours: 24,
      freeCancelDeadlineAt: date(0) + "T07:00:00Z",
      penaltyPercent: 50,
      isRefundable: true,
    },
  };
  await context.route("**/api/v1/**", (route) => {
    const url = new URL(route.request().url());
    requests.push(url.pathname + url.search);
    const endpoint = canonicalFixturePath(url.pathname).replace("/api/v1/", "");
    let data: unknown = { meta, content: [] };
    if (endpoint === "auth/refresh")
      data = { accessToken: "fixture-token", user: {...user, role: url.pathname.split("/")[4].toUpperCase()}, expiresIn: 900 };
    else if (endpoint.startsWith("reviews/property/"))
      data = {count:0,average:null,distribution:{1:0,2:0,3:0,4:0,5:0},reviews:{meta:{...meta,totalPages:0,totalElements:0},content:[]}};
    else if (endpoint.startsWith("reviews/eligible")) data = [];
    else if (endpoint === "admin/partners")
      data = {
        meta,
        content: [
          {
            id: 44,
            userId: 99,
            companyName: "Partner kiểm thử",
            status: "ACTIVE",
          },
        ],
      };
    else if ((endpoint === "partner/properties/mine" || endpoint === "admin/properties/mine"))
      data = { meta, content: [property] };
    else if (endpoint === "bookings/41") data = booking;
    else if (endpoint === "payments/booking/41")
      data = {
        bookingId: 41,
        acceptedPaymentId: null,
        attempts: {
          meta,
          content: [
            {
              paymentId: 51,
              paymentMethod: "VNPAY",
              paymentStatus: "REFUND_PENDING",
              amount: 1000000,
              refundAmount: 500000,
              refundReason: "LATE_PAYMENT",
              createdAt: new Date().toISOString(),
              paidAt: null,
              refundedAt: null,
            },
            {
              paymentId: 52,
              paymentMethod: "VNPAY",
              paymentStatus: "REFUND_FAILED",
              amount: 1000000,
              refundAmount: 500000,
              refundReason: "GUEST_CANCELLATION",
              createdAt: new Date().toISOString(),
              paidAt: null,
              refundedAt: null,
            },
          ],
        },
      };
    return route.fulfill({
      status: 200,
      contentType: "application/json",
      body: JSON.stringify({ data, message: "OK" }),
    });
  });
  await context.route("**/api/search?**", (route) =>
    route.fulfill({
      json: {
        data: {
          meta: { ...meta, totalElements: 0, totalPages: 0 },
          content: [],
        },
      },
    }),
  );
  await context.route("**/api/properties/7?**", (route) =>
    route.fulfill({ json: { property, rooms: { meta, content: [room] } } }),
  );
  await context.route("**/api/room-options/11?**", (route) =>
    route.fulfill({
      json: {
        rates: { meta, content: [rate] },
        availability: [
          { roomTypeId: 11, stayDate: date(1), roomsAvailable: 2 },
          { roomTypeId: 11, stayDate: date(2), roomsAvailable: 2 },
        ],
      },
    }),
  );
  try {
    await page.goto(`${base}/search?${trip}`);
    await page.getByText("Nhập khoảng giá của bạn", { exact: true }).click();
    await page.getByLabel("Giá tối thiểu (VND)").fill("900000");
    await page.getByLabel("Giá tối đa (VND)").fill("100000");
    await page.getByRole("button", { name: "Áp dụng khoảng giá" }).click();
    await page
      .getByRole("alert")
      .filter({ hasText: "giá tối thiểu" })
      .waitFor();
    assert(!new URL(page.url()).searchParams.has("minTotalPrice"));
    await page.getByLabel("Giá tối thiểu (VND)").fill("0");
    await page.getByLabel("Giá tối đa (VND)").fill("2500000");
    await page.getByRole("button", { name: "Áp dụng khoảng giá" }).click();
    await page.waitForURL("**minTotalPrice=0**");
    assert.equal(
      new URL(page.url()).searchParams.get("maxTotalPrice"),
      "2500000",
    );
    await page
      .getByRole("button", { name: "Xóa tất cả bộ lọc", exact: true })
      .click();
    await page.waitForURL((url) => !url.searchParams.has("minTotalPrice"));
    record("Budget range validates order, keeps zero and clears both min/max");

    await page.goto(`${base}/properties/7?${trip}`);
    await page
      .getByRole("button", { name: "Xem chi tiết loại phòng", exact: true })
      .click();
    const dialog = page.getByRole("dialog");
    await dialog.waitFor();
    assert.match(await dialog.innerText(), /Chi tiết phòng kiểm thử/);
    await page.keyboard.press("Escape");
    await dialog.waitFor({ state: "hidden" });
    assert.equal(
      await page.evaluate(() => document.activeElement?.textContent),
      "Xem chi tiết loại phòng",
    );
    await page
      .getByRole("button", { name: "Xem trên bản đồ", exact: true })
      .click();
    await dialog.waitFor();
    assert.equal(
      await dialog.getByRole("link").getAttribute("target"),
      "_blank",
    );
    await page.keyboard.press("Escape");
    await page
      .getByRole("button", {
        name: "Xem điều kiện gói Gói linh hoạt",
        exact: true,
      })
      .click();
    await dialog.waitFor();
    assert.match(await dialog.innerText(), /24 giờ/);
    await page.keyboard.press("Escape");
    record("Room/map/policy dialogs open, close by Escape and restore focus");
    await page
      .getByRole("button", { name: "Chọn gói này", exact: true })
      .click();
    await page
      .getByRole("heading", { name: `Đã chọn ${room.name}`, exact: true })
      .waitFor();
    const form = page.locator(".detail-search-bar");
    await form
      .getByRole("button", { name: "Cập nhật", exact: true })
      .click();
    assert(new URL(page.url()).pathname === "/properties/7");
    await form.locator(".guest-trigger").click();
    await form
      .getByRole("button", { name: "Tăng trẻ em", exact: true })
      .click();
    await form
      .getByRole("button", { name: "Cập nhật", exact: true })
      .click();
    await page.waitForURL((url) => url.searchParams.get("children") === "1");
    await page
      .getByRole("heading", { name: `Đã chọn ${room.name}`, exact: true })
      .waitFor({ state: "hidden" });
    await form.getByLabel("Điểm đến", { exact: true }).fill("Đà Nẵng");
    await form
      .getByRole("button", { name: "Cập nhật", exact: true })
      .click();
    await page.waitForURL("**/search?**");
    assert.equal(new URL(page.url()).searchParams.get("city"), "Đà Nẵng");
    record(
      "Property trip edit stays on property; changing city returns to search",
    );

    await page.goto(`${base}/admin/properties`);
    const partnerFilterResponse = page.waitForResponse(
      (response) =>
        response.url().includes("admin/properties?") &&
        response.url().includes("partnerId=44"),
    );
    await page.getByLabel("Đối tác sở hữu").selectOption("44");
    await partnerFilterResponse;
    await page.goto(`${base}/admin/bookings`);
    const propertyFilterResponse = page.waitForResponse(
      (response) =>
        response.url().includes("/bookings?") &&
        response.url().includes("propertyId=7"),
    );
    await Promise.all([
      propertyFilterResponse,
      page.getByLabel("Chỗ nghỉ").selectOption("7"),
    ]);
    record("Admin Partner/property filters send backend-supported IDs");
    await page.goto(`${base}/bookings/41`);
    await page
      .getByRole("heading", { name: "Tổng tiền chính thức", exact: true })
      .waitFor();
    assert.deepEqual(
      await page
        .getByLabel("Cổng thanh toán")
        .locator("option")
        .allTextContents(),
      ["VNPAY"],
    );
    const pendingRow = page.getByRole("row").filter({ hasText: "#51" });
    await pendingRow.waitFor();
    assert.equal(
      await pendingRow
        .getByRole("button", { name: "Thử hoàn tiền lại" })
        .count(),
      0,
    );
    assert.equal(
      await page
        .getByRole("row")
        .filter({ hasText: "#52" })
        .getByRole("button", { name: "Thử hoàn tiền lại" })
        .count(),
      0,
    );
    assert.match(await pendingRow.innerText(), /Tiền đến sau hạn giữ phòng/);
    assert.match(await pendingRow.innerText(), /chưa xác nhận tiền đã hoàn/);
    assert.match(await page.getByRole("row").filter({ hasText: "#52" }).innerText(), /Do hủy đặt phòng/);
    record(
      "Only VNPAY selectable; refund obligation/history retained without automatic retry",
    );
    for (const width of [390, 768, 1440]) {
      await page.setViewportSize({ width, height: 950 });
      await page.goto(`${base}/properties/7?${trip}`);
      await page.getByRole("button", { name: "Xem trên bản đồ" }).click();
      await dialog.waitFor();
      assert(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth + 1,
        ),
      );
      await page.screenshot({
        path: path.join(out, `property-${width}.png`),
        fullPage: true,
      });
      await page.keyboard.press("Escape");
    }
    record("Property and modal fit 390/768/1440px without horizontal overflow");
    assert.deepEqual(errors, []);
    fs.writeFileSync(
      path.join(out, "report.json"),
      JSON.stringify({ status: "PASS", checks, errors }, null, 2),
    );
    console.log(JSON.stringify({ status: "PASS", checks }, null, 2));
  } catch (error) {
    console.log("REQUESTS", requests);
    await page.screenshot({ path: path.join(out, "failure.png") });
    throw error;
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
