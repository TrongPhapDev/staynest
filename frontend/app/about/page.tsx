import Link from "next/link";
import { Header } from "../../components/header";
import { SiteFooter } from "../../components/site-footer";
import { Icon } from "../../components/icon";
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
              Phân biệt giá tham khảo với tổng giá đã chốt và xem điều kiện hủy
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
          <span className="eyebrow">VỀ PHIÊN BẢN BẠN ĐANG XEM</span>
          <h2>Một dự án đang được phát triển</h2>
          <p>
            Bản hiện tại phục vụ trải nghiệm và kiểm thử. Các chỗ nghỉ có nhãn
            [DEMO] là dữ liệu mẫu. Ảnh điểm đến chỉ minh họa cho thành phố,
            không phải ảnh của từng chỗ nghỉ.
          </p>
          <p>
            Thanh toán thật chưa được mở trong môi trường demo. Các trạng thái
            đơn và điều kiện hủy cần được xem trong chi tiết đơn, không suy ra
            từ một thông báo trên đường dẫn.
          </p>
          <Link className="text-link" href="/help">
            Xem hướng dẫn sử dụng →
          </Link>
        </section>
      </main>
      <SiteFooter />
    </>
  );
}
