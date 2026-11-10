"use client";
import { createContext, useContext, useEffect, useState } from "react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { createSessionClient, portalLogin, type Portal, type SessionClient } from "../../lib/shared/session-client";
import type { User } from "../../types/shared/auth";
const clients: Record<Portal, SessionClient> = {
  guest: createSessionClient("guest"),
  partner: createSessionClient("partner"),
  admin: createSessionClient("admin"),
};
const Context = createContext<{ user: User | null; ready: boolean; portal: Portal; client: SessionClient } | null>(null);
export function RoleAuthProvider({ portal, children }: { portal: Portal; children: React.ReactNode }) {
  const client = clients[portal];
  const [user, setUser] = useState<User | null>(client.currentUser());
  const [ready, setReady] = useState(false);
  useEffect(() => {
    let active = true;
    setReady(false);
    const off = client.watchSession(next => { if (active) setUser(next); });
    client.refreshSession().finally(() => { if (active) setReady(true); });
    return () => { active = false; off(); };
  }, [client]);
  return <Context.Provider value={{ user, ready, portal, client }}>{children}</Context.Provider>;
}
export function GuestSession({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const segment = pathname.split("/")[1];

  if (segment === "partner" || segment === "admin") return children;

  return <RoleAuthProvider portal="guest">{children}</RoleAuthProvider>;
}

export function useAuth() {
  const value = useContext(Context);
  if (!value) throw new Error("RoleAuthProvider is required");
  return value;
}
export const useApiClient = () => useAuth().client;
export function AuthGate({
  children,
  roles,
  loginPath,
}: {
  children: React.ReactNode;
  roles?: User["role"][];
  loginPath?: string;
}) {
  const { user, ready, portal } = useAuth();
  const login = loginPath || portalLogin(portal);
  const router = useRouter();
  const pathname = usePathname();
  const query = useSearchParams();
  useEffect(() => {
    if (ready && !user)
      router.replace(
        `${login}?next=${encodeURIComponent(pathname + (query.size ? `?${query}` : ""))}`,
      );
  }, [ready, user, router, pathname, query, login]);
  if (!ready || !user)
    return (
      <div className="results-loading">
        <div className="spinner" />
        <p>Đang kiểm tra phiên đăng nhập…</p>
      </div>
    );
  if (roles && !roles.includes(user.role))
    return (
      <div className="result-notice">
        <h1>Bạn không có quyền vào khu vực này</h1>
        <p>Quyền truy cập hiện tại: {user.role}.</p>
        <Link href="/">Về trang chủ</Link>
      </div>
    );
  return children;
}
