"use client";
                                                                                     
type Intent = {
  hash: string;
  key: string;
  pending: boolean;
  bookingId?: number;
};
const memory = new Map<string, Intent>();
function read(name: string): Intent | undefined {
  try {
    const value = sessionStorage.getItem(name);
    return value ? JSON.parse(value) : memory.get(name);
  } catch {
    return memory.get(name);
  }
}
function write(name: string, value: Intent) {
  memory.set(name, value);
  try {
    sessionStorage.setItem(name, JSON.stringify(value));
  } catch {
                                                                         
  }
}
export async function intent(name: string, payload: unknown): Promise<Intent> {
  const bytes = new TextEncoder().encode(JSON.stringify(payload));
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  const hash = Array.from(new Uint8Array(digest), (value) =>
    value.toString(16).padStart(2, "0"),
  ).join("");
  const previous = read(name);
  if (previous?.hash === hash) return previous;
  if (previous?.pending)
    throw new Error(
      "Còn yêu cầu trước chưa xác định kết quả. Hãy giữ nguyên thông tin để thử lại hoặc kiểm tra Đơn của tôi trước khi tạo yêu cầu khác.",
    );
  const value = { hash, key: crypto.randomUUID(), pending: true };
  write(name, value);
  return value;
}
export function resolved(name: string, value: Intent, bookingId?: number) {
  write(name, { ...value, pending: false, bookingId });
}
export function discardResolvedIntent(
  name: string,
  serverConfirmedFailed = false,
) {
  const previous = read(name);
  if (previous?.pending && !serverConfirmedFailed)
    throw new Error("Yêu cầu còn chưa xác định, không thể tạo mã mới.");
  memory.delete(name);
  try {
    sessionStorage.removeItem(name);
  } catch {}
}
