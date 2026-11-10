const fixtureContext = async (browser, options = {}) => {
  const context = await browser.newContext(options);
  if ((process.env.FRONTEND_TEST_URL || "").endsWith(":13007")) {
    await context.addCookies(["guest", "partner", "admin"].map(role => ({
      name: `${role}_refresh_token`, value: `fixture-${role}`, url: "http://127.0.0.1:13007", httpOnly: true, sameSite: "Lax",
    })));
  }
  return context;
};
const fixturePage = async (browser, options = {}) => (await fixtureContext(browser, options)).newPage();
function canonicalFixturePath(pathname) {
  let p = pathname.replace(/^\/api\/v1\/auth\/(guest|partner|admin)\//, "/api/v1/auth/");
  if (/^\/api\/v1\/(guest|partner|admin)\/users\/me(?:\/|$)/.test(p)) return p.replace(/\/(guest|partner|admin)\//, "/");
  if (/\/experience(?:\/|$)/.test(p)) return p.replace(/^\/api\/v1\/(partner|admin)\//, "/api/v1/");
  if (/^\/api\/v1\/(partner|admin)\/properties(?:\/|$)/.test(p)) return p;
  if (/^\/api\/v1\/admin\/(users|partners|stats|cancellation-policies)(?:\/|$)/.test(p)) return p;
  if (/^\/api\/v1\/public\/(?:properties\/\d+$|cancellation-policies)/.test(p)) return p;
  return p.replace(/^\/api\/v1\/(guest|partner|admin|public)\//, "/api/v1/");
}
module.exports = { fixtureContext, fixturePage, canonicalFixturePath };
