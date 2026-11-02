"use client";
import type { InventoryStock as Stock } from "../types/catalog";
import { useState } from "react";
import { useSearchParams } from "next/navigation";
import { PropertySelect, RoomSelect } from "./partner-selection";
import { useApiData, ErrorBox } from "./app-ui";
import { dateInVietnam } from "./search-form";
import { api, ApiError } from "../lib/api-client";

type Draft = { totalRooms: string; priceOverride: string };
export function Inventory() {
  const query = useSearchParams();
  const [property, setProperty] = useState(query.get("propertyId") || ""),
    [room, setRoom] = useState(query.get("roomTypeId") || "");
  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">QUẢN LÝ CÔNG SUẤT</span>
        <h1>Lịch tồn kho</h1>
        <p>
          Chỉnh tổng số phòng mỗi ngày. Phòng đã giữ không bị sửa trực tiếp.
        </p>
      </div>
      <div className="surface-card selector-grid">
        <PropertySelect
          value={property}
          onChange={(value) => {
            setProperty(value);
            setRoom("");
          }}
        />
        <RoomSelect
          key={property}
          propertyId={property}
          value={room}
          onChange={setRoom}
        />
      </div>
      {room ? (
        <InventoryGrid key={room} room={room} />
      ) : (
        <p className="empty-card">Chọn chỗ nghỉ và loại phòng để mở lịch.</p>
      )}
    </>
  );
}
function InventoryGrid({ room }: { room: string }) {
  const [from, setFrom] = useState(dateInVietnam()),
    [days, setDays] = useState(14),
    [drafts, setDrafts] = useState<Record<string, Draft>>({}),
    [error, setError] = useState(""),
    [message, setMessage] = useState(""),
    [busy, setBusy] = useState(false),
    [conflict, setConflict] = useState(false);
  const to = new Date(Date.parse(from) + days * 86400000)
    .toISOString()
    .slice(0, 10);
  const {
    data,
    loading,
    error: loadError,
    reload,
  } = useApiData<Stock[]>(
    `availability/mine?${new URLSearchParams({ roomTypeId: room, from, to })}`,
  );
  const rows = new Map((data || []).map((row) => [row.stayDate, row]));
  const dates = Array.from({ length: days }, (_, i) =>
    new Date(Date.parse(from) + i * 86400000).toISOString().slice(0, 10),
  );
  function initial(day: string): Draft {
    const row = rows.get(day);
    return {
      totalRooms: String(row?.totalRooms ?? 0),
      priceOverride:
        row?.priceOverride == null ? "" : String(row.priceOverride),
    };
  }
  function change(day: string, key: keyof Draft, value: string) {
    setDrafts((previous) => ({
      ...previous,
      [day]: { ...(previous[day] || initial(day)), [key]: value },
    }));
    setMessage("");
  }
  async function save(event: React.FormEvent) {
    event.preventDefault();
    if (busy || !Object.keys(drafts).length) return;
    setBusy(true);
    setError("");
    setMessage("");
    const items = Object.entries(drafts).map(([stayDate, draft]) => ({
      stayDate,
      totalRooms: Number(draft.totalRooms),
      priceOverride:
        draft.priceOverride === "" ? null : Number(draft.priceOverride),
      expectedVersion: rows.get(stayDate)?.version ?? null,
    }));
    try {
      await api("availability/bulk", {
        method: "PUT",
        body: JSON.stringify({ roomTypeId: Number(room), items }),
      });
      setDrafts({});
      setConflict(false);
      setMessage(`Đã lưu ${items.length} ngày. Đang tải lại lịch.`);
      reload();
    } catch (cause) {
      if (cause instanceof ApiError && cause.status === 409) setConflict(true);
      setError(
        cause instanceof ApiError && cause.status === 409
          ? "Dữ liệu đã thay đổi hoặc tổng phòng nhỏ hơn số đang giữ. Chưa lưu bất kỳ ngày nào. Tải lại để xem số mới rồi chỉnh lại."
          : cause instanceof Error
            ? cause.message
            : "Chưa lưu được lịch.",
      );
    } finally {
      setBusy(false);
    }
  }
  return (
    <section className="surface-card">
      <div className="table-toolbar">
        <label>
          Từ ngày
          <input
            type="date"
            value={from}
            min={dateInVietnam()}
            onChange={(e) => {
              if (e.target.value) {
                setFrom(e.target.value);
                setDrafts({});
                setConflict(false);
              }
            }}
          />
        </label>
        <label>
          Số ngày
          <select
            value={days}
            onChange={(e) => {
              setDays(Number(e.target.value));
              setDrafts({});
              setConflict(false);
            }}
          >
            <option value={7}>7 ngày</option>
            <option value={14}>14 ngày</option>
            <option value={30}>30 ngày</option>
            <option value={90}>90 ngày</option>
          </select>
        </label>
        <button
          className="outline-button"
          disabled={busy}
          onClick={() => {
            setDrafts({});
            setConflict(false);
            setError("");
            reload();
          }}
        >
          Tải lại & bỏ thay đổi cũ
        </button>
      </div>
      {(error || loadError) && <ErrorBox message={error || loadError} />}{" "}
      {message && (
        <p role="status" className="success-box">
          {message}
        </p>
      )}
      {loading && <p>Đang tải lịch…</p>}
      {data && !loading && (
        <form onSubmit={save}>
          <div className="table-scroll inventory-table">
            <table>
              <thead>
                <tr>
                  <th>Ngày</th>
                  <th>Tổng phòng</th>
                  <th>Đang giữ</th>
                  <th>Còn trống</th>
                  <th>Giá thay thế (VND)</th>
                  <th>Thay đổi</th>
                </tr>
              </thead>
              <tbody>
                {dates.map((day) => {
                  const stock = rows.get(day),
                    draft = drafts[day] || initial(day);
                  return (
                    <tr key={day} className={drafts[day] ? "edited-row" : ""}>
                      <td>
                        {day}
                        <small>{stock ? "" : " · Chưa có lịch"}</small>
                      </td>
                      <td>
                        <input
                          aria-label={`Tổng phòng ${day}`}
                          type="number"
                          min={stock?.reservedRooms || 0}
                          step="1"
                          required
                          value={draft.totalRooms}
                          onChange={(e) =>
                            change(day, "totalRooms", e.target.value)
                          }
                          disabled={busy}
                        />
                      </td>
                      <td>{stock?.reservedRooms ?? 0}</td>
                      <td>{stock?.roomsAvailable ?? "Chưa mở bán"}</td>
                      <td>
                        <input
                          aria-label={`Giá thay thế ${day}`}
                          type="number"
                          min="0"
                          step="1"
                          placeholder="Dùng giá cơ bản"
                          value={draft.priceOverride}
                          onChange={(e) =>
                            change(day, "priceOverride", e.target.value)
                          }
                          disabled={busy}
                        />
                      </td>
                      <td>
                        {drafts[day] ? (
                          <button
                            className="text-link"
                            type="button"
                            disabled={busy}
                            onClick={() =>
                              setDrafts((previous) => {
                                const copy = { ...previous };
                                delete copy[day];
                                return copy;
                              })
                            }
                          >
                            Hoàn tác ngày
                          </button>
                        ) : (
                          "—"
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <div className="form-actions">
            <button
              className="blue-button"
              disabled={busy || conflict || !Object.keys(drafts).length}
            >
              {busy
                ? "Đang lưu…"
                : `Lưu ${Object.keys(drafts).length} ngày đã chỉnh`}
            </button>
            <p className="muted-note">
              Lưu cả nhóm thành công hoặc không lưu ngày nào. Xung đột yêu cầu
              tải lại, không tự ghi đè.
            </p>
          </div>
        </form>
      )}
    </section>
  );
}
