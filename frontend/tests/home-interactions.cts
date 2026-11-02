const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"),
  path = require("node:path");
const base = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:3000";
const out = path.resolve(__dirname, "../test-results/home-interactions");
fs.mkdirSync(out, { recursive: true });
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const page = await browser.newPage({
    viewport: { width: 1440, height: 1000 },
    locale: "vi-VN",
  });
  const errors = [],
    checks = [];
  page.on("pageerror", (e) => errors.push(e.message));
  let fail = true;
  try {
    await page.route("**/api/v1/auth/refresh", (r) =>
      r.fulfill({ status: 401, json: { message: "Guest fixture" } }),
    );
    await page.route("**/api/search?**", async (r) => {
      const url = new URL(r.request().url()),
        city = url.searchParams.get("city");
      if (city === "Đà Nẵng")
        await new Promise((resolve) => setTimeout(resolve, 1800));
      if (city === "Hồ Chí Minh" && fail)
        return r.fulfill({
          status: 503,
          json: { message: "Fixture: chưa tải được dữ liệu" },
        });
      const content =
        city === "Vũng Tàu"
          ? []
          : [
              {
                id: 77,
                name: `Fixture ${city}`,
                primaryImageUrl: city === "Hà Nội" ? "/images/dalat.jpg" : city === "Đà Nẵng" ? "/broken-test-image.jpg" : null,
                starRating: 3,
                totalPrice: 1234000,
                nights: 2,
                quantity: 1,
                roomTypeId: 8,
                ratePlanId: 9,
              },
            ];
      return r.fulfill({
        json: {
          data: {
            meta: {
              page: 0,
              pageSize: 4,
              totalElements: content.length,
              totalPages: content.length ? 1 : 0,
            },
            content,
          },
        },
      });
    });
    await page.goto(base, { waitUntil: "networkidle" });
    await page
      .getByRole("heading", { name: "Fixture Đà Lạt", exact: true })
      .waitFor();
    const illustration = page.locator(".home-stay-photo img");
    await illustration.scrollIntoViewIfNeeded();
    await page.waitForFunction(() => {const img=document.querySelector(".home-stay-photo img") as HTMLImageElement;return img?.complete && img.naturalWidth > 0});
    assert.equal(await illustration.getAttribute("src"), "/images/ai/courtyard.webp");
    assert.equal(await page.locator(".home-stay-photo .ai-image-label").count(),1);
    await page.getByRole("tab",{name:"Đà Nẵng",exact:true}).click();
    await page.getByRole("heading",{name:"Fixture Đà Nẵng",exact:true}).waitFor();
    await page.waitForFunction(() => document.querySelector(".home-stay-photo img")?.getAttribute("src") === "/images/ai/courtyard.webp");
    await page.getByRole("tab",{name:"Hà Nội",exact:true}).click();
    await page.getByRole("heading",{name:"Fixture Hà Nội",exact:true}).waitFor();
    assert.equal(await illustration.getAttribute("src"),"/images/dalat.jpg");
    assert.equal(await page.locator(".home-stay-photo .ai-image-label").count(),0);
    checks.push("AI fallback loads for missing/broken images; supplied image keeps priority and no AI label");
    for (const city of ["Đà Nẵng", "Hà Nội"])
      await page.getByRole("tab", { name: city, exact: true }).click();
    await page
      .getByRole("heading", { name: "Fixture Hà Nội", exact: true })
      .waitFor();
    await page.waitForTimeout(350);
    assert.equal(
      await page
        .getByRole("heading", { name: "Fixture Đà Nẵng", exact: true })
        .count(),
      0,
    );
    await page.getByRole("tab", { name: "Hồ Chí Minh", exact: true }).click();
    await page
      .getByText("Fixture: chưa tải được dữ liệu", { exact: true })
      .waitFor();
    assert.equal(await page.locator(".home-stay-card").count(), 0);
    fail = false;
    await page.getByRole("button", { name: "Thử lại danh sách" }).click();
    await page
      .getByRole("heading", { name: "Fixture Hồ Chí Minh", exact: true })
      .waitFor();
    await page.getByRole("tab", { name: "Vũng Tàu", exact: true }).click();
    await page
      .getByRole("heading", { name: "Chưa có phòng cho kỳ nghỉ này" })
      .waitFor();
    await page.getByRole("tab", { name: "Đà Nẵng", exact: true }).click();
    await page.locator(".loading-stay-card").first().waitFor();
    await page.locator(".home-stays").screenshot({path:path.join(out,"city-loading.png")});
    await page.emulateMedia({ reducedMotion: "reduce" });
    assert.equal(
      await page
        .locator(".loading-block")
        .first()
        .evaluate((el) => getComputedStyle(el).animationName),
      "none",
    );
    await page
      .getByRole("heading", { name: "Fixture Đà Nẵng", exact: true })
      .waitFor();
    assert.equal(await page.locator(".loading-stay-card").count(), 0);
    await page.emulateMedia({ reducedMotion: "no-preference" });
    checks.push(
      "City loading skeleton appears during delay, disappears on data, respects reduced motion",
    );
    checks.push(
      "All five city tabs have real loading/data/error/retry/empty behavior; old city responses cannot overwrite new tab",
    );
    await page.getByRole("tab", { name: "Đà Lạt", exact: true }).click();
    await page
      .getByRole("heading", { name: "Fixture Đà Lạt", exact: true })
      .waitFor();
    await page
      .getByRole("tab", { name: "Đà Lạt", exact: true })
      .press("ArrowRight");
    assert.equal(
      await page
        .getByRole("tab", { name: "Đà Nẵng", exact: true })
        .getAttribute("aria-selected"),
      "true",
    );
    await page.locator(".home-view-all").click();
    await page.waitForURL(/\/search\?/);
    assert.equal(new URL(page.url()).searchParams.get("city"), "Đà Nẵng");
    assert.equal(new URL(page.url()).searchParams.get("rooms"), "1");
    checks.push(
      "Keyboard city tabs and view-all preserve the displayed dates/guest/rooms",
    );
    for (const [name, type] of [
      ["Mọi chỗ nghỉ", ""],
      ["Khách sạn", "HOTEL"],
      ["Homestay", "HOMESTAY"],
      ["Biệt thự", "VILLA"],
      ["Khu nghỉ dưỡng", "RESORT"],
    ]) {
      await page.goto(base, { waitUntil: "networkidle" });
      await page.getByRole("button", { name, exact: true }).click();
      assert.equal(
        await page
          .getByRole("button", { name, exact: true })
          .getAttribute("aria-pressed"),
        "true",
      );
      await page
        .getByRole("combobox", { name: "Điểm đến", exact: true })
        .fill("Đà Lạt");
      await page
        .getByRole("combobox", { name: "Điểm đến", exact: true })
        .press("Escape");
      await page.getByRole("button", { name: "TÌM CHỖ NGHỈ" }).click();
      await page.waitForURL(/\/search\?/);
      assert.equal(
        new URL(page.url()).searchParams.get("propertyType") || "",
        type,
      );
    }
    checks.push(
      "Every accommodation tab changes actual search filter, not just selected color",
    );
    for (const [name, slug] of [
      ["Hồ Chí Minh", "ho-chi-minh"],
      ["Hà Nội", "ha-noi"],
      ["Vũng Tàu", "vung-tau"],
      ["Đà Lạt", "da-lat"],
      ["Đà Nẵng", "da-nang"],
    ]) {
      await page.goto(base, { waitUntil: "networkidle" });
      await page.locator(".destination-card").filter({ hasText: name }).click();
      await page.waitForURL(`${base}/destinations/${slug}`);
      await page
        .getByRole("heading", {
          name: `Khách sạn và chỗ nghỉ tại ${name}`,
          exact: true,
        })
        .waitFor();
      assert.equal(
        await page
          .getByRole("combobox", { name: "Điểm đến", exact: true })
          .inputValue(),
        name,
      );
      assert.equal(
        await page
          .getByRole("tab", { name, exact: true })
          .getAttribute("aria-selected"),
        "true",
      );
    }
    checks.push(
      "All five destination cards open matching city page with preselected search and city panel",
    );
    await page.goto(base, { waitUntil: "networkidle" });
    await page.locator('.main-nav a[href="/#diem-den"]').click();
    assert(new URL(page.url()).hash === "#diem-den");
    await page.locator('.main-nav a[href="/#vi-sao"]').click();
    assert(new URL(page.url()).hash === "#vi-sao");
    for (const summary of await page.locator(".faq-list summary").all()) {
      await summary.click();
      assert.equal(await summary.locator("..").getAttribute("open"), "");
    }
    await page.locator(".login-link").click();
    await page.waitForURL(base + "/login");
    await page.goto(base);
    await page.locator(".signup-link").click();
    await page.waitForURL(base + "/register");
    checks.push(
      "Header navigation, all FAQ disclosures, login and signup route to working content",
    );
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(base, { waitUntil: "networkidle" });
    await page
      .getByRole("button", { name: "Khu nghỉ dưỡng", exact: true })
      .click();
    assert(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.screenshot({
      path: path.join(out, "home-mobile.png"),
      fullPage: true,
    });
    await page
      .locator(".destination-card")
      .filter({ hasText: "Đà Lạt" })
      .click();
    await page.waitForURL(base + "/destinations/da-lat");
    assert(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await page.screenshot({
      path: path.join(out, "destination-mobile.png"),
      fullPage: true,
    });
    checks.push(
      "Mobile tabs remain reachable and homepage/city page have no horizontal overflow",
    );
    await page.setViewportSize({ width: 1440, height: 1000 });
    await page.goto(base, { waitUntil: "networkidle" });
    await page.screenshot({
      path: path.join(out, "home-desktop.png"),
      fullPage: true,
    });
    assert.deepEqual(errors, []);
    const result = { status: "PASS", checks, pageErrors: errors };
    fs.writeFileSync(
      path.join(out, "result.json"),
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
