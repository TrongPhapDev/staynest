const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { execFileSync } = require("node:child_process");
const base = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:3000";
const output = path.resolve(__dirname, "../test-results/ux-live");
fs.mkdirSync(output, { recursive: true });
if (!/^http:\/\/127\.0\.0\.1:(3000|3001)$/.test(base))
  throw Error("Local demo only");
(async () => {
  const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--remote-debugging-port=9342"],
  });
  const errors = [],
    checks = [];
  try {
    for (const [role, email, destination] of [
      ["guest", "demo.guest@example.test", "/bookings"],
      ["partner", "demo.host@example.test", "/partner"],
      ["admin", "demo.admin@example.test", "/admin"],
    ]) {
      const context = await browser.newContext({
        viewport: { width: 1440, height: 1000 },
        locale: "vi-VN",
      });
      const page = await context.newPage();
      page.on("pageerror", (e) => errors.push(e.message));
      await page.goto(`${base}/login?next=${encodeURIComponent(destination)}`, {
        waitUntil: "networkidle",
      });
      await page.locator("input[name=email]").fill(email);
      await page.locator("input[name=password]").fill("DemoPass123!");
      await page
        .getByRole("button", { name: "Đăng nhập", exact: true })
        .click();
      await page.waitForURL(base + destination);
      await page.waitForLoadState("networkidle");
      assert.equal(await page.getByRole("heading", { level: 1 }).count(), 1);
      assert.equal(await page.locator(".error-box").count(), 0);
      await page.screenshot({
        path: path.join(output, `${role}-desktop.png`),
        fullPage: true,
      });
      if (role === "admin" && process.env.REA_ENTRY) {
        const rea = (args) =>
          JSON.parse(
            execFileSync(
              process.execPath,
              [process.env.REA_ENTRY, ...args, "--format", "json"],
              { timeout: 45000, maxBuffer: 20 * 1024 * 1024 },
            ).toString(),
          );
        const target = rea([
          "list-browser-targets",
          "http://127.0.0.1:9342",
        ]).normalized_result.targets.find((t) => t.url === page.url());
        const evidence = rea([
          "inspect-web-page",
          "http://127.0.0.1:9342",
          target.target_id,
          "--include-accessibility-text",
        ]);
        fs.writeFileSync(
          path.join(output, "rea-admin.json"),
          JSON.stringify(evidence, null, 2),
        );
      }
      await page.setViewportSize({ width: 390, height: 844 });
      assert(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth,
        ),
        `${role} overflow`,
      );
      await page.screenshot({
        path: path.join(output, `${role}-mobile.png`),
        fullPage: true,
      });
      if (role === "guest") {
        await page.goto(
          base +
            "/search?city=%C4%90%C3%A0%20L%E1%BA%A1t&checkIn=2026-11-10&checkOut=2026-11-12&adults=2&children=0&rooms=1",
          { waitUntil: "networkidle" },
        );
        assert.equal(await page.locator(".property-card").count(), 3);
        await page.locator(".detail-card-link").first().click();
        await page
          .getByRole("heading", { name: "Loại phòng & gói giá" })
          .waitFor();
        assert.equal(
          await page.locator(".booking-steps [aria-current=step]").innerText(),
          "1\nChọn phòng",
        );
        await page.screenshot({
          path: path.join(output, "property-mobile.png"),
          fullPage: true,
        });
        await page.locator(".room-option-head .blue-button").first().click();
        await page.locator(".rate-option .blue-button").first().click();
        await page.getByRole("link", { name: /Tiếp tục đặt phòng/ }).click();
        await page
          .getByRole("heading", { name: "Thông tin đặt phòng" })
          .waitFor();
        await page.waitForLoadState("networkidle");
        await page.waitForFunction(
          () => {
            const button = document.querySelector<HTMLButtonElement>(
              ".checkout-main .app-form > .blue-button",
            );
            return button && !button.disabled;
          },
          {},
          { timeout: 15000 },
        );
        assert.equal(
          await page.locator(".checkout-main .error-box").count(),
          0,
        );
        assert.equal(
          await page.locator(".booking-steps [aria-current=step]").innerText(),
          "2\nThông tin liên hệ",
        );
        assert(
          await page.evaluate(
            () => document.documentElement.scrollWidth <= innerWidth,
          ),
        );
        await page.screenshot({
          path: path.join(output, "checkout-mobile.png"),
          fullPage: true,
        });
        checks.push(
          "Real search 3 properties → detail → room selection → checkout; no booking submitted",
        );
        await page.goto(
          base + "/payment/return?bookingId=3&vnp_ResponseCode=99",
          { waitUntil: "networkidle" },
        );
        await page
          .getByRole("heading", { name: "Đơn 0đ đã được xác nhận" })
          .waitFor();
        await page.screenshot({
          path: path.join(output, "return-real-free-mobile.png"),
          fullPage: true,
        });
        checks.push(
          "Real demo booking3 return reads CONFIRMED0đ from backend despite forged failure query",
        );
        await page.goto(base,{waitUntil:'networkidle'});
        await page.locator('.home-stay-card').first().waitFor();
        assert.equal(await page.locator('.home-stay-card').count(),3);
        await page.getByRole('tab',{name:'Đà Nẵng',exact:true}).click();
        await page.waitForFunction(()=>document.querySelectorAll('.home-stay-card').length===2);
        assert.equal(await page.getByRole('tab',{name:'Đà Nẵng',exact:true}).getAttribute('aria-selected'),'true');
        await page.goto(base+'/destinations/da-lat',{waitUntil:'networkidle'});
        await page.getByRole('heading',{name:'Khách sạn và chỗ nghỉ tại Đà Lạt',exact:true}).waitFor();
        assert.equal(await page.getByRole('combobox',{name:'Điểm đến',exact:true}).inputValue(),'Đà Lạt');
        await page.screenshot({path:path.join(output,'destination-real-mobile.png'),fullPage:true});
        checks.push('Real homepage city tabs show3 Đà Lạt/2 Đà Nẵng properties and city landing preselects destination');
      }
      checks.push(
        `Real ${role} login and responsive portal without page/API error`,
      );
      await context.close();
    }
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
