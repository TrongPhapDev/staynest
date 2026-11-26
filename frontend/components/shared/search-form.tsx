"use client";

import { useEffect, useId, useRef, useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { Icon } from "./icon";
import { StayCalendar } from "./stay-calendar";
import { useInlineValidation } from "./inline-validation";

export const cities = [
  "Hồ Chí Minh",
  "Hà Nội",
  "Vũng Tàu",
  "Đà Lạt",
  "Đà Nẵng",
  "Nha Trang",
  "Phú Quốc",
  "Hội An",
];
export function dateInVietnam(days = 0) {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Ho_Chi_Minh",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).formatToParts(new Date());
  const get = (name: string) => parts.find((p) => p.type === name)!.value;
  const date = new Date(
    `${get("year")}-${get("month")}-${get("day")}T12:00:00Z`,
  );
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

type Defaults = {
  propertyType?: string;
  city?: string;
  checkIn?: string;
  checkOut?: string;
  adults?: string;
  children?: string;
  rooms?: string;
};
function guestCount(
  value: string | undefined,
  fallback: number,
  min: number,
  max: number,
) {
  const count = Number(value);
  return value !== undefined &&
    Number.isInteger(count) &&
    count >= min &&
    count <= max
    ? count
    : fallback;
}
function shiftDate(value: string, days: number) {
  const timestamp = Date.parse(value);
  return Number.isFinite(timestamp)
    ? new Date(timestamp + days * 86400000).toISOString().slice(0, 10)
    : undefined;
}

const dayFormatter = new Intl.DateTimeFormat("vi-VN", {
  weekday: "long",
  timeZone: "UTC",
});

function DateCaption({ value }: { value: string }) {
  const date = new Date(`${value}T12:00:00Z`);
  if (!value || Number.isNaN(date.getTime())) return <span className="date-display">Chọn ngày</span>;
  return (
    <span className="date-display" aria-hidden="true">
      <time dateTime={value}>
        <span className="date-short">{value.split("-").reverse().join("/")}</span>
        <span className="date-long">
          {date.getUTCDate()} tháng {date.getUTCMonth() + 1} {date.getUTCFullYear()}
        </span>
      </time>
      <small>{dayFormatter.format(date)}</small>
    </span>
  );
}

export function SearchForm({
  compact = false,
  stickyOnScroll = false,
  defaults = {},
  propertyDestination,
  autoOpenDates = false,
  calendarTriggerKey,
  calendarTitle,
  onSearchSubmit,
}: {
  compact?: boolean;
  stickyOnScroll?: boolean;
  defaults?: Defaults;
  propertyDestination?: { id: string; city: string };
  autoOpenDates?: boolean;
  calendarTriggerKey?: number;
  calendarTitle?: string;
  onSearchSubmit?: (params: URLSearchParams) => void;
}) {
  const router = useRouter();
  const [searching, startSearch] = useTransition();
  const [city, setCity] = useState(defaults.city ?? "");
  const [propertyType, setPropertyType] = useState(defaults.propertyType || "");
  const [checkIn, setCheckIn] = useState(defaults.checkIn ?? "");
  const [checkOut, setCheckOut] = useState(defaults.checkOut ?? "");
  const [adults, setAdults] = useState(guestCount(defaults.adults, 2, 1, 20));
  const [children, setChildren] = useState(
    guestCount(defaults.children, 0, 0, 20),
  );
  const [rooms, setRooms] = useState(guestCount(defaults.rooms, 1, 1, 10));
  const [guestOpen, setGuestOpen] = useState(false);
  const validation = useInlineValidation({
    city: { required: "Vui lòng nhập hoặc chọn điểm đến." },
    checkIn: { required: "Vui lòng chọn ngày nhận phòng.", invalid: "Chọn ngày nhận phòng từ hôm nay đến 365 ngày tới." },
    checkOut: {
      required: "Vui lòng chọn ngày trả phòng.",
      validate: (value) => value <= checkIn ? "Ngày trả phòng phải sau ngày nhận phòng."
        : value > (shiftDate(checkIn, 30) || value) ? "Mỗi kỳ lưu trú tối đa 30 đêm." : undefined,
    },
  });
  const [destinationOpen, setDestinationOpen] = useState(false);
  const [activeCity, setActiveCity] = useState(-1);
  const [internalCalendarTrigger, setInternalCalendarTrigger] = useState(0);
  const [calendarAnchor, setCalendarAnchor] = useState<"start" | "end">("end");
  const listId = useId();
  const guestId = useId();
  const destinationPanel = useRef<HTMLDivElement>(null);
  const destinationInput = useRef<HTMLInputElement>(null);
  const guestTrigger = useRef<HTMLButtonElement>(null);
  const placement = useRef<HTMLDivElement>(null);
  const [dockHeight, setDockHeight] = useState(0);

  useEffect(() => {
    if (!stickyOnScroll) return;
    const media = window.matchMedia("(min-width: 1024px)");
    const update = () => {
      const box = placement.current?.getBoundingClientRect();
      const wrap = placement.current?.closest(".search-wrap");
      if (!media.matches || !box || box.bottom + 28 > 0) {
        setDockHeight(0);
        wrap?.classList.remove("search-wrap-docked");
      } else {
        setDockHeight((height) => height || Math.ceil(box.height));
        wrap?.classList.add("search-wrap-docked");
      }
    };
    const observer = new ResizeObserver(update);
    if (placement.current) observer.observe(placement.current);
    media.addEventListener("change", update);
    window.addEventListener("scroll", update, { passive: true });
    update();
    return () => {
      observer.disconnect();
      media.removeEventListener("change", update);
      window.removeEventListener("scroll", update);
      const wrap = placement.current?.closest(".search-wrap");
      wrap?.classList.remove("search-wrap-docked");
    };
  }, [stickyOnScroll]);

  useEffect(() => {
    if (defaults.city !== undefined) setCity(defaults.city);
  }, [defaults.city]);
  const normalize = (value: string) =>
    value
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .replace(/đ/gi, "d")
      .toLowerCase();
  const matches = cities.filter((value) =>
    normalize(value).includes(normalize(city.trim())),
  );
  const guestPanel = useRef<HTMLDivElement>(null);
  useEffect(() => {
    setCheckIn((v) => v || dateInVietnam(1));
    setCheckOut((v) => v || dateInVietnam(2));
  }, []);
  useEffect(() => {
    function close(e: MouseEvent) {
      if (!guestPanel.current?.contains(e.target as Node)) setGuestOpen(false);
      if (!destinationPanel.current?.contains(e.target as Node))
        setDestinationOpen(false);
    }
    function escape(e: KeyboardEvent) {
      if (e.key === "Escape") {
        if (guestPanel.current?.contains(document.activeElement)) guestTrigger.current?.focus();
        setGuestOpen(false);
        setDestinationOpen(false);
      }
    }
    document.addEventListener("mousedown", close);
    document.addEventListener("keydown", escape);
    return () => {
      document.removeEventListener("mousedown", close);
      document.removeEventListener("keydown", escape);
    };
  }, []);
  function submit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (searching) return;
    if (!validation.validate(e.currentTarget)) return;
    setGuestOpen(false);
    const params = new URLSearchParams({
      city: city.trim(),
      checkIn,
      checkOut,
      adults: String(adults),
      children: String(children),
      rooms: String(rooms),
      ...(propertyType ? { propertyType } : {}),
    });
    if (onSearchSubmit) {
      startSearch(() => onSearchSubmit(params));
      return;
    }
    const destination =
      propertyDestination &&
        normalize(city.trim()) === normalize(propertyDestination.city)
        ? `/properties/${propertyDestination.id}`
        : "/search";
    startSearch(() => router.push(`${destination}?${params}`));
  }
  function openCalendar(event: React.MouseEvent<HTMLLabelElement>, anchor: "start" | "end") {
    if (event.detail === 0) return;
    event.preventDefault();
    setCalendarAnchor(anchor);
    setInternalCalendarTrigger((value) => value + 1);
  }

  return (
    <div
      className="search-placement"
      ref={placement}
      id="tim-phong"
      style={dockHeight ? { height: dockHeight } : undefined}
    >
      <form
        {...validation.formProps}
        className={`search-panel ${compact ? "compact-search" : ""}${dockHeight ? " home-search-docked" : ""}`}
        onSubmit={submit}
        aria-label="Tìm chỗ nghỉ"
      >
        {!compact && (
            <div className="search-tabs" role="group" aria-label="Loại chỗ nghỉ">
              {[
                { value: "", label: "Mọi chỗ nghỉ", icon: "bed" },
                { value: "HOTEL", label: "Khách sạn", icon: "bed" },
                { value: "HOMESTAY", label: "Homestay", icon: "home" },
                { value: "VILLA", label: "Biệt thự", icon: "pin" },
                { value: "RESORT", label: "Khu nghỉ dưỡng", icon: "pin" },
              ].map((tab) => (
                <button
                  type="button"
                  className={`tab ${propertyType === tab.value ? "active" : ""}`}
                  aria-pressed={propertyType === tab.value}
                  key={tab.value}
                  onClick={() => setPropertyType(tab.value)}
                >
                  <Icon name={tab.icon} size={18} />
                  {tab.label}
                </button>
              ))}
            </div>
        )}
        <div className="search-fields">
          <div className="destination-picker" ref={destinationPanel}>
            <label className="destination-field field">
              <Icon name="search" size={25} />
              <span>
                <span className="field-caption">ĐIỂM ĐẾN</span>
                <input
                  {...validation.field("city")}
                  aria-label="Điểm đến"
                  maxLength={100}
                  ref={destinationInput}
                  role="combobox"
                  aria-autocomplete="list"
                  aria-expanded={destinationOpen}
                  aria-controls={destinationOpen ? listId : undefined}
                  aria-activedescendant={
                    destinationOpen && activeCity >= 0
                      ? `${listId}-${activeCity}`
                      : undefined
                  }
                  autoComplete="off"
                  placeholder="Bạn muốn đi đâu?"
                  value={city}
                  onFocus={() => setDestinationOpen(true)}
                  onBlur={(event) => {
                    if (!destinationPanel.current?.contains(event.relatedTarget))
                      setDestinationOpen(false);
                  }}
                  onChange={(e) => {
                    setCity(e.target.value);
                    setActiveCity(-1);
                    setDestinationOpen(true);
                  }}
                  onKeyDown={(event) => {
                    if (event.key === "ArrowDown" || event.key === "ArrowUp") {
                      event.preventDefault();
                      setDestinationOpen(true);
                      setActiveCity((value) => {
                        if (!matches.length) return -1;
                        const forward = event.key === "ArrowDown";
                        if (value < 0) return forward ? 0 : matches.length - 1;
                        return (value + (forward ? 1 : -1) + matches.length) % matches.length;
                      });
                    } else if (
                      event.key === "Enter" &&
                      destinationOpen &&
                      activeCity >= 0 &&
                      matches[activeCity]
                    ) {
                      event.preventDefault();
                      setCity(matches[activeCity]);
                      validation.clear("city");
                      setDestinationOpen(false);
                      setActiveCity(-1);
                    } else if (event.key === "Escape") {
                      setDestinationOpen(false);
                      setActiveCity(-1);
                    }
                  }}
                  required
                />
                {validation.error("city")}
              </span>
            </label>
            {destinationOpen && (
              <div className="destination-popover">
                <p>{city ? "Điểm đến phù hợp" : "Bạn muốn khám phá nơi nào?"}</p>
                <ul id={listId} role="listbox" aria-label="Gợi ý điểm đến">
                  {matches.map((value, index) => (
                    <li
                      role="option"
                      id={`${listId}-${index}`}
                      aria-selected={activeCity === index}
                      key={value}
                      onMouseDown={(event) => event.preventDefault()}
                      onClick={() => {
                        setCity(value);
                        validation.clear("city");
                        setDestinationOpen(false);
                        setActiveCity(-1);
                        destinationInput.current?.focus();
                        setDestinationOpen(false);
                      }}
                    >
                      <Icon name="pin" size={19} />
                      <span>
                        <strong>{value}</strong>
                        <small>Thành phố · Việt Nam</small>
                      </span>
                      <Icon name="arrow" size={15} />
                    </li>
                  ))}
                </ul>
                {!matches.length && (
                  <span className="destination-hint">
                    Bạn vẫn có thể tìm bằng tên thành phố vừa nhập.
                  </span>
                )}
              </div>
            )}
          </div>
          <div className="date-fields" role="group" aria-label="Ngày lưu trú" data-calendar-anchor={calendarAnchor}>
            <label className="field" onClick={(event) => openCalendar(event, "start")}>
              <Icon name="calendar" />
              <span>
                <span className="field-caption">NHẬN PHÒNG</span>
                <DateCaption value={checkIn} />
                <input
                  {...validation.field("checkIn")}
                  aria-label="Ngày nhận phòng"
                  type="date"
                  value={checkIn}
                  min={dateInVietnam()}
                  max={dateInVietnam(365)}
                  onChange={(e) => {
                    setCheckIn(e.target.value);
                    if (checkOut <= e.target.value) setCheckOut("");
                  }}
                  required
                />
                {validation.error("checkIn")}
              </span>
            </label>
            <label className="field" onClick={(event) => openCalendar(event, "end")}>
              <Icon name="calendar" />
              <span>
                <span className="field-caption">TRẢ PHÒNG</span>
                <DateCaption value={checkOut} />
                <input
                  {...validation.field("checkOut")}
                  aria-label="Ngày trả phòng"
                  type="date"
                  value={checkOut}
                  min={shiftDate(checkIn, 1) || dateInVietnam(1)}
                  max={shiftDate(checkIn, 30)}
                  onChange={(e) => setCheckOut(e.target.value)}
                  required
                />
                {validation.error("checkOut")}
              </span>
            </label>
            <StayCalendar
              today={dateInVietnam()}
              checkIn={checkIn}
              checkOut={checkOut}
              autoOpen={autoOpenDates}
              calendarTriggerKey={calendarTriggerKey || internalCalendarTrigger}
              calendarTitle={calendarTitle}
              onChange={(start, end) => {
                setCheckIn(start);
                setCheckOut(end);
                validation.clear("checkIn", "checkOut");
              }}
            />
          </div>
          <div className="guest-container" ref={guestPanel}>
            <button
              className="field guest-trigger"
              type="button"
              ref={guestTrigger}
              onClick={() => setGuestOpen((v) => !v)}
              aria-expanded={guestOpen}
              aria-controls={guestOpen ? guestId : undefined}
            >
              <Icon name="people" size={25} />
              <span>
                <span className="guest-count">
                  {adults} người lớn{children ? ` · ${children} trẻ em` : ""}
                </span>
                <small>{rooms} phòng</small>
              </span>
              <Icon name="chevron" size={18} />
            </button>
            {guestOpen && (
              <div className="guest-popover" id={guestId}>
                {[
                  {
                    name: "Người lớn",
                    hint: "Từ 18 tuổi",
                    value: adults,
                    set: setAdults,
                    min: 1,
                    max: 20,
                  },
                  {
                    name: "Trẻ em",
                    hint: "Dưới 18 tuổi",
                    value: children,
                    set: setChildren,
                    min: 0,
                    max: 20,
                  },
                  {
                    name: "Phòng",
                    hint: "Số phòng cần đặt",
                    value: rooms,
                    set: setRooms,
                    min: 1,
                    max: 10,
                  },
                ].map((item) => (
                  <div className="guest-row" key={item.name}>
                    <span>
                      <strong>{item.name}</strong>
                      <small>{item.hint}</small>
                    </span>
                    <div className="stepper">
                      <button
                        type="button"
                        aria-label={`Giảm ${item.name.toLowerCase()}`}
                        disabled={item.value <= item.min}
                        onClick={() => item.set(item.value - 1)}
                      >
                        −
                      </button>
                      <output>{item.value}</output>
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
                  className="guest-done"
                  onClick={() => {
                    setGuestOpen(false);
                    guestTrigger.current?.focus();
                  }}
                >
                  Xong
                </button>
              </div>
            )}
          </div>
        </div>
        <button className="search-submit" type="submit" disabled={searching} aria-busy={searching} aria-label={searching ? "Đang tìm chỗ nghỉ" : propertyDestination ? "Cập nhật" : "TÌM CHỖ NGHỈ"}>
          {searching ? "Đang tìm…" : propertyDestination ? "Cập nhật" : "TÌM"}
        </button>
      </form>
    </div>
  );
}
