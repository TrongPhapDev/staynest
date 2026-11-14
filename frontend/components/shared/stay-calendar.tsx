"use client";
import { useEffect, useRef, useState } from "react";
import { Icon } from "./icon";

const iso = (date: Date) => date.toISOString().slice(0, 10);
function monthDate(value: string) {
  const date = new Date(`${value}T12:00:00Z`);
  return Number.isNaN(date.getTime()) ? new Date() : date;
}
export function StayCalendar({
  today,
  checkIn,
  checkOut,
  onChange,
  autoOpen = false,
  calendarTriggerKey,
  calendarTitle,
}: {
  today: string;
  checkIn: string;
  checkOut: string;
  onChange: (start: string, end: string) => void;
  autoOpen?: boolean;
  calendarTriggerKey?: number;
  calendarTitle?: string;
}) {
  const [open, setOpen] = useState(autoOpen);
  useEffect(() => {
    if (autoOpen || (calendarTriggerKey !== undefined && calendarTriggerKey > 0)) {
      setOpen(true);
    }
  }, [autoOpen, calendarTriggerKey]);
  const [month, setMonth] = useState(() =>
    iso(
      new Date(
        Date.UTC(
          monthDate(checkIn || today).getUTCFullYear(),
          monthDate(checkIn || today).getUTCMonth(),
          1,
          12,
        ),
      ),
    ),
  );
  const [choosingEnd, setChoosingEnd] = useState(false);
  const [draftStart, setDraftStart] = useState(checkIn);
  const trigger = useRef<HTMLButtonElement>(null);
  const panel = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!open) return;
    const outside = (event: PointerEvent) => {
      if (!panel.current?.contains(event.target as Node)) setOpen(false);
    };
    const escape = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setOpen(false);
        trigger.current?.focus();
      }
    };
    document.addEventListener("pointerdown", outside);
    document.addEventListener("keydown", escape);
    return () => {
      document.removeEventListener("pointerdown", outside);
      document.removeEventListener("keydown", escape);
    };
  }, [open]);
  const current = monthDate(month);
  const horizon = iso(new Date(Date.parse(today) + 365 * 86400000));
  const close = () => {
    setOpen(false);
    trigger.current?.focus();
  };
  const move = (offset: number) =>
    setMonth(
      iso(
        new Date(
          Date.UTC(
            current.getUTCFullYear(),
            current.getUTCMonth() + offset,
            1,
            12,
          ),
        ),
      ),
    );
  const start = choosingEnd ? draftStart : checkIn;
  const end = choosingEnd ? "" : checkOut;
  return (
    <div className="stay-calendar" ref={panel}>
      <button
        type="button"
        className="calendar-trigger"
        ref={trigger}
        aria-expanded={open}
        aria-controls="stay-calendar-panel"
        onClick={() => {
          setOpen((v) => !v);
          setChoosingEnd(false);
        }}
      >
        <Icon name="calendar" size={15} /> Chọn ngày trên lịch
      </button>
      {open && (
        <section
          className="calendar-panel"
          id="stay-calendar-panel"
          aria-label="Lịch chọn kỳ lưu trú"
          onKeyDown={(event) => {
            if (event.key === "Escape") {
              event.preventDefault();
              event.stopPropagation();
              close();
            }
          }}
        >
          <div className="calendar-heading">
            <div>
              <strong>{calendarTitle || "Chọn ngày cho chuyến đi"}</strong>
              <p role="status">
                {choosingEnd
                  ? "Tiếp theo: chọn ngày trả phòng (tối đa 30 đêm)"
                  : "Bắt đầu: chọn ngày nhận phòng"}
              </p>
            </div>
            <button type="button" aria-label="Đóng lịch" onClick={close}>
              ×
            </button>
          </div>
          <div className="calendar-navigation">
            <button
              type="button"
              aria-label="Tháng trước"
              disabled={month.slice(0, 7) <= today.slice(0, 7)}
              onClick={() => move(-1)}
            >
              ←
            </button>
            <span>Ngày lưu trú theo giờ Việt Nam</span>
            <button
              type="button"
              aria-label="Tháng sau"
              disabled={month.slice(0, 7) >= horizon.slice(0, 7)}
              onClick={() => move(1)}
            >
              →
            </button>
          </div>
          <div className="calendar-months">
            {[0, 1].map((offset) => {
              const date = new Date(
                Date.UTC(
                  current.getUTCFullYear(),
                  current.getUTCMonth() + offset,
                  1,
                  12,
                ),
              );
              const lead = (date.getUTCDay() + 6) % 7;
              const count = new Date(
                Date.UTC(date.getUTCFullYear(), date.getUTCMonth() + 1, 0),
              ).getUTCDate();
              return (
                <table key={iso(date)}>
                  <caption>
                    {new Intl.DateTimeFormat("vi-VN", {
                      month: "long",
                      year: "numeric",
                      timeZone: "UTC",
                    }).format(date)}
                  </caption>
                  <thead>
                    <tr>
                      {["T2", "T3", "T4", "T5", "T6", "T7", "CN"].map((day) => (
                        <th scope="col" key={day}>
                          {day}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {Array.from(
                      { length: Math.ceil((lead + count) / 7) },
                      (_, week) => (
                        <tr key={week}>
                          {Array.from({ length: 7 }, (_, day) => {
                            const number = week * 7 + day - lead + 1;
                            if (number < 1 || number > count)
                              return <td key={day} />;
                            const value = iso(
                              new Date(
                                Date.UTC(
                                  date.getUTCFullYear(),
                                  date.getUTCMonth(),
                                  number,
                                  12,
                                ),
                              ),
                            );
                            const unavailable = choosingEnd
                              ? value <= draftStart ||
                                Date.parse(value) - Date.parse(draftStart) >
                                  30 * 86400000
                              : value < today || value > horizon;
                            return (
                              <td
                                key={day}
                                className={
                                  start && end && value > start && value < end
                                    ? "in-range"
                                    : ""
                                }
                              >
                                <button
                                  type="button"
                                  disabled={unavailable}
                                  aria-label={`${choosingEnd ? "Trả" : "Nhận"} phòng ${value}`}
                                  aria-pressed={
                                    value === start || value === end
                                  }
                                  onClick={() => {
                                    if (!choosingEnd) {
                                      setDraftStart(value);
                                      setChoosingEnd(true);
                                    } else {
                                      onChange(draftStart, value);
                                      close();
                                    }
                                  }}
                                >
                                  {number}
                                </button>
                              </td>
                            );
                          })}
                        </tr>
                      ),
                    )}
                  </tbody>
                </table>
              );
            })}
          </div>
          <p className="calendar-note">
            Chọn ngày để tìm phòng; giá và phòng trống sẽ được kiểm tra khi tìm
            kiếm.
          </p>
        </section>
      )}
    </div>
  );
}
