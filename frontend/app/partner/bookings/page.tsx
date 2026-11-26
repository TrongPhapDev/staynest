"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { useApiClient } from "../../../components/shared/auth-provider";
import { Icon } from "../../../components/shared/icon";
import { usePartnerWorkspace } from "../../../components/partner/partner-shell";
import {
  type BadgeTone,
  Card,
  EmptyState,
  NoticeBanner,
  downloadCsv,
  formatFullDate,
  formatVnd,
} from "../../../components/partner/ui";
import {
  BOOKING_STATUS_META as STATUS_META,
  BookingVoucherDrawer,
  type PartnerBookingDetail as BookingDetail,
  type PartnerBookingSummary as BookingSummary,
} from "../../../components/partner/booking-voucher-drawer";

type BookingPage = {
  content: BookingSummary[];
  meta: { page: number; pageSize: number; totalElements: number; totalPages: number };
};

const STATUS_TABS = [
  { key: "", label: "All" },
  { key: "CONFIRMED", label: "Confirmed" },
  { key: "CHECKED_IN", label: "Checked in" },
  { key: "PENDING", label: "Pending" },
  { key: "COMPLETED", label: "Completed" },
  { key: "CANCELLED", label: "Cancelled" },
  { key: "EXPIRED", label: "Expired" },
  { key: "NO_SHOW", label: "No-show" },
];

function nightsBetween(checkIn: string, checkOut: string): number {
  const diff = Math.round(
    (Date.parse(`${checkOut}T00:00:00Z`) - Date.parse(`${checkIn}T00:00:00Z`)) / 86400000
  );
  return Math.max(1, diff);
}

export default function PartnerBookingsPage() {
  const { api } = useApiClient();
  const { propertyId, toast } = usePartnerWorkspace();
  const searchParams = useSearchParams();

  const [status, setStatus] = useState(searchParams.get("status") || "");
  const [draftKeyword, setDraftKeyword] = useState(searchParams.get("keyword") || "");
  const [draftArrival, setDraftArrival] = useState(searchParams.get("arrival") || "");
  const [draftDeparture, setDraftDeparture] = useState(searchParams.get("departure") || "");

  const [applied, setApplied] = useState({
    keyword: searchParams.get("keyword") || "",
    arrival: searchParams.get("arrival") || "",
    departure: searchParams.get("departure") || "",
  });

  const [sortDir, setSortDir] = useState<"desc" | "asc">("desc");
  const [page, setPage] = useState(0);
  const [data, setData] = useState<BookingPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadTick, setReloadTick] = useState(0);

  // Slide-over Booking Voucher Drawer state
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [detail, setDetail] = useState<BookingDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState("");
  const [actionBusy, setActionBusy] = useState("");

  // Sync URL query params if navigated from header search or overview links
  useEffect(() => {
    const kw = searchParams.get("keyword") || "";
    const arr = searchParams.get("arrival") || "";
    const dep = searchParams.get("departure") || "";
    const st = searchParams.get("status") || "";
    setDraftKeyword(kw);
    setDraftArrival(arr);
    setDraftDeparture(dep);
    setApplied({ keyword: kw, arrival: arr, departure: dep });
    if (st) setStatus(st);
    setPage(0);
  }, [searchParams]);

  // Fetch bookings list from real backend
  useEffect(() => {
    if (!propertyId) {
      setLoading(false);
      return;
    }
    let active = true;
    setLoading(true);
    setError("");

    const qs = new URLSearchParams({
      page: String(page),
      size: "15",
      sort: "createdAt,desc",
    });
    if (status) qs.set("status", status);
    if (applied.keyword.trim()) qs.set("keyword", applied.keyword.trim());
    if (applied.arrival) qs.set("arrival", applied.arrival);
    if (applied.departure) qs.set("departure", applied.departure);

    api<BookingPage>(`partner/bookings/property/${encodeURIComponent(propertyId)}?${qs.toString()}`)
      .then((res) => {
        if (active) setData(res);
      })
      .catch((cause: unknown) => {
        if (active) setError(cause instanceof Error ? cause.message : "Chưa tải được danh sách đặt phòng.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [api, propertyId, status, applied, sortDir, page, reloadTick]);

  // Fetch full voucher detail when drawer opens
  const loadDetail = useCallback(
    (id: number) => {
      setDetailLoading(true);
      setDetailError("");
      api<BookingDetail>(`partner/bookings/${id}`)
        .then((res) => setDetail(res))
        .catch((cause: unknown) =>
          setDetailError(cause instanceof Error ? cause.message : "Chưa tải được chi tiết đơn.")
        )
        .finally(() => setDetailLoading(false));
    },
    [api]
  );

  useEffect(() => {
    if (selectedId != null) {
      loadDetail(selectedId);
    } else {
      setDetail(null);
    }
  }, [selectedId, loadDetail]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") setSelectedId(null);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, []);

  function handleSearch(e?: React.FormEvent) {
    e?.preventDefault();
    setApplied({
      keyword: draftKeyword.trim(),
      arrival: draftArrival,
      departure: draftDeparture,
    });
    setPage(0);
  }

  function handleReset() {
    setDraftKeyword("");
    setDraftArrival("");
    setDraftDeparture("");
    setApplied({ keyword: "", arrival: "", departure: "" });
    setStatus("");
    setPage(0);
  }

  async function runBookingAction(id: number, action: "check-in" | "complete" | "no-show", label: string) {
    setActionBusy(action);
    try {
      await api(`partner/bookings/${id}/${action}`, { method: "POST" });
      toast(`Đã cập nhật: ${label}`);
      loadDetail(id);
      setReloadTick((v) => v + 1);
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Thao tác chưa thành công.");
    } finally {
      setActionBusy("");
    }
  }

  function handleExportCsv() {
    const rawRows = data?.content || [];
    const rows = [...rawRows].sort((a, b) =>
      sortDir === "asc"
        ? a.checkInDate.localeCompare(b.checkInDate)
        : b.checkInDate.localeCompare(a.checkInDate)
    );
    if (!rows.length) {
      toast("Không có dữ liệu để xuất.");
      return;
    }
    downloadCsv(`reservations-property-${propertyId}.csv`, [
      ["Booking ID", "Check-in", "Check-out", "Adults", "Children", "Total (VND)", "Status", "Created At"],
      ...rows.map((r) => [
        r.id,
        r.checkInDate,
        r.checkOutDate,
        r.adults,
        r.children,
        r.totalPrice,
        r.status,
        r.createdAt,
      ]),
    ]);
    toast(`Đã xuất ${rows.length} đặt phòng (.csv)`);
  }

  if (!propertyId) {
    return (
      <EmptyState
        icon="calendar"
        title="Chưa có cơ sở lưu trú"
        description="Vui lòng tạo hoặc chọn chỗ nghỉ để xem và vận hành đơn đặt phòng."
        action={
          <Link href="/partner/properties" className="snp-btn snp-btn-primary">
            Quản lý chỗ nghỉ
          </Link>
        }
      />
    );
  }

  const rawRows = data?.content || [];
  const rows = [...rawRows].sort((a, b) =>
    sortDir === "asc"
      ? a.checkInDate.localeCompare(b.checkInDate)
      : b.checkInDate.localeCompare(a.checkInDate)
  );
  const totalElements = data?.meta?.totalElements ?? rows.length;
  const totalPages = data?.meta?.totalPages ?? 1;

  return (
    <div>
      {/* Soft Blue Filter Bar (Matches Artifact Reservations) */}
      <form className="snp-filter-bar" onSubmit={handleSearch}>
        <h1>Reservations</h1>
        <div className="snp-filter-controls">
          <div className="snp-search-field">
            <input
              type="text"
              aria-label="Tìm đặt phòng theo mã đơn hoặc tên khách"
              placeholder="Booking ID / Guest Name / Email"
              value={draftKeyword}
              onChange={(e) => setDraftKeyword(e.target.value)}
            />
            <span className="snp-search-field-icon">
              <Icon name="search" size={16} />
            </span>
          </div>
          <input
            type="date"
            aria-label="Ngày nhận phòng"
            title="Ngày nhận phòng"
            className="snp-input snp-input--inline"
            value={draftArrival}
            onChange={(e) => setDraftArrival(e.target.value)}
          />
          <input
            type="date"
            aria-label="Ngày trả phòng"
            title="Ngày trả phòng"
            className="snp-input snp-input--inline"
            value={draftDeparture}
            onChange={(e) => setDraftDeparture(e.target.value)}
          />
          <button
            type="submit"
            className="snp-btn snp-btn-primary"
            style={{ borderRadius: 8, padding: "9px 22px" }}
          >
            Search
          </button>
          {(applied.keyword || applied.arrival || applied.departure || status) && (
            <button
              type="button"
              onClick={handleReset}
              className="snp-btn snp-btn-subtle"
              style={{ borderRadius: 8, padding: "9px 14px" }}
            >
              Xóa lọc
            </button>
          )}
        </div>
      </form>

      {/* Status Tabs */}
      <div className="snp-tabs" role="tablist" aria-label="Lọc theo trạng thái đơn">
        {STATUS_TABS.map((t) => (
          <button
            key={t.key || "all"}
            type="button"
            role="tab"
            aria-selected={status === t.key}
            onClick={() => {
              setStatus(t.key);
              setPage(0);
            }}
            className={`snp-tab-btn${status === t.key ? " snp-tab-btn--active" : ""}`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {/* Table Meta & Export CSV */}
      <div className="snp-table-meta">
        <span>
          Showing {rows.length} of {totalElements} reservations
        </span>
        <button type="button" onClick={handleExportCsv} className="snp-link">
          <Icon name="document" size={14} /> Download (.csv)
        </button>
      </div>

      {error && (
        <div style={{ marginBottom: 14 }}>
          <NoticeBanner
            tone="error"
            title="Chưa tải được danh sách đặt phòng"
            action={
              <button
                type="button"
                className="snp-btn snp-btn-outline snp-btn-sm"
                onClick={() => setReloadTick((v) => v + 1)}
              >
                Thử lại
              </button>
            }
          >
            {error}
          </NoticeBanner>
        </div>
      )}

      {/* Reservations Table */}
      <Card flush>
        <div className="snp-table-wrap">
          <table className="snp-table">
            <thead>
              <tr>
                <th>Booking ID</th>
                <th>
                  <button
                    type="button"
                    onClick={() => setSortDir((d) => (d === "desc" ? "asc" : "desc"))}
                    style={{
                      border: "none",
                      background: "transparent",
                      padding: 0,
                      fontWeight: 600,
                      color: "inherit",
                      cursor: "pointer",
                      display: "inline-flex",
                      alignItems: "center",
                      gap: 4,
                    }}
                  >
                    Stay dates {sortDir === "asc" ? "↑" : "↓"}
                  </button>
                </th>
                <th>Guests &amp; nights</th>
                <th>Total price</th>
                <th>Created</th>
                <th>Quick actions</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={6} style={{ textAlign: "center", padding: 36, color: "#64748b" }}>
                    Đang tải danh sách đặt phòng…
                  </td>
                </tr>
              ) : rows.length > 0 ? (
                rows.map((r) => {
                  const meta = STATUS_META[r.status] || {
                    label: r.status,
                    tone: "n" as BadgeTone,
                    textColor: "#475569",
                  };
                  const nights = nightsBetween(r.checkInDate, r.checkOutDate);
                  return (
                    <tr
                      key={r.id}
                      tabIndex={0}
                      className="snp-row-click"
                      onClick={() => setSelectedId(r.id)}
                      onKeyDown={(e) => {
                        if (e.key === "Enter") setSelectedId(r.id);
                      }}
                    >
                      <td>
                        <strong>#{r.id}</strong>
                        <br />
                        <span style={{ fontSize: 12.5, fontWeight: 500, color: meta.textColor }}>
                          {meta.label}
                        </span>
                      </td>
                      <td>
                        {formatFullDate(r.checkInDate)} –<br />
                        {formatFullDate(r.checkOutDate)}
                      </td>
                      <td>
                        <strong>
                          {r.adults} người lớn{r.children > 0 ? `, ${r.children} trẻ em` : ""}
                        </strong>
                        <br />
                        <span style={{ fontSize: 12.5, color: "#64748b" }}>{nights} đêm</span>
                      </td>
                      <td>
                        <strong>{formatVnd(r.totalPrice)}</strong>
                      </td>
                      <td style={{ color: "#64748b", fontSize: 13 }}>
                        {formatFullDate(r.createdAt)}
                      </td>
                      <td>
                        <span style={{ display: "inline-flex", alignItems: "center", gap: 6, color: "#2a5db0", fontWeight: 600 }}>
                          <span>Chi tiết</span>
                          <Icon name="arrow" size={14} />
                        </span>
                      </td>
                    </tr>
                  );
                })
              ) : (
                <tr>
                  <td colSpan={6} style={{ textAlign: "center", padding: 40, color: "#64748b" }}>
                    Không tìm thấy đặt phòng nào khớp với bộ lọc hiện tại.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination */}
        {totalPages > 1 && (
          <div
            style={{
              padding: "12px 16px",
              borderTop: "1px solid #e2e8f0",
              display: "flex",
              alignItems: "center",
              justifyContent: "space-between",
              fontSize: 13,
              color: "#64748b",
            }}
          >
            <span>
              Trang {page + 1} / {totalPages}
            </span>
            <div style={{ display: "flex", gap: 8 }}>
              <button
                type="button"
                className="snp-btn snp-btn-subtle snp-btn-sm"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Trang trước
              </button>
              <button
                type="button"
                className="snp-btn snp-btn-subtle snp-btn-sm"
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((p) => p + 1)}
              >
                Trang sau
              </button>
            </div>
          </div>
        )}
      </Card>

      {selectedId != null && (
        <BookingVoucherDrawer
          selectedId={selectedId}
          detail={detail}
          detailLoading={detailLoading}
          detailError={detailError}
          actionBusy={actionBusy}
          onClose={() => setSelectedId(null)}
          onRunAction={(id, action, label) => void runBookingAction(id, action, label)}
        />
      )}
    </div>
  );
}
