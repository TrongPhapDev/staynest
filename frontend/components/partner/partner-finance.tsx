"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useApiData } from "../shared/app-ui";
import { Icon } from "../shared/icon";
import { dateInVietnam } from "../shared/search-form";

type FinanceReport = { propertyName: string; sales: number; received: number; roomNights: number; averageNight: number | null };
const money = (value?: number | null) => value == null ? "—" : new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND", maximumFractionDigits: 0 }).format(value);
const offset = (date: string, n: number) => new Date(Date.parse(`${date}T00:00:00Z`) + n * 86400000).toISOString().slice(0, 10);

export function PartnerFinance() {
  const query = useSearchParams();
  const propertyId = query.get("propertyId") || "";
  const today = dateInVietnam();
  const { data, error, loading, reload } = useApiData<FinanceReport>(propertyId ? `partner/properties/${encodeURIComponent(propertyId)}/performance?${new URLSearchParams({ from: offset(today, -29), to: today })}` : null);
  return <div className="partner-page">
    <header className="partner-page-heading"><div><p className="partner-eyebrow">TÀI CHÍNH</p><h1>Doanh thu & thanh toán</h1><p>Số liệu ghi nhận từ các đơn của cơ sở trong 30 ngày gần nhất.</p></div><button className="partner-secondary-button" type="button" onClick={reload}><Icon name="refresh" size={16} />Làm mới</button></header>
    {error && <div className="partner-notice partner-notice-warning" role="status"><strong>Chưa tải được báo cáo.</strong><p>{error}</p></div>}
    {loading && <div className="partner-page-loading" role="status">Đang tải số liệu tài chính…</div>}
    {data && <><section className="partner-kpis partner-kpis-finance">
      <article className="partner-kpi"><span>Doanh thu ghi nhận</span><strong>{money(data.sales)}</strong><small>Giá trị đơn thuộc nhóm trạng thái có doanh thu.</small></article>
      <article className="partner-kpi"><span>Thanh toán đã xác nhận</span><strong>{money(data.received)}</strong><small>Tổng tiền thanh toán được xác nhận cho các đơn.</small></article>
      <article className="partner-kpi"><span>Đêm phòng</span><strong>{data.roomNights.toLocaleString("vi-VN")}</strong><small>Trung bình mỗi đêm {money(data.averageNight)}.</small></article>
    </section>
    <section className="partner-notice partner-notice-info"><span className="partner-notice-icon"><Icon name="info" size={18} /></span><div><h2>Phạm vi tài chính hiện có</h2><p>StayNest hiện cung cấp tổng hợp doanh thu và khoản thanh toán đã xác nhận. Chưa có sổ đối soát, lịch chuyển tiền hoặc yêu cầu rút tiền; vì vậy trang này không hiển thị số dư hay nút yêu cầu thanh toán giả lập.</p><Link href={`/partner/performance?propertyId=${encodeURIComponent(propertyId)}`}>Mở báo cáo chi tiết <Icon name="arrow" size={14} /></Link></div></section></>}
    {!propertyId && !loading && <div className="partner-notice partner-notice-info"><p>Chọn hoặc tạo chỗ nghỉ để xem số liệu tài chính.</p><Link href="/partner/properties">Quản lý chỗ nghỉ</Link></div>}
  </div>;
}
