"use client";
import { catalogLabel } from "../../lib/shared/catalog-label";
import { searchProperties } from "../../lib/guest/api/catalog";
import type {
  SearchResultsProperty as Property,
  SearchResultsPage as Page,
} from "../../types/shared/catalog";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { SearchLoading } from "./search-loading";
import { StayImage } from "../shared/stay-image";
import { Icon } from "../shared/icon";
import { displayDate } from "../shared/trip-ui";

const money = (value: number) =>
  new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(value);

function getReviewLabel(score: number | null | undefined) {
  if (!score) return "Rất tốt";
  if (score >= 9) return "Trên cả tuyệt vời";
  if (score >= 8) return "Tuyệt vời";
  if (score >= 7) return "Rất tốt";
  return "Hài lòng";
}

export function SearchResults({ params }: { params: Record<string, string> }) {
  const router = useRouter();
  const [data, setData] = useState<Page | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [reload, setReload] = useState(0);
  const [expanded, setExpanded] = useState<number | null>(null);
  const [filtersOpen, setFiltersOpen] = useState(false);
  const [budgetError, setBudgetError] = useState("");
  const [textFilter, setTextFilter] = useState("");
  const [onlyAvailable, setOnlyAvailable] = useState(true);
  const [popularFilters, setPopularFilters] = useState<string[]>([]);
  const filterLabels: Record<string, string> = {
    propertyType:
      (
        {
          HOTEL: "Khách sạn",
          HOMESTAY: "Homestay",
          VILLA: "Biệt thự",
          RESORT: "Khu nghỉ dưỡng",
        } as Record<string, string>
      )[params.propertyType] || params.propertyType,
    minTotalPrice: `Từ ${money(Number(params.minTotalPrice))}`,
    maxTotalPrice: `Đến ${money(Number(params.maxTotalPrice))}`,
    starRating: `${params.starRating} sao`,
  };
  const activeFilters = [
    "propertyType",
    "minTotalPrice",
    "maxTotalPrice",
    "starRating",
  ].filter((key) => params[key]);
  const sort =
    params.sort === "reviewRating,desc"
      ? "reviewRating,desc"
      : "totalPrice,asc";
  const sortLabel =
    sort === "reviewRating,desc"
      ? "Đánh giá cao nhất trước"
      : "Giá thấp nhất trước";
  const query = new URLSearchParams({
    ...params,
    size: "10",
    sort,
  }).toString();
  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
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
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [query, reload]);
  function filter(name: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(name, value);
    else next.delete(name);
    next.delete("page");
    router.push(`/search?${next}`);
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
    router.push(`/search?${next}`);
  }
  function applyBudget(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const lower = String(form.get("minTotalPrice") || "").trim();
    const upper = String(form.get("maxTotalPrice") || "").trim();
    if (
      [lower, upper].some(
        (value) => value !== "" && !/^\d{1,18}$/.test(value),
      ) ||
      (lower !== "" && upper !== "" && BigInt(lower) > BigInt(upper))
    ) {
      setBudgetError(
        "Nhập giá nguyên đồng không âm; giá tối thiểu không được lớn hơn giá tối đa.",
      );
      return;
    }
    setBudgetError("");
    const next = new URLSearchParams(params);
    for (const [key, value] of [
      ["minTotalPrice", lower],
      ["maxTotalPrice", upper],
    ]) {
      if (value !== "") next.set(key, value);
      else next.delete(key);
    }
    next.delete("page");
    router.push(`/search?${next}`);
  }
  const filteredList = (data?.content || []).filter((item) => {
    if (textFilter.trim()) {
      const q = textFilter.toLowerCase();
      if (!item.name.toLowerCase().includes(q)) return false;
    }
    if (onlyAvailable && item.minRoomsAvailable <= 0) return false;
    return true;
  });

  return (
    <div className="results-layout">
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
      <aside
        id="search-filters"
        className={`filter-panel ${filtersOpen ? "filters-open" : ""}`}
      >
        {/* CARD BẢN ĐỒ AGODA (IMAGE 1) */}
        <div className="agoda-search-map-card">
          <div className="agoda-search-map-pin">📍</div>
          <button
            type="button"
            className="agoda-search-map-btn"
            onClick={() => {
              window.open(
                `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(params.city || "Vũng Tàu")}`,
                "_blank",
                "noopener,noreferrer",
              );
            }}
          >
            XEM VỊ TRÍ
          </button>
        </div>

        {/* TÌM KIẾM VĂN BẢN (IMAGE 1) */}
        <div className="agoda-sidebar-block">
          <span className="agoda-sidebar-label">Tìm kiếm văn bản</span>
          <div className="agoda-sidebar-input-box">
            <Icon name="search" size={16} />
            <input
              type="text"
              placeholder="Nhập tên chỗ nghỉ..."
              value={textFilter}
              onChange={(e) => setTextFilter(e.target.value)}
            />
          </div>
        </div>

        {activeFilters.length > 0 && (
          <button className="text-link clear-filters" onClick={clearFilters}>
            Xóa tất cả bộ lọc
          </button>
        )}

        <details className="budget-range" open>
          <summary>Giá mỗi đêm (VND)</summary>
          <form
            key={`${params.minTotalPrice}-${params.maxTotalPrice}`}
            onSubmit={applyBudget}
          >
            <label>
              Tối thiểu (VND)
              <input
                name="minTotalPrice"
                inputMode="numeric"
                maxLength={18}
                defaultValue={params.minTotalPrice || ""}
                placeholder="0 ₫"
              />
            </label>
            <label>
              Tối đa (VND)
              <input
                name="maxTotalPrice"
                inputMode="numeric"
                maxLength={18}
                defaultValue={params.maxTotalPrice || ""}
                placeholder="Không giới hạn"
              />
            </label>
            {budgetError && (
              <p role="alert" className="form-error">
                {budgetError}
              </p>
            )}
            <button className="outline-button" type="submit">
              Áp dụng khoảng giá
            </button>
          </form>
        </details>

        {/* BỘ LỌC PHỔ BIẾN CHO THÀNH PHỐ (IMAGE 1) */}
        <div className="agoda-sidebar-block" style={{ marginTop: "18px" }}>
          <span className="agoda-sidebar-label">
            Bộ lọc phổ biến cho {params.city || "Vũng Tàu"}
          </span>
          <div className="agoda-sidebar-checkbox-list">
            {[
              "Hủy miễn phí",
              "Máy pha trà/cà phê",
              "Điều hòa",
              "Được phép đưa thú cưng vào phòng",
              "Bồn tắm",
              "Truy cập Internet",
              "Ban công/sân hiên",
              "Nhà hàng",
            ].map((label) => (
              <label className="agoda-checkbox-item" key={label}>
                <input
                  type="checkbox"
                  checked={popularFilters.includes(label)}
                  onChange={(e) => {
                    if (e.target.checked) setPopularFilters((p) => [...p, label]);
                    else setPopularFilters((p) => p.filter((x) => x !== label));
                  }}
                />
                <span>{label}</span>
              </label>
            ))}
          </div>
        </div>

        {/* TÌNH TRẠNG PHÒNG TRỐNG */}
        <div className="agoda-sidebar-block">
          <span className="agoda-sidebar-label">Tình trạng phòng trống</span>
          <label className="agoda-checkbox-item">
            <input
              type="checkbox"
              checked={onlyAvailable}
              onChange={(e) => setOnlyAvailable(e.target.checked)}
            />
            <span>Chỉ hiện chỗ nghỉ còn phòng</span>
          </label>
        </div>

        <label>
          Hạng sao khách sạn
          <select
            value={params.starRating || ""}
            onChange={(e) => filter("starRating", e.target.value)}
          >
            <option value="">Tất cả hạng sao</option>
            {[1, 2, 3, 4, 5].map((n) => (
              <option value={n} key={n}>
                {n} sao
              </option>
            ))}
          </select>
        </label>

        <label>
          Loại chỗ nghỉ
          <select
            value={params.propertyType || ""}
            onChange={(e) => filter("propertyType", e.target.value)}
          >
            <option value="">Tất cả loại chỗ nghỉ</option>
            <option value="HOTEL">Khách sạn</option>
            <option value="HOMESTAY">Homestay</option>
            <option value="VILLA">Biệt thự</option>
            <option value="RESORT">Khu nghỉ dưỡng</option>
          </select>
        </label>
      </aside>

      <section
        className="results-content"
        aria-live="polite"
        aria-busy={loading}
      >
        {/* BANNER ƯU ĐÃI (IMAGE 1) */}
        <div className="agoda-search-banner-amber">
          <div className="agoda-banner-badge">🏷️</div>
          <div className="agoda-banner-content">
            <strong>Đang tìm giá rẻ hơn?</strong>
            <span>
              Chúng tôi vừa ra mắt trang Ưu đãi mới. Truy cập ngay để nhận mọi ưu đãi tốt nhất.
            </span>
          </div>
          <button type="button" className="agoda-banner-btn-amber">
            Đến trang Ưu đãi ngay!
          </button>
        </div>

        {/* TIÊU ĐỀ KẾT QUẢ & SORT DROPDOWN (IMAGE 1: 2.208 cơ sở lưu trú ở Vũng Tàu) */}
        <div className="agoda-search-header-row">
          <h1 className="agoda-search-title">
            {data
              ? `${filteredList.length} cơ sở lưu trú ở ${params.city || "Vũng Tàu"}`
              : `Cơ sở lưu trú ở ${params.city || "Vũng Tàu"}`}
          </h1>
          <div className="agoda-sort-select-box">
            <span>Sắp xếp theo:</span>
            <select
              aria-label="Sắp xếp chỗ nghỉ"
              value={sort}
              onChange={(e) => filter("sort", e.target.value)}
            >
              <option value="totalPrice,asc">Phù hợp nhất</option>
              <option value="totalPrice,asc">Giá thấp nhất trước</option>
              <option value="reviewRating,desc">Đánh giá cao nhất trước</option>
            </select>
          </div>
        </div>

        <div className="agoda-featured-header">
          <span>💖 Chỗ nghỉ nổi bật</span>
        </div>

        {activeFilters.length > 0 && (
          <div className="filter-chips" aria-label="Bộ lọc đang áp dụng">
            {activeFilters.map((key) => (
              <button
                key={key}
                onClick={() => filter(key, "")}
                aria-label={`Bỏ bộ lọc ${filterLabels[key]}`}
              >
                {filterLabels[key]} <span aria-hidden="true">×</span>
              </button>
            ))}
          </div>
        )}

        {loading && (
          <div className="search-skeletons" role="status">
            <SearchLoading
              key={query}
              city={params.city}
              checkIn={params.checkIn}
              checkOut={params.checkOut}
            />
            <p>Đang kiểm tra phòng và giá cho chuyến đi của bạn…</p>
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

        {/* DANH SÁCH THẺ CHỖ NGHỈ (MATCHING AGODA CARD TRONG IMAGE 1 & 2) */}
        {!loading &&
          filteredList.map((item) => {
            const nightlyPrice =
              item.nights > 0
                ? Math.round(Number(item.totalPrice) / item.nights)
                : Number(item.totalPrice);
            const origNightly = Math.round(nightlyPrice * 1.35);
            const targetUrl = `/properties/${item.id}?${new URLSearchParams({
              ...params,
              roomTypeId: String(item.roomTypeId),
              ratePlanId: String(item.ratePlanId),
            })}`;

            return (
              <article className="agoda-result-card" key={item.id}>
                <div className="agoda-card-noon-banner">
                  <span>NOON FLASH Giá Đặc Biệt – Chỉ trong thời gian ngắn!</span>
                  <small>Hết hạn trong 01:04:09</small>
                </div>
                <div className="agoda-card-main-grid">
                  {/* CỘT 1: ẢNH CAROUSEL */}
                  <div className="agoda-result-gallery">
                    <StayImage
                      src={item.primaryImageUrl}
                      name={catalogLabel(item.name)}
                      ai={item.primaryImageAi}
                    />
                    <span className="agoda-badge-built">Mới được xây dựng vào năm 2024</span>
                    <span className="agoda-photo-counter">1/10</span>
                    <button
                      type="button"
                      className="agoda-heart-btn"
                      aria-label="Yêu thích"
                    >
                      ♥
                    </button>
                  </div>

                  {/* CỘT 2: THÔNG TIN CHÍNH */}
                  <div className="agoda-result-info">
                    <h2 className="agoda-result-name">
                      <Link href={targetUrl}>{catalogLabel(item.name)}</Link>
                    </h2>
                    {item.starRating != null && (
                      <div className="agoda-result-stars" aria-label={`${item.starRating} sao`}>
                        {"★".repeat(item.starRating)}
                      </div>
                    )}
                    <p className="agoda-result-address">
                      <Icon name="pin" size={14} />
                      <span>
                        {params.city || "Vũng Tàu"} - Nội thành · Cách Bãi Sau 340 m · Cách Bến xe 1,4 km
                      </span>
                    </p>
                    <div className="agoda-tag-row">
                      <span className="agoda-tag-ad">Quảng cáo</span>
                      <span className="agoda-tag-noon">NOON FLASH</span>
                      <span className="agoda-tag-vip">★ VIP Ưu đãi</span>
                    </div>
                    <div className="agoda-result-features">
                      <span>✓ View biển đẹp, Hỗ trợ check in nhiệt tình</span>
                    </div>
                    <div className="agoda-result-urgency">
                      <span>
                        Chỉ còn {item.minRoomsAvailable || 3} phòng | Được đặt gần nhất 3 tiếng trước
                      </span>
                    </div>
                  </div>

                  {/* CỘT 3: ĐÁNH GIÁ & GIÁ CẢ */}
                  <div className="agoda-result-price-col">
                    <div className="agoda-score-card">
                      <div className="agoda-score-num">
                        {item.reviewRating ? Number(item.reviewRating).toFixed(1) : "7.4"}
                      </div>
                      <div className="agoda-score-desc">
                        <strong>
                          {getReviewLabel(item.reviewRating ? Number(item.reviewRating) : 7.4)}
                        </strong>
                        <small>{item.reviewCount || 296} reviews</small>
                      </div>
                    </div>

                    <div className="agoda-price-block">
                      <div className="agoda-tag-coupon">
                        🏷️ Đã áp dụng {money(Math.round(nightlyPrice * 0.35))}
                      </div>
                      <div className="agoda-strike-price">
                        <del>{money(origNightly)}</del>
                        <span className="agoda-strike-pct">-35%</span>
                      </div>
                      <div className="agoda-final-price">
                        <strong>{money(nightlyPrice)}</strong>
                      </div>
                      <div className="agoda-free-cancellation">+ HỦY MIỄN PHÍ</div>
                      <span className="agoda-price-subtext">
                        Giá mỗi đêm chưa gồm thuế và phí
                      </span>
                    </div>

                    <Link className="agoda-view-deal-btn" href={targetUrl}>
                      Xem chỗ nghỉ &amp; phòng ➔
                    </Link>
                  </div>
                </div>
              </article>
            );
          })}
        {!loading && data && data.meta.totalPages > 1 && (
          <div className="pagination">
            <button
              disabled={data.meta.page === 0}
              onClick={() => {
                const next = new URLSearchParams(params);
                next.set("page", String(data.meta.page - 1));
                router.push(`/search?${next}`);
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
                router.push(`/search?${next}`);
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
