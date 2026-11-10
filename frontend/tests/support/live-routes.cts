function roleEndpoint(endpoint, method = "GET", body = undefined, token = undefined) {
  if (endpoint === "auth/login") {
    const email = body?.email || "";
    const role = email.startsWith("admin@") ? "admin" : email.startsWith("partner@") || email.startsWith("demo.host@") ? "partner" : "guest";
    return `auth/${role}/login`;
  }
  if (endpoint === "auth/register") return "auth/guest/register";
  if (/^(public|guest|partner|admin)\//.test(endpoint) || /^media\/\d+$/.test(endpoint)) return endpoint;
  let role = "guest";
  if (token) role = JSON.parse(Buffer.from(token.split(".")[1], "base64url").toString()).role.toLowerCase();
  if (endpoint.startsWith("auth/")) return `auth/${role}/${endpoint.slice(5)}`;
  if (/^bookings\/\d+\/(check-in|complete|no-show)$/.test(endpoint)) return `${role === "admin" ? "admin" : "partner"}/${endpoint}`;
  const publicRead = method === "GET" && !endpoint.includes("/mine") && /^(properties(?:\/|$)|room-types(?:\/|$)|rate-plans(?:\/|$)|availability(?:\?|$)|cancellation-policies(?:\/|$)|amenities(?:\?|$)|site-content|reviews\/property\/)/.test(endpoint);
  return `${publicRead ? "public" : role}/${endpoint}`;
}
function loginPath(next) { return next.startsWith("/admin") ? "/admin/login" : next.startsWith("/partner") ? "/partner/login" : "/login"; }
module.exports = {roleEndpoint, loginPath};
