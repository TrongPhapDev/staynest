"use client";
import { catalogLabel } from "../../lib/shared/catalog-label";
import { searchProperties } from "../../lib/guest/api/catalog";
import type { HomeStaysStay as Stay } from "../../types/shared/catalog";
import { useEffect, useState } from "react";
import Link from "next/link";
import { dateInVietnam } from "../shared/search-form";
import { displayDate } from "../shared/trip-ui";
import { LoadingCards } from "./loading-cards";
import { StayImage } from "../shared/stay-image";
import { Icon } from "../shared/icon";
const destinations = ["Đà Lạt", "Đà Nẵng", "Hà Nội", "Hồ Chí Minh", "Vũng Tàu"];

const money = (value: number) =>
  new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(value);
export function HomeStays({
  initialCity = destinations[0],
}: {
  initialCity?: string;
}) {
  const [city, setCity] = useState(
    destinations.includes(initialCity) ? initialCity : destinations[0],
  );
  const [dates, setDates] = useState<{
    checkIn: string;
    checkOut: string;
  } | null>(null);
  const [stays, setStays] = useState<Stay[]>([]),
    [loading, setLoading] = useState(true),
    [error, setError] = useState(""),
    [reload, setReload] = useState(0);
  useEffect(
    () => setDates({ checkIn: dateInVietnam(1), checkOut: dateInVietnam(3) }),
    [],
  );
  const trip = dates
    ? new URLSearchParams({
        city,
        ...dates,
        adults: "2",
        children: "0",
        rooms: "1",
      }).toString()
    : "";
  useEffect(() => {
    if (!trip) return;
    const controller = new AbortController();
    setLoading(true);
    setError("");
    setStays([]);
    searchProperties(`${trip}&size=4&sort=totalPrice,asc`, controller.signal)
      .then(async (response) => {
        const body = await response.json();
        if (!response.ok)
          throw Error(body.message || "Chưa tải được chỗ nghỉ.");
        return body.data.content as Stay[];
      })
      .then((content) => {
        if (!controller.signal.aborted) setStays(content);
      })
      .catch((cause) => {
        if (!controller.signal.aborted) setError(cause.message);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [trip, reload]);
  return (
    <section
      className="home-stays container"
      aria-labelledby="home-stays-heading"
    >
      <div className="section-heading">
        <div>
          <span className="eyebrow">MỘT CHUYẾN ĐI ĐANG CHỜ BẠN</span>
          <h2 id="home-stays-heading">Khám phá chỗ nghỉ theo điểm đến</h2>
          <p>
            Phòng còn trống và giá cho một kỳ nghỉ ngắn, từ dữ liệu hiện tại.
          </p>
        </div>
      </div>
      <div
        className="home-city-tabs"
        role="tablist"
        aria-label="Chỗ nghỉ theo thành phố"
      >
        {destinations.map((value) => (
          <button
            role="tab"
            id={`home-city-${destinations.indexOf(value)}`}
            key={value}
            aria-selected={city === value}
            aria-controls="home-city-results"
            tabIndex={city === value ? 0 : -1}
            onClick={() => setCity(value)}
            onKeyDown={(event) => {
              if (
                ["ArrowRight", "ArrowLeft", "Home", "End"].includes(event.key)
              ) {
                event.preventDefault();
                const index = destinations.indexOf(city);
                const next =
                  event.key === "Home"
                    ? 0
                    : event.key === "End"
                      ? destinations.length - 1
                      : (index +
                          (event.key === "ArrowRight" ? 1 : -1) +
                          destinations.length) %
                        destinations.length;
                setCity(destinations[next]);
                document.getElementById(`home-city-${next}`)?.focus();
              }
            }}
          >
            {value}
          </button>
        ))}
      </div>
      <div
        className="home-stay-panel"
        role="tabpanel"
        id="home-city-results"
        aria-labelledby={`home-city-${destinations.indexOf(city)}`}
        aria-busy={loading}
      >
        <h3 className="city-result-heading">Chỗ nghỉ tại {city}</h3>
        {dates && (
          <div className="home-stay-dates">
            <Icon name="calendar" size={16} />
            <span>
              {displayDate(dates.checkIn)} – {displayDate(dates.checkOut)} · 2
              người lớn · 1 phòng
            </span>
            <Link href={`/?city=${encodeURIComponent(city)}#tim-phong`}>
              Đổi ngày / khách
            </Link>
          </div>
        )}
        {loading ? (
          <LoadingCards
            message={`Đang kiểm tra chỗ nghỉ tại ${city}…`}
            count={4}
          />
        ) : error ? (
          <div className="result-notice" role="alert">
            <h3>Chưa tải được chỗ nghỉ</h3>
            <p>{error}</p>
            <button
              className="outline-button"
              onClick={() => setReload((value) => value + 1)}
            >
              Thử lại danh sách
            </button>
          </div>
        ) : stays.length === 0 ? (
          <div className="result-notice">
            <h3>Chưa có phòng cho kỳ nghỉ này</h3>
            <p>Thử đổi ngày hoặc chọn điểm đến khác.</p>
          </div>
        ) : (
          <div className="home-stay-grid">
            {stays.map((stay) => (
              <article className="home-stay-card" key={stay.id}>
                <Link
                  className="home-stay-photo"
                  href={`/properties/${stay.id}?${trip}&roomTypeId=${stay.roomTypeId}&ratePlanId=${stay.ratePlanId}`}
                  aria-label={`Xem ${catalogLabel(stay.name)}`}
                >
                  <StayImage src={stay.primaryImageUrl} name={catalogLabel(stay.name)} ai={stay.primaryImageAi} />
                </Link>
                <div>
                  <span className="property-city">
                    <Icon name="pin" size={13} />
                    {city}
                  </span>
                  <h3>
                    <Link
                      href={`/properties/${stay.id}?${trip}&roomTypeId=${stay.roomTypeId}&ratePlanId=${stay.ratePlanId}`}
                    >
                      {catalogLabel(stay.name)}
                    </Link>
                  </h3>
                  {stay.starRating != null && (
                    <span
                      className="stars"
                      aria-label={`${stay.starRating} sao`}
                    >
                      {"★".repeat(stay.starRating)}
                    </span>
                  )}
                  <small>
                    Tổng {stay.nights} đêm · {stay.quantity} phòng
                  </small>
                  <strong>{money(stay.totalPrice)}</strong>
                  <Link
                    className="text-link"
                    href={`/properties/${stay.id}?${trip}&roomTypeId=${stay.roomTypeId}&ratePlanId=${stay.ratePlanId}`}
                  >
                    Xem phòng & gói giá
                  </Link>
                </div>
              </article>
            ))}
          </div>
        )}
        {dates && (
          <Link
            className="outline-button home-view-all"
            href={`/search?${trip}`}
          >
            Xem tất cả chỗ nghỉ tại {city}
          </Link>
        )}
      </div>
    </section>
  );
}
