import { Header } from "../../components/header";
import { AuthGate } from "../../components/auth-provider";
import { BookingList } from "../../components/booking-list";
export default function Bookings() {
  return (
    <>
      <Header />
      <AuthGate>
        <main id="noi-dung-chinh" tabIndex={-1} className="container account-page">
          <div className="page-heading">
            <span className="eyebrow">NHỮNG CHUYẾN ĐI CỦA BẠN</span>
            <h1>Đơn phòng của tôi</h1>
            <p>Theo dõi giữ chỗ, thanh toán và trạng thái lưu trú.</p>
          </div>
          <BookingList />
        </main>
      </AuthGate>
    </>
  );
}
