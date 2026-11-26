"use client";

import Link from "next/link";
import { useState } from "react";
import { useApiData } from "../shared/app-ui";
import { Icon } from "../shared/icon";
import { dateInVietnam } from "../shared/search-form";
import { usePartnerWorkspace } from "./partner-shell";
import {
  Badge,
  type BadgeTone,
  Card,
  EmptyState,
  LoadingState,
  NoticeBanner,
  PageHeader,
  Stat,
  downloadCsv,
  formatFullDate,
  formatVnd,
  offsetIsoDate,
} from "./ui";

type FinanceReport = {
  propertyName: string;
  sales: number;
  received: number;
  roomNights: number;
  averageNight: number | null;
};

type BookingRow = {
  id: number;
  checkInDate: string;
  checkOutDate: string;
  adults: number;
  children: number;
  totalPrice: number;
  currency: string;
  status: string;
  createdAt: string;
};

type BookingPage = {
  content: BookingRow[];
  meta?: { totalElements: number };
};

const STATUS_META: Record<string, { label: string; tone: BadgeTone }> = {
  CONFIRMED: { label: "Đã xác nhận", tone: "g" },
  CHECKED_IN: { label: "Đang lưu trú", tone: "b" },
  COMPLETED: { label: "Hoàn tất", tone: "g" },
  PENDING: { label: "Chờ thanh toán", tone: "a" },
  CANCELLED: { label: "Đã hủy", tone: "r" },
  EXPIRED: { label: "Hết hạn", tone: "n" },
  NO_SHOW: { label: "Không đến", tone: "r" },
};

export function PartnerFinance() {
  const { propertyId, toast } = usePartnerWorkspace();
  const today = dateInVietnam();
  const [period, setPeriod] = useState(30);

  const from = offsetIsoDate(today, -(period - 1));
  const report = useApiData<FinanceReport>(
    propertyId
      ? `partner/properties/${encodeURIComponent(propertyId)}/performance?${new URLSearchParams({ from, to: today })}`
      : null
  );
  const bookings = useApiData<BookingPage>(
    propertyId
      ? `partner/bookings/property/${encodeURIComponent(propertyId)}?page=0&size=30&sort=createdAt,desc`
      : null
  );

  if (!propertyId) {
    return (
      <EmptyState
        icon="briefcase"
        title="Chưa có cơ sở lưu trú"
        description="Chọn hoặc tạo cơ sở lưu trú để theo dõi doanh thu và tình trạng thanh toán."
        action={
          <Link href="/partner/properties" className="snp-btn snp-btn-primary">
            Quản lý chỗ nghỉ
          </Link>
        }
      />
    );
  }

  const rows = bookings.data?.content || [];

  function handleExportCsv() {
    if (!rows.length) {
      toast("Chưa có dữ liệu đơn phòng để xuất.");
      return;
    }
    downloadCsv(`finance-property-${propertyId}.csv`, [
      ["Booking ID", "Check-in", "Check-out", "Khách", "Giá trị (VND)", "Trạng thái", "Ngày tạo"],
      ...rows.map((r) => [
        r.id,
        r.checkInDate,
        r.checkOutDate,
        `${r.adults} người lớn, ${r.children} trẻ em`,
        r.totalPrice,
        STATUS_META[r.status]?.label || r.status,
        r.createdAt,
      ]),
    ]);
    toast(`Đã xuất ${rows.length} dòng doanh thu (.csv)`);
  }

  return (
    <div className="snp-stack">
      <PageHeader
        title="Finance & Revenue"
        sub="Theo dõi doanh thu ghi nhận và các khoản thanh toán đã xác nhận từ hệ thống StayNest."
        actions={
          <div style={{ display: "flex", flexWrap: "wrap", alignItems: "center", gap: 10 }}>
            <select
              aria-label="Khoảng thời gian tài chính"
              value={period}
              onChange={(e) => setPeriod(Number(e.target.value))}
              className="snp-pill-select snp-pill-select--white"
            >
              <option value={7}>7 ngày gần nhất</option>
              <option value={30}>30 ngày gần nhất</option>
              <option value={90}>90 ngày gần nhất</option>
            </select>
            <div
              style={{
                borderRadius: 12,
                background: "#dcfce7",
                color: "#166534",
                padding: "9px 16px",
                fontSize: 15,
                fontWeight: 600,
              }}
            >
              Đã thanh toán: <strong>{formatVnd(report.data?.received)}</strong>
            </div>
          </div>
        }
      />

      {report.error && (
        <NoticeBanner
          tone="error"
          title="Chưa tải được báo cáo tài chính"
          action={
            <button type="button" className="snp-btn snp-btn-outline" onClick={report.reload}>
              Thử lại
            </button>
          }
        >
          {report.error}
        </NoticeBanner>
      )}

      {report.loading ? (
        <LoadingState message="Đang tải số liệu tài chính…" />
      ) : (
        report.data && (
          <>
            <div className="snp-grid-4">
              <Card compact>
                <Stat label="Doanh thu ghi nhận" value={formatVnd(report.data.sales)} />
                <p style={{ margin: "6px 0 0", fontSize: 12, color: "#64748b" }}>
                  Trong {period} ngày gần nhất
                </p>
              </Card>
              <Card compact>
                <Stat label="Thanh toán đã xác nhận" value={formatVnd(report.data.received)} />
                <p style={{ margin: "6px 0 0", fontSize: 12, color: "#64748b" }}>
                  Giao dịch đã đối soát qua VNPAY
                </p>
              </Card>
              <Card compact>
                <Stat label="Tổng đêm phòng" value={report.data.roomNights.toLocaleString("vi-VN")} />
                <p style={{ margin: "6px 0 0", fontSize: 12, color: "#64748b" }}>
                  Số đêm từ đơn hợp lệ
                </p>
              </Card>
              <Card compact>
                <Stat label="Giá trị TB / đêm" value={formatVnd(report.data.averageNight)} />
                <p style={{ margin: "6px 0 0", fontSize: 12, color: "#64748b" }}>
                  Trung bình theo đêm phòng
                </p>
              </Card>
            </div>

            <Card flush>
              <div
                style={{
                  padding: "16px 20px",
                  display: "flex",
                  flexWrap: "wrap",
                  alignItems: "center",
                  justifyContent: "space-between",
                  gap: 10,
                }}
              >
                <h2 className="snp-card-title" style={{ margin: 0 }}>
                  Danh sách giao dịch đặt phòng gần đây
                </h2>
                <button type="button" className="snp-btn snp-btn-outline snp-btn-sm" onClick={handleExportCsv}>
                  <Icon name="document" size={14} /> Export (.csv)
                </button>
              </div>
              <div className="snp-table-wrap">
                <table className="snp-table">
                  <thead>
                    <tr>
                      <th>Booking ID</th>
                      <th>Lưu trú</th>
                      <th>Số khách</th>
                      <th>Giá trị đơn</th>
                      <th>Trạng thái</th>
                      <th>Chi tiết</th>
                    </tr>
                  </thead>
                  <tbody>
                    {bookings.loading ? (
                      <tr>
                        <td colSpan={6} style={{ textAlign: "center", padding: 28, color: "#64748b" }}>
                          Đang tải danh sách đơn…
                        </td>
                      </tr>
                    ) : rows.length > 0 ? (
                      rows.map((r) => {
                        const meta = STATUS_META[r.status] || { label: r.status, tone: "n" as BadgeTone };
                        return (
                          <tr key={r.id}>
                            <td><strong>#{r.id}</strong></td>
                            <td>
                              {formatFullDate(r.checkInDate)} → {formatFullDate(r.checkOutDate)}
                            </td>
                            <td>
                              {r.adults} người lớn{r.children > 0 ? `, ${r.children} trẻ em` : ""}
                            </td>
                            <td><strong>{formatVnd(r.totalPrice)}</strong></td>
                            <td>
                              <Badge tone={meta.tone}>{meta.label}</Badge>
                            </td>
                            <td>
                              <Link href={`/partner/bookings/${r.id}`} className="snp-link">
                                Xem đơn
                              </Link>
                            </td>
                          </tr>
                        );
                      })
                    ) : (
                      <tr>
                        <td colSpan={6} style={{ textAlign: "center", padding: 28, color: "#64748b" }}>
                          Chưa có đơn đặt phòng nào cho cơ sở này.
                        </td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </Card>

            <NoticeBanner
              tone="info"
              title="Phạm vi quản lý đối soát & tài khoản nhận tiền"
              action={
                <Link href={`/partner/performance?propertyId=${encodeURIComponent(propertyId)}`} className="snp-link">
                  Xem báo cáo hiệu suất chi tiết <Icon name="arrow" size={14} />
                </Link>
              }
            >
              Backend StayNest hiện hỗ trợ theo dõi doanh thu ghi nhận và tổng thanh toán đã xác nhận theo từng đơn. Các nghiệp vụ cấu hình tài khoản ngân hàng nhận tiền (Payout account), bảng kê hoa hồng và xuất hóa đơn PDF hàng tháng chưa có API hỗ trợ nên chưa được kích hoạt tại đây.
            </NoticeBanner>
          </>
        )
      )}
    </div>
  );
}
