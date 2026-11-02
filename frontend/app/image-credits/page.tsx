import { Header } from "../../components/header";
import credits from "../../lib/image-credits.json";
export default function ImageCredits() {
  return (
    <>
      <Header />
      <main
        id="noi-dung-chinh"
        tabIndex={-1}
        className="container account-page"
      >
        <div className="page-heading">
          <h1>Nguồn ảnh &amp; giấy phép</h1>
          <p>
            Ảnh điểm đến là ảnh phong cảnh, không phải ảnh của các chỗ nghỉ
            trong hệ thống.
          </p>
        </div>
        <section className="surface-card">
          <h2>Ảnh minh họa AI cho chỗ nghỉ và phòng</h2>
          <p>
            Hai ảnh không gian sân trong và phòng ngủ được tạo bằng AI ngày
            02/11/2026 cho giao diện demo StayNest. Không phải ảnh thực tế của
            cơ sở hay phòng đang bán. Ảnh thật từ cơ sở được ưu tiên nếu có; ảnh
            minh họa luôn có nhãn.
          </p>
        </section>
        {credits.map((item) => (
          <section className="surface-card" key={item.asset}>
            <h2>{item.label}</h2>
            <p>Tác giả: {item.author}</p>
            <p>
              <a
                className="text-link"
                href={item.source}
                target="_blank"
                rel="noopener noreferrer"
              >
                Trang nguồn trên Wikimedia Commons ↗
              </a>
            </p>
            <p>
              Giấy phép:{" "}
              <a
                className="text-link"
                href={item.licenseUrl}
                target="_blank"
                rel="noopener noreferrer"
              >
                {item.license}
              </a>
            </p>
            <p className="muted-note">
              Ảnh được tải ở kích thước nhỏ hơn và cắt khung khi hiển thị bằng
              CSS. Giấy phép của từng ảnh tiếp tục áp dụng cho ảnh đó.
            </p>
          </section>
        ))}
        <section className="surface-card">
          <h2>Ảnh biển trang chủ</h2>
          <p>
            Ảnh biển và banner minh họa lấy từ Unsplash:{" "}
            <a
              className="text-link"
              href="https://images.unsplash.com/photo-1507525428034-b723cf961d3e"
            >
              ảnh hero
            </a>
            ,{" "}
            <a
              className="text-link"
              href="https://images.unsplash.com/photo-1519046904884-53103b34b206"
            >
              ảnh banner
            </a>
            .
          </p>
        </section>
      </main>
    </>
  );
}
