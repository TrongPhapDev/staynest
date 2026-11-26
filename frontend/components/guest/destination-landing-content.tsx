"use client";

import { useState, useRef, useEffect, useMemo } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { StaySearchBar } from "../shared/stay-search-bar";
import { DestinationTopStays, PropertyTopItem } from "./destination-top-stays";
import { StayImage } from "../shared/stay-image";
import { PropertyHorizontalCarousel } from "./property-horizontal-carousel";
import { dateInVietnam } from "../shared/search-form";
import { getDestinationDetails } from "../../lib/shared/destination-details";
import { destinations } from "../../lib/shared/destinations";

export interface DestinationData {
  slug: string;
  name: string;
  image: string;
  text: string;
  description: string;
}

export function DestinationLandingContent({
  destination,
}: {
  destination: DestinationData;
}) {
  const router = useRouter();
  const heroSearchRef = useRef<HTMLDivElement>(null);

  // Form states
  const [searchCity, setSearchCity] = useState(destination.name);
  const [checkIn, setCheckIn] = useState(() => dateInVietnam(1));
  const [checkOut, setCheckOut] = useState(() => dateInVietnam(2));
  const [adults, setAdults] = useState(2);
  const [childrenCount, setChildrenCount] = useState(0);
  const [rooms, setRooms] = useState(1);

  // Calendar closed initially so it doesn't pop up and block the UI
  const [calendarOpen, setCalendarOpen] = useState(false);
  const [calendarTriggerKey, setCalendarTriggerKey] = useState(0);

  // Top properties data
  const [properties, setProperties] = useState<PropertyTopItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  // Sticky search bar on scroll
  const [isSticky, setIsSticky] = useState(false);
  // FAQs open state
  const [openFaq, setOpenFaq] = useState<number | null>(0);

  useEffect(() => {
    const handleScroll = () => {
      if (!heroSearchRef.current) return;
      const rect = heroSearchRef.current.getBoundingClientRect();
      setIsSticky(rect.bottom <= 0);
    };

    window.addEventListener("scroll", handleScroll, { passive: true });
    handleScroll();
    return () => window.removeEventListener("scroll", handleScroll);
  }, []);

  const details = useMemo(
    () => getDestinationDetails(destination.slug, destination.name),
    [destination.slug, destination.name]
  );

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");

    fetch(`/api/v1/public/properties/top?city=${encodeURIComponent(destination.name)}&limit=20`)
      .then(async (res) => {
        const body = await res.json();
        if (!res.ok) throw new Error(body.message || "Chưa tải được danh sách chỗ nghỉ");
        return (body.data || []) as PropertyTopItem[];
      })
      .then((data) => {
        if (active) setProperties(data);
      })
      .catch((err) => {
        if (active) setError(err.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [destination.name]);

  function checkRooms(propertyId?: number) {
    if (propertyId) {
      router.push(
        `/properties/${propertyId}?city=${encodeURIComponent(destination.name)}&checkIn=${checkIn}&checkOut=${checkOut}&adults=${adults}&children=${childrenCount}&rooms=${rooms}`
      );
    } else {
      setCalendarOpen(true);
      setCalendarTriggerKey((v) => v + 1);
      heroSearchRef.current?.scrollIntoView({ behavior: "smooth" });
    }
  }

  // Slices for carousels
  const bestStays = useMemo(() => {
    return [...properties].sort((a, b) => (b.reviewRating || 0) - (a.reviewRating || 0));
  }, [properties]);

  const cheapestStays = useMemo(() => {
    return [...properties].sort((a, b) => (a.minPrice || 0) - (b.minPrice || 0));
  }, [properties]);

  const fourStarStays = useMemo(() => {
    const list = properties.filter((p) => p.starRating === 4);
    return list.length > 0 ? list : properties.slice(0, 6);
  }, [properties]);

  const fiveStarStays = useMemo(() => {
    const list = properties.filter((p) => p.starRating === 5);
    return list.length > 0 ? list : properties.slice(0, 6);
  }, [properties]);

  const vacationRentals = useMemo(() => {
    const list = properties.filter(
      (p) => p.propertyType === "HOMESTAY" || p.propertyType === "VILLA"
    );
    return list.length > 0 ? list : properties;
  }, [properties]);

  const otherDestinations = useMemo(() => {
    return destinations.filter((d) => d.slug !== destination.slug);
  }, [destination.slug]);

  return (
    <>
      {/* STICKY DARK NAVY SEARCH STRIP ON SCROLL */}
      {isSticky && (
        <div className="staynest-dest-search-bar-strip sticky-docked">
          <div className="container staynest-dest-search-container">
            <StaySearchBar
              city={searchCity}
              onCityChange={(c) => setSearchCity(c)}
              checkIn={checkIn}
              checkOut={checkOut}
              onDatesChange={(inDate, outDate) => {
                setCheckIn(inDate);
                setCheckOut(outDate);
                setCalendarOpen(false);
              }}
              adults={adults}
              onAdultsChange={setAdults}
              childrenCount={childrenCount}
              onChildrenChange={setChildrenCount}
              rooms={rooms}
              onRoomsChange={setRooms}
              calendarOpen={isSticky ? calendarOpen : false}
              onCalendarOpenChange={setCalendarOpen}
              calendarTriggerKey={isSticky ? calendarTriggerKey : undefined}
              onSearchSubmit={(params) => router.push(`/search?${params}`)}
              isSticky={true}
              submitLabel="TÌM"
            />
          </div>
        </div>
      )}

      {/* STAYNEST SCENIC HERO BANNER WITH FLOATING SEARCH */}
      <section className={`staynest-dest-hero-banner photo-${destination.image}`}>
        <div className="staynest-dest-hero-overlay">
          <div className="container staynest-dest-hero-inner">
            <h1 className="staynest-dest-hero-title">
              Khách sạn và nơi để ở tại {destination.name}
            </h1>
            <p className="staynest-dest-hero-sub">
              Tìm kiếm để so sánh giá cả và khám phá ưu đãi tuyệt vời có miễn phí hủy
            </p>

            <div className="staynest-dest-hero-search-box" ref={heroSearchRef}>
              <StaySearchBar
                city={searchCity}
                onCityChange={(c) => setSearchCity(c)}
                checkIn={checkIn}
                checkOut={checkOut}
                onDatesChange={(inDate, outDate) => {
                  setCheckIn(inDate);
                  setCheckOut(outDate);
                  setCalendarOpen(false);
                }}
                adults={adults}
                onAdultsChange={setAdults}
                childrenCount={childrenCount}
                onChildrenChange={setChildrenCount}
                rooms={rooms}
                onRoomsChange={setRooms}
                calendarOpen={!isSticky ? calendarOpen : false}
                onCalendarOpenChange={setCalendarOpen}
                calendarTriggerKey={!isSticky ? calendarTriggerKey : undefined}
                onSearchSubmit={(params) => router.push(`/search?${params}`)}
                isSticky={false}
                submitLabel="TÌM"
              />
            </div>
          </div>
        </div>
      </section>

      <main id="noi-dung-chinh" tabIndex={-1} className="staynest-destination-page-wrap">
        {/* 2. TOP 10 STAYS + SIDEBAR FILTERS + STATS TABLE + EXPLORE AREAS */}
        <DestinationTopStays
          cityName={destination.name}
          properties={properties}
          details={details}
          loading={loading}
          error={error}
          searchDates={{ checkIn, checkOut, adults, rooms }}
          onCheckRooms={checkRooms}
        />

        {/* 3. HORIZONTAL CAROUSELS */}
        <div className="container staynest-carousels-container">
          <PropertyHorizontalCarousel
            title={`Khách sạn & chỗ ở tốt nhất tại ${destination.name}`}
            properties={bestStays}
            searchDates={{ checkIn, checkOut, adults, rooms }}
            cityName={destination.name}
          />

          <PropertyHorizontalCarousel
            title={`Khách sạn rẻ nhất tại ${destination.name}`}
            properties={cheapestStays}
            searchDates={{ checkIn, checkOut, adults, rooms }}
            cityName={destination.name}
          />

          <PropertyHorizontalCarousel
            title={`Khách sạn 4 sao ở ${destination.name}`}
            properties={fourStarStays}
            searchDates={{ checkIn, checkOut, adults, rooms }}
            cityName={destination.name}
          />

          <PropertyHorizontalCarousel
            title={`Khách sạn 5 sao ở ${destination.name}`}
            properties={fiveStarStays}
            searchDates={{ checkIn, checkOut, adults, rooms }}
            cityName={destination.name}
          />

          {/* 4. FAQS ACCORDION */}
          <section className="staynest-dest-faqs-section">
            <h2 className="staynest-section-title">Các câu hỏi thường gặp</h2>
            <div className="staynest-faqs-layout">
              {/* Left Accordion */}
              <div className="staynest-faqs-accordion">
                {details.faqs.map((faq, idx) => {
                  const isOpen = openFaq === idx;
                  return (
                    <div
                      key={idx}
                      className={`staynest-faq-item ${isOpen ? "open" : ""}`}
                    >
                      <button
                        type="button"
                        className="staynest-faq-trigger"
                        onClick={() => setOpenFaq(isOpen ? null : idx)}
                        aria-expanded={isOpen}
                      >
                        <span className="staynest-faq-q">{faq.question}</span>
                        <span className="staynest-faq-chevron">{isOpen ? "▲" : "▼"}</span>
                      </button>
                      {isOpen && (
                        <div className="staynest-faq-answer">
                          <p>{faq.answer}</p>
                        </div>
                      )}
                    </div>
                  );
                })}
                <button
                  type="button"
                  className="staynest-faq-more-btn"
                  onClick={() => setOpenFaq(0)}
                >
                  Hiện thêm câu hỏi ⌵
                </button>
              </div>

              {/* Right Media Card */}
              <div className="staynest-faqs-media-card">
                <div className="staynest-faq-img-box">
                  <StayImage src={properties[0]?.primaryImageUrl} name={destination.name} ai={properties[0]?.primaryImageAi} />
                </div>
                <button
                  type="button"
                  onClick={() => checkRooms()}
                  className="staynest-faq-check-btn"
                >
                  Kiểm tra lượng phòng trống & giá
                </button>
              </div>
            </div>
          </section>

          {/* 5. VACATION RENTALS CAROUSEL */}
          <PropertyHorizontalCarousel
            title="Khám phá thêm nhà cho thuê du lịch"
            properties={vacationRentals}
            searchDates={{ checkIn, checkOut, adults, rooms }}
            cityName={destination.name}
          />

          {/* 6. OTHER FAMOUS DESTINATIONS */}
          <section className="staynest-dest-other-places-section">
            <h2 className="staynest-section-title">Các điểm đến nổi tiếng khác ở Việt Nam</h2>
            <div className="staynest-other-dest-grid">
              {otherDestinations.map((d, idx) => (
                <Link
                  key={idx}
                  href={`/destinations/${d.slug}`}
                  className="staynest-other-dest-item"
                >
                  <span className="dest-name">{d.name}</span>
                </Link>
              ))}
            </div>
          </section>

          {/* 7. TRAVEL GUIDE ARTICLES */}
          <section className="staynest-dest-travel-guides-section">
            <h2 className="staynest-section-title">Kinh nghiệm du lịch {destination.name}</h2>
            <div className="staynest-travel-articles">
              {details.travelGuides.map((guide, idx) => (
                <article key={idx} className="staynest-travel-article">
                  <h3 className="staynest-article-title">{guide.title}</h3>
                  {guide.paragraphs.map((p, pIdx) => (
                    <p key={pIdx} className="staynest-article-p">
                      {p}
                    </p>
                  ))}
                </article>
              ))}
            </div>
          </section>
        </div>
      </main>
    </>
  );
}
