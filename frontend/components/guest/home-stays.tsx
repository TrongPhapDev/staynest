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
const homeStayCount = 4;
// The seed script creates this property to exercise zero-price checkout.
const freeCheckoutFixture = "Trải Nghiệm Miễn Phí — Test Booking 0đ";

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
    searchProperties(`${trip}&size=${homeStayCount + 1}&sort=totalPrice,asc`, controller.signal)
      .then(async (response) => {
        const body = await response.json();
        if (!response.ok)
          throw Error(body.message || "Chưa tải được chỗ nghỉ.");
        return (body.data.content as Stay[])
          .filter((stay) => catalogLabel(stay.name) !== freeCheckoutFixture)
          .slice(0, homeStayCount);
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
        <h2 id="home-stays-heading">Chỗ nghỉ còn phòng theo điểm đến</h2>
      </div>
      {dates && (
        <div className="home-stay-dates">
          <Icon name="calendar" size={16} />
          <span>
            <strong>Kỳ lưu trú</strong>{" "}
            <time dateTime={dates.checkIn}>{displayDate(dates.checkIn)}</time>
            {" – "}
            <time dateTime={dates.checkOut}>{displayDate(dates.checkOut)}</time>
            {" · 2 người lớn · 1 phòng"}
          </span>
        </div>
      )}
      <div className="home-stay-navigation">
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
        {dates && (
          <Link className="home-view-all" href={`/search?${trip}`}>
            Xem tất cả tại {city} <Icon name="arrow" size={14} />
          </Link>
        )}
      </div>
      <div
        className="home-stay-panel"
        role="tabpanel"
        id="home-city-results"
        aria-labelledby={`home-city-${destinations.indexOf(city)}`}
        aria-busy={loading}
      >
        {loading ? (
          <LoadingCards
            message={`Đang kiểm tra chỗ nghỉ tại ${city}…`}
            count={homeStayCount}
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
                  className="home-stay-link"
                  href={`/properties/${stay.id}?${trip}&roomTypeId=${stay.roomTypeId}&ratePlanId=${stay.ratePlanId}`}
                  aria-label={`Xem ${catalogLabel(stay.name)}`}
                  aria-describedby={stay.reviewRating != null && stay.reviewCount ? `home-stay-score-${stay.id}` : undefined}
                >
                  <div className="home-stay-photo">
                    <StayImage
                      src={stay.primaryImageUrl}
                      name={catalogLabel(stay.name)}
                      ai={stay.primaryImageAi || stay.primaryImageUrl?.startsWith("/images/ai/")}
                    />
                    {stay.reviewRating != null && !!stay.reviewCount && (
                      <>
                        <span className="home-stay-score">
                          {(Number(stay.reviewRating) * 2).toFixed(1)}
                        </span>
                        <span id={`home-stay-score-${stay.id}`} hidden>
                          {(Number(stay.reviewRating) * 2).toFixed(1)} trên 10
                        </span>
                      </>
                    )}
                  </div>
                  <div className="home-stay-body">
                    <h3 className="home-stay-title">{catalogLabel(stay.name)}</h3>
                    <div className="home-stay-rating-row">
                      {!!stay.starRating && (
                        <span
                          className="stars"
                          aria-label={`${stay.starRating} sao`}
                        >
                          {"★".repeat(stay.starRating)}
                        </span>
                      )}
                      <span className="property-city">
                        <Icon name="pin" size={13} />
                        {city}
                      </span>
                      {!!stay.reviewCount && (
                        <small className="home-stay-review-count">
                          {stay.reviewCount.toLocaleString("vi-VN")} đánh giá
                        </small>
                      )}
                    </div>
                    <div className="home-stay-bottom">
                      <small>
                        Tổng {stay.nights} đêm · {stay.quantity} phòng
                      </small>
                      <strong>{money(stay.totalPrice)}</strong>
                    </div>
                  </div>
                </Link>
              </article>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
