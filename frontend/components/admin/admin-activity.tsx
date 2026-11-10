"use client";
import Link from "next/link";
import { useApiData, ErrorBox, Status } from "../shared/app-ui";
import type { BookingSummary, Page } from "../../types/shared/booking";
import { money } from "../../types/shared/booking";
import { displayDate } from "../shared/trip-ui";
import { Icon } from "../shared/icon";

export function AdminActivity() {
  const { data, loading, error, reload } = useApiData<Page<BookingSummary>>("bookings?size=5&page=0&sort=createdAt,desc");
  return <>
    <section className="surface-card dashboard-recent">
      <div className="dashboard-section-heading"><div><h2>Đơn phòng gần đây</h2><p>Các đơn mới nhất trong hệ thống</p></div><Link className="text-link" href="/admin/bookings">Xem tất cả đơn</Link></div>
      {error && <ErrorBox message={error} retry={reload} />}
      {loading && <p role="status" className="dashboard-loading">Đang tải đơn phòng…</p>}
      {!loading && data?.content.length === 0 && <p className="dashboard-loading">Chưa có đơn phòng trong hệ thống.</p>}
      {data && data.content.length > 0 && <div className="table-scroll"><table><thead><tr><th>Đơn phòng</th><th>Kỳ lưu trú</th><th>Trạng thái</th><th>Tổng tiền</th><th>Thao tác</th></tr></thead><tbody>
        {data.content.map(item => <tr key={item.id}><td><b>#{item.id}</b><small>Chỗ nghỉ #{item.propertyId}</small></td><td>{displayDate(item.checkInDate)}<small>đến {displayDate(item.checkOutDate)}</small></td><td><Status value={item.status} /></td><td className="money-cell">{money(item.totalPrice)}</td><td><Link className="outline-button" href={`/bookings/${item.id}`}>Xem đơn</Link></td></tr>)}
      </tbody></table></div>}
    </section>
    <section className="dashboard-shortcuts" aria-label="Truy cập nhanh">
      {[{href:"/admin/properties",title:"Kiểm duyệt chỗ nghỉ",text:"Xem và xử lý các hồ sơ đang chờ duyệt.",icon:"shield"},{href:"/admin/users",title:"Quản lý người dùng",text:"Tra cứu tài khoản, quyền và trạng thái.",icon:"people"},{href:"/admin/promotions",title:"Quản lý mã giảm giá",text:"Theo dõi điều kiện và lượt sử dụng mã.",icon:"ticket"}].map(item=><Link href={item.href} className="surface-card" key={item.href}><span className="shortcut-icon"><Icon name={item.icon} size={23}/></span><div><h3>{item.title}</h3><p>{item.text}</p></div></Link>)}
    </section>
  </>;
}
