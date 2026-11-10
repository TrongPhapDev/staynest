const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"),
  path = require("node:path");
const base = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:3000";
const out = path.resolve(__dirname, "../test-results/footer");
fs.mkdirSync(out, { recursive: true });
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const page = await fixturePage(browser, {
    viewport: { width: 1440, height: 1000 },
    locale: "vi-VN",
  });
  const errors = [],
    checks = [];
  page.on("pageerror", (e) => errors.push(e.message));
  try {
    await page.route("**/api/v1/auth/*/refresh", (r) =>
      r.fulfill({ status: 401, json: { message: "Anonymous fixture" } }),
    );
    await page.route("**/api/search?**", (r) =>
      r.fulfill({
        json: {
          data: {
            content: [],
            meta: { page: 0, pageSize: 4, totalElements: 0, totalPages: 0 },
          },
        },
      }),
    );
    await page.goto(base, { waitUntil: "networkidle" });
    assert.equal(await page.getByRole("contentinfo").count(), 1);
    const links = await page
      .locator(".journey-footer a")
      .evaluateAll((nodes) =>
        nodes.map((a) => ({
          label: a.textContent.trim(),
          href: a.getAttribute("href"),
        })),
      );
    assert(links.length >= 18);
    assert(
      links.every(
        (link) => link.href && link.href !== "#" && link.href.startsWith("/"),
      ),
    );
    await page
      .locator(".journey-footer")
      .screenshot({ path: path.join(out, "footer-desktop.png") });
    for (const link of links) {
      const before=page.url().split('#')[0];
      const response = await page.goto(new URL(link.href, base).href, {
        waitUntil: "domcontentloaded",
      });
      if(response)assert(response.status() < 400, `${link.label}: ${response.status()}`);
      else assert.equal(before,new URL(link.href,base).href.split('#')[0],'Only same-document anchor navigation may omit an HTTP response');
      const url = new URL(link.href, base);
      if (url.hash) {
        await page.locator(url.hash).filter({visible:true}).waitFor();
      }
      if (["/bookings", "/account"].includes(url.pathname)) {
        await page.waitForURL(/\/login\?next=/);
        assert.equal(new URL(page.url()).pathname, "/login");
      }
    }
    checks.push(
      "Every footer link has a valid destination/anchor; protected account links redirect to login",
    );
    await page.goto(base, { waitUntil: "networkidle" });
    await page
      .locator(".footer-links")
      .getByRole("link", { name: "Hủy đơn & hoàn tiền", exact: true })
      .click();
    await page.waitForURL(base + "/help#huy-don");
    await page.locator("#huy-don").waitFor();
    await page
      .getByText("Đơn đã hủy có nghĩa là đã hoàn tiền chưa?", { exact: true })
      .click();
    assert.match(
      await page.locator("#huy-don details[open]").innerText(),
      /hai trạng thái riêng/,
    );
    checks.push(
      "Cancellation footer link opens the exact help section and its FAQ explains separate refund status",
    );
    await page.goto(base + "/help");
    const summaries = await page.locator(".help-content details summary").all();
    assert.equal(summaries.length, 12);
    for (const summary of summaries) {
      await summary.click();
      assert.equal(await summary.locator("..").getAttribute("open"), "");
      await summary.click();
      assert.equal(await summary.locator("..").getAttribute("open"), null);
    }
    await page.getByText('Đơn chờ thanh toán giữ phòng bao lâu?',{exact:true}).click();
    assert.match(await page.locator("#thanh-toan details[open]").innerText(), /15 phút/);
    checks.push(
      "All12 help FAQs open/close and booking/payment content follows current domain rules",
    );
    await page.goto(base + "/about");
    await page
      .getByRole("heading", { name: "Thông tin rõ ràng cho mỗi kỳ nghỉ" })
      .waitFor();
    await page.getByRole("link", { name: "Xem hướng dẫn sử dụng →" }).click();
    await page.waitForURL(base + "/help");
    checks.push("About page explains booking information and links back to help");
    for (const width of [360, 390, 768]) {
      await page.setViewportSize({ width, height: 844 });
      for (const route of ["/", "/help", "/about"]) {
        await page.goto(base + route, { waitUntil: "networkidle" });
        assert(
          await page.evaluate(
            () => document.documentElement.scrollWidth <= innerWidth,
          ),
          `${width}px ${route} overflow`,
        );
        assert.equal(await page.getByRole("contentinfo").count(), 1);
        if (width === 390 && route === "/")
          await page
            .locator(".journey-footer")
            .screenshot({ path: path.join(out, "footer-mobile.png") });
      }
    }
    await page.goto(base + "/help", { waitUntil: "networkidle" });
    await page.screenshot({
      path: path.join(out, "help-mobile.png"),
      fullPage: true,
    });
    checks.push(
      "One footer per page; home/help/about fit360/390/768px without page overflow",
    );
    assert.deepEqual(errors, []);
    const result = { status: "PASS", checks, links, pageErrors: errors };
    fs.writeFileSync(
      path.join(out, "result.json"),
      JSON.stringify(result, null, 2),
    );
    console.log(
      JSON.stringify(
        { status: "PASS", checks, linkCount: links.length, pageErrors: errors },
        null,
        2,
      ),
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
