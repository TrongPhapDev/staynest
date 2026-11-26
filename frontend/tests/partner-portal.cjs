const { chromium } = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const { canonicalFixturePath } = require("./support/fixture-context.cts");

const base = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006";
const output = "test-results/partner-portal";
fs.mkdirSync(output, { recursive: true });
const day = new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Ho_Chi_Minh" }).format(new Date());
const property = { id: 7, name: "Khách sạn Biển Xanh", city: "Đà Nẵng", status: "ACTIVE" };
const pageOf = content => ({ meta: { page: 0, pageSize: 15, totalPages: 1, totalElements: content.length }, content });

async function fixture(browser, role) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 950 }, locale: "vi-VN" });
  const calls = [];
  let signed = false;
  let response = null;
  const user = { id: 2, fullName: "StayNest", email: "fixture@example.test", role };
  await context.route("**/api/**", async route => {
    const request = route.request();
    const url = new URL(request.url());
    const path = canonicalFixturePath(url.pathname);
    calls.push({ url, method: request.method(), body: request.postData() });
    let data = pageOf([]);
    let status = 200;
    if (path.endsWith("/auth/login")) { signed = true; data = { accessToken: "fixture", user }; }
    else if (path.endsWith("/auth/logout")) { signed = false; data = null; }
    else if (/\/auth\/(refresh|session|me)$/.test(path)) {
      status = signed ? 200 : 401;
      data = signed ? (path.endsWith("/me") ? user : { accessToken: "fixture", user }) : null;
    } else if (path.endsWith("/properties/mine")) data = pageOf([property]);
    else if (path.endsWith("/properties/mine/7")) data = property;
    else if (path.endsWith("/performance")) {
      data = {
        propertyName: property.name, today: day, roomTypes: 1, capacityToday: 5,
        arrivalsToday: 1, departuresToday: 2, roomNights: 6, sales: 600000,
        received: 540000, averageNight: 100000, statuses: { CONFIRMED: 2, CANCELLED: 1 },
        days: [{ date: day, bookings: 3, sales: 600000, capacity: 5, held: 2 }],
      };
    } else if (path.endsWith("/bookings/property/7")) {
      data = pageOf([{ id: 11, propertyId: 7, status: "CONFIRMED", checkInDate: day,
        checkOutDate: new Date(Date.parse(`${day}T00:00:00Z`) + 86400000).toISOString().slice(0, 10),
        adults: 2, children: 0, totalPrice: 600000 }]);
    } else if (path.endsWith("/room-types/mine")) data = pageOf([{ id: 4, propertyId: 7, name: "Phòng đôi", basePrice: 100000 }]);
    else if (path.endsWith("/availability/mine")) data = [{ stayDate: day, totalRooms: 5, roomsAvailable: 3, reservedRooms: 2, priceOverride: 100000, version: 3 }];
    else if (path.endsWith("/availability/bulk")) data = [];
    else if (path.endsWith("/reviews/19/response")) { response = request.postDataJSON().response; data = null; }
    else if (path.includes("/reviews/property/7")) data = {
      average: 5, count: 1, distribution: { 5: 1 }, reviews: pageOf([
        { id: 19, bookingId: 11, author: "Khách đã lưu trú", rating: 5, comment: "Phòng sạch.",
          createdAt: day, checkIn: day, checkOut: day, ownerResponse: response, version: response ? 2 : 1 },
      ]),
    };
    else if (path.endsWith("/admin/stats")) data = { grossPaid: 0, refundsPaid: 0, netCollected: 0, statusAsOf: day, bookingCountByStatus: {} };
    else if (path.endsWith("/experience")) data = { rooms: [], photos: [], amenities: [] };
    else if (path.endsWith("/amenities")) data = [];
    await route.fulfill({ status, json: { statusCode: status, data, message: status === 401 ? "Cần đăng nhập" : "OK" } });
  });
  return { context, page: await context.newPage(), calls };
}

async function login(page, role) {
  await page.getByRole("heading", { name: role === "PARTNER" ? "Đăng nhập đối tác" : "Đăng nhập quản trị" }).waitFor();
  await page.getByLabel("Email", { exact: true }).fill("fixture@example.test");
  await page.getByLabel("Mật khẩu", { exact: true }).fill("Password123!");
  await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
}

(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    const { page, calls } = await fixture(browser, "PARTNER");
    await page.goto(base + "/partner");
    await login(page, "PARTNER");
    await page.waitForURL("**/partner/overview");
    await page.getByRole("heading", { name: property.name }).waitFor();
    await page.getByRole("navigation", { name: "Thanh điều hướng đối tác" }).waitFor();
    assert.equal(await page.locator(".partner-summary-card").count(), 2);
    await page.getByLabel("Khoảng thời gian báo cáo").selectOption("7");
    await page.getByRole("link", { name: /Giá & phòng trống/ }).first().waitFor();
    assert.ok(calls.some(({ url }) => url.pathname.endsWith("/performance") && (Date.parse(url.searchParams.get("to")) - Date.parse(url.searchParams.get("from"))) / 86400000 === 6));
    await page.getByRole("img", { name: "Biểu đồ tỷ lệ phòng đã được giữ theo ngày" }).waitFor();
    assert.equal(await page.locator(".partner-occupancy-chart").count(), 1);
    await page.evaluate(() => window.scrollTo({ top: 0, behavior: "instant" }));
    await page.screenshot({ path: output + "/overview-desktop.png", fullPage: true });

    await page.getByRole("link", { name: "Đặt phòng", exact: true }).click();
    await page.waitForURL("**/partner/bookings?propertyId=7");
    await page.getByRole("heading", { name: "Đơn đặt phòng" }).waitFor();
    await page.getByRole("button", { name: "Chờ nhận phòng", exact: true }).click();
    await page.getByRole("cell", { name: "#11" }).waitFor();
    assert.ok(calls.some(({ url }) => url.pathname.endsWith("/bookings/property/7") && url.searchParams.get("status") === "CONFIRMED"));
    await page.getByLabel("Mã đơn hoặc tên khách").fill("Khách Demo");
    await page.getByLabel("Ngày nhận phòng").fill(day);
    await page.getByLabel("Ngày trả phòng").fill(day);
    await page.getByRole("button", { name: "Tìm đơn", exact: true }).click();
    await page.getByRole("cell", { name: "#11" }).waitFor();
    assert.ok(calls.some(({ url }) => url.pathname.endsWith("/bookings/property/7") && url.searchParams.get("keyword") === "Khách Demo" && url.searchParams.get("arrival") === day && url.searchParams.get("departure") === day));
    await page.screenshot({ path: output + "/bookings-desktop.png", fullPage: true });

    await page.goto(base + "/partner/properties?propertyId=7");
    await page.getByRole("heading", { name: "Chỗ nghỉ của bạn" }).waitFor();
    await page.getByRole("link", { name: "Quản lý chỗ nghỉ" }).first().waitFor();

    await page.goto(base + "/partner/inventory?propertyId=7&roomTypeId=4");
    await page.getByRole("heading", { name: "Lịch giá và phòng trống" }).waitFor();
    await page.getByLabel(`Tổng phòng ${day}`).fill("6");
    await page.getByRole("button", { name: "Lưu 1 ngày đã chỉnh" }).click();
    await page.getByText("Đã lưu 1 ngày. Đang tải lại lịch.").waitFor();
    const save = calls.find(({ url, method }) => url.pathname.endsWith("/availability/bulk") && method === "PUT");
    assert.deepEqual(JSON.parse(save.body).items, [{ stayDate: day, totalRooms: 6, priceOverride: 100000, expectedVersion: 3 }]);

    await page.goto(base + "/partner/overview");
    await page.setViewportSize({ width: 360, height: 820 });
    await page.getByRole("heading", { name: property.name }).waitFor();
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1));
    await page.screenshot({ path: output + "/overview-mobile.png", fullPage: true });
    await page.getByRole("button", { name: "Mở menu quản lý" }).click();
    await page.getByRole("dialog").getByRole("link", { name: "Đánh giá", exact: true }).click();
    await page.getByRole("heading", { name: "Đánh giá từ khách lưu trú" }).waitFor();
    await page.getByRole("combobox", { name: "Điểm đánh giá" }).selectOption("5");
    await page.getByRole("button", { name: "Phản hồi khách" }).click();
    await page.getByLabel("Phản hồi", { exact: true }).fill("Cảm ơn bạn đã lưu trú.");
    await page.getByRole("button", { name: "Lưu phản hồi" }).click();
    await page.getByText("Cảm ơn bạn đã lưu trú.").waitFor();
    const reply = calls.find(({ url, method }) => url.pathname.endsWith("/reviews/19/response") && method === "PATCH");
    assert.equal(JSON.parse(reply.body).version, 1);
    await page.getByRole("button", { name: "Mở menu quản lý" }).click();
    await page.getByRole("dialog").getByRole("link", { name: "Tài khoản", exact: true }).click();
    await page.getByRole("heading", { name: "Tài khoản StayNest" }).waitFor();
    await page.goto(base + "/partner/properties/7");
    await page.getByRole("link", { name: "Ảnh và tiện nghi" }).click();
    await page.getByRole("heading", { name: "Ảnh, tiện nghi & thông tin phòng" }).waitFor();
    assert.equal(new URL(page.url()).hash, "#noi-dung-co-so");

    const admin = await fixture(browser, "ADMIN");
    await admin.page.goto(base + "/admin/login");
    await login(admin.page, "ADMIN");
    await admin.page.locator(".workspace-admin .portal-nav").first().waitFor();
    assert.equal(await page.locator(".workspace-partner").count(), 1);
    console.log("PASS Partner portal shell, real report fixture, reservation filters, inventory save, mobile, reviews, property content and Admin shell");
    await admin.context.close();
  } finally {
    await browser.close();
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
