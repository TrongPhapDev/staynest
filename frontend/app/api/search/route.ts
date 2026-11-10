import { NextRequest, NextResponse } from "next/server";

const allowed = [
  "city",
  "checkIn",
  "checkOut",
  "adults",
  "children",
  "rooms",
  "propertyType",
  "starRating",
  "minTotalPrice",
  "maxTotalPrice",
  "page",
  "size",
  "sort",
];

export async function GET(request: NextRequest) {
  const upstream = new URL(
    "/api/v1/public/properties/search",
    process.env.STAYNEST_API_URL || "http://127.0.0.1:8080",
  );
  for (const key of allowed) {
    const value = request.nextUrl.searchParams.get(key);
    if (value !== null) upstream.searchParams.set(key, value);
  }
  try {
    const response = await fetch(upstream, {
      cache: "no-store",
      signal: AbortSignal.timeout(8000),
    });
    if (!response.ok) {
      return NextResponse.json(
        {
          message:
            response.status === 400
              ? "Thông tin tìm kiếm chưa hợp lệ. Vui lòng kiểm tra điểm đến, ngày ở và số khách."
              : "Dịch vụ tìm kiếm tạm thời chưa sẵn sàng. Vui lòng thử lại sau.",
        },
        { status: response.status === 400 ? 400 : 503 },
      );
    }
    return NextResponse.json(await response.json(), {
      headers: { "Cache-Control": "no-store" },
    });
  } catch {
    return NextResponse.json(
      { message: "Chưa kết nối được dịch vụ tìm kiếm. Vui lòng thử lại sau." },
      { status: 503 },
    );
  }
}
