"use client";
import Link from "next/link";
import { Icon } from "./icon";
import { useAuth } from "./auth-provider";
import { UserMenu } from "./user-menu";
import { useEffect, useRef } from "react";
import { usePathname } from "next/navigation";

const guestLinks = [
  { href: "/stays", label: "Chỗ nghỉ" },
  { href: "/destinations", label: "Khám phá Việt Nam" },
  { href: "/about", label: "Vì sao chọn StayNest?" },
  { href: "/partner", label: "Dành cho đối tác" },
];

export function Header() {
  const { user, ready } = useAuth();
  const pathname = usePathname();
  const header = useRef<HTMLElement>(null);
  useEffect(() => {
    const close = () =>
      header.current
        ?.querySelectorAll("details[open]")
        .forEach((node) => node.removeAttribute("open"));
    const escape = (event: KeyboardEvent) => {
      if (event.key === "Escape") close();
    };
    const outside = (event: PointerEvent) => {
      if (!header.current?.contains(event.target as Node)) close();
    };
    close();
    document.addEventListener("keydown", escape);
    document.addEventListener("pointerdown", outside);
    return () => {
      document.removeEventListener("keydown", escape);
      document.removeEventListener("pointerdown", outside);
    };
  }, [pathname]);

  return (
    <header
      className="site-header"
      ref={header}
      onClick={(event) => {
        if ((event.target as HTMLElement).closest("a"))
          header.current
            ?.querySelectorAll("details[open]")
            .forEach((node) => node.removeAttribute("open"));
      }}
    >
      <Link
        className="brand"
        href="/"
        aria-label="StayNest - Trang chủ"
        onClick={() => {
          if (pathname === "/") {
            window.scrollTo(0, 0);
          }
        }}
      >
        <span>
          stay<span className="brand-accent">nest</span>
        </span>
      </Link>
      <nav className="main-nav" aria-label="Điều hướng chính">
        {guestLinks.map(({ href, label }) => (
          <Link
            key={href}
            href={href}
            aria-current={pathname === href ? "page" : undefined}
            className={pathname === href || pathname.startsWith(href + "/") ||
              (href === "/stays" && /^(\/search$|\/properties\/)/.test(pathname))
                ? "nav-current"
                : undefined}
          >
            {label}
          </Link>
        ))}
      </nav>
      <div className="header-actions">
        <span className="currency">VND</span>
        {ready && !user && (
          <>
            <Link className="login-link" href="/login">
              Đăng nhập
            </Link>
            <Link className="signup-link" href="/register">
              Tạo tài khoản
            </Link>
          </>
        )}
        <UserMenu />
        <Link className="header-cta" href="/stays">
          Tìm chỗ nghỉ
        </Link>
        <details className="mobile-menu mobile-nav">
          <summary aria-label="Mở điều hướng">
            <Icon name="menu" />
          </summary>
          <div>
            {guestLinks.map(({ href, label }) => (
              <Link key={href} href={href} aria-current={pathname === href ? "page" : undefined}>
                {label}
              </Link>
            ))}
            {user ? (
              <>
                <Link href="/bookings">Đơn của tôi</Link>
                <Link href="/account">Tài khoản</Link>
                {["PARTNER", "ADMIN"].includes(user.role) && (
                  <Link href="/partner/overview">Quản lý cơ sở</Link>
                )}
                {user.role === "ADMIN" && (
                  <Link href="/admin">Quản trị hệ thống</Link>
                )}
              </>
            ) : (
              <>
                <Link href="/login">Đăng nhập</Link>
                <Link href="/register">Đăng ký</Link>
              </>
            )}
          </div>
        </details>
      </div>
    </header>
  );
}
