"use client";
import type { InventoryStock as Stock } from "../../types/shared/catalog";
import { useState } from "react";
import { useSearchParams } from "next/navigation";
import { PropertySelect, RoomSelect } from "./partner-selection";
import { useApiData, ErrorBox } from "./app-ui";
import { dateInVietnam } from "./search-form";
import { useApiClient } from "./auth-provider";
import { PortalApiError as ApiError } from "../../lib/shared/session-client";
import { Icon } from "./icon";
import { displayDate } from "./trip-ui";

type Draft = { totalRooms: string; priceOverride: string };

const weekdayNames = [
  "Chủ Nhật",
  "Thứ Hai",
  "Thứ Ba",
  "Thứ Tư",
  "Thứ Năm",
  "Thứ Sáu",
  "Thứ Bảy",
];

export function Inventory() {
  const query = useSearchParams();
  const [property, setProperty] = useState(query.get("propertyId") || ""),
    [room, setRoom] = useState(query.get("roomTypeId") || "");

  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">QUẢN LÝ CÔNG SUẤT VÀ GIÁ (ARI)</span>
        <h1>Lịch tồn kho</h1>
        <p>
          Cập nhật tổng số phòng và mức giá theo từng đêm lưu trú. Tự động bảo vệ các đêm đang giữ phòng.
        </p>
      </div>

      <div className="surface-card selector-grid" style={{ marginBottom: 20 }}>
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
        <div className="surface-card" style={{ padding: 36, textAlign: "center" }}>
          <Icon name="bed" size={36} />
          <h2 style={{ fontSize: 17, margin: "12px 0 6px" }}>Chọn chỗ nghỉ và loại phòng</h2>
          <p style={{ color: "#64748b", fontSize: 13 }}>
            Lịch mở bán phòng và công cụ điều chỉnh giá sẽ hiển thị ngay khi bạn chọn loại phòng.
          </p>
        </div>
      )}
    </>
  );
}

function InventoryGrid({ room }: { room: string }) {
  const { api } = useApiClient();
  const [from, setFrom] = useState(dateInVietnam()),
    [days, setDays] = useState(14),
    [drafts, setDrafts] = useState<Record<string, Draft>>({}),
    [error, setError] = useState(""),
    [message, setMessage] = useState(""),
    [busy, setBusy] = useState(false),
    [conflict, setConflict] = useState(false);

  // Quick batch fill state
  const [quickRooms, setQuickRooms] = useState("");
  const [quickPrice, setQuickPrice] = useState("");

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

  function applyQuickFill() {
    if (!quickRooms && !quickPrice) return;
    const nextDrafts = { ...drafts };
    dates.forEach((day) => {
      const current = nextDrafts[day] || initial(day);
      nextDrafts[day] = {
        totalRooms: quickRooms !== "" ? quickRooms : current.totalRooms,
        priceOverride: quickPrice !== "" ? quickPrice : current.priceOverride,
      };
    });
    setDrafts(nextDrafts);
    setMessage(`Đã điền nhanh cho toàn bộ ${dates.length} ngày. Hãy bấm "Lưu ngày đã chỉnh" để lưu.`);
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
    <section className="surface-card ari-matrix-card">
      {/* Calendar Toolbar */}
      <div className="ari-toolbar">
        <div className="ari-controls">
          <label>
            Từ ngày:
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
            Khoảng thời gian:
            <select
              value={days}
              onChange={(e) => {
                setDays(Number(e.target.value));
                setDrafts({});
                setConflict(false);
              }}
            >
              <option value={7}>7 ngày tới</option>
              <option value={14}>14 ngày tới</option>
              <option value={30}>30 ngày tới</option>
              <option value={90}>90 ngày tới</option>
            </select>
          </label>
        </div>

        <button
          type="button"
          className="outline-button"
          disabled={busy}
          onClick={() => {
            setDrafts({});
            setConflict(false);
            setError("");
            reload();
          }}
        >
          <Icon name="refresh" size={15} /> Tải lại &amp; bỏ thay đổi cũ
        </button>
      </div>

      {/* Quick Fill Tool Bar */}
      <div className="ari-quick-fill">
        <span>⚡ Áp dụng nhanh cho {days} ngày:</span>
        <input
          type="number"
          min="0"
          placeholder="Tổng phòng..."
          value={quickRooms}
          onChange={(e) => setQuickRooms(e.target.value)}
        />
        <input
          type="number"
          min="0"
          placeholder="Giá thay thế (VND)..."
          value={quickPrice}
          onChange={(e) => setQuickPrice(e.target.value)}
        />
        <button
          type="button"
          className="outline-button"
          onClick={applyQuickFill}
          style={{ fontSize: 12, minHeight: 32, padding: "4px 12px" }}
        >
          Điền nhanh vào lịch
        </button>
      </div>

      {(error || loadError) && <ErrorBox message={error || loadError} />}
      {message && (
        <p role="status" className="success-box">
          {message}
        </p>
      )}
      {loading && <p>Đang tải lịch…</p>}

      {data && !loading && (
        <form onSubmit={save}>
          <div className="table-scroll inventory-table">
            <table className="partner-table">
              <thead>
                <tr>
                  <th>Ngày lưu trú</th>
                  <th>Tổng phòng bán</th>
                  <th>Phòng đang giữ</th>
                  <th>Trạng thái tồn</th>
                  <th>Giá thay thế (VND)</th>
                  <th>Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {dates.map((day) => {
                  const stock = rows.get(day);
                  const draft = drafts[day] || initial(day);
                  const dObj = new Date(day);
                  const dayOfWeek = dObj.getDay();
                  const isWeekend = dayOfWeek === 0 || dayOfWeek === 6;

                  return (
                    <tr
                      key={day}
                      className={`${drafts[day] ? "edited-row" : ""} ${isWeekend ? "weekend-row" : ""}`}
                      style={isWeekend ? { backgroundColor: "#fefcf9" } : {}}
                    >
                      <td>
                        <strong>{displayDate(day)}</strong>
                        <small style={{ display: "block", color: isWeekend ? "#d97706" : "#64748b" }}>
                          {weekdayNames[dayOfWeek]}
                          {isWeekend && " · Cuối tuần"}
                          {!stock && " · Chưa có lịch"}
                        </small>
                      </td>
                      <td>
                        <input
                          aria-label={`Tổng phòng ${day}`}
                          type="number"
                          min={stock?.reservedRooms || 0}
                          step="1"
                          required
                          value={draft.totalRooms}
                          onChange={(e) => change(day, "totalRooms", e.target.value)}
                          disabled={busy}
                          style={{ width: 85 }}
                        />
                      </td>
                      <td>
                        <span style={{ fontWeight: 600 }}>{stock?.reservedRooms ?? 0}</span>
                      </td>
                      <td>
                        {stock && stock.roomsAvailable > 0 ? (
                          <span className="status-pill status-active">
                            Còn {stock.roomsAvailable} phòng
                          </span>
                        ) : stock && stock.roomsAvailable === 0 ? (
                          <span className="status-pill status-cancelled">Hết phòng</span>
                        ) : (
                          <span className="status-pill status-completed">Chưa mở bán</span>
                        )}
                      </td>
                      <td>
                        <input
                          aria-label={`Giá thay thế ${day}`}
                          type="number"
                          min="0"
                          step="1"
                          placeholder="Dùng giá cơ bản"
                          value={draft.priceOverride}
                          onChange={(e) => change(day, "priceOverride", e.target.value)}
                          disabled={busy}
                          style={{ width: 140 }}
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
                            Hoàn tác
                          </button>
                        ) : (
                          <span style={{ color: "#94a3b8" }}>—</span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          <div className="form-actions" style={{ marginTop: 20 }}>
            <button
              className="blue-button"
              disabled={busy || conflict || !Object.keys(drafts).length}
            >
              {busy
                ? "Đang lưu…"
                : `Lưu ${Object.keys(drafts).length} ngày đã chỉnh`}
            </button>
            <p className="muted-note">
              Lưu cả nhóm thành công hoặc không lưu ngày nào. Xung đột phiên làm việc yêu cầu tải lại, không tự ghi đè.
            </p>
          </div>
        </form>
      )}
    </section>
  );
}
