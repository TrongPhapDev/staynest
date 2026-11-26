"use client";

import Link from "next/link";
import { useMemo, useState } from "react";
import { useApiData } from "../shared/app-ui";
import { Icon } from "../shared/icon";
import { dateInVietnam } from "../shared/search-form";
import { usePartnerWorkspace } from "./partner-shell";
import {
  Card,
  EmptyState,
  LoadingState,
  NoticeBanner,
  PageHeader,
  formatFullDate,
  formatShortDate,
  formatVnd,
  offsetIsoDate,
} from "./ui";
import { ChartLegend, DailyRevenueChart } from "./charts";

type Day = {
  date: string;
  bookings: number;
  sales: number;
  capacity: number | null;
  held: number;
};

type Report = {
  propertyName: string;
  roomTypes: number;
  roomNights: number;
  sales: number;
  received: number;
  averageNight: number | null;
  statuses: Record<string, number>;
  days: Day[];
};

type ReviewSummary = {
  count: number;
  average: number | null;
  distribution: Record<string, number>;
};

const RANGES = [
  { label: "Last 7 days", days: 7 },
  { label: "Last 14 days", days: 14 },
  { label: "Last 30 days", days: 30 },
  { label: "Last 90 days", days: 90 },
];

const STATUS_LABELS: Record<string, string> = {
  CONFIRMED: "Đã xác nhận",
  CHECKED_IN: "Đang lưu trú",
  COMPLETED: "Hoàn tất",
  PENDING: "Chờ thanh toán",
  CANCELLED: "Đã hủy",
  EXPIRED: "Hết hạn",
  NO_SHOW: "Không đến",
};

function scoreLabel(avg5: number | null): string {
  if (avg5 == null) return "Chưa có điểm";
  const s10 = avg5 * 2;
  if (s10 >= 9) return "Trên cả tuyệt vời";
  if (s10 >= 8) return "Xuất sắc";
  if (s10 >= 7) return "Tốt";
  return "Khá";
}

export function PartnerPerformance() {
  const { propertyId, selectedProperty } = usePartnerWorkspace();
  const today = dateInVietnam();
  const [days, setDays] = useState(14);
  const [showTable, setShowTable] = useState(false);

  const from = offsetIsoDate(today, -(days - 1));
  const report = useApiData<Report>(
    propertyId
      ? `partner/properties/${encodeURIComponent(propertyId)}/performance?${new URLSearchParams({ from, to: today })}`
      : null
  );
  const reviews = useApiData<ReviewSummary>(
    propertyId ? `partner/reviews/property/${encodeURIComponent(propertyId)}?page=0&size=1` : null
  );

  const statuses = report.data?.statuses || {};
  const totalBookings = useMemo(
    () => Object.values(statuses).reduce((a, b) => a + Number(b || 0), 0),
    [statuses]
  );
  const successfulBookings =
    Number(statuses.CONFIRMED || 0) +
    Number(statuses.CHECKED_IN || 0) +
    Number(statuses.COMPLETED || 0);
  const lostBookings =
    Number(statuses.CANCELLED || 0) +
    Number(statuses.EXPIRED || 0) +
    Number(statuses.NO_SHOW || 0);
  const conversionPct = totalBookings > 0 ? Math.round((successfulBookings / totalBookings) * 100) : 0;

  if (!propertyId) {
    return (
      <EmptyState
        icon="trendingUp"
        title="Chưa có chỗ nghỉ để phân tích hiệu suất"
        description="Vui lòng tạo hoặc chọn một chỗ nghỉ để xem báo cáo doanh thu, tỷ lệ đặt phòng và đánh giá khách hàng."
        action={
          <Link href="/partner/properties" className="snp-btn snp-btn-primary">
            Quản lý chỗ nghỉ
          </Link>
        }
      />
    );
  }

  const propQuery = `?propertyId=${encodeURIComponent(propertyId)}`;
  const avg10 = reviews.data?.average != null ? (reviews.data.average * 2).toFixed(1) : "—";
  const revCount = reviews.data?.count ?? 0;

  return (
    <div className="snp-stack">
      <PageHeader
        title="Performance"
        sub={`Phân tích doanh thu, công suất và chất lượng lưu trú · ${report.data?.propertyName || selectedProperty?.name || ""}`}
        actions={
          <select
            aria-label="Khoảng thời gian"
            value={days}
            onChange={(e) => setDays(Number(e.target.value))}
            className="snp-pill-select snp-pill-select--white"
          >
            {RANGES.map((r) => (
              <option key={r.days} value={r.days}>
                {r.label}
              </option>
            ))}
          </select>
        }
      />

      {report.error && (
        <NoticeBanner
          tone="error"
          title="Chưa tải được dữ liệu hiệu suất"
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
        <LoadingState message="Đang tổng hợp dữ liệu hiệu suất…" />
      ) : (
        report.data && (
          <div className="snp-grid-perf">
            <div className="snp-stack">
              {/* Summary Insights Card (Matches Artifact Performance Top Card) */}
              <Card>
                <h2 className="snp-card-title">
                  {totalBookings.toLocaleString("vi-VN")} tổng số đặt phòng trong {days} ngày gần nhất
                </h2>
                <ul className="snp-insight-list">
                  <li className="snp-insight-item">
                    <span className="snp-icon-box">
                      <Icon name="trendingUp" size={19} />
                    </span>
                    <p>
                      Doanh thu ghi nhận đạt <strong>{formatVnd(report.data.sales)}</strong> từ{" "}
                      <strong>{report.data.roomNights.toLocaleString("vi-VN")} đêm phòng</strong> (giá trị trung bình{" "}
                      <strong>{formatVnd(report.data.averageNight)}</strong> / đêm).
                    </p>
                  </li>
                  <li className="snp-insight-item">
                    <span className="snp-icon-box">
                      <Icon name="check" size={19} />
                    </span>
                    <p>
                      <strong>{successfulBookings}</strong> đơn xác nhận / hoàn tất ({conversionPct}%),{" "}
                      <strong>{lostBookings}</strong> đơn hủy / hết hạn / không đến. Đã thanh toán:{" "}
                      <strong>{formatVnd(report.data.received)}</strong>.
                    </p>
                    <Link href={`/partner/inventory${propQuery}`} className="snp-btn snp-btn-outline snp-btn-sm">
                      Điều chỉnh giá
                    </Link>
                  </li>
                  <li className="snp-insight-item">
                    <span className="snp-icon-box">
                      <Icon name="document" size={19} />
                    </span>
                    <p>
                      Xem chi tiết số liệu doanh thu, lượng đơn và sức chứa phòng theo từng ngày trong kỳ.
                    </p>
                    <button
                      type="button"
                      className="snp-btn snp-btn-outline snp-btn-sm"
                      onClick={() => setShowTable((v) => !v)}
                    >
                      {showTable ? "Ẩn bảng chi tiết" : "Xem bảng chi tiết"}
                    </button>
                  </li>
                </ul>
              </Card>

              {showTable && (
                <Card flush>
                  <div style={{ padding: "16px 20px", borderBottom: "1px solid #e2e8f0" }}>
                    <h2 className="snp-card-title" style={{ margin: 0 }}>
                      Chi tiết từng ngày ({formatShortDate(from)} – {formatShortDate(today)})
                    </h2>
                  </div>
                  <div className="snp-table-wrap">
                    <table className="snp-table">
                      <thead>
                        <tr>
                          <th>Ngày</th>
                          <th>Số đơn</th>
                          <th>Doanh thu (VND)</th>
                          <th>Sức chứa</th>
                          <th>Phòng đã giữ</th>
                        </tr>
                      </thead>
                      <tbody>
                        {report.data.days.map((d) => (
                          <tr key={d.date}>
                            <td>{formatFullDate(d.date)}</td>
                            <td>{d.bookings}</td>
                            <td><strong>{formatVnd(d.sales)}</strong></td>
                            <td>{d.capacity ?? "—"}</td>
                            <td>{d.capacity == null ? "—" : d.held}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </Card>
              )}

              {/* Daily Revenue Bar Chart */}
              <Card>
                <h2 className="snp-card-title" style={{ marginBottom: 4 }}>
                  Doanh thu theo ngày
                </h2>
                <p className="snp-card-sub" style={{ marginTop: 0 }}>
                  {formatShortDate(from)} – {formatShortDate(today)} · Đơn vị VND (dữ liệu thực từ hệ thống đặt phòng)
                </p>
                <DailyRevenueChart
                  labels={report.data.days.map((d) => formatShortDate(d.date))}
                  sales={report.data.days.map((d) => Number(d.sales || 0))}
                  bookings={report.data.days.map((d) => Number(d.bookings || 0))}
                />
                <ChartLegend items={[{ color: "#2f9e6b", label: "Doanh thu ghi nhận mỗi ngày (VND)" }]} />
              </Card>

              {/* Status Breakdown Card */}
              <Card>
                <h2 className="snp-card-title" style={{ marginBottom: 12 }}>
                  Phân bổ trạng thái đặt phòng
                </h2>
                {Object.keys(statuses).length > 0 ? (
                  <div className="snp-grid-4">
                    {Object.entries(statuses).map(([key, count]) => (
                      <div
                        key={key}
                        style={{
                          padding: "12px 14px",
                          borderRadius: 12,
                          background: "#f8fafc",
                          border: "1px solid #e2e8f0",
                        }}
                      >
                        <p style={{ margin: 0, fontSize: 12.5, color: "#64748b" }}>
                          {STATUS_LABELS[key] || key}
                        </p>
                        <p style={{ margin: "4px 0 0", fontSize: 20, fontWeight: 700, color: "#0f172a" }}>
                          {count}
                        </p>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p style={{ margin: 0, fontSize: 13.5, color: "#64748b" }}>
                    Chưa phát sinh đơn đặt phòng nào trong khoảng thời gian này.
                  </p>
                )}
              </Card>
            </div>

            {/* Right Sidebar: Guest Reviews Score Card (Matches Artifact Performance Right Card) */}
            <Card>
              <h3 style={{ margin: 0, fontSize: 15.5, fontWeight: 600 }}>
                Guest reviews{" "}
                <span style={{ color: "#64748b", fontWeight: 500 }}>
                  {avg10} {scoreLabel(reviews.data?.average ?? null)}
                </span>
              </h3>
              <div style={{ marginTop: 14, display: "flex", alignItems: "flex-end", justifyContent: "space-between" }}>
                <div>
                  <p style={{ margin: 0, fontWeight: 600, fontSize: 14.5 }}>
                    {report.data.propertyName}
                  </p>
                  <p style={{ margin: "2px 0 0", fontSize: 13, color: "#64748b" }}>
                    {revCount} đánh giá thực tế
                  </p>
                </div>
                <p style={{ margin: 0, fontSize: 32, fontWeight: 700, lineHeight: 1, color: "#0f172a" }}>
                  {avg10}
                </p>
              </div>

              <ul style={{ listStyle: "none", padding: 0, margin: "18px 0 0", display: "flex", flexDirection: "column", gap: 12 }}>
                {[5, 4, 3, 2, 1].map((star) => {
                  const cnt = Number(reviews.data?.distribution?.[String(star)] || 0);
                  const pct = revCount > 0 ? Math.round((cnt / revCount) * 100) : 0;
                  return (
                    <li key={star} style={{ fontSize: 13 }}>
                      <div style={{ display: "flex", justifyContent: "space-between", color: "#334155" }}>
                        <span>{star} sao</span>
                        <span>{pct}% ({cnt})</span>
                      </div>
                      <div className="snp-progress-track">
                        <div className="snp-progress-fill" style={{ width: `${pct}%` }} />
                      </div>
                    </li>
                  );
                })}
              </ul>

              <div style={{ marginTop: 18 }}>
                <Link href={`/partner/reviews${propQuery}`} className="snp-link">
                  <span>See all reviews</span>
                  <Icon name="arrow" size={14} />
                </Link>
              </div>
            </Card>
          </div>
        )
      )}
    </div>
  );
}
