"use client";
import type { User } from "../../types/shared/auth";

export type Portal = "guest" | "partner" | "admin";
export class PortalApiError extends Error {
  readonly status: number;
  constructor(status: number, message: string) { super(message); this.status = status; }
}
export const portalLogin = (portal: Portal) => portal === "guest" ? "/login" : `/${portal}/login`;

export function createSessionClient(portal: Portal, settings: {
  request?: typeof fetch;
  onExpired?: () => void;
} = {}) {
  const request = settings.request || ((...args: Parameters<typeof fetch>) => fetch(...args));
  const listeners = new Set<(user: User | null) => void>();
  let token: string | null = null;
  let user: User | null = null;
  let revision = 0;
  let flight: Promise<User | null> | null = null;
  const authRoot = `/api/v1/auth/${portal}`;
  const publish = (next: User | null) => { user = next; for (const listener of listeners) listener(next); };
  const clearSession = () => { revision++; token = null; publish(null); };
  const onExpired = settings.onExpired || (() => {
    if (typeof window === "undefined") return;
    const login = portalLogin(portal);
    if (window.location.pathname === login) return;
    const next = window.location.pathname + window.location.search;
    window.location.assign(`${login}?next=${encodeURIComponent(next)}`);
  });
  const valid = (value: User | null | undefined): value is User => value?.role === portal.toUpperCase();
  const endpoint = (path: string, authenticated: boolean) => {
    if (path.startsWith("auth/")) return `${authRoot}/${path.slice(5)}`;
    if (/^media\/\d+$/.test(path) || path.startsWith("public/")) return `/api/v1/${path}`;
    const explicit = /^(guest|partner|admin)\//.exec(path);
    if (explicit && explicit[1] !== portal) throw new PortalApiError(403, "API không thuộc khu vực đang sử dụng.");
    const clean = explicit ? path.slice(portal.length + 1) : path;
    return `/api/v1/${authenticated ? portal : "public"}/${clean}`;
  };
  async function refreshSession(): Promise<User | null> {
    if (flight) return flight;
    const current = revision;
    const pending = (async () => {
      try {
        const response = await request(`${authRoot}/refresh`, { method: "POST", credentials: "same-origin", cache: "no-store" });
        const body = await response.json();
        if (current !== revision) return null;
        if (!response.ok || !valid(body.data?.user) || typeof body.data?.accessToken !== "string") {
          token = null; publish(null); return null;
        }
        token = body.data.accessToken; publish(body.data.user); return body.data.user as User;
      } catch {
        if (current === revision) { token = null; publish(null); }
        return null;
      }
    })();
    flight = pending;
    try { return await pending; }
    finally { if (flight === pending) flight = null; }
  }
  async function signIn(email: string, password: string) {
    if (flight) await flight;
    const current = ++revision;
    const response = await request(`${authRoot}/login`, { method: "POST", credentials: "same-origin", cache: "no-store",
      headers: { "Content-Type": "application/json" }, body: JSON.stringify({ email, password }) });
    const body = await response.json();
    if (current !== revision) throw new PortalApiError(409, "Phiên đăng nhập đã thay đổi. Hãy thử lại.");
    if (!response.ok) throw new PortalApiError(response.status, body.message || "Đăng nhập thất bại.");
    if (!valid(body.data?.user) || typeof body.data?.accessToken !== "string") {
      clearSession(); throw new PortalApiError(403, "Tài khoản không có quyền vào khu vực này.");
    }
    token = body.data.accessToken; publish(body.data.user); return body.data.user as User;
  }
  async function signOut() {
    if (flight) await flight;
    const response = await request(`${authRoot}/logout`, { method: "POST", credentials: "same-origin", cache: "no-store" });
    if (!response.ok) throw new PortalApiError(response.status, "Chưa đăng xuất được. Hãy thử lại.");
    clearSession();
  }
  async function api<T>(path: string, options: RequestInit = {}, authenticated = true): Promise<T> {
    authenticated = authenticated && !path.startsWith("public/");
    const send = () => {
      const headers = new Headers(options.headers);
      if (options.body && !(options.body instanceof FormData)) headers.set("Content-Type", "application/json");
      if (authenticated && token) headers.set("Authorization", `Bearer ${token}`);
      return request(endpoint(path, authenticated), { ...options, headers, credentials: "same-origin", cache: "no-store" });
    };
    const sentToken = token, requestRevision = revision;
    let response = await send();
    if (response.status === 401 && authenticated) {
      if (requestRevision !== revision && !token) throw new PortalApiError(401, "Phiên đăng nhập đã thay đổi.");
      const refreshed = token && token !== sentToken ? true : await refreshSession();
      if (refreshed) response = await send();
      else { clearSession(); onExpired(); throw new PortalApiError(401, "Phiên đăng nhập đã hết. Vui lòng đăng nhập lại."); }
    }
    const body = await response.json().catch(() => ({ message: "Phản hồi không hợp lệ." }));
    if ((response.status === 401 && authenticated) || (response.status === 403 && path === "auth/me")) {
      clearSession(); onExpired();
    }
    if (!response.ok) throw new PortalApiError(response.status, body.message || "Yêu cầu chưa được xử lý.");
    return body.data as T;
  }
  async function mediaPreview(id: number): Promise<Blob> {
    const send = () => request(`/api/v1/media/${id}`, { headers: token ? { Authorization: `Bearer ${token}` } : {}, credentials: "same-origin", cache: "no-store" });
    let response = await send();
    if (response.status === 401 && await refreshSession()) response = await send();
    if (!response.ok) throw new PortalApiError(response.status, "Chưa tải được ảnh.");
    return response.blob();
  }
  async function reloadCurrentUser(): Promise<User | null> {
    const current = revision;
    const next = await api<User>("auth/me");
    if (current !== revision) return null;
    if (!valid(next)) { clearSession(); onExpired(); throw new PortalApiError(403, "Phiên không thuộc khu vực này."); }
    publish(next); return next;
  }
  return { portal, api, signIn, signOut, refreshSession, clearSession, mediaPreview, reloadCurrentUser,
    watchSession(listener: (value: User | null) => void) { listeners.add(listener); return () => { listeners.delete(listener); }; },
    currentUser: () => user };
}
export type SessionClient = ReturnType<typeof createSessionClient>;
