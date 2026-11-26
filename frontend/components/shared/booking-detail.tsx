"use client";
import { getBooking, getPaymentHistory, initiatePayment, resumePayment } from "../../lib/shared/api/booking";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useApiClient } from "./auth-provider";
import { PortalApiError as ApiError } from "../../lib/shared/session-client";
import { intent, resolved, discardResolvedIntent } from "../../lib/shared/idempotency";
import { useAuth } from "./auth-provider";
import {
  type Booking,
  type PaymentHistory,
  money,
  time,
} from "../../types/shared/booking";
import { ErrorBox, Status, Pager } from "./app-ui";
import { BookingSteps, displayDate } from "./trip-ui";
import { useInlineValidation } from "./inline-validation";

function gatewayUrl(value: string) {
  try {
    const url = new URL(value);
    const hosts = [
      "sandbox.vnpayment.vn",
      "pay.vnpay.vn",
      "test-payment.momo.vn",
      "payment.momo.vn",
      "checkout.stripe.com",
    ];
    return url.protocol === "https:" && hosts.includes(url.hostname)
      ? url.href
      : null;
  } catch {
    return null;
  }
}
export function BookingDetail({ id }: { id: string }) {
  const { api } = useApiClient();
  const { user, portal } = useAuth();
  const [booking, setBooking] = useState<Booking | null>(null),
    [history, setHistory] = useState<PaymentHistory | null>(null),
    [error, setError] = useState(""),
    [message, setMessage] = useState(""),
    [busy, setBusy] = useState(false),
    [page, setPage] = useState(0),
    [version, setVersion] = useState(0),
    [cancel, setCancel] = useState(false),
    [method, setMethod] = useState("VNPAY"),
    [now, setNow] = useState(Date.now()),
    [ownsProperty, setOwnsProperty] = useState(false);
  const lock = useRef(false);
  const cancellation = useInlineValidation({ reason: { required: "Vui lòng nhập lý do hủy đơn." } });
  useEffect(() => {
    if (booking && !["PENDING", "CONFIRMED"].includes(booking.status))
      setCancel(false);
  }, [booking?.status]);
  useEffect(() => {
    let mounted = true;
    let timer: ReturnType<typeof setTimeout>;
    async function load() {
      try {
        const result = await getBooking(api, id);
        if (!mounted) return;
        setBooking(result);
        setError("");
        try {
          const payments = await getPaymentHistory(api, id, page);
          if (mounted) setHistory(payments);
        } catch (cause) {
          if (mounted) {
            setHistory(null);
            setError(
              cause instanceof Error
                ? cause.message
                : "Chưa tải được lịch sử thanh toán.",
            );
          }
        }
        if (
          mounted &&
          ["PENDING", "CONFIRMED", "CANCELLED"].includes(result.status)
        )
          timer = setTimeout(() => {
            if (document.visibilityState === "visible") void load();
            else timer = setTimeout(load, 10000);
          }, 7000);
      } catch (cause) {
        if (mounted)
          setError(
            cause instanceof Error ? cause.message : "Chưa tải được đơn.",
          );
      }
    }
    void load();
    return () => {
      mounted = false;
      clearTimeout(timer);
    };
  }, [id, page, version]);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, []);
  async function mutation(path: string, body?: unknown) {
    if (lock.current) return;
    lock.current = true;
    setBusy(true);
    setMessage("");
    try {
      await api(path, {
        method: "POST",
        ...(body === undefined ? {} : { body: JSON.stringify(body) }),
      });
      setMessage("Đã xử lý. Đang cập nhật trạng thái mới nhất.");
      setCancel(false);
      setVersion((v) => v + 1);
    } catch (cause) {
      setError(
        cause instanceof Error ? cause.message : "Chưa xử lý được yêu cầu.",
      );
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  const knownFailed =
    page === 0 &&
    !history?.attempts.content.some(
      (attempt) => attempt.paymentStatus === "PENDING",
    ) &&
    history?.attempts.content.find(
      (attempt) => attempt.paymentMethod === method,
    )?.paymentStatus === "FAILED";
  useEffect(() => {
    let mounted = true;
    setOwnsProperty(false);
    if (user?.role === "PARTNER" && booking)
      api(`partner/properties/mine/${booking.propertyId}`)
        .then(() => {
          if (mounted) setOwnsProperty(true);
        })
        .catch(() => {});
    return () => {
      mounted = false;
    };
  }, [user?.role, booking?.propertyId]);
  async function pay(newAttempt = false) {
    if (lock.current) return;
    lock.current = true;
    setBusy(true);
    setError("");
    const namespace = `staynest:payment:${user!.id}:${id}:${method}`;
    let key: Awaited<ReturnType<typeof intent>> | undefined;
    try {
      if (newAttempt) {
        if (!knownFailed)
          throw new Error("Chưa có xác nhận lần thanh toán trước thất bại.");
        discardResolvedIntent(namespace, true);
      }
      const payload = { bookingId: Number(id), paymentMethod: method };
      key = await intent(namespace, payload);
      const latest = await getPaymentHistory(api, id, 0);
      const pending = latest.attempts.content.some(attempt => attempt.paymentStatus === "PENDING");
      let response;
      try {
        response = pending ? await resumePayment(api, id) : await initiatePayment(api, payload, key.key);
      } catch (cause) {
        if (!(cause instanceof ApiError) || cause.status !== 409 || pending) throw cause;
        const refreshed = await getPaymentHistory(api, id, 0);
        if (!refreshed.attempts.content.some(attempt => attempt.paymentStatus === "PENDING")) throw cause;
        response = await resumePayment(api, id);
      }
      if (response.paymentUrl) {
        const url = gatewayUrl(response.paymentUrl);
        if (!url)
          throw new Error(
            "Địa chỉ thanh toán không thuộc cổng được hỗ trợ. Không chuyển hướng; hãy liên hệ quản trị viên.",
          );
        resolved(namespace, key);
        window.location.assign(url);
      } else {
        setMessage(
          "Chưa có liên kết thanh toán. Kiểm tra lịch sử và thử lại cùng yêu cầu; không coi đây là thanh toán thành công.",
        );
        setVersion((v) => v + 1);
      }
    } catch (cause) {
      if (
        key &&
        cause instanceof ApiError &&
        cause.status >= 400 &&
        cause.status < 500
      )
        resolved(namespace, key);
      setError(
        cause instanceof Error
          ? cause.message
          : "Chưa khởi tạo được thanh toán.",
      );
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  if (!booking)
    return (
      <main
        id="noi-dung-chinh"
        tabIndex={-1}
        className="container account-page"
      >
        {error ? (
          <ErrorBox message={error} retry={() => setVersion((v) => v + 1)} />
        ) : (
          <p>Đang tải đơn phòng…</p>
        )}
        <Link className="text-link" href="/bookings">
          Đơn của tôi
        </Link>
      </main>
    );
  const seconds = booking.expiresAt
    ? Math.max(0, Math.floor((Date.parse(booking.expiresAt) - now) / 1000))
    : 0;
  const manager =
    user?.role === "ADMIN" || (user?.role === "PARTNER" && ownsProperty);
  return (
    <main id="noi-dung-chinh" tabIndex={-1} className="container account-page">
      {!manager && <BookingSteps current={3} />}
      <Link
        className="back-link"
        href={portal === "guest" ? "/bookings" : `/${portal}/bookings`}
      >
        Danh sách đơn
      </Link>
      <div className="page-heading booking-title">
        <div>
          <span className="eyebrow">HÀNH TRÌNH CỦA BẠN</span>
          <h1>Đơn phòng #{booking.id}</h1>
        </div>
        <Status value={booking.status} />
      </div>
      {!manager && booking.status === "COMPLETED" && (
        <section className="surface-card">
          <h2>Chia sẻ trải nghiệm sau chuyến đi</h2>
          <p>Bạn có thể gửi một đánh giá cho lượt lưu trú đã hoàn tất này.</p>
          <Link className="blue-button" href={`/properties/${booking.propertyId}#danh-gia`}>
            Viết hoặc xem đánh giá
          </Link>
        </section>
      )}
      <section
        className={`booking-state-note booking-state-${booking.status.toLowerCase()}`}
        aria-label="Tình trạng đơn hiện tại"
      >
        <strong>
          {booking.status === "PENDING"
            ? seconds > 0
              ? "Đang giữ phòng, chưa xác nhận thanh toán"
              : "Đã hết thời gian đếm ngược"
            : booking.status === "CONFIRMED"
              ? "Chuyến đi của bạn đã được xác nhận"
              : booking.status === "CANCELLED"
                ? "Đơn đã hủy"
                : booking.status === "EXPIRED"
                  ? "Đơn đã hết hạn giữ phòng"
                  : "Cập nhật lưu trú"}
        </strong>
        <p>
          {booking.status === "PENDING"
            ? seconds > 0
              ? "Hoàn tất thanh toán trong thời gian còn lại. Nếu vừa trả tiền, chờ trạng thái máy chủ cập nhật trước khi thử lại."
              : "Hệ thống đang đối chiếu trạng thái. Đừng thanh toán thêm; kiểm tra lịch sử nếu bạn đã bị trừ tiền."
            : booking.status === "CANCELLED"
              ? "Đơn không còn hiệu lực. Hoàn tiền, nếu có, được theo dõi riêng trong lịch sử thanh toán."
              : booking.status === "EXPIRED"
                ? "Phòng không còn được giữ bởi đơn này. Bạn có thể tìm lại chỗ nghỉ; nếu đã trả tiền, theo dõi lịch sử giao dịch."
                : booking.status === "CONFIRMED"
                  ? "Xem ngày nhận/trả phòng, thông tin liên hệ và điều kiện hủy bên dưới."
                  : "Thông tin và trạng thái dưới đây lấy từ hệ thống, không thay đổi khi bạn tải lại trang."}
        </p>
      </section>
      {error && (
        <ErrorBox message={error} retry={() => setVersion((v) => v + 1)} />
      )}{" "}
      {message && (
        <p className="success-box" role="status">
          {message}
        </p>
      )}
      <div className="checkout-grid">
        <div>
          <section className="surface-card">
            <h2>Thông tin lưu trú</h2>
            <div className="summary-line">
              <span>Nhận phòng</span>
              <b>{displayDate(booking.checkInDate)}</b>
            </div>
            <div className="summary-line">
              <span>Trả phòng</span>
              <b>{displayDate(booking.checkOutDate)}</b>
            </div>
            <p>
              {booking.adults} người lớn · {booking.children} trẻ em ·{" "}
              {booking.details[0]?.quantity || 1} phòng
            </p>
            <p className="muted-note">
              {booking.contactName} · {booking.contactEmail} ·{" "}
              {booking.contactPhone}
            </p>
            <Link
              className="text-link"
              href={`/properties/${booking.propertyId}`}
            >
              Thông tin chỗ nghỉ
            </Link>
            <h3>Giá từng đêm đã chốt</h3>
            <div className="table-scroll">
              <table>
                <thead>
                  <tr>
                    <th>Đêm</th>
                    <th>Số phòng</th>
                    <th>Giá mỗi phòng</th>
                  </tr>
                </thead>
                <tbody>
                  {booking.details.map((night) => (
                    <tr key={night.stayDate}>
                      <td>{displayDate(night.stayDate)}</td>
                      <td>{night.quantity}</td>
                      <td>{money(night.pricePerNight)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
          <section className="surface-card">
            <h2>Chính sách hủy của đơn</h2>
            <p>{booking.policySnapshot.policyName}</p>
            <p>
              {booking.policySnapshot.isRefundable
                ? `Mốc miễn phí: ${time(booking.policySnapshot.freeCancelDeadlineAt)}. Sau mốc đó phạt ${booking.policySnapshot.penaltyPercent}%.`
                : "Gói không hoàn tiền khi hủy sau xác nhận."}
            </p>
            <small>
              Đây là chính sách đã chốt vào đơn, không thay đổi theo cấu hình
              gói mới.
            </small>
          </section>
        </div>
        <aside>
          <section className="surface-card checkout-summary">
            <h2>Tổng tiền chính thức</h2>
            <div className="summary-line">
              <span>Giá gốc</span>
              <b>{money(booking.originalPrice)}</b>
            </div>
            <div className="summary-line">
              <span>Giảm giá</span>
              <b>{money(booking.discountAmount)}</b>
            </div>
            <strong>{money(booking.totalPrice)}</strong>
            {portal === "guest" && booking.status === "PENDING" && (
              <>
                <div className={`expiry-box${seconds === 0 ? " expiry-box--expired" : ""}`}>
                  {seconds > 0
                    ? `Còn ${Math.floor(seconds / 60)} phút ${seconds % 60} giây giữ phòng`
                    : "Hết thời gian giữ phòng. Hệ thống đang cập nhật trạng thái đơn."}
                </div>
                {seconds > 0 && (
                  <>
                    <label>
                      Cổng thanh toán
                      <select
                        value={method}
                        onChange={(e) => setMethod(e.target.value)}
                        disabled={busy}
                      >
                        <option value="VNPAY">VNPAY</option>
                      </select>
                    </label>
                    <button
                      className="blue-button"
                      disabled={busy}
                      onClick={() => void pay()}
                    >
                      {busy ? "Đang xử lý…" : "Tiếp tục thanh toán"}
                    </button>
                    {knownFailed && (
                      <button
                        className="outline-button"
                        disabled={busy}
                        onClick={() => void pay(true)}
                      >
                        Bắt đầu lần thanh toán mới
                      </button>
                    )}
                    <p className="muted-note">
                      Kết quả thanh toán được cập nhật sau khi hệ thống xác minh giao dịch.
                    </p>
                  </>
                )}
                {seconds === 0 && (
                  <p className="muted-note">
                    Vui lòng tạo đơn mới để tiếp tục đặt phòng.{" "}
                    <Link className="text-link" href="/">Tìm chỗ nghỉ</Link>
                  </p>
                )}
              </>
            )}
            {portal !== "partner" && ["PENDING", "CONFIRMED"].includes(booking.status) && (
              <button
                className="danger-button"
                disabled={busy}
                onClick={() => {
                  cancellation.clear("reason");
                  setCancel((v) => !v);
                }}
              >
                Yêu cầu hủy đơn
              </button>
            )}
            {cancel && (
              <form
                {...cancellation.formProps}
                className="app-form cancel-form"
                onSubmit={(e) => {
                  e.preventDefault();
                  if (!cancellation.validate(e.currentTarget)) return;
                  const reason = String(
                    new FormData(e.currentTarget).get("reason"),
                  );
                  void mutation(`bookings/${id}/cancel`, { reason });
                }}
              >
                <label>
                  Lý do hủy
                  <textarea {...cancellation.field("reason")} required maxLength={255} />
                  {cancellation.error("reason")}
                </label>
                <div className="cancellation-warning">
                  <strong>Kiểm tra trước khi xác nhận hủy</strong>
                  <p>
                    {booking.status === "PENDING"
                      ? "Đơn đang chờ thanh toán sẽ ngừng giữ phòng sau khi hủy."
                      : booking.policySnapshot.isRefundable
                        ? `Áp dụng chính sách ${booking.policySnapshot.policyName}. Mốc miễn phí: ${time(booking.policySnapshot.freeCancelDeadlineAt)}; sau đó phạt ${booking.policySnapshot.penaltyPercent}%.`
                        : "Gói không hoàn tiền sau xác nhận. Hãy cân nhắc trước khi hủy."}
                  </p>
                  <small>
                    Hủy đơn và hoàn tiền là hai trạng thái riêng. Theo dõi kết
                    quả hoàn tiền trong lịch sử thanh toán.
                  </small>
                </div>
                <button
                  type="button"
                  className="outline-button"
                  disabled={busy}
                  onClick={() => setCancel(false)}
                >
                  Giữ lại đơn
                </button>
                <button className="danger-button" disabled={busy} aria-busy={busy}>
                  {busy ? "Đang hủy đơn…" : "Xác nhận hủy đơn"}
                </button>
              </form>
            )}
          </section>
          {manager && (
            <section className="surface-card">
              <h2>Thao tác lưu trú</h2>
              {booking.status === "CONFIRMED" && (
                <>
                  <button
                    className="blue-button"
                    disabled={busy}
                    onClick={() => void mutation(`bookings/${id}/check-in`)}
                  >
                    Xác nhận khách nhận phòng
                  </button>
                  <button
                    className="outline-button"
                    disabled={busy}
                    onClick={() => void mutation(`bookings/${id}/no-show`)}
                  >
                    Xác nhận khách không đến
                  </button>
                </>
              )}
              {booking.status === "CHECKED_IN" && (
                <button
                  className="blue-button"
                  disabled={busy}
                  onClick={() => void mutation(`bookings/${id}/complete`)}
                >
                  Hoàn tất lưu trú
                </button>
              )}
              <p className="muted-note">
                Máy chủ kiểm tra lại quyền sở hữu, thời điểm và trạng thái trước
                khi cập nhật.
              </p>
            </section>
          )}
        </aside>
      </div>
      <section className="surface-card">
        <h2>Lịch sử thanh toán & hoàn tiền</h2>
        {history?.attempts.content.length === 0 && (
          <p>Chưa có lần thanh toán.</p>
        )}
        {history && (
          <>
            <div className="table-scroll">
              <table>
                <thead>
                  <tr>
                    <th>Lần</th>
                    <th>Phương thức</th>
                    <th>Trạng thái</th>
                    <th>Số tiền</th>
                    <th>Hoàn tiền</th>
                    <th>Thời điểm</th>

                  </tr>
                </thead>
                <tbody>
                  {history.attempts.content.map((attempt) => (
                    <tr key={attempt.paymentId}>
                      <td>
                        #{attempt.paymentId}
                        {history.acceptedPaymentId === attempt.paymentId && (
                          <small> · Được chấp nhận</small>
                        )}
                      </td>
                      <td>{attempt.paymentMethod}</td>
                      <td>
                        <Status value={attempt.paymentStatus} />
                      </td>
                      <td>{money(attempt.amount)}</td>
                      <td>
                        {money(attempt.refundAmount)}
                        {attempt.refundReason && (
                          <small className="refund-explanation">
                            {{
                              GUEST_CANCELLATION: "Do hủy đặt phòng",
                              LATE_PAYMENT: "Tiền đến sau hạn giữ phòng",
                              DUPLICATE_PAYMENT: "Thanh toán trùng",
                            }[attempt.refundReason] || "Theo yêu cầu hoàn tiền"}
                          </small>
                        )}
                        {attempt.paymentStatus === "REFUND_PENDING" && (
                          <small className="refund-explanation">
                            Yêu cầu hoàn tiền đã được ghi nhận; chưa xác nhận tiền đã hoàn.
                          </small>
                        )}
                        {attempt.refundedAt && (
                          <small className="refund-explanation">
                            Đã hoàn: {time(attempt.refundedAt)}
                          </small>
                        )}
                      </td>
                      <td>{time(attempt.paidAt || attempt.createdAt)}</td>

                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pager
              page={page}
              total={history.attempts.meta.totalPages}
              onChange={setPage}
            />
          </>
        )}
      </section>
    </main>
  );
}
