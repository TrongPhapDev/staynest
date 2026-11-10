"use client";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { AuthGate, useAuth } from "../shared/auth-provider";
import { Header } from "../shared/header";
import { Icon } from "../shared/icon";

export function GuestAccountShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname(), { user } = useAuth();
  return <><Header /><AuthGate>
    <div className="account-hub container">
      <aside className="account-hub-sidebar">
        <div className="account-hub-person"><span aria-hidden="true">{user?.fullName.charAt(0).toUpperCase()}</span><div><strong>{user?.fullName}</strong><small>Tài khoản StayNest</small></div></div>
        <nav aria-label="Tài khoản">
          <Link href="/bookings" aria-current={pathname === "/bookings" ? "page" : undefined}><Icon name="briefcase" size={19} />Đơn phòng của tôi</Link>
          <Link href="/account" aria-current={pathname === "/account" ? "page" : undefined}><Icon name="user" size={19} />Thông tin cá nhân</Link>
          <Link href="/help"><Icon name="document" size={19} />Trợ giúp đặt phòng</Link>
        </nav>
        <Link className="account-hub-discover" href="/">Tìm chỗ nghỉ cho chuyến đi mới</Link>
      </aside>
      <main id="noi-dung-chinh" tabIndex={-1} className="account-hub-main">{children}</main>
    </div>
  </AuthGate></>;
}
