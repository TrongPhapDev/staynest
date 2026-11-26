import Link from "next/link";
import { Icon } from "../../components/shared/icon";
import styles from "./hub.module.css";

export default function PartnerHubLanding() {
  return (
    <div className={styles.hub}>
      {/* Top White Sticky Header */}
      <header className={styles.header}>
        <div className={`${styles.wrap} ${styles.headerInner}`}>
          <div className={styles.headerLeft}>
            <Link href="/partner" className={styles.brandRow}>
              <span className={styles.brandMark}>S</span>
              <span className={styles.brandWord}>staynest</span>
              <span className={styles.brandPipe} aria-hidden="true" />
              <span className={styles.brandHub}>Partner Hub</span>
            </Link>
            <nav className={styles.nav} aria-label="Điều hướng Partner Hub">
              <a href="#tong-quan">Tổng quan</a>
              <a href="#lich-phong">Quản lý phòng trống</a>
              <a href="#hieu-suat">Phân tích hiệu suất</a>
              <Link href="/help">Trợ giúp Đối tác</Link>
              <Link href="/">Trang đặt phòng</Link>
            </nav>
          </div>

          <div className={styles.headerRight}>
            <span className={styles.langPill} aria-label="Ngôn ngữ Tiếng Việt">VN</span>
            <Link href="/partner/login" className={styles.cta}>
              StayNest Partner Portal
            </Link>
          </div>
        </div>
      </header>

      <main id="noi-dung-chinh" tabIndex={-1}>
        {/* Hero Gradient Banner */}
        <section className={styles.hero}>
          <div className={`${styles.wrap} ${styles.heroGrid}`}>
            <div>
              <h1 className={styles.heroTitle}>
                Chào mừng đến với
                <br />
                StayNest Partner Portal
              </h1>
              <p className={styles.heroSub}>
                Giải pháp quản lý toàn diện, mạnh mẽ và tối ưu cho đối tác — giúp bạn vận hành cơ sở lưu trú, điều chỉnh giá phòng và phát triển doanh thu dễ dàng cùng StayNest.
              </p>
              <Link href="/partner/login" className={styles.cta}>
                Đến StayNest Partner Portal
              </Link>
            </div>

            <div className={styles.heroEmblem} aria-hidden="true">
              <span className={styles.heroMarkLg}>S</span>
              <div className={styles.heroLockup}>
                <small>staynest</small>
                <strong>Partner Portal</strong>
              </div>
            </div>
          </div>
        </section>

        {/* Centered Intro Band */}
        <section className={styles.introBand}>
          <div className={styles.wrap}>
            <h2>Không chỉ là một cổng quản lý</h2>
            <p>
              StayNest Partner Portal mang đến trải nghiệm hiện đại trong vận hành hàng ngày, theo dõi doanh thu minh bạch và quản lý đặt phòng chuyên nghiệp dù quý đối tác kinh doanh khách sạn, resort, villa hay homestay.
            </p>
          </div>
        </section>

        {/* Feature 1: Overview Dashboard (Text Left, Desktop + Mobile Mockup Right) */}
        <section className={styles.featureSection} id="tong-quan">
          <div className={`${styles.wrap} ${styles.featureGrid}`}>
            <div className={styles.featureCopy}>
              <h2>Theo dõi mọi hoạt động kinh doanh trên một giao diện duy nhất</h2>
              <p>
                Xem lượt đặt phòng, số đêm phòng, giá trị trung bình mỗi đêm (ADR), doanh thu thực nhận và danh sách khách sắp nhận phòng tại cùng một nơi — giúp quý đối tác nhanh chóng nắm bắt hiệu quả kinh doanh mà không cần tổng hợp thủ công.
              </p>
            </div>
            <div className={styles.deviceStage}>
              <div className={styles.desktopFrame}>
                <img
                  src="/images/partner-hub/overview.png"
                  alt="Giao diện Tổng quan kinh doanh StayNest Partner Portal"
                />
              </div>
              <div className={styles.mobileFloat}>
                <img
                  src="/images/partner-hub/mobile-overview.png"
                  alt="Giao diện StayNest Partner trên di động"
                />
              </div>
            </div>
          </div>
        </section>

        {/* Feature 2: Rates & Availability Calendar (Visual Left, Text Right) */}
        <section className={styles.featureSection} id="lich-phong">
          <div className={`${styles.wrap} ${styles.featureGrid} ${styles.featureGridReverse}`}>
            <div className={styles.desktopFrame}>
              <img
                src="/images/partner-hub/inventory.png"
                alt="Lịch quản lý giá bán và phòng trống StayNest Partner Portal"
              />
            </div>
            <div className={styles.featureCopy}>
              <h2>Quản lý tình trạng phòng trống nhanh hơn</h2>
              <p>
                Cập nhật hạng phòng, số phòng mở bán và giá theo từng ngày hoặc cập nhật hàng loạt (Bulk update) trực tiếp trên lịch 3 cột trực quan — giảm thiểu thao tác lặp đi lặp lại để quý đối tác an tâm vận hành.
              </p>
            </div>
          </div>
        </section>

        {/* Feature 3: Performance & Reviews (Text Left, Visual Right) */}
        <section className={styles.featureSection} id="hieu-suat">
          <div className={`${styles.wrap} ${styles.featureGrid}`}>
            <div className={styles.featureCopy}>
              <h2>Nắm bắt xu hướng và tối ưu hiệu suất</h2>
              <p>
                Vượt xa những số liệu tức thời, báo cáo hiệu suất hiển thị trực quan doanh thu theo ngày, phân bổ trạng thái đơn đặt phòng và điểm đánh giá thực tế từ khách lưu trú — giúp quý đối tác tự tin đưa ra quyết định điều chỉnh giá và dịch vụ.
              </p>
            </div>
            <div className={styles.desktopFrame}>
              <img
                src="/images/partner-hub/performance.png"
                alt="Báo cáo hiệu suất kinh doanh và đánh giá khách hàng StayNest"
              />
            </div>
          </div>
        </section>

        {/* Full-Width Dark Photo CTA Banner */}
        <section className={styles.closeBanner}>
          <h2>Một nền tảng duy nhất để quản lý và tăng trưởng cùng StayNest</h2>
          <p>
            Dù quý đối tác đã đồng hành cùng StayNest hay mới bắt đầu thiết lập cơ sở lưu trú đầu tiên, hãy đăng nhập ngay hôm nay để khám phá giao diện Partner Portal mới.
          </p>
          <Link href="/partner/login" className={styles.cta}>
            Đến Partner Portal
          </Link>
        </section>
      </main>

      {/* Partner Hub Footer */}
      <footer className={styles.footer}>
        <div className={styles.wrap}>
          <Link href="/partner" className={styles.brandRow}>
            <span className={styles.brandMark}>S</span>
            <span className={styles.brandWord}>staynest</span>
            <span className={styles.brandPipe} aria-hidden="true" />
            <span className={styles.brandHub}>Partner Hub</span>
          </Link>

          <div className={styles.footerCols}>
            <div className={styles.footerCol}>
              <h3>Liên hệ</h3>
              <ul>
                <li>
                  <a href="mailto:letrongphap.work@gmail.com" className={styles.contactLink}>
                    <Icon name="mail" size={16} className={styles.contactIcon} />
                    <span>letrongphap.work@gmail.com</span>
                  </a>
                </li>
                <li>
                  <a href="tel:0358059277" className={styles.contactLink}>
                    <Icon name="phone" size={16} className={styles.contactIcon} />
                    <span>0358059277</span>
                  </a>
                </li>
                <li>
                  <a
                    href="https://github.com/TrongPhapDev"
                    target="_blank"
                    rel="noreferrer"
                    className={styles.contactLink}
                  >
                    <Icon name="external" size={16} className={styles.contactIcon} />
                    <span>github.com/TrongPhapDev</span>
                  </a>
                </li>
              </ul>
            </div>
            <div className={styles.footerCol}>
              <h3>Cổng đối tác</h3>
              <ul>
                <li><Link href="/partner/login">Đăng nhập Partner Portal</Link></li>
                <li><Link href="/partner/overview">Tổng quan vận hành</Link></li>
                <li><Link href="/partner/inventory">Lịch giá &amp; phòng trống</Link></li>
              </ul>
            </div>
            <div className={styles.footerCol}>
              <h3>Khách lưu trú</h3>
              <ul>
                <li><Link href="/">Trang chủ đặt phòng StayNest</Link></li>
                <li><Link href="/destinations">Khám phá điểm đến Việt Nam</Link></li>
                <li><Link href="/bookings">Quản lý chuyến đi</Link></li>
              </ul>
            </div>
            <div className={styles.footerCol}>
              <h3>Trợ giúp</h3>
              <ul>
                <li><Link href="/help">Trung tâm trợ giúp</Link></li>
                <li><Link href="/partner/login">Thiết lập cơ sở lưu trú với StayNest</Link></li>
                <li><Link href="/about">Giới thiệu StayNest</Link></li>
              </ul>
            </div>
          </div>

          <div className={styles.footerBottom}>
            <span>© {new Date().getFullYear()} StayNest Partner Hub. Bảo lưu mọi quyền.</span>
            <span>Tiếng Việt · VND</span>
          </div>
        </div>
      </footer>
    </div>
  );
}
