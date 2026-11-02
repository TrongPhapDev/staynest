"use client";
import { useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import Link from "next/link";
import { Header } from "./header";
import { api, returnPath, signIn } from "../lib/api-client";
export function AuthScreen({ register = false }: { register?: boolean }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const router = useRouter();
  const params = useSearchParams();
  const next = returnPath(params.get("next"));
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
      <Header />
      <main id="noi-dung-chinh" tabIndex={-1} className="auth-page">
        <div className="auth-story">
          <span className="eyebrow">CHÀO BẠN, NGƯỜI LỮ KHÁCH</span>
          <h1>
            Một tài khoản.
            <br />
            Những chuyến đi đáng nhớ.
          </h1>
          <p>
            Lưu lại hành trình, theo dõi đơn phòng và tận hưởng chuyến đi theo
            cách của bạn.
          </p>
          <Link href="/">← Khám phá StayNest</Link>
        </div>
        <section className="auth-card">
          <h2>{register ? "Tạo tài khoản" : "Chào mừng trở lại"}</h2>
          <p>
            {register
              ? "Bắt đầu chuyến đi đầu tiên cùng StayNest."
              : "Đăng nhập để quản lý chuyến đi của bạn."}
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
          <p className="auth-switch">
            {register ? "Đã có tài khoản?" : "Chưa có tài khoản?"}{" "}
            <Link
              href={`${register ? "/login" : "/register"}?next=${encodeURIComponent(next)}`}
            >
              {register ? "Đăng nhập" : "Đăng ký miễn phí"}
            </Link>
          </p>
          <p className="auth-note">
            Tài khoản mới có quyền khách. Chủ cơ sở cần được quản trị viên cấp
            hồ sơ Partner.
          </p>
        </section>
      </main>
    </>
  );
}
