"use client";

import { useEffect, useState, useRef } from "react";
import Link from "next/link";
import { useSearchParams, useRouter } from "next/navigation";
import { useApiClient } from "../shared/auth-provider";
import { PropertySelect } from "../shared/partner-selection";
import { Icon } from "../shared/icon";
import { money, statusNames, type BookingSummary, type Booking, type Page } from "../../types/shared/booking";
import { dateInVietnam } from "../shared/search-form";
import { displayDate } from "../shared/trip-ui";

const STATUS_TABS = [
  { key: "", label: "Tất cả đơn" },
  { key: "PENDING", label: "Chờ thanh toán" },
  { key: "EXPIRED", label: "Hết hạn" },
  { key: "CONFIRMED", label: "Sắp đến / Chờ nhận phòng" },
  { key: "CHECKED_IN", label: "Đang lưu trú" },
  { key: "COMPLETED", label: "Đã hoàn tất" },
  { key: "CANCELLED", label: "Đã hủy" },
  { key: "NO_SHOW", label: "Khách vắng mặt" },
];

export function PartnerBookingsView() {
  const searchParams = useSearchParams();
  const router = useRouter();
  const { api } = useApiClient();

  const propertyParam = searchParams.get("propertyId") || "";
  const [property, setProperty] = useState(propertyParam);

  const statusParam = searchParams.get("status") || "";
  const operation = searchParams.get("operation");
  const todayStr = dateInVietnam();
  const [statusTab, setStatusTab] = useState(statusParam);
  const [arrival, setArrival] = useState(operation === "arrival" ? todayStr : "");
  const [departure, setDeparture] = useState(operation === "departure" ? todayStr : "");
  const [searchQuery, setSearchQuery] = useState("");
  const [page, setPage] = useState(0);
  const [keyword, setKeyword] = useState("");
  const request = useRef(0);

  useEffect(() => {
    setStatusTab(STATUS_TABS.some(tab => tab.key === statusParam) ? statusParam : "");
    setArrival(operation === "arrival" ? todayStr : "");
    setDeparture(operation === "departure" ? todayStr : "");
    setPage(0);
  }, [statusParam, operation, todayStr]);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [bookingPage, setBookingPage] = useState<Page<BookingSummary> | null>(null);

  // Operational Action states
  const [actionBusyId, setActionBusyId] = useState<number | null>(null);
  const [actionMessage, setActionMessage] = useState<{ text: string; type: "success" | "error" } | null>(null);

  // Detail Modal state
  const detailDialog = useRef<HTMLDialogElement>(null);
  const detailRequest = useRef(0);
  const [detailModalId, setDetailModalId] = useState<number | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [bookingDetail, setBookingDetail] = useState<Booking | null>(null);

  useEffect(() => {
    if (propertyParam) {
      if (propertyParam !== property) {
        setProperty(propertyParam);
      }
    } else if (!property) {
      api<Page<{ id: number }>>("partner/properties/mine?page=0&size=10")
        .then((res) => {
          if (res?.content && res.content.length > 0) {
            setProperty(String(res.content[0].id));
          }
        })
        .catch(() => {});
    }
  }, [propertyParam, property, api]);

  const handlePropertyChange = (newId: string) => {
    setProperty(newId);
    setPage(0);
    if (newId) {
      router.push(`/partner/bookings?propertyId=${newId}`);
    } else {
      router.push("/partner/bookings");
    }
  };

  // Load Bookings
  const fetchBookings = async () => {
    const current = ++request.current;
    if (!property) {
      setBookingPage(null);
      return;
    }
    setLoading(true);
    setError("");
    setBookingPage(null);
    try {
      const params = new URLSearchParams({
        page: String(page),
        size: "15",
        sort: "createdAt,desc",
      });
      if (statusTab) {
        params.set("status", statusTab);
      }
      if (keyword) params.set("keyword", keyword);
      if (arrival) params.set("arrival", arrival);
      if (departure) params.set("departure", departure);
      const res = await api<Page<BookingSummary>>(`partner/bookings/property/${property}?${params}`);
      if (current === request.current) setBookingPage(res);
    } catch (err) {
      if (current === request.current) setError(err instanceof Error ? err.message : "Chưa tải được danh sách đơn");
    } finally {
      if (current === request.current) setLoading(false);
    }
  };

  useEffect(() => {
    fetchBookings();
    return () => { request.current++; };
  }, [property, statusTab, page, keyword, arrival, departure]);

  useEffect(() => {
    const dialog = detailDialog.current;
    if (detailModalId !== null && dialog && !dialog.open) dialog.showModal();
  }, [detailModalId]);

  function closeDetail() {
    detailRequest.current++;
    setDetailModalId(null);
  }

  // Load Booking Detail
  const openDetail = async (id: number) => {
    const revision = ++detailRequest.current;
    setDetailModalId(id);
    setDetailLoading(true);
    setBookingDetail(null);
    try {
      const res = await api<Booking>(`partner/bookings/${id}`);
      if (revision === detailRequest.current) setBookingDetail(res);
    } catch (err) {
      if (revision !== detailRequest.current) return;
      setActionMessage({
        text: err instanceof Error ? err.message : "Không thể tải chi tiết đơn",
        type: "error",
      });
    } finally {
      if (revision === detailRequest.current) setDetailLoading(false);
    }
  };

  // Execute Operational Action (Check-in, Complete, No-show)
  const handleAction = async (id: number, action: "check-in" | "complete" | "no-show") => {
    const actionNames = {
      "check-in": "xác nhận Check-in cho khách",
      complete: "hoàn tất lưu trú (Check-out)",
      "no-show": "báo khách vắng mặt (No-show)",
    };

    if (!window.confirm(`Bạn có chắc chắn muốn ${actionNames[action]} cho đơn #${id}?`)) {
      return;
    }

    setActionBusyId(id);
    setActionMessage(null);
    try {
      await api(`partner/bookings/${id}/${action}`, { method: "POST" });
      setActionMessage({
        text: `Đã ${actionNames[action]} thành công cho đơn #${id}.`,
        type: "success",
      });
      fetchBookings();
      if (detailModalId === id && detailDialog.current?.open) {
        openDetail(id);
      }
    } catch (err) {
      setActionMessage({
        text: err instanceof Error ? err.message : `Chưa thể thực hiện ${action}`,
        type: "error",
      });
    } finally {
      setActionBusyId(null);
    }
  };

  const filteredList = bookingPage?.content ?? [];

  return (
    <div className="partner-bookings-container">
      <header className="partner-page-intro">
        <div><h1>Đơn của cơ sở</h1><p>Tìm đơn, theo dõi khách đến và xử lý nhận hoặc trả phòng.</p></div>
      </header>

      {/* Property Selector Card */}
      <div className="partner-card-panel" style={{ padding: "16px 20px", marginBottom: 20 }}>
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: 16 }}>
          <div style={{ flex: "1 1 320px", maxWidth: 500 }}>
            <label style={{ display: "block", fontSize: 12, fontWeight: 700, color: "var(--partner-slate-600)", marginBottom: 6 }}>
              CHỌN CƠ SỞ LƯU TRÚ
            </label>
            <PropertySelect value={property} onChange={handlePropertyChange} />
          </div>
          {property && (
            <div style={{ display: "flex", gap: 12, alignItems: "center" }}>
              <div style={{ background: "var(--partner-slate-100)", padding: "8px 14px", borderRadius: "var(--partner-radius-md)", fontSize: 12 }}>
                <span style={{ color: "var(--partner-slate-500)" }}>Hôm nay: </span>
                <strong style={{ color: "var(--partner-slate-800)" }}>{displayDate(todayStr)}</strong>
              </div>
              <button
                type="button"
                onClick={fetchBookings}
                className="partner-btn-secondary"
                style={{ display: "flex", alignItems: "center", gap: 6, padding: "8px 14px", fontSize: 12 }}
                disabled={loading}
              >
                <span>Làm mới</span>
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Action Notification Alert */}
      {actionMessage && (
        <div
          style={{
            padding: "12px 16px",
            borderRadius: "var(--partner-radius-md)",
            marginBottom: 16,
            display: "flex",
            alignItems: "center",
            justifyContent: "space-between",
            background: actionMessage.type === "success" ? "var(--partner-emerald-50)" : "var(--partner-rose-50)",
            color: actionMessage.type === "success" ? "var(--partner-emerald-700)" : "var(--partner-rose-600)",
            border: `1px solid ${actionMessage.type === "success" ? "var(--partner-emerald-600)" : "var(--partner-rose-600)"}`,
            fontSize: 13,
          }}
        >
          <span>{actionMessage.text}</span>
          <button
            type="button"
            onClick={() => setActionMessage(null)}
            style={{ background: "none", border: 0, cursor: "pointer", color: "inherit", fontWeight: 700 }}
          >
            ✕
          </button>
        </div>
      )}

      {!property ? (
        <div className="partner-card-panel" style={{ padding: "48px 24px", textAlign: "center" }}>
          <div style={{ width: 56, height: 56, margin: "0 auto 16px", borderRadius: "50%", background: "var(--partner-slate-100)", display: "flex", alignItems: "center", justifyContent: "center", color: "var(--partner-slate-500)" }}>
            <Icon name="building" size={28} />
          </div>
          <h2 style={{ fontSize: 18, fontWeight: 700, margin: "0 0 6px", color: "var(--partner-slate-800)" }}>
            Chưa chọn cơ sở lưu trú
          </h2>
          <p style={{ color: "var(--partner-slate-500)", fontSize: 13, margin: 0, maxWidth: 440, marginLeft: "auto", marginRight: "auto" }}>
            Vui lòng chọn cơ sở lưu trú ở trên để tải danh sách các đơn đặt phòng, theo dõi khách đến và thực hiện thao tác nhận phòng.
          </p>
        </div>
      ) : (
        <>
          {/* Status Tabs Bar */}
          <div className="booking-tabs-bar">
            {STATUS_TABS.map((tab) => (
              <button
                key={tab.key}
                type="button"
                aria-pressed={statusTab === tab.key}
                className={`booking-tab-btn ${statusTab === tab.key ? "active" : ""}`}
                onClick={() => {
                  setStatusTab(tab.key);
                  setPage(0);
                }}
              >
                {tab.label}
              </button>
            ))}
          </div>

          <form className="performance-card booking-search-panel" onSubmit={event => {
            event.preventDefault();
            setPage(0);
            setKeyword(searchQuery.trim().replace(/^#(?=\d+$)/, ""));
          }}>
            <label>Mã đơn hoặc tên khách<input maxLength={100} value={searchQuery} onChange={event => setSearchQuery(event.target.value)} placeholder="Ví dụ #104 hoặc tên khách" /></label>
            <label>Ngày nhận phòng<input type="date" value={arrival} onChange={event => { setArrival(event.target.value); setPage(0); }} /></label>
            <label>Ngày trả phòng<input type="date" value={departure} onChange={event => { setDeparture(event.target.value); setPage(0); }} /></label>
            <button className="blue-button" type="submit"><Icon name="search" size={16} />Tìm đơn</button>
            {(searchQuery || keyword || arrival || departure) && <button className="outline-button" type="button" onClick={() => {
              setSearchQuery(""); setKeyword(""); setArrival(""); setDeparture(""); setPage(0);
            }}>Xóa bộ lọc</button>}
          </form>

          {/* Table Panel */}
          <div className="partner-card-panel">
            <div className="partner-table-heading">
              <h2>Danh sách đơn</h2>
              {bookingPage && <span>{bookingPage.meta.totalElements.toLocaleString("vi-VN")} đơn</span>}
            </div>
            <div className="partner-table-scroll">
              <table className="partner-table">
                <thead>
                  <tr>
                    <th>Mã đơn</th>
                    <th>Thời gian lưu trú</th>
                    <th>Số khách</th>
                    <th>Tổng tiền</th>
                    <th>Trạng thái</th>
                    <th style={{ textAlign: "right" }}>Thao tác vận hành</th>
                  </tr>
                </thead>
                <tbody>
                  {loading ? (
                    <tr>
                      <td colSpan={6} style={{ textAlign: "center", padding: "48px 16px", color: "var(--partner-slate-500)" }}>
                        <div style={{ display: "inline-block", width: 24, height: 24, border: "3px solid var(--partner-blue-600)", borderTopColor: "transparent", borderRadius: "50%", animation: "spin 0.8s linear infinite" }} />
                        <div style={{ marginTop: 8, fontSize: 13 }}>Đang tải danh sách đơn đặt phòng...</div>
                      </td>
                    </tr>
                  ) : error ? (
                    <tr>
                      <td colSpan={6} style={{ textAlign: "center", padding: "36px 16px", color: "var(--partner-rose-600)" }}>
                        <div>{error}</div>
                        <button type="button" onClick={fetchBookings} className="partner-btn-secondary" style={{ marginTop: 10 }}>
                          Thử lại
                        </button>
                      </td>
                    </tr>
                  ) : filteredList.length === 0 ? (
                    <tr>
                      <td colSpan={6} style={{ textAlign: "center", padding: "48px 16px", color: "var(--partner-slate-500)" }}>
                        <div style={{ fontSize: 16, fontWeight: 700, color: "var(--partner-slate-700)", marginBottom: 4 }}>
                          Không có đơn đặt phòng nào
                        </div>
                        <div style={{ fontSize: 13 }}>
                          {(keyword || arrival || departure) ? "Không tìm thấy kết quả phù hợp với từ khóa tìm kiếm." : "Cơ sở chưa phát sinh đơn đặt phòng trong mục này."}
                        </div>
                      </td>
                    </tr>
                  ) : (
                    filteredList.map((booking) => {
                      const isArrivalToday = booking.checkInDate === todayStr;
                      const isDepartureToday = booking.checkOutDate === todayStr;
                      const isBusy = actionBusyId === booking.id;

                      return (
                        <tr key={booking.id}>
                          <td>
                            <strong style={{ color: "var(--partner-slate-900)" }}>#{booking.id}</strong>
                            {booking.createdAt && (
                              <div style={{ fontSize: 11, color: "var(--partner-slate-400)", marginTop: 2 }}>
                                Đặt lúc: {new Date(booking.createdAt).toLocaleDateString("vi-VN")}
                              </div>
                            )}
                          </td>
                          <td>
                            <div style={{ display: "flex", alignItems: "center", gap: 6 }}>
                              <strong style={{ color: isArrivalToday ? "var(--partner-emerald-700)" : "inherit" }}>
                                {displayDate(booking.checkInDate)}
                              </strong>
                              <span style={{ color: "var(--partner-slate-400)" }}>➔</span>
                              <strong style={{ color: isDepartureToday ? "var(--partner-rose-600)" : "inherit" }}>
                                {displayDate(booking.checkOutDate)}
                              </strong>
                            </div>
                            {isArrivalToday && (
                              <span style={{ fontSize: 10, background: "var(--partner-emerald-50)", color: "var(--partner-emerald-700)", padding: "1px 6px", borderRadius: 4, fontWeight: 700 }}>
                                ĐẾN HÔM NAY
                              </span>
                            )}
                            {isDepartureToday && (
                              <span style={{ fontSize: 10, background: "var(--partner-rose-50)", color: "var(--partner-rose-600)", padding: "1px 6px", borderRadius: 4, fontWeight: 700 }}>
                                RỜI ĐI HÔM NAY
                              </span>
                            )}
                          </td>
                          <td>
                            <span>{booking.adults} người lớn</span>
                            {booking.children > 0 && <span style={{ color: "var(--partner-slate-500)" }}>, {booking.children} trẻ em</span>}
                          </td>
                          <td>
                            <strong style={{ color: "var(--partner-slate-900)" }}>{money(booking.totalPrice)}</strong>
                          </td>
                          <td>
                            <span className={`status-pill status-${booking.status.toLowerCase()}`}>
                              {statusNames[booking.status] || booking.status}
                            </span>
                          </td>
                          <td style={{ textAlign: "right" }}>
                            <div style={{ display: "inline-flex", alignItems: "center", gap: 6 }}>
                              {booking.status === "CONFIRMED" && (
                                <>
                                  <button
                                    type="button"
                                    onClick={() => handleAction(booking.id, "check-in")}
                                    className="op-btn check-in"
                                    disabled={isBusy}
                                    title="Nhận phòng cho khách"
                                  >
                                    <Icon name="check" size={13} />
                                    <span>Nhận phòng</span>
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() => handleAction(booking.id, "no-show")}
                                    className="op-btn no-show"
                                    disabled={isBusy}
                                    title="Ghi nhận khách không đến"
                                  >
                                    <span>Khách vắng</span>
                                  </button>
                                </>
                              )}

                              {booking.status === "CHECKED_IN" && (
                                <button
                                  type="button"
                                  onClick={() => handleAction(booking.id, "complete")}
                                  className="op-btn complete"
                                  disabled={isBusy}
                                  title="Khách trả phòng / Hoàn tất"
                                >
                                  <Icon name="check" size={13} />
                                  <span>Trả phòng</span>
                                </button>
                              )}

                              <button
                                type="button"
                                onClick={() => openDetail(booking.id)}
                                style={{
                                  padding: "6px 12px",
                                  borderRadius: "var(--partner-radius-sm)",
                                  border: "1px solid var(--partner-slate-200)",
                                  background: "#ffffff",
                                  fontSize: 12,
                                  fontWeight: 600,
                                  cursor: "pointer",
                                  color: "var(--partner-slate-700)",
                                }}
                              >
                                Chi tiết
                              </button>
                            </div>
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>

            {/* Pagination */}
            {bookingPage && bookingPage.meta.totalPages > 1 && (
              <div style={{ padding: "14px 20px", display: "flex", justifyContent: "space-between", alignItems: "center", borderTop: "1px solid var(--partner-slate-200)", fontSize: 13 }}>
                <span style={{ color: "var(--partner-slate-500)" }}>
                  Trang {bookingPage.meta.page + 1} / {bookingPage.meta.totalPages} (Tổng số {bookingPage.meta.totalElements} đơn)
                </span>
                <div style={{ display: "flex", gap: 8 }}>
                  <button
                    type="button"
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                    disabled={bookingPage.meta.page === 0}
                    style={{ padding: "6px 12px", borderRadius: "var(--partner-radius-sm)", border: "1px solid var(--partner-slate-300)", background: "#ffffff", cursor: "pointer", fontSize: 12 }}
                  >
                    Trang trước
                  </button>
                  <button
                    type="button"
                    onClick={() => setPage((p) => Math.min(bookingPage.meta.totalPages - 1, p + 1))}
                    disabled={bookingPage.meta.page >= bookingPage.meta.totalPages - 1}
                    style={{ padding: "6px 12px", borderRadius: "var(--partner-radius-sm)", border: "1px solid var(--partner-slate-300)", background: "#ffffff", cursor: "pointer", fontSize: 12 }}
                  >
                    Trang sau
                  </button>
                </div>
              </div>
            )}
          </div>
        </>
      )}

      <dialog ref={detailDialog} className="partner-booking-dialog" aria-label="Chi tiết đơn đặt phòng"
        onClose={closeDetail} onClick={event => {
          if (event.target === event.currentTarget) event.currentTarget.close();
        }}>
        <div className="partner-booking-dialog-content">
          <div className="partner-booking-dialog-toolbar">
            <button type="button" className="outline-button" aria-label="Đóng chi tiết đơn"
              onClick={() => detailDialog.current?.close()}><Icon name="close" size={18} /></button>
          </div>
          {detailModalId !== null && (
            <>
            {detailLoading ? (
              <div style={{ textAlign: "center", padding: "48px 0", color: "var(--partner-slate-500)" }}>
                <div style={{ display: "inline-block", width: 24, height: 24, border: "3px solid var(--partner-blue-600)", borderTopColor: "transparent", borderRadius: "50%", animation: "spin 0.8s linear infinite" }} />
                <div style={{ marginTop: 8, fontSize: 13 }}>Đang tải chi tiết đơn #{detailModalId}...</div>
              </div>
            ) : bookingDetail ? (
              <>
                <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", borderBottom: "1px solid var(--partner-slate-200)", paddingBottom: 16, marginBottom: 20 }}>
                  <div>
                    <span className="eyebrow" style={{ fontSize: 11, fontWeight: 700, color: "var(--partner-blue-600)" }}>CHI TIẾT ĐẶT PHÒNG</span>
                    <h2 style={{ fontSize: 20, fontWeight: 800, margin: "2px 0 0", color: "var(--partner-slate-900)" }}>
                      Đơn #{bookingDetail.id}
                    </h2>
                  </div>
                  <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
                    <Link className="text-link" href={`/partner/bookings/${bookingDetail.id}`}>Mở trang chi tiết</Link>
                    <span className={`status-pill status-${bookingDetail.status.toLowerCase()}`}>
                      {statusNames[bookingDetail.status] || bookingDetail.status}
                    </span>
                  </div>
                </div>

                {/* Guest Contact Information */}
                <div style={{ background: "var(--partner-slate-50)", padding: 16, borderRadius: "var(--partner-radius-md)", marginBottom: 20 }}>
                  <h3 style={{ fontSize: 13, fontWeight: 700, margin: "0 0 10px", color: "var(--partner-slate-700)", textTransform: "uppercase" }}>
                    Thông tin liên hệ của khách
                  </h3>
                  <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(180px, 1fr))", gap: 12, fontSize: 13 }}>
                    <div>
                      <span style={{ color: "var(--partner-slate-500)", display: "block", fontSize: 11 }}>Họ tên khách</span>
                      <strong style={{ color: "var(--partner-slate-900)" }}>{bookingDetail.contactName}</strong>
                    </div>
                    <div>
                      <span style={{ color: "var(--partner-slate-500)", display: "block", fontSize: 11 }}>Số điện thoại</span>
                      <a href={`tel:${bookingDetail.contactPhone}`} style={{ color: "var(--partner-blue-600)", fontWeight: 600 }}>
                        {bookingDetail.contactPhone}
                      </a>
                    </div>
                    <div>
                      <span style={{ color: "var(--partner-slate-500)", display: "block", fontSize: 11 }}>Email liên lạc</span>
                      <a href={`mailto:${bookingDetail.contactEmail}`} style={{ color: "var(--partner-blue-600)", fontWeight: 600 }}>
                        {bookingDetail.contactEmail}
                      </a>
                    </div>
                  </div>
                </div>

                {/* Stay details */}
                <div style={{ marginBottom: 20 }}>
                  <h3 style={{ fontSize: 13, fontWeight: 700, margin: "0 0 10px", color: "var(--partner-slate-700)", textTransform: "uppercase" }}>
                    Kỳ lưu trú & Chi tiết từng đêm
                  </h3>
                  <div style={{ display: "flex", gap: 16, marginBottom: 12, fontSize: 13 }}>
                    <div>
                      <span style={{ color: "var(--partner-slate-500)" }}>Nhận phòng: </span>
                      <strong>{displayDate(bookingDetail.checkInDate)}</strong>
                    </div>
                    <div>
                      <span style={{ color: "var(--partner-slate-500)" }}>Trả phòng: </span>
                      <strong>{displayDate(bookingDetail.checkOutDate)}</strong>
                    </div>
                    <div>
                      <span style={{ color: "var(--partner-slate-500)" }}>Số khách: </span>
                      <strong>{bookingDetail.adults} người lớn{bookingDetail.children > 0 ? `, ${bookingDetail.children} trẻ em` : ""}</strong>
                    </div>
                  </div>

                  {/* Night-by-night breakdown */}
                  <table style={{ width: "100%", borderCollapse: "collapse", fontSize: 12, border: "1px solid var(--partner-slate-200)", borderRadius: "var(--partner-radius-sm)" }}>
                    <thead>
                      <tr style={{ background: "var(--partner-slate-100)" }}>
                        <th style={{ padding: "8px 12px", textAlign: "left" }}>Đêm lưu trú</th>
                        <th style={{ padding: "8px 12px", textAlign: "center" }}>Số lượng</th>
                        <th style={{ padding: "8px 12px", textAlign: "right" }}>Giá mỗi đêm</th>
                      </tr>
                    </thead>
                    <tbody>
                      {bookingDetail.details?.map((night, idx) => (
                        <tr key={idx} style={{ borderBottom: "1px solid var(--partner-slate-200)" }}>
                          <td style={{ padding: "8px 12px" }}>{displayDate(night.stayDate)}</td>
                          <td style={{ padding: "8px 12px", textAlign: "center" }}>{night.quantity} phòng</td>
                          <td style={{ padding: "8px 12px", textAlign: "right" }}><strong>{money(night.pricePerNight)}</strong></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {/* Price and Policy Snapshot */}
                <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 16, marginBottom: 24, fontSize: 13 }}>
                  <div style={{ background: "var(--partner-slate-50)", padding: 14, borderRadius: "var(--partner-radius-md)" }}>
                    <span style={{ fontSize: 11, fontWeight: 700, color: "var(--partner-slate-500)", display: "block", marginBottom: 6 }}>
                      TỔNG KẾT THANH TOÁN
                    </span>
                    <div style={{ display: "flex", justifyContent: "space-between", marginBottom: 4 }}>
                      <span>Giá ban đầu:</span>
                      <span>{money(bookingDetail.originalPrice)}</span>
                    </div>
                    {bookingDetail.discountAmount > 0 && (
                      <div style={{ display: "flex", justifyContent: "space-between", color: "var(--partner-emerald-700)", marginBottom: 4 }}>
                        <span>Giảm giá (Khuyến mãi):</span>
                        <span>-{money(bookingDetail.discountAmount)}</span>
                      </div>
                    )}
                    <div style={{ display: "flex", justifyContent: "space-between", fontWeight: 800, fontSize: 15, borderTop: "1px solid var(--partner-slate-200)", paddingTop: 6, color: "var(--partner-slate-900)" }}>
                      <span>Tổng cộng:</span>
                      <span>{money(bookingDetail.totalPrice)}</span>
                    </div>
                  </div>

                  <div style={{ background: "var(--partner-slate-50)", padding: 14, borderRadius: "var(--partner-radius-md)" }}>
                    <span style={{ fontSize: 11, fontWeight: 700, color: "var(--partner-slate-500)", display: "block", marginBottom: 6 }}>
                      CHÍNH SÁCH HỦY PHÒNG
                    </span>
                    <div>Chính sách: <strong>{bookingDetail.policySnapshot?.policyName}</strong></div>
                    <div style={{ fontSize: 12, color: "var(--partner-slate-600)", marginTop: 4 }}>
                      {bookingDetail.policySnapshot?.isRefundable
                        ? `Hủy miễn phí trước ${bookingDetail.policySnapshot.freeCancelBeforeHours}h (phạt ${bookingDetail.policySnapshot.penaltyPercent}% nếu hủy muộn)`
                        : "Không hoàn lại tiền khi hủy phòng"}
                    </div>
                  </div>
                </div>

                {/* Action buttons inside modal */}
                <div style={{ display: "flex", justifyContent: "flex-end", gap: 10, borderTop: "1px solid var(--partner-slate-200)", paddingTop: 16 }}>
                  {bookingDetail.status === "CONFIRMED" && (
                    <>
                      <button
                        type="button"
                        onClick={() => handleAction(bookingDetail.id, "check-in")}
                        className="op-btn check-in"
                        style={{ padding: "8px 16px", fontSize: 13 }}
                      >
                        <Icon name="check" size={14} />
                        <span>Xác nhận Check-in</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => handleAction(bookingDetail.id, "no-show")}
                        className="op-btn no-show"
                        style={{ padding: "8px 16px", fontSize: 13 }}
                      >
                        <span>Ghi nhận No-show</span>
                      </button>
                    </>
                  )}
                  {bookingDetail.status === "CHECKED_IN" && (
                    <button
                      type="button"
                      onClick={() => handleAction(bookingDetail.id, "complete")}
                      className="op-btn complete"
                      style={{ padding: "8px 16px", fontSize: 13 }}
                    >
                      <Icon name="check" size={14} />
                      <span>Hoàn tất trả phòng (Check-out)</span>
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => detailDialog.current?.close()}
                    style={{ padding: "8px 16px", borderRadius: "var(--partner-radius-sm)", border: "1px solid var(--partner-slate-300)", background: "#ffffff", cursor: "pointer", fontSize: 13 }}
                  >
                    Đóng
                  </button>
                </div>
              </>
            ) : (
              <div style={{ textAlign: "center", padding: "24px", color: "var(--partner-rose-600)" }}>
                Không tìm thấy thông tin đơn đặt phòng này.
              </div>
            )}
            </>
          )}
        </div>
      </dialog>
    </div>
  );
}

