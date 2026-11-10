"use client";
import { getBooking, getPaymentHistory } from "../../lib/shared/api/booking";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useApiClient } from "../shared/auth-provider";
import {
  type Booking,
  type PaymentHistory,
  money,
  statusNames,
} from "../../types/shared/booking";
import { BookingSteps } from "../shared/trip-ui";
import { ErrorBox, Status } from "../shared/app-ui";

export function PaymentReturnStatus({ bookingId }: { bookingId: string }) {
  const { api } = useApiClient();
  const [result, setResult] = useState<{
    booking: Booking;
    history: PaymentHistory;
  } | null>(null);
  const [loading, setLoading] = useState(true),
    [error, setError] = useState(""),
    [revision, setRevision] = useState(0),
    [polling, setPolling] = useState(true),
    [checkedAt, setCheckedAt] = useState<Date | null>(null);
  useEffect(() => {
    let active = true;
    let timer: ReturnType<typeof setTimeout>;
    let polls = 0;
    setLoading(true);
    setPolling(true);
    setCheckedAt(null);
    setError("");
    setResult(null);
    async function check() {
      try {
        const [booking, history] = await Promise.all([
          getBooking(api, bookingId),
          getPaymentHistory(api, bookingId),
        ]);
        if (!active) return;
        setResult({ booking, history });
        setError("");
        setCheckedAt(new Date());
        if (booking.status === "PENDING" && ++polls < 18) {
          timer = setTimeout(check, 7000);
        } else {
          setPolling(false);
        }
      } catch (cause) {
        if (active) {
          if (++polls < 18) timer = setTimeout(check, 7000);
          else setPolling(false);
          setError(
            cause instanceof Error
              ? cause.message
              : "Chưa kiểm tra được trạng thái.",
          );
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    void check();
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [bookingId, revision]);
  const booking = result?.booking;
  const accepted = result?.history.acceptedPaymentId;
  const paid = booking?.status === "CONFIRMED" && accepted != null;
  const free = booking?.status === "CONFIRMED" && booking.totalPrice === 0;
  const title = loading
    ? "Đang kiểm tra đơn của bạn"
    : !booking
      ? "Chưa xác định được kết quả"
      : paid
        ? "Đơn đã xác nhận thanh toán"
        : free
          ? "Đơn 0đ đã được xác nhận"
          : booking.status === "PENDING"
            ? "Đang chờ xác nhận thanh toán"
            : `Đơn ${statusNames[booking.status]?.toLowerCase() || booking.status}`;
  return (
    <>
      <BookingSteps current={3} />
      <section
        className="payment-return-card"
        aria-live="polite"
        aria-busy={loading}
      >
        <span
          className={`return-symbol ${paid || free ? "return-success" : ""}`}
          aria-hidden="true"
        >
          {paid || free ? "✓" : error ? "!" : "↻"}
        </span>
        <span className="eyebrow">ĐƠN #{bookingId}</span>
        <h1>{title}</h1>
        <p>
          Trạng thái bên dưới được lấy từ hệ thống StayNest. Thông báo trên
          đường dẫn cổng thanh toán không tự xác nhận giao dịch.
        </p>
        {error && <ErrorBox message={error} />}
        {booking?.status === "PENDING" && (
          <div className="return-polling-note" role="status">
            <p>{polling ? "Tự động kiểm tra trạng thái mỗi 7 giây, tối đa khoảng 2 phút." : "Đã tạm dừng kiểm tra tự động. Máy chủ chưa nhận được xác nhận; bấm Kiểm tra lại để tiếp tục."}</p>
            {checkedAt && <small>Lần kiểm tra gần nhất: {checkedAt.toLocaleTimeString("vi-VN")}</small>}
            {!polling && <p>Nếu cổng báo thành công nhưng đơn vẫn chờ, giữ thông tin giao dịch để đối chiếu. Không thanh toán thêm lần nữa.</p>}
          </div>
        )}
        {booking && (
          <div className="return-booking-summary">
            <Status value={booking.status} />
            <strong>{money(booking.totalPrice)}</strong>
            <p>
              {booking.status === "PENDING"
                ? "Nếu vừa thanh toán, bạn không cần trả tiền thêm. Chờ hệ thống cập nhật hoặc kiểm tra lại."
                : booking.status === "EXPIRED"
                  ? "Thời gian giữ phòng đã hết. Nếu đã bị trừ tiền, giữ chứng từ và kiểm tra lịch sử trong chi tiết đơn."
                  : booking.status === "CANCELLED"
                    ? "Đơn đã hủy. Tình trạng hoàn tiền, nếu có, nằm trong lịch sử thanh toán của đơn."
                    : free
                      ? "Đơn này không yêu cầu thanh toán."
                      : "Mở chi tiết đơn để xem thông tin lưu trú và lịch sử giao dịch."}
            </p>
          </div>
        )}
        <div className="return-actions">
          <Link className="blue-button" href={`/bookings/${bookingId}`}>
            Xem chi tiết đơn
          </Link>
          <button
            className="outline-button"
            disabled={loading}
            onClick={() => setRevision((v) => v + 1)}
          >
            Kiểm tra lại
          </button>
          <Link className="text-link" href="/bookings">
            Tất cả đơn của tôi
          </Link>
        </div>
      </section>
    </>
  );
}
