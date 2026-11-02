import { Header } from "../../components/header";
import { AuthGate } from "../../components/auth-provider";
import { Checkout } from "../../components/checkout";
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
