"use client";
import type { Portal } from "../../lib/shared/session-client";
import { useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import Link from "next/link";
import { Header } from "./header";
import { useApiClient } from "./auth-provider";
import { returnPath } from "../../lib/shared/navigation";
export function AuthScreen({ register = false, portal = "guest" }: { register?: boolean; portal?: Portal }) {
  const partner = portal === "partner", admin = portal === "admin";
  const { api, signIn } = useApiClient();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const router = useRouter();
  const params = useSearchParams();
  const fallback = partner ? "/partner/overview" : admin ? "/admin" : "/bookings";
  const requested = returnPath(params.get("next"), fallback);
  const belongs = portal === "guest" ? !/^\/(partner|admin)(?:\/|$)/.test(requested)
    : (requested === `/${portal}` || requested.startsWith(`/${portal}/`)) && !requested.startsWith(`/${portal}/login`);
  const next = belongs ? requested : fallback;
  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const data = new FormData(event.currentTarget);
    setBusy(true);
    setError("");
    try {
      const email = String(data.get("email")).trim(),
        password = String(data.get("password"));
      if (register) {
        if (password !== data.get("confirm"))
          throw new Error("Hai mật khẩu chưa khớp.");
        await api(
          "auth/register",
          {
            method: "POST",
            body: JSON.stringify({
              fullName: String(data.get("fullName")).trim(),
              email,
              password,
            }),
          },
          false,
        );
      }
      await signIn(email, password);
      router.replace(next);
    } catch (cause) {
      setError(
        cause instanceof Error ? cause.message : "Chưa thực hiện được yêu cầu.",
      );
    } finally {
      setBusy(false);
    }
  }
  return (
    <>
      {partner || admin ? <header className="partner-login-header"><Link href={admin ? "/admin/login" : "/partner/login"} className="partner-wordmark">staynest <span>{admin ? "Admin" : "Partner"}</span></Link><Link href="/">Trang đặt phòng</Link></header> : <Header />}
      <main id="noi-dung-chinh" tabIndex={-1} className={`auth-page ${partner || admin ? "partner-auth-page" : ""} ${partner ? "partner-sign-in" : ""}`}>
        <div className="auth-story">
          <span className="eyebrow">{admin ? "QUẢN TRỊ HỆ THỐNG" : partner ? "KHÔNG GIAN DÀNH CHO ĐỐI TÁC" : "CHÀO BẠN, NGƯỜI LỮ KHÁCH"}</span>
          <h1>
            {admin ? "Điều hành StayNest." : partner ? "Quản lý chỗ nghỉ." : "Một tài khoản."}
            <br />
            {admin ? "Rõ ràng và tập trung." : partner ? "Sẵn sàng đón khách." : "Những chuyến đi đáng nhớ."}
          </h1>
          <p>
            {admin ? "Kiểm duyệt chỗ nghỉ, quản lý người dùng và theo dõi vận hành hệ thống." : partner ? "Theo dõi đơn đặt phòng, cập nhật giá và số phòng, hoàn thiện thông tin cơ sở trong cùng một nơi." : "Lưu lại hành trình, theo dõi đơn phòng và tận hưởng chuyến đi theo cách của bạn."}
          </p>
          <Link href="/">{partner ? "Bạn muốn đặt phòng? Về trang khách" : "Khám phá StayNest"}</Link>
        </div>
        <section className="auth-card">
          <h2>{admin ? "Đăng nhập quản trị" : partner ? "Đăng nhập đối tác" : register ? "Tạo tài khoản" : "Chào mừng trở lại"}</h2>
          <p>
            {register
              ? "Bắt đầu chuyến đi đầu tiên cùng StayNest."
              : admin ? "Sử dụng tài khoản đã được cấp quyền Admin." : partner ? "Sử dụng tài khoản đã được cấp quyền Partner." : "Đăng nhập để quản lý chuyến đi của bạn."}
          </p>
          <form onSubmit={submit} className="app-form">
            {register && (
              <label>
                Họ và tên
                <input
                  name="fullName"
                  autoComplete="name"
                  required
                  maxLength={150}
                />
              </label>
            )}
            <label>
              Email
              <input
                name="email"
                type="email"
                autoComplete="email"
                required
                maxLength={255}
              />
            </label>
            <label>
              Mật khẩu
              <span className="password-field">
                <input
                  name="password"
                  aria-label="Mật khẩu"
                  type={showPassword ? "text" : "password"}
                  autoComplete={register ? "new-password" : "current-password"}
                  required
                  minLength={register ? 8 : 1}
                  maxLength={128}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((value) => !value)}
                  aria-pressed={showPassword}
                  aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                >
                  {showPassword ? "Ẩn" : "Hiện"}
                </button>
              </span>
            </label>
            {register && (
              <label>
                Nhập lại mật khẩu
                <input
                  name="confirm"
                  type="password"
                  autoComplete="new-password"
                  required
                  minLength={8}
                />
              </label>
            )}
            {error && (
              <p className="form-error" role="alert">
                {error}
              </p>
            )}
            <button className="blue-button" disabled={busy}>
              {busy
                ? "Đang xử lý…"
                : register
                  ? "Đăng ký & tiếp tục"
                  : "Đăng nhập"}
            </button>
          </form>
          {portal === "guest" && <p className="auth-switch">
            {register ? "Đã có tài khoản?" : "Chưa có tài khoản?"}{" "}
            <Link
              href={`${register ? "/login" : "/register"}?next=${encodeURIComponent(next)}`}
            >
              {register ? "Đăng nhập" : "Đăng ký miễn phí"}
            </Link>
          </p>}
          <p className="auth-note">
            {admin ? "Chỉ tài khoản Admin được truy cập cổng quản trị." : partner ? "Chỉ tài khoản Partner được truy cập. Nếu chưa có quyền đối tác, liên hệ quản trị viên StayNest." : "Tài khoản mới có quyền khách. Chủ cơ sở cần được quản trị viên cấp hồ sơ Partner."}
          </p>
        </section>
      </main>
    </>
  );
}
