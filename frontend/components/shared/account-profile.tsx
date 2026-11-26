"use client";
import { useEffect, useState, useRef } from "react";
import Link from "next/link";
import { useAuth } from "./auth-provider";
import { useApiClient } from "./auth-provider";
import { ErrorBox } from "./app-ui";
import { useInlineValidation } from "./inline-validation";

export function AccountProfile() {
  const { api, reloadCurrentUser } = useApiClient();
  const { user } = useAuth();
  const [name, setName] = useState(user?.fullName || "");
  const [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [message, setMessage] = useState("");
  const lock = useRef(false);
  const validation = useInlineValidation({
    fullName: { required: "Vui lòng nhập họ và tên.", validate: (value) => value.trim().length < 2 ? "Họ và tên cần ít nhất 2 ký tự." : undefined },
  });
  const [imageFailed, setImageFailed] = useState<string | null>(null);
  useEffect(() => setName(user?.fullName || ""), [user?.fullName]);
  async function change(action: () => Promise<unknown>, success: string) {
    if (lock.current) return;
    lock.current = true;
    setBusy(true);
    setError("");
    setMessage("");
    try {
      await action();
      await reloadCurrentUser();
      setMessage(success);
    } catch (cause) {
      setError(
        cause instanceof Error
          ? cause.message
          : "Chưa cập nhật được tài khoản.",
      );
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  async function upload(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.currentTarget.files?.[0];
    event.currentTarget.value = "";
    if (!file) return;
    if (
      !["image/jpeg", "image/png", "image/webp"].includes(file.type) ||
      file.size > 2 * 1024 * 1024
    ) {
      setError("Chọn ảnh JPEG, PNG hoặc WebP không quá 2 MB.");
      setMessage("");
      return;
    }
    const body = new FormData();
    body.append("file", file);
    await change(
      () => api("users/me/avatar", { method: "POST", body }),
      "Đã cập nhật ảnh đại diện.",
    );
  }
  return (
    <section className="account-profile-content">
      <span className="eyebrow">THÔNG TIN CỦA BẠN</span>
      <h1>Tài khoản StayNest</h1>
      {user && user.role !== "GUEST" && <p className="workspace-account-caption">
        {user.role === "PARTNER" ? "Hồ sơ tài khoản đối tác" : "Hồ sơ tài khoản quản trị"} · {user.email}
      </p>}
      <div className="profile-grid">
        <section className="surface-card profile-identity">
          <h2>Ảnh đại diện</h2>
          <div className="profile-avatar">
            {user?.avatarUrl && imageFailed !== user.avatarUrl ? (
              <img
                src={user.avatarUrl}
                alt="Ảnh đại diện của bạn"
                onError={() => setImageFailed(user.avatarUrl)}
              />
            ) : (
              <span>{user?.fullName.charAt(0).toUpperCase()}</span>
            )}
          </div>
          <label className="image-upload avatar-upload-control">
            <span>{busy ? "Đang cập nhật…" : "Chọn ảnh mới"}</span>
            <input
              type="file"
              aria-label="Chọn ảnh đại diện"
              accept="image/jpeg,image/png,image/webp"
              disabled={busy}
              onChange={upload}
            />
          </label>
          <small>JPEG, PNG hoặc WebP · tối đa 2 MB.</small>
          {user?.avatarUrl && (
            <button
              type="button"
              className="outline-button"
              disabled={busy}
              onClick={() =>
                void change(
                  () => api("users/me/avatar", { method: "DELETE" }),
                  "Đã bỏ ảnh đại diện.",
                )
              }
            >
              Bỏ ảnh đại diện
            </button>
          )}
        </section>
        <section className="surface-card">
          <h2>Thông tin cá nhân</h2>
          <form
            {...validation.formProps}
            className="app-form"
            onSubmit={(event) => {
              event.preventDefault();
              if (!validation.validate(event.currentTarget)) return;
              const fullName = name.trim();
              void change(
                () =>
                  api("users/me", {
                    method: "PATCH",
                    body: JSON.stringify({ fullName }),
                  }),
                "Đã lưu thông tin cá nhân.",
              );
            }}
          >
            <fieldset disabled={busy}>
              <label>
                Họ và tên
                <input
                  {...validation.field("fullName")}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  minLength={2}
                  maxLength={150}
                  autoComplete="name"
                  required
                />
                {validation.error("fullName")}
              </label>
              <label>
                Email
                <input value={user?.email || ""} readOnly type="email" />
              </label>
            </fieldset>
            <p className="muted-note">
              Mã tài khoản #{user?.id} ·{" "}
              {
                (
                  {
                    GUEST: "Khách",
                    PARTNER: "Đối tác",
                    ADMIN: "Quản trị viên",
                  } as Record<string, string>
                )[user?.role || ""]
              }
            </p>
            <button
              className="blue-button"
              disabled={busy || name.trim() === user?.fullName}
            >
              {busy ? "Đang cập nhật…" : "Lưu thay đổi"}
            </button>
          </form>
          <Link className="text-link" href="/bookings">
            Xem đơn của tôi
          </Link>
        </section>
      </div>
      {error && <ErrorBox message={error} />}
      {message && (
        <p className="success-notice" role="status">
          {message}
        </p>
      )}
    </section>
  );
}
