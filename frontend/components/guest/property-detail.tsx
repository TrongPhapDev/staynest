"use client";

import { useEffect, useRef, useState, useTransition } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { PhotoGallery, RoomFacts } from "./property-experience";
import { PropertyReviews } from "../shared/property-reviews";
import type { Experience, RoomContent } from "../../types/shared/experience";
import { catalogLabel, catalogDescription } from "../../lib/shared/catalog-label";
import { getPropertyCatalog, getRoomOptions } from "../../lib/guest/api/catalog";
import { destinations } from "../../lib/shared/destinations";
import type {
  PropertyDetailProperty as Property,
  PropertyDetailRoom as Room,
  PropertyDetailRate as Rate,
  PropertyDetailStock as Stock,
} from "../../types/shared/catalog";
import { Icon } from "../shared/icon";
import { dateInVietnam } from "../shared/search-form";
import { StaySearchBar } from "../shared/stay-search-bar";
import { LoadingCards } from "./loading-cards";
import { DetailDialog } from "./detail-dialog";
import { StayImage } from "../shared/stay-image";
import {
  PropertyDetailSkeleton,
  formatVndMoney as money,
  propertySections,
  readPropertyTrip as readTrip,
  type PropertyPage as Page,
  type PropertyReviewItem as ReviewItem,
  type PropertyTrip as Trip,
} from "./property-detail-skeleton";

export { PropertyDetailSkeleton };

export function PropertyDetail({
  id,
  params,
}: {
  id: string;
  params: Record<string, string>;
}) {
  const [data, setData] = useState<{
    property: Property;
    rooms: Page<Room>;
    experience?: Experience;
    experienceUnavailable?: boolean;
  } | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [page, setPage] = useState(0);
  const [retry, setRetry] = useState(0);
  const [activeSection, setActiveSection] = useState("tong-quan");
  const [roomFilter, setRoomFilter] = useState("all");
  const loadedProperty = useRef<string | null>(null);
  const [reviewsData, setReviewsData] = useState<{
    count: number;
    average: number | null;
    reviews: ReviewItem[];
  } | null>(null);
  const [selected, setSelected] = useState<{
    room: Room;
    rate: Rate;
    draft: string;
  } | null>(null);
  const [favorite, setFavorite] = useState(false);
  const [isScrolledPast, setIsScrolledPast] = useState(false);
  const router = useRouter();
  const [openingCheckout, startCheckout] = useTransition();
  const [openingRateId, setOpeningRateId] = useState<number | null>(null);

  const trip = readTrip(params);

  const handleDirectBook = (room: Room, rate: Rate, quantity = 1) => {
    if (openingCheckout) return;
    const checkIn = trip?.checkIn || dateInVietnam();
    const checkOut = trip?.checkOut || dateInVietnam(1);
    const adults = String(trip?.adults || room.maxAdults || 2);
    const children = String(trip?.children || 0);
    const rooms = String(quantity || trip?.rooms || 1);
    const query = new URLSearchParams({
      ...params,
      propertyId: String(p.id),
      roomTypeId: String(room.id),
      ratePlanId: String(rate.id),
      checkIn,
      checkOut,
      adults,
      children,
      rooms,
      draft: crypto.randomUUID(),
    }).toString();
    setOpeningRateId(rate.id);
    startCheckout(() => router.push(`/checkout?${query}`));
  };

  useEffect(() => {
    if (loading || !data) return;
    if (loadedProperty.current !== id) {
      loadedProperty.current = id;
      const section = propertySections.find(([sectionId]) => window.location.hash === `#${sectionId}`);
      if (section) document.getElementById(section[0])?.scrollIntoView({ behavior: "instant" });
    }
    const updateSection = () => {
      const gallery = document.querySelector(".stay-gallery-wrapper");
      if (gallery) {
        setIsScrolledPast(gallery.getBoundingClientRect().bottom <= 80);
      } else {
        setIsScrolledPast(window.scrollY > 400);
      }
      const nav = document.querySelector(".stay-subnav");
      const threshold = Math.max(nav?.getBoundingClientRect().bottom ?? 0, 0) + 24;
      const section = [...propertySections].reverse().find(([sectionId]) => {
        const target = document.getElementById(sectionId);
        return target && target.getBoundingClientRect().top <= threshold;
      });
      setActiveSection(section?.[0] ?? "tong-quan");
    };
    window.addEventListener("scroll", updateSection, { passive: true });
    window.addEventListener("resize", updateSection);
    updateSection();
    return () => {
      window.removeEventListener("scroll", updateSection);
      window.removeEventListener("resize", updateSection);
    };
  }, [loading, data, id]);

  useEffect(() => {
    setSelected(null);
  }, [
    params.checkIn,
    params.checkOut,
    params.adults,
    params.children,
    params.rooms,
  ]);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError("");
    setSelected(null);

    getPropertyCatalog(id, page, controller.signal)
      .then(async (response) => {
        const body = await response.json();
        if (!response.ok) throw new Error(body.message);
        setData(body);
      })
      .catch((cause) => {
        if (cause.name !== "AbortError") {
          setData(null);
          setError(cause.message || "Chưa tải được chỗ nghỉ.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, [id, page, retry]);

  // Fetch real reviews for score card and guest quotes
  useEffect(() => {
    const controller = new AbortController();
    fetch(`/api/v1/public/reviews/property/${id}?page=0&size=5`, {
      signal: controller.signal,
    })
      .then((res) => (res.ok ? res.json() : null))
      .then((res) => {
        if (!controller.signal.aborted && res?.data) {
          setReviewsData({
            count: res.data.count || 0,
            average: res.data.average ?? null,
            reviews: res.data.reviews?.content || [],
          });
        }
      })
      .catch(() => {});

    return () => controller.abort();
  }, [id]);

  const resultParams = new URLSearchParams(
    Object.fromEntries(
      Object.entries(params).filter(
        ([key]) => !["roomTypeId", "ratePlanId"].includes(key),
      ),
    ),
  );
  const propertyCity = data?.property.city;
  if (!resultParams.has("city") && propertyCity) resultParams.set("city", propertyCity);
  const citySlug = destinations.find((item) => item.name === propertyCity)?.slug;
  const back = `/search?${resultParams}`;

  if (loading)
    return <PropertyDetailSkeleton />;

  if (error || !data)
    return (
      <main id="noi-dung-chinh" tabIndex={-1} className="container detail-main">
        <div className="result-notice">
          <Icon name="home" size={38} />
          <h1>Chưa thể xem chỗ nghỉ</h1>
          <p>{error}</p>
          <button
            className="blue-button"
            onClick={() => setRetry((v) => v + 1)}
          >
            Thử lại
          </button>
          <Link href={back}>Quay lại tìm kiếm</Link>
        </div>
      </main>
    );

  const p = data.property;

  const propertyPhotos = data.experience?.photos || [];
  const roomPhotos = data.experience?.rooms.flatMap((room) => room.photos) || [];
  const roomTypePhotos = data.rooms.content
    .filter((r) => r.primaryImageUrl)
    .map((r, i) => ({
      id: 5000 + i,
      url: r.primaryImageUrl!,
      caption: catalogLabel(r.name),
      illustrative: Boolean(r.primaryImageAi),
    }));
  const primaryPhoto = p.primaryImageUrl ? [{
    id: 0,
    url: p.primaryImageUrl,
    caption: catalogLabel(p.name),
    illustrative: Boolean(p.primaryImageAi),
  }] : [];

  const rawPhotos = [...primaryPhoto, ...propertyPhotos, ...roomPhotos, ...roomTypePhotos];
  const galleryPhotos = Array.from(new Map(
    rawPhotos.map((photo) => [photo.url, photo]),
  ).values());
  const amenities = data.experience?.amenities || [];
  const amenityCategories = [...new Set(amenities.map((item) => item.category))];

  const map =
    p.latitude != null &&
    p.longitude != null &&
    Number.isFinite(Number(p.latitude)) &&
    Number.isFinite(Number(p.longitude)) &&
    Math.abs(Number(p.latitude)) <= 90 &&
    Math.abs(Number(p.longitude)) <= 180
      ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${p.latitude},${p.longitude}`)}`
      : null;

  const minPrice =
    data.rooms.content.length > 0
      ? Math.min(...data.rooms.content.map((r) => r.basePrice))
      : 0;

  const destSlug = citySlug;

  const propertyTypeLabel =
    ({
      HOTEL: "Khách sạn",
      HOMESTAY: "Homestay",
      VILLA: "Biệt thự",
      RESORT: "Khu nghỉ dưỡng",
      APARTMENT: "Căn hộ",
    } as Record<string, string>)[p.propertyType] || "Khách sạn";

  const score = reviewsData?.average;
  const reviewCount = reviewsData?.count ?? 0;
  const quotes = reviewsData?.reviews.filter((review) => review.comment?.trim()) || [];

  const scoreNum = (score ?? 0) * 2;
  const scoreStr = score == null ? "—" : scoreNum.toFixed(1).replace(".", ",");
  const scoreBadgeText =
    score == null ? "Chưa có điểm đánh giá" : scoreNum >= 9.0
      ? "Trên cả tuyệt vời"
      : scoreNum >= 8.5
        ? "Tuyệt vời"
        : scoreNum >= 8.0
          ? "Rất tốt"
          : "Hài lòng";

  const filteredRooms = data.rooms.content.filter((room) => {
    if (roomFilter === "all") return true;
    if (roomFilter === "double")
      return /đôi|king|queen|double/i.test(room.name);
    if (roomFilter === "family")
      return /gia đình|family|suite/i.test(room.name);
    return true;
  });

  const scrollTo = (targetId: string) => {
    setActiveSection(targetId);
    const elem = document.getElementById(targetId);
    if (elem) {
      window.history.pushState(null, "", `#${targetId}`);
      elem.focus({ preventScroll: true });
      const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
      elem.scrollIntoView({ behavior: reduced ? "instant" : "smooth" });
    }
  };

  return (
    <>
      {/* 1. TOP SEARCH BAR (BELOW SITE HEADER) */}
      <div className="stay-detail-search-bar">
        <div className="stay-detail-search-inner">
          <StaySearchBar
            key={JSON.stringify(params)}
            defaults={{ ...params, city: p.name || p.city }}
            propertyDestination={{ id, city: p.city, name: p.name }}
            isSticky={true}
            submitLabel="Cập nhật"
          />
        </div>
      </div>

      <main id="noi-dung-chinh" tabIndex={-1} className="container detail-main">
        {/* 2. BREADCRUMBS & ALL HOTELS LINK */}
        <div className="stay-breadcrumbs-row">
          <nav className="stay-breadcrumbs" aria-label="Breadcrumb">
            <Link href="/">Trang chủ</Link>
            <span className="separator">›</span>
            <Link href="/destinations">Điểm đến tại Việt Nam</Link>
            <span className="separator">›</span>
            {destSlug ? <Link href={`/destinations/${destSlug}`}>{p.city}</Link> : <span>{p.city}</span>}
            <span className="separator">›</span>
            <span className="current">Đặt phòng {catalogLabel(p.name)}</span>
          </nav>
          <Link href={back} className="stay-all-hotels-link">
            Xem tất cả khách sạn tại {p.city} ›
          </Link>
        </div>

        {data.experienceUnavailable && (
          <div className="result-notice" role="alert">
            <p>Chưa tải được ảnh và tiện nghi của chỗ nghỉ.</p>
            <button
              className="text-link"
              onClick={() => setRetry((v) => v + 1)}
            >
              Thử lại nội dung chỗ nghỉ
            </button>
          </div>
        )}

        {/* 3. PHOTO MOSAIC HERO */}
        <div className="stay-gallery-wrapper">
          <PhotoGallery
            photos={galleryPhotos}
            groups={data.experience?.rooms.map((room) => ({
              label: catalogLabel(room.name),
              photos: room.photos,
            }))}
            name={catalogLabel(p.name)}
          />
        </div>

        {/* 4. STICKY SUB-NAVIGATION BAR */}
        <nav className="stay-subnav" aria-label="Khám phá chỗ nghỉ">
          <div className="stay-subnav-container">
            <div className="stay-subnav-tabs">
              {propertySections.map(([section, label]) => (
                <a
                  href={`#${section}`}
                  key={section}
                  className={`stay-subnav-link ${activeSection === section ? "active" : ""}`}
                  aria-current={activeSection === section ? "location" : undefined}
                  onClick={(event) => {
                    if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
                    event.preventDefault();
                    scrollTo(section);
                  }}
                >
                  {label}
                </a>
              ))}
            </div>
            <div className="stay-subnav-right">
              {minPrice > 0 && (
                <div className="staynest-subnav-price-wrap">
                  <span className="staynest-subnav-from">từ</span>
                  <span className="staynest-subnav-price">{money(minPrice)}</span>
                </div>
              )}
              <button
                type="button"
                className="staynest-subnav-btn"
                onClick={() => scrollTo("loai-phong")}
              >
                Xem giá
              </button>
              {isScrolledPast && (
                <button
                  type="button"
                  className="stay-subnav-top"
                  onClick={() => window.scrollTo({ top: 0, behavior: "smooth" })}
                  aria-label="Về đầu trang"
                >
                  Về đầu trang ↑
                </button>
              )}
            </div>
          </div>
        </nav>

        {/* 5. OVERVIEW SECTION (2 COLUMNS) */}
        <div className="stay-overview-grid" id="tong-quan" tabIndex={-1}>
          {/* LEFT COLUMN: TITLE, BADGES, HIGHLIGHTS, FACILITIES PREVIEW */}
          <div className="stay-overview-left">
            <div className="stay-property-identity">
              <div className="stay-badges-row">
                <span className="stay-badge-tag stay-type">{propertyTypeLabel}</span>
              </div>
              <div className="stay-title-row">
                <div className="stay-title-group">
                  <h1>
                    {catalogLabel(p.name)}{" "}
                    {p.starRating != null && (
                      <span className="stay-stars" aria-label={`${p.starRating} sao`}>
                        {"★".repeat(p.starRating)}
                      </span>
                    )}
                  </h1>
                  <p className="stay-address-line">
                    <Icon name="pin" size={15} /> {p.address}, {p.city}{" "}
                    {map && (
                      <button
                        type="button"
                        className="stay-map-inline-link"
                        onClick={() => scrollTo("vi-tri")}
                      >
                        - TRÊN BẢN ĐỒ
                      </button>
                    )}
                  </p>
                </div>
                <button
                  type="button"
                  className={`stay-favorite-btn ${favorite ? "active" : ""}`}
                  aria-label={favorite ? "Bỏ lưu vào yêu thích" : "Lưu vào yêu thích"}
                  onClick={() => setFavorite((v) => !v)}
                >
                  <Icon name="heart" size={20} />
                </button>
              </div>
            </div>

            {/* TOP FACILITIES PREVIEW ROW */}
            <div className="stay-facilities-preview-row">
              <div className="stay-facilities-preview-header">
                <span className="stay-facilities-preview-title">Cơ sở vật chất</span>
                <button
                  type="button"
                  className="stay-facilities-more-btn"
                  onClick={() => scrollTo("tien-nghi")}
                >
                  Xem hết ›
                </button>
              </div>
              <div className="stay-facilities-chips">
                {amenities
                  .slice(0, 8)
                  .map((a) => (
                    <span key={a.code} className="stay-facility-chip">
                      <Icon name="check" size={13} /> {a.label}
                    </span>
                  ))}
              </div>
            </div>
          </div>

          {/* RIGHT COLUMN: SCORE BOX, CUSTOMER QUOTES, MAP PREVIEW */}
          <aside className="stay-overview-right">
            {/* SCORE BOX (STAYNEST STYLE) */}
            <div className="staynest-score-card-exact">
              <div className="staynest-score-card-top">
                <div className="staynest-score-badge-exact" aria-label={`${scoreStr} trên 10`}>
                  {scoreStr}
                </div>
                <div className="staynest-score-header-text">
                  <strong className="staynest-score-badge-text">{scoreBadgeText}</strong>
                  <span className="staynest-score-count-text">
                    {reviewCount > 0 ? `${reviewCount} bài đánh giá` : reviewsData ? "Chưa có đánh giá" : "Chưa tải được đánh giá"}
                  </span>
                </div>
                <button
                  type="button"
                  className="staynest-score-view-all"
                  onClick={() => scrollTo("danh-gia")}
                >
                  Xem hết
                </button>
              </div>

              {/* "Khách từng ở đây yêu thích" with scrollable list & Vietnam flag */}
              {quotes.length > 0 && <div className="staynest-guest-love-section">
                <h3 className="staynest-guest-love-title">Khách từng ở đây yêu thích</h3>
                <div className="staynest-guest-love-scrollable">
                  {quotes.map((q) => (
                    <div key={q.id} className="staynest-guest-love-item">
                      <p className="staynest-guest-love-quote">"{q.comment}"</p>
                      <div className="staynest-guest-love-author">
                        <strong className="author-name">{q.author}</strong>

                      </div>
                    </div>
                  ))}
                </div>
              </div>}
            </div>

            {/* MAP CARD ("TRÊN BẢN ĐỒ") EXACT STAYNEST */}
            <div className="staynest-map-card-exact">
              <div className="staynest-map-visual-box">
                {map ? <iframe
                  className="staynest-map-preview"
                  title={`Bản đồ thu nhỏ ${catalogLabel(p.name)}`}
                  src={`https://maps.google.com/maps?q=${encodeURIComponent(`${p.latitude},${p.longitude}`)}&z=15&output=embed`}
                  loading="lazy"
                  referrerPolicy="no-referrer-when-downgrade"
                  tabIndex={-1}
                /> : <span>Chưa có tọa độ bản đồ</span>}
                <button
                  type="button"
                  className="staynest-map-btn-overlay"
                  onClick={() => scrollTo("vi-tri")}
                >
                  TRÊN BẢN ĐỒ
                </button>
              </div>
              <div className="staynest-map-info-body">
                <p>{p.address}, {p.city}</p>
                <button
                  type="button"
                  className="staynest-map-view-near"
                  onClick={() => scrollTo("vi-tri")}
                >
                  Xem vị trí
                </button>
              </div>
            </div>
          </aside>
        </div>

        {/* 6. FACILITIES SECTION ("Cơ sở vật chất & Tiện nghi") */}
        <section className="stay-facilities-section" id="tien-nghi" tabIndex={-1}>
          <div className="stay-section-head">
            <div className="stay-facilities-head-row">
              <div>
                <h2>Tiện nghi và cơ sở vật chất</h2>
                <p>Danh sách tiện nghi nổi bật được cung cấp tại chỗ nghỉ.</p>
              </div>
            </div>
          </div>

          {!amenities.length && <p className="muted-note">{data.experienceUnavailable ? "Chưa tải được tiện nghi." : "Chủ cơ sở chưa bổ sung tiện nghi."}</p>}
          <div className="stay-facilities-grid">
            {amenityCategories.map((category) => {
              const catLabel =
                category === "BASIC"
                  ? "Tiện ích cơ bản"
                  : category === "FACILITY"
                    ? "Cơ sở vật chất & Thư giãn"
                    : category === "SERVICE"
                      ? "Dịch vụ & Lễ tân"
                      : category;
              const catItems = amenities.filter((item) => item.category === category);
              return (
                <div className="stay-facility-group" key={category}>
                  <h3>
                    <Icon name="check" size={18} /> {catLabel}
                  </h3>
                  <ul>
                    {catItems.map((item) => (
                          <li key={item.code}>
                            <Icon name="check" size={14} /> {item.label}
                          </li>
                        ))}
                  </ul>
                </div>
              );
            })}
          </div>
        </section>

        {/* 7. ROOM SELECTION SECTION ("Chọn phòng") */}
        <section id="loai-phong" tabIndex={-1} className="stay-rooms-section">
          <div className="stay-section-head">
            <div>
              <span className="stay-eyebrow">CHỌN NƠI DỪNG CHÂN</span>
              <h2>Chọn phòng</h2>
              <p>Chọn phòng phù hợp với kỳ nghỉ và so sánh các gói giá bên dưới.</p>
            </div>
          </div>

          {/* ROOM FILTER PILLS */}
          <div className="stay-room-filters">
            <button
              type="button"
              className={`stay-filter-pill ${roomFilter === "all" ? "active" : ""}`}
              onClick={() => setRoomFilter("all")}
            >
              Tất cả ({data.rooms.meta.totalElements})
            </button>
            <button
              type="button"
              className={`stay-filter-pill ${roomFilter === "double" ? "active" : ""}`}
              onClick={() => setRoomFilter("double")}
            >
              Phòng đôi
            </button>
            <button
              type="button"
              className={`stay-filter-pill ${roomFilter === "family" ? "active" : ""}`}
              onClick={() => setRoomFilter("family")}
            >
              Phòng gia đình
            </button>
          </div>

          {/* ROOM TABLE HEADER */}

          {filteredRooms.length === 0 && (
            <div className="result-notice">
              <h3>Chưa có loại phòng phù hợp</h3>
              <p>Vui lòng chọn bộ lọc khác hoặc kiểm tra lại ngày lưu trú.</p>
            </div>
          )}

          {filteredRooms.map((room) => (
            <StayRoomCard
              key={`${id}-${page}-${room.id}-${JSON.stringify(params)}`}
              room={room}
              trip={trip}
              content={data.experience?.rooms.find((r) => r.id === room.id)}
              onBook={(rate, qty) => handleDirectBook(room, rate, qty)}
              openingRateId={openingCheckout ? openingRateId : null}
            />
          ))}

          {data.rooms.meta.totalPages > 1 && (
            <div className="pagination">
              <button disabled={page === 0} onClick={() => setPage((v) => v - 1)}>
                Loại phòng trước
              </button>
              <span>
                Trang {page + 1}/{data.rooms.meta.totalPages}
              </span>
              <button
                disabled={page + 1 >= data.rooms.meta.totalPages}
                onClick={() => setPage((v) => v + 1)}
              >
                Loại phòng sau
              </button>
            </div>
          )}
        </section>

        {/* LÀM GÌ ĐI ĐÂU (STAYNEST STYLE) */}
        <section id="lam-gi-di-dau" tabIndex={-1} className="staynest-attractions-section">
          <div className="stay-section-head">
            <div>
              <h2>Làm gì đi đâu gần {catalogLabel(p.name)}</h2>
              <p>Khám phá các điểm tham quan, ẩm thực và trải nghiệm được du khách yêu thích gần chỗ nghỉ.</p>
            </div>
          </div>
          {destSlug ? <Link className="text-link" href={`/destinations/${destSlug}`}>Khám phá {p.city}</Link> : <p className="muted-note">Chưa có dữ liệu điểm tham quan gần chỗ nghỉ.</p>}
        </section>

        {/* 8. ABOUT SECTION ("Về chúng tôi") */}
        <section id="ve-cho-nghi" tabIndex={-1} className="stay-property-about">
          {galleryPhotos[0] && (
            <div className="stay-property-about-photo">
              <StayImage src={galleryPhotos[0].url} name={galleryPhotos[0].caption} ai={galleryPhotos[0].illustrative} />
            </div>
          )}
          <div className="stay-about-text-col">
            <h2>Về chúng tôi</h2>
            <p className="stay-about-description">
              {catalogDescription(p.description) ||
                 "Chủ cơ sở chưa bổ sung mô tả."}
            </p>
          </div>
        </section>

        {/* 9. REVIEWS SECTION */}
        <PropertyReviews propertyId={id} propertyName={catalogLabel(p.name)} />

        {/* 10. LOCATION SECTION (STAYNEST STYLE: NHẬN PHÒNG. KHÁM PHÁ) */}
        <section id="vi-tri" tabIndex={-1} className="staynest-location-explore-section">
          <h2>Vị trí chỗ nghỉ</h2>
          <div className="staynest-location-banner-wrap">
            {map ? (
              <iframe
                className="staynest-explore-map-iframe"
                title={`Bản đồ ${catalogLabel(p.name)}`}
                src={`https://maps.google.com/maps?q=${encodeURIComponent(`${p.latitude},${p.longitude}`)}&z=15&output=embed`}
                loading="lazy"
                referrerPolicy="no-referrer-when-downgrade"
              />
            ) : <div className="staynest-explore-map-placeholder">Chỗ nghỉ chưa bổ sung tọa độ.</div>}
            <div className="staynest-explore-card-overlay">
              <h3 className="staynest-explore-title">{catalogLabel(p.name)}</h3>
              <p className="staynest-explore-subtitle">{p.address}, {p.city}</p>
              {map && <a className="staynest-explore-action-btn" href={map} target="_blank" rel="noopener noreferrer">Mở trên Google Maps ↗</a>}
            </div>
          </div>
        </section>

        {/* 11. POLICIES SECTION (STAYNEST STYLE) */}
        <section id="chinh-sach" tabIndex={-1} className="stay-faqs-section">
          <div className="stay-section-head">
            <div>
              <h2>Quy định của chỗ nghỉ</h2>
              <p>Các chính sách và thông tin hữu ích trong quá trình lưu trú tại chỗ nghỉ.</p>
            </div>
          </div>

          <p>Điều kiện hủy và mức phí, nếu có, được hiển thị theo từng gói giá.</p>
        </section>

        {/* 11. FLOATING SELECTION DRAWER */}
        {selected && (
          <aside className="stay-floating-bottom-bar" aria-live="polite">
            <div className="stay-floating-inner">
              <div className="stay-floating-left">
                <div className="stay-floating-check">✓</div>
                <div>
                  <strong>
                    Đã chọn: {catalogLabel(selected.room.name)} —{" "}
                    {catalogLabel(selected.rate.name)}
                  </strong>
                  <p>
                    {trip ? `${trip.nights} đêm · ${trip.rooms} phòng` : "1 đêm · 1 phòng"}
                  </p>
                </div>
              </div>
              <div className="stay-floating-right">
                <div className="stay-floating-price">
                  <span className="label">Tổng ước tính:</span>
                  <strong>
                    {money(
                      selected.rate.referenceNightlyPrice *
                        (trip?.nights || 1) *
                        (trip?.rooms || 1),
                    )}
                  </strong>
                </div>
                <Link
                  className="stay-floating-cta"
                  href={`/checkout?${new URLSearchParams({
                    ...params,
                    propertyId: String(p.id),
                    roomTypeId: String(selected.room.id),
                    ratePlanId: String(selected.rate.id),
                    draft: selected.draft,
                  })}`}
                >
                  Tiếp tục đặt phòng ›
                </Link>
                <button
                  type="button"
                  className="stay-floating-cancel"
                  onClick={() => setSelected(null)}
                >
                  Bỏ chọn
                </button>
              </div>
            </div>
          </aside>
        )}
      </main>
    </>
  );
}

// ---------------------------------------------------------
// ROOM CARD (WITH RATE PLANS TABLE)
// ---------------------------------------------------------
function StayRoomCard({
  room,
  content,
  trip,
  onBook,
  openingRateId,
}: {
  room: Room;
  content?: RoomContent;
  trip: Trip | null;
  onBook: (rate: Rate, quantity: number) => void;
  openingRateId: number | null;
}) {
  const [data, setData] = useState<{
    rates: Page<Rate>;
    availability: Stock[] | null;
  } | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [page, setPage] = useState(0);
  const [retry, setRetry] = useState(0);
  const [photoIdx, setPhotoIdx] = useState(0);
  const [roomQuantity, setRoomQuantity] = useState(trip?.rooms || 1);
  const [isSaved, setIsSaved] = useState(false);

  const query = new URLSearchParams({
    page: String(page),
    ...(trip ? { from: trip.checkIn, to: trip.checkOut } : {}),
  }).toString();

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError("");
    setData(null);

    getRoomOptions(room.id, query, controller.signal)
      .then(async (response) => {
        const body = await response.json();
        if (!response.ok) throw new Error(body.message);
        if (!controller.signal.aborted) setData(body);
      })
      .catch((cause) => {
        if (!controller.signal.aborted && cause.name !== "AbortError")
          setError(cause.message || "Chưa tải được gói giá.");
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, [room.id, query, retry]);

  const capacity =
    !trip ||
    (room.maxAdults * (roomQuantity || trip.rooms) >= trip.adults &&
      room.maxChildren * (roomQuantity || trip.rooms) >= trip.children);

  const dates = trip
    ? Array.from({ length: trip.nights }, (_, i) =>
        new Date(Date.parse(trip.checkIn) + i * 86400000)
          .toISOString()
          .slice(0, 10),
      )
    : [];

  const enough =
    !trip ||
    !data?.availability ||
    dates.every((date) =>
      data.availability!.some(
        (day) =>
          day.roomTypeId === room.id &&
          day.stayDate === date &&
          day.roomsAvailable >= (roomQuantity || trip.rooms),
      ),
    );

  const canSelect = capacity && enough;

  const roomPhotos = content?.photos?.length
    ? content.photos
    : room.primaryImageUrl
      ? [{ id: room.id, url: room.primaryImageUrl, caption: catalogLabel(room.name), illustrative: Boolean(room.primaryImageAi) }]
      : [];

  const displayPhotos = roomPhotos;
  const activePhoto = displayPhotos[photoIdx % displayPhotos.length];

  return (
    <article className="stay-room-card staynest-room-card-exact">
      <div className="stay-room-card-inner staynest-room-inner-3col">
        {/* COL 1: ROOM PHOTO, SPECS, TAGS, AMENITIES */}
        <div className="stay-room-left staynest-room-col-specs">
          <div className="staynest-room-photo-box">
            <StayImage
              src={activePhoto?.url}
              name={activePhoto?.caption ?? catalogLabel(room.name)}
              ai={activePhoto?.illustrative}
            />
            {displayPhotos.length > 1 && (
              <>
                <button
                  type="button"
                  className="staynest-room-nav-btn prev"
                  aria-label="Ảnh phòng trước"
                  onClick={(e) => {
                    e.stopPropagation();
                    setPhotoIdx((v) => (v - 1 + displayPhotos.length) % displayPhotos.length);
                  }}
                >
                  ‹
                </button>
                <button
                  type="button"
                  className="staynest-room-nav-btn next"
                  aria-label="Ảnh phòng sau"
                  onClick={(e) => {
                    e.stopPropagation();
                    setPhotoIdx((v) => (v + 1) % displayPhotos.length);
                  }}
                >
                  ›
                </button>
              </>
            )}
            {activePhoto && (
            <span className="staynest-room-photo-badge">
              {(photoIdx % displayPhotos.length) + 1}/{displayPhotos.length}
            </span>
            )}
          </div>

          <DetailDialog
            label="Xem ảnh và chi tiết phòng ›"
            title={catalogLabel(room.name)}
          >
            <div className="room-detail-facts">
              <PhotoGallery
                photos={displayPhotos}
                name={catalogLabel(room.name)}
              />
              <RoomFacts content={content} />
              <p>
                {catalogDescription(room.description) ||
                  "Phòng nghỉ tiện nghi, thoáng mát với đầy đủ trang thiết bị tiêu chuẩn."}
              </p>
              <dl>
                <div>
                  <dt>Sức chứa mỗi phòng</dt>
                  <dd>
                    {room.maxAdults} người lớn · {room.maxChildren} trẻ em
                  </dd>
                </div>
                <div>
                  <dt>Giá cơ bản mỗi đêm</dt>
                  <dd>{money(room.basePrice)}</dd>
                </div>
              </dl>
            </div>
          </DetailDialog>

          <h3 className="stay-room-title">{catalogLabel(room.name)}</h3>

          <div className="stay-room-chips">
            {content?.areaSqm != null && <span className="stay-chip">{content.areaSqm} m²</span>}
            <span className="stay-chip"><Icon name="people" size={13} /> Tối đa {room.maxAdults} người lớn</span>
            {content?.bedCount != null && (
              <span className="stay-chip"><Icon name="bed" size={13} /> {content.bedCount} {content.bedType?.toLowerCase() || "giường"}</span>
            )}
          </div>

          <ul className="stay-room-features-list staynest-2col-amenities">
            {content?.amenities.map((amenity) => <li key={amenity.code}><Icon name="check" size={13} /> {amenity.label}</li>)}
            {content?.viewDescription && <li><Icon name="check" size={13} /> {content.viewDescription}</li>}
          </ul>
        </div>

        {/* COL 2 & COL 3: RATE PLANS TABLE (BENEFITS & DIRECT BOOKING ACTION) */}
        <div className="stay-room-right staynest-rates-container">
          {loading && (
            <LoadingCards message="Đang kiểm tra gói giá và phòng trống…" count={1} />
          )}

          {error && (
            <div role="alert" className="stay-room-alert">
              <p>{error}</p>
              <button type="button" className="outline-button" onClick={() => setRetry((value) => value + 1)}>
                Thử lại gói giá
              </button>
            </div>
          )}

          {!loading && data && (
            <>
              {data.rates.content.length === 0 && (
                <p className="stay-room-empty">Chưa có gói giá được công khai.</p>
              )}

              <div className="stay-rate-plans-table staynest-rates-table">
                {data.rates.content.map((rate) => {

                  return (
                    <div key={rate.id} className="stay-rate-row staynest-rate-row-exact">
                      {/* COL 2: BENEFITS & CONDITIONS */}
                      <div className="rate-col-benefits staynest-rate-col-benefits">
                        <div className="staynest-domestic-offer">
                          Ưu đãi trong nước <span className="info-circle">ⓘ</span>
                        </div>

                        <div className="staynest-rate-guests-row">
                          <Icon name="people" size={16} />
                          <strong>{trip?.adults || room.maxAdults} người lớn</strong>
                        </div>

                        <div className="staynest-rate-kid-green">
                          Trẻ có thể ở <strong>MIỄN PHÍ!</strong>
                        </div>

                        <div className="staynest-benefits-checklist">
                          {rate.isRefundable ? (
                            <div className="stay-benefit-item refundable">
                              <Icon name="check" size={14} />
                              <span>Miễn phí hủy trước {rate.cancellationPolicy.freeCancelBeforeHours}h nhận phòng</span>
                            </div>
                          ) : (
                            <div className="stay-benefit-item nonrefundable">
                              Không hoàn tiền khi hủy
                            </div>
                          )}

                          <div className="stay-benefit-item instant-pay">
                            <Icon name="check" size={14} /> Đặt và thanh toán trực tuyến ngay
                          </div>
                        </div>

                        <DetailDialog
                          label="Xem chi tiết và chính sách hủy ›"
                          title={`Điều kiện gói ${catalogLabel(rate.name)}`}
                        >
                          <h3>
                            {rate.isRefundable
                              ? "Chính sách hoàn hủy"
                              : "Gói không hoàn tiền"}
                          </h3>
                          <p>
                            {rate.isRefundable
                              ? `Miễn phí hủy trước giờ nhận phòng ${rate.cancellationPolicy.freeCancelBeforeHours} giờ. Sau mốc đó phạt ${rate.cancellationPolicy.penaltyPercent}%.`
                              : "Không được hoàn tiền khi hủy sau khi đã xác nhận theo điều kiện gói này."}
                          </p>
                          <p>
                            Chính sách cụ thể được chốt vào đơn khi tạo. Xem hạn miễn phí và số tiền trong đơn trước khi thanh toán.
                          </p>
                        </DetailDialog>
                      </div>

                      {/* COL 3: PRICE & DIRECT BOOKING ACTION */}
                      <div className="rate-col-price staynest-rate-col-pricing">
                        {/* TOP ROW: ROOM QUANTITY SELECT + HEART + BIG BLUE "Đặt" BUTTON */}
                        <div className="staynest-action-top-row">
                          <div className="staynest-qty-select-wrap">
                            <select
                              value={roomQuantity}
                              onChange={(e) => setRoomQuantity(Number(e.target.value))}
                              className="staynest-qty-select"
                              aria-label="Số lượng phòng"
                            >
                              {[1, 2, 3, 4, 5].map((num) => (
                                <option key={num} value={num}>
                                  {num} phòng
                                </option>
                              ))}
                            </select>
                          </div>

                          <button
                            type="button"
                            className={`staynest-heart-action-btn ${isSaved ? "active" : ""}`}
                            aria-label="Lưu phòng yêu thích"
                            onClick={() => setIsSaved(!isSaved)}
                          >
                            <Icon name="heart" size={18} />
                          </button>

                          <button
                            type="button"
                            className="staynest-direct-book-btn"
                            disabled={openingRateId !== null || !canSelect || rate.roomTypeId !== room.id}
                            aria-busy={openingRateId === rate.id}
                            onClick={() => onBook(rate, roomQuantity)}
                          >
                            {openingRateId === rate.id ? "Đang mở…" : "Đặt"}
                          </button>
                        </div>

                        {/* PRICE DETAILS (STAYNEST STYLE) */}
                        <div className="staynest-rate-price-block">
                          <div className="staynest-huge-nightly-price">
                            {money(rate.referenceNightlyPrice)}
                          </div>

                          <div className="staynest-tax-note-line">
                            Giá tham khảo mỗi phòng / đêm
                          </div>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>

              {data.rates.meta.totalPages > 1 && (
                <nav className="pagination" aria-label={`Gói giá của ${catalogLabel(room.name)}`}>
                  <button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</button>
                  <span>{page + 1} / {data.rates.meta.totalPages}</span>
                  <button disabled={page + 1 >= data.rates.meta.totalPages} onClick={() => setPage((value) => value + 1)}>Trang sau</button>
                </nav>
              )}
            </>
          )}
        </div>
      </div>
    </article>
  );
}
