                                                                                          
const { execFileSync } = require("node:child_process");
const { chromium }: typeof import("playwright") = require("playwright");
const fs = require("node:fs");
const path = require("node:path");
const output = path.resolve(
  __dirname,
  "../../target/rea-flow-audit-2026-10-31",
);
const entry = path.join(
  process.env.TEMP,
  "staynest-rea-6.8.0/node_modules/rea-agents/scripts/rea.mjs",
);
const endpoint = "http://127.0.0.1:9343";
function cli(args) {
  try {
    return JSON.parse(
      execFileSync(process.execPath, [entry, ...args, "--format", "json"], {
        timeout: 90000,
        maxBuffer: 60 * 1024 * 1024,
      }).toString(),
    );
  } catch (error) {
    fs.mkdirSync(output, { recursive: true });
    fs.writeFileSync(
      path.join(output, "last-cli-error.txt"),
      String(error.stdout || "") + "\n" + String(error.stderr || ""),
    );
    throw Error(String(error.stdout || error.message).slice(0, 1800));
  }
}
(async () => {
  const [name, url, actionsFile, viewport = "desktop"] = process.argv.slice(2);
  if (!name || !url) throw Error("name and start URL required");
  let targets = cli(["list-browser-targets", endpoint]).normalized_result
    .targets;
  if (!targets.length) {
    await fetch(
      `${endpoint}/json/new?${encodeURIComponent("http://127.0.0.1:3000")}`,
      { method: "PUT" },
    );
    targets = cli(["list-browser-targets", endpoint]).normalized_result.targets;
  }
  const target = targets.find((t) => t.type === "page") || targets[0];
  const input = {
    browser: {
      mode: "connect",
      cdp_endpoint: endpoint,
      target_id: target.target_id,
    },
    start_url: { url: "http://127.0.0.1:3000" },
    environment: {
      viewport: { width: viewport === "mobile" ? 390 : 1440, height: 950 },
      locale: "vi-VN",
      timezone: "Asia/Ho_Chi_Minh",
    },
    actions: [
      {
        step_id: "open-target",
        action: "goto",
        destination: { url },
        wait_until: "domcontentloaded",
        timeout_ms: 20000,
      },
      ...(actionsFile
        ? JSON.parse(fs.readFileSync(actionsFile, "utf8"))
        : [
            {
              step_id: "settle",
              action: "wait_for_timeout",
              duration_ms: 3000,
            },
          ]),
    ],
    capture: {
      after_each_step: ["url", "accessibility"],
      at_end: ["url", "dom", "accessibility"],
    },
    command_timeout_ms: 60000,
  };
  fs.mkdirSync(output, { recursive: true });
  const inputPath = path.join(output, name + "-input.json");
  fs.writeFileSync(inputPath, JSON.stringify(input, null, 2));
  const result = cli(["capture-browser-scenario", inputPath]);
  fs.writeFileSync(
    path.join(output, name + "-rea.json"),
    JSON.stringify(result, null, 2),
  );
  const browser = await chromium.connectOverCDP(endpoint);
  try {
    const pages = browser.contexts().flatMap((c) => c.pages());
    const page = pages.find((p) => p.url() !== "about:blank") || pages[0];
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
          .slice(0, 450)
          .map((e) => ({
            tag: e.tagName,
            role: e.getAttribute("role"),
            text: (e instanceof HTMLElement ? e.innerText : e.textContent || "").trim().slice(0, 120),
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
    await page.screenshot({
      path: path.join(output, name + ".png"),
      fullPage: true,
    });
    console.log(
      JSON.stringify({
        name,
        url: page.url(),
        resultKeys: Object.keys(result.normalized_result || {}),
        textLength: text.length,
        controls: controls.length,
      }),
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e.message);
  process.exitCode = 1;
});
