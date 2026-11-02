                                                                                               
const { chromium }: typeof import("playwright") = require("playwright");
const { execFileSync } = require("node:child_process");
const fs = require("node:fs"),
  path = require("node:path");
const output = path.resolve(
  __dirname,
  "../../target/rea-flow-audit-2026-10-31",
);
const entry = path.join(
  process.env.TEMP,
  "staynest-rea-6.8.0/node_modules/rea-agents/scripts/rea.mjs",
);
const endpoint = process.env.REA_AUDIT_ENDPOINT || "http://127.0.0.1:9343";
const rea = (args) =>
  JSON.parse(
    execFileSync(process.execPath, [entry, ...args, "--format", "json"], {
      timeout: 45000,
      maxBuffer: 40 * 1024 * 1024,
    }).toString(),
  );
(async () => {
  const [name, url, actionsFile, viewport] = process.argv.slice(2);
  const browser = await chromium.connectOverCDP(endpoint);
  try {
    const context = viewport==='mobile' ? await browser.newContext({viewport:{width:390,height:844},isMobile:true,hasTouch:true,locale:'vi-VN',userAgent:'Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1'}) : browser.contexts()[0];
    if(viewport==='mobile')await context.newPage();
    const pages = context.pages();
    let page =
      pages.find((p) => p.url().startsWith("https://www.agoda.com")) ||
      pages.find((p) => p.url().startsWith("http")) ||
      pages[0];
    await page.setViewportSize({
      width: viewport === "mobile" ? 390 : 1440,
      height: 950,
    });
    if (url !== "-")
      await page.goto(url, { waitUntil: "domcontentloaded", timeout: 30000 });
    await page.waitForTimeout(2500);
    const actions = actionsFile && actionsFile !== '-'
      ? JSON.parse(fs.readFileSync(actionsFile, "utf8"))
      : [];
    const results = [];
    for (const action of actions) {
      const locator = action.selector
        ? page.locator(action.selector).filter({ visible: true }).first()
        : action.role
          ? page
              .getByRole(action.role, { name: new RegExp(action.name, "i") })
              .filter({ visible: true })
              .first()
          : null;
      try {
        if (action.type === "click") await locator.click({ timeout: 6000 });
        else if (action.type === "fill")
          await locator.fill(action.value, { timeout: 6000 });
        else if (action.type === "press")
          await locator.press(action.key, { timeout: 6000 });
        else if (action.type === "select")
          await locator.selectOption(action.value, { timeout: 6000 });
        else if (action.type === "scroll")
          await page.evaluate((y) => window.scrollBy(0, y), action.y);
        await page.waitForTimeout(action.wait || 1000);
        const opened = context
          .pages()
          .filter(
            (p) =>
              !pages.includes(p) && p.url().startsWith("https://www.agoda.com"),
          );
        if (opened.length) page = opened.at(-1);
        results.push({ ...action, status: "performed" });
      } catch (error) {
        results.push({
          ...action,
          status: "failed",
          reason: error.message.slice(0, 300),
        });
        break;
      }
    }
    fs.writeFileSync(
      path.join(output, name + "-actions.json"),
      JSON.stringify(results, null, 2),
    );
    const text = await page.locator("body").innerText();
    fs.writeFileSync(path.join(output, name + ".txt"), text);
    const controls = await page
      .locator("input,button,select,a,[role=button],[data-selenium]")
      .evaluateAll((nodes) =>
        nodes
          .filter(
            (e) =>
              e.getBoundingClientRect().width > 0 &&
              e.getBoundingClientRect().height > 0,
          )
          .slice(0, 600)
          .map((e) => ({
            tag: e.tagName,
            role: e.getAttribute("role"),
            text: (e instanceof HTMLElement ? e.innerText : e.textContent || "").trim().slice(0, 130),
            placeholder: e.getAttribute("placeholder"),
            aria: e.getAttribute("aria-label"),
            id: e.id,
            selenium: e.getAttribute("data-selenium"),
            testid: e.getAttribute("data-testid"),
            href: e.getAttribute("href"),
          })),
      );
    fs.writeFileSync(
      path.join(output, name + "-controls.json"),
      JSON.stringify(controls, null, 2),
    );
    try {
      await page.screenshot({
        path: path.join(output, name + ".png"),
        fullPage: true,
        timeout: 8000,
      });
    } catch (error) {
      fs.writeFileSync(
        path.join(output, name + "-screenshot-error.txt"),
        error.message,
      );
    }
    try {
      const session=await context.newCDPSession(page);const {targetInfo}=await session.send('Target.getTargetInfo');await session.detach();
      const target = rea([
        "list-browser-targets",
        endpoint,
      ]).normalized_result.targets.find((t) => t.target_id === targetInfo.targetId);
      if (target) {
        fs.writeFileSync(
          path.join(output, name + "-rea.json"),
          JSON.stringify(
            rea([
              "inspect-web-page",
              endpoint,
              target.target_id,
              "--include-accessibility-text",
              "--observation-ms",
              "200",
            ]),
            null,
            2,
          ),
        );
      }
    } catch (error) {
      fs.writeFileSync(
        path.join(output, name + "-rea-error.txt"),
        error.message,
      );
    }
    console.log(
      JSON.stringify({
        name,
        url: page.url(),
        actions: results.map((r) => r.status),
        textLength: text.length,
        tabs: context.pages().map((p) => p.url()),
      }),
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e.message);
  process.exitCode = 1;
});
