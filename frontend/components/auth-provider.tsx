"use client";
import { createContext, useContext, useEffect, useState } from "react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { refreshSession, watchSession, type User } from "../lib/api-client";
const Context = createContext<{ user: User | null; ready: boolean }>({
  user: null,
  ready: false,
});
export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);
  useEffect(() => {
    const off = watchSession(setUser);
    let mounted = true;
    refreshSession().finally(() => {
      if (mounted) setReady(true);
    });
    return () => {
      mounted = false;
      off();
    };
  }, []);
  return (
    <Context.Provider value={{ user, ready }}>{children}</Context.Provider>
  );
}
export const useAuth = () => useContext(Context);
export function AuthGate({
  children,
  roles,
}: {
  children: React.ReactNode;
  roles?: User["role"][];
}) {
  const { user, ready } = useAuth();
  const router = useRouter();
  const pathname = usePathname();
  const query = useSearchParams();
  useEffect(() => {
    if (ready && !user)
      router.replace(
        `/login?next=${encodeURIComponent(pathname + (query.size ? `?${query}` : ""))}`,
      );
  }, [ready, user, router, pathname, query]);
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
