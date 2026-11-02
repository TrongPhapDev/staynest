"use client";
import Link from "next/link";
import { Icon } from "./icon";
import { useAuth } from "./auth-provider";
import { signOut } from "../lib/api-client";
import { useEffect, useRef, useState } from "react";
import { usePathname } from "next/navigation";

export function Header() {
  const { user, ready } = useAuth();
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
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
      <Link className="brand" href="/" aria-label="StayNest - Trang chủ">
        <span>
          stay<span className="brand-accent">nest</span>
        </span>
        <span className="brand-dots">
          <i />
          <i />
          <i />
          <i />
          <i />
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
        {user && (
          <details className="account-menu">
            <summary>
              {user.fullName.split(" ").at(-1)}{" "}
              <Icon name="chevron" size={14} />
            </summary>
            <div>
              <span>{user.email}</span>
              <Link href="/account">Tài khoản</Link>
              <Link href="/bookings">Đơn của tôi</Link>
              {["PARTNER", "ADMIN"].includes(user.role) && (
                <Link href="/partner">Quản lý cơ sở</Link>
              )}
              {user.role === "ADMIN" && (
                <Link href="/admin">Quản trị hệ thống</Link>
              )}
              <button
                disabled={busy}
                onClick={async () => {
                  setBusy(true);
                  setError("");
                  try {
                    await signOut();
                    window.location.replace("/");
                  } catch {
                    setError("Chưa đăng xuất được, hãy thử lại.");
                  } finally {
                    setBusy(false);
                  }
                }}
              >
                Đăng xuất
              </button>
              {error && <p role="alert">{error}</p>}
            </div>
          </details>
        )}
        <a className="header-cta" href="/#tim-phong">
          Tìm chỗ nghỉ <Icon name="arrow" size={15} />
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
                  <Link href="/partner">Quản lý cơ sở</Link>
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
