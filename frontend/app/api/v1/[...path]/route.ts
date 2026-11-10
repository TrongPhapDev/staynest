import { NextRequest, NextResponse } from "next/server";
import { authCookieHeader } from "../../../../lib/shared/auth-cookie-routing";

                                                                                    
const families = /^(auth\/(?:guest\/(?:register|login|refresh|logout|me|session)|(?:partner|admin)\/(?:login|refresh|logout|me|session))|(?:guest|partner|admin)\/(?:users|partners|properties|room-types|rate-plans|availability|cancellation-policies|bookings|payments|promotions|reviews|media|stats)(?:\/[-a-zA-Z0-9]+)*|public\/(?:properties|room-types|rate-plans|availability|cancellation-policies|reviews|site-content|amenities)(?:\/[-a-zA-Z0-9]+)*|media\/\d+|payments\/callback\/vnpay)$/;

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
    const portal = /^(guest|partner|admin)\//.exec(endpoint)?.[1];
    if (portal && !headers.has("authorization")) {
      const access = request.cookies.get(`${portal}_token`);
      if (access) headers.set("authorization", `Bearer ${access.value}`);
    }
    if (/^media\/\d+$/.test(endpoint) && !headers.has("authorization")) {
      const referer = request.headers.get("referer");
      if (referer) {
        const page = new URL(referer);
        if (page.origin === request.nextUrl.origin) {
          const role = /^\/(partner|admin)(?:\/|$)/.exec(page.pathname)?.[1] || "guest";
          const access = request.cookies.get(`${role}_token`);
          if (access) headers.set("authorization", `Bearer ${access.value}`);
        }
      }
    }
    if (endpoint.startsWith("auth/")) {
      const origin = request.headers.get("origin");
      if (origin) headers.set("origin", origin);
      const cookie = authCookieHeader(endpoint, name => request.cookies.get(name)?.value);
      if (cookie) headers.set("cookie", cookie);
    }
    const response = await fetch(upstream, {
      method: request.method,
      headers,
      body: request.method === "GET" ? undefined : await request.arrayBuffer(),
      cache: "no-store",
      redirect: "manual",
      signal: AbortSignal.timeout(20000),
    });
    if (/^media\/\d+$/.test(endpoint) && response.ok) {
      return new NextResponse(response.body, { headers: {
        "Content-Type": response.headers.get("content-type") || "application/octet-stream",
        "Cache-Control": "no-cache", "X-Content-Type-Options": "nosniff",
      }});
    }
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
