"use client";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { usePathname } from "next/navigation";
import { useAuth } from "./auth-provider";
import { useApiClient } from "./auth-provider";
import { Icon } from "./icon";

export function UserMenu({ logoutPath }: { logoutPath?: string }) {
  const { signOut } = useApiClient();
  const { user, portal } = useAuth();
  const ref = useRef<HTMLDetailsElement>(null);
  const pathname = usePathname();
  const [busy, setBusy] = useState(false), [error, setError] = useState("");
  useEffect(() => {
    const close = () => { if (ref.current) ref.current.open = false; };
    close();
    const outside = (e: PointerEvent) => { if (!ref.current?.contains(e.target as Node)) close(); };
    const escape = (e: KeyboardEvent) => { if (e.key === "Escape") close(); };
    document.addEventListener("pointerdown", outside);
    document.addEventListener("keydown", escape);
    return () => { document.removeEventListener("pointerdown", outside); document.removeEventListener("keydown", escape); };
  }, [pathname]);
  if (!user) return null;
  return (
    <details className="account-menu" ref={ref} onClick={(e) => {
      if ((e.target as HTMLElement).closest("a") && ref.current) ref.current.open = false;
    }}>
      <summary aria-label={`Tài khoản của ${user.fullName}`}>
        {user.avatarUrl ? <img className="header-avatar" src={user.avatarUrl} alt="" onError={e => { e.currentTarget.style.display = "none"; }} /> : <span className="user-initial" aria-hidden="true">{user.fullName.charAt(0).toUpperCase()}</span>}
        <span className="user-short-name">{user.fullName.split(" ").at(-1)}</span>
        <Icon name="chevron" size={14} />
      </summary>
      <div>
        <span>{user.email}</span>
        <Link href={portal === "guest" ? "/account" : `/${portal}/account`}>Tài khoản</Link>
        {portal === "guest" && <Link href="/bookings">Đơn của tôi</Link>}
        {portal === "partner" && <Link href="/partner/overview">Quản lý cơ sở</Link>}
        {user.role === "ADMIN" && <Link href="/admin">Quản trị hệ thống</Link>}
        <button disabled={busy} onClick={async () => {
          setBusy(true); setError("");
          try { await signOut(); window.location.replace(logoutPath || (portal === "guest" ? "/" : `/${portal}/login`)); }
          catch { setError("Chưa đăng xuất được, hãy thử lại."); }
          finally { setBusy(false); }
        }}>{busy ? "Đang đăng xuất…" : "Đăng xuất"}</button>
        {error && <p role="alert">{error}</p>}
      </div>
    </details>
  );
}
