import { Header } from "../../components/shared/header";
import { AuthGate } from "../../components/shared/auth-provider";
import { Checkout } from "../../components/guest/checkout";
export default async function CheckoutPage({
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
      <AuthGate>
        <Checkout params={params} />
      </AuthGate>
    </>
  );
}
