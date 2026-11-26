"use client";

import { useRef, useState, useEffect } from "react";
import Link from "next/link";
import { PropertyTopItem } from "./destination-top-stays";
import { catalogLabel } from "../../lib/shared/catalog-label";
import { StayImage } from "../shared/stay-image";

export function PropertyHorizontalCarousel({
  title,
  properties,
  searchDates,
  cityName,
}: {
  title: string;
  properties: PropertyTopItem[];
  searchDates: { checkIn: string; checkOut: string; adults: number; rooms: number };
  cityName: string;
}) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const [canScrollLeft, setCanScrollLeft] = useState(false);
  const [canScrollRight, setCanScrollRight] = useState(true);

  const checkScroll = () => {
    const el = scrollRef.current;
    if (!el) return;
    setCanScrollLeft(el.scrollLeft > 10);
    setCanScrollRight(el.scrollLeft + el.clientWidth < el.scrollWidth - 10);
  };

  useEffect(() => {
    checkScroll();
    const el = scrollRef.current;
    if (!el) return;
    el.addEventListener("scroll", checkScroll, { passive: true });
    window.addEventListener("resize", checkScroll);
    return () => {
      el.removeEventListener("scroll", checkScroll);
      window.removeEventListener("resize", checkScroll);
    };
  }, [properties]);

  const scroll = (direction: "left" | "right") => {
    const el = scrollRef.current;
    if (!el) return;
    const distance = el.clientWidth * 0.75;
    el.scrollBy({
      left: direction === "left" ? -distance : distance,
      behavior: "smooth",
    });
  };

  if (properties.length === 0) return null;

  return (
    <div className="staynest-carousel-section">
      <div className="staynest-carousel-header">
        <h2 className="staynest-carousel-title">{title}</h2>
        <div className="staynest-carousel-nav-arrows">
          <button
            type="button"
            className="staynest-nav-arrow-btn"
            disabled={!canScrollLeft}
            onClick={() => scroll("left")}
            aria-label="Cuộn sang trái"
          >
            ‹
          </button>
          <button
            type="button"
            className="staynest-nav-arrow-btn"
            disabled={!canScrollRight}
            onClick={() => scroll("right")}
            aria-label="Cuộn sang phải"
          >
            ›
          </button>
        </div>
      </div>

      <div className="staynest-carousel-track" ref={scrollRef}>
        {properties.map((p, idx) => {
          const name = catalogLabel(p.name);
          const score10 = p.reviewRating
            ? (p.reviewRating * 2).toFixed(1).replace(".", ",")
            : "—";
          const scoreWord =
            p.reviewRating == null ? "Chưa có điểm đánh giá" : parseFloat(score10.replace(",", ".")) >= 9
              ? "Trên cả tuyệt vời"
              : parseFloat(score10.replace(",", ".")) >= 8.5
                ? "Tuyệt vời"
                : "Rất tốt";
          const reviewCount = p.reviewCount ?? 0;

          const propertyUrl = `/properties/${p.id}?city=${encodeURIComponent(cityName)}&checkIn=${searchDates.checkIn}&checkOut=${searchDates.checkOut}&adults=${searchDates.adults}&children=0&rooms=${searchDates.rooms}`;


          return (
            <div className="staynest-carousel-card" key={`${p.id}-${idx}`}>
              <Link href={propertyUrl} className="staynest-carousel-card-img-wrap">
                <StayImage src={p.primaryImageUrl} name={name} ai={p.primaryImageAi} />
              </Link>

              <div className="staynest-carousel-card-body">
                <div className="staynest-carousel-card-top-row">
                  <h3 className="staynest-carousel-card-name">
                    <Link href={propertyUrl}>{name}</Link>
                  </h3>
                  <div className="staynest-carousel-card-score-col">
                    <strong className="staynest-carousel-score">
                      {score10} {scoreWord}
                    </strong>
                    <small className="staynest-carousel-count">Dựa trên {reviewCount} nhận xét</small>
                  </div>
                </div>

                <div className="staynest-carousel-stars">
                  {"★".repeat(p.starRating || 0)}
                </div>

                {p.highlightReview && <blockquote className="staynest-carousel-quote">“{p.highlightReview}”</blockquote>}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
