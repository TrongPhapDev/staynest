"use client";

import { useEffect, useState, useMemo } from "react";
import { Icon } from "../shared/icon";
import { StayImage } from "../shared/stay-image";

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

export function DestinationTopStays({
  cityName,
  onCheckRooms,
}: {
  cityName: string;
  onCheckRooms: (propertyName: string, propertyId?: number) => void;
}) {
  const [properties, setProperties] = useState<PropertyTopItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  // Filters
  const [starFilters, setStarFilters] = useState<number[]>([]);
  const [minRatingFilter, setMinRatingFilter] = useState<number | null>(null);
  const [sortBy, setSortBy] = useState<"featured" | "price_asc" | "rating_desc">("featured");

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");

    fetch(`/api/v1/public/properties/top?city=${encodeURIComponent(cityName)}&limit=10`)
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
  }, [cityName]);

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
        if (minRatingFilter !== null) {
          const rating = p.reviewRating || 0;
          if (rating < minRatingFilter) return false;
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
  }, [properties, starFilters, minRatingFilter, sortBy]);

  return (
    <section className="dest-top-section container" id="top-khach-san">
      <h2 className="dest-top-heading">10 khách sạn tốt nhất ở {cityName}</h2>

      <div className="dest-top-layout">
        {/* SIDEBAR BỘ LỌC (CỘT TRÁI) */}
        <aside className="dest-sidebar-filter">
          <div className="dest-filter-card">
            <h3>Đánh giá sao</h3>
            <div className="dest-filter-options">
              {[5, 4, 3, 2, 1].map((star) => (
                <label key={star} className="dest-checkbox-label">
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

          <div className="dest-filter-card">
            <h3>Điểm đánh giá</h3>
            <div className="dest-filter-options">
              {[
                { min: 9, label: "Trên cả tuyệt vời 9+" },
                { min: 8, label: "Rất tốt 8+" },
                { min: 7, label: "Tốt 7+" },
                { min: 6, label: "Dễ chịu 6+" },
              ].map((item) => (
                <label key={item.min} className="dest-checkbox-label">
                  <input
                    type="checkbox"
                    checked={minRatingFilter === item.min}
                    onChange={() =>
                      setMinRatingFilter(minRatingFilter === item.min ? null : item.min)
                    }
                  />
                  <span>{item.label}</span>
                </label>
              ))}
            </div>
          </div>
        </aside>

        {/* NỘI DUNG CHÍNH (CỘT PHẢI) */}
        <div className="dest-main-content">
          {/* 2 Ô THÔNG TIN NHANH */}
          <div className="dest-info-boxes">
            <div className="dest-info-card">
              <h4>Thông tin nhanh về {cityName}</h4>
              <p>
                {cityName === "Vũng Tàu" ? (
                  <>
                    Vũng Tàu là thành phố biển nổi tiếng được thành lập từ <strong>thế kỷ 17</strong>, nằm cách
                    Thành phố Hồ Chí Minh khoảng <strong>120 km</strong>. Nơi đây thu hút du khách bởi sự
                    kết hợp giữa các bãi biển đẹp, di tích lịch sử và hệ thống lưu trú đa dạng có
                    thể dễ dàng đặt qua <strong>StayNest</strong>.
                  </>
                ) : (
                  <>
                    {cityName} là điểm đến du lịch nổi tiếng được yêu thích bởi cảnh quan thiên nhiên
                    tuyệt đẹp, khí hậu trong lành và ẩm thực phong phú. Nơi đây thu hút du khách nhờ hệ
                    thống lưu trú đa dạng, từ các khách sạn ven biển, resort cao cấp đến homestay ấm cúng,
                    dễ dàng đặt chỗ trên StayNest.
                  </>
                )}
              </p>
            </div>

            <div className="dest-info-card">
              <h4>Key Points</h4>
              <ul>
                {cityName === "Vũng Tàu" ? (
                  <>
                    <li>
                      Thời điểm du lịch lý tưởng nhất là từ <strong>tháng 11 đến tháng 4</strong> hàng năm nhờ thời tiết nắng đẹp và biển lặng.
                    </li>
                    <li>
                      Các biểu tượng kiến trúc tiêu biểu bao gồm <strong>Tượng Chúa Kitô Vua</strong> cao 32m và <strong>Ngọn Hải Đăng Vũng Tàu</strong> từ thế kỷ 19.
                    </li>
                    <li>
                      Điểm đến giải trí đa dạng với <strong>Bãi Trước, Bãi Sau, Công viên Hồ Mây</strong> và <strong>Bảo tàng Vũ khí Cổ</strong>.
                    </li>
                    <li>
                      Phương tiện di chuyển linh hoạt gồm thuê xe máy (100.000 - 200.000 VNĐ/ngày), taxi hoặc xe ôm công nghệ Grab.
                    </li>
                    <li>
                      Ẩm thực đặc trưng nổi tiếng với các món <strong>hải sản tươi sống</strong> tại các nhà hàng như Ốc Tự Nhiên 2 hoặc Vạn Chài.
                    </li>
                    <li>
                      Du khách có thể sử dụng <strong>StayNest</strong> để tìm kiếm và so sánh các lựa chọn lưu trú từ khách sạn giá rẻ đến resort sang trọng.
                    </li>
                    <li>
                      Các hoạt động ngoài trời phổ biến bao gồm <strong>trekking</strong> tại Núi Nhỏ, Núi Lớn, lướt sóng, lặn biển và chèo thuyền kayak.
                    </li>
                    <li>
                      Lễ hội đặc sắc nhất là <strong>Lễ hội Nghinh Ông</strong> diễn ra vào tháng 8 âm lịch hàng năm.
                    </li>
                  </>
                ) : (
                  <>
                    <li>
                      <strong>Thời điểm lý tưởng:</strong> Thời tiết đẹp nhất quanh năm, đặc biệt là các
                      tháng nắng ráo thích hợp nghỉ dưỡng và khám phá.
                    </li>
                    <li>
                      <strong>Điểm check-in biểu tượng:</strong> Các danh lam thắng cảnh,
                      bãi biển ngắm hoàng hôn và chợ đêm sầm uất.
                    </li>
                    <li>
                      <strong>Ẩm thực đặc sắc:</strong> Đặc sản địa phương tươi ngon tại các nhà
                      hàng và khu chợ ẩm thực truyền thống.
                    </li>
                    <li>
                      <strong>Trải nghiệm đáng nhớ:</strong> Dạo phố thưởng ngoạn phong cảnh, khám phá di sản
                      hoặc thư giãn tại các cơ sở lưu trú tiện nghi.
                    </li>
                  </>
                )}
              </ul>
            </div>
          </div>

          {/* THANH TABS SẮP XẾP */}
          <div className="dest-sort-tabs">
            <button
              type="button"
              className={sortBy === "featured" ? "active" : ""}
              onClick={() => setSortBy("featured")}
            >
              Lựa chọn hàng đầu của chúng tôi
            </button>
            <button
              type="button"
              className={sortBy === "price_asc" ? "active" : ""}
              onClick={() => setSortBy("price_asc")}
            >
              Giá thấp nhất trước
            </button>
            <button
              type="button"
              className={sortBy === "rating_desc" ? "active" : ""}
              onClick={() => setSortBy("rating_desc")}
            >
              Được đánh giá tốt nhất
            </button>
          </div>

          {/* DANH SÁCH KHÁCH SẠN */}
          {loading ? (
            <div className="dest-loading-skeleton">
              <p>Đang tìm những khách sạn tuyệt nhất tại {cityName}…</p>
            </div>
          ) : error ? (
            <div className="dest-error-box">
              <p>{error}</p>
            </div>
          ) : filteredProperties.length === 0 ? (
            <div className="dest-empty-box">
              <p>Không tìm thấy chỗ nghỉ nào phù hợp với bộ lọc hiện tại.</p>
            </div>
          ) : (
            <div className="dest-stays-list">
              {filteredProperties.map((p) => {
                const rating = p.reviewRating ? Number(p.reviewRating).toFixed(1) : null;
                const ratingLabel =
                  !rating
                    ? "Chưa có đánh giá"
                    : Number(rating) >= 9
                    ? "Trên cả tuyệt vời"
                    : Number(rating) >= 8
                    ? "Rất tốt"
                    : Number(rating) >= 7
                    ? "Tốt"
                    : "Hài lòng";

                return (
                  <article className="dest-stay-card" key={p.id}>
                    {/* KHỐI ẢNH BÊN TRÁI */}
                    <div className="dest-stay-gallery">
                      <StayImage
                        src={p.primaryImageUrl}
                        name={p.name}
                        ai={p.primaryImageAi}
                      />
                      <span className="dest-badge-promo">Ưu đãi độc quyền</span>
                      <button
                        type="button"
                        className="dest-gallery-more"
                        onClick={() => onCheckRooms(p.name, p.id)}
                      >
                        Xem hết
                      </button>
                    </div>

                    {/* KHỐI NỘI DUNG Ở GIỮA */}
                    <div className="dest-stay-details">
                      <div className="dest-stay-header">
                        <h3>{p.name}</h3>
                        {p.starRating ? (
                          <div className="dest-stars" title={`${p.starRating} sao`}>
                            {"★".repeat(p.starRating)}
                          </div>
                        ) : null}
                      </div>

                      <div className="dest-stay-location">
                        <Icon name="building" size={14} />
                        <span>{p.address}</span>
                        <span className="dest-view-map">• Xem trên bản đồ</span>
                      </div>

                      <div className="dest-stay-amenities">
                        {(p.amenities && p.amenities.length > 0
                          ? p.amenities
                          : ["Miễn phí Wi-Fi", "Đỗ xe miễn phí", "Điều hòa nhiệt độ"]
                        ).map((amenity, idx) => (
                          <span key={idx} className="dest-amenity-tag">
                            {amenity}
                          </span>
                        ))}
                      </div>

                      {p.highlightReview ? (
                        <blockquote className="dest-stay-quote">
                          &ldquo;{p.highlightReview}&rdquo;
                        </blockquote>
                      ) : (
                        <p className="dest-stay-intro">
                          Không gian lưu trú tiện nghi, sạch sẽ, vị trí thuận tiện để khám phá trọn
                          vẹn {cityName}.
                        </p>
                      )}
                    </div>

                    {/* KHỐI GIÁ & HÀNH ĐỘNG BÊN PHẢI */}
                    <div className="dest-stay-action-col">
                      <div className="dest-review-summary">
                        {rating ? (
                          <>
                            <div>
                              <strong>{ratingLabel}</strong>
                              <small>{p.reviewCount} nhận xét</small>
                            </div>
                            <span className="dest-rating-score">{rating}</span>
                          </>
                        ) : (
                          <div>
                            <strong>Mới trên StayNest</strong>
                            <small>Đang đón khách</small>
                          </div>
                        )}
                      </div>

                      <div className="dest-price-box">
                        <span className="dest-price-label">Giá trung bình mỗi đêm</span>
                        <div className="dest-price-value">
                          {p.minPrice > 0 ? money(p.minPrice) : "Từ 350.000 ₫"}
                        </div>
                      </div>

                      <button
                        type="button"
                        className="dest-btn-check-rooms"
                        onClick={() => onCheckRooms(p.name, p.id)}
                      >
                        Kiểm tra lượng phòng trống
                      </button>
                    </div>
                  </article>
                );
              })}
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
