const http = require("node:http");
const endpoint = "/api/v1/payments/callback/vnpay";
const backend = process.env.VNPAY_IPN_BACKEND || "http://127.0.0.1:8081";
if (!/^http:\/\/127\.0\.0\.1:[0-9]{1,5}$/.test(backend)) {
  throw new Error("IPN upstream must be a loopback backend URL");
}
http.createServer(async (request, response) => {
  const url = new URL(request.url, "http://localhost");
  if (request.method !== "GET" || url.pathname !== endpoint || request.url.length > 12000) {
    response.writeHead(404).end();
    return;
  }
  try {
    const upstream = await fetch(`${backend}${endpoint}${url.search}`, {
      redirect: "error", signal: AbortSignal.timeout(20000),
    });
    response.writeHead(upstream.status, { "Content-Type": "application/json" });
    response.end(await upstream.text());
  } catch {
    response.writeHead(503).end();
  }
}).listen(18081, "127.0.0.1");
