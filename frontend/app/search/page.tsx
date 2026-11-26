import { Header } from "../../components/shared/header";
import { StaySearchBar } from "../../components/shared/stay-search-bar";
import { SearchResults } from "../../components/guest/search-results";
import { SiteFooter } from "../../components/shared/trip-ui";

export default async function SearchPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const raw = await searchParams;
  const params: Record<string, string> = {};
  for (const [key, value] of Object.entries(raw))
    if (typeof value === "string") params[key] = value;
  return (
    <>
      <Header />
      <div className="stay-sticky-header results-search-dock">
        <div className="stay-sticky-inner">
          <StaySearchBar
            key={JSON.stringify(params)}
            defaults={params}
            isSticky={true}
          />
        </div>
      </div>
      <main className="results-main" id="noi-dung-chinh">
        <div className="container">
          <SearchResults params={params} />
        </div>
      </main>
      <SiteFooter />
    </>
  );
}
