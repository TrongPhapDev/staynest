"use client";

import { useEffect, useId, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { Icon } from "./icon";
import { StayCalendar } from "./stay-calendar";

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
export function SearchForm({
  compact = false,
  defaults = {},
  propertyDestination,
  autoOpenDates = false,
  calendarTriggerKey,
  calendarTitle,
  onSearchSubmit,
}: {
  compact?: boolean;
  defaults?: Defaults;
  propertyDestination?: { id: string; city: string };
  autoOpenDates?: boolean;
  calendarTriggerKey?: number;
  calendarTitle?: string;
  onSearchSubmit?: (params: URLSearchParams) => void;
}) {
  const router = useRouter();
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
  const [error, setError] = useState("");
  const [destinationOpen, setDestinationOpen] = useState(false);
  const [activeCity, setActiveCity] = useState(-1);
  const [internalCalendarTrigger, setInternalCalendarTrigger] = useState(0);
  const listId = useId();
  const destinationPanel = useRef<HTMLDivElement>(null);
  const destinationInput = useRef<HTMLInputElement>(null);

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
  function submit(e: React.FormEvent) {
    e.preventDefault();
    if (!city.trim())
      return setError("Bạn muốn đi đâu? Hãy chọn một điểm đến.");
    if (
      !checkIn ||
      !checkOut ||
      checkIn < dateInVietnam() ||
      checkIn > dateInVietnam(365) ||
      checkOut <= checkIn
    )
      return setError(
        "Chọn ngày nhận phòng từ hôm nay đến 365 ngày tới và trả phòng sau ngày nhận.",
      );
    const nights = (Date.parse(checkOut) - Date.parse(checkIn)) / 86400000;
    if (nights > 30) return setError("Mỗi chuyến đi tối đa 30 đêm.");
    setError("");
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
      onSearchSubmit(params);
      return;
    }
    const destination =
      propertyDestination &&
        normalize(city.trim()) === normalize(propertyDestination.city)
        ? `/properties/${propertyDestination.id}`
        : "/search";
    router.push(`${destination}?${params}`);
  }
  return (
    <form
      className={`search-panel ${compact ? "compact-search" : ""}`}
      onSubmit={submit}
      id="tim-phong"
    >
      {!compact && (
        <>
          <div className="search-tabs">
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
                aria-controls="search-category-description"
                key={tab.value}
                onClick={() => setPropertyType(tab.value)}
              >
                <Icon name={tab.icon} size={18} />
                {tab.label}
              </button>
            ))}
          </div>
          <p
            className="search-caption"
            id="search-category-description"
            aria-live="polite"
          >
            <span className="stay-pill">Bộ lọc loại chỗ nghỉ</span>
            <span>
              {(
                {
                  HOTEL: "Khách sạn cho chuyến công tác hoặc kỳ nghỉ của bạn.",
                  HOMESTAY:
                    "Một không gian gần gũi, một trải nghiệm địa phương.",
                  VILLA: "Khám phá biệt thự phù hợp với nhóm khách của bạn.",
                  RESORT: "Tìm khu nghỉ dưỡng cho những ngày muốn nghỉ ngơi.",
                } as Record<string, string>
              )[propertyType] || "Tìm nơi bạn muốn thức dậy"}
            </span>
            <span>
              Chọn điểm đến và ngày, rồi bấm TÌM CHỖ NGHỈ để xem kết quả.
            </span>
          </p>
        </>
      )}
      <div className="search-fields">
        <div className="destination-picker" ref={destinationPanel}>
          <label className="destination-field field">
            <Icon name="search" size={25} />
            <span>
              <span className="field-caption">ĐIỂM ĐẾN</span>
              <input
                aria-label="Điểm đến"
                name="city"
                maxLength={100}
                ref={destinationInput}
                role="combobox"
                aria-autocomplete="list"
                aria-expanded={destinationOpen}
                aria-controls={listId}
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
                    setActiveCity((value) =>
                      matches.length
                        ? (value +
                          (event.key === "ArrowDown" ? 1 : -1) +
                          matches.length) %
                        matches.length
                        : -1,
                    );
                  } else if (
                    event.key === "Enter" &&
                    destinationOpen &&
                    activeCity >= 0 &&
                    matches[activeCity]
                  ) {
                    event.preventDefault();
                    setCity(matches[activeCity]);
                    setDestinationOpen(false);
                    setActiveCity(-1);
                  } else if (event.key === "Escape") {
                    setDestinationOpen(false);
                    setActiveCity(-1);
                  }
                }}
                required
              />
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
        <div
          className="date-fields"
          onClick={() => setInternalCalendarTrigger(Date.now())}
        >
          <label className="field">
            <Icon name="calendar" />
            <span>
              <span className="field-caption">NHẬN PHÒNG</span>
              <input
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
            </span>
          </label>
          <label className="field">
            <Icon name="calendar" />
            <span>
              <span className="field-caption">TRẢ PHÒNG</span>
              <input
                aria-label="Ngày trả phòng"
                type="date"
                value={checkOut}
                min={shiftDate(checkIn, 1) || dateInVietnam(1)}
                max={shiftDate(checkIn, 30)}
                onChange={(e) => setCheckOut(e.target.value)}
                required
              />
            </span>
          </label>
        </div>
        <div className="guest-container" ref={guestPanel}>
          <button
            className="field guest-trigger"
            type="button"
            onClick={() => setGuestOpen((v) => !v)}
            aria-expanded={guestOpen}
            aria-controls="guest-options"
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
            <div className="guest-popover" id="guest-options">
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
                onClick={() => setGuestOpen(false)}
              >
                Xong
              </button>
            </div>
          )}
        </div>
      </div>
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
        }}
      />
      {error && (
        <p role="alert" className="form-error">
          {error}
        </p>
      )}
      <button className="search-submit" type="submit">
        <Icon name="search" size={20} />{" "}
        {propertyDestination ? "Cập nhật" : "TÌM CHỖ NGHỈ"}
      </button>
    </form>
  );
}
