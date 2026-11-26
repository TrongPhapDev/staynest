"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useApiClient, useAuth } from "../../../components/shared/auth-provider";
import { usePartnerWorkspace } from "../../../components/partner/partner-shell";
import {
  Badge,
  Card,
  Field,
  NoticeBanner,
  PageHeader,
} from "../../../components/partner/ui";

export default function PartnerSettingsPage() {
  const router = useRouter();
  const { api, reloadCurrentUser, signOut } = useApiClient();
  const { user } = useAuth();
  const { toast } = usePartnerWorkspace();

  const [fullName, setFullName] = useState(user?.fullName || "");
  const [saving, setSaving] = useState(false);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [signingOut, setSigningOut] = useState(false);

  useEffect(() => {
    if (!user) return;
    setFullName(user.fullName || "");
  }, [user]);

  async function handleSaveProfile(e: React.FormEvent) {
    e.preventDefault();
    if (!fullName.trim()) {
      toast("Vui lòng nhập họ và tên.");
      return;
    }
    setSaving(true);
    try {
      await api("partner/users/me", {
        method: "PATCH",
        body: JSON.stringify({
          fullName: fullName.trim(),
        }),
      });
      await reloadCurrentUser();
      toast("Đã cập nhật hồ sơ đối tác.");
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Chưa cập nhật được hồ sơ.");
    } finally {
      setSaving(false);
    }
  }

  async function handleAvatarUpload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    const form = new FormData();
    form.append("file", file);
    setAvatarBusy(true);
    try {
      await api("partner/users/me/avatar", {
        method: "POST",
        body: form,
      });
      await reloadCurrentUser();
      toast("Đã cập nhật ảnh đại diện.");
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Chưa tải được ảnh đại diện.");
    } finally {
      setAvatarBusy(false);
      e.target.value = "";
    }
  }

  async function handleRemoveAvatar() {
    setAvatarBusy(true);
    try {
      await api("partner/users/me/avatar", { method: "DELETE" });
      await reloadCurrentUser();
      toast("Đã xóa ảnh đại diện.");
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Chưa xóa được ảnh đại diện.");
    } finally {
      setAvatarBusy(false);
    }
  }

  async function handleSignOut() {
    setSigningOut(true);
    try {
      await signOut();
    } catch {
      // ignore
    } finally {
      setSigningOut(false);
      router.replace("/partner/login");
    }
  }

  return (
    <div className="snp-stack">
      <PageHeader
        title="Settings"
        sub="Quản lý thông tin hồ sơ đối tác, ảnh đại diện và phiên đăng nhập."
      />

      <div className="snp-grid-2" style={{ alignItems: "start" }}>
        <Card>
          <h2 className="snp-card-title">Hồ sơ đối tác</h2>
          <div style={{ display: "flex", alignItems: "center", gap: 14, marginBottom: 18 }}>
            <div
              style={{
                width: 56,
                height: 56,
                borderRadius: "50%",
                background: "#e8f0fb",
                color: "#1d4f9e",
                display: "grid",
                placeItems: "center",
                fontWeight: 700,
                fontSize: 20,
                overflow: "hidden",
                flexShrink: 0,
              }}
            >
              {user?.avatarUrl ? (
                <img
                  src={user.avatarUrl}
                  alt={user.fullName}
                  style={{ width: "100%", height: "100%", objectFit: "cover" }}
                />
              ) : (
                (user?.fullName || "P").slice(0, 1).toUpperCase()
              )}
            </div>
            <div style={{ display: "flex", flexWrap: "wrap", gap: 8 }}>
              <label className="snp-btn snp-btn-outline snp-btn-sm" style={{ cursor: "pointer" }}>
                {avatarBusy ? "Đang tải…" : "Đổi ảnh đại diện"}
                <input
                  type="file"
                  accept="image/*"
                  hidden
                  disabled={avatarBusy}
                  onChange={(e) => void handleAvatarUpload(e)}
                />
              </label>
              {user?.avatarUrl && (
                <button
                  type="button"
                  disabled={avatarBusy}
                  onClick={() => void handleRemoveAvatar()}
                  className="snp-btn snp-btn-subtle snp-btn-sm"
                >
                  Xóa ảnh
                </button>
              )}
            </div>
          </div>

          <form onSubmit={(e) => void handleSaveProfile(e)} className="snp-stack-sm">
            <Field label="Họ và tên">
              <input
                className="snp-input"
                required
                maxLength={150}
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
              />
            </Field>
            <Field label="Email đăng nhập">
              <input className="snp-input" value={user?.email || ""} disabled style={{ background: "#f8fafc", color: "#64748b" }} />
            </Field>
            <div style={{ paddingTop: 4 }}>
              <button type="submit" disabled={saving} className="snp-btn snp-btn-primary">
                {saving ? "Đang lưu…" : "Save changes"}
              </button>
            </div>
          </form>
        </Card>

        <div className="snp-stack">
          <Card>
            <h2 className="snp-card-title">Security &amp; Session</h2>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", padding: "8px 0", borderBottom: "1px solid #f1f5f9", fontSize: 14 }}>
              <span>Vai trò tài khoản</span>
              <Badge tone="b">{user?.role || "PARTNER"}</Badge>
            </div>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", padding: "12px 0", fontSize: 14 }}>
              <div>
                <strong>Phiên làm việc hiện tại</strong>
                <div style={{ fontSize: 12.5, color: "#64748b" }}>
                  Đăng xuất khỏi Partner Portal trên trình duyệt này.
                </div>
              </div>
              <button
                type="button"
                disabled={signingOut}
                onClick={() => void handleSignOut()}
                className="snp-btn snp-btn-danger-outline snp-btn-sm"
              >
                {signingOut ? "Đang thoát…" : "Đăng xuất"}
              </button>
            </div>
          </Card>

          <NoticeBanner tone="info" title="Tính năng quản trị nhóm & bảo mật nâng cao">
            Backend StayNest hiện hỗ trợ cập nhật hồ sơ và ảnh đại diện đối tác. Các tính năng mời thành viên nhóm (Team members), tùy chỉnh thông báo email, xác thực 2 bước (2FA) và đổi mật khẩu trực tuyến chưa có API backend tương ứng nên chưa được kích hoạt.
          </NoticeBanner>
        </div>
      </div>
    </div>
  );
}
