import { notFound } from "next/navigation";
import { Header } from "../../../components/header";
import { AuthGate } from "../../../components/auth-provider";
import { BookingDetail } from "../../../components/booking-detail";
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
