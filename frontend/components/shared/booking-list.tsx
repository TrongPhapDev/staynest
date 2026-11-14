"use client";
import { useAuth } from "./auth-provider";
import { useEffect, useState } from "react";
import { useApiClient } from "./auth-provider";
import { StayImage } from "./stay-image";
import { Icon } from "./icon";
import { catalogLabel } from "../../lib/shared/catalog-label";
import Link from "next/link";
import {
  type BookingSummary,
  type Page,
  money,
  time,
  statusNames,
} from "../../types/shared/booking";
import { useApiData, ErrorBox, Pager, Status, Empty } from "./app-ui";
import { displayDate } from "./trip-ui";
import { PropertySelect } from "./partner-selection";
import { useSearchParams } from "next/navigation";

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
  const { api } = useApiClient();
  const { portal } = useAuth();
  const searchParams = useSearchParams();
  const [page, setPage] = useState(0),
    [status, setStatus] = useState("");
  const [keyword, setKeyword] = useState("");
  const [arrival, setArrival] = useState(searchParams.get("arrival") || "");
  const [departure, setDeparture] = useState(searchParams.get("departure") || "");
  const [filters, setFilters] = useState({ keyword: "", arrival: searchParams.get("arrival") || "", departure: searchParams.get("departure") || "" });
  const [selectedProperty, setSelectedProperty] = useState("");
  const [actionBusy, setActionBusy] = useState(false);
  const [actionError, setActionError] = useState("");
  const [actionMessage, setActionMessage] = useState("");

  const params = new URLSearchParams({
    page: String(page),
    size: "10",
    sort: "createdAt,desc",
  });
  if (status) params.set("status", status);
  if (mode === "property") {
    if (filters.keyword) params.set("keyword", filters.keyword);
    if (filters.arrival) params.set("arrival", filters.arrival);
    if (filters.departure) params.set("departure", filters.departure);
  }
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
  const ids = [...new Set(data?.content.map((item) => item.propertyId) || [])].join(",");
  const [properties, setProperties] = useState<
    Record<number, { name: string; city?: string; image?: string | null }>
  >({});

  useEffect(() => {
    if (mode !== "my" || !ids) return;
    let live = true;
    Promise.all(
      ids.split(",").map(async (id) => {
        try {
          const property = await api<{
            name: string;
            city: string;
            primaryImageUrl?: string;
          }>(`public/properties/${id}`, {}, false);
          const gallery = await api<{ photos: { url: string }[] }>(
            `properties/${id}/experience`,
            {},
            false,
          ).catch(() => null);
          return [
            Number(id),
            {
              name: catalogLabel(property.name),
              city: property.city,
              image: gallery?.photos[0]?.url || property.primaryImageUrl || null,
            },
          ] as const;
        } catch {
          return null;
        }
      }),
    ).then((items) => {
      if (live)
        setProperties(
          Object.fromEntries(items.filter((item) => item !== null)),
        );
    });
    return () => {
      live = false;
    };
  }, [ids, mode, api]);

  async function handleAction(
    bookingId: number,
    action: "check-in" | "complete" | "no-show",
  ) {
    const label =
      action === "check-in"
        ? "nhận phòng (Check-in)"
        : action === "complete"
          ? "hoàn tất lưu trú (Check-out)"
          : "báo vắng mặt (No-show)";
    if (!window.confirm(`Xác nhận ${label} cho đơn #${bookingId}?`)) return;
    setActionBusy(true);
    setActionError("");
    setActionMessage("");
    try {
      await api(`bookings/${bookingId}/${action}`, { method: "POST" });
      setActionMessage(`Đã ghi nhận ${label} cho đơn #${bookingId}.`);
      reload();
    } catch (e) {
      setActionError((e as Error).message);
    } finally {
      setActionBusy(false);
    }
  }

  return (
    <section className={mode === "my" ? "guest-bookings" : "managed-bookings"}>
      {/* Status tabs for Guest or Property Manager */}
      {(mode === "my" || mode === "property") && (
        <nav className="booking-status-tabs" aria-label="Lọc đơn nhanh">
          {[
            ["", "Tất cả"],
            ["PENDING", "Chờ thanh toán"],
            ["CONFIRMED", "Chờ nhận phòng"],
            ["CHECKED_IN", "Đang lưu trú"],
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

      <div className={`table-toolbar ${mode === "property" ? "partner-booking-filters" : ""}`}>
        {mode === "property" && <>
          <label className="partner-booking-keyword">
            Mã đơn hoặc tên khách
            <input aria-label="Mã đơn hoặc tên khách" placeholder="Nhập mã đơn, tên liên hệ" value={keyword} onChange={(event) => setKeyword(event.target.value)} onKeyDown={(event) => { if (event.key === "Enter") { event.preventDefault(); setFilters({ keyword: keyword.trim(), arrival, departure }); setPage(0); } }} />
          </label>
          <label>
            Ngày nhận phòng
            <input aria-label="Ngày nhận phòng" type="date" value={arrival} onChange={(event) => setArrival(event.target.value)} />
          </label>
          <label>
            Ngày trả phòng
            <input aria-label="Ngày trả phòng" type="date" value={departure} onChange={(event) => setDeparture(event.target.value)} />
          </label>
          <button className="blue-button" type="button" onClick={() => { setFilters({ keyword: keyword.trim(), arrival, departure }); setPage(0); }}>Tìm đơn</button>
        </>}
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
        <button className="outline-button" type="button" onClick={reload}>
          Làm mới
        </button>
      </div>

      {actionMessage && (
        <p role="status" className="success-box" style={{ marginBottom: 16 }}>
          {actionMessage}
        </p>
      )}
      {actionError && <ErrorBox message={actionError} />}
      {error && <ErrorBox message={error} retry={reload} />}
      {loading && <p role="status">Đang tải danh sách đơn…</p>}
      {!loading && data?.content.length === 0 && (
        <Empty>
          Chưa có đơn phù hợp.{" "}
          <Link className="text-link" href="/">
            Tìm chỗ nghỉ
          </Link>
        </Empty>
      )}

      {mode === "my" ? (
        <div className="booking-grid guest-trip-list">
          {data?.content.map((item) => {
            const property = properties[item.propertyId];
            return (
              <article className="surface-card booking-list-card" key={item.id}>
                <div className="trip-card-photo">
                  <StayImage
                    src={property?.image}
                    name={property?.name || `Chỗ nghỉ #${item.propertyId}`}
                  />
                </div>
                <div className="trip-card-content">
                  <div className="trip-card-meta">
                    <span>Đơn #{item.id}</span>
                    <Status value={item.status} />
                  </div>
                  <h2>{property?.name || `Chỗ nghỉ #${item.propertyId}`}</h2>
                  {property?.city && (
                    <p className="trip-card-city">
                      <Icon name="pin" size={15} />
                      {property.city}
                    </p>
                  )}
                  <dl className="trip-card-dates">
                    <div>
                      <dt>Nhận phòng</dt>
                      <dd>{displayDate(item.checkInDate)}</dd>
                    </div>
                    <div>
                      <dt>Trả phòng</dt>
                      <dd>{displayDate(item.checkOutDate)}</dd>
                    </div>
                  </dl>
                  <p className="trip-card-guests">
                    <Icon name="people" size={16} />
                    {item.adults} người lớn · {item.children} trẻ em
                  </p>
                  {item.expiresAt && (
                    <p className="trip-card-expiry">
                      Giữ phòng đến {time(item.expiresAt)}
                    </p>
                  )}
                </div>
                <div className="trip-card-actions">
                  <span>Tổng tiền đặt phòng</span>
                  <strong>{money(item.totalPrice)}</strong>
                  <Link
                    className="blue-button"
                    href={`${portal === "guest" ? "" : `/${portal}`}/bookings/${item.id}`}
                  >
                    Xem chi tiết đơn
                  </Link>
                </div>
              </article>
            );
          })}
        </div>
      ) : (
        data &&
        data.content.length > 0 && (
          <div className="surface-card managed-bookings-panel">
            <div className="table-scroll">
              <table className="partner-table">
                <thead>
                  <tr>
                    <th>Đơn phòng</th>
                    <th>Kỳ lưu trú</th>
                    <th>Số khách</th>
                    <th>Trạng thái</th>
                    <th>Tổng tiền</th>
                    <th>Thao tác vận hành</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((item) => {
                    const nights = Math.max(
                      1,
                      Math.round(
                        (Date.parse(item.checkOutDate) -
                          Date.parse(item.checkInDate)) /
                          86400000,
                      ),
                    );
                    return (
                      <tr key={item.id}>
                        <td>
                          <strong>#{item.id}</strong>
                          <small>
                            {nights} đêm · Cơ sở #{item.propertyId}
                          </small>
                        </td>
                        <td>
                          {displayDate(item.checkInDate)}
                          <small>đến {displayDate(item.checkOutDate)}</small>
                        </td>
                        <td>
                          {item.adults} người lớn
                          <small>{item.children} trẻ em</small>
                        </td>
                        <td>
                          <Status value={item.status} />
                        </td>
                        <td className="money-cell">{money(item.totalPrice)}</td>
                        <td>
                          <div
                            style={{
                              display: "flex",
                              gap: 6,
                              alignItems: "center",
                              flexWrap: "wrap",
                            }}
                          >
                            {(portal === "partner" || portal === "admin") &&
                              item.status === "CONFIRMED" && (
                                <>
                                  <button
                                    type="button"
                                    disabled={actionBusy}
                                    className="op-btn check-in"
                                    onClick={() =>
                                      handleAction(item.id, "check-in")
                                    }
                                  >
                                    Nhận phòng
                                  </button>
                                  <button
                                    type="button"
                                    disabled={actionBusy}
                                    className="op-btn no-show"
                                    onClick={() =>
                                      handleAction(item.id, "no-show")
                                    }
                                  >
                                    No-show
                                  </button>
                                </>
                              )}
                            {(portal === "partner" || portal === "admin") &&
                              item.status === "CHECKED_IN" && (
                                <button
                                  type="button"
                                  disabled={actionBusy}
                                  className="op-btn complete"
                                  onClick={() =>
                                    handleAction(item.id, "complete")
                                  }
                                >
                                  Hoàn tất
                                </button>
                              )}
                            <Link
                              className="outline-button"
                              href={`${portal === "guest" ? "" : `/${portal}`}/bookings/${item.id}`}
                            >
                              Xem chi tiết đơn
                            </Link>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        )
      )}
      {data && (
        <Pager page={page} total={data.meta.totalPages} onChange={setPage} />
      )}
    </section>
  );
}
