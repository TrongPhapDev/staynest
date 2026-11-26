"use client";

import {
  createContext,
  ReactNode,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { AuthGate, useApiClient, useAuth } from "../shared/auth-provider";
import { Icon } from "../shared/icon";
import type { Page } from "../../types/shared/booking";
import { catalogLabel } from "../../lib/shared/catalog-label";

export type PartnerProperty = {
  id: number;
  partnerId?: number;
  name: string;
  propertyType: string;
  starRating: number | null;
  city: string;
  address: string;
  latitude: number | null;
  longitude: number | null;
  description: string | null;
  status: string;
  primaryImageUrl?: string | null;
  createdAt?: string;
  updatedAt?: string;
};

interface PartnerWorkspaceContextValue {
  properties: PartnerProperty[];
  propertyId: string;
  selectedProperty: PartnerProperty | null;
  propertiesLoading: boolean;
  propertiesError: string;
  selectProperty: (id: string) => void;
  reloadProperties: () => void;
  toast: (message: string) => void;
  toggleHelp: () => void;
}

const PartnerWorkspaceContext = createContext<PartnerWorkspaceContextValue | null>(null);

export function usePartnerWorkspace() {
  const ctx = useContext(PartnerWorkspaceContext);
  if (!ctx) throw new Error("usePartnerWorkspace must be used inside PartnerShell");
  return ctx;
}

const NAV_TABS = [
  { href: "/partner/overview", label: "Overview (Home)" },
  { href: "/partner/performance", label: "Performance" },
  { href: "/partner/bookings", label: "Bookings" },
  { href: "/partner/inventory", label: "Rates and availability" },
  { href: "/partner/properties", label: "Property" },
  { href: "/partner/finance", label: "Finance" },
  { href: "/partner/growth", label: "Growth programs" },
  { href: "/partner/reviews", label: "Reviews" },
  { href: "/partner/account", label: "Settings" },
];

const PROPERTY_SCOPED_ROUTES = [
  "/partner/overview",
  "/partner/performance",
  "/partner/bookings",
  "/partner/inventory",
  "/partner/properties",
  "/partner/finance",
  "/partner/growth",
  "/partner/reviews",
];

function withProperty(href: string, id: string) {
  return id && PROPERTY_SCOPED_ROUTES.includes(href)
    ? `${href}?propertyId=${encodeURIComponent(id)}`
    : href;
}

export function PartnerShell({ children }: { children: ReactNode }) {
  return (
    <AuthGate roles={["PARTNER"]}>
      <PartnerShellContent>{children}</PartnerShellContent>
    </AuthGate>
  );
}

function PartnerShellContent({ children }: { children: ReactNode }) {
  const router = useRouter();
  const pathname = usePathname() || "";
  const searchParams = useSearchParams();
  const { api, signOut } = useApiClient();
  const { user } = useAuth();

  const [properties, setProperties] = useState<PartnerProperty[]>([]);
  const [propertiesLoading, setPropertiesLoading] = useState(true);
  const [propertiesError, setPropertiesError] = useState("");
  const [reloadTick, setReloadTick] = useState(0);

  const [propMenuOpen, setPropMenuOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [helpOpen, setHelpOpen] = useState(false);
  const [headerQuery, setHeaderQuery] = useState("");
  const [loggingOut, setLoggingOut] = useState(false);

  const [toastMsg, setToastMsg] = useState("");
  const toastTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  const toast = useCallback((message: string) => {
    setToastMsg(message);
    clearTimeout(toastTimer.current);
    toastTimer.current = setTimeout(() => setToastMsg(""), 3000);
  }, []);

  const reloadProperties = useCallback(() => setReloadTick((v) => v + 1), []);

  useEffect(() => {
    if (!user) return;
    let active = true;
    setPropertiesLoading(true);
    api<Page<PartnerProperty>>("partner/properties/mine?page=0&size=50")
      .then((page) => {
        if (!active) return;
        setProperties(page.content || []);
        setPropertiesError("");
      })
      .catch((cause: unknown) => {
        if (!active) return;
        setPropertiesError(
          cause instanceof Error ? cause.message : "Chưa tải được danh sách cơ sở."
        );
      })
      .finally(() => {
        if (active) setPropertiesLoading(false);
      });
    return () => {
      active = false;
    };
  }, [user, api, reloadTick]);

  const defaultProp = useMemo(
    () => properties.find((p) => p.status === "ACTIVE") ?? properties[0] ?? null,
    [properties]
  );
  const queryPropertyId = searchParams.get("propertyId") || "";
  const propertyId = useMemo(() => {
    if (queryPropertyId && properties.some((p) => String(p.id) === queryPropertyId)) {
      return queryPropertyId;
    }
    return queryPropertyId || (defaultProp?.id ? String(defaultProp.id) : "");
  }, [queryPropertyId, properties, defaultProp]);

  const selectedProperty = useMemo(
    () => properties.find((p) => String(p.id) === propertyId) ?? defaultProp,
    [properties, propertyId, defaultProp]
  );

  const selectProperty = useCallback(
    (id: string) => {
      setPropMenuOpen(false);
      const params = new URLSearchParams(searchParams.toString());
      params.set("propertyId", id);
      router.push(`${pathname}?${params.toString()}`);
    },
    [pathname, router, searchParams]
  );

  // Sync propertyId to URL on property-scoped routes when loaded
  useEffect(() => {
    if (
      !propertiesLoading &&
      propertyId &&
      PROPERTY_SCOPED_ROUTES.includes(pathname) &&
      !searchParams.get("propertyId")
    ) {
      router.replace(`${pathname}?propertyId=${encodeURIComponent(propertyId)}`);
    }
  }, [pathname, propertyId, propertiesLoading, router, searchParams]);

  // Close menus on route change
  useEffect(() => {
    setMobileMenuOpen(false);
    setPropMenuOpen(false);
    setUserMenuOpen(false);
  }, [pathname]);

  const isOverview = pathname === "/partner" || pathname === "/partner/overview";
  const isTabActive = (href: string) => {
    if (href === "/partner/overview") return isOverview;
    return pathname === href || pathname.startsWith(`${href}/`);
  };

  function handleHeaderSearch(e: React.FormEvent) {
    e.preventDefault();
    const q = headerQuery.trim();
    if (!q) return;
    const params = new URLSearchParams();
    if (propertyId) params.set("propertyId", propertyId);
    params.set("keyword", q);
    router.push(`/partner/bookings?${params.toString()}`);
  }

  async function handleLogout() {
    setLoggingOut(true);
    try {
      await signOut();
    } catch {
      // ignore
    } finally {
      setLoggingOut(false);
      router.replace("/partner/login");
    }
  }

  const ctxValue = useMemo<PartnerWorkspaceContextValue>(
    () => ({
      properties,
      propertyId,
      selectedProperty,
      propertiesLoading,
      propertiesError,
      selectProperty,
      reloadProperties,
      toast,
      toggleHelp: () => setHelpOpen((v) => !v),
    }),
    [
      properties,
      propertyId,
      selectedProperty,
      propertiesLoading,
      propertiesError,
      selectProperty,
      reloadProperties,
      toast,
    ]
  );

  return (
    <PartnerWorkspaceContext.Provider value={ctxValue}>
      <div className="snp-shell">
        <header className={`snp-header${isOverview ? " snp-header--overview" : ""}`}>
          <div className="snp-header-inner">
            <div className="snp-header-left">
              <button
                type="button"
                className="snp-menu-btn"
                aria-label="Mở menu quản lý"
                onClick={() => setMobileMenuOpen(true)}
              >
                <Icon name="menu" size={20} />
              </button>

              <Link
                href={withProperty("/partner/overview", propertyId)}
                className="snp-brand"
                aria-label="StayNest Partner Portal — Trang chủ"
              >
                <span className="snp-brand-mark">S</span>
                <span className="snp-brand-text">
                  <strong>staynest</strong>
                  <small>Partner Portal</small>
                </span>
              </Link>

              <div className="snp-prop-wrap">
                <button
                  type="button"
                  className="snp-prop-pill"
                  aria-expanded={propMenuOpen}
                  onClick={() => {
                    setPropMenuOpen((v) => !v);
                    setUserMenuOpen(false);
                  }}
                  disabled={propertiesLoading && !properties.length}
                >
                  <span className="snp-prop-pill-name">
                    {propertiesLoading && !selectedProperty
                      ? "Đang tải cơ sở…"
                      : selectedProperty
                        ? catalogLabel(selectedProperty.name)
                        : "Chưa có cơ sở"}
                  </span>
                  {selectedProperty && (
                    <span className="snp-prop-pill-id">ID {selectedProperty.id}</span>
                  )}
                  <Icon name="chevron" size={14} />
                </button>

                {propMenuOpen && (
                  <div className="snp-dropdown" role="menu">
                    <div className="snp-dropdown-head">Chọn cơ sở lưu trú</div>
                    <div className="snp-dropdown-list">
                      {properties.map((p) => (
                        <button
                          key={p.id}
                          type="button"
                          role="menuitem"
                          onClick={() => selectProperty(String(p.id))}
                          className={`snp-dropdown-item${String(p.id) === propertyId ? " snp-dropdown-item--active" : ""}`}
                        >
                          <span style={{ minWidth: 0 }}>
                            <span style={{ display: "block", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                              {catalogLabel(p.name)}
                            </span>
                            <small>
                              {p.city} · ID {p.id} · {p.status}
                            </small>
                          </span>
                        </button>
                      ))}
                      {!properties.length && !propertiesLoading && (
                        <p style={{ padding: "8px 10px", margin: 0, fontSize: 12.5, color: "#64748b" }}>
                          Chưa có cơ sở nào.
                        </p>
                      )}
                    </div>
                    {propertiesError && (
                      <p role="alert" style={{ padding: "6px 10px", margin: 0, fontSize: 12, color: "#dc2626" }}>
                        {propertiesError}
                      </p>
                    )}
                    <div className="snp-dropdown-foot">
                      <Link
                        href="/partner/properties"
                        className="snp-dropdown-item"
                        style={{ color: "#1d4f9e", fontWeight: 600 }}
                        onClick={() => setPropMenuOpen(false)}
                      >
                        <span>Quản lý tất cả cơ sở</span>
                        <Icon name="arrow" size={14} />
                      </Link>
                    </div>
                  </div>
                )}
              </div>
            </div>

            <div className="snp-header-right">
              <form className="snp-header-search" onSubmit={handleHeaderSearch} role="search">
                <span className="snp-header-search-icon">
                  <Icon name="search" size={14} />
                </span>
                <input
                  type="search"
                  aria-label="Tìm kiếm đặt phòng"
                  placeholder="Tìm mã đơn / tên khách…"
                  value={headerQuery}
                  onChange={(e) => setHeaderQuery(e.target.value)}
                />
              </form>

              <Link
                href={propertyId ? `/properties/${propertyId}` : "/"}
                target="_blank"
                rel="noreferrer"
                className="snp-icon-btn"
                title="Xem trang khách"
                aria-label="Xem trang khách"
              >
                <Icon name="external" size={18} />
              </Link>

              <div className="snp-prop-wrap">
                <button
                  type="button"
                  className="snp-icon-btn"
                  aria-label="Tài khoản đối tác"
                  aria-expanded={userMenuOpen}
                  onClick={() => {
                    setUserMenuOpen((v) => !v);
                    setPropMenuOpen(false);
                  }}
                >
                  <Icon name="user" size={19} />
                </button>

                {userMenuOpen && (
                  <div className="snp-dropdown snp-dropdown--right" role="menu">
                    <div className="snp-dropdown-head">
                      <div>{user?.fullName || "Partner"}</div>
                      <div className="snp-dropdown-sub">{user?.email || ""}</div>
                    </div>
                    <Link
                      href={propertyId ? `/properties/${propertyId}` : "/"}
                      target="_blank"
                      rel="noreferrer"
                      className="snp-dropdown-item"
                      onClick={() => setUserMenuOpen(false)}
                    >
                      <span style={{ display: "inline-flex", alignItems: "center", gap: 8 }}>
                        <Icon name="external" size={15} /> Xem trang khách
                      </span>
                    </Link>
                    <Link
                      href="/partner/account"
                      className="snp-dropdown-item"
                      onClick={() => setUserMenuOpen(false)}
                    >
                      <span style={{ display: "inline-flex", alignItems: "center", gap: 8 }}>
                        <Icon name="user" size={15} /> Cài đặt tài khoản
                      </span>
                    </Link>
                    <div className="snp-dropdown-foot">
                      <button
                        type="button"
                        disabled={loggingOut}
                        onClick={() => void handleLogout()}
                        className="snp-dropdown-item snp-dropdown-item--danger"
                      >
                        <span style={{ display: "inline-flex", alignItems: "center", gap: 8 }}>
                          <Icon name="logout" size={15} />{" "}
                          {loggingOut ? "Đang đăng xuất…" : "Đăng xuất"}
                        </span>
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </div>

          <nav className="snp-nav-bar" aria-label="Điều hướng Partner Portal">
            {NAV_TABS.map((tab) => {
              const active = isTabActive(tab.href);
              return (
                <Link
                  key={tab.href}
                  href={withProperty(tab.href, propertyId)}
                  aria-current={active ? "page" : undefined}
                  className={`snp-nav-tab${active ? " snp-nav-tab--active" : ""}`}
                >
                  {tab.label}
                </Link>
              );
            })}
          </nav>
        </header>

        <main id="noi-dung-chinh" tabIndex={-1} className="snp-main">
          {children}
        </main>

        {/* Mobile Drawer */}
        {mobileMenuOpen && (
          <>
            <div className="snp-backdrop" onClick={() => setMobileMenuOpen(false)} />
            <aside className="snp-mobile-drawer" role="dialog" aria-label="Menu đối tác">
              <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginBottom: 10 }}>
                <span className="snp-brand">
                  <span className="snp-brand-mark">S</span>
                  <span className="snp-brand-text">
                    <strong>staynest</strong>
                    <small>Partner Portal</small>
                  </span>
                </span>
                <button
                  type="button"
                  className="snp-icon-btn"
                  aria-label="Đóng menu"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  <Icon name="close" size={20} />
                </button>
              </div>
              {NAV_TABS.map((tab) => (
                <Link
                  key={tab.href}
                  href={withProperty(tab.href, propertyId)}
                  className={`snp-mobile-nav-link${isTabActive(tab.href) ? " snp-mobile-nav-link--active" : ""}`}
                  onClick={() => setMobileMenuOpen(false)}
                >
                  {tab.label}
                </Link>
              ))}
              <div style={{ marginTop: "auto", paddingTop: 12, borderTop: "1px solid rgba(255,255,255,0.12)" }}>
                <Link
                  href="/"
                  className="snp-mobile-nav-link"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  <Icon name="external" size={16} /> Mở trang đặt phòng
                </Link>
              </div>
            </aside>
          </>
        )}

        {/* Floating Need Help */}
        {helpOpen && (
          <div className="snp-help-popover" role="dialog" aria-label="Trung tâm hỗ trợ đối tác">
            <strong style={{ display: "block", fontSize: 14.5, marginBottom: 8 }}>
              Cần hỗ trợ vận hành?
            </strong>
            <div style={{ display: "flex", flexDirection: "column", gap: 4 }}>
              <Link href="/help" target="_blank" className="snp-dropdown-item" onClick={() => setHelpOpen(false)}>
                <span>Trung tâm trợ giúp StayNest</span>
                <Icon name="external" size={14} />
              </Link>
              <Link href={withProperty("/partner/properties", propertyId)} className="snp-dropdown-item" onClick={() => setHelpOpen(false)}>
                <span>Hướng dẫn thiết lập phòng & giá</span>
              </Link>
              <Link href={withProperty("/partner/bookings", propertyId)} className="snp-dropdown-item" onClick={() => setHelpOpen(false)}>
                <span>Quản lý nhận / trả phòng</span>
              </Link>
            </div>
          </div>
        )}
        <button
          type="button"
          className="snp-help-btn"
          onClick={() => setHelpOpen((v) => !v)}
          aria-expanded={helpOpen}
        >
          <span>Need Help</span>
          <Icon name="info" size={17} />
        </button>

        {toastMsg && (
          <div className="snp-toast" role="status" aria-live="polite">
            {toastMsg}
          </div>
        )}
      </div>
    </PartnerWorkspaceContext.Provider>
  );
}
