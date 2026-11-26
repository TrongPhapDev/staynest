"use client";
import { catalogLabel } from "../../lib/shared/catalog-label";
import { createBooking } from "../../lib/shared/api/booking";
import type { CheckoutCatalog as Catalog } from "../../types/shared/catalog";
import { BookingSteps, displayDate } from "../shared/trip-ui";
import { useState, useRef, useTransition } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { useAuth } from "../shared/auth-provider";
import { useApiClient } from "../shared/auth-provider";
import { PortalApiError as ApiError } from "../../lib/shared/session-client";
import { intent, resolved } from "../../lib/shared/idempotency";
import { type Booking, money } from "../../types/shared/booking";
import { ErrorBox, useApiData } from "../shared/app-ui";
import { dateInVietnam } from "../shared/search-form";
import { useInlineValidation } from "../shared/inline-validation";

type PromotionQuote = {
  code: string;
  originalPrice: number;
  discountAmount: number;
  totalPrice: number;
};

export function Checkout({ params }: { params: Record<string, string> }) {
  const { api } = useApiClient();
  const { user } = useAuth();
  const router = useRouter();
  const [openingBooking, startOpeningBooking] = useTransition();
  const [creating, setCreating] = useState(false),
    [error, setError] = useState(""),
    [uncertain, setUncertain] = useState(false);
  const [promoInput, setPromoInput] = useState("");
  const [quoting, setQuoting] = useState(false);
  const [promoQuote, setPromoQuote] = useState<PromotionQuote | null>(null);
  const [promoError, setPromoError] = useState("");
  const lock = useRef(false);
  const validation = useInlineValidation({
    contactName: { required: "Vui lòng nhập tên người liên hệ." },
    contactEmail: { required: "Vui lòng nhập email xác nhận.", invalid: "Email chưa đúng định dạng. Ví dụ: ban@example.com." },
    contactPhone: { required: "Vui lòng nhập số điện thoại." },
    promotionCode: { validate: (value) => value.trim() && !/^[A-Za-z0-9_-]{1,50}$/.test(value.trim()) ? "Mã giảm giá chỉ gồm chữ, số, dấu gạch ngang hoặc gạch dưới." : undefined },
  });
  const busy = creating || openingBooking;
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
  const estimatedSubtotal =
    tripValid && rate.data?.referenceNightlyPrice != null
      ? Math.round(rate.data.referenceNightlyPrice * Math.round(nights) * Number(params.rooms))
      : null;

  async function checkPromotionCode() {
    const code = promoInput.trim().toUpperCase();
    setPromoQuote(null);
    setPromoError("");
    if (!code) {
      setPromoError("Vui lòng nhập mã giảm giá cần kiểm tra.");
      return;
    }
    if (!/^[A-Za-z0-9_-]{1,50}$/.test(code)) {
      setPromoError("Mã giảm giá chỉ gồm chữ, số, dấu gạch ngang hoặc gạch dưới.");
      return;
    }
    if (estimatedSubtotal == null) {
      setPromoError("Chưa có giá tham khảo của gói để kiểm tra mã.");
      return;
    }
    setQuoting(true);
    try {
      const quote = await api<PromotionQuote>("promotions/quote", {
        method: "POST",
        body: JSON.stringify({ code, originalPrice: estimatedSubtotal }),
      });
      setPromoQuote(quote);
    } catch (cause) {
      setPromoError(
        cause instanceof Error ? cause.message : "Không thể áp dụng mã giảm giá này.",
      );
    } finally {
      setQuoting(false);
    }
  }
  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!valid || busy || lock.current) return;
    setError("");
    if (!validation.validate(event.currentTarget)) return;
    lock.current = true;
    setCreating(true);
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
      const bookingId = current.bookingId;
      if (bookingId) {
        startOpeningBooking(() => router.push(`/bookings/${bookingId}`));
        return;
      }
      setUncertain(true);
      const booking = await createBooking(api, payload, current.key);
      resolved(namespace, current, booking.id);
      startOpeningBooking(() => router.replace(`/bookings/${booking.id}`));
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
      setCreating(false);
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
          <form {...validation.formProps} className="app-form" onSubmit={submit}>
            <fieldset disabled={busy}>
              <label>
                Họ và tên người liên hệ
                <input
                  {...validation.field("contactName")}
                  readOnly={uncertain}
                  defaultValue={user?.fullName}
                  required
                  maxLength={150}
                  autoComplete="name"
                />
                {validation.error("contactName")}
              </label>
              <label>
                Email xác nhận
                <input
                  {...validation.field("contactEmail")}
                  readOnly={uncertain}
                  type="email"
                  defaultValue={user?.email}
                  required
                  maxLength={255}
                  autoComplete="email"
                />
                {validation.error("contactEmail")}
              </label>
              <label>
                Số điện thoại
                <input
                  {...validation.field("contactPhone")}
                  readOnly={uncertain}
                  type="tel"
                  required
                  maxLength={30}
                  autoComplete="tel"
                />
                {validation.error("contactPhone")}
              </label>
              <label>
                Mã giảm giá (không bắt buộc)
                <div style={{ display: "flex", gap: 8, alignItems: "stretch" }}>
                  <input
                    {...validation.field("promotionCode", "checkout-promotion-hint")}
                    value={promoInput}
                    onChange={(e) => {
                      setPromoInput(e.target.value);
                      if (promoQuote) setPromoQuote(null);
                      if (promoError) setPromoError("");
                    }}
                    readOnly={uncertain}
                    maxLength={50}
                    autoComplete="off"
                    placeholder="Nhập mã của bạn"
                    style={{ flex: 1, minWidth: 0 }}
                  />
                  <button
                    type="button"
                    className="outline-button"
                    disabled={busy || quoting || uncertain || estimatedSubtotal == null || !promoInput.trim()}
                    onClick={checkPromotionCode}
                    style={{ whiteSpace: "nowrap", flexShrink: 0 }}
                  >
                    {quoting ? "Đang kiểm tra…" : "Kiểm tra mã"}
                  </button>
                </div>
                {validation.error("promotionCode")}
                {promoError && (
                  <small role="alert" style={{ color: "#b91c1c", fontWeight: 500 }}>
                    {promoError}
                  </small>
                )}
                {promoQuote && (
                  <small
                    role="status"
                    style={{
                      display: "block",
                      marginTop: 6,
                      padding: "8px 10px",
                      borderRadius: 8,
                      background: "#ecfdf5",
                      border: "1px solid #a7f3d0",
                      color: "#065f46",
                    }}
                  >
                    Mã <strong>{promoQuote.code}</strong> hợp lệ: giảm tham khảo{" "}
                    <strong>{money(promoQuote.discountAmount)}</strong> (còn khoảng{" "}
                    <strong>{money(promoQuote.totalPrice)}</strong>). Giá cuối được chốt khi tạo đơn.
                  </small>
                )}
                <small id="checkout-promotion-hint">
                  Mã được kiểm tra lại trên máy chủ khi tạo đơn. Số tiền giảm và tổng tiền chính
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
            <button className="blue-button" disabled={busy || !valid} aria-busy={busy}>
              {openingBooking
                ? "Đang mở đơn…"
                : creating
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
