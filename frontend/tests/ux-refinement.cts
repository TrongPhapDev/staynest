const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const base = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:3000";
const output = path.resolve(__dirname, "../test-results/ux-refinement");
fs.mkdirSync(output, { recursive: true });
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const page = await fixturePage(browser, {
    viewport: { width: 1440, height: 1000 },
  });
  const errors = [],
    checks = [];
  page.on("pageerror", (e) => errors.push(e.message));
  try {
    await page.goto(base, { waitUntil: "networkidle" });
    const city = page.getByRole("combobox", { name: "Điểm đến", exact: true });
    await city.fill("da lat");
    await page.getByRole("option", { name: /Đà Lạt/ }).waitFor();
    await city.press("ArrowDown");
    await city.press("Enter");
    assert.equal(await city.inputValue(), "Đà Lạt");
    assert.equal(await city.getAttribute("aria-expanded"), "false");
    await city.focus();
    await city.press("Escape");
    assert.equal(await city.getAttribute("aria-expanded"), "false");
    checks.push(
      "Accent-insensitive destination suggestions, arrow/Enter selection, Escape dismissal",
    );
    const start = await page.getByLabel("Ngày nhận phòng").inputValue();
    assert.equal(
      await page.getByLabel("Ngày trả phòng").getAttribute("min"),
      new Date(Date.parse(start) + 86400000).toISOString().slice(0, 10),
    );
    assert.equal(
      await page.getByLabel("Ngày trả phòng").getAttribute("max"),
      new Date(Date.parse(start) + 30 * 86400000).toISOString().slice(0, 10),
    );
    checks.push(
      "Date controls constrain checkout to next day through 30 nights",
    );
    await page.getByRole("button", { name: "Chọn ngày trên lịch" }).click();
    await page
      .getByRole("button", { name: `Nhận phòng ${start}`, exact: true })
      .click();
    assert.equal(
      await page
        .getByRole("button", { name: `Trả phòng ${start}`, exact: true })
        .isDisabled(),
      true,
    );
    await page.getByRole("button", { name: "Đóng lịch", exact: true }).click();
    assert.equal(await page.getByLabel("Ngày nhận phòng").inputValue(), start);
    await page.getByRole("button", { name: "Chọn ngày trên lịch" }).click();
    const nextDay = new Date(Date.parse(start) + 86400000)
      .toISOString()
      .slice(0, 10);
    await page
      .getByRole("button", { name: `Nhận phòng ${start}`, exact: true })
      .click();
    await page
      .getByRole("button", { name: `Trả phòng ${nextDay}`, exact: true })
      .click();
    assert.equal(await page.getByLabel("Ngày trả phòng").inputValue(), nextDay);
    assert.equal(await page.locator("#stay-calendar-panel").count(), 0);
    checks.push(
      "Calendar selects range, rejects same-day checkout, and closing draft preserves original trip",
    );
    await page.locator(".faq-list summary").first().click();
    assert.equal(
      await page.locator(".faq-list details").first().getAttribute("open"),
      "",
    );
    await page.screenshot({
      path: path.join(output, "home-desktop.png"),
      fullPage: true,
    });
    await page.route("**/api/search?**", (route) =>
      route.fulfill({
        json: {
          data: {
            meta: { page: 0, pageSize: 10, totalElements: 1, totalPages: 1 },
            content: [
              {
                id: 777,
                name: "Chỗ nghỉ kiểm thử UX",
                primaryImageUrl: null,
                starRating: 3,
                reviewRating: null,
                reviewCount: null,
                roomTypeId: 1,
                ratePlanId: 2,
                nights: 2,
                quantity: 1,
                totalPrice: 810000,
                currency: "VND",
                minRoomsAvailable: 2,
              },
            ],
          },
        },
      }),
    );
    const trip =
      "city=%C4%90%C3%A0%20L%E1%BA%A1t&checkIn=2026-11-10&checkOut=2026-11-12&adults=2&children=1&rooms=1";
    await page.goto(
      `${base}/search?${trip}&propertyType=HOTEL&starRating=3&page=2`,
      { waitUntil: "networkidle" },
    );
    await page.getByRole("heading", { name: "Chỗ nghỉ kiểm thử UX" }).waitFor();
    assert.equal(await page.locator(".filter-chips button").count(), 2);
    assert.match(
      await page.locator(".trip-ribbon").innerText(),
      /10\/11\/2026/,
    );
    await page.getByRole("button", { name: "Bỏ bộ lọc 3 sao" }).click();
    await page.waitForURL((url) => !url.searchParams.has("starRating"));
    assert.equal(new URL(page.url()).searchParams.has("page"), false);
    assert.equal(new URL(page.url()).searchParams.get("children"), "1");
    await page.getByRole("button", { name: "Xóa tất cả bộ lọc" }).click();
    await page.waitForURL((url) => !url.searchParams.has("propertyType"));
    assert.equal(new URL(page.url()).searchParams.get("checkIn"), "2026-11-10");
    checks.push(
      "Filter chips and clear-all preserve trip, reset pagination, show Vietnamese dates",
    );
    await page.screenshot({
      path: path.join(output, "search-desktop.png"),
      fullPage: true,
    });
    for (const width of [360, 390, 768, 1024]) {
      await page.setViewportSize({ width, height: 900 });
      await page.goto(`${base}/search?${trip}`, { waitUntil: "networkidle" });
      await page
        .getByRole("heading", { name: "Chỗ nghỉ kiểm thử UX" })
        .waitFor();
      if (width <= 700) {
        assert.equal(await page.locator("#search-filters").isVisible(), false);
        await page.getByRole("button", { name: "Bộ lọc", exact: true }).click();
        assert.equal(await page.locator("#search-filters").isVisible(), true);
        await page.getByRole("button", { name: "Bộ lọc", exact: true }).click();
      }
      assert(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth,
        ),
        `${width}px search overflow`,
      );
      await page.screenshot({
        path: path.join(output, `search-${width}.png`),
        fullPage: true,
      });
    }
    checks.push(
      "Mobile filter disclosure and no horizontal overflow at 360/390/768/1024px",
    );
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(base + "/login", { waitUntil: "networkidle" });
    const password = page.locator("input[name=password]");
    await password.fill("LocalTestOnly!");
    await page.getByRole("button", { name: "Hiện mật khẩu" }).click();
    assert.equal(await password.getAttribute("type"), "text");
    await page.getByRole("button", { name: "Ẩn mật khẩu" }).click();
    assert.equal(await password.getAttribute("type"), "password");
    await page.locator(".mobile-nav summary").click();
    await page.keyboard.press("Escape");
    assert.equal(await page.locator(".mobile-nav").getAttribute("open"), null);
    assert.equal(await page.locator("#noi-dung-chinh").count(), 1);
    checks.push(
      "Show/hide password preserves input; mobile menu closes with Escape; skip target exists",
    );
    await page.goto(
      base +
        "/search?city=test&checkIn=invalid&checkOut=invalid&adults=2&rooms=1",
      { waitUntil: "networkidle" },
    );
    assert.equal(await page.locator(".results-main").count(), 1);
    checks.push("Malformed date URL does not crash date-bound rendering");
    assert.deepEqual(errors, []);
    const result = { status: "PASS", checks, pageErrors: errors };
    fs.writeFileSync(
      path.join(output, "result.json"),
      JSON.stringify(result, null, 2),
    );
    console.log(JSON.stringify(result, null, 2));
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
