const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:3000";
const output = path.resolve(__dirname, "../test-results");
fs.mkdirSync(output, { recursive: true });
const meta = { page: 0, pageSize: 10, totalElements: 1, totalPages: 1 };
const paged = (content) => ({
  meta: {
    ...meta,
    totalElements: content.length,
    totalPages: content.length ? 1 : 0,
  },
  content,
});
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
const guest = {
  id: 1,
  fullName: "Khách Fixture",
  email: "guest@example.test",
  role: "GUEST",
  avatarUrl: null,
};
const property = {
  id: 7,
  partnerId: 2,
  name: "Cơ sở kiểm thử riêng",
  city: "Đà Lạt",
  address: "Địa chỉ fixture",
  propertyType: "HOTEL",
  description: "Dữ liệu test browser, không ghi database",
  status: "ACTIVE",
};
const room = {
  id: 11,
  propertyId: 7,
  name: "Phòng kiểm thử",
  description: "Mô tả phòng",
  maxAdults: 2,
  maxChildren: 0,
  basePrice: 700000,
  status: "ACTIVE",
};
const rate = {
  id: 22,
  roomTypeId: 11,
  name: "Gói linh hoạt",
  cancellationPolicyId: 3,
  referenceNightlyPrice: 735000,
  priceModifierPercent: 5,
  isRefundable: true,
  status: "ACTIVE",
};
const booking = {
  id: 41,
  propertyId: 7,
  checkInDate: date(1),
  checkOutDate: date(2),
  checkInAt: date(1) + "T07:00:00Z",
  checkOutAt: date(2) + "T05:00:00Z",
  adults: 2,
  children: 0,
  contactName: guest.fullName,
  contactEmail: guest.email,
  contactPhone: "0900000000",
  originalPrice: 735000,
  discountAmount: 0,
  totalPrice: 735000,
  currency: "VND",
  status: "PENDING",
  expiresAt: new Date(Date.now() + 900000).toISOString(),
  details: [
    {
      roomTypeId: 11,
      ratePlanId: 22,
      stayDate: date(1),
      quantity: 1,
      pricePerNight: 735000,
    },
  ],
  policySnapshot: {
    policyName: "Chính sách snapshot",
    freeCancelBeforeHours: 24,
    freeCancelDeadlineAt: date(0) + "T07:00:00Z",
    penaltyPercent: 50,
    isRefundable: true,
  },
};

async function fixture(browser, role = "GUEST", authenticated = true) {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 1100 },
  });
  const page = await context.newPage();
  const state = {
    user: { ...guest, role },
    authenticated,
    refreshes: 0,
    booking: { ...booking },
    bookingRequests: [],
    paymentRequests: [],
    inventoryWrites: [],
    mutations: [],
    firstBookingError: false,
    paymentFailed: false,
    inventoryConflict: false,
    expired: false,
    errors: [],
  };
  page.on("pageerror", (e) => state.errors.push(e.message));
  page.on("dialog", (d) => d.accept());
  await page.route("**/api/v1/**", async (route) => {
    const request = route.request(),
      url = new URL(request.url()),
      endpoint = url.pathname.replace("/api/v1/", ""),
      method = request.method();
    const body = request.postDataJSON();
    const respond = (data, status = 200, message = "OK") =>
      route.fulfill({
        status,
        contentType: "application/json",
        body: JSON.stringify({ statusCode: status, data, message }),
      });
    if (endpoint === "auth/refresh") {
      state.refreshes++;
      await new Promise((r) => setTimeout(r, 60));
      return state.authenticated
        ? respond({
            user: state.user,
            accessToken: state.expired ? "new-token" : "fixture-token",
            expiresIn: 900,
          })
        : respond(null, 401, "Chưa đăng nhập");
    }
    if (endpoint === "auth/login") {
      if (body.password === "wrong")
        return respond(null, 401, "Email hoặc mật khẩu không đúng");
      state.authenticated = true;
      return respond({
        user: state.user,
        accessToken: "fixture-token",
        expiresIn: 900,
      });
    }
    if (endpoint === "auth/register")
      return respond(
        { id: 1, fullName: body.fullName, email: body.email, role: "GUEST" },
        201,
      );
    if (endpoint === "auth/logout") {
      state.authenticated = false;
      return respond(null);
    }
    if (
      state.expired &&
      request.headers().authorization !== "Bearer new-token"
    ) {
      await new Promise((resolve) =>
        setTimeout(
          resolve,
          endpoint.startsWith("properties/")
            ? 20
            : endpoint.startsWith("room-types/")
              ? 180
              : 350,
        ),
      );
      return respond(null, 401, "Hết hạn");
    }
    if (endpoint === "properties/7") return respond(property);
    if (endpoint === "properties/mine/7") return respond(property);
    if (endpoint === "room-types/11") return respond(room);
    if (endpoint === "rate-plans/22") return respond(rate);
    if (endpoint === "bookings" && method === "POST") {
      state.bookingRequests.push({
        key: request.headers()["idempotency-key"],
        body,
      });
      if (state.firstBookingError && state.bookingRequests.length === 1)
        return respond(null, 503, "Fixture timeout, hãy thử lại");
      return respond(state.booking, 201);
    }
    if (endpoint === "bookings/41" && method === "GET")
      return respond(state.booking);
    if (endpoint === "bookings/41/cancel") {
      state.mutations.push({ endpoint, body });
      state.booking = {
        ...state.booking,
        status: "CANCELLED",
        expiresAt: null,
      };
      return respond({ bookingId: 41, status: "CANCELLED" });
    }
    if (/bookings\/41\/(check-in|complete|no-show)/.test(endpoint)) {
      state.mutations.push({ endpoint, body });
      state.booking = {
        ...state.booking,
        status: endpoint.endsWith("check-in")
          ? "CHECKED_IN"
          : endpoint.endsWith("complete")
            ? "COMPLETED"
            : "NO_SHOW",
      };
      return respond({ id: 41, status: state.booking.status });
    }
    if (endpoint === "payments" && method === "POST") {
      state.paymentRequests.push({
        key: request.headers()["idempotency-key"],
        body,
      });
      return respond(
        {
          paymentId: 81,
          bookingId: 41,
          amount: 735000,
          paymentStatus: "PENDING",
          paymentUrl: null,
        },
        202,
      );
    }
    if (endpoint === "payments/booking/41")
      return respond({
        bookingId: 41,
        bookingStatus: state.booking.status,
        acceptedPaymentId: null,
        attempts: paged(
          state.paymentFailed
            ? [
                {
                  paymentId: 81,
                  paymentMethod: "VNPAY",
                  paymentStatus: "FAILED",
                  amount: 735000,
                  refundAmount: 0,
                  createdAt: new Date().toISOString(),
                  paidAt: null,
                },
              ]
            : [],
        ),
      });
    if (
      endpoint === "bookings/my" ||
      endpoint === "bookings/property/7" ||
      endpoint === "bookings"
    )
      return respond(paged([state.booking]));
    if (endpoint === "properties/mine") return respond(paged([property]));
    if (endpoint === "room-types/mine") return respond(paged([room]));
    if (endpoint === "rate-plans/mine") return respond(paged([rate]));
    if (
      (endpoint === "cancellation-policies" && method === "GET") ||
      endpoint === "admin/cancellation-policies"
    )
      return respond(
        paged([
          {
            id: 3,
            name: "Chính sách linh hoạt",
            status: "ACTIVE",
            freeCancelBeforeHours: 24,
            penaltyPercent: 50,
          },
        ]),
      );
    if (endpoint === "availability/mine")
      return respond([
        {
          id: 1,
          roomTypeId: 11,
          stayDate: date(0),
          totalRooms: 5,
          reservedRooms: 1,
          roomsAvailable: 4,
          priceOverride: null,
          version: 9,
        },
      ]);
    if (endpoint === "availability/bulk") {
      state.inventoryWrites.push(body);
      return state.inventoryConflict
        ? respond(null, 409, "Fixture version cũ")
        : respond([]);
    }
    if (endpoint === "admin/stats")
      return respond({
        grossPaid: 1000000,
        refundsPaid: 200000,
        netCollected: 800000,
        statusAsOf: new Date().toISOString(),
        bookingCountByStatus: { PENDING: 2, CONFIRMED: 3, CANCELLED: 1 },
      });
    if (endpoint === "partners" && method === "GET")
      return respond(
        paged([
          {
            id: 2,
            userId: 2,
            companyName: "Công ty fixture",
            status: "ACTIVE",
          },
        ]),
      );
    if (endpoint === "admin/properties")
      return respond(
        paged([
          {
            property: { ...property, status: "PENDING" },
            moderationNote: null,
          },
        ]),
      );
    if (method !== "GET") {
      state.mutations.push({ endpoint, method, body });
      return respond({ id: 99, ...body }, method === "POST" ? 201 : 200);
    }
    return respond(null, 404, "Fixture endpoint chưa khai báo: " + endpoint);
  });
  return { context, page, state };
}

(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const checks = [];
  try {
    {
      const { context, page, state } = await fixture(browser, "GUEST", false);
      await page.goto(root + "/bookings");
      await page.waitForURL("**/login?next=*");
      await page.getByLabel("Email", { exact: true }).fill(guest.email);
      await page.getByLabel("Mật khẩu", { exact: true }).fill("wrong");
      await page
        .getByRole("button", { name: "Đăng nhập", exact: true })
        .click();
      await page
        .getByRole("alert")
        .filter({ hasText: "Email hoặc mật khẩu không đúng" })
        .waitFor();
      await page
        .getByLabel("Mật khẩu", { exact: true })
        .fill("FixturePass123!");
      await page
        .getByRole("button", { name: "Đăng nhập", exact: true })
        .click();
      await page.waitForURL(root + "/bookings");
      await page.getByRole("heading", { name: "Đơn phòng của tôi" }).waitFor();
      await page.screenshot({
        path: path.join(output, "guest-bookings.png"),
        fullPage: true,
      });
      assert.equal(
        await page.evaluate(() => Object.keys(localStorage).length),
        0,
      );
      checks.push(
        "Protected route → login error → successful return; no tokens in localStorage",
      );
      await page.goto(root + "/admin");
      await page
        .getByRole("heading", { name: "Bạn không có quyền vào khu vực này" })
        .waitFor();
      checks.push("GUEST cannot render Admin portal");
      assert.deepEqual(state.errors, []);
      await context.close();
    }
    {
      const { context, page, state } = await fixture(browser, "GUEST", false);
      await page.goto(root + "/register");
      await page.getByLabel("Họ và tên", { exact: true }).fill(guest.fullName);
      await page.getByLabel("Email", { exact: true }).fill(guest.email);
      await page
        .getByLabel("Mật khẩu", { exact: true })
        .fill("FixturePass123!");
      await page
        .getByLabel("Nhập lại mật khẩu", { exact: true })
        .fill("Different123!");
      await page.getByRole("button", { name: "Đăng ký & tiếp tục" }).click();
      await page
        .getByRole("alert")
        .filter({ hasText: "Hai mật khẩu chưa khớp" })
        .waitFor();
      await page
        .getByLabel("Nhập lại mật khẩu", { exact: true })
        .fill("FixturePass123!");
      await page.getByRole("button", { name: "Đăng ký & tiếp tục" }).click();
      await page.waitForURL(root + "/bookings");
      checks.push(
        "Register validation and login after successful registration",
      );
      assert.deepEqual(state.errors, []);
      await context.close();
    }
    {
      const { context, page, state } = await fixture(browser);
      state.firstBookingError = true;
      const query = new URLSearchParams({
        propertyId: "7",
        roomTypeId: "11",
        ratePlanId: "22",
        city: "Đà Lạt",
        checkIn: date(1),
        checkOut: date(2),
        adults: "2",
        children: "0",
        rooms: "1",
        draft: "workflow-test",
      });
      await page.goto(`${root}/checkout?${query}`);
      await page
        .getByLabel("Số điện thoại", { exact: true })
        .fill("0900000000");
      await page
        .getByRole("button", { name: "Tạo đơn & xem tổng tiền" })
        .click();
      await page
        .getByRole("alert")
        .filter({ hasText: "Fixture timeout" })
        .waitFor();
      assert(
        await page
          .getByLabel("Số điện thoại", { exact: true })
          .evaluate((el) => el.readOnly),
      );
      await page.getByRole("button", { name: "Thử lại cùng yêu cầu" }).click();
      await page.waitForURL(root + "/bookings/41");
      await page
        .getByRole("heading", { name: "Đơn phòng #41", exact: true })
        .waitFor();
      assert.equal(state.bookingRequests.length, 2);
      assert.equal(state.bookingRequests[0].key, state.bookingRequests[1].key);
      assert.deepEqual(
        state.bookingRequests[0].body,
        state.bookingRequests[1].body,
      );
      assert.equal(state.bookingRequests[0].body.contactPhone, "0900000000");
      checks.push(
        "Checkout timeout retry preserves idempotency key and contact payload",
      );
      await page
        .getByRole("button", { name: "Tiếp tục thanh toán", exact: true })
        .click();
      await page
        .getByRole("status")
        .filter({ hasText: "Chưa có liên kết thanh toán" })
        .waitFor();
      await page
        .getByRole("button", { name: "Tiếp tục thanh toán", exact: true })
        .click();
      await page.waitForTimeout(150);
      assert.equal(state.paymentRequests[0].key, state.paymentRequests[1].key);
      assert.equal(
        await page.locator(".booking-title .status-badge").innerText(),
        "Đang chờ",
      );
      checks.push(
        "Uncertain payment retries same key and never marks booking paid",
      );
      state.paymentFailed = true;
      await page.reload();
      await page
        .getByRole("button", {
          name: "Bắt đầu lần thanh toán mới",
          exact: true,
        })
        .click();
      await page.waitForTimeout(150);
      assert.notEqual(
        state.paymentRequests[2].key,
        state.paymentRequests[1].key,
      );
      checks.push(
        "Only server-confirmed FAILED attempt permits a deliberate new payment key",
      );
      state.paymentFailed = false;
      await page
        .getByRole("button", { name: "Yêu cầu hủy đơn", exact: true })
        .click();
      await page
        .getByLabel("Lý do hủy", { exact: true })
        .fill("Thay đổi lịch trình");
      await page
        .getByRole("button", { name: "Xác nhận hủy đơn", exact: true })
        .click();
      await page
        .locator(".booking-title .status-badge")
        .filter({ hasText: "Đã hủy" })
        .waitFor();
      assert.equal(state.mutations.at(-1).body.reason, "Thay đổi lịch trình");
      checks.push("Cancel requires reason and uses server status");
      assert.deepEqual(state.errors, []);
      await context.close();
    }
    {
      const { context, page, state } = await fixture(browser);
      await page.route("**/api/properties/7?**", (route) =>
        route.fulfill({
          contentType: "application/json",
          body: JSON.stringify({ property, rooms: paged([room]) }),
        }),
      );
      await page.route("**/api/room-options/11?**", (route) =>
        route.fulfill({
          contentType: "application/json",
          body: JSON.stringify({
            rates: paged([
              {
                ...rate,
                cancellationPolicy: {
                  name: "Linh hoạt",
                  freeCancelBeforeHours: 24,
                  penaltyPercent: 50,
                },
              },
            ]),
            availability: [
              { roomTypeId: 11, stayDate: date(1), roomsAvailable: 5 },
            ],
          }),
        }),
      );
      await page.goto(
        `${root}/properties/7?checkIn=${date(1)}&checkOut=${date(2)}&adults=2&children=0&rooms=1`,
      );
      await page.locator(".account-menu summary").waitFor();
      await page
        .getByRole("button", { name: "Xem gói giá", exact: true })
        .click();
      await page
        .getByRole("button", { name: "Chọn gói này", exact: true })
        .click();
      state.expired = true;
      await page.getByRole("link", { name: "Tiếp tục đặt phòng →" }).click();
      await page
        .getByRole("button", { name: "Tạo đơn & xem tổng tiền" })
        .waitFor();
      for (
        let attempt = 0;
        attempt < 30 &&
        (await page
          .getByRole("button", { name: "Tạo đơn & xem tổng tiền" })
          .isDisabled());
        attempt++
      )
        await page.waitForTimeout(50);
      assert(
        await page
          .getByRole("button", { name: "Tạo đơn & xem tổng tiền" })
          .isEnabled(),
      );
      assert.equal(state.refreshes, 2);
      checks.push(
        "Three staggered 401 responses reuse one refresh, including late old-token responses",
      );
      assert.deepEqual(state.errors, []);
      await context.close();
    }
    {
      const { context, page, state } = await fixture(browser, "PARTNER");
      await page.goto(root + "/partner");
      await page
        .getByRole("heading", { name: property.name, exact: true })
        .waitFor();
      await page.getByRole("button", { name: "+ Thêm chỗ nghỉ" }).click();
      await page
        .getByLabel("Tên chỗ nghỉ *", { exact: true })
        .fill("Cơ sở mới fixture");
      await page.getByLabel("Thành phố *", { exact: true }).fill("Đà Lạt");
      await page
        .getByLabel("Địa chỉ *", { exact: true })
        .fill("Địa chỉ fixture");
      await page
        .getByRole("button", { name: "Lưu thông tin", exact: true })
        .click();
      await page.waitForTimeout(150);
      const create = state.mutations.find(
        (row) => row.endpoint === "properties",
      );
      assert(create);
      assert(!("partnerId" in create.body));
      checks.push("PARTNER creates property without impersonating partnerId");
      await page.goto(root + "/partner/inventory?propertyId=7&roomTypeId=11");
      await page.getByLabel(`Tổng phòng ${date(0)}`, { exact: true }).fill("6");
      state.inventoryConflict = true;
      await page.getByRole("button", { name: "Lưu 1 ngày đã chỉnh" }).click();
      await page
        .getByRole("alert")
        .filter({ hasText: "Dữ liệu đã thay đổi" })
        .waitFor();
      assert.equal(state.inventoryWrites[0].items[0].expectedVersion, 9);
      assert(
        await page
          .getByRole("button", { name: "Lưu 1 ngày đã chỉnh" })
          .isDisabled(),
      );
      checks.push(
        "Inventory carries expectedVersion and blocks overwrite after 409",
      );
      state.inventoryConflict = false;
      await page
        .getByRole("button", { name: "Tải lại & bỏ thay đổi cũ" })
        .click();
      await page.getByLabel(`Tổng phòng ${date(0)}`, { exact: true }).fill("7");
      await page.getByRole("button", { name: "Lưu 1 ngày đã chỉnh" }).click();
      await page
        .getByRole("status")
        .filter({ hasText: "Đã lưu 1 ngày" })
        .waitFor();
      checks.push(
        "Reload and deliberate inventory retry recover from conflict",
      );
      await page.setViewportSize({ width: 390, height: 844 });
      await page.screenshot({
        path: path.join(output, "partner-inventory-mobile.png"),
        fullPage: true,
      });
      assert(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth,
        ),
      );
      checks.push(
        "Partner inventory mobile scrolls table without page overflow",
      );
      assert.deepEqual(state.errors, []);
      await context.close();
    }
    {
      const { context, page, state } = await fixture(browser, "ADMIN");
      await page.goto(root + "/admin");
      await page
        .getByRole("heading", { name: "Bảng điều khiển StayNest" })
        .waitFor();
      await page
        .locator(".metric")
        .first()
        .getByText("1.000.000", { exact: false })
        .waitFor();
      await page.screenshot({
        path: path.join(output, "admin-dashboard.png"),
        fullPage: true,
      });
      checks.push("Admin dashboard renders server metrics");
      await page.goto(root + "/admin/properties");
      await page.getByRole("button", { name: "Từ chối", exact: true }).click();
      await page
        .getByLabel("Lý do từ chối", { exact: true })
        .fill("Bổ sung địa chỉ");
      await page
        .getByRole("button", { name: "Xác nhận từ chối", exact: true })
        .click();
      await page.waitForTimeout(150);
      assert(
        state.mutations.some(
          (row) =>
            row.endpoint === "admin/properties/7/reject" &&
            row.body.reason === "Bổ sung địa chỉ",
        ),
      );
      checks.push("Admin rejection sends reason to moderation API");
      await page.goto(root + "/admin/partners");
      await page.getByRole("button", { name: "+ Thêm đối tác" }).click();
      await page.getByLabel(/Mã tài khoản người dùng/).fill("12");
      await page
        .getByLabel("Tên công ty *", { exact: true })
        .fill("Đối tác fixture");
      await page
        .getByRole("button", { name: "Lưu thông tin", exact: true })
        .click();
      await page.waitForTimeout(150);
      assert(
        state.mutations.some(
          (row) => row.endpoint === "partners" && row.body.userId === 12,
        ),
      );
      checks.push("Admin Partner form sends typed userId and companyName");
      await page.setViewportSize({ width: 390, height: 844 });
      await page.goto(root + "/admin");
      await page.waitForTimeout(250);
      await page.screenshot({
        path: path.join(output, "admin-mobile.png"),
        fullPage: true,
      });
      assert(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth,
        ),
      );
      checks.push("Admin portal responsive without horizontal page overflow");
      assert.deepEqual(state.errors, []);
      await context.close();
    }
    {
      const { context, page, state } = await fixture(browser, "PARTNER");
      state.booking = {
        ...state.booking,
        status: "CONFIRMED",
        expiresAt: null,
      };
      await page.goto(root + "/bookings/41");
      await page
        .getByRole("button", { name: "Xác nhận khách nhận phòng", exact: true })
        .click();
      await page
        .getByRole("button", { name: "Hoàn tất lưu trú", exact: true })
        .click();
      await page
        .locator(".booking-title .status-badge")
        .filter({ hasText: "Hoàn tất" })
        .waitFor();
      assert(
        state.mutations.some((row) => row.endpoint === "bookings/41/check-in"),
      );
      assert(
        state.mutations.some((row) => row.endpoint === "bookings/41/complete"),
      );
      checks.push(
        "Owning Partner check-in and complete follow server state transitions",
      );
      assert.deepEqual(state.errors, []);
      await context.close();
    }
    {
      const { context, page, state } = await fixture(browser, "PARTNER");
      state.booking = {
        ...state.booking,
        status: "CONFIRMED",
        expiresAt: null,
      };
      await page.goto(root + "/bookings/41");
      await page
        .getByRole("button", { name: "Xác nhận khách không đến", exact: true })
        .click();
      await page
        .locator(".booking-title .status-badge")
        .filter({ hasText: "Khách không đến" })
        .waitFor();
      checks.push("Owning Partner no-show uses server result");
      assert.deepEqual(state.errors, []);
      await context.close();
    }
    console.log(JSON.stringify({ status: "PASS", checks }, null, 2));
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
