const { chromium }: typeof import("playwright") = require("playwright");
const { execFileSync } = require("node:child_process");
const fs = require("node:fs"),
  path = require("node:path");
const out = path.resolve(__dirname, "../../target/rea-footer-2026-10-31");
fs.mkdirSync(out, { recursive: true });
const entry = path.join(
    process.env.TEMP,
    "staynest-rea-6.8.0/node_modules/rea-agents/scripts/rea.mjs",
  ),
  endpoint = "http://127.0.0.1:9346";
(async () => {
  const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--remote-debugging-port=9346"],
  });
  const report = [];
  try {
    for (const [name, label] of [
      ["help", "Trung tâm trợ giúp"],
      ["faq", "Câu hỏi thường gặp"],
      ["about", "Về chúng tôi"],
    ]) {
      const context = await browser.newContext({
        viewport: { width: 1440, height: 950 },
        locale: "vi-VN",
      });
      const page = await context.newPage();
      try {
        await page.goto("https://www.agoda.com/vi-vn/", {
          waitUntil: "domcontentloaded",
          timeout: 30000,
        });
        await page.waitForTimeout(2500);
        const link = page
          .getByRole("link", { name: label, exact: true })
          .filter({ visible: true })
          .first();
        const href = await link.getAttribute("href", { timeout: 6000 });
        await link.click({ timeout: 6000 });
        await page.waitForTimeout(1800);
        const active = context.pages().at(-1);
        fs.writeFileSync(
          path.join(out, name + ".txt"),
          await active.locator("body").innerText(),
        );
        await active
          .screenshot({ path: path.join(out, name + ".png"), timeout: 5000 })
          .catch(() => {});
        const session = await context.newCDPSession(active);
        const { targetInfo } = await session.send("Target.getTargetInfo");
        await session.detach();
        try {
          const result = execFileSync(
            process.execPath,
            [
              entry,
              "inspect-web-page",
              endpoint,
              targetInfo.targetId,
              "--include-accessibility-text",
              "--observation-ms",
              "150",
              "--format",
              "json",
            ],
            { timeout: 30000, maxBuffer: 25 * 1024 * 1024 },
          );
          fs.writeFileSync(path.join(out, name + "-rea.json"), result);
        } catch (error) {
          fs.writeFileSync(
            path.join(out, name + "-rea-error.txt"),
            error.message,
          );
        }
        report.push({
          name,
          label,
          href,
          clicked: true,
          url: active.url().split("?")[0],
        });
      } catch (error) {
        report.push({
          name,
          label,
          clicked: false,
          error: error.message.slice(0, 300),
        });
      } finally {
        await context.close();
        fs.writeFileSync(
          path.join(out, "report.json"),
          JSON.stringify(report, null, 2),
        );
        console.log(name, report.at(-1).clicked);
      }
    }
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
