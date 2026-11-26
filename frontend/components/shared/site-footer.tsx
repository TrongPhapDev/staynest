import Link from "next/link";
import { destinations } from "../../lib/shared/destinations";
import { Icon } from "./icon";

export function SiteFooter() {
  return (
    <footer className="journey-footer">
      <div className="container footer-inner">
        <div className="footer-brand">
          <Link className="footer-wordmark" href="/">
            stay<span>nest</span>
          </Link>
          <p>
            Một nơi dừng chân.
            <br />
            Vạn điều để khám phá.
          </p>
          <Link className="footer-start" href="/#tim-phong">
            Tìm chỗ nghỉ
          </Link>
        </div>
        <nav className="footer-links" aria-label="Liên kết cuối trang">
          <section className="footer-contact">
            <h2>Liên hệ</h2>
            <a href="mailto:letrongphap.work@gmail.com">
              <Icon name="mail" size={16} />
              <span>letrongphap.work@gmail.com</span>
            </a>
            <a href="tel:+84358059277">
              <Icon name="phone" size={16} />
              <span>0358059277</span>
            </a>
            <a href="https://github.com/TrongPhapDev" target="_blank" rel="noopener noreferrer">
              <Icon name="external" size={16} />
              <span>github.com/TrongPhapDev</span>
            </a>
          </section>
          <section>
            <h2>Điểm đến</h2>
            {destinations.map((city) => (
              <Link key={city.slug} href={`/destinations/${city.slug}`}>
                {city.name}
              </Link>
            ))}
          </section>
          <section>
            <h2>Chuyến đi của bạn</h2>
            <Link href="/bookings">Đơn của tôi</Link>
            <Link href="/account">Tài khoản</Link>
            <Link href="/login">Đăng nhập</Link>
            <Link href="/register">Tạo tài khoản</Link>
          </section>
          <section>
            <h2>Về StayNest</h2>
            <Link href="/about">Giới thiệu StayNest</Link>
            <Link href="/partner">Cổng đối tác</Link>
            <Link href="/help">Trung tâm trợ giúp</Link>
          </section>
          <section>
            <h2>Trợ giúp</h2>
            <Link href="/help">Trung tâm trợ giúp</Link>
            <Link href="/help#dat-phong">Cách đặt phòng</Link>
            <Link href="/help#thanh-toan">Thanh toán & giữ chỗ</Link>
            <Link href="/help#huy-don">Hủy đơn & hoàn tiền</Link>
          </section>
        </nav>
        <div className="footer-bottom">
          <small>
            © {new Date().getFullYear()} StayNest · Khám phá Việt Nam theo cách
            của bạn.
          </small>
          <span>Tiếng Việt · VND</span>
        </div>
      </div>
    </footer>
  );
}
