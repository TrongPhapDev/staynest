import Link from "next/link";
import { Header } from "../../components/shared/header";
import { SiteFooter } from "../../components/shared/site-footer";
import { Icon } from "../../components/shared/icon";
export const metadata = { title: "Giới thiệu StayNest" };
export default function AboutPage() {
  return (
    <>
      <Header />
      <main id="noi-dung-chinh" tabIndex={-1} className="about-page">
        <section className="info-hero">
          <div className="container">
            <nav className="breadcrumbs" aria-label="Đường dẫn">
              <Link href="/">Trang chủ</Link>
              <span>/</span>
              <span>Về StayNest</span>
            </nav>
            <span className="eyebrow">MỘT NƠI DỪNG CHÂN</span>
            <h1>
              Chọn chỗ nghỉ.
              <br />
              Bắt đầu hành trình của bạn.
            </h1>
            <p>
              StayNest là dự án đặt chỗ lưu trú, kết nối trải nghiệm tìm và đặt
              phòng với việc quản lý chỗ nghỉ của chủ cơ sở.
            </p>
            <Link className="blue-button" href="/#tim-phong">
              Khám phá chỗ nghỉ <Icon name="arrow" size={16} />
            </Link>
          </div>
        </section>
        <section className="container about-principles">
          <div>
            <Icon name="search" size={27} />
            <h2>Tìm theo chuyến đi</h2>
            <p>
              Điểm đến, ngày ở và số khách là cơ sở để kiểm tra phòng phù hợp.
            </p>
          </div>
          <div>
            <Icon name="calendar" size={27} />
            <h2>Thông tin rõ ràng</h2>
            <p>
              Phân biệt giá hiển thị với tổng giá đã chốt và xem điều kiện hủy
              trước khi quyết định.
            </p>
          </div>
          <div>
            <Icon name="people" size={27} />
            <h2>Theo dõi trong một nơi</h2>
            <p>
              Xem trạng thái đơn, thông tin lưu trú và lịch sử thanh toán từ tài
              khoản của bạn.
            </p>
          </div>
        </section>
        <section className="container about-demo">
          <span className="eyebrow">TRƯỚC CHUYẾN ĐI</span>
          <h2>Thông tin rõ ràng cho mỗi kỳ nghỉ</h2>
          <p>Xem thông tin chỗ nghỉ, điều kiện hủy và tổng giá rõ ràng trước khi xác nhận đặt phòng. Hình ảnh và thông tin tiện nghi thực tế giúp bạn luôn an tâm lựa chọn.</p>
          <p>Hệ thống hỗ trợ thanh toán bảo mật và tiện lợi qua cổng VNPAY.</p>
          <Link className="text-link" href="/help">
            Xem hướng dẫn sử dụng →
          </Link>
        </section>
      </main>
      <SiteFooter />
    </>
  );
}
