"use client";

import { Suspense, useId, useState, useTransition } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import Link from "next/link";
import { useApiClient } from "../../../components/shared/auth-provider";
import { returnPath } from "../../../lib/shared/navigation";
import { useInlineValidation } from "../../../components/shared/inline-validation";
import { Icon } from "../../../components/shared/icon";
import styles from "./login.module.css";

function PartnerLoginForm() {
  const { signIn } = useApiClient();
  const [submitting, setSubmitting] = useState(false);
  const [opening, startOpening] = useTransition();
  const busy = submitting || opening;
  const [error, setError] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const passwordId = useId();
  const passwordAction = showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu";
  const router = useRouter();
  const params = useSearchParams();

  const fallback = "/partner/overview";
  const requested = returnPath(params.get("next"), fallback);
  const belongs =
    (requested === "/partner" || requested.startsWith("/partner/")) &&
    !requested.startsWith("/partner/login");
  const next = belongs ? requested : fallback;

  const validation = useInlineValidation({
    email: {
      required: "Vui lòng nhập email.",
      invalid: "Email chưa đúng định dạng. Ví dụ: partner@staynest.vn.",
    },
    password: {
      required: "Vui lòng nhập mật khẩu.",
      validate: (value) => {
        if (!value.trim()) return "Vui lòng nhập mật khẩu.";
        if (new TextEncoder().encode(value).length > 72) {
          return "Mật khẩu tối đa 72 byte. Ký tự có dấu có thể chiếm nhiều byte.";
        }
      },
    },
  });

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setError("");
    if (!validation.validate(event.currentTarget)) return;
    const data = new FormData(event.currentTarget);
    setSubmitting(true);
    try {
      const email = String(data.get("email")).trim();
      const password = String(data.get("password"));
      await signIn(email, password);
      startOpening(() => router.replace(next));
    } catch (cause) {
      setError(
        cause instanceof Error ? cause.message : "Chưa thực hiện được yêu cầu.",
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className={styles.page}>
      <header className={styles.header}>
        <div className={styles.headerInner}>
          <Link href="/partner" className={styles.brand}>
            <span className={styles.brandMark}>S</span>
            <span className={styles.brandWord}>staynest</span>
            <span className={styles.brandPipe} aria-hidden="true" />
            <span className={styles.brandSub}>Partner Portal</span>
          </Link>
          <nav className={styles.headerLinks} aria-label="Liên kết nhanh">
            <Link href="/partner">Partner Hub</Link>
            <Link href="/">Trang đặt phòng</Link>
          </nav>
        </div>
      </header>

      <main id="noi-dung-chinh" tabIndex={-1} className={styles.main}>
        <section className={styles.card} aria-label="Biểu mẫu đăng nhập đối tác">
          <span className={styles.eyebrow}>Cổng đối tác</span>
          <h2>Đăng nhập đối tác</h2>
          <p className={styles.formSubtitle}>
            Sử dụng tài khoản đã được cấp quyền Partner để truy cập bảng điều khiển.
          </p>

          <form {...validation.formProps} onSubmit={submit} className={styles.form}>
            <label className={styles.field}>
              <span className={styles.fieldLabel}>Email đối tác</span>
              <span className={styles.inputWrap}>
                <span className={styles.inputIcon}>
                  <Icon name="mail" size={17} />
                </span>
                <input
                  {...validation.field("email")}
                  className={styles.input}
                  type="email"
                  autoComplete="email"
                  placeholder="partner@staynest.vn"
                  required
                  maxLength={255}
                />
              </span>
              {validation.error("email")}
            </label>

            <label className={styles.field}>
              <span className={styles.fieldLabel}>Mật khẩu</span>
              <span className={styles.inputWrap}>
                <span className={styles.inputIcon}>
                  <Icon name="shield" size={17} />
                </span>
                <input
                  {...validation.field("password")}
                  id={passwordId}
                  aria-label="Mật khẩu"
                  className={`${styles.input} ${styles.inputPassword}`}
                  type={showPassword ? "text" : "password"}
                  autoComplete="current-password"
                  autoCapitalize="none"
                  spellCheck={false}
                  placeholder="Nhập mật khẩu của bạn"
                  required
                  minLength={1}
                  maxLength={128}
                />
                <button
                  type="button"
                  className={styles.togglePw}
                  onClick={() => setShowPassword((value) => !value)}
                  aria-controls={passwordId}
                  aria-label={passwordAction}
                  title={passwordAction}
                >
                  <Icon name={showPassword ? "eye-off" : "eye"} size={18} />
                </button>
              </span>
              {validation.error("password")}
            </label>

            {error && (
              <p className={styles.errorBanner} role="alert">
                {error}
              </p>
            )}

            <button type="submit" className={styles.submitBtn} disabled={busy} aria-busy={busy}>
              {opening
                ? "Đang chuyển đến bảng điều khiển…"
                : submitting
                  ? "Đang xác thực…"
                  : "Đăng nhập"}
            </button>
          </form>

          <div className={styles.helperBox}>
            Chỉ tài khoản được cấp quyền <strong>Partner</strong> mới có thể truy cập. Nếu chưa có quyền đối tác, vui lòng liên hệ quản trị viên StayNest qua{" "}
            <a href="mailto:letrongphap.work@gmail.com">letrongphap.work@gmail.com</a>.
          </div>

          <div className={styles.backLinkRow}>
            <Link href="/partner">← Quay lại Partner Hub</Link>
            <Link href="/help">Trung tâm trợ giúp</Link>
          </div>
        </section>
      </main>
    </div>
  );
}

export default function PartnerLoginPage() {
  return (
    <Suspense fallback={null}>
      <PartnerLoginForm />
    </Suspense>
  );
}
