import { ContentEditor } from "../../../../components/partner/content-editor";
import { PropertyRooms } from "../../../../components/shared/partner-catalog";
import { notFound } from "next/navigation";
export default async function PropertyManage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  if (!/^[1-9]\d*$/.test(id)) notFound();
  return <div className="partner-page"><PropertyRooms id={id} /><ContentEditor propertyId={id}/></div>;
}
