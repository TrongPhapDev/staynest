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
