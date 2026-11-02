export { SiteFooter } from "./site-footer";
import { Icon } from "./icon";

export function displayDate(value: string) {
  const date = new Date(`${value}T12:00:00Z`);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat("vi-VN", {
        day: "2-digit",
        month: "2-digit",
        year: "numeric",
        timeZone: "UTC",
      }).format(date);
}

export function BookingSteps({ current }: { current: 1 | 2 | 3 }) {
  return (
    <ol className="booking-steps" aria-label="Tiến trình đặt phòng">
      {["Chọn phòng", "Thông tin liên hệ", "Đơn & thanh toán"].map(
        (label, index) => (
          <li
            key={label}
            className={index + 1 < current ? "step-complete" : ""}
            aria-current={index + 1 === current ? "step" : undefined}
          >
            <span>
              {index + 1 < current ? (
                <Icon name="check" size={15} />
              ) : (
                index + 1
              )}
            </span>
            <b>{label}</b>
          </li>
        ),
      )}
    </ol>
  );
}
