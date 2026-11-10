import { notFound } from "next/navigation";
import { Header } from "../../../components/shared/header";
import { AuthGate } from "../../../components/shared/auth-provider";
import { BookingDetail } from "../../../components/shared/booking-detail";
export default async function BookingPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  if (!/^[1-9]\d*$/.test(id) || !Number.isSafeInteger(Number(id))) notFound();
  return (
    <>
      <Header />
      <AuthGate>
        <BookingDetail id={id} />
      </AuthGate>
    </>
  );
}
