const { authCookieHeader, authCookieNames }: typeof import("../../lib/shared/auth-cookie-routing") = require("../../lib/shared/auth-cookie-routing.ts");
const assert = require("node:assert/strict");
const { test } = require("node:test");

test("each portal forwards only its own access and refresh cookies", () => {
  const jar = Object.fromEntries(["guest", "partner", "admin"].flatMap(role => [
    [`${role}_token`, `${role}-access`], [`${role}_refresh_token`, `${role}-refresh`],
  ]));
  for (const role of ["guest", "partner", "admin"]) {
    assert.equal(authCookieHeader(`auth/${role}/refresh`, key => jar[key]),
      `${role}_token=${role}-access; ${role}_refresh_token=${role}-refresh`);
  }
});

test("missing own cookie never falls back to another role or legacy session", () => {
  assert.equal(authCookieHeader("auth/admin/session", key => key === "refresh_token" ? "legacy" : undefined), null);
  assert.deepEqual(authCookieNames("auth/other/refresh"), []);
  assert.deepEqual(authCookieNames("admin/users"), []);
});

test("legacy auth no longer forwards any session cookie", () => {
  assert.equal(authCookieHeader("auth/refresh", key => key === "refresh_token" ? "legacy" : "admin-secret"), null);
});

test("cookie values cannot inject another cookie or header", () => {
  for (const bad of ["value; admin_token=other", "value\r\nx-test: yes", '"value"', "with space"]) {
    assert.equal(authCookieHeader("auth/guest/session", () => bad), null);
  }
});
