"use client";

import { useState } from "react";
import { useApiClient } from "../shared/auth-provider";
import { usePartnerWorkspace } from "./partner-shell";
import { Field, Modal } from "./ui";
import { catalogLabel } from "../../lib/shared/catalog-label";

export type InventoryRoomType = {
  id: number;
  propertyId: number;
  name: string;
  description: string | null;
  maxAdults: number;
  maxChildren: number;
  basePrice: number;
  status: string;
};

export type AvailabilityDay = {
  id: number;
  roomTypeId: number;
  stayDate: string;
  totalRooms: number;
  roomsAvailable: number;
  reservedRooms: number;
  priceOverride: number | null;
  version: number;
};

export const DOW = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

export function toIso(d: Date): string {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

export function parseDigits(v: string): number {
  const clean = v.replace(/[^\d]/g, "");
  return clean ? Number(clean) : 0;
}

export function BulkUpdateModal({
  room,
  availabilityMap,
  onClose,
  onSaved,
}: {
  room: InventoryRoomType;
  availabilityMap: Record<string, AvailabilityDay>;
  onClose: () => void;
  onSaved: () => void;
}) {
  const { api } = useApiClient();
  const { toast } = usePartnerWorkspace();

  const todayIso = toIso(new Date());
  const next14Iso = toIso(new Date(Date.now() + 14 * 86400000));

  const [from, setFrom] = useState(todayIso);
  const [to, setTo] = useState(next14Iso);
  const [weekdays, setWeekdays] = useState<number[]>([0, 1, 2, 3, 4, 5, 6]);
  const [totalRooms, setTotalRooms] = useState("6");
  const [priceOverride, setPriceOverride] = useState(String(room.basePrice));
  const [closeSale, setCloseSale] = useState(false);
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");

  function toggleDay(idx: number) {
    setWeekdays((prev) =>
      prev.includes(idx) ? prev.filter((x) => x !== idx) : [...prev, idx]
    );
  }

  async function applyBulk() {
    if (!from || !to || from > to) {
      setErr("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
      return;
    }
    if (!weekdays.length) {
      setErr("Vui lòng chọn ít nhất một thứ trong tuần.");
      return;
    }
    const items: {
      stayDate: string;
      totalRooms: number;
      priceOverride: number | null;
      expectedVersion: number | null;
    }[] = [];

    const startMs = Date.parse(`${from}T00:00:00Z`);
    const endMs = Date.parse(`${to}T00:00:00Z`);
    const parsedRooms = closeSale ? 0 : Math.max(1, parseDigits(totalRooms));
    const parsedPrice = parseDigits(priceOverride);

    for (let ms = startMs; ms <= endMs; ms += 86400000) {
      const dt = new Date(ms);
      const wd = (dt.getUTCDay() + 6) % 7;
      if (!weekdays.includes(wd)) continue;
      const isoDate = dt.toISOString().slice(0, 10);
      const existing = availabilityMap[isoDate];
      items.push({
        stayDate: isoDate,
        totalRooms: parsedRooms,
        priceOverride: parsedPrice > 0 && parsedPrice !== Number(room.basePrice) ? parsedPrice : null,
        expectedVersion: existing ? existing.version : null,
      });
      if (items.length >= 90) break;
    }

    if (!items.length) {
      setErr("Không có ngày nào khớp với thứ đã chọn.");
      return;
    }

    setBusy(true);
    setErr("");
    try {
      await api("partner/availability/bulk", {
        method: "PUT",
        body: JSON.stringify({ roomTypeId: room.id, items }),
      });
      toast(`Đã cập nhật hàng loạt ${items.length} ngày cho ${catalogLabel(room.name)}`);
      onSaved();
    } catch (cause: unknown) {
      setErr(cause instanceof Error ? cause.message : "Chưa cập nhật được hàng loạt.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal
      title={`Bulk update · ${catalogLabel(room.name)}`}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="snp-btn snp-btn-subtle" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="button" className="snp-btn snp-btn-primary" onClick={() => void applyBulk()} disabled={busy}>
            {busy ? "Đang lưu…" : "Apply"}
          </button>
        </>
      }
    >
      <div className="snp-form-grid">
        <Field label="From">
          <input type="date" className="snp-input" value={from} onChange={(e) => setFrom(e.target.value)} />
        </Field>
        <Field label="To (tối đa 90 ngày)">
          <input type="date" className="snp-input" value={to} onChange={(e) => setTo(e.target.value)} />
        </Field>
      </div>

      <div style={{ marginTop: 14 }}>
        <p style={{ margin: "0 0 6px", fontSize: 12, fontWeight: 600, color: "#475569" }}>Days of week</p>
        <div style={{ display: "flex", flexWrap: "wrap", gap: "8px 14px", fontSize: 13 }}>
          {DOW.map((d, i) => (
            <label key={d} style={{ display: "inline-flex", alignItems: "center", gap: 5, cursor: "pointer" }}>
              <input type="checkbox" checked={weekdays.includes(i)} onChange={() => toggleDay(i)} />
              {d}
            </label>
          ))}
        </div>
      </div>

      <div style={{ marginTop: 14 }}>
        <label style={{ display: "inline-flex", alignItems: "center", gap: 8, fontSize: 13.5, fontWeight: 600, cursor: "pointer" }}>
          <input type="checkbox" checked={closeSale} onChange={(e) => setCloseSale(e.target.checked)} />
          Đóng bán toàn bộ ngày đã chọn (totalRooms = 0)
        </label>
      </div>

      {!closeSale && (
        <div className="snp-form-grid" style={{ marginTop: 14 }}>
          <Field label="Số phòng mở bán / ngày">
            <input
              type="number"
              min={1}
              max={500}
              className="snp-input"
              value={totalRooms}
              onChange={(e) => setTotalRooms(e.target.value)}
            />
          </Field>
          <Field label="Giá bán mỗi đêm (VND)">
            <input
              inputMode="numeric"
              className="snp-input"
              value={priceOverride}
              onChange={(e) => setPriceOverride(e.target.value)}
            />
          </Field>
        </div>
      )}

      {err && (
        <p role="alert" style={{ marginTop: 12, fontSize: 13, color: "#dc2626" }}>
          {err}
        </p>
      )}
    </Modal>
  );
}
