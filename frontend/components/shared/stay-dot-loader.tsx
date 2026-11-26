"use client";

import React from "react";

export function StayBrandIcon({ size = 44 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 44 44"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      className="stay-brand-icon-svg"
    >
      <rect width="44" height="44" rx="12" fill="url(#staynest-grad)" />
      {/* Mái nhà / Vòm tổ StayNest */}
      <path
        d="M12 21L22 13L32 21"
        stroke="white"
        strokeWidth="2.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      {/* Khung thân tổ ấm */}
      <path
        d="M15.5 20.5V27C15.5 28.6569 16.8431 30 18.5 30H25.5C27.1569 30 28.5 28.6569 28.5 27V20.5"
        stroke="white"
        strokeWidth="2.2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      {/* Ánh đèn tổ ấm StayNest */}
      <circle cx="22" cy="23.5" r="2.5" fill="#facc15" />
      <defs>
        <linearGradient
          id="staynest-grad"
          x1="0"
          y1="0"
          x2="44"
          y2="44"
          gradientUnits="userSpaceOnUse"
        >
          <stop stopColor="#1e40af" />
          <stop offset="0.55" stopColor="#2468e5" />
          <stop offset="1" stopColor="#38bdf8" />
        </linearGradient>
      </defs>
    </svg>
  );
}

export function StayDotLoader({
  size = "md",
  className = "",
  label = "Đang tải…",
}: {
  size?: "sm" | "md" | "lg";
  className?: string;
  label?: string;
}) {
  return (
    <div
      className={`stay-dot-loader stay-dot-loader-${size} ${className}`}
      role="status"
      aria-label={label}
    >
      <span className="stay-dot stay-dot-navy" />
      <span className="stay-dot stay-dot-primary" />
      <span className="stay-dot stay-dot-cyan" />
      <span className="sr-only">{label}</span>
    </div>
  );
}

export function StayAuthLoadingCard({
  message = "Đang kết nối StayNest…",
}: {
  message?: string;
}) {
  return (
    <div className="auth-loading-viewport">
      <div className="auth-loading-card stay-brand-card">
        <div className="stay-loader-icon-wrap">
          <div className="stay-loader-pulse-ring" />
          <StayBrandIcon size={52} />
        </div>
        <div className="stay-loader-brand">
          stay<span className="brand-accent">nest</span>
        </div>
        <StayDotLoader size="md" />
        {message ? <p className="auth-loading-msg">{message}</p> : null}
      </div>
    </div>
  );
}
