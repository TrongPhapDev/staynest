"use client";
import type { User } from "../types/auth";
export type { User } from "../types/auth";
export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message);
  }
}
let token: string | null = null;
let revision = 0;
let flight: Promise<User | null> | null = null;
const listeners = new Set<(user: User | null) => void>();
export const watchSession = (listener: (user: User | null) => void) => {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
};
function publish(user: User | null) {
  for (const listener of listeners) listener(user);
}
export function clearSession() {
  revision++;
  token = null;
  publish(null);
}
export async function refreshSession(): Promise<User | null> {
  if (flight) return flight;
  const current = revision;
  flight = (async () => {
    try {
      const response = await fetch("/api/v1/auth/refresh", {
        method: "POST",
        credentials: "same-origin",
      });
      const body = await response.json();
      if (current !== revision) return null;
      if (!response.ok) {
        token = null;
        publish(null);
        return null;
      }
      token = body.data.accessToken;
      publish(body.data.user);
      return body.data.user as User;
    } catch {
      if (current === revision) {
        token = null;
        publish(null);
      }
      return null;
    } finally {
      flight = null;
    }
  })();
  return flight;
}
export async function signIn(email: string, password: string) {
                                                             
  if (flight) await flight;
  const response = await fetch("/api/v1/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password }),
  });
  const body = await response.json();
  if (!response.ok)
    throw new ApiError(response.status, body.message || "Đăng nhập thất bại.");
  revision++;
  token = body.data.accessToken;
  publish(body.data.user);
  return body.data.user as User;
}
export async function signOut() {
  if (flight) await flight;
  await api("auth/logout", { method: "POST" }, false);
  clearSession();
}
export async function api<T>(
  path: string,
  options: RequestInit = {},
  authenticated = true,
): Promise<T> {
  async function send() {
    const headers = new Headers(options.headers);
    if (options.body) headers.set("Content-Type", "application/json");
    if (authenticated && token) headers.set("Authorization", `Bearer ${token}`);
    return fetch(`/api/v1/${path}`, {
      ...options,
      headers,
      credentials: "same-origin",
      cache: "no-store",
    });
  }
  const sentToken = token;
  let response = await send();
  if (response.status === 401 && authenticated) {
                                                                                   
    const user = token && token !== sentToken ? true : await refreshSession();
    if (user) response = await send();
    else
      throw new ApiError(
        401,
        "Phiên đăng nhập đã hết. Vui lòng đăng nhập lại.",
      );
  }
  const body = await response
    .json()
    .catch(() => ({ message: "Phản hồi không hợp lệ." }));
  if (response.status === 401 && authenticated) clearSession();
  if (!response.ok)
    throw new ApiError(
      response.status,
      body.message || "Yêu cầu chưa được xử lý.",
    );
  return body.data as T;
}
export function returnPath(
  value: string | null | undefined,
  fallback = "/bookings",
) {
  return value?.startsWith("/") &&
    !value.startsWith("//") &&
    !value.includes("\\") &&
    !value.startsWith("/login") &&
    !value.startsWith("/register")
    ? value
    : fallback;
}
