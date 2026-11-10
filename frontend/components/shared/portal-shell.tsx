"use client";
import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { AuthGate } from "./auth-provider";
import { PortalNav, managementLinks } from "./portal-nav";
import { UserMenu } from "./user-menu";
import { Icon } from "./icon";

export function PortalShell({ admin = false, children }: { admin?: boolean; children: React.ReactNode }) {
  const pathname = usePathname(), drawer = useRef<HTMLDialogElement>(null);
  const [query, setQuery] = useState("");
  const links = managementLinks.filter(link => admin ? link.href.startsWith("/admin") : link.href.startsWith("/partner"));
  const current = links.find(link => pathname === link.href || (link.href.endsWith("/bookings") && pathname.startsWith(link.href + "/")))?.label || "Quản lý chỗ nghỉ";
  const normalize = (value: string) => value.normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/đ/g, "d").toLowerCase();
  const found = query.trim() ? links.filter(link => normalize(link.label).includes(normalize(query.trim()))) : [];
  useEffect(() => { drawer.current?.close(); setQuery(""); }, [pathname]);
  return <AuthGate roles={admin ? ["ADMIN"] : ["PARTNER"]}>
    <div className={`workspace-shell ${admin ? "workspace-admin" : "workspace-partner"}`}>
      <div className="workspace-desktop-navigation"><PortalNav admin={admin} /></div>
      <div className="workspace-frame">
        <header className="workspace-topbar">
          <button type="button" className="workspace-menu-toggle" aria-label="Mở menu quản lý" onClick={() => drawer.current?.showModal()}><Icon name="menu" size={21} /></button>
          <div className="workspace-breadcrumb"><span>{admin ? "Quản trị" : "Cơ sở của bạn"}</span><b>{current}</b></div>
          <div className="workspace-route-search">
            <Icon name="search" size={17} />
            <input aria-label="Tìm trang quản lý" placeholder="Tìm trang quản lý…" value={query} onChange={e => setQuery(e.target.value)} onKeyDown={e => { if (e.key === "Escape") setQuery(""); }} />
            {query.trim() && <div className="workspace-search-results" aria-live="polite">
              {found.length ? found.map(link => <Link key={link.href} href={link.href} onClick={() => setQuery("")}><Icon name={link.icon} size={17} />{link.label}</Link>) : <p>Không có trang phù hợp.</p>}
            </div>}
          </div>
          <Link className="workspace-public-link" href="/"><Icon name="external" size={16} />Xem trang khách</Link>
          <UserMenu />
        </header>
        <main id="noi-dung-chinh" tabIndex={-1} className="portal-main">{children}</main>
        <footer className="workspace-bottom">StayNest <span>Quản lý đặt phòng và lưu trú</span></footer>
      </div>
      <dialog ref={drawer} className="workspace-drawer" aria-label="Menu quản lý">
        <button type="button" className="workspace-drawer-close" aria-label="Đóng menu quản lý" onClick={() => drawer.current?.close()}><Icon name="close" size={21} /></button>
        <PortalNav admin={admin} onNavigate={() => drawer.current?.close()} />
      </dialog>
    </div>
  </AuthGate>;
}
