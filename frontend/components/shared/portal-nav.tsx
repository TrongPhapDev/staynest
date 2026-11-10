"use client";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Icon } from "./icon";
import { useAuth } from "./auth-provider";

export const managementLinks = [
  { href: "/admin/catalog", label: "Quản lý cơ sở", icon: "building", group: "Quản lý" },
  { href: "/admin/inventory", label: "Giá & tồn kho", icon: "bed", group: "Quản lý" },
  { href: "/admin/reviews", label: "Đánh giá khách", icon: "document", group: "Quản lý" },
  { href: "/admin/account", label: "Tài khoản", icon: "user", group: "Tài khoản" },
  { href: "/admin", label: "Tổng quan", icon: "dashboard", group: "Vận hành" },
  { href: "/admin/bookings", label: "Tất cả đơn phòng", icon: "calendar", group: "Vận hành" },
  { href: "/admin/properties", label: "Kiểm duyệt chỗ nghỉ", icon: "shield", group: "Vận hành" },
  { href: "/admin/partners", label: "Đối tác", icon: "briefcase", group: "Vận hành" },
  { href: "/admin/users", label: "Người dùng", icon: "people", group: "Quản lý" },
  { href: "/admin/promotions", label: "Mã giảm giá", icon: "ticket", group: "Quản lý" },
  { href: "/admin/policies", label: "Chính sách hủy", icon: "document", group: "Quản lý" },
  { href: "/partner/overview", label: "Tổng quan đối tác", icon: "dashboard", group: "Quản lý cơ sở" },
  { href: "/partner", label: "Chỗ nghỉ & phòng", icon: "building", group: "Quản lý cơ sở" },
  { href: "/partner/inventory", label: "Lịch tồn kho", icon: "bed", group: "Quản lý cơ sở" },
  { href: "/partner/bookings", label: "Đơn của cơ sở", icon: "calendar", group: "Quản lý cơ sở" },
  { href: "/partner/reviews", label: "Đánh giá khách", icon: "document", group: "Quản lý cơ sở" },
  { href: "/partner/account", label: "Tài khoản", icon: "user", group: "Tài khoản" },
];

export function PortalNav({ admin = false, onNavigate }: { admin?: boolean; onNavigate?: () => void }) {
  const pathname = usePathname(), { user } = useAuth();
  const links = managementLinks.filter(link => admin ? link.href.startsWith("/admin") : link.href.startsWith("/partner"));
  const groups = [...new Set(links.map(link => link.group))];
  return (
    <aside className="portal-nav" data-current={pathname}>
      <Link className="portal-home" href={admin ? "/admin" : "/partner/overview"} onClick={onNavigate} aria-label={admin ? "StayNest Admin" : "StayNest Partner"}>
        <span className="workspace-mark"><Icon name="home" size={23} /></span>
        <span><strong>staynest</strong><small>{admin ? "Quản trị hệ thống" : "Quản lý cơ sở"}</small></span>
      </Link>
      <nav aria-label={admin ? "Quản trị" : "Quản lý cơ sở"}>
        {groups.map(group => <div className="workspace-nav-group" key={group}>
          <p>{group}</p>
          {links.filter(link => link.group === group).map(link => {
            const active = pathname === link.href || (link.href === "/partner" && pathname.startsWith("/partner/properties/")) ||
              (link.href.endsWith("/bookings") && pathname.startsWith(link.href + "/"));
            return <Link key={link.href} href={link.href} aria-current={active ? "page" : undefined} onClick={onNavigate}>
              <Icon name={link.icon} size={19} /><span>{link.label}</span>
            </Link>;
          })}
        </div>)}
      </nav>
      <div className="workspace-nav-footer">
        {!admin && user?.role === "ADMIN" && <Link href="/admin" onClick={onNavigate}><Icon name="dashboard" size={18} />Quản trị hệ thống</Link>}
        <Link href="/" onClick={onNavigate}><Icon name="external" size={18} />Trang khách</Link>
        <small>Không gian làm việc StayNest</small>
      </div>
    </aside>
  );
}
