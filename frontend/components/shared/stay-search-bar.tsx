"use client";

import { useEffect, useRef, useState, useId, useTransition } from "react";
import { useInlineValidation } from "./inline-validation";
import { useRouter } from "next/navigation";
import { Icon } from "./icon";
import { cities, dateInVietnam } from "./search-form";

export interface StaySearchBarProps {
  // Controlled mode props
  city?: string;
  onCityChange?: (city: string) => void;
  checkIn?: string;
  checkOut?: string;
  onDatesChange?: (checkIn: string, checkOut: string) => void;
  adults?: number;
  onAdultsChange?: (adults: number) => void;
  childrenCount?: number;
  onChildrenChange?: (children: number) => void;
  rooms?: number;
  onRoomsChange?: (rooms: number) => void;

  // Uncontrolled / defaults mode props
  defaults?: {
    city?: string;
    checkIn?: string;
    checkOut?: string;
    adults?: string | number;
    children?: string | number;
    rooms?: string | number;
    propertyType?: string;
    starRating?: string;
    minTotalPrice?: string;
    maxTotalPrice?: string;
    sort?: string;
  };
  propertyDestination?: { id: string; name?: string; city?: string };

  // Calendar popover state
  calendarOpen?: boolean;
  onCalendarOpenChange?: (open: boolean) => void;
  autoOpenDates?: boolean;
  calendarTriggerKey?: number;

  // Submit handling
  onSubmit?: (e: React.FormEvent) => void;
  onSearchSubmit?: (params: URLSearchParams) => void;

  // Presentation & layout
  isSticky?: boolean;
  submitLabel?: string;
}

const iso = (date: Date) => date.toISOString().slice(0, 10);

function monthDate(value: string) {
  const date = new Date(`${value}T12:00:00Z`);
  return Number.isNaN(date.getTime()) ? new Date() : date;
}

const tripWeekday = new Intl.DateTimeFormat("vi-VN", { weekday: "long", timeZone: "UTC" });

function StayDateText({ value, placeholder, showWeekday }: { value: string; placeholder: string; showWeekday: boolean }) {
  const valid = /^\d{4}-\d{2}-\d{2}$/.test(value) && Number.isFinite(Date.parse(value));
  return (
    <div className="stay-date-text">
      <span className="stay-date-title">
        {showWeekday && valid ? (
          <>
            <span className="stay-date-long">{formatDisplayDate(value)}</span>
            <span className="stay-date-short">{value.split("-").reverse().join("/")}</span>
          </>
        ) : value ? formatDisplayDate(value) : placeholder}
      </span>
      {showWeekday && valid && <small className="stay-date-weekday">{tripWeekday.format(new Date(value))}</small>}
    </div>
  );
}

function formatDisplayDate(dateStr: string) {
  if (!dateStr) return "";
  const d = new Date(`${dateStr}T12:00:00Z`);
  if (Number.isNaN(d.getTime())) return dateStr;
  return `${d.getUTCDate()} tháng ${d.getUTCMonth() + 1} ${d.getUTCFullYear()}`;
}

export function StaySearchBar({
  city: controlledCity,
  onCityChange: controlledOnCityChange,
  checkIn: controlledCheckIn,
  checkOut: controlledCheckOut,
  onDatesChange: controlledOnDatesChange,
  adults: controlledAdults,
  onAdultsChange: controlledOnAdultsChange,
  childrenCount: controlledChildrenCount,
  onChildrenChange: controlledOnChildrenChange,
  rooms: controlledRooms,
  onRoomsChange: controlledOnRoomsChange,
  defaults,
  propertyDestination,
  calendarOpen: controlledCalendarOpen,
  onCalendarOpenChange,
  autoOpenDates = false,
  calendarTriggerKey,
  onSubmit,
  onSearchSubmit,
  isSticky = false,
  submitLabel = "TÌM",
}: StaySearchBarProps) {
  const router = useRouter();
  const [searching, startSearch] = useTransition();
  const today = dateInVietnam();

  // Internal state for uncontrolled mode
  const [internalCity, setInternalCity] = useState(
    defaults?.city || "",
  );
  const [internalCheckIn, setInternalCheckIn] = useState(
    defaults?.checkIn || dateInVietnam(1),
  );
  const [internalCheckOut, setInternalCheckOut] = useState(
    defaults?.checkOut || dateInVietnam(2),
  );
  const [internalAdults, setInternalAdults] = useState(
    Number(defaults?.adults) || 2,
  );
  const [internalChildren, setInternalChildren] = useState(
    Number(defaults?.children) || 0,
  );
  const [internalRooms, setInternalRooms] = useState(
    Number(defaults?.rooms) || 1,
  );

  // Sync internal state if defaults change
  useEffect(() => {
    if (defaults?.city !== undefined) setInternalCity(defaults.city);
    if (defaults?.checkIn) setInternalCheckIn(defaults.checkIn);
    if (defaults?.checkOut) setInternalCheckOut(defaults.checkOut);
    if (defaults?.adults) setInternalAdults(Number(defaults.adults) || 2);
    if (defaults?.children !== undefined) setInternalChildren(Number(defaults.children) || 0);
    if (defaults?.rooms) setInternalRooms(Number(defaults.rooms) || 1);
  }, [
    defaults?.city,
    defaults?.checkIn,
    defaults?.checkOut,
    defaults?.adults,
    defaults?.children,
    defaults?.rooms,
  ]);

  const city = controlledCity !== undefined ? controlledCity : internalCity;
  const onCityChange = controlledOnCityChange || setInternalCity;

  const checkIn = controlledCheckIn !== undefined ? controlledCheckIn : internalCheckIn;
  const checkOut = controlledCheckOut !== undefined ? controlledCheckOut : internalCheckOut;
  const onDatesChange = (inDate: string, outDate: string) => {
    if (controlledOnDatesChange) {
      controlledOnDatesChange(inDate, outDate);
    } else {
      setInternalCheckIn(inDate);
      setInternalCheckOut(outDate);
    }
  };

  const adults = controlledAdults !== undefined ? controlledAdults : internalAdults;
  const onAdultsChange = controlledOnAdultsChange || setInternalAdults;

  const childrenCount =
    controlledChildrenCount !== undefined ? controlledChildrenCount : internalChildren;
  const onChildrenChange = controlledOnChildrenChange || setInternalChildren;

  const rooms = controlledRooms !== undefined ? controlledRooms : internalRooms;
  const onRoomsChange = controlledOnRoomsChange || setInternalRooms;

  // Controlled vs uncontrolled calendarOpen
  const isCalendarControlled = controlledCalendarOpen !== undefined;
  const [internalCalendarOpen, setInternalCalendarOpen] = useState(autoOpenDates);
  const calendarOpen = isCalendarControlled ? controlledCalendarOpen : internalCalendarOpen;

  const setCalendarOpen = (open: boolean) => {
    if (!isCalendarControlled) {
      setInternalCalendarOpen(open);
    }
    onCalendarOpenChange?.(open);
  };

  const [guestOpen, setGuestOpen] = useState(false);
  const [destinationOpen, setDestinationOpen] = useState(false);
  const [formError, setFormError] = useState("");
  const validation = useInlineValidation({ city: { required: "Vui lòng nhập hoặc chọn điểm đến." } });
  const [activeCityIndex, setActiveCityIndex] = useState(-1);

  // Calendar draft state
  const [choosingEnd, setChoosingEnd] = useState(false);
  const [draftStart, setDraftStart] = useState(checkIn);

  useEffect(() => {
    if (!calendarOpen) {
      setChoosingEnd(false);
    }
  }, [calendarOpen]);

  const [calendarMonth, setCalendarMonth] = useState(() =>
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

  const listId = useId();
  const searchBarRef = useRef<HTMLDivElement>(null);
  const calendarRef = useRef<HTMLDivElement>(null);
  const dateTriggerRef = useRef<HTMLDivElement>(null);
  const guestRef = useRef<HTMLDivElement>(null);
  const destRef = useRef<HTMLDivElement>(null);
  const destInputRef = useRef<HTMLInputElement>(null);

  // Open calendar on calendarTriggerKey change
  const prevTriggerKey = useRef(calendarTriggerKey);
  useEffect(() => {
    if (
      calendarTriggerKey !== undefined &&
      calendarTriggerKey > 0 &&
      calendarTriggerKey !== prevTriggerKey.current
    ) {
      prevTriggerKey.current = calendarTriggerKey;
      setCalendarOpen(true);
      setChoosingEnd(false);
    }
  }, [calendarTriggerKey]);

  // Click outside listener for all popovers
  useEffect(() => {
    function handlePointerDown(e: PointerEvent) {
      const target = e.target as Node;
      if (calendarOpen && calendarRef.current && !calendarRef.current.contains(target)) {
        const dateTrigger = searchBarRef.current?.querySelector(".stay-date-col");
        if (!dateTrigger || !dateTrigger.contains(target)) {
          setCalendarOpen(false);
        }
      }
      if (guestOpen && guestRef.current && !guestRef.current.contains(target)) {
        const guestTrigger = searchBarRef.current?.querySelector(".stay-guest-col");
        if (!guestTrigger || !guestTrigger.contains(target)) {
          setGuestOpen(false);
        }
      }
      if (destinationOpen && destRef.current && !destRef.current.contains(target)) {
        setDestinationOpen(false);
      }
    }

    function handleKeyDown(e: KeyboardEvent) {
      if (e.key === "Escape") {
        if (calendarRef.current?.contains(document.activeElement)) {
          dateTriggerRef.current?.focus({ preventScroll: true });
        }
        setCalendarOpen(false);
        setGuestOpen(false);
        setDestinationOpen(false);
      }
    }

    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [calendarOpen, guestOpen, destinationOpen]);

  // Normalize search for autocomplete
  const normalize = (value: string) =>
    value
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .replace(/đ/gi, "d")
      .toLowerCase();

  const cityMatches = cities.filter((c) =>
    normalize(c).includes(normalize(city.trim())),
  );

  // Calendar navigation
  const currentMonthDate = monthDate(calendarMonth);
  const horizon = iso(new Date(Date.parse(today) + 365 * 86400000));

  const moveMonth = (offset: number) => {
    setCalendarMonth(
      iso(
        new Date(
          Date.UTC(
            currentMonthDate.getUTCFullYear(),
            currentMonthDate.getUTCMonth() + offset,
            1,
            12,
          ),
        ),
      ),
    );
  };

  const startVal = choosingEnd ? draftStart : checkIn;
  const endVal = choosingEnd ? "" : checkOut;

  // Calculate nights for banner
  let nightsText = "(0 đêm)";
  if (checkIn && checkOut && !choosingEnd) {
    const diff = Math.round((Date.parse(checkOut) - Date.parse(checkIn)) / 86400000);
    if (diff > 0) nightsText = `(${diff} đêm)`;
  }

  // Handle submit (both controlled and uncontrolled)
  const handleFormSubmit = (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (searching) return;
    setFormError("");
    if (!validation.validate(e.currentTarget)) return;
    const nights = (Date.parse(checkOut) - Date.parse(checkIn)) / 86400000;
    if (checkIn < today || checkIn > horizon || !Number.isInteger(nights) || nights < 1 || nights > 30) {
      setFormError("Chọn kỳ lưu trú từ 1 đến 30 đêm, với ngày nhận phòng trong vòng 365 ngày tới.");
      dateTriggerRef.current?.focus();
      return;
    }
    setFormError("");
    setCalendarOpen(false);
    setGuestOpen(false);
    setDestinationOpen(false);

    if (onSubmit) {
      onSubmit(e);
      return;
    }

    const params = new URLSearchParams({
      city: city.trim(),
      checkIn,
      checkOut,
      adults: String(adults),
      children: String(childrenCount),
      rooms: String(rooms),
    });
    for (const key of ["propertyType", "starRating", "minTotalPrice", "maxTotalPrice", "sort"] as const) {
      const value = defaults?.[key];
      if (value) params.set(key, value);
    }

    if (onSearchSubmit) {
      startSearch(() => onSearchSubmit(params));
      return;
    }

    const typedCity = normalize(city);
    const destCity = propertyDestination?.city ? normalize(propertyDestination.city) : "";
    const destName = propertyDestination?.name ? normalize(propertyDestination.name) : "";

    const isMatch =
      propertyDestination &&
      (typedCity === destCity ||
        typedCity.includes(destCity) ||
        destCity.includes(typedCity) ||
        (destName && typedCity.includes(destName)));

    const path = propertyDestination && isMatch ? `/properties/${propertyDestination.id}` : "/search";
    startSearch(() => router.push(`${path}?${params}`));
  };

  return (
    <div
      className={`stay-search-bar ${isSticky ? "stay-bar-sticky" : "stay-bar-hero"}`}
      ref={searchBarRef}
    >
      <form
        {...validation.formProps}
        className="stay-search-form-inner"
        onSubmit={handleFormSubmit}
      >
        {/* CỘT 1: ĐIỂM ĐẾN / KHÁCH SẠN */}
        <div className="stay-col stay-dest-col" ref={destRef}>
          <Icon name="search" size={20} className="stay-icon" />
          <div className="stay-dest-control">
          <input
            {...validation.field("city")}
            ref={destInputRef}
            type="text"
            className="stay-dest-input"
            placeholder="Bạn muốn đi đâu?"
            value={city}
            onFocus={() => setDestinationOpen(true)}
            onChange={(e) => {
              onCityChange(e.target.value);
              setActiveCityIndex(-1);
              setDestinationOpen(true);
            }}
            onKeyDown={(e) => {
              if (e.key === "ArrowDown" || e.key === "ArrowUp") {
                e.preventDefault();
                setDestinationOpen(true);
                if (!cityMatches.length) return;
                const forward = e.key === "ArrowDown";
                setActiveCityIndex((value) => value < 0
                  ? forward ? 0 : cityMatches.length - 1
                  : (value + (forward ? 1 : -1) + cityMatches.length) % cityMatches.length);
              } else if (e.key === "Enter" && destinationOpen && activeCityIndex >= 0 && cityMatches[activeCityIndex]) {
                e.preventDefault();
                onCityChange(cityMatches[activeCityIndex]);
                validation.clear("city");
                setDestinationOpen(false);
              }
            }}
            required
            autoComplete="off"
            role="combobox"
            aria-expanded={destinationOpen}
            aria-autocomplete="list"
            aria-controls={destinationOpen ? listId : undefined}
            aria-activedescendant={destinationOpen && cityMatches[activeCityIndex] ? `${listId}-${activeCityIndex}` : undefined}
            aria-label={propertyDestination ? "Điểm đến hoặc tên chỗ nghỉ hiện tại" : "Điểm đến"}
          />
          {validation.error("city")}
          </div>

          {destinationOpen && (
            <div className="stay-dest-popover" id={listId} role="listbox">
              <p className="stay-dest-popover-title">
                {city ? "Điểm đến phù hợp" : "Bạn muốn khám phá nơi nào?"}
              </p>
              <ul>
                {cityMatches.map((item, idx) => (
                  <li
                    key={item}
                    id={`${listId}-${idx}`}
                    role="option"
                    aria-selected={activeCityIndex === idx}
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => {
                      onCityChange(item);
                      validation.clear("city");
                      setDestinationOpen(false);
                    }}
                  >
                    <Icon name="pin" size={16} />
                    <span>
                      <strong>{item}</strong>
                      <small>Thành phố · Việt Nam</small>
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>

        {/* CỘT 2: NGÀY NHẬN PHÒNG & TRẢ PHÒNG */}
        <div
          className="stay-col stay-date-col"
          ref={dateTriggerRef}
          onClick={() => {
            setCalendarOpen(!calendarOpen);
            setChoosingEnd(false);
            setGuestOpen(false);
            setDestinationOpen(false);
          }}
          role="button"
          tabIndex={0}
          onKeyDown={(event) => {
            if (event.target === event.currentTarget && (event.key === "Enter" || event.key === " ")) {
              event.preventDefault();
              event.currentTarget.click();
            }
          }}
          aria-expanded={calendarOpen}
          aria-label="Chọn ngày nhận và trả phòng"
          aria-describedby={formError ? `${listId}-dates-error` : undefined}
        >
          <div className="stay-date-sub">
            <Icon name="calendar" size={18} className="stay-icon" />
            <StayDateText value={checkIn} placeholder="Nhận phòng" showWeekday={Boolean(propertyDestination)} />
          </div>

          <div className="stay-date-separator" />

          <div className="stay-date-sub">
            <Icon name="calendar" size={18} className="stay-icon" />
            <StayDateText value={checkOut} placeholder="Trả phòng" showWeekday={Boolean(propertyDestination)} />
          </div>

          {/* 2-MONTH CALENDAR POPOVER */}
          {calendarOpen && (
            <div
              className="stay-calendar-popover"
              ref={calendarRef}
              role="region"
              aria-label="Lịch chọn kỳ lưu trú"
              onClick={(e) => e.stopPropagation()}
            >
              <div className="stay-cal-heading">
                <div className="stay-cal-title">
                  <h4>{choosingEnd ? "Chọn ngày trả phòng" : "Chọn ngày nhận phòng"}</h4>
                  <button
                    type="button"
                    aria-label="Đóng lịch"
                    onClick={() => {
                      setCalendarOpen(false);
                      dateTriggerRef.current?.focus({ preventScroll: true });
                    }}
                  >×</button>
                </div>
                <div className="stay-cal-status-box" role="status">
                  <span>
                    {choosingEnd
                      ? `${formatDisplayDate(draftStart)} - Chọn ngày trả phòng (tối đa 30 đêm)`
                      : checkIn && checkOut
                      ? `${formatDisplayDate(checkIn)} - ${formatDisplayDate(checkOut)} ${nightsText}`
                      : "Ngày nhận phòng - Ngày trả phòng (0 đêm)"}
                  </span>
                </div>
              </div>

              <div className="stay-cal-nav">
                <button
                  type="button"
                  className="stay-cal-nav-btn"
                  disabled={calendarMonth.slice(0, 7) <= today.slice(0, 7)}
                  onClick={() => moveMonth(-1)}
                  aria-label="Tháng trước"
                >
                  ‹
                </button>
                <button
                  type="button"
                  className="stay-cal-nav-btn"
                  disabled={calendarMonth.slice(0, 7) >= horizon.slice(0, 7)}
                  onClick={() => moveMonth(1)}
                  aria-label="Tháng sau"
                >
                  ›
                </button>
              </div>

              <div className="stay-cal-grid-2col">
                {[0, 1].map((offset) => {
                  const date = new Date(
                    Date.UTC(
                      currentMonthDate.getUTCFullYear(),
                      currentMonthDate.getUTCMonth() + offset,
                      1,
                      12,
                    ),
                  );
                  const lead = (date.getUTCDay() + 6) % 7;
                  const count = new Date(
                    Date.UTC(date.getUTCFullYear(), date.getUTCMonth() + 1, 0),
                  ).getUTCDate();

                  const monthLabel = `Tháng ${date.getUTCMonth() + 1} ${date.getUTCFullYear()}`;

                  return (
                    <div className="stay-cal-month" key={offset}>
                      <div className="stay-cal-month-title">{monthLabel}</div>
                      <table>
                        <thead>
                          <tr>
                            {["T2", "T3", "T4", "T5", "T6", "T7", "CN"].map((d) => (
                              <th key={d}>{d}</th>
                            ))}
                          </tr>
                        </thead>
                        <tbody>
                          {Array.from(
                            { length: Math.ceil((lead + count) / 7) },
                            (_, week) => (
                              <tr key={week}>
                                {Array.from({ length: 7 }, (_, day) => {
                                  const num = week * 7 + day - lead + 1;
                                  if (num < 1 || num > count) return <td key={day} />;
                                  const cellIso = iso(
                                    new Date(
                                      Date.UTC(
                                        date.getUTCFullYear(),
                                        date.getUTCMonth(),
                                        num,
                                        12,
                                      ),
                                    ),
                                  );

                                  const isSelectedStart = cellIso === startVal;
                                  const isSelectedEnd = cellIso === endVal;
                                  const isInRange =
                                    startVal && endVal && cellIso > startVal && cellIso < endVal;

                                  const disabled = choosingEnd
                                    ? cellIso <= draftStart ||
                                      Date.parse(cellIso) - Date.parse(draftStart) >
                                        30 * 86400000
                                    : cellIso < today || cellIso > horizon;

                                  return (
                                    <td
                                      key={day}
                                      className={
                                        isInRange
                                          ? "in-range"
                                          : isSelectedStart
                                          ? "start-date"
                                          : isSelectedEnd
                                          ? "end-date"
                                          : ""
                                      }
                                    >
                                      <button
                                        type="button"
                                        aria-label={`${choosingEnd ? "Trả" : "Nhận"} phòng ${cellIso}`}
                                        aria-pressed={isSelectedStart || isSelectedEnd}
                                        disabled={disabled}
                                        onClick={() => {
                                          if (!choosingEnd) {
                                            setDraftStart(cellIso);
                                            setChoosingEnd(true);
                                          } else {
                                            onDatesChange(draftStart, cellIso);
                                            setFormError("");
                                            setCalendarOpen(false);
                                            setChoosingEnd(false);
                                            dateTriggerRef.current?.focus({ preventScroll: true });
                                          }
                                        }}
                                      >
                                        {num}
                                      </button>
                                    </td>
                                  );
                                })}
                              </tr>
                            ),
                          )}
                        </tbody>
                      </table>
                    </div>
                  );
                })}
              </div>
            </div>
          )}
        </div>

        {/* CỘT 3: SỐ LƯỢNG KHÁCH & PHÒNG */}
        <div
          className="stay-col stay-guest-col"
          onClick={() => {
            setGuestOpen((v) => !v);
            setCalendarOpen(false);
            setDestinationOpen(false);
          }}
          role="button"
          tabIndex={0}
          onKeyDown={(event) => {
            if (event.target === event.currentTarget && (event.key === "Enter" || event.key === " ")) {
              event.preventDefault();
              event.currentTarget.click();
            }
          }}
          aria-expanded={guestOpen}
          aria-label="Chọn số khách và số phòng"
        >
          <Icon name="people" size={20} className="stay-icon" />
          <div className="stay-guest-text">
            <span className="stay-guest-summary">
              {adults} người lớn{childrenCount > 0 ? `, ${childrenCount} trẻ em` : ""}
            </span>
            <small className="stay-rooms-summary">{rooms} phòng</small>
          </div>
          <Icon name="chevron" size={16} className="stay-chevron" />

          {guestOpen && (
            <div
              className="stay-guest-popover"
              ref={guestRef}
              onClick={(e) => e.stopPropagation()}
            >
              {[
                {
                  name: "Người lớn",
                  hint: "Từ 18 tuổi",
                  value: adults,
                  set: onAdultsChange,
                  min: 1,
                  max: 20,
                },
                {
                  name: "Trẻ em",
                  hint: "Dưới 18 tuổi",
                  value: childrenCount,
                  set: onChildrenChange,
                  min: 0,
                  max: 20,
                },
                {
                  name: "Phòng",
                  hint: "Số phòng cần đặt",
                  value: rooms,
                  set: onRoomsChange,
                  min: 1,
                  max: 10,
                },
              ].map((item) => (
                <div className="stay-guest-row" key={item.name}>
                  <div>
                    <strong>{item.name}</strong>
                    <small>{item.hint}</small>
                  </div>
                  <div className="stay-stepper">
                    <button
                      type="button"
                      aria-label={`Giảm ${item.name.toLowerCase()}`}
                      disabled={item.value <= item.min}
                      onClick={() => item.set(item.value - 1)}
                    >
                      −
                    </button>
                    <span>{item.value}</span>
                    <button
                      type="button"
                      aria-label={`Tăng ${item.name.toLowerCase()}`}
                      disabled={item.value >= item.max}
                      onClick={() => item.set(item.value + 1)}
                    >
                      +
                    </button>
                  </div>
                </div>
              ))}
              <button
                type="button"
                className="stay-guest-done-btn"
                onClick={() => setGuestOpen(false)}
              >
                Xong
              </button>
            </div>
          )}
        </div>

        {/* CỘT 4: NÚT TÌM CHỖ NGHỈ */}
        <button type="submit" className="stay-search-btn" disabled={searching} aria-busy={searching}>
          {searching ? (propertyDestination ? "Đang cập nhật…" : "Đang tìm…") : submitLabel}
        </button>
      </form>
      {formError && <p id={`${listId}-dates-error`} className="stay-search-error" role="alert">{formError}</p>}
    </div>
  );
}

