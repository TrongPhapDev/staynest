"use client";
import { getPropertyCatalog, getRoomOptions } from "../lib/api/catalog";
import type {
  PropertyDetailProperty as Property,
  PropertyDetailRoom as Room,
  PropertyDetailRate as Rate,
  PropertyDetailStock as Stock,
} from "../types/catalog";

import { useEffect, useState } from "react";
import Link from "next/link";
import { StayImage } from "./stay-image";
import { Icon } from "./icon";
import { dateInVietnam, SearchForm } from "./search-form";
import { LoadingCards } from "./loading-cards";
import { DetailDialog } from "./detail-dialog";
import { BookingSteps, displayDate } from "./trip-ui";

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
    <main id="noi-dung-chinh" tabIndex={-1} className="container detail-main">
      <BookingSteps current={1} />
      <div className="detail-search-bar">
        <details className="detail-trip-editor">
          <summary>
            <span>
              <Icon name="calendar" size={20} />
              <span>
                <strong>
                  {trip
                    ? `${displayDate(trip.checkIn)} → ${displayDate(trip.checkOut)}`
                    : "Chọn ngày ở"}
                </strong>
                <small>
                  {trip
                    ? `${trip.nights} đêm · ${trip.rooms} phòng · ${trip.adults} người lớn${trip.children ? ` · ${trip.children} trẻ em` : ""}`
                    : "Kiểm tra lịch phòng cho chuyến đi của bạn"}
                </small>
              </span>
            </span>
            <span className="text-link">
              Chỉnh ngày &amp; số khách <Icon name="chevron" size={17} />
            </span>
          </summary>
          <SearchForm
            key={JSON.stringify(params)}
            compact
            defaults={{ ...params, city: p.city }}
            propertyDestination={{ id, city: p.city }}
          />
        </details>
      </div>
      <Link href={back} className="back-link">
        ← Quay lại kết quả tìm kiếm
      </Link>
      <div className="detail-title">
        <div>
          <span className="eyebrow">CHỖ NGHỈ CỦA BẠN</span>
          <h1>{p.name}</h1>
          {p.starRating != null && (
            <span className="stars" aria-label={`${p.starRating} sao`}>
              {"★".repeat(p.starRating)}
            </span>
          )}
          <p>
            <Icon name="pin" size={17} /> {p.address}, {p.city}
          </p>
        </div>
        <a href="#loai-phong" className="blue-button">
          Xem loại phòng <Icon name="arrow" size={16} />
        </a>
      </div>
      <div className="property-intro-grid">
        <div className="detail-illustration">
          <StayImage src={p.primaryImageUrl} ai={p.primaryImageAi} name={p.name} />
          {(!p.primaryImageUrl || p.primaryImageAi) && <p>Ảnh minh họa AI, không phải ảnh thực tế của cơ sở.</p>}
        </div>
        <aside className="property-at-a-glance">
          <span className="eyebrow">MỘT CHUYẾN ĐI, ĐỦ THÔNG TIN</span>
          <h2>{p.city}</h2>
          <p>{p.address}</p>
          <div className="property-fact">
            <Icon name="bed" size={22} />
            <div>
              <strong>Lựa chọn loại phòng</strong>
              <span>Xem sức chứa, giá và điều kiện của từng gói.</span>
            </div>
          </div>
          <div className="property-fact">
            <Icon name="calendar" size={22} />
            <div>
              <strong>
                {trip
                  ? `${trip.nights} đêm · ${trip.rooms} phòng`
                  : "Linh hoạt ngày ở"}
              </strong>
              <span>
                {trip
                  ? `${trip.adults} người lớn · ${trip.children} trẻ em`
                  : "Chọn ngày để kiểm tra lịch phòng."}
              </span>
            </div>
          </div>
          <DetailDialog
            label="Xem thông tin vị trí"
            title={`Vị trí ${p.name}`}
            className="outline-button"
          >
            <div className="location-detail">
              <Icon name="pin" size={36} />
              <h3>{p.city}</h3>
              <p>{p.address}</p>
              {map ? (
                <a
                  className="blue-button"
                  href={map}
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  Xem bản đồ trên Google Maps ↗
                </a>
              ) : (
                <p>Chỗ nghỉ chưa bổ sung tọa độ bản đồ.</p>
              )}
            </div>
          </DetailDialog>
        </aside>
      </div>
      <nav className="property-section-nav" aria-label="Khám phá chỗ nghỉ">
        {[
          ["tong-quan", "Tổng quan"],
          ["vi-tri", "Vị trí"],
          ["loai-phong", "Phòng & gói giá"],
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
      <div className="detail-overview" id="tong-quan" tabIndex={-1}>
        <section className="detail-description">
          <h2>Về chỗ nghỉ này</h2>
          <p>{p.description || "Chủ cơ sở chưa bổ sung mô tả."}</p>
          <h3 id="vi-tri" tabIndex={-1}>
            Vị trí
          </h3>
          <p>
            {p.address}, {p.city}
          </p>
          {map && (
            <a
              className="text-link"
              href={map}
              target="_blank"
              rel="noopener noreferrer"
            >
              Mở vị trí trên Google Maps ↗
            </a>
          )}
        </section>
        <aside className="trip-summary">
          <h2>Chuyến đi của bạn</h2>
          {trip ? (
            <>
              <p>
                {displayDate(trip.checkIn)} → {displayDate(trip.checkOut)}
              </p>
              <p>
                {trip.nights} đêm · {trip.rooms} phòng
              </p>
              <p>
                {trip.adults} người lớn · {trip.children} trẻ em
              </p>
            </>
          ) : (
            <p>Chọn ngày ở và số khách hợp lệ để kiểm tra phòng.</p>
          )}
          <Link
            className="text-link"
            href={`/search?${new URLSearchParams({ ...params, city: p.city })}#tim-phong`}
          >
            Thay đổi chuyến đi
          </Link>
          <small>
            Tìm kiếm và chọn gói chưa giữ phòng. Tồn kho được kiểm tra lại khi
            đặt.
          </small>
        </aside>
      </div>
      <section id="loai-phong" tabIndex={-1} className="detail-rooms">
        <div className="section-heading">
          <div>
            <span className="eyebrow">CHỌN NƠI DỪNG CHÂN</span>
            <h2>Loại phòng &amp; gói giá</h2>
            <p>Giá tham khảo mỗi phòng/đêm. Chưa phải tổng giá chuyến đi.</p>
          </div>
        </div>
        <div className="room-comparison-guide">
          <span>
            <Icon name="bed" size={18} /> 1. Chọn loại phòng
          </span>
          <span>
            <Icon name="check" size={18} /> 2. So sánh điều kiện gói
          </span>
          <span>
            <Icon name="arrow" size={18} /> 3. Kiểm tra tổng tiền trước khi trả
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
              Giá tại từng gói là giá tham khảo mỗi phòng/đêm. Giá có thể thay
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
            <h2>Đã chọn {selected.room.name}</h2>
            <p>
              Gói {selected.rate.name} · {trip?.rooms} phòng · {trip?.nights}{" "}
              đêm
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
            Tiếp tục đặt phòng →
          </Link>
          <button className="text-link" onClick={() => setSelected(null)}>
            Bỏ chọn
          </button>
        </section>
      )}
    </main>
  );
}

function RoomOptions({
  room,
  trip,
  onSelect,
  selectedRate,
}: {
  room: Room;
  trip: Trip | null;
  onSelect: (rate: Rate) => void;
  selectedRate: number | null;
}) {
  const [open, setOpen] = useState(false);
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
      <div className="room-illustration"><StayImage src={room.primaryImageUrl} ai={room.primaryImageAi} name={room.name} room /></div>
      <div className="room-option-head">
        <div>
          <h3>{room.name}</h3>
          <p>{room.description || "Chưa có mô tả loại phòng."}</p>
          <span>
            <Icon name="people" size={17} /> Tối đa {room.maxAdults} người lớn +{" "}
            {room.maxChildren} trẻ em / phòng
          </span>
          <DetailDialog label="Xem chi tiết loại phòng" title={room.name}>
            <div className="room-detail-facts">
              <div className="room-illustration">
                <StayImage src={room.primaryImageUrl} ai={room.primaryImageAi} name={room.name} room />
              </div>
              <p>
                {room.description || "Chủ cơ sở chưa bổ sung mô tả loại phòng."}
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
                Chọn ngày và gói giá để xem phòng phù hợp. Điều kiện hủy có thể
                khác nhau giữa các gói của cùng loại phòng.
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
                    <h4>{rate.name}</h4>
                    <p>
                      {rate.isRefundable
                        ? `Có chính sách hoàn hủy: ${rate.cancellationPolicy.name}`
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
                      label={`Xem điều kiện gói ${rate.name}`}
                      title={`Điều kiện gói ${rate.name}`}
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
                    <small>Giá tham khảo / phòng / đêm</small>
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
                Giá tham khảo chưa bao gồm thay đổi giá từng ngày và ưu đãi.
                Tổng tiền chính thức phải do backend tính khi đặt phòng.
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
