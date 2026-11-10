"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Empty, ErrorBox, useApiData } from "../shared/app-ui";
import { Icon } from "../shared/icon";
import { PropertySelect } from "../shared/partner-selection";
import { dateInVietnam } from "../shared/search-form";
import { displayDate } from "../shared/trip-ui";
import { money, statusNames, type Page } from "../../types/shared/booking";

type Day = { date: string; bookings: number; sales: number; capacity: number | null; held: number };
type Performance = {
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

const statusColors: Record<string, string> = {
  CONFIRMED: "#2468e5", CHECKED_IN: "#467572", COMPLETED: "#68798e", PENDING: "#a37b42",
  CANCELLED: "#94656a", EXPIRED: "#9da8b8", NO_SHOW: "#776b81",
};

function dateBefore(date: string, days: number) {
  const shifted = new Date(date + "T00:00:00Z");
  shifted.setUTCDate(shifted.getUTCDate() - days);
  return shifted.toISOString().slice(0, 10);
}

function Trend({ days, mode }: { days: Day[]; mode: "sales" | "inventory" }) {
  const inventory = mode === "inventory";
  const values = days.map(day => inventory ? (day.capacity ? day.held / day.capacity * 100 : day.capacity) : day.sales);
  const maximum = inventory ? 100 : Math.max(1, ...values.map(value => value ?? 0));
  const label = (value: number) => inventory ? Math.round(value) + "%" : money(value);
  return <>
    {values.every(value => value === null || value === 0) && <p className="performance-chart-note">
      {inventory ? "Chưa có phòng được giữ hoặc đặt trong kỳ này." : "Chưa ghi nhận doanh số trong kỳ này."}
    </p>}
    <div className="performance-trend" aria-hidden="true">
      {values.map((value, index) => (
        <div key={days[index].date} className="performance-column" title={displayDate(days[index].date) + " · " + (value === null ? "Chưa có tồn kho" : label(value))}>
          <span className={value === null ? "performance-missing" : ""} style={{ height: value === null ? "4px" : Math.max(2, value / maximum * 100) + "%" }} />
        </div>
      ))}
    </div>
    <div className="performance-axis"><span>{displayDate(days[0].date)}</span><span>{displayDate(days[days.length - 1].date)}</span></div>
    <details className="performance-data">
      <summary>Xem số liệu từng ngày</summary>
      <div className="performance-table">
        <table>
          <thead><tr><th>Ngày</th>{inventory ? <><th>Đã giữ/đặt</th><th>Sức chứa</th></> : <th>Đơn tạo</th>}<th>{inventory ? "Tỷ lệ" : "Giá trị đặt phòng"}</th></tr></thead>
          <tbody>{days.map((day, index) => <tr key={day.date}><td>{displayDate(day.date)}</td>
            {inventory ? <><td>{day.capacity === null ? "—" : day.held}</td><td>{day.capacity ?? "—"}</td></> : <td>{day.bookings}</td>}
            <td>{values[index] === null ? "Chưa cấu hình" : label(values[index])}</td>
          </tr>)}</tbody>
        </table>
      </div>
    </details>
  </>;
}

function StatusChart({ statuses }: { statuses: Performance["statuses"] }) {
  const entries = Object.entries(statusColors).filter(([key]) => statuses[key]);
  const total = entries.reduce((sum, [key]) => sum + statuses[key], 0);
  let offset = 0;
  const slices = entries.map(([key, color]) => {
    const end = offset + statuses[key] / total * 100;
    const slice = color + " " + offset + "% " + end + "%";
    offset = end;
    return slice;
  });
  return <div className="performance-breakdown">
    <div className="performance-donut" style={{ background: total ? "conic-gradient(" + slices.join(", ") + ")" : undefined }}>
      <div><strong>{total}</strong><span>đơn tạo</span></div>
    </div>
    {total > 0 ? <ul>{entries.map(([key, color]) => <li key={key}><i style={{ backgroundColor: color }} /><span>{statusNames[key] || key}</span><strong>{statuses[key]}</strong></li>)}</ul>
      : <p>Chưa có đơn được tạo trong kỳ này.</p>}
  </div>;
}

export function PartnerOverview() {
  const params = useSearchParams();
  const router = useRouter();
  const today = dateInVietnam();
  const [period, setPeriod] = useState("30");
  const [draft, setDraft] = useState({ from: dateBefore(today, 29), to: today });
  const [range, setRange] = useState(draft);
  const [mode, setMode] = useState<"sales" | "inventory">("sales");
  const properties = useApiData<Page<{ id: number }>>("partner/properties/mine?page=0&size=50");
  const property = params.get("propertyId") || String(properties.data?.content[0]?.id ?? "");
  const report = useApiData<Performance>(property ? `partner/properties/${property}/performance?from=${range.from}&to=${range.to}` : null);
  const data = report.data;
  const scoped = (path: string, extra?: string) => path + (property ? "?propertyId=" + encodeURIComponent(property) + (extra ? "&" + extra : "") : "");

  return <div className="partner-performance">
    <header className="partner-page-intro partner-report-intro">
      <div><h1>Tổng quan đối tác</h1><p>Theo dõi đơn đặt phòng và hiệu suất của chỗ nghỉ.</p></div>
      <Link className="blue-button" href={scoped("/partner/inventory")}><Icon name="calendar" size={17} />Mở lịch giá và tồn phòng</Link>
    </header>
    <section className="performance-card performance-filters partner-report-toolbar" aria-label="Bộ lọc báo cáo">
      <PropertySelect value={property} onChange={id => router.replace(id ? "/partner/overview?propertyId=" + encodeURIComponent(id) : "/partner/overview")} />
      <form onSubmit={event => { event.preventDefault(); setRange(draft); }}>
        <label>Kỳ báo cáo<select value={period} onChange={event => {
          const value = event.target.value;
          setPeriod(value);
          if (value !== "custom") {
            const next = { from: dateBefore(today, Number(value) - 1), to: today };
            setDraft(next);
            setRange(next);
          }
        }}><option value="7">7 ngày gần nhất</option><option value="30">30 ngày gần nhất</option><option value="custom">Tùy chọn</option></select></label>
        {period === "custom" && <>
          <label>Từ ngày<input type="date" required value={draft.from} max={draft.to} onChange={event => setDraft({ ...draft, from: event.target.value })} /></label>
          <label>Đến ngày<input type="date" required value={draft.to} min={draft.from} onChange={event => setDraft({ ...draft, to: event.target.value })} /></label>
          <button className="blue-button" type="submit">Áp dụng</button>
        </>}
      </form>
    </section>
    {!property && properties.loading && <p role="status">Đang tải chỗ nghỉ…</p>}
    {!property && !properties.loading && !properties.error && <Empty><Link href="/partner">Tạo chỗ nghỉ đầu tiên</Link> để bắt đầu theo dõi kết quả.</Empty>}
    {property && report.loading && <div className="performance-card" role="status">Đang tải báo cáo…</div>}
    {property && report.error && <ErrorBox message={report.error} retry={report.reload} />}
    {property && !report.loading && data && <div key={property} className="performance-content">
      <div className="performance-context"><h2>{data.propertyName}</h2><span><Icon name="calendar" size={15} />{displayDate(range.from)} – {displayDate(range.to)} · Giờ Việt Nam</span></div>
      <section className="performance-card partner-today">
        <div className="performance-section-heading"><div><h2>Vận hành hôm nay</h2><p>{displayDate(data.today)}</p></div></div>
        <div className="performance-operations">
          <Link href={scoped("/partner/bookings", "status=CONFIRMED&operation=arrival")}><Icon name="calendar" size={20} /><span>Chờ nhận phòng<strong>{data.arrivalsToday}</strong></span></Link>
          <Link href={scoped("/partner/bookings", "status=CHECKED_IN&operation=departure")}><Icon name="calendar" size={20} /><span>Chờ trả phòng<strong>{data.departuresToday}</strong></span></Link>
          <Link href={scoped("/partner/inventory")}><Icon name="bed" size={20} /><span>Sức chứa đã cấu hình<strong>{data.capacityToday === null ? "Chưa có lịch" : data.capacityToday + " phòng"}</strong></span></Link>
          <Link href={`/partner/properties/${property}`}><Icon name="building" size={20} /><span>Loại phòng đang hoạt động<strong>{data.roomTypes}</strong></span></Link>
          <Link href={scoped("/partner/reviews")}><Icon name="document" size={20} /><span>Đánh giá khách<strong>Đọc và phản hồi</strong></span></Link>
        </div>
      </section>
      <section aria-label="Kết quả bán phòng" className="partner-kpi-strip">
        {[
          { title: "Giá trị đặt phòng", value: money(data.sales), detail: "Đơn hợp lệ tạo trong kỳ" },
          { title: "Tiền đã nhận", value: money(data.received), detail: "Thanh toán xác nhận trong kỳ, trước hoàn tiền" },
          { title: "Đêm phòng bán", value: data.roomNights, detail: "Số phòng × số đêm của các đơn hợp lệ" },
          { title: "Giá bình quân / đêm", value: data.averageNight === null ? "—" : money(data.averageNight), detail: "Giá trị đặt phòng ÷ đêm phòng bán" },
        ].map(item => <article key={item.title} className="performance-card performance-metric"><span>{item.title}</span><strong>{item.value}</strong><small>{item.detail}</small></article>)}
      </section>
      <div className="partner-report-grid">
        <section className="performance-card partner-report-panel">
          <div className="performance-section-heading"><div><h2>Xu hướng theo ngày</h2><p>{mode === "sales" ? "Giá trị theo ngày tạo đơn" : "Tỷ lệ giữ/đặt theo đêm, gồm phòng đang giữ chỗ"}</p></div>
            <div className="performance-tabs" aria-label="Chỉ số biểu đồ">
              <button type="button" aria-pressed={mode === "sales"} onClick={() => setMode("sales")}>Doanh số</button>
              <button type="button" aria-pressed={mode === "inventory"} onClick={() => setMode("inventory")}>Tồn phòng</button>
            </div>
          </div>
          <Trend days={data.days} mode={mode} />
        </section>
        <section className="performance-card partner-report-panel">
          <div className="performance-section-heading"><div><h2>Tình hình đặt phòng</h2><p>Trạng thái của các đơn được tạo trong kỳ</p></div></div>
          <StatusChart statuses={data.statuses} />
          <Link href={scoped("/partner/bookings")} className="text-link">Mở danh sách đơn</Link>
        </section>
      </div>
    </div>}
  </div>;
}

