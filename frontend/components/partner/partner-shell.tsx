"use client";
import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { usePathname, useSearchParams } from "next/navigation";
import { AuthGate, useApiClient, useAuth } from "../shared/auth-provider";
import { UserMenu } from "../shared/user-menu";
import { Icon } from "../shared/icon";
import type { Page } from "../../types/shared/booking";
import type { Row } from "../shared/resource-form";

const partnerNavTabs = [
  { href: "/partner/overview", label: "Tổng quan", icon: "dashboard" as const },
  { href: "/partner", label: "Chỗ nghỉ", icon: "building" as const },
  { href: "/partner/inventory", label: "Giá và tồn phòng", icon: "bed" as const },
  { href: "/partner/bookings", label: "Đơn đặt phòng", icon: "calendar" as const },
  { href: "/partner/reviews", label: "Đánh giá khách", icon: "document" as const },
  { href: "/partner/account", label: "Tài khoản", icon: "user" as const },
];

export function PartnerShell({ children }: { children: React.ReactNode }) {
  return (
    <AuthGate roles={["PARTNER"]}>
      <PartnerShellContent>{children}</PartnerShellContent>
    </AuthGate>
  );
}

function PartnerShellContent({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const drawer = useRef<HTMLDialogElement>(null);
  const { api } = useApiClient();
  const { user } = useAuth();

  const [properties, setProperties] = useState<Row[]>([]);
  const currentPropertyId = searchParams.get("propertyId") || "";

  const tabUrl = (href: string) => currentPropertyId && ["/partner/overview", "/partner/inventory", "/partner/bookings", "/partner/reviews"].includes(href)
    ? href + "?propertyId=" + encodeURIComponent(currentPropertyId)
    : href;
  const isActive = (href: string) => pathname === href ||
    (href === "/partner" && pathname.startsWith("/partner/properties/")) ||
    (href === "/partner/bookings" && pathname.startsWith(href + "/"));

  useEffect(() => {
    drawer.current?.close();
  }, [pathname]);

  useEffect(() => {
    if (!user) return;
    let active = true;
    api<Page<Row>>("partner/properties/mine?page=0&size=50")
      .then((res) => {
        if (active && res?.content) {
          setProperties(res.content);
        }
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [user, api]);

  return (
    <div className="partner-portal partner-extranet workspace-shell workspace-partner">
      <header className="partner-extranet-header">
        <div className="partner-extranet-topbar">
          <div className="partner-brand-group">
            <button
              type="button"
              className="workspace-menu-toggle"
              aria-label="Mở menu quản lý"
              onClick={() => drawer.current?.showModal()}
            >
              <Icon name="menu" size={20} />
            </button>
            <Link className="partner-logo-mark" href="/partner/overview">
              <strong>staynest</strong>
              <span className="partner-badge-portal">Partner</span>
            </Link>
          </div>

          <div className="partner-header-center">
            {properties.length > 0 && (
              <div className="partner-active-badge">
                <Icon name="building" size={16} />
                <span>
                  {currentPropertyId
                    ? String(
                        properties.find((p) => String(p.id) === currentPropertyId)?.name ||
                          `Cơ sở #${currentPropertyId}`,
                      )
                    : "Quản lý chỗ nghỉ"}
                </span>
              </div>
            )}
          </div>

          <div className="partner-header-actions" >
            <Link
              className="partner-public-btn"
              href={currentPropertyId ? `/properties/${currentPropertyId}` : "/"}
              target="_blank"
              rel="noreferrer"
              title="Xem trang hiển thị công khai trên StayNest"
            >
              <Icon name="external" size={14} />
              <span>Xem trên web</span>
            </Link>
            <UserMenu />
          </div>
        </div>

        <nav className="partner-extranet-nav" aria-label="Thanh điều hướng đối tác">
          {partnerNavTabs.map((tab) => {
            const active = isActive(tab.href);
            return (
              <Link
                key={tab.href}
                href={tabUrl(tab.href)}
                className="partner-nav-tab"
                aria-current={active ? "page" : undefined}
              >
                <span>{tab.label}</span>
              </Link>
            );
          })}
        </nav>
      </header>

      <main id="noi-dung-chinh" tabIndex={-1} className="partner-extranet-main portal-main">
        {children}
      </main>

      <footer className="workspace-bottom">
        <span>StayNest Partner</span>
        <span>Quản lý đặt phòng và lưu trú</span>
      </footer>

      {/* Mobile Navigation Drawer */}
      <dialog ref={drawer} className="workspace-drawer" aria-label="Menu quản lý">
        <button
          type="button"
          className="workspace-drawer-close"
          aria-label="Đóng menu quản lý"
          onClick={() => drawer.current?.close()}
        >
          <Icon name="close" size={20} />
        </button>
        <div className="portal-nav">
          <Link
            className="portal-home"
            href="/partner/overview"
            onClick={() => drawer.current?.close()}
            aria-label="StayNest Partner"
          >
            <span className="workspace-mark">
              <Icon name="home" size={22} />
            </span>
            <span>
              <strong>staynest</strong>
              <small>Cổng đối tác</small>
            </span>
          </Link>
          <nav aria-label="Menu quản lý mobile">
            <div className="workspace-nav-group">
              <p>Quản lý cơ sở</p>
              {partnerNavTabs.map((tab) => {
                const active = isActive(tab.href);
                return (
                  <Link
                    key={tab.href}
                    href={tabUrl(tab.href)}
                    aria-current={active ? "page" : undefined}
                    onClick={() => drawer.current?.close()}
                  >
                    <Icon name={tab.icon} size={18} />
                    <span>{tab.label}</span>
                  </Link>
                );
              })}
            </div>
          </nav>
          <div className="workspace-nav-footer">
            <Link href="/" onClick={() => drawer.current?.close()}>
              <Icon name="external" size={18} />
              <span>Trang khách</span>
            </Link>
            <small>Hệ sinh thái lưu trú StayNest</small>
          </div>
        </div>
      </dialog>
    </div>
  );
}
