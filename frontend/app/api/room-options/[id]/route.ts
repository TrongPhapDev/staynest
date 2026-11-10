import { NextRequest, NextResponse } from "next/server";
import { publicGet, positiveId } from "../../../../lib/guest/public-api";

export async function GET(
  request: NextRequest,
  { params }: { params: Promise<{ id: string }> },
) {
  const { id } = await params;
  const query = request.nextUrl.searchParams;
  const page = query.get("page") || "0";
  const from = query.get("from");
  const to = query.get("to");
  if (
    !positiveId(id) ||
    !/^\d{1,6}$/.test(page) ||
    !!from !== !!to ||
    (from &&
      (!/^\d{4}-\d{2}-\d{2}$/.test(from) || !/^\d{4}-\d{2}-\d{2}$/.test(to!)))
  )
    return NextResponse.json(
      { message: "Thông tin phòng hoặc ngày ở chưa hợp lệ." },
      { status: 400 },
    );
  const [rates, availability] = await Promise.all([
    publicGet(`rate-plans?roomTypeId=${id}&page=${page}&size=10`),
    from && to
      ? publicGet(
          `availability?${new URLSearchParams({ roomTypeId: id, from, to })}`,
        )
      : Promise.resolve(null),
  ]);
  const failed = !rates.ok
    ? rates
    : availability && !availability.ok
      ? availability
      : null;
  if (failed)
    return NextResponse.json(
      {
        message:
          failed.status === 404
            ? "Phòng hoặc gói giá không còn được công khai."
            : "Chưa kiểm tra được phòng và gói giá. Vui lòng thử lại.",
      },
      { status: failed.status },
    );
  if (!rates.ok)
    return NextResponse.json(
      { message: "Chưa tải được gói giá." },
      { status: 503 },
    );
  return NextResponse.json(
    {
      rates: rates.body.data,
      availability: availability?.ok ? availability.body.data : null,
    },
    { headers: { "Cache-Control": "no-store" } },
  );
}
