import { NextRequest, NextResponse } from "next/server";
import { publicGet, positiveId } from "../../../../lib/guest/public-api";

export async function GET(
  request: NextRequest,
  { params }: { params: Promise<{ id: string }> },
) {
  const { id } = await params;
  const page = request.nextUrl.searchParams.get("page") || "0";
  if (!positiveId(id) || !/^\d{1,6}$/.test(page))
    return NextResponse.json(
      { message: "Địa chỉ chỗ nghỉ hoặc trang chưa hợp lệ." },
      { status: 400 },
    );
  const [property, rooms, experience] = await Promise.all([
    publicGet(`public/properties/${id}`),
    publicGet(`room-types?propertyId=${id}&page=${page}&size=10`),
    publicGet(`properties/${id}/experience`),
  ]);
  if (!property.ok)
    return NextResponse.json(
      {
        message:
          property.status === 404
            ? "Chỗ nghỉ không tồn tại hoặc chưa được công khai."
            : "Chưa tải được chỗ nghỉ. Vui lòng thử lại.",
      },
      { status: property.status },
    );
  if (!rooms.ok)
    return NextResponse.json(
      { message: "Chưa tải được danh sách phòng. Vui lòng thử lại." },
      { status: rooms.status },
    );
  return NextResponse.json(
    {
      property: property.body.data,
      rooms: rooms.body.data,
      experience: experience.ok ? experience.body.data : null,
      experienceUnavailable: !experience.ok,
    },
    { headers: { "Cache-Control": "no-store" } },
  );
}
