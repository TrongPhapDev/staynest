const { checkPortalSession, managedPortal } = require("../../lib/shared/portal-access.ts");
const assert = require("node:assert/strict");
const { test } = require("node:test");

test("managed routes are exact prefixes", () => {
  assert.equal(managedPortal("/partner/bookings/1"), "partner");
  assert.equal(managedPortal("/admin"), "admin");
  assert.equal(managedPortal("/administrator"), null);
  assert.equal(managedPortal("/properties/1"), null);
});

test("cookie presence and unverified JWT claims alone never authorize", async () => {
  let calls = 0;
  const response = async () => { calls++; return new Response("{}", { status: 401 }); };
  assert.equal(await checkPortalSession("admin", () => "forged-admin", "http://test.local", response), "anonymous");
  assert.equal(calls, 1);
  assert.equal(await checkPortalSession("admin", () => undefined, "http://test.local", response), "anonymous");
  assert.equal(calls, 1);
});

test("read-only backend session must match the portal, forwarding only own cookies", async () => {
  const request = async (url, init) => {
    assert.equal(String(url), "http://test.local/api/v1/auth/partner/session");
    assert.equal(init.headers.Cookie, "partner_token=own; partner_refresh_token=own");
    assert.equal(init.method, undefined);
    return new Response(JSON.stringify({ data: { role: "PARTNER" } }));
  };
  assert.equal(await checkPortalSession("partner", () => "own", "http://test.local", request), "authenticated");
  assert.equal(await checkPortalSession("admin", () => "own", "http://test.local",
    async () => new Response(JSON.stringify({ data: { role: "PARTNER" } }))), "anonymous");
});

test("backend outage fails closed without rotating or destroying sessions", async () => {
  assert.equal(await checkPortalSession("admin", () => "own", "http://test.local",
    async () => new Response("{}", { status: 500 })), "unavailable");
  assert.equal(await checkPortalSession("admin", () => "own", "http://test.local",
    async () => { throw new Error("offline"); }), "unavailable");
});
