"use client";

import { useSearchParams } from "next/navigation";
import { BookingList } from "../../../components/shared/booking-list";

export default function PropertyBookingsPage() {
  const query = useSearchParams();
  const propertyId = Number(query.get("propertyId"));
  return <div className="partner-page">
    <header className="partner-page-heading"><div><p className="partner-eyebrow">VẬN HÀNH</p><h1>Đơn đặt phòng</h1><p>Theo dõi đặt chỗ, trạng thái lưu trú và thao tác nhận/trả phòng.</p></div></header>
    <BookingList mode="property" propertyId={Number.isFinite(propertyId) && propertyId > 0 ? propertyId : undefined} />
  </div>;
}
