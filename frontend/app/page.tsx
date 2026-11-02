import Link from "next/link";
import { Header } from "../components/header";
import { SearchForm } from "../components/search-form";
import { Icon } from "../components/icon";
import { SiteFooter } from "../components/trip-ui";
import { HomeStays } from "../components/home-stays";
import { destinations } from "../lib/destinations";

export default async function Home({
  searchParams,
}: {
  searchParams: Promise<{ city?: string }>;
}) {
  const query = await searchParams;
  const selectedCity =
    typeof query.city === "string" ? query.city.slice(0, 100) : "";
  return (
    <>
      <Header />
      <main id="noi-dung-chinh">
        <section className="hero">
          <div className="hero-shade" />
          <div className="hero-copy">
            <p>ĐI MỘT CHÚT, THƯƠNG MỘT NƠI.</p>
            <h1>
              Chuyến đi đẹp bắt đầu
              <br className="mobile-break" /> từ một chỗ nghỉ ưng ý.
            </h1>
            <p className="hero-subtitle">
              Khám phá Việt Nam, tìm nơi dừng chân của riêng bạn.
            </p>
          </div>
        </section>
        <div className="search-wrap container">
          <SearchForm key={selectedCity} defaults={{ city: selectedCity }} />
        </div>
        <section className="destinations container" id="diem-den">
          <div className="section-heading">
            <div>
              <span className="eyebrow">CHỌN MỘT ĐIỂM ĐẾN</span>
              <h2>Việt Nam, đi đâu cũng đẹp</h2>
              <p>
                Một chuyến đi mới, một câu chuyện mới. Bạn muốn bắt đầu từ đâu?
              </p>
            </div>
            <span className="little-note">
              Chạm để khám phá <Icon name="arrow" size={17} />
            </span>
          </div>
          <div className="destination-grid">
            {destinations.map((d) => (
              <Link
                href={`/destinations/${d.slug}`}
                className="destination-card"
                key={d.name}
              >
                <div
                  className={`destination-photo photo-${d.image}`}
                  role="img"
                  aria-label={`Không gian du lịch minh họa cho ${d.name}`}
                >
                  <span className="destination-arrow">
                    <Icon name="arrow" size={19} />
                  </span>
                </div>
                <h3>{d.name}</h3>
                <p>{d.text}</p>
              </Link>
            ))}
          </div>
          <p className="photo-note">
            Ảnh điểm đến mang tính minh họa.{" "}
            <Link href="/image-credits">Nguồn ảnh &amp; giấy phép</Link>
          </p>
        </section>
        <HomeStays />
        <section className="discovery container">
          <div className="discovery-image" />
          <div className="discovery-copy">
            <span className="eyebrow">ĐỔI KHÔNG KHÍ MỘT CHÚT</span>
            <h2>
              Không cần đi thật xa.
              <br />
              Chỉ cần một nơi thật thích.
            </h2>
            <p>
              Biển xanh, phố nhỏ hay một căn phòng nhìn ra ngàn thông — dành một
              khoảng thời gian cho chính mình.
            </p>
            <a href="#tim-phong" className="white-button">
              Tìm chỗ nghỉ cho chuyến đi <Icon name="arrow" size={17} />
            </a>
          </div>
        </section>
        <section className="benefits container" id="vi-sao">
          <div>
            <span className="benefit-icon">
              <Icon name="search" size={28} />
            </span>
            <h3>Tìm đúng chỗ nghỉ</h3>
            <p>Chọn điểm đến, ngày ở và số khách theo chuyến đi của bạn.</p>
          </div>
          <div>
            <span className="benefit-icon green">
              <Icon name="calendar" size={28} />
            </span>
            <h3>Rõ ràng theo từng đêm</h3>
            <p>Tổng giá được tính cho đúng kỳ lưu trú và số phòng bạn chọn.</p>
          </div>
          <div>
            <span className="benefit-icon rose">
              <Icon name="heart" size={28} />
            </span>
            <h3>Một hành trình của riêng bạn</h3>
            <p>Từ những ngày cuối tuần ngắn đến một kỳ nghỉ đáng nhớ.</p>
          </div>
        </section>
        <section className="travel-faq container" aria-labelledby="faq-heading">
          <div>
            <span className="eyebrow">TRƯỚC KHI XÁCH BA LÔ</span>
            <h2 id="faq-heading">Bạn hỏi, StayNest trả lời.</h2>
            <p>Một chút rõ ràng để chuyến đi nhẹ nhàng hơn.</p>
          </div>
          <div className="faq-list">
            <details>
              <summary>Giá tìm kiếm là giá một đêm hay cả chuyến đi?</summary>
              <p>
                Kết quả tìm kiếm hiển thị tổng giá cho số đêm và số phòng bạn
                chọn. Ở trang chi tiết, giá gói là giá tham khảo mỗi phòng/đêm.
                Tổng tiền chính thức và giá từng đêm nằm trong đơn trước khi bạn
                thanh toán.
              </p>
            </details>
            <details>
              <summary>Chọn phòng rồi thì phòng đã được giữ chưa?</summary>
              <p>
                Chưa. Phòng được kiểm tra lại khi tạo đơn. Đơn chờ thanh toán
                giữ phòng trong 15 phút; hãy theo dõi thời gian còn lại trong
                chi tiết đơn.
              </p>
            </details>
            <details>
              <summary>Tôi có thể hủy phòng không?</summary>
              <p>
                Bạn có thể xem điều kiện hủy trong gói giá và đơn của mình. Mức
                phí phụ thuộc chính sách đã chốt khi đặt và thời điểm hủy, không
                phải mọi gói đều được hoàn tiền.
              </p>
            </details>
          </div>
        </section>
      </main>
      <SiteFooter />
    </>
  );
}
