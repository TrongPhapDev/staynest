const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

(async () => {
  assert.equal(process.env.STAYNEST_E2E_WRITE, "isolated", "Explicit isolated runtime opt-in is required");
  const base = process.env.FRONTEND_TEST_URL;
  assert.ok(base && /^http:\/\/127\.0\.0\.1:13006$/.test(base), "Only isolated preview is supported");
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    const context = await browser.newContext();
    const request = context.request;
    const origin = { Origin: base };
    const checks: string[] = [];
    for (const role of ["guest", "partner", "admin"]) {
      const result = await request.post(`${base}/api/v1/auth/${role}/login`, {
        headers: origin, data: { email: `${role}@staynest.vn`, password: "Password123!" },
      });
      assert.equal(result.status(), 200, `${role} login`);
      const cookies = await context.cookies();
      for (const name of [`${role}_token`, `${role}_refresh_token`]) {
        assert.ok(cookies.find(cookie => cookie.name === name && cookie.httpOnly), `${name} HttpOnly`);
      }
    }
    for (const role of ["guest", "partner", "admin"]) {
      const result = await request.get(`${base}/api/v1/auth/${role}/session`);
      assert.equal(result.status(), 200, `${role} own session`);
      assert.equal((await result.json()).data.role, role.toUpperCase());
    }
    checks.push("All three role sessions coexist in one browser cookie jar");
    const errors: string[] = [];
    for (const role of ["guest", "partner", "admin"]) {
      const page = await context.newPage(); page.on("pageerror", e => errors.push(e.message));
      const destination = role === "guest" ? "/account" : `/${role}/account`;
      await page.goto(base + destination);
      await page.getByLabel("Họ và tên", {exact:true}).waitFor();
      assert.equal(new URL(page.url()).pathname, destination);
      if(role !== "guest") assert.equal(await page.locator(".workspace-shell").count(), 1);
      await page.close();
    }
    assert.deepEqual(errors, []);
    checks.push("Real Guest/Partner/Admin pages load their own identity and protected layout in the same browser");
    const forged = await browser.newContext();
    await forged.addCookies([{name:"admin_refresh_token",value:"forged",url:base,httpOnly:true}]);
    const blocked = await forged.newPage(); await blocked.goto(base + "/admin");
    await blocked.waitForURL("**/admin/login?next=*"); await forged.close();
    checks.push("Forged cookie alone cannot bypass server Admin gate");
    const wrong = await request.post(`${base}/api/v1/auth/admin/login`, {
      headers: origin, data: { email: "guest@staynest.vn", password: "Password123!" },
    });
    assert.ok([401, 403].includes(wrong.status()));
    assert.equal((await request.get(`${base}/api/v1/auth/admin/session`)).status(), 200);
    checks.push("Wrong portal login does not replace an existing Admin session");
    assert.equal((await request.post(`${base}/api/v1/auth/guest/logout`, { headers: origin })).status(), 200);
    assert.equal((await request.get(`${base}/api/v1/auth/guest/session`)).status(), 401);
    for (const role of ["partner", "admin"]) {
      assert.equal((await request.get(`${base}/api/v1/auth/${role}/session`)).status(), 200);
      assert.equal((await request.post(`${base}/api/v1/auth/${role}/refresh`, { headers: origin })).status(), 200);
    }
    checks.push("Guest logout preserves Partner/Admin sessions and refresh rotation");
    for (const role of ["partner", "admin"]) {
      assert.equal((await request.post(`${base}/api/v1/auth/${role}/logout`, { headers: origin })).status(), 200);
    }
    const output = path.resolve(__dirname, "../test-results/role-sessions-live");
    fs.mkdirSync(output, { recursive: true });
    fs.writeFileSync(path.join(output, "report.json"), JSON.stringify({ status: "PASS", checks }, null, 2));
    console.log(JSON.stringify({ status: "PASS", checks }));
  } finally {
    await browser.close();
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
