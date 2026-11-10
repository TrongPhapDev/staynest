"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Empty, ErrorBox, useApiData } from "../shared/app-ui";
import { useApiClient } from "../shared/auth-provider";
import { PropertySelect, RoomSelect } from "../shared/partner-selection";
import { Icon } from "../shared/icon";
import { dateInVietnam } from "../shared/search-form";
import { displayDate } from "../shared/trip-ui";
import { money, type Page } from "../../types/shared/booking";

type Availability = {
  stayDate: string;
  totalRooms: number;
  roomsAvailable: number;
  reservedRooms: number;
  priceOverride: number | null;
  version: number;
};

const weekdays = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];
const iso = (date: Date) => date.toISOString().slice(0, 10);

export function PartnerInventoryCalendar() {
  const params = useSearchParams();
  const router = useRouter();
  const today = dateInVietnam();
  const [month, setMonth] = useState(today.slice(0, 7));
  const properties = useApiData<Page<{ id: number }>>("partner/properties/mine?page=0&size=1");
  const property = params.get("propertyId") || String(properties.data?.content[0]?.id ?? "");
  const rooms = useApiData<Page<{ id: number; propertyId: number }>>(property ? `partner/room-types/mine?propertyId=${property}&page=0&size=1` : null);
  const room = params.get("roomTypeId") || (!rooms.loading ? String(rooms.data?.content.find(item => String(item.propertyId) === property)?.id ?? "") : "");
  const moveMonth = (direction: number) => {
    const date = new Date(month + "-01T00:00:00Z");
    date.setUTCMonth(date.getUTCMonth() + direction);
    setMonth(iso(date).slice(0, 7));
  };
  const update = (propertyId: string, roomTypeId?: string) => router.replace(
    "/partner/inventory" + (propertyId ? "?propertyId=" + encodeURIComponent(propertyId) : "") + (roomTypeId ? "&roomTypeId=" + encodeURIComponent(roomTypeId) : ""),
  );

  return <div className="partner-inventory">
    <header className="partner-page-intro">
      <div><h1>Lịch giá và tồn phòng</h1><p>Chọn loại phòng và các ngày muốn mở bán hoặc chỉnh giá theo đêm.</p></div>
      {property && <Link className="outline-button" href={`/partner/properties/${property}`}>Quản lý phòng và gói giá</Link>}
    </header>
    <section className="performance-card performance-filters" aria-label="Chọn lịch tồn phòng">
      <PropertySelect value={property} onChange={id => update(id)} />
      <RoomSelect key={property} propertyId={property} value={room} onChange={id => update(property, id)} />
      <label>Tháng hiển thị<input type="month" value={month} onChange={event => { if (/^\d{4}-\d{2}$/.test(event.target.value)) setMonth(event.target.value); }} /></label>
      <div className="inventory-month-controls">
        <button className="outline-button" type="button" onClick={() => moveMonth(-1)}><Icon name="arrow" size={16} style={{ transform: "rotate(180deg)" }} /><span>Tháng trước</span></button>
        <button className="outline-button" type="button" onClick={() => setMonth(today.slice(0, 7))}>Tháng hiện tại</button>
        <button className="outline-button" type="button" onClick={() => moveMonth(1)}><span>Tháng sau</span><Icon name="arrow" size={16} /></button>
      </div>
    </section>
    {property && !room && rooms.loading && <p role="status">Đang tải loại phòng…</p>}
    {property && !room && rooms.error && <ErrorBox message={rooms.error} retry={rooms.reload} />}
    {!property && !properties.loading && !properties.error && <Empty><Link href="/partner">Tạo chỗ nghỉ</Link> trước khi mở lịch.</Empty>}
    {property && !room && !rooms.loading && !rooms.error && <Empty><Link href={`/partner/properties/${property}`}>Tạo loại phòng</Link> để thiết lập số phòng và giá.</Empty>}
    {room && <InventoryMonth key={property + "/" + room + "/" + month} room={room} month={month} today={today} />}
  </div>;
}

function InventoryMonth({ room, month, today }: { room: string; month: string; today: string }) {
  const { api } = useApiClient();
  const first = new Date(month + "-01T00:00:00Z");
  const next = new Date(Date.UTC(first.getUTCFullYear(), first.getUTCMonth() + 1, 1));
  const monthEnd = iso(next);
  const from = iso(first) < today ? today : iso(first);
  const availability = useApiData<Availability[]>(from < monthEnd
    ? `partner/availability/mine?roomTypeId=${room}&from=${from}&to=${monthEnd}`
    : null);
  const [view, setView] = useState<"calendar" | "matrix" | "list">("calendar");
  const [selected, setSelected] = useState<string[]>([]);
  const [capacity, setCapacity] = useState("");
  const [priceMode, setPriceMode] = useState("keep");
  const [price, setPrice] = useState("");
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [stale, setStale] = useState(false);
  const data = new Map(availability.data?.map(item => [item.stayDate, item]));
  const startOffset = (first.getUTCDay() + 6) % 7;
  const count = Math.round((next.getTime() - first.getTime()) / 86400000);
  const dates = Array.from({ length: count }, (_, day) => month + "-" + String(day + 1).padStart(2, "0"));
  const missing = selected.some(date => !data.has(date));

  const locked = saving || stale || availability.loading || !!availability.error;
  const toggleDate = (date: string) => {
    setSelected(previous => previous.includes(date) ? previous.filter(value => value !== date) : [...previous, date]);
    setMessage("");
  };

  async function save(event: React.FormEvent) {
    event.preventDefault();
    if (!selected.length || saving || stale || availability.loading || availability.error) return;
    const items = [...selected].sort().map(stayDate => {
      const current = data.get(stayDate);
      return {
        stayDate,
        totalRooms: capacity === "" ? current?.totalRooms : Number(capacity),
        priceOverride: priceMode === "keep" ? current?.priceOverride ?? null : priceMode === "base" ? null : Number(price),
        expectedVersion: current?.version ?? null,
      };
    });
    setMessage("");
    if (items.some(item => item.totalRooms === undefined || item.totalRooms < (data.get(item.stayDate)?.reservedRooms ?? 0))) {
      setError("Nhập sức chứa cho ngày mới. Sức chứa phải đủ cho số phòng đã giữ hoặc đặt.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      await api("partner/availability/bulk", { method: "PUT", body: JSON.stringify({ roomTypeId: Number(room), items }) });
      setMessage(`Đã lưu ${items.length} ngày.`);
      setSelected([]);
      setCapacity("");
      setPriceMode("keep");
      setPrice("");
      availability.reload();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Chưa lưu được lịch phòng.");
      if (cause && typeof cause === "object" && "status" in cause && cause.status === 409) setStale(true);
    } finally {
      setSaving(false);
    }
  }

  return <div className={`inventory-workspace ${view === "calendar" ? "inventory-split" : ""}`}>
    <section className="performance-card">
      <div className="performance-section-heading"><div><h2>Lịch theo ngày</h2><p>Chọn từng ngày hoặc chọn toàn bộ ngày còn mở chỉnh sửa trong tháng.</p></div>
        <div className="inventory-month-controls">
          <div className="performance-tabs" aria-label="Kiểu hiển thị lịch">
            <button type="button" aria-pressed={view === "calendar"} onClick={() => setView("calendar")}>Lịch tháng</button>
            <button type="button" aria-pressed={view === "matrix"} onClick={() => setView("matrix")}>Bảng theo ngày</button>
            <button type="button" aria-pressed={view === "list"} onClick={() => setView("list")}>Danh sách</button>
          </div>
          <button className="outline-button" type="button" disabled={locked || from >= monthEnd}
            onClick={() => setSelected(dates.filter(date => date >= today))}>Chọn cả tháng</button>
        </div></div>
      {availability.loading && from < monthEnd && <p role="status">Đang tải lịch…</p>}
      {availability.error && <ErrorBox message={availability.error} retry={availability.reload} />}
      {from >= monthEnd && <p>Tháng đã qua. Bạn có thể xem công suất theo ngày trong trang Tổng quan.</p>}
      {view === "calendar" ? <div className="inventory-scroll"><div className="inventory-grid">
        {weekdays.map(day => <strong className="inventory-weekday" key={day}>{day}</strong>)}
        {Array.from({ length: startOffset }, (_, index) => <span key={"blank-" + index} />)}
        {dates.map(date => {
          const item = data.get(date);
          const active = selected.includes(date);
          return <button type="button" key={date} className="inventory-day" aria-label={displayDate(date)} aria-pressed={active}
            disabled={date < today || locked} onClick={() => toggleDate(date)}>
            <strong>{Number(date.slice(-2))}</strong>
            <span>{date < today ? "Đã qua" : availability.loading || availability.error ? "—" : item ? item.totalRooms === 0 ? "Đóng bán" : `${item.roomsAvailable}/${item.totalRooms} còn` : "Chưa mở"}</span>
            {item && <small>{item.priceOverride === null ? "Giá theo gói" : money(item.priceOverride)}</small>}
          </button>;
        })}
      </div></div> : view === "matrix" ? <div className="cal-matrix-container">
        <table className="cal-matrix-table">
          <thead><tr><th className="cal-matrix-sticky-col" scope="col">Loại phòng đã chọn</th>{dates.map(date =>
            <th key={date} scope="col"><label><input type="checkbox" disabled={date < today || locked}
              checked={selected.includes(date)} onChange={() => toggleDate(date)} /> {displayDate(date)}</label></th>)}</tr></thead>
          <tbody>{[
            { label: "Còn bán", value: (item: Availability) => item.roomsAvailable },
            { label: "Đã giữ/đặt", value: (item: Availability) => item.reservedRooms },
            { label: "Sức chứa", value: (item: Availability) => item.totalRooms },
            { label: "Giá ghi đè", value: (item: Availability) => item.priceOverride === null ? "Giá theo gói" : money(item.priceOverride) },
          ].map(row => <tr key={row.label}><th className="cal-matrix-sticky-col" scope="row">{row.label}</th>
            {dates.map(date => {
              const item = data.get(date);
              return <td key={date}>{item ? row.value(item) : "—"}</td>;
            })}
          </tr>)}</tbody>
        </table>
      </div> : <div className="performance-table inventory-list"><table>
        <thead><tr><th>Ngày</th><th>Còn bán</th><th>Giữ/đặt</th><th>Sức chứa</th><th>Giá ghi đè</th></tr></thead>
        <tbody>{dates.filter(date => date >= today).map(date => {
          const item = data.get(date);
          return <tr key={date}>
            <td><label><input type="checkbox" disabled={locked} checked={selected.includes(date)} onChange={() => toggleDate(date)} />{displayDate(date)}</label></td>
            <td>{item?.roomsAvailable ?? "—"}</td><td>{item?.reservedRooms ?? "—"}</td>
            <td>{item?.totalRooms ?? "—"}</td><td>{item?.priceOverride == null ? "—" : money(item.priceOverride)}</td>
          </tr>;
        })}</tbody>
      </table></div>}
    </section>
    <section className="performance-card inventory-edit-panel">
      <h2>Cập nhật {selected.length || ""} ngày</h2>
      <p>Giá theo ngày là giá ghi đè cho loại phòng. Đặt sức chứa bằng 0 để đóng bán ngày chưa có phòng được giữ hoặc đặt.</p>
      {message && <p role="status">{message}</p>}
      {error && <ErrorBox message={error} retry={stale ? () => { availability.reload(); setStale(false); setError(""); } : undefined} />}
      <form className="inventory-editor" onSubmit={save}>
        <label>Sức chứa mỗi ngày<input type="number" min="0" step="1" required={missing} placeholder={missing ? "Bắt buộc khi mở ngày mới" : "Để trống để giữ nguyên"} value={capacity} onChange={event => setCapacity(event.target.value)} /></label>
        <label>Điều chỉnh giá<select value={priceMode} onChange={event => setPriceMode(event.target.value)}><option value="keep">Giữ giá từng ngày</option><option value="base">Bỏ giá ghi đè</option><option value="set">Đặt giá ghi đè</option></select></label>
        {priceMode === "set" && <label>Giá mỗi đêm (VND)<input type="number" min="0" step="1" required value={price} onChange={event => setPrice(event.target.value)} /></label>}
        <button className="blue-button" type="submit" disabled={!selected.length || stale || saving || availability.loading || !!availability.error || (capacity === "" && priceMode === "keep")}>{!saving && <Icon name="check" size={16} />}{saving ? "Đang lưu…" : "Lưu thay đổi"}</button>
        <button className="outline-button" type="button" disabled={!selected.length || saving} onClick={() => setSelected([])}>Bỏ chọn</button>
      </form>
    </section>
  </div>;
}
