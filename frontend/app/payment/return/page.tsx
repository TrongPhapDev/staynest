import Link from "next/link";
import { Header } from "../../../components/shared/header";
import { AuthGate } from "../../../components/shared/auth-provider";
import { PaymentReturnStatus } from "../../../components/guest/payment-return";
import { SiteFooter } from "../../../components/shared/trip-ui";
export const metadata = { title: "Kết quả thanh toán | StayNest" };
export default async function PaymentReturn({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const params = await searchParams;
  const raw = params.bookingId;
  const bookingId =
    typeof raw === "string" &&
    /^[1-9]\d*$/.test(raw) &&
    Number.isSafeInteger(Number(raw))
      ? raw
      : null;

  // Process VNPAY callback parameters if present (essential for local dev & immediate confirmation fallback)
  if (params.vnp_SecureHash) {
    const vnpParams = new URLSearchParams();
    for (const [key, val] of Object.entries(params)) {
      if (key.startsWith("vnp_") && typeof val === "string") {
        vnpParams.set(key, val);
      }
    }
    const apiUrl = process.env.STAYNEST_API_URL || "http://127.0.0.1:8080";
    try {
      await fetch(`${apiUrl}/api/v1/payments/callback/vnpay?${vnpParams.toString()}`, {
        cache: "no-store",
      });
    } catch {
      // Callback errors handled by status polling
    }
  }

  return (
    <>
      <Header />
      <main
        id="noi-dung-chinh"
        tabIndex={-1}
        className="container account-page"
      >
        {bookingId ? (
          <AuthGate>
            <PaymentReturnStatus key={bookingId} bookingId={bookingId} />
          </AuthGate>
        ) : (
          <section className="result-notice">
            <h1>Kiểm tra kết quả thanh toán</h1>
            <p>
              Thông tin trên đường dẫn trả về không xác nhận tiền đã vào hệ
              thống. Mở đơn để theo dõi trạng thái chính thức và lịch sử thanh
              toán.
            </p>
            <Link className="blue-button" href="/bookings">
              Kiểm tra đơn của tôi
            </Link>
          </section>
        )}
      </main>
      <SiteFooter />
    </>
  );
}
