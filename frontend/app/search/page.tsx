import { Header } from "../../components/header";
import { SearchForm } from "../../components/search-form";
import { SearchResults } from "../../components/search-results";
import { SiteFooter } from "../../components/trip-ui";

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
      <main className="results-main" id="noi-dung-chinh">
        <div className="container">
          <div className="results-search">
            <SearchForm
              key={JSON.stringify(params)}
              compact
              defaults={params}
            />
          </div>
          <SearchResults params={params} />
        </div>
      </main>
      <SiteFooter />
    </>
  );
}
