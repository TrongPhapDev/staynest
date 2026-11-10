"use client";
import { useEffect, useState } from "react";
import Link from "next/link";
import { useApiClient } from "./auth-provider";
import { statusNames } from "../../types/shared/booking";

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
  const { api } = useApiClient();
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
export { PortalNav } from "./portal-nav";
