import { LoadingCards } from "../../components/guest/loading-cards";

export default function LoadingCheckout() {
  return (
    <main className="container checkout-main">
      <LoadingCards message="Đang mở trang đặt phòng…" count={1} />
    </main>
  );
}
