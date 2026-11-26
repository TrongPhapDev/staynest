const { chromium }: typeof import("playwright") = require("playwright");
const { execFileSync } = require("node:child_process");
const fs = require("node:fs");
const path = require("node:path");
const output = path.resolve(__dirname, "../../target/rea-ux-2026-10-31");
fs.mkdirSync(output, { recursive: true });
const entry = path.join(
  process.env.TEMP,
  "staynest-rea-6.8.0/node_modules/rea-agents/scripts/rea.mjs",
);
const endpoint = "http://127.0.0.1:9341";
function rea(args) {
  return JSON.parse(
    execFileSync(process.execPath, [entry, ...args, "--format", "json"], {
      timeout: 60000,
      maxBuffer: 20 * 1024 * 1024,
    }).toString(),
  );
}
(async () => {
  const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--remote-debugging-port=9341"],
  });
  try {
    const context = await browser.newContext({
      viewport: { width: 1440, height: 1000 },
      locale: "vi-VN",
    });
    const page = await context.newPage();
    for (const [name, url] of [
      ["reference-home", "https://www.agoda.com/vi-vn/"],
      [
        "reference-search",
        "https://www.agoda.com/vi-vn/search?city=15932&checkIn=2026-11-10&checkOut=2026-11-12&rooms=1&adults=2&children=0",
      ],
      [
        "reference-property",
        "https://www.agoda.com/vi-vn/ana-mandara-villas-dalat-resort-spa/hotel/dalat-vn.html",
      ],
      ["staynest-home", "http://127.0.0.1:3000"],
      [
        "staynest-search",
        "http://127.0.0.1:3000/search?city=%C4%90%C3%A0%20L%E1%BA%A1t&checkIn=2026-11-10&checkOut=2026-11-12&adults=2&children=0&rooms=1",
      ],
    ]) {
      if (process.env.SURVEY_ONLY && !name.startsWith(process.env.SURVEY_ONLY))
        continue;
      await page.goto(url, { waitUntil: "domcontentloaded", timeout: 60000 });
      await page.waitForTimeout(4000);
      const targets = rea(["list-browser-targets", endpoint]);
      const target = targets.normalized_result.targets.find(
        (t) => t.url === page.url(),
      );
      if (!target) throw Error("REA target missing: " + page.url());
      const evidence = rea([
        "inspect-web-page",
        endpoint,
        target.target_id,
        "--observation-ms",
        "300",
        "--include-accessibility-text",
      ]);
      fs.writeFileSync(
        path.join(output, name + ".json"),
        JSON.stringify(evidence, null, 2),
      );
      await page.screenshot({
        path: path.join(output, name + ".png"),
        fullPage: true,
      });
      fs.writeFileSync(
        path.join(output, name + ".txt"),
        await page.locator("body").innerText(),
      );
      console.log(name, page.url(), "REA inspected");
      if (name === "reference-search") {
        const links = await page
          .locator('a[href*="/hotel/"]')
          .evaluateAll((nodes) =>
            nodes.slice(0, 8).map((a) => ({ text: a.textContent, href: a.getAttribute("href") })),
          );
        fs.writeFileSync(
          path.join(output, "reference-hotel-links.json"),
          JSON.stringify(links, null, 2),
        );
        if (links[0]) {
          await page.goto(links[0].href, {
            waitUntil: "domcontentloaded",
            timeout: 60000,
          });
          await page.waitForTimeout(3000);
          const t = rea([
            "list-browser-targets",
            endpoint,
          ]).normalized_result.targets.find((t) => t.url === page.url());
          fs.writeFileSync(
            path.join(output, "reference-detail.json"),
            JSON.stringify(
              rea([
                "inspect-web-page",
                endpoint,
                t.target_id,
                "--include-accessibility-text",
              ]),
              null,
              2,
            ),
          );
          fs.writeFileSync(
            path.join(output, "reference-detail.txt"),
            await page.locator("body").innerText(),
          );
          await page.screenshot({
            path: path.join(output, "reference-detail.png"),
            fullPage: true,
          });
        }
      }
    }
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
