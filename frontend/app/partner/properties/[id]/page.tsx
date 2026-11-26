import { PropertyDetailManage } from "../../../../components/partner/property-detail-manage";
import { notFound } from "next/navigation";

export default async function PropertyManage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  if (!/^[1-9]\d*$/.test(id)) notFound();
  return <PropertyDetailManage propertyId={id} />;
}
