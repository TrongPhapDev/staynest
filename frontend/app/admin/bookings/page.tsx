import { BookingList } from "../../../components/shared/booking-list";
export default function AllBookings() {
  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">VẬN HÀNH TOÀN HỆ THỐNG</span>
        <h1>Tất cả đơn phòng</h1>
        <p>
          Xem chi tiết đơn, lịch sử thanh toán và thử lại hoàn tiền trong từng
          đơn.
        </p>
      </div>
      <BookingList mode="all" />
    </>
  );
}
