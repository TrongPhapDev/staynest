"use client";

import { dateInVietnam } from "../shared/search-form";

export const propertySections = [
  ["tong-quan", "Tổng quan"],
  ["loai-phong", "Phòng nghỉ"],
  ["lam-gi-di-dau", "Làm gì đi đâu"],
  ["tien-nghi", "Cơ sở vật chất"],
  ["danh-gia", "Đánh giá"],
  ["vi-tri", "Vị trí"],
  ["chinh-sach", "Chính sách"],
] as const;

export type PropertyMeta = { page: number; totalPages: number; totalElements: number };
export type PropertyPage<T> = { meta: PropertyMeta; content: T[] };

export type PropertyTrip = {
  checkIn: string;
  checkOut: string;
  adults: number;
  children: number;
  rooms: number;
  nights: number;
};

export interface PropertyReviewItem {
  id: number;
  author: string;
  rating: number;
  comment: string;
  createdAt: string;
  checkIn?: string;
  checkOut?: string;
}

export const formatVndMoney = (value: number) =>
  new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(value);

export function readPropertyTrip(params: Record<string, string>): PropertyTrip | null {
  const { checkIn, checkOut } = params;
  if (
    ![checkIn, checkOut].every(
      (value) =>
        /^\d{4}-\d{2}-\d{2}$/.test(value || "") &&
        !Number.isNaN(Date.parse(value)) &&
        new Date(value).toISOString().slice(0, 10) === value,
    )
  ) {
    return null;
  }
  const nights = (Date.parse(checkOut) - Date.parse(checkIn)) / 86400000;
  const adults = Number(params.adults);
  const children = Number(params.children || 0);
  const rooms = Number(params.rooms);
  if (
    checkIn < dateInVietnam() ||
    checkIn > dateInVietnam(365) ||
    nights < 1 ||
    nights > 30 ||
    !Number.isInteger(adults) ||
    adults < 1 ||
    !Number.isInteger(children) ||
    children < 0 ||
    !Number.isInteger(rooms) ||
    rooms < 1 ||
    rooms > 10
  ) {
    return null;
  }
  return { checkIn, checkOut, adults, children, rooms, nights };
}

export function PropertyDetailSkeleton() {
  return (
    <>
      <div className="stay-detail-search-bar staynest-skel-search-bar">
        <div className="stay-detail-search-inner">
          <div className="staynest-skel-dock">
            <div className="staynest-skel-dock-col city" />
            <div className="staynest-skel-dock-col dates" />
            <div className="staynest-skel-dock-col guests" />
            <div className="staynest-skel-dock-col btn" />
          </div>
        </div>
      </div>

      <main
        id="noi-dung-chinh"
        tabIndex={-1}
        className="container detail-main staynest-detail-skeleton-wrap"
        aria-busy="true"
        aria-label="Đang tải chỗ nghỉ"
      >
        <div className="staynest-skel-breadcrumbs">
          <div className="staynest-skel-shimmer" style={{ width: "260px", height: "14px", borderRadius: "4px" }} />
          <div className="staynest-skel-shimmer" style={{ width: "170px", height: "14px", borderRadius: "4px" }} />
        </div>

        <div className="staynest-skel-gallery">
          <div className="staynest-skel-shimmer staynest-skel-hero" />
          <div className="staynest-skel-shimmer" />
          <div className="staynest-skel-shimmer" />
          <div className="staynest-skel-shimmer" />
          <div className="staynest-skel-shimmer" />
          <div className="staynest-skel-shimmer" />
          <div className="staynest-skel-shimmer" />
        </div>

        <div className="staynest-skel-shimmer staynest-skel-subnav" />

        <div className="staynest-skel-overview-grid">
          <div className="staynest-skel-overview-left">
            <div className="staynest-skel-identity-box">
              <div className="staynest-skel-badges">
                <div className="staynest-skel-shimmer" style={{ width: "190px", height: "24px", borderRadius: "12px" }} />
                <div className="staynest-skel-shimmer" style={{ width: "120px", height: "24px", borderRadius: "12px" }} />
              </div>
              <div className="staynest-skel-shimmer" style={{ width: "65%", height: "30px", borderRadius: "6px", margin: "14px 0 10px" }} />
              <div className="staynest-skel-shimmer" style={{ width: "45%", height: "16px", borderRadius: "4px" }} />
            </div>

            <div className="staynest-skel-shimmer staynest-skel-highlights" />
            <div className="staynest-skel-shimmer staynest-skel-facilities" />
          </div>

          <div className="staynest-skel-overview-right">
            <div className="staynest-skel-shimmer staynest-skel-score-card" />
            <div className="staynest-skel-shimmer staynest-skel-map-card" />
          </div>
        </div>

        <div className="staynest-skel-shimmer staynest-skel-room-card" />
      </main>
    </>
  );
}
