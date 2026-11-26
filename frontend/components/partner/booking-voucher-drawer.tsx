"use client";

import Link from "next/link";
import { Icon } from "../shared/icon";
import { Badge, type BadgeTone, Card, NoticeBanner, formatFullDate, formatVnd } from "./ui";

export type PartnerBookingSummary = {
  id: number;
  propertyId: number;
  checkInDate: string;
  checkOutDate: string;
  adults: number;
  children: number;
  totalPrice: number;
  currency: string;
  status: string;
  expiresAt: string | null;
  createdAt: string;
};

export type PartnerBookingDetail = PartnerBookingSummary & {
  checkInAt: string | null;
  checkOutAt: string | null;
  contactName: string;
  contactEmail: string;
  contactPhone: string | null;
  originalPrice: number;
  discountAmount: number;
  details: {
    roomTypeId: number;
    ratePlanId: number;
    stayDate: string;
    quantity: number;
    pricePerNight: number;
  }[];
  policySnapshot: {
    policyName: string;
    freeCancelBeforeHours: number;
    freeCancelDeadlineAt: string | null;
    penaltyPercent: number;
    isRefundable: boolean;
  } | null;
};

export const BOOKING_STATUS_META: Record<string, { label: string; tone: BadgeTone; textColor: string }> = {
  CONFIRMED: { label: "Confirmed", tone: "g", textColor: "#15803d" },
  CHECKED_IN: { label: "Checked in", tone: "b", textColor: "#1d4f9e" },
  COMPLETED: { label: "Completed", tone: "g", textColor: "#15803d" },
  PENDING: { label: "Pending", tone: "a", textColor: "#b45309" },
  CANCELLED: { label: "Cancelled", tone: "r", textColor: "#dc2626" },
  EXPIRED: { label: "Expired", tone: "n", textColor: "#64748b" },
  NO_SHOW: { label: "No-show", tone: "r", textColor: "#dc2626" },
};

export function BookingVoucherDrawer({
  selectedId,
  detail,
  detailLoading,
  detailError,
  actionBusy,
  onClose,
  onRunAction,
}: {
  selectedId: number;
  detail: PartnerBookingDetail | null;
  detailLoading: boolean;
  detailError: string;
  actionBusy: string;
  onClose: () => void;
  onRunAction: (bookingId: number, action: "check-in" | "complete" | "no-show", label: string) => void;
}) {
  return (
    <>
      <div className="snp-backdrop" onClick={onClose} />
      <aside className="snp-drawer" role="dialog" aria-modal="true" aria-label={`Booking Voucher #${selectedId}`}>
        <div className="snp-drawer-head">
          <div>
            <small>BOOKING VOUCHER</small>
            <h2>Booking ID #{selectedId}</h2>
          </div>
          <button type="button" className="snp-icon-btn" aria-label="Đóng" onClick={onClose}>
            <Icon name="close" size={20} />
          </button>
        </div>

        <div className="snp-drawer-body">
          {detailLoading ? (
            <div className="snp-skeleton" style={{ height: 220 }} />
          ) : detailError ? (
            <NoticeBanner tone="error">{detailError}</NoticeBanner>
          ) : (
            detail && (
              <>
                <Card compact>
                  <div className="snp-form-grid" style={{ gap: "14px 12px", fontSize: 13.5 }}>
                    <div>
                      <div style={{ fontSize: 11.5, color: "#64748b" }}>Khách hàng</div>
                      <strong>{detail.contactName}</strong>
                      <div style={{ fontSize: 12.5, color: "#64748b", wordBreak: "break-all" }}>
                        {detail.contactEmail}
                      </div>
                      {detail.contactPhone && (
                        <div style={{ fontSize: 12.5, color: "#475569" }}>{detail.contactPhone}</div>
                      )}
                    </div>
                    <div>
                      <div style={{ fontSize: 11.5, color: "#64748b", marginBottom: 4 }}>Trạng thái đơn</div>
                      <Badge tone={BOOKING_STATUS_META[detail.status]?.tone || "n"}>
                        {BOOKING_STATUS_META[detail.status]?.label || detail.status}
                      </Badge>
                    </div>
                    <div>
                      <div style={{ fontSize: 11.5, color: "#64748b" }}>Nhận phòng – Trả phòng</div>
                      <strong>
                        {formatFullDate(detail.checkInDate)} → {formatFullDate(detail.checkOutDate)}
                      </strong>
                    </div>
                    <div>
                      <div style={{ fontSize: 11.5, color: "#64748b" }}>Số lượng khách</div>
                      <strong>
                        {detail.adults} người lớn{detail.children > 0 ? `, ${detail.children} trẻ em` : ""}
                      </strong>
                    </div>
                    <div>
                      <div style={{ fontSize: 11.5, color: "#64748b" }}>Giá gốc / Giảm giá</div>
                      <strong>{formatVnd(detail.originalPrice)}</strong>
                      {detail.discountAmount > 0 && (
                        <div style={{ fontSize: 12, color: "#15803d" }}>
                          Giảm {formatVnd(detail.discountAmount)}
                        </div>
                      )}
                    </div>
                    <div>
                      <div style={{ fontSize: 11.5, color: "#64748b" }}>Tổng thanh toán</div>
                      <strong style={{ fontSize: 15, color: "#0f172a" }}>
                        {formatVnd(detail.totalPrice)}
                      </strong>
                    </div>
                  </div>
                </Card>

                {(detail.status === "CONFIRMED" || detail.status === "CHECKED_IN") && (
                  <Card compact>
                    <strong style={{ display: "block", fontSize: 13.5, marginBottom: 10 }}>
                      Thao tác vận hành lưu trú
                    </strong>
                    <div style={{ display: "flex", flexWrap: "wrap", gap: 8 }}>
                      {detail.status === "CONFIRMED" && (
                        <>
                          <button
                            type="button"
                            className="snp-btn snp-btn-primary snp-btn-sm"
                            disabled={!!actionBusy}
                            onClick={() => onRunAction(detail.id, "check-in", "Khách đã nhận phòng")}
                          >
                            {actionBusy === "check-in" ? "Đang xử lý…" : "Xác nhận Check-in"}
                          </button>
                          <button
                            type="button"
                            className="snp-btn snp-btn-danger-outline snp-btn-sm"
                            disabled={!!actionBusy}
                            onClick={() => onRunAction(detail.id, "no-show", "Khách không đến (No-show)")}
                          >
                            {actionBusy === "no-show" ? "Đang xử lý…" : "Đánh dấu No-show"}
                          </button>
                        </>
                      )}
                      {detail.status === "CHECKED_IN" && (
                        <button
                          type="button"
                          className="snp-btn snp-btn-primary snp-btn-sm"
                          disabled={!!actionBusy}
                          onClick={() => onRunAction(detail.id, "complete", "Hoàn tất lưu trú")}
                        >
                          {actionBusy === "complete" ? "Đang xử lý…" : "Hoàn tất lưu trú (Check-out)"}
                        </button>
                      )}
                    </div>
                  </Card>
                )}

                {detail.details?.length > 0 && (
                  <Card compact>
                    <strong style={{ display: "block", fontSize: 13.5, marginBottom: 8 }}>
                      Chi tiết giá từng đêm
                    </strong>
                    <div style={{ display: "flex", flexDirection: "column", gap: 6, fontSize: 13 }}>
                      {detail.details.map((night, idx) => (
                        <div
                          key={`${night.stayDate}-${idx}`}
                          style={{
                            display: "flex",
                            justifyContent: "space-between",
                            borderTop: idx > 0 ? "1px solid #f1f5f9" : "none",
                            paddingTop: idx > 0 ? 6 : 0,
                          }}
                        >
                          <span>
                            {formatFullDate(night.stayDate)} · {night.quantity} phòng
                          </span>
                          <strong>{formatVnd(night.pricePerNight)}</strong>
                        </div>
                      ))}
                    </div>
                  </Card>
                )}

                {detail.policySnapshot && (
                  <div
                    style={{
                      borderRadius: 12,
                      border: "1px solid #fde68a",
                      background: "#fefce8",
                      padding: "12px 14px",
                      fontSize: 13,
                      color: "#854d0e",
                    }}
                  >
                    <strong>Chính sách hủy đã chốt: {detail.policySnapshot.policyName}</strong>
                    <div style={{ marginTop: 4 }}>
                      {detail.policySnapshot.isRefundable
                        ? `Miễn phí hủy trước ${detail.policySnapshot.freeCancelBeforeHours} giờ. Sau mốc đó phạt ${detail.policySnapshot.penaltyPercent}%.`
                        : "Gói không hoàn tiền sau khi xác nhận."}
                    </div>
                  </div>
                )}

                <div style={{ fontSize: 12.5, color: "#64748b", padding: "0 4px" }}>
                  Chat trực tiếp trong ứng dụng chưa có API backend; vui lòng liên hệ khách qua email hoặc số điện thoại ở trên.
                </div>
              </>
            )
          )}
        </div>

        <div className="snp-drawer-foot">
          <Link href={`/partner/bookings/${selectedId}`} className="snp-link">
            Mở trang đầy đủ <Icon name="arrow" size={14} />
          </Link>
          <button
            type="button"
            onClick={onClose}
            className="snp-btn"
            style={{ background: "#0b1230", color: "#ffffff" }}
          >
            Đóng
          </button>
        </div>
      </aside>
    </>
  );
}
