"use client";
import { PhotoGallery, Amenities, RoomFacts } from "./property-experience";
import { PropertyReviews, ReviewSnapshot } from "../shared/property-reviews";
import type { Experience, RoomContent } from "../../types/shared/experience";
import { catalogLabel, catalogDescription } from "../../lib/shared/catalog-label";
import { getPropertyCatalog, getRoomOptions } from "../../lib/guest/api/catalog";
import type {
  PropertyDetailProperty as Property,
  PropertyDetailRoom as Room,
  PropertyDetailRate as Rate,
  PropertyDetailStock as Stock,
} from "../../types/shared/catalog";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Icon } from "../shared/icon";
import { dateInVietnam } from "../shared/search-form";
import { StaySearchBar } from "../shared/stay-search-bar";
import { LoadingCards } from "./loading-cards";
import { DetailDialog } from "./detail-dialog";

type Meta = { page: number; totalPages: number; totalElements: number };
type Page<T> = { meta: Meta; content: T[] };

type Trip = {
  checkIn: string;
  checkOut: string;
  adults: number;
  children: number;
  rooms: number;
  nights: number;
};

const money = (value: number) =>
  new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(value);

function readTrip(params: Record<string, string>): Trip | null {
  const { checkIn, checkOut } = params;
  if (
    ![checkIn, checkOut].every(
      (value) =>
        /^\d{4}-\d{2}-\d{2}$/.test(value || "") &&
        !Number.isNaN(Date.parse(value)) &&
        new Date(value).toISOString().slice(0, 10) === value,
    )
  )
    return null;
  const nights = (Date.parse(checkOut) - Date.parse(checkIn)) / 86400000;
  const adults = Number(params.adults),
    children = Number(params.children || 0),
    rooms = Number(params.rooms);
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
  )
    return null;
  return { checkIn, checkOut, adults, children, rooms, nights };
}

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
  const [selected, setSelected] = useState<{
    room: Room;
    rate: Rate;
    draft: string;
  } | null>(null);
  const trip = readTrip(params);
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
  const back = `/search?${new URLSearchParams(Object.fromEntries(Object.entries(params).filter(([key]) => !["roomTypeId", "ratePlanId"].includes(key))))}`;
  if (loading)
    return (
      <main id="noi-dung-chinh" tabIndex={-1} className="container detail-main">
        <LoadingCards message="Đang tải chỗ nghỉ và các loại phòng…" />
      </main>
    );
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
  const galleryPhotos = Array.from(
    new Map(
      [
        ...(data.experience?.photos || []),
        ...(data.experience?.rooms.flatMap((r) => r.photos) || []),
      ].map((photo) => [photo.id, photo]),
    ).values(),
  );
  const map =
    p.latitude != null &&
    p.longitude != null &&
    Number.isFinite(Number(p.latitude)) &&
    Number.isFinite(Number(p.longitude)) &&
    Math.abs(Number(p.latitude)) <= 90 &&
    Math.abs(Number(p.longitude)) <= 180
      ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${p.latitude},${p.longitude}`)}`
      : null;
  return (
    <>
      <div className="agoda-sticky-header">
        <div className="agoda-sticky-inner">
          <StaySearchBar
            key={JSON.stringify(params)}
            defaults={{ ...params, city: p.city }}
            propertyDestination={{ id, city: p.city, name: p.name }}
            isSticky={true}
          />
        </div>
      </div>
      <main id="noi-dung-chinh" tabIndex={-1} className="container detail-main">
        <Link href={back} className="back-link">
          Quay lại kết quả tìm kiếm
        </Link>
      {data.experienceUnavailable && (
        <div className="result-notice" role="alert">
          <p>Chưa tải được ảnh và tiện nghi của chỗ nghỉ.</p>
          <button className="text-link" onClick={() => setRetry((v) => v + 1)}>
            Thử lại nội dung chỗ nghỉ
          </button>
        </div>
      )}
      <PhotoGallery
        photos={galleryPhotos}
        groups={data.experience?.rooms.map((room) => ({
          label: catalogLabel(room.name),
          photos: room.photos,
        }))}
        name={catalogLabel(p.name)}
      />
      <div className="property-summary-grid" id="tong-quan" tabIndex={-1}>
        <div className="property-summary-left">
          <section className="property-summary-card">
            <span className="property-kind">
              {(
                {
                  HOTEL: "Khách sạn",
                  HOMESTAY: "Homestay",
                  VILLA: "Biệt thự",
                  RESORT: "Khu nghỉ dưỡng",
                } as Record<string, string>
              )[p.propertyType] || "Chỗ nghỉ"}
            </span>
            <h1>
              {catalogLabel(p.name)}{" "}
              {p.starRating != null && (
                <span className="stars" aria-label={`${p.starRating} sao`}>
                  {"★".repeat(p.starRating)}
                </span>
              )}
            </h1>
            <p className="property-address">
              <Icon name="pin" size={15} /> {p.address}, {p.city}{" "}
              {map && (
                <a href={map} target="_blank" rel="noopener noreferrer">
                  TRÊN BẢN ĐỒ ↗
                </a>
              )}
            </p>
          </section>
          <section className="property-highlights-card">
            <h2>Điểm nổi bật</h2>
            <div className="property-highlights">
              <div>
                <Icon name="bed" />
                <strong>{data.rooms.meta.totalElements} loại phòng</strong>
                <small>Lựa chọn theo sức chứa của nhóm</small>
              </div>
              <div>
                <Icon name="calendar" />
                <strong>
                  {trip
                    ? `${trip.nights} đêm · ${trip.rooms} phòng`
                    : "Ngày lưu trú linh hoạt"}
                </strong>
                <small>
                  {trip
                    ? `${trip.adults} người lớn · ${trip.children} trẻ em`
                    : "Chọn ngày để kiểm tra phòng trống"}
                </small>
              </div>
              <div>
                <Icon name="check" />
                <strong>So sánh từng gói giá</strong>
                <small>Xem điều kiện hủy trước khi đặt</small>
              </div>
            </div>
            <p>
              {catalogDescription(p.description) ||
                "Chủ cơ sở chưa bổ sung mô tả."}
            </p>
            <a href="#ve-cho-nghi">Đọc thêm về chỗ nghỉ</a>
          </section>
          <section className="detail-facilities" id="tien-nghi" tabIndex={-1}>
            <div className="section-heading">
              <h2>Cơ sở vật chất</h2>
            </div>
            <Amenities items={data.experience?.amenities || []} preview />
          </section>
        </div>
        <aside className="property-summary-aside">
          <div className="summary-book-card">
            <div>
              <strong>
                {data.rooms.content.length
                  ? catalogLabel(
                      data.rooms.content.reduce((a, b) =>
                        a.basePrice < b.basePrice ? a : b,
                      ).name,
                    )
                  : "Lựa chọn phòng"}
              </strong>
              <small>Giá phòng cơ bản từ</small>
            </div>
            {data.rooms.content.length > 0 && (
              <div className="summary-price">
                {money(Math.min(...data.rooms.content.map((r) => r.basePrice)))}
                <small>/ phòng / đêm</small>
              </div>
            )}
            <a href="#loai-phong" className="blue-button">
              Xem các lựa chọn phòng
            </a>
          </div>
          <ReviewSnapshot propertyId={id} />
          <div className="summary-map-card">
            <div className="map-drawing">
              <Icon name="pin" size={38} />
            </div>
            <h3>Vị trí chỗ nghỉ</h3>
            <p>
              {p.address}, {p.city}
            </p>
            <DetailDialog label="Xem trên bản đồ" title="Vị trí chỗ nghỉ">
              {map ? (
                <>
                  <iframe
                    className="property-map"
                    title={`Bản đồ ${catalogLabel(p.name)}`}
                    loading="lazy"
                    referrerPolicy="no-referrer"
                    src={`https://www.openstreetmap.org/export/embed.html?bbox=${Number(p.longitude) - 0.015}%2C${Number(p.latitude) - 0.01}%2C${Number(p.longitude) + 0.015}%2C${Number(p.latitude) + 0.01}&layer=mapnik&marker=${p.latitude}%2C${p.longitude}`}
                  />
                  <a href={map} target="_blank" rel="noopener noreferrer">
                    Mở Google Maps ↗
                  </a>
                </>
              ) : (
                <p>Chỗ nghỉ chưa bổ sung tọa độ.</p>
              )}
            </DetailDialog>
          </div>
          <a className="summary-review-link" href="#danh-gia">
            Đọc đánh giá từ khách lưu trú
          </a>
        </aside>
      </div>
      <nav className="property-section-nav" aria-label="Khám phá chỗ nghỉ">
        {[
          ["tong-quan", "Tổng quan"],
          ["loai-phong", "Phòng & gói giá"],
          ["tien-nghi", "Tiện nghi"],
          ["danh-gia", "Đánh giá"],
          ["luu-y-dat-phong", "Thông tin cần biết"],
        ].map(([section, label]) => (
          <a
            key={section}
            href={"#" + section}
            aria-current={activeSection === section ? "location" : undefined}
            onClick={() => {
              setActiveSection(section);
              document.getElementById(section)?.focus({ preventScroll: true });
            }}
          >
            {label}
          </a>
        ))}
      </nav>
      <section id="loai-phong" tabIndex={-1} className="detail-rooms">
        <div className="section-heading">
          <div>
            <span className="eyebrow">CHỌN NƠI DỪNG CHÂN</span>
            <h2>Loại phòng &amp; gói giá</h2>
            <p>
              Chọn phòng phù hợp với nhóm khách và so sánh các gói giá bên dưới.
            </p>
          </div>
        </div>
        <div className="room-comparison-guide">
          <span>
            <Icon name="bed" size={18} /> 1. Chọn loại phòng
          </span>
          <span>
            <Icon name="check" size={18} /> 2. So sánh điều kiện gói
          </span>
          <span> 3. Kiểm tra tổng tiền trước khi trả
          </span>
        </div>
        {data.rooms.content.length === 0 && (
          <div className="result-notice">
            <h3>Chưa có loại phòng được công khai</h3>
            <p>Vui lòng tìm một chỗ nghỉ khác hoặc quay lại sau.</p>
          </div>
        )}
        {data.rooms.content.map((room) => (
          <RoomOptions
            key={`${id}-${page}-${room.id}-${JSON.stringify(params)}`}
            room={room}
            trip={trip}
            content={data.experience?.rooms.find((r) => r.id === room.id)}
            onSelect={(rate) =>
              setSelected({ room, rate, draft: crypto.randomUUID() })
            }
            selectedRate={
              selected?.room.id === room.id ? selected.rate.id : null
            }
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
      <section
        className="detail-description detail-about"
        id="ve-cho-nghi"
        tabIndex={-1}
      >
        <h2>Về chỗ nghỉ này</h2>
        <p>
          {catalogDescription(p.description) || "Chủ cơ sở chưa bổ sung mô tả."}
        </p>
        <p>
          {p.address}, {p.city}
        </p>
      </section>
      <PropertyReviews propertyId={id} />
      <section
        id="luu-y-dat-phong"
        tabIndex={-1}
        className="detail-booking-info"
      >
        <div>
          <span className="eyebrow">TRƯỚC KHI QUYẾT ĐỊNH</span>
          <h2>Thông tin cần biết khi đặt phòng</h2>
          <p>So sánh điều kiện của từng gói, không chỉ giá mỗi đêm.</p>
        </div>
        <div className="faq-list">
          <details>
            <summary>Giá nào là tổng tiền tôi sẽ trả?</summary>
            <p>
              Giá tại từng gói là giá hiển thị mỗi phòng/đêm. Giá có thể thay
              đổi theo từng ngày. Tổng tiền chính thức và giá từng đêm được chốt
              trong đơn trước khi thanh toán.
            </p>
          </details>
          <details>
            <summary>Tôi có thể hủy miễn phí không?</summary>
            <p>
              Mỗi gói có điều kiện riêng. Mở gói giá để xem mốc miễn phí và mức
              phạt. Gói không hoàn tiền không có cùng điều kiện với gói linh
              hoạt. Chính sách được chốt vào đơn khi tạo.
            </p>
          </details>
          <details>
            <summary>Chọn gói có giữ phòng ngay không?</summary>
            <p>
              Chưa. Hệ thống kiểm tra lại phòng khi tạo đơn. Đơn chờ thanh toán
              giữ phòng15phút; xem thời gian còn lại và trạng thái trong chi
              tiết đơn.
            </p>
          </details>
          <details>
            <summary>Tôi muốn đổi ngày hoặc số khách?</summary>
            <p>
              Dùng Thay đổi chuyến đi để tìm lại với ngày và số khách mới. Mỗi
              loại phòng phải đủ sức chứa và có đủ phòng cho tất cả các đêm bạn
              chọn.
            </p>
          </details>
        </div>
      </section>
      {selected && (
        <section className="selection-summary" aria-live="polite">
          <Icon name="check" size={25} />
          <div>
            <h2>Đã chọn {catalogLabel(selected.room.name)}</h2>
            <p>
              Gói {catalogLabel(selected.rate.name)} · {trip?.rooms} phòng ·{" "}
              {trip?.nights} đêm
            </p>
            <p>
              Bạn mới chọn gói để xem xét, chưa tạo đơn hoặc giữ phòng. Tiếp tục
              để nhập liên hệ; tổng tiền chính thức do máy chủ tính.
            </p>
          </div>
          <Link
            className="blue-button"
            href={`/checkout?${new URLSearchParams({ ...params, propertyId: String(p.id), roomTypeId: String(selected.room.id), ratePlanId: String(selected.rate.id), draft: selected.draft })}`}
          >
            Tiếp tục đặt phòng
          </Link>
          <button className="text-link" onClick={() => setSelected(null)}>
            Bỏ chọn
          </button>
        </section>
      )}
    </main>
    </>
  );
}

function RoomOptions({
  room,
  content,
  trip,
  onSelect,
  selectedRate,
}: {
  room: Room;
  content?: RoomContent;
  trip: Trip | null;
  onSelect: (rate: Rate) => void;
  selectedRate: number | null;
}) {
  const [open, setOpen] = useState(true);
  const [data, setData] = useState<{
    rates: Page<Rate>;
    availability: Stock[] | null;
  } | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [page, setPage] = useState(0);
  const [retry, setRetry] = useState(0);
  const query = new URLSearchParams({
    page: String(page),
    ...(trip ? { from: trip.checkIn, to: trip.checkOut } : {}),
  }).toString();
  useEffect(() => {
    if (!open) return;
    const controller = new AbortController();
    setLoading(true);
    setError("");
    setData(null);
    getRoomOptions(room.id, query, controller.signal)
      .then(async (response) => {
        const body = await response.json();
        if (!response.ok) throw new Error(body.message);
        setData(body);
      })
      .catch((cause) => {
        if (cause.name !== "AbortError")
          setError(cause.message || "Chưa tải được gói giá.");
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [open, room.id, query, retry]);
  const capacity =
    !!trip &&
    room.maxAdults * trip.rooms >= trip.adults &&
    room.maxChildren * trip.rooms >= trip.children;
  const dates = trip
    ? Array.from({ length: trip.nights }, (_, i) =>
        new Date(Date.parse(trip.checkIn) + i * 86400000)
          .toISOString()
          .slice(0, 10),
      )
    : [];
  const enough =
    !!trip &&
    !!data?.availability &&
    dates.every((date) =>
      data.availability!.some(
        (day) =>
          day.roomTypeId === room.id &&
          day.stayDate === date &&
          day.roomsAvailable >= trip.rooms,
      ),
    );
  const canSelect = capacity && enough;
  return (
    <article className="room-option">
      <div className="room-overview">
        <div className="room-illustration">
          <PhotoGallery
            photos={content?.photos || []}
            name={catalogLabel(room.name)}
            compact
          />
        </div>
        <div className="room-option-head">
          <div>
            <h3>{catalogLabel(room.name)}</h3>
            <RoomFacts content={content} />
            <p>
              {catalogDescription(room.description) ||
                "Chưa có mô tả loại phòng."}
            </p>
            <span>
              <Icon name="people" size={17} /> Tối đa {room.maxAdults} người lớn
              + {room.maxChildren} trẻ em / phòng
            </span>
            <DetailDialog
              label="Xem chi tiết loại phòng"
              title={catalogLabel(room.name)}
            >
              <div className="room-detail-facts">
                <PhotoGallery
                  photos={content?.photos || []}
                  name={catalogLabel(room.name)}
                />
                <RoomFacts content={content} />

                <p>
                  {catalogDescription(room.description) ||
                    "Chủ cơ sở chưa bổ sung mô tả loại phòng."}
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
                <p>
                  Chọn ngày và gói giá để xem phòng phù hợp. Điều kiện hủy có
                  thể khác nhau giữa các gói của cùng loại phòng.
                </p>
                <p className="muted-note">
                  Giá từng đêm có thể thay đổi theo lịch phòng; tổng tiền được
                  kiểm tra khi tạo đơn.
                </p>
              </div>
            </DetailDialog>
          </div>
          <div>
            <small>Giá phòng cơ bản / đêm</small>
            <strong>{money(room.basePrice)}</strong>
            <button
              className="blue-button"
              onClick={() => setOpen((v) => !v)}
              aria-expanded={open}
            >
              {open ? "Ẩn gói giá" : "Xem gói giá"}
            </button>
          </div>
        </div>
      </div>
      {open && (
        <div className="rate-options">
          {loading && (
            <LoadingCards
              message="Đang kiểm tra gói giá và phòng trống…"
              count={1}
            />
          )}
          {error && (
            <div role="alert">
              <p>{error}</p>
              <button
                className="text-link"
                onClick={() => setRetry((v) => v + 1)}
              >
                Thử lại gói giá
              </button>
            </div>
          )}
          {!loading && data && (
            <>
              {!trip ? (
                <p className="room-warning">
                  Chọn ngày ở và số khách trước khi chọn gói.
                </p>
              ) : !capacity ? (
                <p className="room-warning">
                  Số phòng đã chọn chưa đủ sức chứa cho nhóm khách.
                </p>
              ) : !enough ? (
                <p className="room-warning">
                  Không đủ phòng cho toàn bộ kỳ lưu trú đã chọn.
                </p>
              ) : (
                <p className="availability">
                  <Icon name="check" size={16} />
                  Có đủ phòng theo lịch vừa kiểm tra; chưa giữ phòng.
                </p>
              )}
              {data.rates.content.length === 0 && (
                <p>Chưa có gói giá được công khai.</p>
              )}
              {data.rates.content.map((rate) => (
                <div className="rate-option" key={rate.id}>
                  <div>
                    <h4>{catalogLabel(rate.name)}</h4>
                    <p className="offer-occupancy">
                      <Icon name="people" size={15} />{" "}
                      {trip?.adults || room.maxAdults} người lớn
                      {trip?.children
                        ? ` · ${trip.children} trẻ em`
                        : ""} · {trip?.rooms || 1} phòng
                    </p>
                    <p>
                      {rate.isRefundable
                        ? `Có chính sách hoàn hủy: ${catalogLabel(rate.cancellationPolicy.name)}`
                        : "Gói không hoàn tiền"}
                    </p>
                    <span
                      className={`rate-policy-tag ${rate.isRefundable ? "refundable" : "nonrefundable"}`}
                    >
                      {rate.isRefundable
                        ? "Có điều kiện hoàn hủy"
                        : "Không hoàn tiền"}
                    </span>
                    <DetailDialog
                      label={`Xem điều kiện gói ${catalogLabel(rate.name)}`}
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
                          : "Không được hoàn tiền khi hủy sau xác nhận theo điều kiện gói này."}
                      </p>
                      <p>
                        Chính sách cụ thể được chốt vào đơn khi tạo. Xem hạn
                        miễn phí và số tiền trong đơn trước khi thanh toán.
                      </p>
                      <p className="muted-note">
                        Nếu có yêu cầu hoàn tiền, trạng thái chờ xử lý chưa có
                        nghĩa ngân hàng đã hoàn trả.
                      </p>
                    </DetailDialog>
                    {rate.isRefundable && (
                      <p>
                        Miễn phí trước giờ nhận phòng{" "}
                        {rate.cancellationPolicy.freeCancelBeforeHours} giờ; sau
                        mốc đó mức phạt {rate.cancellationPolicy.penaltyPercent}
                        %.
                      </p>
                    )}
                  </div>
                  <div>
                    <small>Giá hiển thị / phòng / đêm</small>
                    <strong>{money(rate.referenceNightlyPrice)}</strong>
                    <button
                      className="blue-button"
                      disabled={!canSelect || rate.roomTypeId !== room.id}
                      onClick={() => onSelect(rate)}
                    >
                      {selectedRate === rate.id
                        ? "Đã chọn gói này"
                        : "Chọn gói này"}
                    </button>
                  </div>
                </div>
              ))}
              <p className="reference-price-note">
                Giá hiển thị chưa bao gồm thay đổi giá từng ngày và ưu đãi. Tổng
                tiền chính thức được kiểm tra khi đặt phòng.
              </p>
              {data.rates.meta.totalPages > 1 && (
                <div className="pagination">
                  <button
                    disabled={page === 0}
                    onClick={() => setPage((v) => v - 1)}
                  >
                    Gói trước
                  </button>
                  <span>
                    Trang {page + 1}/{data.rates.meta.totalPages}
                  </span>
                  <button
                    disabled={page + 1 >= data.rates.meta.totalPages}
                    onClick={() => setPage((v) => v + 1)}
                  >
                    Gói sau
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      )}
    </article>
  );
}
