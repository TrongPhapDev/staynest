import { GuestAccountShell } from "../../components/guest/guest-account-shell";
import { BookingList } from "../../components/shared/booking-list";
export default function Bookings() {
  return <GuestAccountShell>
    <div className="page-heading"><span className="eyebrow">QUẢN LÝ CHUYẾN ĐI</span><h1>Đơn phòng của tôi</h1><p>Xem thông tin đặt phòng, thanh toán và lịch lưu trú của bạn.</p></div>
    <BookingList />
  </GuestAccountShell>;
}
