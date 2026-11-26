import { NextResponse } from "next/server";
import { publicGet } from "../../../../lib/guest/public-api";

export async function GET(_request: Request, {params}: {params: Promise<{slot: string}>}) {
  const {slot} = await params;
  if (!/^[a-z-]{1,40}$/.test(slot)) return new NextResponse(null, {status:404});
  try {
    const content = await publicGet("site-content");
    const path = content.ok ? content.body.data?.[slot]?.url : null;
    if (typeof path !== "string" || !/^\/api\/v1\/media\/[1-9]\d*$/.test(path)) {
      return NextResponse.redirect(new URL(`/images/${slot}.jpg`, _request.url));
    }
    const response = await fetch(new URL(path, process.env.STAYNEST_API_URL || "http://127.0.0.1:8080"), {cache:"no-store",signal:AbortSignal.timeout(15000)});
    if (!response.ok) return new NextResponse(null,{status:response.status});
    return new NextResponse(response.body, {headers:{"Content-Type": response.headers.get("content-type") || "image/webp", "Cache-Control":"no-cache", "X-Content-Type-Options":"nosniff"}});
  } catch { return new NextResponse(null,{status:503}); }
}
