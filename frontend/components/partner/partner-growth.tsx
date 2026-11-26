"use client";

import Link from "next/link";
import { Icon } from "../shared/icon";
import { usePartnerWorkspace } from "./partner-shell";
import { Badge, Card, NoticeBanner, PageHeader } from "./ui";

export function PartnerGrowth() {
  const { propertyId, toggleHelp } = usePartnerWorkspace();
  const propQuery = propertyId ? `?propertyId=${encodeURIComponent(propertyId)}` : "";

  return (
    <div className="snp-stack">
      <div className="snp-breadcrumb">
        <Link href={`/partner/overview${propQuery}`}>Overview</Link>
        <span>›</span>
        <span>Growth programs</span>
      </div>

      <PageHeader
        title="Growth & Promotions"
        sub="Công cụ tăng trưởng doanh thu, tối ưu giá bán và chính sách đặt phòng cho cơ sở lưu trú."
        actions={
          <button type="button" className="snp-link" onClick={toggleHelp}>
            <Icon name="info" size={16} /> Tìm hiểu về tối ưu công suất
          </button>
        }
      />

      <NoticeBanner
        tone="info"
        title="Chiến dịch khuyến mãi tự tạo cho Partner chưa được backend hỗ trợ"
      >
        Hệ thống hiện quản lý mã khuyến mãi tập trung từ phía Admin (`admin/promotions`), chưa có API để Partner tự kích hoạt các gói Mega Sale hay Sponsored Listing. Thay vào đó, bạn có thể sử dụng ngay 2 công cụ thực tế đang hoạt động bên dưới để điều chỉnh giá ưu đãi.
      </NoticeBanner>

      <div className="snp-grid-2">
        <Card>
          <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: 12 }}>
            <span className="snp-icon-box">
              <Icon name="calendar" size={20} />
            </span>
            <Badge tone="g">Đang hoạt động</Badge>
          </div>
          <h2 className="snp-card-title" style={{ marginTop: 14, marginBottom: 6 }}>
            Điều chỉnh giá theo ngày & cuối tuần
          </h2>
          <p style={{ margin: "0 0 16px", fontSize: 14, color: "#64748b", lineHeight: 1.5 }}>
            Cập nhật giá bán riêng (Price Override) cho từng ngày hoặc hàng loạt theo thứ trong tuần, giúp thu hút khách vào ngày thấp điểm và tối ưu doanh thu mùa cao điểm.
          </p>
          <Link href={`/partner/inventory${propQuery}`} className="snp-btn snp-btn-primary">
            Mở lịch giá & phòng trống
          </Link>
        </Card>

        <Card>
          <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: 12 }}>
            <span className="snp-icon-box">
              <Icon name="sparkles" size={20} />
            </span>
            <Badge tone="g">Đang hoạt động</Badge>
          </div>
          <h2 className="snp-card-title" style={{ marginTop: 14, marginBottom: 6 }}>
            Thiết lập gói giá ưu đãi (Rate Plans)
          </h2>
          <p style={{ margin: "0 0 16px", fontSize: 14, color: "#64748b", lineHeight: 1.5 }}>
            Tạo các gói giá tiết kiệm không hoàn tiền (giảm % so với giá gốc) hoặc gói linh hoạt kèm điều kiện hủy hấp dẫn để tăng tỷ lệ chuyển đổi đặt phòng.
          </p>
          <Link href={`/partner/properties${propQuery}`} className="snp-btn snp-btn-outline">
            Quản lý gói giá & phòng
          </Link>
        </Card>
      </div>
    </div>
  );
}
