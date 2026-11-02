const { chromium }: typeof import("playwright") = require("playwright");
const { execFileSync } = require("node:child_process");
const fs = require("node:fs"),
  path = require("node:path");
const output = path.resolve(
  __dirname,
  "../../target/rea-home-interactions-2026-10-31",
);
const entry = path.join(
  process.env.TEMP,
  "staynest-rea-6.8.0/node_modules/rea-agents/scripts/rea.mjs",
);
const endpoint = "http://127.0.0.1:9345";
fs.mkdirSync(output, { recursive: true });
const cases: [string, { role?: Parameters<import("playwright").Page["getByRole"]>[0]; name?: string; selector?: string }][] = [
  ["hotel-tab", { role: "button", name: "^Khách sạn$" }],
  ["homes-tab", { role: "button", name: "^Nhà và Căn hộ$" }],
  ["dayuse-tab", { role: "button", name: "^Chỗ Ở Trong Ngày$" }],
  ["currency", { selector: '[aria-label="Chọn tiền tệ"]' }],
  ["language", { selector: '[aria-label="Chọn ngôn ngữ"]' }],
  ["login", { role: "button", name: "^Đăng nhập$" }],
  ["signup", { role: "button", name: "^Tạo tài khoản$" }],
  ["travel-menu", { selector: '[aria-label="Trình đơn Du lịch"]' }],
  ["account-menu", { selector: '[aria-label="Trình đơn Tài khoản"]' }],
  ["destination-dalat", { selector: ".destination-card" }],
];
(async () => {
  const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--remote-debugging-port=9345"],
  });
  const report = [];
  try {
    for (const [name, target] of cases) {
      if (
        process.env.REA_HOME_ONLY &&
        !process.env.REA_HOME_ONLY.split(",").includes(name)
      )
        continue;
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
        const before = await page.locator("body").innerText();
        let locator;
        if (name === "destination-dalat")
          locator = page
            .getByRole("link", { name: /Đà Lạt/ })
            .filter({ visible: true })
            .first();
        else
          locator = target.role
            ? page
                .getByRole(target.role, { name: new RegExp(target.name, "i") })
                .filter({ visible: true })
                .first()
            : page.locator(target.selector).filter({ visible: true }).first();
        if (!(await locator.count()) && name === "hotel-tab")
          locator = page
            .getByText("Khách sạn", { exact: true })
            .filter({ visible: true })
            .first();
        if (!(await locator.count()) && name === "homes-tab")
          locator = page
            .getByText("Nhà và Căn hộ", { exact: true })
            .filter({ visible: true })
            .first();
        await locator.click({ timeout: 5000 });
        await page.waitForTimeout(1800);
        const active = context.pages().at(-1);
        const text = await active.locator("body").innerText();
        fs.writeFileSync(path.join(output, name + ".txt"), text);
        const frames = active
          .frames()
          .map((f) => ({ url: f.url().split("?")[0] }));
        const frameText = [];
        for (const frame of active
          .frames()
          .filter((f) => f !== active.mainFrame())) {
          try {
            const text = await frame
              .locator("body")
              .innerText({ timeout: 1000 });
            if (text.trim())
              frameText.push({ url: frame.url().split("?")[0], text });
          } catch {}
        }
        fs.writeFileSync(
          path.join(output, name + "-frames.json"),
          JSON.stringify(frameText, null, 2),
        );
        const controls = await active
          .locator("a,button,input,[role=tab],[role=dialog]")
          .evaluateAll((nodes) =>
            nodes
              .filter(
                (n) =>
                  n.getBoundingClientRect().width &&
                  n.getBoundingClientRect().height,
              )
              .slice(0, 160)
              .map((n) => ({
                tag: n.tagName,
                text: (n instanceof HTMLElement ? n.innerText : n.textContent || "").slice(0, 140),
                aria: n.getAttribute("aria-label"),
                placeholder: n.getAttribute("placeholder"),
                href: n.getAttribute("href"),
              })),
          );
        fs.writeFileSync(
          path.join(output, name + "-controls.json"),
          JSON.stringify(controls, null, 2),
        );
        try {
          await active.screenshot({
            path: path.join(output, name + ".png"),
            timeout: 5000,
          });
        } catch {}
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
            { timeout: 30000, maxBuffer: 30 * 1024 * 1024 },
          );
          fs.writeFileSync(path.join(output, name + "-rea.json"), result);
        } catch (error) {
          fs.writeFileSync(
            path.join(output, name + "-rea-error.txt"),
            String(error.message),
          );
        }
        report.push({
          name,
          clicked: true,
          url: active.url().split("?")[0],
          textChanged: text !== before,
          frames,
        });
      } catch (error) {
        report.push({
          name,
          clicked: false,
          error: error.message.slice(0, 350),
        });
      } finally {
        await context.close();
        const reportPath = path.join(
          output,
          process.env.REA_HOME_ONLY ? "retry-report.json" : "report.json",
        );
        fs.writeFileSync(reportPath, JSON.stringify(report, null, 2));
        console.log(name, report.at(-1).clicked ? "clicked" : "unavailable");
      }
    }
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
