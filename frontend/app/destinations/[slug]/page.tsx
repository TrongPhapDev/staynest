import { notFound } from "next/navigation";
import { destinations } from "../../../lib/shared/destinations";
import { Header } from "../../../components/shared/header";
import { DestinationLandingContent } from "../../../components/guest/destination-landing-content";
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
      ? `Khách sạn và chỗ nghỉ tại ${destination.name} | StayNest`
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
      <DestinationLandingContent key={destination.slug} destination={destination} />
      <SiteFooter />
    </>
  );
}
