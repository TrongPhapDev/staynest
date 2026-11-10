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

export function SearchResults({ params }: { params: Record<string, string> }) {
  const router = useRouter();
  const [data, setData] = useState<Page | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [reload, setReload] = useState(0);
  const [expanded, setExpanded] = useState<number | null>(null);
  const [filtersOpen, setFiltersOpen] = useState(false);
  const [budgetError, setBudgetError] = useState("");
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
        <h2>Thu hẹp lựa chọn</h2>
        {activeFilters.length > 0 && (
          <button className="text-link clear-filters" onClick={clearFilters}>
            Xóa tất cả bộ lọc
          </button>
        )}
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
        <details className="budget-range">
          <summary>Nhập khoảng giá của bạn</summary>
          <form
            key={`${params.minTotalPrice}-${params.maxTotalPrice}`}
            onSubmit={applyBudget}
          >
            <label>
              Giá tối thiểu (VND)
              <input
                name="minTotalPrice"
                inputMode="numeric"
                maxLength={18}
                defaultValue={params.minTotalPrice || ""}
                placeholder="Không giới hạn"
              />
            </label>
            <label>
              Giá tối đa (VND)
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
        <label>
          Tổng ngân sách chuyến đi
          <select
            value={params.maxTotalPrice || ""}
            onChange={(e) => filter("maxTotalPrice", e.target.value)}
          >
            <option value="">Không giới hạn</option>
            {params.maxTotalPrice &&
              !["1000000", "3000000", "5000000"].includes(
                params.maxTotalPrice,
              ) && (
                <option value={params.maxTotalPrice}>
                  Đến {money(Number(params.maxTotalPrice))}
                </option>
              )}
            <option value="1000000">Dưới 1 triệu đồng</option>
            <option value="3000000">Dưới 3 triệu đồng</option>
            <option value="5000000">Dưới 5 triệu đồng</option>
          </select>
        </label>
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
        <p>Giá hiển thị cho toàn bộ kỳ lưu trú và số phòng đã chọn.</p>
      </aside>
      <section
        className="results-content"
        aria-live="polite"
        aria-busy={loading}
      >
        <nav className="breadcrumbs" aria-label="Đường dẫn">
          <Link href="/">Trang chủ</Link>
          <span>/</span>
          <span>{params.city || "Tìm chỗ nghỉ"}</span>
        </nav>
        <div className="section-heading">
          <div>
            <span className="eyebrow">CHUYẾN ĐI CỦA BẠN</span>
            <h1>{params.city || "Tìm chỗ nghỉ"}</h1>
            <p>
              {loading
                ? "Đang tìm nơi dừng chân phù hợp…"
                : data
                  ? `${data.meta.totalElements} chỗ nghỉ phù hợp · ${sortLabel}`
                  : "Tìm một nơi bạn sẽ muốn quay lại."}
            </p>
          </div>
        </div>
        <div className="trip-ribbon">
          <span>
            <Icon name="calendar" size={16} />
            {displayDate(params.checkIn)} – {displayDate(params.checkOut)}
          </span>
          <span>
            <Icon name="people" size={16} />
            {params.adults || 2} người lớn
            {Number(params.children) > 0
              ? ` · ${params.children} trẻ em`
              : ""}{" "}
            · {params.rooms || 1} phòng
          </span>
        </div>
        <div className="results-toolbar">
          <span>
            <Icon name="check" size={16} /> Giá cho toàn bộ kỳ lưu trú
          </span>
          <label className="search-sort">
            Sắp xếp
            <select
              aria-label="Sắp xếp chỗ nghỉ"
              value={sort}
              onChange={(e) => filter("sort", e.target.value)}
            >
              <option value="totalPrice,asc">Giá thấp nhất trước</option>
              <option value="reviewRating,desc">Đánh giá cao nhất trước</option>
            </select>
          </label>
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
        {!loading && data && data.content.length === 0 && (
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
        {!loading &&
          data?.content.map((item) => (
            <article className="property-card" key={item.id}>
              <div className="property-image">
                <StayImage
                  src={item.primaryImageUrl}
                  name={catalogLabel(item.name)}
                  ai={item.primaryImageAi}
                />
              </div>
              <div className="property-information">
                <h2>
                  <Link
                    href={`/properties/${item.id}?${new URLSearchParams({ ...params, roomTypeId: String(item.roomTypeId), ratePlanId: String(item.ratePlanId) })}`}
                  >
                    {catalogLabel(item.name)}
                  </Link>
                </h2>
                {item.starRating != null && (
                  <span className="stars" aria-label={`${item.starRating} sao`}>
                    {"★".repeat(item.starRating)}
                  </span>
                )}
                <p className="property-city">
                  <Icon name="pin" size={15} />
                  {params.city}
                </p>
                {item.reviewRating != null && (
                  <p className="review">
                    <b>{item.reviewRating}</b> {item.reviewCount} đánh giá
                  </p>
                )}
                <span className="availability">
                  <Icon name="check" size={15} />
                  Có phòng cho toàn bộ kỳ lưu trú
                </span>
                <p>
                  {item.nights} đêm · {item.quantity} phòng
                </p>
                {expanded === item.id && (
                  <div className="price-detail">
                    Tổng giá {money(item.totalPrice)} cho {item.quantity} phòng
                    trong {item.nights} đêm, trước ưu đãi. Phòng trống có thể
                    thay đổi trước khi đặt.
                  </div>
                )}
              </div>
              <div className="property-price">
                <small>Tổng giá kỳ lưu trú</small>
                <strong>{money(item.totalPrice)}</strong>
                <span>
                  {item.nights} đêm · {item.quantity} phòng
                </span>
                <button
                  className="text-link price-disclosure"
                  onClick={() =>
                    setExpanded(expanded === item.id ? null : item.id)
                  }
                  aria-expanded={expanded === item.id}
                >
                  Chi tiết giá <Icon name="chevron" size={15} />
                </button>
                <Link
                  className="blue-button detail-card-link"
                  href={`/properties/${item.id}?${new URLSearchParams({ ...params, roomTypeId: String(item.roomTypeId), ratePlanId: String(item.ratePlanId) })}`}
                >
                  Xem chỗ nghỉ &amp; phòng
                </Link>
              </div>
            </article>
          ))}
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
