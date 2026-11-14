import Link from "next/link";
import { Icon } from "../shared/icon";

export function PartnerGrowth() {
  return <div className="partner-page">
    <header className="partner-page-heading"><div><p className="partner-eyebrow">TĂNG TRƯỞNG</p><h1>Ưu đãi & khuyến mãi</h1><p>Quản lý giá bán và khả năng mở phòng cho chỗ nghỉ của bạn.</p></div></header>
    <section className="partner-notice partner-notice-info partner-feature-unavailable"><span className="partner-notice-icon"><Icon name="sparkles" size={19} /></span><div><h2>Chưa có công cụ tạo chiến dịch khuyến mãi cho Partner</h2><p>Backend hiện chưa cung cấp API để Partner tạo, bật hoặc tắt chiến dịch. Các chương trình mẫu trước đây chỉ thay đổi trên giao diện và không lưu dữ liệu, nên đã được gỡ bỏ. Hiện bạn có thể điều chỉnh giá phòng và sức chứa theo ngày để quản lý mức bán.</p><div className="partner-notice-actions"><Link className="partner-primary-button" href="/partner/inventory"><Icon name="calendar" size={16} />Mở lịch giá & phòng</Link><Link className="partner-secondary-button" href="/partner/properties">Xem chỗ nghỉ</Link></div></div></section>
  </div>;
}
