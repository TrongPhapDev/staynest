"use client";
import { catalogLabel } from "../../lib/shared/catalog-label";
import { createBooking } from "../../lib/shared/api/booking";
import type { CheckoutCatalog as Catalog } from "../../types/shared/catalog";
import { BookingSteps, displayDate } from "../shared/trip-ui";
import { useState, useRef } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { useAuth } from "../shared/auth-provider";
import { useApiClient } from "../shared/auth-provider";
import { PortalApiError as ApiError } from "../../lib/shared/session-client";
import { intent, resolved } from "../../lib/shared/idempotency";
import { type Booking, money } from "../../types/shared/booking";
import { ErrorBox, useApiData } from "../shared/app-ui";
import { dateInVietnam } from "../shared/search-form";

export function Checkout({ params }: { params: Record<string, string> }) {
  const { api } = useApiClient();
  const { user } = useAuth();
  const router = useRouter();
  const [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [uncertain, setUncertain] = useState(false);
  const lock = useRef(false);
  const propertyId = Number(params.propertyId),
    roomTypeId = Number(params.roomTypeId),
    ratePlanId = Number(params.ratePlanId);
  const property = useApiData<Catalog>(
    Number.isSafeInteger(propertyId) && propertyId > 0
      ? `public/properties/${propertyId}`
      : null,
  );
  const room = useApiData<Catalog>(
    Number.isSafeInteger(roomTypeId) && roomTypeId > 0
      ? `public/room-types/${roomTypeId}`
      : null,
  );
  const rate = useApiData<Catalog>(
    Number.isSafeInteger(ratePlanId) && ratePlanId > 0
      ? `public/rate-plans/${ratePlanId}`
      : null,
  );
  const nights =
    (Date.parse(params.checkOut) - Date.parse(params.checkIn)) / 86400000;
  const validDay = (value: string) =>
    /^\d{4}-\d{2}-\d{2}$/.test(value || "") &&
    Number.isFinite(Date.parse(value)) &&
    new Date(value).toISOString().slice(0, 10) === value;
  const count = (value: string | undefined, min: number, max: number) =>
    Number.isInteger(Number(value)) &&
    Number(value) >= min &&
    Number(value) <= max;
  const tripValid =
    validDay(params.checkIn) &&
    validDay(params.checkOut) &&
    params.checkIn >= dateInVietnam() &&
    params.checkIn <= dateInVietnam(365) &&
    nights >= 1 &&
    nights <= 30 &&
    count(params.rooms, 1, 10) &&
    count(params.adults, 1, 20) &&
    count(params.children || "0", 0, 20);
  const valid =
    tripValid &&
    property.data &&
    room.data &&
    rate.data &&
    room.data.propertyId === propertyId &&
    rate.data.roomTypeId === roomTypeId;
  const catalogLoading = property.loading || room.loading || rate.loading;
  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!valid || lock.current) return;
    lock.current = true;
    setBusy(true);
    setError("");
    const form = new FormData(event.currentTarget);
    const promotionCode = String(form.get("promotionCode") || "")
      .trim()
      .toUpperCase();
    const payload = {
      propertyId,
      roomTypeId,
      ratePlanId,
      quantity: Number(params.rooms),
      adults: Number(params.adults),
      children: Number(params.children || 0),
      checkInDate: params.checkIn,
      checkOutDate: params.checkOut,
      contactName: String(form.get("contactName")).trim(),
      contactEmail: String(form.get("contactEmail")).trim(),
      contactPhone: String(form.get("contactPhone")).trim(),
      ...(promotionCode ? { promotionCode } : {}),
    };
    const namespace = `staynest:booking:${user!.id}:${params.draft || "direct"}`;
    let current: Awaited<ReturnType<typeof intent>> | undefined;
    try {
      current = await intent(namespace, payload);
      if (current.bookingId) {
        router.push(`/bookings/${current.bookingId}`);
        return;
      }
      setUncertain(true);
      const booking = await createBooking(api, payload, current.key);
      resolved(namespace, current, booking.id);
      router.replace(`/bookings/${booking.id}`);
    } catch (cause) {
      if (
        current &&
        cause instanceof ApiError &&
        cause.status >= 400 &&
        cause.status < 500
      ) {
        resolved(namespace, current);
        setUncertain(false);
      }
      setError(
        cause instanceof ApiError && cause.status === 409
          ? "Phòng hoặc dữ liệu đã thay đổi. Chưa thể tạo đơn; hãy kiểm tra Đơn của tôi rồi tìm lại phòng nếu cần."
          : cause instanceof Error
            ? cause.message
            : "Chưa tạo được đơn.",
      );
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  return (
    <main id="noi-dung-chinh" tabIndex={-1} className="container checkout-main">
      <BookingSteps current={2} />
      <Link
        className="back-link"
        href={`/properties/${propertyId}?${new URLSearchParams(params)}`}
      >
        Quay lại chỗ nghỉ
      </Link>
      <div className="page-heading">
        <span className="eyebrow">HOÀN TẤT CHUYẾN ĐI CỦA BẠN</span>
        <h1>Thông tin đặt phòng</h1>
        <p>
          Chỉ còn một bước để tạo đơn. Giá và phòng được kiểm tra lại khi bạn
          xác nhận.
        </p>
      </div>
      <div className="checkout-grid">
        <section className="surface-card">
          <h2>Thông tin liên hệ</h2>
          {catalogLoading && (
            <p className="catalog-loading" role="status">
              Đang kiểm tra chỗ nghỉ, loại phòng và gói giá…
            </p>
          )}
          {!valid && !catalogLoading && (
            <ErrorBox
              message={
                property.error ||
                room.error ||
                rate.error ||
                (!tripValid
                  ? "Ngày ở hoặc số khách/phòng không hợp lệ. Vui lòng quay lại chỗ nghỉ để chọn lại chuyến đi."
                  : "Thông tin phòng hoặc gói giá không còn phù hợp. Vui lòng quay lại chỗ nghỉ để chọn lại.")
              }
              retry={() => {
                property.reload();
                room.reload();
                rate.reload();
              }}
            />
          )}
          <form className="app-form" onSubmit={submit}>
            <fieldset disabled={busy}>
              <label>
                Họ và tên người liên hệ
                <input
                  name="contactName"
                  readOnly={uncertain}
                  defaultValue={user?.fullName}
                  required
                  maxLength={150}
                  autoComplete="name"
                />
              </label>
              <label>
                Email xác nhận
                <input
                  name="contactEmail"
                  readOnly={uncertain}
                  type="email"
                  defaultValue={user?.email}
                  required
                  maxLength={255}
                  autoComplete="email"
                />
              </label>
              <label>
                Số điện thoại
                <input
                  name="contactPhone"
                  readOnly={uncertain}
                  type="tel"
                  required
                  maxLength={30}
                  autoComplete="tel"
                />
              </label>
              <label>
                Mã giảm giá (không bắt buộc)
                <input
                  name="promotionCode"
                  readOnly={uncertain}
                  maxLength={50}
                  autoComplete="off"
                  pattern={"[A-Za-z0-9_\\-]{1,50}"}
                  placeholder="Nhập mã của bạn"
                />
                <small>
                  Mã được kiểm tra khi tạo đơn. Số tiền giảm và tổng tiền chính
                  thức sẽ hiển thị trước bước thanh toán.
                </small>
              </label>
            </fieldset>
            {error && <ErrorBox message={error} />}
            <p className="muted-note">
              {uncertain
                ? "Thông tin đang được giữ nguyên để thử lại cùng yêu cầu, tránh tạo trùng đơn."
                : "Bấm tạo đơn sẽ giữ phòng có thời hạn. Bạn xem tổng tiền chính thức trước khi thanh toán."}
            </p>
            <button className="blue-button" disabled={busy || !valid}>
              {busy
                ? "Đang tạo đơn…"
                : uncertain
                  ? "Thử lại cùng yêu cầu"
                  : "Tạo đơn & xem tổng tiền"}
            </button>
            <Link className="text-link" href="/bookings">
              Kiểm tra đơn của tôi
            </Link>
          </form>
        </section>
        <aside className="surface-card checkout-summary">
          <h2>{catalogLabel(property.data?.name, "Chỗ nghỉ đã chọn")}</h2>
          <p>{catalogLabel(room.data?.name)}</p>
          <p>{catalogLabel(rate.data?.name)}</p>
          {rate.data && (
            <section
              className="checkout-policy"
              aria-label="Điều kiện gói đã chọn"
            >
              <h3>Điều kiện hủy</h3>
              <p>
                {rate.data.isRefundable === true && rate.data.cancellationPolicy
                  ? `Miễn phí trước giờ nhận phòng ${rate.data.cancellationPolicy.freeCancelBeforeHours} giờ. Sau mốc đó phạt ${rate.data.cancellationPolicy.penaltyPercent}%.`
                  : rate.data.isRefundable === false
                    ? "Gói không hoàn tiền sau khi đơn đã xác nhận."
                    : "Xem lại điều kiện của gói tại trang chỗ nghỉ trước khi tạo đơn."}
              </p>
              <small>
                Chính sách được chốt vào đơn khi tạo; kiểm tra lại trong chi
                tiết đơn trước khi thanh toán.
              </small>
            </section>
          )}
          <div className="summary-line">
            <span>Nhận phòng</span>
            <b>{displayDate(params.checkIn)}</b>
          </div>
          <div className="summary-line">
            <span>Trả phòng</span>
            <b>{displayDate(params.checkOut)}</b>
          </div>
          <div className="summary-line">
            <span>Số phòng / khách</span>
            <b>
              {params.rooms} phòng · {params.adults} người lớn
              {Number(params.children) > 0
                ? ` · ${params.children} trẻ em`
                : ""}
            </b>
          </div>
          {tripValid && (
            <div className="summary-line">
              <span>Thời gian lưu trú</span>
              <b>
                {Math.round(
                  (Date.parse(params.checkOut) - Date.parse(params.checkIn)) /
                    86400000,
                )}{" "}
                đêm
              </b>
            </div>
          )}
          {rate.data?.referenceNightlyPrice != null && (
            <>
              <small>Giá hiển thị mỗi phòng/đêm</small>
              <strong>{money(rate.data.referenceNightlyPrice)}</strong>
            </>
          )}
          <p className="muted-note">
            Giá hiển thị chưa phải tổng tiền. Chính sách và giá từng đêm được
            chốt vào đơn trước khi thanh toán.
          </p>
        </aside>
      </div>
    </main>
  );
}
