import Link from "next/link";
import { Header } from "../../components/shared/header";
import { SiteFooter } from "../../components/shared/site-footer";
import { destinations } from "../../lib/shared/destinations";

export const metadata = { title: "Điểm đến tại Việt Nam | StayNest" };

export default function DestinationsPage() {
  return (
    <>
      <Header />
      <main id="noi-dung-chinh" className="container destination-directory">
        <h1>Điểm đến tại Việt Nam</h1>
        <ul className="destination-directory-grid">
          {destinations.map(({ slug, name, image, text }) => (
            <li key={slug}>
              <Link href={`/destinations/${slug}`} className="destination-card">
                <div className={`destination-photo photo-${image}`} aria-hidden="true" />
                <h2>{name}</h2>
                <p>{text}</p>
              </Link>
            </li>
          ))}
        </ul>
      </main>
      <SiteFooter />
    </>
  );
}
