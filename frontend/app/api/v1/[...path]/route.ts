import { NextRequest, NextResponse } from "next/server";

                                                                                    
const families =
  /^(auth\/(register|login|refresh|logout|me)|properties(?:\/.*)?|room-types(?:\/.*)?|rate-plans(?:\/.*)?|availability(?:\/mine|\/bulk)?|cancellation-policies(?:\/\d+)?|partners(?:\/\d+)?|bookings(?:\/.*)?|payments(?:\/.*)?|admin\/(stats|properties(?:\/.*)?|cancellation-policies|payments\/\d+\/refund-retry))$/;

async function proxy(
  request: NextRequest,
  { params }: { params: Promise<{ path: string[] }> },
) {
  const { path } = await params;
  const endpoint = path.join("/");
  if (
    !families.test(endpoint) ||
    path.some((part) => !/^[-a-zA-Z0-9]+$/.test(part))
  )
    return NextResponse.json(
      { message: "API không được hỗ trợ." },
      { status: 404 },
    );
  if (request.method !== "GET") {
    const origin = request.headers.get("origin");
    let sameOrigin = false;
    try {
      const supplied = new URL(origin || "");
      sameOrigin = process.env.APP_ORIGIN
        ? supplied.origin === new URL(process.env.APP_ORIGIN).origin
        : ["http:", "https:"].includes(supplied.protocol) &&
          supplied.host === request.headers.get("host");
    } catch {
                                                    
    }
    if (!sameOrigin)
      return NextResponse.json(
        { message: "Nguồn yêu cầu không hợp lệ." },
        { status: 403 },
      );
  }
  try {
    const upstream = new URL(
      `/api/v1/${endpoint}`,
      process.env.STAYNEST_API_URL || "http://127.0.0.1:8080",
    );
    upstream.search = request.nextUrl.search;
    const headers = new Headers();
    for (const key of ["authorization", "content-type", "idempotency-key"]) {
      const value = request.headers.get(key);
      if (value) headers.set(key, value);
    }
    if (endpoint.startsWith("auth/")) {
      const cookie = request.cookies.get("refresh_token");
      if (cookie) headers.set("cookie", `refresh_token=${cookie.value}`);
    }
    const response = await fetch(upstream, {
      method: request.method,
      headers,
      body: request.method === "GET" ? undefined : await request.text(),
      cache: "no-store",
      redirect: "manual",
      signal: AbortSignal.timeout(20000),
    });
    const body = await response.json().catch(() => null);
    const status =
      response.status >= 300 && response.status < 400 ? 502 : response.status;
    const result = NextResponse.json(
      status >= 500
        ? {
            message:
              "Dịch vụ đang bận hoặc chưa được cấu hình. Vui lòng thử lại sau.",
          }
        : body || { message: "Chưa đọc được phản hồi từ dịch vụ." },
      { status, headers: { "Cache-Control": "no-store" } },
    );
    if (endpoint.startsWith("auth/"))
      for (const raw of response.headers.getSetCookie()) {
                                                                                         
        let cookie = raw.replace(/;\s*Domain=[^;]+/gi, "");
        if (!/;\s*SameSite=/i.test(cookie)) cookie += "; SameSite=Lax";
        if (
          (request.nextUrl.protocol === "https:" ||
            process.env.APP_ORIGIN?.startsWith("https://")) &&
          !/;\s*Secure(?:;|$)/i.test(cookie)
        )
          cookie += "; Secure";
        result.headers.append("Set-Cookie", cookie);
      }
    return result;
  } catch {
    return NextResponse.json(
      {
        message:
          "Chưa kết nối được máy chủ. Nếu vừa gửi đặt phòng/thanh toán, hãy thử lại cùng yêu cầu để tránh tạo trùng.",
      },
      { status: 503 },
    );
  }
}
export {
  proxy as GET,
  proxy as POST,
  proxy as PATCH,
  proxy as PUT,
  proxy as DELETE,
};
