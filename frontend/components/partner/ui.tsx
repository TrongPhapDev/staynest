"use client";

import { ReactNode, useEffect } from "react";
import { Icon } from "../shared/icon";

export function formatVnd(value: number | null | undefined): string {
  if (value == null || !Number.isFinite(Number(value))) return "—";
  return `${Math.round(Number(value)).toLocaleString("vi-VN")} ₫`;
}

export function formatVndNumber(value: number | null | undefined): string {
  if (value == null || !Number.isFinite(Number(value))) return "—";
  return Math.round(Number(value)).toLocaleString("vi-VN");
}

export function formatShortDate(isoDate: string): string {
  if (!isoDate) return "—";
  const d = new Date(isoDate.length === 10 ? `${isoDate}T00:00:00Z` : isoDate);
  if (Number.isNaN(d.getTime())) return isoDate;
  return new Intl.DateTimeFormat("vi-VN", {
    day: "2-digit",
    month: "short",
    timeZone: "UTC",
  }).format(d);
}

export function formatFullDate(isoDate: string): string {
  if (!isoDate) return "—";
  const d = new Date(isoDate.length === 10 ? `${isoDate}T00:00:00Z` : isoDate);
  if (Number.isNaN(d.getTime())) return isoDate;
  return new Intl.DateTimeFormat("vi-VN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    timeZone: "UTC",
  }).format(d);
}

export function offsetIsoDate(isoDate: string, days: number): string {
  return new Date(Date.parse(`${isoDate}T00:00:00Z`) + days * 86400000)
    .toISOString()
    .slice(0, 10);
}

export function downloadCsv(filename: string, rows: (string | number | null | undefined)[][]) {
  const esc = (cell: string | number | null | undefined) => {
    const s = String(cell ?? "");
    return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  };
  const csv = "\uFEFF" + rows.map((r) => r.map(esc).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

export function Card({
  children,
  className = "",
  flush = false,
  compact = false,
}: {
  children: ReactNode;
  className?: string;
  flush?: boolean;
  compact?: boolean;
}) {
  return (
    <section
      className={`snp-card${flush ? " snp-card--flush" : ""}${compact ? " snp-card--compact" : ""}${className ? ` ${className}` : ""}`}
    >
      {children}
    </section>
  );
}

export function Stat({ label, value }: { label: string; value: string | number }) {
  return (
    <div>
      <p className="snp-stat-label">{label}</p>
      <p className="snp-stat-value">{value}</p>
    </div>
  );
}

export function PageHeader({
  title,
  sub,
  actions,
}: {
  title: ReactNode;
  sub?: ReactNode;
  actions?: ReactNode;
}) {
  return (
    <header className="snp-page-header">
      <div>
        <h1>{title}</h1>
        {sub && <p>{sub}</p>}
      </div>
      {actions && <div>{actions}</div>}
    </header>
  );
}

export type BadgeTone = "g" | "a" | "r" | "b" | "n";

export function Badge({ tone, children }: { tone: BadgeTone; children: ReactNode }) {
  return <span className={`snp-badge snp-badge-${tone}`}>{children}</span>;
}

export function Field({
  label,
  wide = false,
  children,
}: {
  label: string;
  wide?: boolean;
  children: ReactNode;
}) {
  return (
    <label className={`snp-field${wide ? " snp-field--wide" : ""}`}>
      {label}
      {children}
    </label>
  );
}

export function Toggle({
  label,
  on,
  disabled = false,
  onChange,
}: {
  label: string;
  on: boolean;
  disabled?: boolean;
  onChange: (next: boolean) => void;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={on}
      aria-label={label}
      disabled={disabled}
      onClick={() => onChange(!on)}
      className={`snp-toggle${on ? " snp-toggle--on" : ""}`}
    >
      <span className="snp-toggle-thumb" />
    </button>
  );
}

export function Modal({
  title,
  onClose,
  children,
  footer,
}: {
  title: string;
  onClose: () => void;
  children: ReactNode;
  footer?: ReactNode;
}) {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  return (
    <>
      <div className="snp-backdrop" onClick={onClose} />
      <div role="dialog" aria-modal="true" aria-label={title} className="snp-modal">
        <div className="snp-modal-head">
          <h2>{title}</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng"
            style={{
              border: "none",
              background: "transparent",
              color: "#475569",
              cursor: "pointer",
              padding: 4,
              display: "grid",
              placeItems: "center",
            }}
          >
            <Icon name="close" size={20} />
          </button>
        </div>
        <div className="snp-modal-body">{children}</div>
        {footer && <div className="snp-modal-foot">{footer}</div>}
      </div>
    </>
  );
}

export function EmptyState({
  icon = "building",
  title,
  description,
  action,
}: {
  icon?: string;
  title: string;
  description: string;
  action?: ReactNode;
}) {
  return (
    <section className="snp-empty">
      <div className="snp-icon-box" style={{ margin: "0 auto", width: 48, height: 48 }}>
        <Icon name={icon} size={24} />
      </div>
      <h2>{title}</h2>
      <p>{description}</p>
      {action}
    </section>
  );
}

export function LoadingState({ message = "Đang tải dữ liệu…" }: { message?: string }) {
  return (
    <div className="snp-stack" role="status" aria-live="polite">
      <div className="snp-grid-2">
        <div className="snp-skeleton" style={{ height: 140 }} />
        <div className="snp-skeleton" style={{ height: 140 }} />
      </div>
      <div className="snp-skeleton" style={{ height: 240 }} />
      <p style={{ textAlign: "center", fontSize: 13.5, color: "#64748b", margin: 0 }}>{message}</p>
    </div>
  );
}

export function NoticeBanner({
  tone = "info",
  title,
  children,
  action,
}: {
  tone?: "info" | "warn" | "error";
  title?: string;
  children: ReactNode;
  action?: ReactNode;
}) {
  const cls =
    tone === "error"
      ? "snp-notice snp-notice--error"
      : tone === "warn"
        ? "snp-notice snp-notice--warn"
        : "snp-notice";
  return (
    <div className={cls} role={tone === "error" ? "alert" : "status"}>
      <span style={{ flexShrink: 0, marginTop: 2 }}>
        <Icon name="info" size={18} />
      </span>
      <div style={{ flex: 1 }}>
        {title && <strong style={{ display: "block", marginBottom: 4 }}>{title}</strong>}
        <div>{children}</div>
        {action && <div style={{ marginTop: 10 }}>{action}</div>}
      </div>
    </div>
  );
}
