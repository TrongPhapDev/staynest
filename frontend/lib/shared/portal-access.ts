import { authCookieHeader } from "./auth-cookie-routing.ts";
import type { Portal } from "./session-client";

export function managedPortal(pathname: string): "partner" | "admin" | null {
  if (/^\/partner(?:\/|$)/.test(pathname)) return "partner";
  if (/^\/admin(?:\/|$)/.test(pathname)) return "admin";
  return null;
}

export async function checkPortalSession(portal: Portal, readCookie: (name: string) => string | undefined,
  origin: string, request: typeof fetch = fetch): Promise<"authenticated" | "anonymous" | "unavailable"> {
  const cookie = authCookieHeader(`auth/${portal}/session`, readCookie);
  if (!cookie) return "anonymous";
  try {
    const response = await request(new URL(`/api/v1/auth/${portal}/session`, origin), {
      headers: { Cookie: cookie }, cache: "no-store", redirect: "manual", signal: AbortSignal.timeout(5000),
    });
    if (response.status === 401 || response.status === 403) return "anonymous";
    if (!response.ok) return "unavailable";
    const body = await response.json();
    return body.data?.role === portal.toUpperCase() ? "authenticated" : "anonymous";
  } catch { return "unavailable"; }
}
