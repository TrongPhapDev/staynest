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
  Stat,
  formatShortDate,
  formatVndNumber,
  offsetIsoDate,
} from "./ui";
import { ChartLegend, OccupancyChart } from "./charts";

type Day = {
  date: string;
  bookings: number;
  sales: number;
  capacity: number | null;
  held: number;
};

type PerformanceReport = {
  propertyName: string;
  today: string;
  roomTypes: number;
  capacityToday: number | null;
  arrivalsToday: number;
  departuresToday: number;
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
  reviews: { content: { id: number; ownerResponse: string | null }[] };
};

const PERIOD_OPTIONS = [
  { label: "7 ngày gần nhất", days: 7 },
  { label: "30 ngày gần nhất", days: 30 },
  { label: "90 ngày gần nhất", days: 90 },
];

export function PartnerOverview() {
  const { propertyId, selectedProperty, propertiesLoading, propertiesError, reloadProperties } =
    usePartnerWorkspace();
  const today = dateInVietnam();
  const [periodDays, setPeriodDays] = useState(30);
  const [occRange, setOccRange] = useState(8);

  const from = offsetIsoDate(today, -(periodDays - 1));
  const report = useApiData<PerformanceReport>(
    propertyId
      ? `partner/properties/${encodeURIComponent(propertyId)}/performance?${new URLSearchParams({ from, to: today })}`
      : null
  );
  const reviews = useApiData<ReviewSummary>(
    propertyId ? `partner/reviews/property/${encodeURIComponent(propertyId)}?page=0&size=20` : null
  );

  const statuses = report.data?.statuses || {};
  const totalBookings = useMemo(
    () => Object.values(statuses).reduce((sum, v) => sum + Number(v || 0), 0),
    [statuses]
  );
  const cancelledBookings =
    Number(statuses.CANCELLED || 0) +
    Number(statuses.EXPIRED || 0) +
    Number(statuses.NO_SHOW || 0);
  const pendingBookings = Number(statuses.PENDING || 0);
  const unansweredReviews = useMemo(
    () => (reviews.data?.reviews?.content || []).filter((r) => !r.ownerResponse).length,
    [reviews.data]
  );

  // Occupancy chart slice (last 8 or 14 days from report)
  const occDays = useMemo(() => {
    const all = report.data?.days || [];
    return all.slice(-Math.min(occRange, all.length));
  }, [report.data?.days, occRange]);

  const occValues = useMemo(
    () =>
      occDays.map((d) =>
        d.capacity && d.capacity > 0
          ? Math.min(100, Math.round((d.held / d.capacity) * 100))
          : null
      ),
    [occDays]
  );

  const avgOccupancy = useMemo(() => {
    const valid = occValues.filter((v): v is number => v != null);
    if (!valid.length) return null;
    return valid.reduce((a, b) => a + b, 0) / valid.length;
  }, [occValues]);

  // Content completeness score from real property data
  const contentChecks = useMemo(() => {
    if (!selectedProperty || !report.data) return { score: 0, total: 4, label: "Đang kiểm tra" };
    let score = 0;
    if (selectedProperty.description && selectedProperty.description.trim().length >= 20) score++;
    if (selectedProperty.latitude != null && selectedProperty.longitude != null) score++;
    if (report.data.roomTypes > 0) score++;
    if (report.data.capacityToday != null && report.data.capacityToday > 0) score++;
    const label = score === 4 ? "Hoàn hảo (4/4)" : score >= 3 ? `Tốt (${score}/4)` : `Cần bổ sung (${score}/4)`;
    return { score, total: 4, label };
  }, [selectedProperty, report.data]);

  if (propertiesLoading) {
    return (
      <div className="snp-overview-lift">
        <LoadingState message="Đang tải tổng quan chỗ nghỉ…" />
      </div>
    );
  }

  if (propertiesError) {
    return (
      <div className="snp-overview-lift">
        <NoticeBanner
          tone="error"
          title="Chưa tải được danh sách cơ sở"
          action={
            <button type="button" className="snp-btn snp-btn-outline" onClick={reloadProperties}>
              Thử lại
            </button>
          }
        >
          {propertiesError}
        </NoticeBanner>
      </div>
    );
  }

  if (!propertyId) {
    return (
      <div className="snp-overview-lift">
        <EmptyState
          icon="building"
          title="Chưa có cơ sở lưu trú nào"
          description="Tạo cơ sở lưu trú đầu tiên để bắt đầu thiết lập loại phòng, lịch giá và tiếp nhận đơn đặt phòng trên StayNest."
          action={
            <Link href="/partner/properties" className="snp-btn snp-btn-primary">
              Tạo cơ sở đầu tiên
            </Link>
          }
        />
      </div>
    );
  }

  const propQuery = `?propertyId=${encodeURIComponent(propertyId)}`;

  return (
    <div className="snp-overview-lift snp-stack">
      {report.error && (
        <NoticeBanner
          tone="error"
          title="Chưa tải được báo cáo hiệu suất"
          action={
            <button type="button" className="snp-btn snp-btn-outline" onClick={report.reload}>
              Thử lại
            </button>
          }
        >
          {report.error}
        </NoticeBanner>
      )}

      {/* Top Row: 2 Overlapping KPI Cards (Matches Artifact Overview) */}
      <div className="snp-grid-2">
        <Card compact>
          <div className="snp-stat-grid">
            <Stat
              label="Bookings"
              value={report.loading ? "…" : totalBookings.toLocaleString("vi-VN")}
            />
            <div className="snp-stat-row-top">
              <Stat
                label="Room nights"
                value={report.loading ? "…" : (report.data?.roomNights ?? 0).toLocaleString("vi-VN")}
              />
              <select
                aria-label="Chọn khoảng thời gian"
                value={periodDays}
                onChange={(e) => setPeriodDays(Number(e.target.value))}
                className="snp-pill-select"
              >
                {PERIOD_OPTIONS.map((opt) => (
                  <option key={opt.days} value={opt.days}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>
            <Stat
              label="Average daily rate (VND)"
              value={report.loading ? "…" : formatVndNumber(report.data?.averageNight)}
            />
            <Stat
              label="Revenue (VND)"
              value={report.loading ? "…" : formatVndNumber(report.data?.sales)}
            />
          </div>
          <hr className="snp-divider" />
          <Link href={`/partner/performance${propQuery}`} className="snp-link">
            <span>Check out more data and analytics</span>
            <Icon name="arrow" size={14} />
          </Link>
        </Card>

        <Card compact>
          <div className="snp-stat-grid">
            <Stat
              label="Check-ins hôm nay"
              value={report.loading ? "…" : (report.data?.arrivalsToday ?? 0)}
            />
            <div className="snp-stat-row-top">
              <Stat
                label="Check-outs hôm nay"
                value={report.loading ? "…" : (report.data?.departuresToday ?? 0)}
              />
              <Link href={`/partner/bookings${propQuery}&arrival=${today}`} className="snp-pill-select" style={{ textDecoration: "none" }}>
                Hôm nay
              </Link>
            </div>
            <Stat
              label="Cancelled / Expired"
              value={report.loading ? "…" : cancelledBookings}
            />
            <Stat
              label="Đã thanh toán (VND)"
              value={report.loading ? "…" : formatVndNumber(report.data?.received)}
            />
          </div>
          <hr className="snp-divider" />
          <Link href={`/partner/bookings${propQuery}`} className="snp-link">
            <span>Quản lý toàn bộ đơn đặt phòng</span>
            <Icon name="arrow" size={14} />
          </Link>
        </Card>
      </div>

      {/* Lower Row: Suggestions (Left 360px) + Occupancy Chart (Right 1fr) */}
      <div className="snp-grid-overview-lower">
        <Card>
          <h2 className="snp-card-title">Suggestions</h2>
          <ul className="snp-suggestion-list">
            {report.data && report.data.roomTypes === 0 && (
              <li className="snp-suggestion-item">
                <span className="snp-icon-box">
                  <Icon name="bed" size={19} />
                </span>
                <div className="snp-suggestion-body">
                  <strong>Thiết lập hạng phòng đầu tiên</strong>
                  <p>Cơ sở chưa có hạng phòng đang mở bán cho khách đặt.</p>
                </div>
                <Link href={`/partner/properties${propQuery}`} className="snp-btn snp-btn-subtle snp-btn-sm">
                  Setup
                </Link>
              </li>
            )}

            {report.data && report.data.capacityToday == null && (
              <li className="snp-suggestion-item">
                <span className="snp-icon-box">
                  <Icon name="calendar" size={19} />
                </span>
                <div className="snp-suggestion-body">
                  <strong>Mở lịch giá & phòng trống</strong>
                  <p>Chưa có tồn phòng hôm nay để khách tìm thấy trên StayNest.</p>
                </div>
                <Link href={`/partner/inventory${propQuery}`} className="snp-btn snp-btn-subtle snp-btn-sm">
                  Update
                </Link>
              </li>
            )}

            <li className="snp-suggestion-item">
              <span className="snp-icon-box">
                <Icon name="calendar" size={19} />
              </span>
              <div className="snp-suggestion-body">
                <strong>Kiểm tra đơn đặt phòng</strong>
                <p>
                  {pendingBookings > 0
                    ? `Có ${pendingBookings} đơn đang chờ thanh toán trong kỳ.`
                    : `${totalBookings} đơn phát sinh trong ${periodDays} ngày gần nhất.`}
                </p>
              </div>
              <Link href={`/partner/bookings${propQuery}`} className="snp-btn snp-btn-subtle snp-btn-sm">
                Review
              </Link>
            </li>

            <li className="snp-suggestion-item">
              <span className="snp-icon-box">
                <Icon name="document" size={19} />
              </span>
              <div className="snp-suggestion-body">
                <strong>Phản hồi đánh giá khách hàng</strong>
                <p>
                  {unansweredReviews > 0
                    ? `Có ${unansweredReviews} đánh giá mới đang chờ cơ sở phản hồi.`
                    : `Tổng cộng ${reviews.data?.count ?? 0} đánh giá từ khách lưu trú.`}
                </p>
              </div>
              <Link href={`/partner/reviews${propQuery}`} className="snp-btn snp-btn-subtle snp-btn-sm">
                Review
              </Link>
            </li>

            <li className="snp-suggestion-item">
              <span className="snp-icon-box">
                <Icon name="trendingUp" size={19} />
              </span>
              <div className="snp-suggestion-body">
                <strong>Tối ưu giá theo ngày</strong>
                <p>Điều chỉnh giá cuối tuần và tồn phòng linh hoạt trên lịch bán.</p>
              </div>
              <Link href={`/partner/inventory${propQuery}`} className="snp-btn snp-btn-subtle snp-btn-sm">
                Open
              </Link>
            </li>
          </ul>

          <div className="snp-score-pill-bar">
            <span style={{ color: contentChecks.score === 4 ? "#059669" : "#d97706", display: "inline-flex" }}>
              <Icon name="check" size={16} />
            </span>
            <span>
              Content score:{" "}
              <strong style={{ color: contentChecks.score === 4 ? "#047857" : "#b45309" }}>
                {contentChecks.label}
              </strong>
            </span>
          </div>
        </Card>

        <Card>
          <div style={{ display: "flex", flexWrap: "wrap", alignItems: "center", justifyContent: "space-between", gap: 10, marginBottom: 4 }}>
            <div>
              <h2 className="snp-card-title" style={{ marginBottom: 4 }}>Occupancy</h2>
              <p className="snp-card-sub" style={{ margin: 0 }}>
                Theo dõi tỷ lệ phòng đã được giữ so với tổng sức chứa trong {occDays.length} ngày gần nhất.
              </p>
            </div>
            <select
              aria-label="Số ngày hiển thị biểu đồ công suất"
              value={occRange}
              onChange={(e) => setOccRange(Number(e.target.value))}
              className="snp-pill-select snp-pill-select--white"
            >
              <option value={8}>8 ngày gần nhất</option>
              <option value={14}>14 ngày gần nhất</option>
              <option value={30}>30 ngày gần nhất</option>
            </select>
          </div>

          <div style={{ marginTop: 14 }}>
            {report.loading ? (
              <div className="snp-skeleton" style={{ height: 220 }} />
            ) : occValues.some((v) => v != null) ? (
              <>
                <OccupancyChart
                  labels={occDays.map((d) => formatShortDate(d.date))}
                  mine={occValues}
                  baseline={avgOccupancy}
                />
                <ChartLegend
                  items={[
                    { color: "#f5a623", label: "Công suất phòng của bạn (%)" },
                    { color: "#7c6f9e", label: "Trung bình kỳ của cơ sở (%)" },
                  ]}
                />
              </>
            ) : (
              <div className="snp-empty" style={{ padding: "32px 16px" }}>
                <p style={{ marginBottom: 12 }}>
                  Chưa có dữ liệu tồn phòng trong khoảng thời gian này để tính công suất.
                </p>
                <Link href={`/partner/inventory${propQuery}`} className="snp-btn snp-btn-outline snp-btn-sm">
                  Cập nhật lịch phòng trống
                </Link>
              </div>
            )}
          </div>
        </Card>
      </div>
    </div>
  );
}
