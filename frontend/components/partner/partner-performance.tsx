"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useMemo, useState } from "react";
import { ErrorBox, useApiData } from "../shared/app-ui";
import { Icon } from "../shared/icon";
import { dateInVietnam } from "../shared/search-form";

type Report = {
  propertyName: string; roomTypes: number; roomNights: number; sales: number; received: number;
  averageNight: number | null; statuses: Record<string, number>;
  days: { date: string; bookings: number; sales: number; capacity: number | null; held: number }[];
};
const offsetDate = (date: string, days: number) => new Date(Date.parse(`${date}T00:00:00Z`) + days * 86400000).toISOString().slice(0, 10);
const currency = (amount?: number | null) => amount == null ? "—" : new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND", maximumFractionDigits: 0 }).format(amount);
const dateLabel = (date: string) => new Intl.DateTimeFormat("vi-VN", { day: "numeric", month: "short", timeZone: "UTC" }).format(new Date(`${date}T00:00:00Z`));

export function PartnerPerformance() {
  const query = useSearchParams();
  const propertyId = query.get("propertyId") || "";
  const today = dateInVietnam();
  const [period, setPeriod] = useState(30);
  const from = offsetDate(today, -(period - 1));
  const { data, error, loading, reload } = useApiData<Report>(propertyId ? `partner/properties/${encodeURIComponent(propertyId)}/performance?${new URLSearchParams({ from, to: today })}` : null);
  const max = Math.max(1, ...(data?.days || []).map((day) => Number(day.sales || 0)));
  const totalBookings = useMemo(() => Object.values(data?.statuses || {}).reduce((sum, value) => sum + Number(value || 0), 0), [data?.statuses]);

  return <div className="partner-page">
    <header className="partner-page-heading"><div><p className="partner-eyebrow">BÁO CÁO CƠ SỞ</p><h1>{data?.propertyName || "Hiệu suất kinh doanh"}</h1><p>Doanh thu, thanh toán đã xác nhận, đêm phòng và trạng thái đơn trong khoảng thời gian chọn.</p></div><label className="partner-select-control"><span>Kỳ báo cáo</span><select aria-label="Kỳ báo cáo" value={period} onChange={(event) => setPeriod(Number(event.target.value))}><option value={7}>7 ngày</option><option value={14}>14 ngày</option><option value={30}>30 ngày</option><option value={90}>90 ngày</option></select></label></header>
    {error && <ErrorBox message={error} retry={reload} />}
    {loading && <div className="partner-page-loading" role="status">Đang tải báo cáo…</div>}
    {data && <>
      <section className="partner-kpis partner-kpis-four">
        <article className="partner-kpi"><span><Icon name="calendar" size={17} />Đơn trong kỳ</span><strong>{totalBookings.toLocaleString("vi-VN")}</strong><small>Nhóm theo thời điểm tạo đơn</small></article>
        <article className="partner-kpi"><span><Icon name="trendingUp" size={17} />Doanh thu ghi nhận</span><strong>{currency(data.sales)}</strong><small>Đơn được tính doanh thu</small></article>
        <article className="partner-kpi"><span><Icon name="briefcase" size={17} />Đã thanh toán</span><strong>{currency(data.received)}</strong><small>Thanh toán được xác nhận</small></article>
        <article className="partner-kpi"><span><Icon name="bed" size={17} />Đêm phòng</span><strong>{data.roomNights.toLocaleString("vi-VN")}</strong><small>Giá trị trung bình {currency(data.averageNight)}</small></article>
      </section>
      <section className="partner-panel partner-report-panel">
        <header className="partner-panel-heading"><div><h2>Doanh thu từng ngày</h2><p>{dateLabel(from)} – {dateLabel(today)} · VND</p></div><button className="partner-secondary-button" type="button" onClick={reload}><Icon name="refresh" size={16} />Làm mới</button></header>
        <div className="partner-bar-chart partner-bar-chart-large" role="img" aria-label={`Doanh thu theo ngày trong ${period} ngày`}>
          {(data.days || []).map((day) => <div className="partner-bar-column" key={day.date} title={`${dateLabel(day.date)}: ${currency(day.sales)}`}><div className="partner-bar-track"><span style={{ height: `${Math.max(day.sales ? 4 : 0, Math.round((Number(day.sales) / max) * 100))}%` }} /></div><small>{dateLabel(day.date)}</small></div>)}
        </div>
        <div className="partner-table-wrap"><table className="partner-report-table"><thead><tr><th>Ngày</th><th>Đơn</th><th>Doanh thu</th><th>Sức chứa</th><th>Phòng đã giữ</th></tr></thead><tbody>{data.days.map((day) => <tr key={day.date}><td>{new Intl.DateTimeFormat("vi-VN", { dateStyle: "medium", timeZone: "UTC" }).format(new Date(`${day.date}T00:00:00Z`))}</td><td>{day.bookings}</td><td>{currency(day.sales)}</td><td>{day.capacity ?? "—"}</td><td>{day.capacity == null ? "—" : day.held}</td></tr>)}</tbody></table></div>
      </section>
      <section className="partner-panel partner-status-panel"><header className="partner-panel-heading"><div><h2>Phân bổ đơn theo trạng thái</h2><p>Số liệu trong cùng khoảng báo cáo.</p></div></header><div className="partner-status-list">{Object.entries(data.statuses || {}).map(([status, count]) => <div key={status}><span className={`partner-status-dot status-${status.toLowerCase()}`} /><span>{status.replaceAll("_", " ")}</span><strong>{count}</strong></div>)}</div></section>
    </>}
    {!propertyId && !loading && <section className="partner-empty-state"><span className="partner-empty-icon"><Icon name="building" size={25} /></span><h2>Chưa có chỗ nghỉ để báo cáo</h2><p>Thêm chỗ nghỉ trước để xem hiệu suất kinh doanh.</p><Link className="partner-primary-button" href="/partner/properties">Quản lý chỗ nghỉ</Link></section>}
  </div>;
}
