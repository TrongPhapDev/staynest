"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { catalogLabel } from "../../lib/shared/catalog-label";
import { Icon } from "../shared/icon";
import { StayImage } from "../shared/stay-image";
import { DestinationDetailMeta } from "../../lib/shared/destination-details";

export interface PropertyTopItem {
  id: number;
  name: string;
  propertyType: string;
  starRating?: number | null;
  city: string;
  address: string;
  latitude?: number | null;
  longitude?: number | null;
  primaryImageUrl?: string | null;
  primaryImageAi?: boolean;
  reviewRating?: number | null;
  reviewCount: number;
  minPrice: number;
  currency: string;
  amenities: string[];
  highlightReview?: string | null;
  galleryImages: string[];
}

const money = (value: number) =>
  new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(value);

function cleanAddress(addr: string, city: string): string {
  if (!addr) return city;
  const clean = addr
    .replace(/^Địa chỉ dữ liệu mẫu\s*[-–—]\s*/i, "")
    .replace(/\s*\(không phải cơ sở có thật\)/i, "")
    .trim();
  return clean || city;
}

export function DestinationTopStays({
  cityName,
  properties,
  details,
  loading,
  error,
  searchDates,
  onCheckRooms,
}: {
  cityName: string;
  properties: PropertyTopItem[];
  details: DestinationDetailMeta;
  loading: boolean;
  error: string;
  searchDates: { checkIn: string; checkOut: string; adults: number; rooms: number };
  onCheckRooms: (propertyId?: number) => void;
}) {
  // Filters
  const [starFilters, setStarFilters] = useState<number[]>([]);
  const [scoreFilter, setScoreFilter] = useState<number | null>(null);
  const [sortBy, setSortBy] = useState<"featured" | "price_asc" | "rating_desc">("featured");

  const toggleStar = (star: number) => {
    setStarFilters((prev) =>
      prev.includes(star) ? prev.filter((s) => s !== star) : [...prev, star]
    );
  };

  const filteredProperties = useMemo(() => {
    return properties
      .filter((p) => {
        if (starFilters.length > 0) {
          const star = p.starRating || 0;
          if (!starFilters.includes(star)) return false;
        }
        if (scoreFilter !== null) {
          const score10 = p.reviewRating ? p.reviewRating * 2 : 0;
          if (score10 < scoreFilter) return false;
        }
        return true;
      })
      .sort((a, b) => {
        if (sortBy === "price_asc") {
          return (a.minPrice || 0) - (b.minPrice || 0);
        }
        if (sortBy === "rating_desc") {
          return (b.reviewRating || 0) - (a.reviewRating || 0);
        }
        return (b.starRating || 0) - (a.starRating || 0) || b.id - a.id;
      });
  }, [properties, starFilters, scoreFilter, sortBy]);

  return (
    <section className="staynest-dest-top-section container" id="top-khach-san">
      {/* 1. H1 PAGE TITLE */}
      <h1 className="staynest-dest-h1">Chỗ nghỉ tại {cityName}</h1>

      {/* 2. INTRO BOXES ROW */}
      <div className="staynest-dest-intro-grid">
        <div className="staynest-dest-intro-box">
          <h2 className="staynest-dest-intro-title">Thông tin nhanh về {cityName}</h2>
          <p className="staynest-dest-intro-text">{details.quickInfo}</p>
        </div>

        <div className="staynest-dest-intro-box">
          <h2 className="staynest-dest-intro-title">Key Points</h2>
          <ul className="staynest-dest-key-points">
            {details.keyPoints.map((point, i) => (
              <li key={i}>{point}</li>
            ))}
          </ul>
        </div>
      </div>

      {/* 3. MAIN LISTING LAYOUT: SIDEBAR + CARDS */}
      <div className="staynest-dest-main-layout">
        {/* LEFT SIDEBAR FILTERS */}
        <aside className="staynest-dest-sidebar">
          {/* Star Rating Filter */}
          <div className="staynest-dest-filter-card">
            <h3 className="staynest-filter-title">Đánh giá sao</h3>
            <div className="staynest-filter-checklist">
              {[5, 4, 3, 2, 1].map((star) => (
                <label key={star} className="staynest-filter-checkbox-label">
                  <input
                    type="checkbox"
                    checked={starFilters.includes(star)}
                    onChange={() => toggleStar(star)}
                  />
                  <span>{star} sao</span>
                </label>
              ))}
            </div>
          </div>

          {/* Review Score Filter */}
          <div className="staynest-dest-filter-card">
            <h3 className="staynest-filter-title">Điểm đánh giá</h3>
            <div className="staynest-filter-checklist">
              {[
                { min: 9, label: "Trên cả tuyệt vời 9+" },
                { min: 8, label: "Rất tốt 8+" },
                { min: 7, label: "Tốt 7+" },
                { min: 6, label: "Dễ chịu 6+" },
              ].map((item) => (
                <label key={item.min} className="staynest-filter-checkbox-label">
                  <input
                    type="checkbox"
                    checked={scoreFilter === item.min}
                    onChange={() => setScoreFilter(scoreFilter === item.min ? null : item.min)}
                  />
                  <span>{item.label}</span>
                </label>
              ))}
            </div>
          </div>
        </aside>

        {/* RIGHT MAIN CONTENT AREA */}
        <div className="staynest-dest-content-col">
          {/* SORT TABS */}
          <div className="staynest-dest-sort-tabs">
            <button
              type="button"
              className={`staynest-sort-tab-btn ${sortBy === "featured" ? "active" : ""}`}
              onClick={() => setSortBy("featured")}
            >
              Lựa chọn hàng đầu của chúng tôi
            </button>
            <button
              type="button"
              className={`staynest-sort-tab-btn ${sortBy === "price_asc" ? "active" : ""}`}
              onClick={() => setSortBy("price_asc")}
            >
              Giá thấp nhất trước
            </button>
            <button
              type="button"
              className={`staynest-sort-tab-btn ${sortBy === "rating_desc" ? "active" : ""}`}
              onClick={() => setSortBy("rating_desc")}
            >
              Được đánh giá tốt nhất
            </button>
          </div>

          {/* HOTEL LIST */}
          {loading ? (
            <div className="staynest-dest-loading-box">
              <p>Đang tải danh sách khách sạn tốt nhất tại {cityName}…</p>
            </div>
          ) : error ? (
            <div className="staynest-dest-error-box">
              <p>{error}</p>
            </div>
          ) : filteredProperties.length === 0 ? (
            <div className="staynest-dest-empty-box">
              <p>Không tìm thấy chỗ nghỉ nào phù hợp với bộ lọc hiện tại.</p>
            </div>
          ) : (
            <div className="staynest-dest-cards-stack">
              {filteredProperties.map((p) => {
                const score10 = p.reviewRating
                  ? (p.reviewRating * 2).toFixed(1).replace(".", ",")
                  : "—";
                const scoreWord =
                  p.reviewRating == null ? "Chưa có điểm đánh giá" : parseFloat(score10.replace(",", ".")) >= 9
                    ? "Trên cả tuyệt vời"
                    : parseFloat(score10.replace(",", ".")) >= 8.5
                      ? "Tuyệt vời"
                      : "Rất tốt";
                const reviewCnt = p.reviewCount ?? 0;
                const name = catalogLabel(p.name);

                const cover = p.primaryImageUrl || p.galleryImages?.[0];
                const thumbs = [...new Set(p.galleryImages || [])]
                  .filter((url) => url && url !== cover)
                  .slice(0, 8);

                const propertyUrl = `/properties/${p.id}?city=${encodeURIComponent(cityName)}&checkIn=${searchDates.checkIn}&checkOut=${searchDates.checkOut}&adults=${searchDates.adults}&children=0&rooms=${searchDates.rooms}`;

                return (
                  <article className="staynest-dest-hotel-card-exact" key={p.id}>
                    {/* Cover and gallery previews */}
                    <div className="staynest-dest-gallery-exact">
                      <Link href={propertyUrl} className="staynest-main-photo-exact">
                        <StayImage src={cover} name={name} ai={p.primaryImageAi} />
                      </Link>
                      <div className="staynest-thumbs-grid-4x2">
                        {thumbs.map((img, idx) => (
                          <Link
                            href={propertyUrl}
                            key={`${img}-${idx}`}
                            className={`staynest-thumb-cell ${idx === 7 ? "last-cell" : ""}`}
                          >
                            <StayImage src={img} name={name} />
                            {idx === 7 && <span className="staynest-thumb-overlay-text">Xem hết</span>}
                          </Link>
                        ))}
                      </div>
                    </div>

                    {/* CENTER: HOTEL DETAILS */}
                    <div className="staynest-dest-info-exact">
                      <h3 className="staynest-hotel-title-exact">
                        <Link href={propertyUrl}>{name}</Link>
                      </h3>

                      <div className="staynest-stars-loc-inline">
                        <span className="staynest-stars-gold">{"★".repeat(p.starRating || 0)}</span>
                        <span className="staynest-blue-star-pin">
                          <svg width="14" height="14" viewBox="0 0 24 24">
                            <circle cx="12" cy="12" r="11" fill="#2563eb" />
                            <path d="M12 6.5l1.6 3.7 4 .4-3 2.8.8 4-3.4-2-3.4 2 .8-4-3-2.8 4-.4z" fill="#ffffff" />
                          </svg>
                        </span>
                        <a
                          href={
                            p.latitude && p.longitude
                              ? `https://www.google.com/maps?q=${p.latitude},${p.longitude}`
                              : "#"
                          }
                          target="_blank"
                          rel="noopener noreferrer"
                          className="staynest-location-anchor"
                        >
                          {cleanAddress(p.address, cityName)} - Xem trên bản đồ
                        </a>
                      </div>

                      <div className="staynest-amenities-row-exact">
                        {(p.amenities || []).slice(0, 3).map((am, i) => (
                          <span key={i} className="staynest-amenity-rect">{am}</span>
                        ))}
                        {(p.amenities?.length || 0) > 3 && (
                          <span className="staynest-amenity-rect">+{p.amenities.length - 3}</span>
                        )}
                      </div>

                      {p.highlightReview && <div className="staynest-user-quote-exact">
                        <span>
                          “{p.highlightReview}”
                        </span>
                        <a href={propertyUrl} className="staynest-quote-expand-link">
                          Xem tiếp▼
                        </a>
                      </div>}
                    </div>

                    {/* RIGHT: SCORE, PRICE & CTA */}
                    <div className="staynest-dest-action-exact">
                      <div className="staynest-score-block-exact">
                        <div className="staynest-score-title-row">
                          <strong className="staynest-score-val">{score10}</strong>
                          <span className="staynest-score-txt">{scoreWord}</span>
                        </div>
                        <div className="staynest-score-cnt">{reviewCnt} nhận xét</div>
                      </div>

                      <div className="staynest-price-block-exact">
                        <span className="staynest-price-lbl">Giá cơ bản mỗi đêm</span>
                        <div className="staynest-price-red-num">
                          {p.minPrice == null ? "Chưa có giá" : money(p.minPrice)}
                        </div>
                      </div>

                      <Link href={propertyUrl} className="staynest-btn-check-exact">
                        Kiểm tra lượng phòng trống
                      </Link>
                    </div>
                  </article>
                );
              })}
            </div>
          )}

          {/* 4. FULL-WIDTH VIEW ALL BUTTON */}
          <div className="staynest-dest-view-all-row">
            <Link
              href={`/search?city=${encodeURIComponent(cityName)}`}
              className="staynest-dest-view-all-btn"
            >
              Xem chỗ nghỉ tại {cityName}
            </Link>
          </div>

        </div>
      </div>
    </section>
  );
}
