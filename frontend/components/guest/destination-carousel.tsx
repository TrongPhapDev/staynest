"use client";

import { useRef, useState, useEffect } from "react";
import Link from "next/link";
import { Icon } from "../shared/icon";

export interface DestinationItem {
  slug: string;
  name: string;
  image: string;
  text: string;
  description?: string;
  countText?: string;
}

export function DestinationCarousel({
  items,
}: {
  items: DestinationItem[];
}) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const [canScrollLeft, setCanScrollLeft] = useState(false);
  const [canScrollRight, setCanScrollRight] = useState(true);

  const checkScroll = () => {
    const el = scrollRef.current;
    if (!el) return;
    setCanScrollLeft(el.scrollLeft > 5);
    setCanScrollRight(el.scrollLeft + el.clientWidth < el.scrollWidth - 5);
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
  }, []);

  const scroll = (direction: "left" | "right") => {
    const el = scrollRef.current;
    if (!el) return;
    const cards = el.querySelectorAll("a");
    const step = cards.length > 1
      ? cards[1].offsetLeft - cards[0].offsetLeft
      : el.clientWidth;
    const distance = step * Math.max(1, Math.floor(el.clientWidth / step) - 1);
    const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    el.scrollBy({
      left: direction === "left" ? -distance : distance,
      behavior: reducedMotion ? "instant" : "smooth",
    });
  };

  return (
    <div className="destination-carousel-wrapper">
      {canScrollLeft && (
        <button
          type="button"
          className="carousel-nav-btn carousel-nav-prev"
          aria-label="Xem trước"
          onClick={() => scroll("left")}
        >
          <Icon name="chevron" size={16} />
        </button>
      )}

      <div className="destination-carousel-track" ref={scrollRef}>
        {items.map((d) => (
          <Link
            href={`/destinations/${d.slug}`}
            className="destination-card"
            key={d.slug}
          >
            <div
              className={`destination-photo photo-${d.image}`}
              role="img"
              aria-label={`Điểm đến du lịch ${d.name}`}
            />
            <h3>{d.name}</h3>
            <p>{d.text}</p>
          </Link>
        ))}
      </div>

      {canScrollRight && (
        <button
          type="button"
          className="carousel-nav-btn carousel-nav-next"
          aria-label="Xem tiếp"
          onClick={() => scroll("right")}
        >
          <Icon name="chevron" size={16} />
        </button>
      )}
    </div>
  );
}

