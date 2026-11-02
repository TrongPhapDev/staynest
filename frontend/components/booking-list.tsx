"use client";
import { useState } from "react";
import Link from "next/link";
import {
  type BookingSummary,
  type Page,
  money,
  time,
  statusNames,
} from "../lib/booking-types";
import { useApiData, ErrorBox, Pager, Status, Empty } from "./app-ui";
import { displayDate } from "./trip-ui";
import { PropertySelect } from "./partner-selection";
const statuses = [
  "PENDING",
  "CONFIRMED",
  "CHECKED_IN",
  "COMPLETED",
  "CANCELLED",
  "EXPIRED",
  "NO_SHOW",
];
export function BookingList({
  mode = "my",
  propertyId,
}: {
  mode?: "my" | "property" | "all";
  propertyId?: number;
}) {
  const [page, setPage] = useState(0),
    [status, setStatus] = useState("");
  const [selectedProperty, setSelectedProperty] = useState("");
  const params = new URLSearchParams({
    page: String(page),
    size: "10",
    sort: "createdAt,desc",
  });
  if (status) params.set("status", status);
  if (mode === "all" && selectedProperty)
    params.set("propertyId", selectedProperty);
  const path =
    mode === "my"
      ? "bookings/my"
      : mode === "all"
        ? "bookings"
        : propertyId
          ? `bookings/property/${propertyId}`
          : null;
  const { data, error, loading, reload } = useApiData<Page<BookingSummary>>(
    path ? `${path}?${params}` : null,
  );
  return (
    <section>
      {mode === "my" && (
        <nav className="booking-status-tabs" aria-label="Lọc đơn nhanh">
          {[
            ["", "Tất cả"],
            ["PENDING", "Chờ thanh toán"],
            ["CONFIRMED", "Đã xác nhận"],
            ["COMPLETED", "Đã hoàn tất"],
            ["CANCELLED", "Đã hủy"],
          ].map(([value, label]) => (
            <button
              key={value}
              aria-pressed={status === value}
              onClick={() => {
                setStatus(value);
                setPage(0);
              }}
            >
              {label}
            </button>
          ))}
        </nav>
      )}
      <div className="table-toolbar">
        {mode === "all" && (
          <PropertySelect
            allowAll
            value={selectedProperty}
            onChange={(value) => {
              setSelectedProperty(value);
              setPage(0);
            }}
          />
        )}
        <label>
          Trạng thái
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
          >
            <option value="">Tất cả</option>
            {statuses.map((value) => (
              <option key={value} value={value}>
                {statusNames[value] || value}
              </option>
            ))}
          </select>
        </label>
        <button className="outline-button" onClick={reload}>
          Làm mới
        </button>
      </div>
      {error && <ErrorBox message={error} retry={reload} />}{" "}
      {loading && <p role="status">Đang tải danh sách đơn…</p>}
      {!loading && data?.content.length === 0 && (
        <Empty>
          Chưa có đơn phù hợp.{" "}
          <Link className="text-link" href="/">
            Tìm chỗ nghỉ
          </Link>
        </Empty>
      )}
      <div className="booking-grid">
        {data?.content.map((item) => (
          <article className="surface-card booking-list-card" key={item.id}>
            <div>
              <span className="eyebrow">
                ĐƠN #{item.id} · CƠ SỞ #{item.propertyId}
              </span>
              <Status value={item.status} />
            </div>
            <h2>
              {displayDate(item.checkInDate)} → {displayDate(item.checkOutDate)}
            </h2>
            <p>
              {item.adults} người lớn · {item.children} trẻ em
            </p>
            <strong>{money(item.totalPrice)}</strong>
            {item.expiresAt && (
              <p className="muted-note">
                Hạn giữ phòng: {time(item.expiresAt)}
              </p>
            )}
            <Link className="blue-button" href={`/bookings/${item.id}`}>
              Xem chi tiết đơn <span>→</span>
            </Link>
          </article>
        ))}
      </div>
      {data && (
        <Pager page={page} total={data.meta.totalPages} onChange={setPage} />
      )}
    </section>
  );
}
