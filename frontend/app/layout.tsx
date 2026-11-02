import type { Metadata } from "next";
import "./globals.css";
import "./experience.css";
import { AuthProvider } from "../components/auth-provider";
import { Suspense } from "react";

export const metadata: Metadata = {
  title: "StayNest · Tìm một nơi, mở một hành trình",
  description: "Tìm chỗ nghỉ cho chuyến đi tiếp theo của bạn cùng StayNest.",
};

export default function RootLayout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="vi">
      <body>
        <a className="skip-link" href="#noi-dung-chinh">
          Bỏ qua đến nội dung chính
        </a>
        <Suspense fallback={<p>Đang tải StayNest…</p>}>
          <AuthProvider>{children}</AuthProvider>
        </Suspense>
      </body>
    </html>
  );
}
