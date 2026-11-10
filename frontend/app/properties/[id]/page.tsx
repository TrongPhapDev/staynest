import { notFound } from "next/navigation";
import { Header } from "../../../components/shared/header";
import { PropertyDetail } from "../../../components/guest/property-detail";
import { SiteFooter } from "../../../components/shared/trip-ui";

export default async function PropertyPage({
  params,
  searchParams,
}: {
  params: Promise<{ id: string }>;
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const { id } = await params;
  if (!/^[1-9]\d*$/.test(id) || !Number.isSafeInteger(Number(id))) notFound();
  const raw = await searchParams;
  const query: Record<string, string> = {};
  for (const key of [
    "city",
    "checkIn",
    "checkOut",
    "adults",
    "children",
    "rooms",
    "roomTypeId",
    "ratePlanId",
  ])
    if (typeof raw[key] === "string") query[key] = raw[key];
  return (
    <>
      <Header />
      <PropertyDetail id={id} params={query} />
      <SiteFooter />
    </>
  );
}
