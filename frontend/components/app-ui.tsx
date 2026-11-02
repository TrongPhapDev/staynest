"use client";
import { useEffect, useState } from "react";
import Link from "next/link";
import { api } from "../lib/api-client";
import { statusNames } from "../lib/booking-types";
import { usePathname } from "next/navigation";
export function Status({ value }: { value: string }) {
  return (
    <span className={`status-badge status-${value.toLowerCase()}`}>
      {statusNames[value] || value}
    </span>
  );
}
export function ErrorBox({
  message,
  retry,
}: {
  message: string;
  retry?: () => void;
}) {
  return (
    <div className="error-box" role="alert">
      <p>{message}</p>
      {retry && (
        <button type="button" className="text-link" onClick={retry}>
          Thử lại
        </button>
      )}
    </div>
  );
}
export function Pager({
  page,
  total,
  onChange,
}: {
  page: number;
  total: number;
  onChange: (page: number) => void;
}) {
  return total > 1 ? (
    <div className="pagination">
      <button disabled={page === 0} onClick={() => onChange(page - 1)}>
        Trang trước
      </button>
      <span>
        Trang {page + 1}/{total}
      </span>
      <button disabled={page + 1 >= total} onClick={() => onChange(page + 1)}>
        Trang sau
      </button>
    </div>
  ) : null;
}
export function useApiData<T>(endpoint: string | null) {
  const [data, setData] = useState<T | null>(null),
    [error, setError] = useState(""),
    [loading, setLoading] = useState(true),
    [version, setVersion] = useState(0);
  useEffect(() => {
    if (!endpoint) {
      setLoading(false);
      return;
    }
    let mounted = true;
    setLoading(true);
    setError("");
    setData(null);
    api<T>(endpoint)
      .then((value) => {
        if (mounted) setData(value);
      })
      .catch((cause) => {
        if (mounted) setError(cause.message);
      })
      .finally(() => {
        if (mounted) setLoading(false);
      });
    return () => {
      mounted = false;
    };
  }, [endpoint, version]);
  return { data, error, loading, reload: () => setVersion((v) => v + 1) };
}
export function Empty({ children }: { children: React.ReactNode }) {
  return (
    <div className="empty-card">
      <h3>Chưa có dữ liệu</h3>
      <p>{children}</p>
    </div>
  );
}
export function PortalNav({ admin = false }: { admin?: boolean }) {
  const pathname = usePathname();
  const links = [
    { href: "/partner", label: "Chỗ nghỉ & phòng" },
    { href: "/partner/inventory", label: "Lịch tồn kho" },
    { href: "/partner/bookings", label: "Đơn của cơ sở" },
    ...(admin
      ? [
          { href: "/admin", label: "Tổng quan" },
          { href: "/admin/partners", label: "Đối tác" },
          { href: "/admin/properties", label: "Kiểm duyệt chỗ nghỉ" },
          { href: "/admin/policies", label: "Chính sách hủy" },
          { href: "/admin/bookings", label: "Tất cả đơn phòng" },
        ]
      : []),
    { href: "/", label: "← Trang khách" },
  ];
  return (
    <aside className="portal-nav" data-current={pathname}>
      <Link className="portal-home" href={admin ? "/admin" : "/partner"}>
        {admin ? "StayNest Admin" : "StayNest Partner"}
      </Link>
      {links.map((link) => (
        <Link
          key={link.href}
          href={link.href}
          aria-current={pathname === link.href ? "page" : undefined}
        >
          {link.label}
        </Link>
      ))}
    </aside>
  );
}
