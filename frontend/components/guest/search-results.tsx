"use client";

import { catalogLabel } from "../../lib/shared/catalog-label";
import { searchProperties } from "../../lib/guest/api/catalog";
import type { SearchResultsPage as Page, SearchResultsProperty } from "../../types/shared/catalog";

import { useEffect, useState, useMemo, useTransition } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { SearchLoading } from "./search-loading";
import { StayImage } from "../shared/stay-image";
import { Icon } from "../shared/icon";

const money = (value: number) =>
  new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(value);

// Backend Property.PropertyType enum: HOTEL, HOMESTAY, RESORT, VILLA
const PROPERTY_TYPES = [
  { value: "HOTEL", label: "Khách sạn" },
  { value: "HOMESTAY", label: "Homestay" },
  { value: "RESORT", label: "Khu nghỉ dưỡng" },
  { value: "VILLA", label: "Biệt thự nghỉ dưỡng" },
];

const STAR_LEVELS = [5, 4, 3, 2, 1];

export function SearchResults({ params }: { params: Record<string, string> }) {
  const router = useRouter();
  const [data, setData] = useState<Page | null>(null);
  const [error, setError] = useState("");
  const [completedRequest, setCompletedRequest] = useState("");
  const [updatingQuery, startQueryUpdate] = useTransition();
  const [reload, setReload] = useState(0);
  const [filtersOpen, setFiltersOpen] = useState(false);
  const [textFilter, setTextFilter] = useState("");
  const [onlyAvailable, setOnlyAvailable] = useState(false);
  const [favorites, setFavorites] = useState<Record<number, boolean>>({});

  // Price range slider state
  const [sliderMax, setSliderMax] = useState<number>(() => {
    return params.maxTotalPrice ? Number(params.maxTotalPrice) : 20000000;
  });

  const activeFilters = [
    "propertyType",
    "minTotalPrice",
    "maxTotalPrice",
    "starRating",
  ].filter((key) => params[key]);

  const sort = params.sort || "totalPrice,asc";

  const query = new URLSearchParams({
    ...params,
    size: "20",
    sort,
  }).toString();
  const requestKey = `${reload}:${query}`;
  const loading = updatingQuery || completedRequest !== requestKey;

  useEffect(() => {
    const controller = new AbortController();
    setError("");
    searchProperties(query, controller.signal)
      .then(async (response) => {
        const body = await response.json();
        if (!response.ok)
          throw new Error(
            body.message || "Chưa thể tải chỗ nghỉ. Vui lòng thử lại.",
          );
        if (!controller.signal.aborted) setData(body.data);
      })
      .catch((cause) => {
        if (!controller.signal.aborted && cause.name !== "AbortError") {
          setData(null);
          setError(cause.message);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setCompletedRequest(requestKey);
      });
    return () => controller.abort();
  }, [query, requestKey]);

  function updateResults(next: URLSearchParams) {
    startQueryUpdate(() => router.push(`/search?${next}`));
  }

  function filter(name: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(name, value);
    else next.delete(name);
    next.delete("page");
    updateResults(next);
  }

  function toggleStar(star: number) {
    const current = params.starRating;
    if (current === String(star)) {
      filter("starRating", "");
    } else {
      filter("starRating", String(star));
    }
  }

  function togglePropertyType(type: string) {
    const current = params.propertyType;
    if (current === type) {
      filter("propertyType", "");
    } else {
      filter("propertyType", type);
    }
  }

  function clearFilters() {
    const next = new URLSearchParams(params);
    [
      "propertyType",
      "minTotalPrice",
      "maxTotalPrice",
      "starRating",
      "page",
    ].forEach((key) => next.delete(key));
    setOnlyAvailable(false);
    setTextFilter("");
    setSliderMax(20000000);
    updateResults(next);
  }

  function onSliderChange(e: React.ChangeEvent<HTMLInputElement>) {
    const val = Number(e.target.value);
    setSliderMax(val);
  }

  function onSliderCommit() {
    if (sliderMax >= 20000000) {
      filter("maxTotalPrice", "");
    } else {
      filter("maxTotalPrice", String(sliderMax));
    }
  }

  function toggleFavorite(id: number, e: React.MouseEvent) {
    e.preventDefault();
    e.stopPropagation();
    setFavorites((prev) => ({ ...prev, [id]: !prev[id] }));
  }



  const filteredList = useMemo(() => {
    return (data?.content || []).filter((item: SearchResultsProperty) => {
      if (textFilter.trim()) {
        const q = textFilter.trim().toLocaleLowerCase("vi-VN");
        if (!catalogLabel(item.name).toLocaleLowerCase("vi-VN").includes(q)) return false;
      }
      if (onlyAvailable) {
        if (item.minRoomsAvailable <= 0) return false;
      }
      return true;
    });
  }, [data?.content, textFilter, onlyAvailable]);

  const city = params.city || "Việt Nam";

  // Quy đổi điểm 5 sao của backend sang thang điểm 10 chuẩn StayNest
  const getStayNestScore = (rating: number) => {
    const score10 = Math.min(10, Math.max(1, rating * 2));
    return score10.toFixed(1).replace(".", ",");
  };

  const getScoreVerdict = (rating10: number) => {
    if (rating10 >= 9.0) return "Trên cả tuyệt vời";
    if (rating10 >= 8.5) return "Tuyệt vời";
    if (rating10 >= 8.0) return "Rất tốt";
    if (rating10 >= 7.0) return "Hài lòng";
    return "Được";
  };

  return (
    <div className="results-layout staynest-results-layout">
      {/* Mobile filter drawer trigger */}
      <button
        className="mobile-filter-toggle"
        aria-expanded={filtersOpen}
        aria-controls="search-filters"
        onClick={() => setFiltersOpen((value) => !value)}
      >
        <Icon name="filter" size={19} /> Bộ lọc
        {activeFilters.length ? ` (${activeFilters.length})` : ""}
        <Icon name="chevron" size={16} />
      </button>

      {/* CỘT BỘ LỌC BÊN TRÁI (THEO CHUẨN STAYNEST) */}
      <aside
        id="search-filters"
        className={`filter-panel staynest-sidebar ${filtersOpen ? "filters-open" : ""}`}
      >
        {/* StayNest Map Card */}
        <div className="staynest-map-card">
          <div className="staynest-map-graphic">
            <div className="staynest-map-pin-anchor">
              <div className="staynest-map-red-pin">
                <div className="staynest-map-pin-dot" />
              </div>
            </div>
            <a
              className="staynest-map-floating-btn"
              href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(city)}`}
              target="_blank"
              rel="noreferrer"
            >
              <span>Xem vị trí</span>
            </a>
          </div>
        </div>

        {/* Lọc theo tên chỗ nghỉ trên trang */}
        <div className="staynest-filter-group staynest-search-box-group">
          <h3 className="staynest-filter-title">Lọc theo tên trên trang này</h3>
          <div className="staynest-search-input-wrap">
            <Icon name="search" size={16} className="staynest-search-icon" />
            <input
              id="search-current-page"
              type="search"
              placeholder={`Căn hộ, khách sạn tại ${city}...`}
              value={textFilter}
              onChange={(event) => setTextFilter(event.target.value)}
              aria-label="Lọc chỗ nghỉ theo tên"
            />
          </div>
        </div>

        {/* Khoảng giá mỗi đêm */}
        <div className="staynest-filter-group">
          <h3 className="staynest-filter-title">Giá mỗi đêm</h3>
          <div className="staynest-price-boxes-row">
            <div className="staynest-price-box">
              <span className="staynest-price-box-label">TỐI THIỂU</span>
              <span className="staynest-price-box-val">₫ 0</span>
            </div>
            <span className="staynest-price-box-dash">–</span>
            <div className="staynest-price-box">
              <span className="staynest-price-box-label">TỐI ĐA</span>
              <span className="staynest-price-box-val">
                {sliderMax >= 20000000 ? "₫ 20.000.000+" : `₫ ${sliderMax.toLocaleString("vi-VN")}`}
              </span>
            </div>
          </div>
          <div className="staynest-price-range-sub">
            Khoảng giá: từ 0 ₫ đến {sliderMax >= 20000000 ? "Không giới hạn" : `${sliderMax.toLocaleString("vi-VN")} ₫`}
          </div>
          <div className="staynest-slider-track-wrap">
            <input
              type="range"
              min="200000"
              max="20000000"
              step="100000"
              value={sliderMax}
              onChange={onSliderChange}
              onMouseUp={onSliderCommit}
              onTouchEnd={onSliderCommit}
              className="staynest-range-slider"
              aria-label="Khoảng giá mỗi đêm"
            />
          </div>
        </div>

        {/* Nút xóa bộ lọc */}
        {(activeFilters.length > 0 || onlyAvailable || textFilter) && (
          <div className="staynest-filter-group staynest-clear-wrap">
            <button className="staynest-clear-filters-link" onClick={clearFilters}>
              Xóa tất cả bộ lọc
            </button>
          </div>
        )}

        {/* Xếp hạng sao */}
        <div className="staynest-filter-group">
          <h3 className="staynest-filter-title">Xếp hạng sao</h3>
          <div className="staynest-checkbox-list">
            {STAR_LEVELS.map((star) => {
              const isChecked = params.starRating === String(star);
              return (
                <label key={star} className="staynest-checkbox-item">
                  <input
                    type="checkbox"
                    checked={isChecked}
                    onChange={() => toggleStar(star)}
                  />
                  <span className="staynest-custom-checkbox" />
                  <span className="staynest-checkbox-label">
                    <span className="staynest-stars-gold">
                      {"★".repeat(star)}
                    </span>
                    <span className="staynest-star-count-text">({star} sao)</span>
                  </span>
                </label>
              );
            })}
          </div>
        </div>

        {/* Loại hình nơi ở */}
        <div className="staynest-filter-group">
          <h3 className="staynest-filter-title">Loại hình nơi ở</h3>
          <div className="staynest-checkbox-list">
            {PROPERTY_TYPES.map((type) => {
              const isChecked = params.propertyType === type.value;
              return (
                <label key={type.value} className="staynest-checkbox-item">
                  <input
                    type="checkbox"
                    checked={isChecked}
                    onChange={() => togglePropertyType(type.value)}
                  />
                  <span className="staynest-custom-checkbox" />
                  <span className="staynest-checkbox-label">{type.label}</span>
                </label>
              );
            })}
          </div>
        </div>

        {/* Tình trạng phòng */}
        <div className="staynest-filter-group">
          <h3 className="staynest-filter-title">Tình trạng phòng</h3>
          <div className="staynest-checkbox-list">
            <label className="staynest-checkbox-item">
              <input
                type="checkbox"
                checked={onlyAvailable}
                onChange={(e) => setOnlyAvailable(e.target.checked)}
              />
              <span className="staynest-custom-checkbox" />
              <span className="staynest-checkbox-label">Chỉ hiện chỗ nghỉ còn phòng</span>
            </label>
          </div>
        </div>
      </aside>

      {/* CỘT NỘI DUNG KẾT QUẢ BÊN PHẢI (CHUẨN STAYNEST COMPACT) */}
      <section
        className="results-content staynest-results-content"
        aria-live="polite"
        aria-busy={loading}
      >
        {/* Header đếm số lượng cơ sở lưu trú + Dropdown sắp xếp */}
        <div className="staynest-results-header-row">
          <h1 className="staynest-results-heading">
            {data && !loading ? (
              <>
                <span className="staynest-count-bold">{data.meta.totalElements.toLocaleString("vi-VN")}</span> cơ sở lưu trú ở {city}
              </>
            ) : (
              `Chỗ nghỉ tại ${city}`
            )}
          </h1>
          <div className="staynest-sort-dropdown-box">
            <label htmlFor="staynest-sort-select">Sắp xếp theo:</label>
            <select
              id="staynest-sort-select"
              aria-label="Sắp xếp kết quả"
              value={sort}
              onChange={(e) => filter("sort", e.target.value)}
            >
              <option value="totalPrice,asc">Giá thấp nhất trước</option>
              <option value="reviewRating,desc">Đánh giá cao nhất trước</option>
            </select>
          </div>
        </div>

        {/* Active Filter Chips */}
        {activeFilters.length > 0 && (
          <div className="filter-chips staynest-active-chips" aria-label="Bộ lọc đang áp dụng">
            {activeFilters.map((key) => {
              let label = params[key];
              if (key === "starRating") label = `${params.starRating} sao`;
              if (key === "propertyType") {
                const found = PROPERTY_TYPES.find((p) => p.value === params[key]);
                if (found) label = found.label;
              }
              if (key === "maxTotalPrice") label = `Giá tối đa ₫ ${Number(params[key]).toLocaleString("vi-VN")}`;
              return (
                <button
                  key={key}
                  onClick={() => filter(key, "")}
                  aria-label={`Bỏ bộ lọc ${key}`}
                >
                  {label} <span aria-hidden="true">×</span>
                </button>
              );
            })}
          </div>
        )}

        {/* Loading skeleton */}
        {loading && (
          <div className="search-skeletons" role="status">
            {!completedRequest && <SearchLoading
              key={query}
              city={params.city}
              checkIn={params.checkIn}
              checkOut={params.checkOut}
            />}
            <p>{completedRequest ? "Đang cập nhật kết quả…" : "Đang kiểm tra phòng trống và giá…"}</p>
            {[1, 2, 3].map((value) => (
              <div className="skeleton-card" key={value} aria-hidden="true">
                <div />
                <span>
                  <i />
                  <i />
                  <i />
                </span>
              </div>
            ))}
          </div>
        )}

        {/* Lỗi tải */}
        {!loading && error && (
          <div className="result-notice">
            <Icon name="search" size={38} />
            <h2>Chưa thể tải kết quả</h2>
            <p>{error}</p>
            <button
              onClick={() => setReload((v) => v + 1)}
              className="blue-button"
            >
              Thử lại
            </button>
            <Link href="/">Quay về trang chủ</Link>
          </div>
        )}

        {/* Không tìm thấy kết quả */}
        {!loading && data && filteredList.length === 0 && (
          <div className="result-notice">
            <Icon name="calendar" size={38} />
            <h2>Chưa tìm thấy chỗ nghỉ phù hợp</h2>
            <p>Thử đổi ngày ở hoặc điều chỉnh bộ lọc cho chuyến đi của bạn.</p>
            <Link
              className="blue-button"
              href={`/?city=${encodeURIComponent(params.city || "")}#tim-phong`}
            >
              Thay đổi tìm kiếm
            </Link>
          </div>
        )}

        {/* DANH SÁCH THẺ CHỖ NGHỈ CHUẨN STAYNEST (CHIỀU CAO GỌN GÀNG, HIỂN THỊ ĐƯỢC NHIỀU THẺ) */}
        {!loading &&
          filteredList.map((item) => {
            const targetUrl = `/properties/${item.id}?${new URLSearchParams({
              ...params,
              roomTypeId: String(item.roomTypeId),
              ratePlanId: String(item.ratePlanId),
            })}`;

            const isFav = !!favorites[item.id];
            const isSoldOut = item.minRoomsAvailable <= 0;
            const nights = item.nights || 1;
            const rooms = item.quantity || 1;
            const nightlyPrice = Math.round(Number(item.totalPrice) / nights / rooms);

            // Review score
            const hasReviews = item.reviewRating != null && item.reviewCount && item.reviewCount > 0;
            const rawRating = item.reviewRating ? Number(item.reviewRating) : null;
            const staynestScoreStr = rawRating ? getStayNestScore(rawRating) : null;
            const staynestScoreNum = rawRating ? Math.min(10, Math.max(1, rawRating * 2)) : 0;
            const reviewComment = item.latestReviewComment?.trim();

            return (
              <article className="stay-result-card staynest-hotel-card" key={item.id}>
                <Link href={targetUrl} className="staynest-card-click-wrapper">
                  <div className="stay-card-main-grid staynest-card-grid">
                    {/* CỘT 1: ẢNH + NÚT CHUYỂN ẢNH TRÁI / PHẢI + NÚT TIM + BỘ ĐẾM 1/5 */}
                    <div className="stay-result-gallery staynest-card-photo-box">
                      <StayImage
                        src={item.primaryImageUrl}
                        name={catalogLabel(item.name)}
                        ai={item.primaryImageAi}
                      />

                      {/* Badge trên ảnh */}
                      {item.starRating != null && item.starRating >= 4 ? (
                        <span className="staynest-photo-top-badge">
                          ★ {item.starRating} sao
                        </span>
                      ) : null}

                      {/* Nút yêu thích góc trên phải */}
                      <button
                        type="button"
                        className={`staynest-heart-btn ${isFav ? "is-fav" : ""}`}
                        onClick={(e) => toggleFavorite(item.id, e)}
                        aria-label="Thêm vào danh sách yêu thích"
                      >
                        <Icon name="heart" size={16} />
                      </button>

                      {/* Overlay hết phòng nếu minRoomsAvailable <= 0 */}
                      {isSoldOut && (
                        <div className="staynest-photo-soldout-overlay">
                          <span>HẾT PHÒNG</span>
                        </div>
                      )}
                    </div>

                    {/* CỘT 2: THÔNG TIN CHI TIẾT (BỐ CỤC CHẶT CHẼ, GỌN GÀNG CHUẨN STAYNEST) */}
                    <div className="stay-result-info staynest-card-info-col">
                      {/* Tên khách sạn */}
                      <h2 className="stay-result-name staynest-card-title">
                        {catalogLabel(item.name)}
                      </h2>

                      {/* Sao xếp hạng */}
                      {item.starRating != null && item.starRating > 0 && (
                        <div className="staynest-card-stars" aria-label={`${item.starRating} sao`}>
                          {"★".repeat(item.starRating)}
                        </div>
                      )}

                      {/* Dòng vị trí StayNest */}
                      <div className="staynest-card-location-row">
                        <Icon name="pin" size={12} className="staynest-pin-icon" />
                        <span className="staynest-location-anchor-blue">
                          {city}
                        </span>
                      </div>

                      {/* Dòng huy hiệu: Chỉ còn X phòng + Đang được đặt nhiều */}
                      <div className="staynest-badges-inline-row">
                        {item.minRoomsAvailable > 0 && item.minRoomsAvailable <= 5 ? (
                          <span className="staynest-urgency-badge-solid">
                            Chỉ còn {item.minRoomsAvailable} phòng
                          </span>
                        ) : !isSoldOut ? (
                          <span className="staynest-available-badge-compact">
                            <Icon name="check" size={11} /> Còn phòng
                          </span>
                        ) : null}
                      </div>

                      {/* Tiện ích / Nhận xét khách hàng */}
                      {reviewComment && (
                      <div className="staynest-customer-review-line">
                        <Icon name="message" size={12} className="staynest-quote-chat-icon" />
                        <span className="staynest-quote-text">&ldquo;{reviewComment}&rdquo;</span>
                      </div>
                      )}
                    </div>

                    {/* CỘT 3: ĐÁNH GIÁ (TRÊN) & GIÁ ĐỎ LỚN (DƯỚI) - KHÔNG CÓ NÚT THỪA */}
                    <div className="stay-result-price-col staynest-card-price-col">
                      {/* Hộp điểm đánh giá StayNest */}
                      <div className="staynest-review-score-box">
                        {hasReviews && staynestScoreStr ? (
                          <>
                            <div className="staynest-score-badge">
                              {staynestScoreStr}
                            </div>
                            <div className="staynest-score-text-wrap">
                              <span className="staynest-score-verdict">
                                {getScoreVerdict(staynestScoreNum)}
                              </span>
                              <span className="staynest-score-count">
                                {item.reviewCount} đánh giá
                              </span>
                            </div>
                          </>
                        ) : (
                          <>
                            <div className="staynest-score-badge staynest-score-new">
                              —
                            </div>
                            <div className="staynest-score-text-wrap">
                              <span className="staynest-score-verdict">Chưa có điểm đánh giá</span>
                              <span className="staynest-score-count">Chưa có đánh giá</span>
                            </div>
                          </>
                        )}
                      </div>

                      {/* Khối giá thực tế */}
                      {isSoldOut ? (
                        <div className="staynest-soldout-banner-compact">
                          Đã bán hết vào ngày chọn!
                        </div>
                      ) : (
                        <div className="staynest-pricing-and-cta">
                          <div className="staynest-price-meta-text">
                            Trung bình mỗi phòng / đêm
                          </div>

                          {/* Giá đỏ đậm nổi bật */}
                          <div className="staynest-nightly-price-row">
                            <span className="staynest-nightly-price-value">
                              {nightlyPrice.toLocaleString("vi-VN")} ₫
                            </span>
                          </div>
                        </div>
                      )}
                    </div>
                  </div>
                </Link>
              </article>
            );
          })}

        {/* Phân trang */}
        {!loading && data && data.meta.totalPages > 1 && (
          <div className="pagination">
            <button
              disabled={data.meta.page === 0}
              onClick={() => {
                const next = new URLSearchParams(params);
                next.set("page", String(data.meta.page - 1));
                updateResults(next);
              }}
            >
              Trang trước
            </button>
            <span>
              Trang {data.meta.page + 1} / {data.meta.totalPages}
            </span>
            <button
              disabled={data.meta.page + 1 >= data.meta.totalPages}
              onClick={() => {
                const next = new URLSearchParams(params);
                next.set("page", String(data.meta.page + 1));
                updateResults(next);
              }}
            >
              Trang sau
            </button>
          </div>
        )}
      </section>
    </div>
  );
}
