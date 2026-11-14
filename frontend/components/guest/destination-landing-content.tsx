"use client";

import { useState, useRef, useEffect } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { StaySearchBar } from "../shared/stay-search-bar";
import { DestinationTopStays } from "./destination-top-stays";
import { AgodaSearchLoadingModal } from "./agoda-search-loading-modal";
import { dateInVietnam } from "../shared/search-form";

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

  const [calendarOpen, setCalendarOpen] = useState(true);
  const [calendarTriggerKey, setCalendarTriggerKey] = useState(1);
  const [loadingModal, setLoadingModal] = useState(false);

  // Sticky state: changes from Image 2 to Image 3 when user scrolls down
  const [isSticky, setIsSticky] = useState(false);

  useEffect(() => {
    const handleScroll = () => {
      if (!heroSearchRef.current) return;
      const rect = heroSearchRef.current.getBoundingClientRect();
      // When the search bar reaches or passes the top of the viewport
      setIsSticky(rect.top <= 10);
    };

    window.addEventListener("scroll", handleScroll, { passive: true });
    handleScroll();
    return () => window.removeEventListener("scroll", handleScroll);
  }, []);

  // When clicking "Kiểm tra lượng phòng trống" on a hotel card:
  const handleCheckRooms = () => {
    // Keep the destination city name so it searches all stays in that destination like Agoda
    setSearchCity(destination.name);
    setCalendarTriggerKey(Date.now());
    setCalendarOpen(true);

    if (!isSticky && heroSearchRef.current) {
      heroSearchRef.current.scrollIntoView({ behavior: "smooth", block: "center" });
    }
  };

  // When submitting the search form:
  const handleFormSubmit = () => {
    setLoadingModal(true);
    const params = new URLSearchParams({
      city: (searchCity || destination.name).trim(),
      checkIn,
      checkOut,
      adults: String(adults),
      children: String(childrenCount),
      rooms: String(rooms),
    });

    // Always navigate to the search results page matching Agoda (Image 1 & 2)
    const target = `/search?${params.toString()}`;

    // Agoda loading delay to display the parachute modal
    setTimeout(() => {
      router.push(target);
    }, 850);
  };

  return (
    <>
      {/* STICKY BAR AT TOP (IMAGE 3 - NỀN XANH TÍM THAN ĐẬM KHI CUỘN XUỐNG DƯỚI) */}
      {isSticky && (
        <div className="agoda-sticky-header">
          <div className="agoda-sticky-inner">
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
              calendarTriggerKey={calendarTriggerKey}
              onSubmit={handleFormSubmit}
              isSticky={true}
            />
          </div>
        </div>
      )}

      <main id="noi-dung-chinh" tabIndex={-1} className="destination-landing">
        {/* HERO SECTION MATCHING AGODA (IMAGE 2) */}
        <section
          className={`destination-landing-hero photo-${destination.image} dest-hero-agoda`}
        >
          <div className="container dest-hero-inner">
            <nav aria-label="Đường dẫn" className="dest-breadcrumb">
              <Link href="/">Trang chủ</Link>
              <span>/</span>
              <span>{destination.name}</span>
            </nav>

            <div className="dest-hero-content">
              <h1 className="dest-hero-title">Khách sạn và nơi để ở tại {destination.name}</h1>
              <p className="dest-hero-subtitle">
                Tìm kiếm để so sánh giá cả và khám phá ưu đãi tuyệt vời có miễn phí hủy
              </p>
            </div>

            {/* BỘ LỌC TÌM KIẾM TRÊN HERO (IMAGE 2 - 1 DÒNG TRẮNG, NÚT TÌM BÊN PHẢI) */}
            <div className="agoda-hero-search-wrapper" ref={heroSearchRef}>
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
                calendarTriggerKey={calendarTriggerKey}
                onSubmit={handleFormSubmit}
                isSticky={false}
              />
            </div>
          </div>
        </section>

        {/* 10 KHÁCH SẠN TỐT NHẤT SECTION (MATCHING AGODA LAYOUT) */}
        <DestinationTopStays
          cityName={destination.name}
          onCheckRooms={handleCheckRooms}
        />

        {/* FOOTER NOTE */}
        <div className="container destination-landing-note">
          <p>
            Ảnh điểm đến mang tính minh họa. Giá và phòng trống phụ thuộc ngày ở, số phòng và số
            khách bạn chọn.
          </p>
          <Link href="/image-credits">Nguồn ảnh & giấy phép</Link>
        </div>
      </main>

      {/* AGODA PARACHUTE SEARCH LOADING MODAL */}
      <AgodaSearchLoadingModal open={loadingModal} />
    </>
  );
}
