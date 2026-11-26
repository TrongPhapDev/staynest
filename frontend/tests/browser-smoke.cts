const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const path = require("node:path");
const fs = require("node:fs");
const baseUrl = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:3000";
const outputDir = path.resolve(__dirname, "../test-results");
fs.mkdirSync(outputDir, { recursive: true });

(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const page = await fixturePage(browser, {
    viewport: { width: 1440, height: 1100 },
  });
  await page.route("**/api/v1/auth/*/refresh", route => route.fulfill({status:401,contentType:"application/json",body:JSON.stringify({statusCode:401,data:null})}));
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  const results = [];
  try {
    await page.route("**/api/v1/public/properties/top?**", (route) =>
      route.fulfill({ json: {
        data: [{
          id: 101,
          name: "Chỗ nghỉ mẫu Hà Nội",
          address: "Hà Nội",
          reviewCount: 0,
          amenities: [],
          galleryImages: [],
          minPrice: 350000,
        }],
      } }),
    );
    await page.goto(baseUrl, { waitUntil: "networkidle" });
    await page.screenshot({
      path: path.join(outputDir, "desktop.png"),
      fullPage: true,
    });
    assert.equal(
      await page.title(),
      "StayNest · Tìm một nơi, mở một hành trình",
    );
    await page
      .locator(".destination-card")
      .filter({ hasText: "Hà Nội" })
      .click();
    await page.waitForURL("**/destinations/ha-noi");
    assert.equal(await page.getByRole("combobox", { name: "Điểm đến", exact: true }).inputValue(), "Hà Nội");
    const calendar = page.getByRole("region", { name: "Lịch chọn kỳ lưu trú" });
    await calendar.waitFor();
    const vietnamToday = new Intl.DateTimeFormat("en-CA", {
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
      timeZone: "Asia/Ho_Chi_Minh",
    }).format(new Date());
    const shift = (days: number) => new Date(Date.parse(vietnamToday) + days * 86400000).toISOString().slice(0, 10);
    const checkIn = shift(2);
    const checkOut = shift(4);
    await calendar.getByRole("button", { name: `Nhận phòng ${checkIn}`, exact: true }).click();
    await calendar.getByRole("button", { name: `Trả phòng ${checkOut}`, exact: true }).click();
    assert.equal(await calendar.isVisible(), false);
    await page.getByRole("button", { name: "Kiểm tra phòng trống", exact: true }).click();
    await calendar.waitFor();
    assert.equal(new URL(page.url()).pathname, "/destinations/ha-noi");
    await calendar.getByRole("button", { name: "Đóng lịch", exact: true }).click();
    const searchScope = await page.locator(".stay-sticky-header").count() > 0
      ? page.locator(".stay-sticky-header")
      : page.locator(".stay-hero-search-wrapper");
    await searchScope.getByRole("button", { name: "TÌM", exact: true }).click();
    await page.waitForURL("**/search?**");
    const destinationTrip = new URL(page.url()).searchParams;
    assert.equal(destinationTrip.get("city"), "Hà Nội");
    assert.equal(destinationTrip.get("checkIn"), checkIn);
    assert.equal(destinationTrip.get("checkOut"), checkOut);
    results.push("Hà Nội opens the calendar; the list CTA returns to it; selected dates reach search");
    await page.goto(baseUrl + "/?city=" + encodeURIComponent("Đà Lạt"));
    const destination = page.getByRole("combobox", { name: "Điểm đến", exact: true });
    await page.getByRole("button", { name: "Homestay", exact: true }).click();
    await page.locator(".guest-trigger").click();
    await page
      .getByRole("button", { name: "Tăng người lớn", exact: true })
      .click();
    await page.getByRole("button", { name: "Tăng phòng", exact: true }).click();
    await page.getByRole("button", { name: "Xong", exact: true }).click();
    await page.evaluate(() => window.scrollTo(0, 900));
    await page.locator(".home-search-docked").waitFor();
    assert.equal(await destination.inputValue(), "Đà Lạt");
    assert.match(await page.locator(".home-search-docked .guest-trigger").innerText(), /3 người lớn.*2 phòng/s);
    results.push("Desktop search docks with the same destination and guest selection");
    await page.route("**/api/search?**", (route) =>
      route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          data: {
            meta: { page: 0, pageSize: 10, totalElements: 1, totalPages: 1 },
            content: [
              {
                id: 999,
                roomTypeId: 11,
                ratePlanId: 22,
                name: "Fixture browser — không phải dữ liệu thật",
                primaryImageUrl: null,
                starRating: 3,
                reviewRating: null,
                reviewCount: null,
                nights: 1,
                quantity: 2,
                totalPrice: 1400000,
                currency: "VND",
                minRoomsAvailable: 2,
              },
            ],
          },
        }),
      }),
    );
    await page
      .getByRole("button", { name: "TÌM CHỖ NGHỈ", exact: true })
      .click();
    await page
      .getByRole("heading", {
        name: "Fixture browser — không phải dữ liệu thật",
      })
      .waitFor();
    const url = new URL(page.url());
    assert.equal(url.searchParams.get("adults"), "3");
    assert.equal(url.searchParams.get("rooms"), "2");
    assert.equal(url.searchParams.get("propertyType"), "HOMESTAY");
    results.push(
      "Homepage category changes actual backend propertyType filter",
    );
    results.push("Guest controls and search query preserve 3 adults / 2 rooms");
    assert.match(
      await page.locator(".stay-final-price strong").innerText(),
      /1\.400\.000/,
    );
    assert.equal(await page.locator(".stay-score-num").count(), 0);
    assert.match(await page.locator(".stay-price-subtext").innerText(), /Tổng 1 đêm · 2 phòng/);
    results.push(
      "Success fixture: VND total, night count, room count and no invented score",
    );
    await page.route("**/api/search?**", (route) =>
      route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          data: {
            meta: { page: 0, pageSize: 10, totalElements: 0, totalPages: 0 },
            content: [],
          },
        }),
      }),
    );
    await page.locator(".filter-panel select").first().selectOption("HOTEL");
    await page
      .getByRole("heading", { name: "Chưa tìm thấy chỗ nghỉ phù hợp" })
      .waitFor();
    assert.equal(new URL(page.url()).searchParams.get("propertyType"), "HOTEL");
    results.push("Filter updates URL and renders empty state");
    await page.unroute("**/api/search?**");
    await page.route("**/api/search?**", (route) =>
      route.fulfill({
        status: 503,
        contentType: "application/json",
        body: JSON.stringify({
          message: "Fixture: dịch vụ tìm kiếm chưa sẵn sàng.",
        }),
      }),
    );
    await page.reload();
    await page
      .getByRole("heading", { name: "Chưa thể tải kết quả" })
      .waitFor({ timeout: 15000 });
    results.push("503 fixture: honest error state");
    await page.screenshot({
      path: path.join(outputDir, "search-error.png"),
      fullPage: true,
    });
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(baseUrl, { waitUntil: "networkidle" });
    await page.locator(".mobile-nav summary").click();
    await page.locator(".mobile-nav a[href='/register']").waitFor();
    await page.locator(".mobile-nav summary").click();
    results.push("Mobile navigation exposes working account links");
    await page.screenshot({
      path: path.join(outputDir, "mobile.png"),
      fullPage: true,
    });
    assert(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    );
    await page.locator(".guest-trigger").click();
    await page
      .getByRole("button", { name: "Giảm người lớn", exact: true })
      .click();
    assert(
      await page
        .getByRole("button", { name: "Giảm người lớn", exact: true })
        .isDisabled(),
    );
    results.push("390px mobile has no page overflow; adults minimum 1");
    assert.deepEqual(errors, []);
    console.log(
      JSON.stringify(
        { status: "PASS", checks: results, pageErrors: errors },
        null,
        2,
      ),
    );
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
