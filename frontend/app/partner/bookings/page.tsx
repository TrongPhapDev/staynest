"use client";
import { useState } from "react";
import { PropertySelect } from "../../../components/partner-selection";
import { BookingList } from "../../../components/booking-list";
export default function PropertyBookings() {
  const [property, setProperty] = useState("");
  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">VẬN HÀNH LƯU TRÚ</span>
        <h1>Đơn của cơ sở</h1>
        <p>Xem lịch đến/đi, check-in, hoàn tất và ghi nhận no-show.</p>
      </div>
      <div className="surface-card">
        <PropertySelect value={property} onChange={setProperty} />
      </div>
      {property ? (
        <BookingList
          key={property}
          mode="property"
          propertyId={Number(property)}
        />
      ) : (
        <p className="empty-card">Chọn cơ sở để xem đơn.</p>
      )}
    </>
  );
}
