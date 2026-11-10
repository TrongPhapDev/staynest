import type { CSSProperties } from "react";

const paths: Record<string, string> = {
  filter: "M4 7h16M7 12h10M10 17h4M8 5v4M16 10v4M12 15v4",
  search: "m21 21-4.35-4.35M19 10.5a8.5 8.5 0 1 1-17 0 8.5 8.5 0 0 1 17 0",
  calendar: "M8 2v4m8-4v4M3 10h18M5 4h14a2 2 0 0 1 2 2v14H3V6a2 2 0 0 1 2-2",
  people:
    "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2m20 0v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0",
  bed: "M3 18V5m0 8h18v5M3 9h7v4m0-6h7a4 4 0 0 1 4 4v2M3 18v3m18-3v3",
  home: "m3 10 9-7 9 7v11h-6v-7H9v7H3V10",
  arrow: "m9 5 7 7-7 7",
  chevron: "m6 9 6 6 6-6",
  dashboard: "M3 3h7v7H3zM14 3h7v4h-7zM14 11h7v10h-7zM3 14h7v7H3z",
  building: "M4 21V3h12v18M16 9h4v12M2 21h20M8 7h4M8 11h4M8 15h4M8 21v-2h4v2",
  briefcase: "M8 6V3h8v3M3 6h18v14H3zM3 11c5 4 13 4 18 0M10 12h4v3h-4z",
  shield: "M12 3 3 7v6c0 4 9 8 9 8s9-4 9-8V7zM8 12l3 3 5-6",
  ticket: "M3 7h18v4a2 2 0 0 0 0 4v3H3v-3a2 2 0 0 0 0-4zM15 7v2m0 3v2m0 3v1",
  document: "M5 3h10l4 4v14H5zM14 3v5h5M8 12h8M8 16h6",
  logout: "M9 4H4v16h5M12 8l4 4-4 4M8 12h13",
  external: "M14 3h7v7M21 3 10 14M10 4H4v16h16v-6",
  close: "m6 6 12 12M18 6 6 18",
  user: "M20 21v-2a7 7 0 0 0-14 0v2M17 7a5 5 0 1 1-10 0 5 5 0 0 1 10 0",
  menu: "M4 6h16M4 12h16M4 18h16",
  heart:
    "M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8Z",
  check: "m5 12 4 4L19 6",
  pin: "M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 1 1 16 0ZM15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0",
};

export function Icon({
  name,
  size = 22,
  style,
}: {
  name: string;
  size?: number;
  style?: CSSProperties;
}) {
  return (
    <svg
      width={size}
      height={size}
      style={style}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d={paths[name] ?? paths.home} />
    </svg>
  );
}
