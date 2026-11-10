import Link from "next/link";
import { notFound } from "next/navigation";
import { destinations } from "../../../lib/shared/destinations";
import { Header } from "../../../components/shared/header";
import { SearchForm } from "../../../components/shared/search-form";
import { HomeStays } from "../../../components/guest/home-stays";
import { SiteFooter } from "../../../components/shared/trip-ui";
export async function generateMetadata({
  params,
}: {
  params: Promise<{ slug: string }>;
}) {
  const { slug } = await params;
  const destination = destinations.find((item) => item.slug === slug);
  return {
    title: destination
      ? `Chỗ nghỉ tại ${destination.name} | StayNest`
      : "Điểm đến | StayNest",
  };
}
export default async function DestinationPage({
  params,
}: {
  params: Promise<{ slug: string }>;
}) {
  const { slug } = await params;
  const destination = destinations.find((item) => item.slug === slug);
  if (!destination) notFound();
  return (
    <>
      <Header />
      <main id="noi-dung-chinh" tabIndex={-1} className="destination-landing">
        <section
          className={`destination-landing-hero photo-${destination.image}`}
        >
          <div className="container">
            <nav aria-label="Đường dẫn">
              <Link href="/">Trang chủ</Link>
              <span>/</span>
              <span>{destination.name}</span>
            </nav>
            <span className="eyebrow">KHÁM PHÁ VIỆT NAM</span>
            <h1>Khách sạn và chỗ nghỉ tại {destination.name}</h1>
            <p>{destination.description}</p>
          </div>
        </section>
        <div className="container destination-landing-search">
          <SearchForm key={destination.name} defaults={{ city: destination.name }} />
        </div>
        <HomeStays key={destination.name} initialCity={destination.name} />
        <div className="container destination-landing-note">
          <p>
            Ảnh điểm đến mang tính minh họa. Giá và phòng trống phụ thuộc ngày
            ở, số phòng và số khách bạn chọn.
          </p>
          <Link href="/image-credits">Nguồn ảnh & giấy phép</Link>
        </div>
      </main>
      <SiteFooter />
    </>
  );
}
