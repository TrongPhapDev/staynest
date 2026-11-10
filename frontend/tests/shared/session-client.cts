const { createSessionClient, PortalApiError }: typeof import("../../lib/shared/session-client") = require("../../lib/shared/session-client.ts");
const assert = require("node:assert/strict");
const { test } = require("node:test");
const user = (role) => ({ id: 1, fullName: role, email: role + "@test.local", role: role.toUpperCase(), avatarUrl: null });
const response = (data, status = 200) => new Response(JSON.stringify({ data, message: status === 403 ? "Forbidden" : "OK" }), { status, headers: { "Content-Type": "application/json" } });
const session = (role, token = role + "-signed") => response({ user: user(role), accessToken: token });
const deferred = () => { let resolve; const promise = new Promise<Response>(r => { resolve = r; }); return { promise, resolve }; };

test("three roles have separate login/token/logout state and route namespaces", async () => {
  const calls = [];
  const request = async (url, init) => {
    calls.push({ url, authorization: new Headers(init.headers).get("Authorization") });
    const role = url.split("/")[4];
    if (url.endsWith("/login")) return session(role);
    return response({ ok: true });
  };
  const clients = (["guest", "partner", "admin"] as const).map(role => createSessionClient(role, { request, onExpired() {} }));
  for (const client of clients) await client.signIn("test@example.test", "password");
  await clients[0].signOut();
  assert.equal(clients[0].currentUser(), null);
  assert.equal(clients[1].currentUser().role, "PARTNER");
  assert.equal(clients[2].currentUser().role, "ADMIN");
  await clients[1].api("bookings"); await clients[2].api("admin/stats");
  assert.deepEqual(calls.slice(-2), [
    { url: "/api/v1/partner/bookings", authorization: "Bearer partner-signed" },
    { url: "/api/v1/admin/stats", authorization: "Bearer admin-signed" },
  ]);
  assert.equal(calls.filter(c => c.url.endsWith("/logout")).length, 1);
  assert.equal(calls.find(c => c.url.endsWith("/logout")).url, "/api/v1/auth/guest/logout");
});

test("refresh is single-flight only inside each portal", async () => {
  const pending = { guest: deferred(), partner: deferred() }, count = { guest: 0, partner: 0 };
  const request = async url => { const role = url.split("/")[4]; count[role]++; return pending[role].promise; };
  const guest = createSessionClient("guest", { request }), partner = createSessionClient("partner", { request });
  const a = guest.refreshSession(), b = guest.refreshSession(), c = partner.refreshSession();
  assert.deepEqual(count, { guest: 1, partner: 1 });
  pending.partner.resolve(session("partner")); assert.equal((await c).role, "PARTNER");
  assert.equal(guest.currentUser(), null);
  pending.guest.resolve(session("guest")); assert.equal((await a).role, "GUEST"); assert.equal((await b).role, "GUEST");
});

test("clearing one portal during refresh cannot resurrect it or clear another", async () => {
  const late = deferred();
  const guest = createSessionClient("guest", { request: () => late.promise });
  const partner = createSessionClient("partner", { request: async () => session("partner") });
  await partner.signIn("p@test.local", "password");
  const refresh = guest.refreshSession(); guest.clearSession(); late.resolve(session("guest"));
  assert.equal(await refresh, null); assert.equal(guest.currentUser(), null); assert.equal(partner.currentUser().role, "PARTNER");
});

test("wrong-role login body is rejected without publishing a foreign user", async () => {
  const client = createSessionClient("guest", { request: async () => session("admin") });
  const published = []; client.watchSession(value => published.push(value));
  await assert.rejects(client.signIn("a@test.local", "password"), error => error instanceof PortalApiError && error.status === 403);
  assert.equal(client.currentUser(), null); assert.ok(published.every(value => value === null));
});

test("401 retries with own refresh and retains the exact mutation intent", async () => {
  let writes = 0; const calls = [];
  const client = createSessionClient("guest", { request: async (url, init) => {
    calls.push({ url, init });
    if (url.endsWith("/refresh")) return session("guest", "rotated");
    writes++; return writes === 1 ? response(null, 401) : response({ id: 7 });
  }, onExpired() { throw Error("Unexpected expiry"); } });
  const options = { method: "POST", body: JSON.stringify({ quantity: 1 }), headers: { "Idempotency-Key": "same-intent" } };
  assert.deepEqual(await client.api("bookings", options), { id: 7 });
  const mutations = calls.filter(c => c.url === "/api/v1/guest/bookings");
  assert.equal(mutations.length, 2); assert.equal(mutations[0].init.body, mutations[1].init.body);
  assert.equal(new Headers(mutations[1].init.headers).get("Idempotency-Key"), "same-intent");
  assert.equal(new Headers(mutations[1].init.headers).get("Authorization"), "Bearer rotated");
});

test("business 403 stays an error; identity 403 clears only its own session", async () => {
  let denied = false, expired = 0;
  const client = createSessionClient("admin", { request: async url => {
    if (url.endsWith("/login")) return session("admin");
    return response(null, denied ? 403 : 200);
  }, onExpired() { expired++; } });
  await client.signIn("a@test.local", "password"); denied = true;
  await assert.rejects(client.api("users/1"), error => error.status === 403);
  assert.equal(client.currentUser().role, "ADMIN"); assert.equal(expired, 0);
  await assert.rejects(client.reloadCurrentUser(), error => error.status === 403);
  assert.equal(client.currentUser(), null); assert.equal(expired, 1);
});

test("public requests do not attach private authorization and auth routes stay scoped", async () => {
  const calls = [];
  const client = createSessionClient("guest", { request: async (url, init) => {
    calls.push({ url, authorization: new Headers(init.headers).get("Authorization") });
    return url.endsWith("/login") ? session("guest") : response([]);
  } });
  await client.signIn("g@test.local", "password"); await client.api("properties/1", {}, false);
  await client.api("auth/register", { method: "POST", body: "{}" }, false);
  assert.deepEqual(calls.slice(-2), [
    { url: "/api/v1/public/properties/1", authorization: null },
    { url: "/api/v1/auth/guest/register", authorization: null },
  ]);
});
