"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { AuthGate, useApiClient, useAuth } from "../shared/auth-provider";
import { UserMenu } from "../shared/user-menu";
import { Icon } from "../shared/icon";
import type { Page } from "../../types/shared/booking";
import type { Row } from "../shared/resource-form";

const partnerNavTabs = [
  { href: "/partner/overview", label: "Tổng quan", icon: "dashboard" },
  { href: "/partner/performance", label: "Hiệu suất", icon: "trendingUp" },
  { href: "/partner/bookings", label: "Đặt phòng", icon: "calendar" },
  { href: "/partner/inventory", label: "Giá & phòng trống", icon: "bed" },
  { href: "/partner/properties", label: "Chỗ nghỉ", icon: "building" },
  { href: "/partner/reviews", label: "Đánh giá", icon: "document" },
  { href: "/partner/finance", label: "Tài chính", icon: "briefcase" },
  { href: "/partner/growth", label: "Ưu đãi", icon: "sparkles" },
];

function withProperty(href: string, id: string) {
  return id && ["/partner/overview", "/partner/performance", "/partner/bookings", "/partner/inventory", "/partner/properties", "/partner/reviews", "/partner/finance", "/partner/growth"].includes(href)
    ? `${href}?propertyId=${encodeURIComponent(id)}`
    : href;
}

export function PartnerShell({ children }: { children: React.ReactNode }) {
  return <AuthGate roles={["PARTNER"]}><PartnerShellContent>{children}</PartnerShellContent></AuthGate>;
}

function PartnerShellContent({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const drawer = useRef<HTMLDialogElement>(null);
  const { api } = useApiClient();
  const { user } = useAuth();
  const [properties, setProperties] = useState<Row[]>([]);
  const [propertyError, setPropertyError] = useState("");
  const [propertyLoading, setPropertyLoading] = useState(true);
  const [propertyMenuOpen, setPropertyMenuOpen] = useState(false);

  useEffect(() => {
    if (!user) return;
    let active = true;
    setPropertyLoading(true);
    api<Page<Row>>("partner/properties/mine?page=0&size=50")
      .then((page) => { if (active) { setProperties(page.content || []); setPropertyError(""); } })
      .catch((error: Error) => { if (active) setPropertyError(error.message); })
      .finally(() => { if (active) setPropertyLoading(false); });
    return () => { active = false; };
  }, [user, api]);

  const propertyId = searchParams.get("propertyId") || (properties[0]?.id ? String(properties[0].id) : "");
  const selectedProperty = useMemo(
    () => properties.find((property) => String(property.id) === propertyId),
    [properties, propertyId],
  );
  const isActive = (href: string) => pathname === href || (href === "/partner/properties" && pathname.startsWith("/partner/properties/")) || (href === "/partner/bookings" && pathname.startsWith("/partner/bookings/"));

  function selectProperty(id: string) {
    setPropertyMenuOpen(false);
    const params = new URLSearchParams(searchParams.toString());
    params.set("propertyId", id);
    router.push(`${pathname}?${params.toString()}`);
  }

  useEffect(() => { drawer.current?.close(); }, [pathname]);
  useEffect(() => {
    const propertyScopedRoutes = ["/partner/overview", "/partner/performance", "/partner/bookings", "/partner/inventory", "/partner/reviews", "/partner/finance", "/partner/growth"];
    if (!propertyLoading && propertyId && propertyScopedRoutes.includes(pathname) && !searchParams.get("propertyId")) {
      router.replace(`${pathname}?propertyId=${encodeURIComponent(propertyId)}`);
    }
  }, [pathname, propertyId, propertyLoading, router, searchParams]);

  return (
    <div className="partner-portal workspace-shell workspace-partner">
      <header className="partner-header">
        <div className="partner-header-main">
          <button type="button" className="partner-menu-button" aria-label="Mở menu quản lý" onClick={() => drawer.current?.showModal()}>
            <Icon name="menu" size={21} />
          </button>
          <Link className="partner-brand" href={withProperty("/partner/overview", propertyId)} aria-label="StayNest Partner — Tổng quan">
            <span className="partner-brand-symbol">S</span>
            <span><strong>StayNest</strong><small>Đối tác lưu trú</small></span>
          </Link>

          <div className="partner-property-picker">
            <button type="button" className="partner-property-trigger" aria-expanded={propertyMenuOpen} onClick={() => setPropertyMenuOpen((open) => !open)} disabled={!properties.length}>
              <span className="partner-property-avatar"><Icon name="building" size={17} /></span>
              <span className="partner-property-label">
                <small>CƠ SỞ ĐANG QUẢN LÝ</small>
                <strong>{propertyLoading ? "Đang tải cơ sở…" : selectedProperty?.name || (properties[0]?.name ?? "Chưa có cơ sở")}</strong>
              </span>
              <Icon name="chevron" size={15} />
            </button>
            {propertyMenuOpen && <div className="partner-property-menu" role="menu">
              <p>Chọn chỗ nghỉ</p>
              {properties.map((property) => <button key={property.id} type="button" role="menuitem" onClick={() => selectProperty(String(property.id))} aria-current={String(property.id) === propertyId ? "true" : undefined}>
                <span className="partner-property-avatar"><Icon name="building" size={16} /></span>
                <span><strong>{String(property.name || `Cơ sở #${property.id}`)}</strong><small>{String(property.city || "")} · #{property.id}</small></span>
              </button>)}
              {propertyError && <div className="partner-property-error" role="alert">{propertyError}</div>}
              <Link href="/partner/properties" onClick={() => setPropertyMenuOpen(false)}>Quản lý chỗ nghỉ</Link>
            </div>}
          </div>

          <Link className="partner-guest-preview" href={propertyId ? `/properties/${propertyId}` : "/"} target="_blank" rel="noreferrer">
            <Icon name="external" size={16} /><span>Xem trang khách</span>
          </Link>
          <div className="partner-account"><UserMenu /></div>
        </div>
        <nav className="partner-nav" aria-label="Thanh điều hướng đối tác">
          {partnerNavTabs.map((tab) => <Link key={tab.href} href={withProperty(tab.href, propertyId)} aria-current={isActive(tab.href) ? "page" : undefined}>
            <Icon name={tab.icon} size={17} /><span>{tab.label}</span>
          </Link>)}
          <Link className="partner-account-link" href="/partner/account" aria-current={pathname === "/partner/account" ? "page" : undefined}><Icon name="user" size={17} /><span>Tài khoản</span></Link>
        </nav>
      </header>

      <main id="noi-dung-chinh" tabIndex={-1} className="partner-main">{children}</main>

      <dialog ref={drawer} className="workspace-drawer partner-drawer" aria-label="Menu quản lý">
        <button type="button" className="workspace-drawer-close" aria-label="Đóng menu quản lý" onClick={() => drawer.current?.close()}><Icon name="close" size={20} /></button>
        <div className="partner-drawer-brand"><span className="partner-brand-symbol">S</span><strong>StayNest Partner</strong></div>
        <nav aria-label="Menu quản lý mobile">
          {partnerNavTabs.map((tab) => <Link key={tab.href} href={withProperty(tab.href, propertyId)} aria-current={isActive(tab.href) ? "page" : undefined} onClick={() => drawer.current?.close()}><Icon name={tab.icon} size={18} /><span>{tab.label}</span></Link>)}
          <Link href="/partner/account" onClick={() => drawer.current?.close()}><Icon name="user" size={18} /><span>Tài khoản</span></Link>
        </nav>
        <Link className="partner-drawer-guest" href="/" onClick={() => drawer.current?.close()}>Mở trang đặt phòng</Link>
      </dialog>
    </div>
  );
}
