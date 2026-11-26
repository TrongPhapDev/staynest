import Link from "next/link";
import { Header } from "../../components/shared/header";
import { SearchForm } from "../../components/shared/search-form";
import { SiteFooter } from "../../components/shared/site-footer";

export const metadata = { title: "Tìm chỗ nghỉ | StayNest" };

export default function StaysPage() {
  return (
    <>
      <Header />
      <main id="noi-dung-chinh" className="guest-home stay-landing">
        <section className="hero" aria-labelledby="stays-title">
          <div className="hero-shade" />
          <div className="hero-copy">
            <h1 id="stays-title">Tìm chỗ nghỉ</h1>
          </div>
        </section>
        <div className="search-wrap container">
          <SearchForm />
        </div>
        <div className="container stay-landing-links">
          <Link className="text-link" href="/destinations">Khám phá điểm đến tại Việt Nam →</Link>
        </div>
      </main>
      <SiteFooter />
    </>
  );
}
