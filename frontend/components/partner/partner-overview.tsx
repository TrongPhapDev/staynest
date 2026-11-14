"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useMemo, useState } from "react";
import { ErrorBox, useApiData } from "../shared/app-ui";
import { Icon } from "../shared/icon";
import { dateInVietnam } from "../shared/search-form";
import type { Page } from "../../types/shared/booking";

type Day = { date: string; bookings: number; sales: number; capacity: number | null; held: number };
type Report = {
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
type Property = { id: number; name: string; status?: string };

const dateOffset = (date: string, amount: number) => new Date(Date.parse(`${date}T00:00:00Z`) + amount * 86400000).toISOString().slice(0, 10);
const money = (value?: number | null) => value == null ? "—" : new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND", maximumFractionDigits: 0 }).format(value);
const shortDate = (value: string) => new Intl.DateTimeFormat("vi-VN", { day: "numeric", month: "short", timeZone: "UTC" }).format(new Date(`${value}T00:00:00Z`));

function OccupancyChart({ days }: { days: Day[] }) {
  const width = 900;
  const height = 250;
  const plot = { left: 48, right: 18, top: 18, bottom: 38 };
  const plotWidth = width - plot.left - plot.right;
  const plotHeight = height - plot.top - plot.bottom;
  const values = days.map((day) => day.capacity && day.capacity > 0 ? Math.min(100, Math.round(day.held / day.capacity * 100)) : null);
  const known = values.flatMap((value) => value == null ? [] : [value]);
  const average = known.length ? known.reduce((sum, value) => sum + value, 0) / known.length : null;
  const step = days.length > 1 ? plotWidth / days.length : plotWidth;
  const x = (index: number) => plot.left + step * index + step / 2;
  const y = (value: number) => plot.top + plotHeight * (1 - value / 100);
  const linePoints = values.map((value, index) => value == null ? null : `${x(index)},${y(value)}`).filter(Boolean).join(" ");
  const labelEvery = Math.max(1, Math.ceil(days.length / 12));

  return <div className="partner-occupancy-chart-scroll">
    <svg className="partner-occupancy-chart" viewBox={`0 0 ${width} ${height}`} role="img" aria-label="Biểu đồ tỷ lệ phòng đã được giữ theo ngày">
      {[0, 20, 40, 60, 80, 100].map((value) => <g key={value}><line x1={plot.left} x2={width - plot.right} y1={y(value)} y2={y(value)} className="partner-chart-gridline"/><text x={plot.left - 9} y={y(value) + 4} textAnchor="end" className="partner-chart-axis">{value}%</text></g>)}
      {values.map((value, index) => value == null ? null : <rect key={days[index].date} x={x(index) - Math.max(2, Math.min(11, step * .27))} y={y(value)} width={Math.max(4, Math.min(22, step * .54))} height={plot.top + plotHeight - y(value)} rx="3" className="partner-occupancy-bar"><title>{`${shortDate(days[index].date)}: ${value}% số phòng đã giữ`}</title></rect>)}
      {average != null && <line x1={plot.left} x2={width - plot.right} y1={y(average)} y2={y(average)} className="partner-average-line"><title>{`Trung bình kỳ: ${Math.round(average)}%`}</title></line>}
      {linePoints && <polyline points={linePoints} className="partner-occupancy-line"/>}
      {days.map((day, index) => index % labelEvery === 0 || index === days.length - 1 ? <text key={day.date} x={x(index)} y={height - 9} textAnchor="middle" className="partner-chart-axis">{shortDate(day.date)}</text> : null)}
    </svg>
    {!known.length && <p className="partner-chart-empty">Chưa có dữ liệu tồn phòng theo ngày trong khoảng đã chọn.</p>}
    <div className="partner-chart-legend"><span><i className="partner-legend-bar"/>Công suất đã giữ</span><span><i className="partner-legend-average"/>Trung bình cơ sở trong kỳ</span></div>
  </div>;
}

export function PartnerOverview() {
  const searchParams = useSearchParams();
  const today = dateInVietnam();
  const [period, setPeriod] = useState(90);
  const properties = useApiData<Page<Property>>("partner/properties/mine?page=0&size=50");
  const propertyId = searchParams.get("propertyId") || String(properties.data?.content[0]?.id || "");
  const from = dateOffset(today, -(period - 1));
  const report = useApiData<Report>(propertyId ? `partner/properties/${encodeURIComponent(propertyId)}/performance?${new URLSearchParams({ from, to: today })}` : null);
  const statuses = report.data?.statuses || {};
  const totalBookings = useMemo(() => Object.values(statuses).reduce((sum, value) => sum + Number(value || 0), 0), [statuses]);
  const cancelled = Number(statuses.CANCELLED || 0) + Number(statuses.EXPIRED || 0);

  if (properties.loading) return <div className="partner-page"><div className="partner-page-loading" role="status">Đang tải thông tin chỗ nghỉ…</div></div>;
  if (properties.error) return <div className="partner-page"><ErrorBox message={properties.error} retry={properties.reload} /></div>;
  if (!propertyId) return <div className="partner-page"><section className="partner-empty-state"><span className="partner-empty-icon"><Icon name="building" size={25} /></span><p className="partner-eyebrow">BẮT ĐẦU QUẢN LÝ</p><h1>Thêm chỗ nghỉ đầu tiên</h1><p>Tạo hồ sơ cơ sở lưu trú để quản lý phòng, giá, tồn phòng và đơn đặt phòng từ một nơi.</p><Link className="partner-primary-button" href="/partner/properties">Thêm chỗ nghỉ</Link></section></div>;

  return <div className="partner-page partner-overview-page">
    <section className="partner-page-heading partner-overview-heading">
      <div><p className="partner-eyebrow">TRUNG TÂM VẬN HÀNH</p><h1>{report.data?.propertyName || "Tổng quan chỗ nghỉ"}</h1><p>Theo dõi đặt phòng, hiệu quả kinh doanh và tình hình phòng trong một màn hình.</p></div>
      <label className="partner-select-control"><span>Khoảng thời gian</span><select aria-label="Khoảng thời gian báo cáo" value={period} onChange={(event) => setPeriod(Number(event.target.value))}><option value={7}>7 ngày gần nhất</option><option value={30}>30 ngày gần nhất</option><option value={90}>90 ngày gần nhất</option></select></label>
    </section>
    {report.error && <ErrorBox message={report.error} retry={report.reload} />}
    {report.loading && <div className="partner-page-loading" role="status">Đang tổng hợp số liệu…</div>}
    {report.data && <>
      <section className="partner-summary-grid" aria-label="Tóm tắt kinh doanh">
        <article className="partner-summary-card"><header><h2>Kết quả kinh doanh</h2><span>{period} ngày</span></header><div className="partner-summary-metrics">
          <div><span>Đặt phòng</span><strong>{totalBookings.toLocaleString("vi-VN")}</strong></div>
          <div><span>Đêm phòng</span><strong>{report.data.roomNights.toLocaleString("vi-VN")}</strong></div>
          <div><span>Giá trị TB / đêm</span><strong>{money(report.data.averageNight)}</strong></div>
          <div><span>Doanh thu ghi nhận</span><strong>{money(report.data.sales)}</strong></div>
        </div><Link href={`/partner/performance?propertyId=${encodeURIComponent(propertyId)}`}>Mở báo cáo chi tiết <Icon name="arrow" size={14}/></Link></article>
        <article className="partner-summary-card"><header><h2>Lịch khách lưu trú</h2><Link href={`/partner/bookings?propertyId=${encodeURIComponent(propertyId)}&arrival=${today}`}>7 ngày tới <Icon name="chevron" size={13}/></Link></header><div className="partner-summary-metrics partner-summary-metrics-operations">
          <div><span>Nhận phòng hôm nay</span><strong>{report.data.arrivalsToday}</strong></div>
          <div><span>Trả phòng hôm nay</span><strong>{report.data.departuresToday}</strong></div>
          <div><span>Đơn đã hủy / hết hạn</span><strong>{cancelled}</strong></div>
        </div><div className="partner-summary-footer"><span>Doanh thu đã thanh toán</span><strong>{money(report.data.received)}</strong></div></article>
      </section>

      <section className="partner-dashboard-grid partner-insights-grid">
        <article className="partner-panel partner-suggestions-panel"><header className="partner-panel-heading"><div><h2>Việc nên làm</h2><p>Gợi ý dựa trên dữ liệu và trạng thái chỗ nghỉ của bạn.</p></div></header>
          <div className="partner-suggestion-list">
            {report.data.roomTypes === 0 && <Link href={`/partner/properties/${encodeURIComponent(propertyId)}`}><span className="partner-suggestion-icon"><Icon name="bed" size={18}/></span><span><strong>Tạo loại phòng đầu tiên</strong><small>Khách cần thấy lựa chọn phòng trước khi đặt.</small></span><Icon name="arrow" size={15}/></Link>}
            {report.data.capacityToday == null && <Link href={`/partner/inventory?propertyId=${encodeURIComponent(propertyId)}`}><span className="partner-suggestion-icon"><Icon name="calendar" size={18}/></span><span><strong>Cập nhật giá và phòng trống</strong><small>Chưa có lịch tồn phòng để tính công suất hôm nay.</small></span><Icon name="arrow" size={15}/></Link>}
            <Link href={`/partner/bookings?propertyId=${encodeURIComponent(propertyId)}`}><span className="partner-suggestion-icon"><Icon name="calendar" size={18}/></span><span><strong>Kiểm tra danh sách đặt phòng</strong><small>{totalBookings ? `${totalBookings} đơn phát sinh trong kỳ đang chọn.` : "Theo dõi các đơn mới và lịch khách đến."}</small></span><Icon name="arrow" size={15}/></Link>
            <Link href={`/partner/reviews?propertyId=${encodeURIComponent(propertyId)}`}><span className="partner-suggestion-icon"><Icon name="document" size={18}/></span><span><strong>Phản hồi nhận xét của khách</strong><small>Quản lý đánh giá để chăm sóc trải nghiệm lưu trú.</small></span><Icon name="arrow" size={15}/></Link>
          </div>
          <div className="partner-content-status"><span className="partner-content-status-dot"/><span>Nội dung và chương trình tăng trưởng chỉ hiển thị khi có dữ liệu dịch vụ tương ứng.</span></div>
        </article>

        <article className="partner-panel partner-occupancy-panel"><header className="partner-panel-heading"><div><h2>Công suất phòng</h2><p>Theo dõi số phòng đã được giữ so với tổng sức chứa mỗi ngày.</p></div><Link href={`/partner/inventory?propertyId=${encodeURIComponent(propertyId)}`}>Quản lý tồn phòng <Icon name="arrow" size={14}/></Link></header>
          <OccupancyChart days={report.data.days || []}/>
        </article>
      </section>

      <section className="partner-lower-grid partner-today-grid">
        <article className="partner-panel partner-operations-panel"><header className="partner-panel-heading"><div><h2>Vận hành hôm nay</h2><p>{new Intl.DateTimeFormat("vi-VN", { dateStyle: "full", timeZone: "Asia/Ho_Chi_Minh" }).format(new Date())}</p></div><Link href={`/partner/bookings?propertyId=${encodeURIComponent(propertyId)}`}>Tất cả đặt phòng <Icon name="arrow" size={14}/></Link></header>
          <div className="partner-operation-row"><span className="partner-operation-icon"><Icon name="logIn" size={17}/></span><div><strong>{report.data.arrivalsToday}</strong><small>Khách nhận phòng hôm nay</small></div><Link href={`/partner/bookings?propertyId=${encodeURIComponent(propertyId)}&arrival=${today}`}>Mở danh sách</Link></div>
          <div className="partner-operation-row"><span className="partner-operation-icon"><Icon name="logout" size={17}/></span><div><strong>{report.data.departuresToday}</strong><small>Khách trả phòng hôm nay</small></div><Link href={`/partner/bookings?propertyId=${encodeURIComponent(propertyId)}&status=CHECKED_IN`}>Mở danh sách</Link></div>
          <div className="partner-operation-row"><span className="partner-operation-icon"><Icon name="bed" size={17}/></span><div><strong>{report.data.roomTypes}</strong><small>Loại phòng đang hoạt động</small></div><Link href={`/partner/properties/${encodeURIComponent(propertyId)}`}>Quản lý</Link></div>
        </article>
        <article className="partner-panel partner-status-panel"><header className="partner-panel-heading"><div><h2>Tình trạng đặt phòng</h2><p>Phân bổ trạng thái trong khoảng {period} ngày.</p></div></header><div className="partner-status-list">{Object.entries(statuses).length ? Object.entries(statuses).map(([status, count]) => <div key={status}><span className={`partner-status-dot status-${status.toLowerCase()}`}/><span>{status.replaceAll("_", " ")}</span><strong>{count}</strong></div>) : <p className="partner-chart-empty">Chưa có đơn trong kỳ.</p>}</div></article>
      </section>
    </>}
  </div>;
}
