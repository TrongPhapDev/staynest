"use client";

import Link from "next/link";
import { useCallback, useEffect, useMemo, useState } from "react";
import { useSearchParams } from "next/navigation";
import { useApiClient } from "../../../components/shared/auth-provider";
import { Icon } from "../../../components/shared/icon";
import { usePartnerWorkspace } from "../../../components/partner/partner-shell";
import {
  Badge,
  Card,
  EmptyState,
  Field,
  LoadingState,
  NoticeBanner,
  formatVnd,
  formatVndNumber,
} from "../../../components/partner/ui";
import {
  BulkUpdateModal,
  DOW,
  parseDigits,
  toIso,
  type AvailabilityDay,
  type InventoryRoomType as RoomType,
} from "../../../components/partner/inventory-bulk-modal";
import { catalogLabel } from "../../../lib/shared/catalog-label";
import type { Page } from "../../../types/shared/booking";

type RatePlan = {
  id: number;
  roomTypeId: number;
  name: string;
  isRefundable: boolean;
  priceModifierPercent: number;
  referenceNightlyPrice: number;
  status: string;
};

export default function PartnerInventoryPage() {
  const { api } = useApiClient();
  const { propertyId, toast } = usePartnerWorkspace();
  const searchParams = useSearchParams();

  const today = useMemo(() => new Date(), []);
  const [month, setMonth] = useState(() => new Date(today.getFullYear(), today.getMonth(), 1));
  const [selectedDay, setSelectedDay] = useState(() => today.getDate());
  const [view, setView] = useState<"cal" | "list">("cal");

  const [rooms, setRooms] = useState<RoomType[]>([]);
  const [roomsLoading, setRoomsLoading] = useState(true);
  const [roomsError, setRoomsError] = useState("");
  const [selectedRoomId, setSelectedRoomId] = useState<number | null>(null);
  const [expandedRooms, setExpandedRooms] = useState<Record<number, boolean>>({});

  const [ratePlans, setRatePlans] = useState<RatePlan[]>([]);
  const [availabilityMap, setAvailabilityMap] = useState<Record<string, AvailabilityDay>>({});
  const [availLoading, setAvailLoading] = useState(false);
  const [availError, setAvailError] = useState("");

  // Right inspector draft
  const [isOpen, setIsOpen] = useState(true);
  const [totalRoomsInput, setTotalRoomsInput] = useState("4");
  const [priceOverrideInput, setPriceOverrideInput] = useState("");
  const [savingDay, setSavingDay] = useState(false);
  const [bulkOpen, setBulkOpen] = useState(false);

  const year = month.getFullYear();
  const monthIdx = month.getMonth();
  const daysInMonth = new Date(year, monthIdx + 1, 0).getDate();
  const firstWeekday = (new Date(year, monthIdx, 1).getDay() + 6) % 7;
  const monthLabel = month.toLocaleString("en-US", { month: "long", year: "numeric" });
  const shortMonth = month.toLocaleString("en-US", { month: "short" });

  // Load room types for property
  useEffect(() => {
    if (!propertyId) {
      setRoomsLoading(false);
      return;
    }
    let active = true;
    setRoomsLoading(true);
    setRoomsError("");
    api<Page<RoomType>>(`partner/room-types/mine?propertyId=${encodeURIComponent(propertyId)}&page=0&size=50`)
      .then((res) => {
        if (!active) return;
        const list = res.content || [];
        setRooms(list);
        const paramRoom = Number(searchParams.get("roomTypeId"));
        const initial =
          list.find((r) => r.id === paramRoom)?.id ?? list[0]?.id ?? null;
        setSelectedRoomId(initial);
        if (initial != null) setExpandedRooms({ [initial]: true });
      })
      .catch((cause: unknown) => {
        if (active) setRoomsError(cause instanceof Error ? cause.message : "Chưa tải được danh sách hạng phòng.");
      })
      .finally(() => {
        if (active) setRoomsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [api, propertyId, searchParams]);

  const currentRoom = useMemo(
    () => rooms.find((r) => r.id === selectedRoomId) ?? rooms[0] ?? null,
    [rooms, selectedRoomId]
  );

  // Load availability + rate plans for selected room & month
  const loadMonthAvailability = useCallback(() => {
    if (!selectedRoomId) return;
    const todayIso = toIso(new Date());
    const monthStart = toIso(new Date(year, monthIdx, 1));
    const nextMonthStart = toIso(new Date(year, monthIdx + 1, 1));
    const from = monthStart < todayIso ? todayIso : monthStart;

    setAvailLoading(true);
    setAvailError("");

    const availPromise =
      from < nextMonthStart
        ? api<AvailabilityDay[]>(
          `partner/availability/mine?roomTypeId=${selectedRoomId}&from=${from}&to=${nextMonthStart}`
        )
        : Promise.resolve<AvailabilityDay[]>([]);

    Promise.all([
      availPromise,
      api<Page<RatePlan>>(`partner/rate-plans/mine?roomTypeId=${selectedRoomId}&page=0&size=20`),
    ])
      .then(([availList, plansPage]) => {
        const map: Record<string, AvailabilityDay> = {};
        for (const row of availList || []) {
          map[row.stayDate] = row;
        }
        setAvailabilityMap(map);
        setRatePlans(plansPage.content || []);
      })
      .catch((cause: unknown) => {
        setAvailError(cause instanceof Error ? cause.message : "Chưa tải được lịch tồn phòng.");
      })
      .finally(() => setAvailLoading(false));
  }, [api, selectedRoomId, year, monthIdx]);

  useEffect(() => {
    loadMonthAvailability();
  }, [loadMonthAvailability]);

  const clampedDay = Math.min(selectedDay, daysInMonth);
  const selectedIso = toIso(new Date(year, monthIdx, clampedDay));
  const selectedCell = availabilityMap[selectedIso] ?? null;

  // Sync inspector inputs when selected day or room changes
  useEffect(() => {
    if (!currentRoom) return;
    if (selectedCell) {
      setIsOpen(selectedCell.totalRooms > 0);
      setTotalRoomsInput(String(selectedCell.totalRooms > 0 ? selectedCell.totalRooms : 4));
      setPriceOverrideInput(
        selectedCell.priceOverride != null
          ? formatVndNumber(selectedCell.priceOverride)
          : formatVndNumber(currentRoom.basePrice)
      );
    } else {
      setIsOpen(false);
      setTotalRoomsInput("4");
      setPriceOverrideInput(formatVndNumber(currentRoom.basePrice));
    }
  }, [selectedCell, currentRoom, selectedIso]);

  // Month aggregates for sidebar
  const monthStats = useMemo(() => {
    let booked = 0;
    let available = 0;
    for (let d = 1; d <= daysInMonth; d++) {
      const rec = availabilityMap[toIso(new Date(year, monthIdx, d))];
      if (rec) {
        booked += Number(rec.reservedRooms || 0);
        available += Number(rec.roomsAvailable || 0);
      }
    }
    return { booked, available };
  }, [availabilityMap, daysInMonth, year, monthIdx]);

  async function saveSingleDay() {
    if (!currentRoom) return;
    const totalRooms = isOpen ? Math.max(1, parseDigits(totalRoomsInput)) : 0;
    const priceVal = parseDigits(priceOverrideInput);
    if (isOpen && priceVal < 0) {
      toast("Giá bán chưa hợp lệ.");
      return;
    }
    const priceOverride =
      priceVal > 0 && priceVal !== Number(currentRoom.basePrice) ? priceVal : null;

    setSavingDay(true);
    try {
      await api("partner/availability", {
        method: "POST",
        body: JSON.stringify({
          roomTypeId: currentRoom.id,
          stayDate: selectedIso,
          totalRooms,
          priceOverride,
          expectedVersion: selectedCell ? selectedCell.version : null,
        }),
      });
      toast(`Đã lưu ngày ${clampedDay} ${shortMonth} ${year}`);
      loadMonthAvailability();
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Chưa lưu được thay đổi.");
    } finally {
      setSavingDay(false);
    }
  }

  if (!propertyId) {
    return (
      <EmptyState
        icon="calendar"
        title="Chưa có cơ sở lưu trú"
        description="Vui lòng tạo hoặc chọn cơ sở lưu trú trước khi quản lý lịch giá và tồn phòng."
        action={
          <Link href="/partner/properties" className="snp-btn snp-btn-primary">
            Quản lý chỗ nghỉ
          </Link>
        }
      />
    );
  }

  if (roomsLoading) return <LoadingState message="Đang tải hạng phòng và lịch bán…" />;
  if (roomsError) return <NoticeBanner tone="error">{roomsError}</NoticeBanner>;

  if (!rooms.length || !currentRoom) {
    return (
      <EmptyState
        icon="bed"
        title="Chưa có hạng phòng nào"
        description="Cơ sở này chưa có hạng phòng. Hãy tạo ít nhất một hạng phòng để mở lịch giá và phòng trống."
        action={
          <Link href={`/partner/properties?propertyId=${encodeURIComponent(propertyId)}`} className="snp-btn snp-btn-primary">
            Thiết lập hạng phòng
          </Link>
        }
      />
    );
  }

  return (
    <Card flush>
      {/* Top Bar (Matches Artifact Calendar Header) */}
      <div className="snp-cal-head">
        <div className="snp-cal-head-group">
          <h1 style={{ margin: 0, fontSize: 26, fontWeight: 700 }}>Calendar</h1>
          <button
            type="button"
            className="snp-btn snp-btn-outline snp-btn-sm"
            onClick={() => {
              setMonth(new Date(today.getFullYear(), today.getMonth(), 1));
              setSelectedDay(today.getDate());
            }}
          >
            Today
          </button>
        </div>

        <div className="snp-cal-head-group">
          <button
            type="button"
            className="snp-btn snp-btn-outline"
            onClick={() => setBulkOpen(true)}
          >
            <Icon name="calendar" size={15} /> Bulk update
          </button>

          <select
            aria-label="Chọn hạng phòng"
            className="snp-pill-select snp-pill-select--white"
            value={currentRoom.id}
            onChange={(e) => {
              const id = Number(e.target.value);
              setSelectedRoomId(id);
              setExpandedRooms((prev) => ({ ...prev, [id]: true }));
            }}
          >
            {rooms.map((r) => (
              <option key={r.id} value={r.id}>
                {catalogLabel(r.name)}
              </option>
            ))}
          </select>

          <div className="snp-view-switch" role="group" aria-label="Chế độ xem lịch">
            <button
              type="button"
              className={view === "list" ? "is-active" : ""}
              aria-label="Dạng danh sách"
              onClick={() => setView("list")}
            >
              <Icon name="menu" size={16} />
            </button>
            <button
              type="button"
              className={view === "cal" ? "is-active" : ""}
              aria-label="Dạng lịch"
              onClick={() => setView("cal")}
            >
              <Icon name="calendar" size={16} />
            </button>
          </div>
        </div>
      </div>

      {availError && (
        <div style={{ padding: "0 20px 14px" }}>
          <NoticeBanner tone="error">{availError}</NoticeBanner>
        </div>
      )}

      {/* 3-Column Calendar Layout (Matches Artifact) */}
      <div className="snp-cal-layout">
        {/* Left Sidebar: Room Types & Rate Plans */}
        <aside className="snp-cal-sidebar">
          <div style={{ padding: "14px 14px 10px" }}>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", fontSize: 13 }}>
              <span>Stay dates</span>
              <span style={{ border: "1px solid #cbd5e1", borderRadius: 6, padding: "3px 8px", fontSize: 12 }}>
                1 {shortMonth} – {daysInMonth} {shortMonth} {year}
              </span>
            </div>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginTop: 14, fontSize: 13 }}>
              <span>Room occupancy</span>
              <Link href={`/partner/properties?propertyId=${encodeURIComponent(propertyId)}`} className="snp-link" style={{ fontSize: 12.5 }}>
                Quản lý phòng
              </Link>
            </div>
          </div>

          {rooms.map((r) => {
            const expanded = !!expandedRooms[r.id];
            const isSelected = r.id === currentRoom.id;
            return (
              <div key={r.id}>
                <button
                  type="button"
                  className="snp-cal-room-btn"
                  aria-expanded={expanded}
                  onClick={() => {
                    setExpandedRooms((prev) => ({ ...prev, [r.id]: !expanded }));
                    setSelectedRoomId(r.id);
                  }}
                >
                  <Icon name="bed" size={15} />
                  <span style={{ flex: 1, minWidth: 0 }}>
                    <strong>{catalogLabel(r.name)}</strong>{" "}
                    <span style={{ color: "#64748b", fontSize: 12 }}>({r.id})</span>
                  </span>
                </button>
                {expanded && isSelected && (
                  <>
                    <div className="snp-cal-stat-row">
                      <span>Net room nights booked</span>
                      <strong>{monthStats.booked}</strong>
                    </div>
                    <div className="snp-cal-stat-row">
                      <span>Remaining nights available</span>
                      <strong>{monthStats.available}</strong>
                    </div>
                    <div className="snp-cal-stat-row">
                      <span>Base rate (×{r.maxAdults} khách)</span>
                      <strong>{formatVndNumber(r.basePrice)}</strong>
                    </div>
                    {ratePlans.map((rp) => (
                      <div key={rp.id} className="snp-cal-stat-row snp-cal-stat-row--sub">
                        <span style={{ overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                          {catalogLabel(rp.name)}
                        </span>
                        <strong>{formatVndNumber(rp.referenceNightlyPrice)}</strong>
                      </div>
                    ))}
                  </>
                )}
              </div>
            );
          })}
        </aside>

        {/* Center: Month Grid or List View */}
        <div className="snp-cal-center">
          <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginBottom: 12 }}>
            <button
              type="button"
              aria-label="Tháng trước"
              className="snp-btn snp-btn-subtle snp-btn-sm"
              onClick={() => {
                setMonth(new Date(year, monthIdx - 1, 1));
                setSelectedDay(1);
              }}
            >
              ‹
            </button>
            <strong style={{ fontSize: 15.5 }}>{monthLabel}</strong>
            <button
              type="button"
              aria-label="Tháng sau"
              className="snp-btn snp-btn-subtle snp-btn-sm"
              onClick={() => {
                setMonth(new Date(year, monthIdx + 1, 1));
                setSelectedDay(1);
              }}
            >
              ›
            </button>
          </div>

          {availLoading ? (
            <div className="snp-skeleton" style={{ height: 390 }} />
          ) : view === "cal" ? (
            <div className="snp-cal-grid">
              {DOW.map((d) => (
                <div key={d} className="snp-cal-dow">
                  {d}
                </div>
              ))}
              {Array.from({ length: firstWeekday }, (_, i) => (
                <div key={`empty-${i}`} className="snp-cal-empty" />
              ))}
              {Array.from({ length: daysInMonth }, (_, i) => {
                const dayNum = i + 1;
                const dateIso = toIso(new Date(year, monthIdx, dayNum));
                const rec = availabilityMap[dateIso];
                const closed = !rec || rec.totalRooms === 0;
                const effectivePrice = rec?.priceOverride ?? currentRoom.basePrice;
                const isEdited = rec?.priceOverride != null;
                return (
                  <button
                    key={dateIso}
                    type="button"
                    onClick={() => setSelectedDay(dayNum)}
                    className={`snp-cal-cell${closed ? " snp-cal-cell--closed" : ""}${dayNum === clampedDay ? " snp-cal-cell--selected" : ""}`}
                  >
                    <span className="snp-cal-day-num">{dayNum}</span>
                    <span>
                      {closed ? (
                        "Closed"
                      ) : (
                        <>
                          {rec.roomsAvailable} left
                          <br />
                          <strong style={{ color: isEdited ? "#1d4f9e" : "#0f172a" }}>
                            {formatVndNumber(effectivePrice)}
                          </strong>
                        </>
                      )}
                    </span>
                  </button>
                );
              })}
            </div>
          ) : (
            <div className="snp-table-wrap" style={{ maxHeight: 480, overflowY: "auto" }}>
              <table className="snp-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Status</th>
                    <th>Rooms left / Total</th>
                    <th>Rate (VND)</th>
                  </tr>
                </thead>
                <tbody>
                  {Array.from({ length: daysInMonth }, (_, i) => {
                    const dayNum = i + 1;
                    const dateIso = toIso(new Date(year, monthIdx, dayNum));
                    const rec = availabilityMap[dateIso];
                    const closed = !rec || rec.totalRooms === 0;
                    const effectivePrice = rec?.priceOverride ?? currentRoom.basePrice;
                    return (
                      <tr
                        key={dateIso}
                        className="snp-row-click"
                        style={{ background: dayNum === clampedDay ? "#e8f0fb" : undefined }}
                        onClick={() => setSelectedDay(dayNum)}
                      >
                        <td>{dayNum} {shortMonth} {year}</td>
                        <td>
                          <Badge tone={closed ? "n" : "g"}>{closed ? "Closed" : "Open"}</Badge>
                        </td>
                        <td>{closed ? "—" : `${rec.roomsAvailable} / ${rec.totalRooms}`}</td>
                        <td><strong>{formatVnd(effectivePrice)}</strong></td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}

          <p style={{ marginTop: 10, fontSize: 12, color: "#64748b" }}>
            Giá hiển thị theo VND/đêm của hạng phòng <strong>{catalogLabel(currentRoom.name)}</strong>. Ngày chưa thiết lập tồn phòng hoặc có tổng phòng = 0 sẽ hiển thị <em>Closed</em>.
          </p>
        </div>

        {/* Right Column: Selected Date Inspector */}
        <aside className="snp-cal-inspector">
          <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: 8 }}>
            <div>
              <p style={{ margin: 0, fontSize: 12, color: "#64748b" }}>Selected Date</p>
              <p style={{ margin: "2px 0 0", fontWeight: 700, color: "#0f172a" }}>
                {clampedDay} {shortMonth} {year} • {catalogLabel(currentRoom.name)}
              </p>
            </div>
            <Badge tone={isOpen ? "g" : "n"}>{isOpen ? "Open" : "Closed"}</Badge>
          </div>

          <div style={{ marginTop: 18 }}>
            <p style={{ margin: "0 0 8px", fontWeight: 600 }}>Room Availability Status</p>
            <div style={{ display: "flex", gap: 18 }}>
              <label style={{ display: "inline-flex", alignItems: "center", gap: 6, cursor: "pointer" }}>
                <input
                  type="radio"
                  name="av-status"
                  checked={isOpen}
                  onChange={() => setIsOpen(true)}
                />
                Open
              </label>
              <label style={{ display: "inline-flex", alignItems: "center", gap: 6, cursor: "pointer" }}>
                <input
                  type="radio"
                  name="av-status"
                  checked={!isOpen}
                  onChange={() => setIsOpen(false)}
                />
                Closed
              </label>
            </div>
          </div>

          {isOpen && (
            <>
              <div style={{ marginTop: 16 }}>
                <Field label="Total rooms to sell">
                  <input
                    className="snp-input"
                    type="number"
                    min={selectedCell?.reservedRooms ?? 1}
                    max={500}
                    value={totalRoomsInput}
                    onChange={(e) => setTotalRoomsInput(e.target.value)}
                  />
                </Field>
                {selectedCell && selectedCell.reservedRooms > 0 && (
                  <p style={{ margin: "4px 0 0", fontSize: 12, color: "#64748b" }}>
                    Đã có {selectedCell.reservedRooms} phòng được khách đặt cho ngày này.
                  </p>
                )}
              </div>

              <div style={{ marginTop: 16 }}>
                <Field label="Sell inclusive rate (VND / night)">
                  <div style={{ display: "flex", alignItems: "center", gap: 8, marginTop: 5 }}>
                    <input
                      className="snp-input"
                      style={{ marginTop: 0 }}
                      inputMode="numeric"
                      value={priceOverrideInput}
                      onChange={(e) => setPriceOverrideInput(e.target.value)}
                    />
                    <span style={{ color: "#64748b", fontSize: 13 }}>VND</span>
                  </div>
                </Field>
              </div>
            </>
          )}

          {ratePlans.length > 0 && (
            <div style={{ marginTop: 18, paddingTop: 14, borderTop: "1px solid #e2e8f0" }}>
              <p style={{ margin: "0 0 6px", fontWeight: 600, fontSize: 13 }}>
                Gói giá áp dụng ({ratePlans.length})
              </p>
              {ratePlans.map((rp) => {
                const eff = parseDigits(priceOverrideInput) || Number(currentRoom.basePrice);
                const planPrice = Math.round(eff * (1 + Number(rp.priceModifierPercent || 0) / 100));
                return (
                  <p key={rp.id} style={{ margin: "4px 0", fontSize: 12.5, color: "#475569" }}>
                    {catalogLabel(rp.name)}: <strong>{formatVnd(planPrice)}</strong>
                  </p>
                );
              })}
            </div>
          )}

          <button
            type="button"
            disabled={savingDay}
            onClick={() => void saveSingleDay()}
            className="snp-btn snp-btn-primary"
            style={{ width: "100%", marginTop: 20 }}
          >
            {savingDay ? "Đang lưu…" : "Save changes"}
          </button>
        </aside>
      </div>

      {bulkOpen && (
        <BulkUpdateModal
          room={currentRoom}
          availabilityMap={availabilityMap}
          onClose={() => setBulkOpen(false)}
          onSaved={() => {
            setBulkOpen(false);
            loadMonthAvailability();
          }}
        />
      )}
    </Card>
  );
}
