"use client";
import Link from "next/link";
import { Icon } from "./icon";
import { useAuth } from "./auth-provider";
import { UserMenu } from "./user-menu";
import { useEffect, useRef } from "react";
import { usePathname } from "next/navigation";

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
        <Link
          href="/"
          className={
            pathname === "/" ||
            pathname.startsWith("/search") ||
            pathname.startsWith("/properties")
              ? "nav-current"
              : ""
          }
        >
          Chỗ nghỉ
        </Link>
        <a href="/#diem-den">Khám phá Việt Nam</a>
        <a href="/#vi-sao">Vì sao chọn StayNest?</a>
        <Link href="/partner/login">Dành cho đối tác</Link>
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
        <a className="header-cta" href="/#tim-phong">
          Tìm chỗ nghỉ
        </a>
        <details className="mobile-menu mobile-nav">
          <summary aria-label="Mở điều hướng">
            <Icon name="menu" />
          </summary>
          <div>
            <Link href="/">Tìm chỗ nghỉ</Link>
            <Link href="/#diem-den">Khám phá điểm đến</Link>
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
