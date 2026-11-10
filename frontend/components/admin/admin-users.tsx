"use client";
import { useState } from "react";
import { useApiClient } from "../shared/auth-provider";
import type { AdminUser } from "../../types/admin/management";
import type { Page } from "../../types/shared/booking";
import { time } from "../../types/shared/booking";
import { useAuth } from "../shared/auth-provider";
import { Empty, ErrorBox, Pager, useApiData } from "../shared/app-ui";
import { ResourceForm, type Field } from "../shared/resource-form";

const roles = [
  { value: "GUEST", label: "Khách" },
  { value: "ADMIN", label: "Quản trị viên" },
];
const roleName = { GUEST: "Khách", PARTNER: "Đối tác", ADMIN: "Quản trị viên" };
type Action = {
  kind: "status" | "role" | "delete" | "detail";
  user: AdminUser;
};
export function AdminUsers() {
  const { api } = useApiClient();
  const { user: actor } = useAuth();
  const [page, setPage] = useState(0),
    [role, setRole] = useState(""),
    [status, setStatus] = useState("");
  const [creating, setCreating] = useState(false),
    [action, setAction] = useState<Action | null>(null);
  const [error, setError] = useState(""),
    [message, setMessage] = useState(""),
    [busy, setBusy] = useState(false);
  const query = new URLSearchParams({ page: String(page), size: "10" });
  if (role) query.set("role", role);
  if (status) query.set("status", status);
  const list = useApiData<Page<AdminUser>>(`admin/users?${query}`);
  const detail = useApiData<AdminUser>(
    action?.kind === "detail" ? `admin/users/${action.user.id}` : null,
  );
  const close = () => {
    setAction(null);
    setCreating(false);
    setError("");
  };
  function select(kind: Action["kind"], user: AdminUser) {
    close();
    setMessage("");
    setAction({ kind, user });
  }
  const createFields: Field[] = [
    { name: "fullName", label: "Họ và tên", required: true, maxLength: 150 },
    {
      name: "email",
      label: "Email",
      type: "email",
      required: true,
      maxLength: 255,
    },
    {
      name: "password",
      label: "Mật khẩu ban đầu",
      type: "password",
      required: true,
      maxLength: 72,
      hint: "Từ 8 đến 72 byte. Không dùng mật khẩu tài khoản cá nhân.",
    },
    {
      name: "role",
      label: "Quyền",
      type: "select",
      required: true,
      options: roles,
      hint: "Cấp quyền Đối tác qua màn hình Đối tác.",
    },
  ];
  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">QUẢN TRỊ TÀI KHOẢN</span>
        <h1>Người dùng</h1>
        <p>Quản lý quyền và trạng thái truy cập của tài khoản.</p>
      </div>
      <div className="surface-card table-toolbar">
        <label>
          Quyền
          <select
            value={role}
            onChange={(e) => {
              setRole(e.target.value);
              setPage(0);
            }}
          >
            <option value="">Tất cả quyền</option>
            <option value="GUEST">Khách</option>
            <option value="PARTNER">Đối tác</option>
            <option value="ADMIN">Quản trị viên</option>
          </select>
        </label>
        <label>
          Trạng thái
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
          >
            <option value="">Tất cả trạng thái</option>
            <option value="ACTIVE">Đang hoạt động</option>
            <option value="LOCKED">Đã khóa</option>
          </select>
        </label>
        <button className="outline-button" onClick={list.reload}>
          Làm mới
        </button>
        <button
          className="blue-button"
          onClick={() => {
            close();
            setMessage("");
            setCreating(true);
          }}
        >
          Tạo người dùng
        </button>
      </div>
      {(error || list.error) && (
        <ErrorBox message={error || list.error} retry={list.reload} />
      )}
      {message && (
        <p className="success-notice" role="status">
          {message}
        </p>
      )}
      {creating && (
        <ResourceForm
          title="Tạo người dùng"
          fields={createFields}
          initial={{ role: "GUEST" }}
          onCancel={close}
          submit={async (body) => {
            const bytes = new TextEncoder().encode(
              String(body.password),
            ).length;
            if (bytes < 8 || bytes > 72)
              throw new Error("Mật khẩu phải từ 8 đến 72 byte.");
            await api("admin/users", { method: "POST", body: JSON.stringify(body) });
            close();
            setMessage("Đã tạo tài khoản.");
            list.reload();
          }}
        />
      )}
      {action && (action.kind === "status" || action.kind === "role") && (
        <ResourceForm
          key={`${action.kind}-${action.user.id}`}
          title={`${action.kind === "status" ? "Đổi trạng thái" : "Đổi quyền"} · ${action.user.fullName}`}
          onCancel={close}
          initial={action.user}
          fields={
            action.kind === "status"
              ? [
                  {
                    name: "status",
                    label: "Trạng thái mới",
                    type: "select",
                    required: true,
                    options: [
                      { value: "ACTIVE", label: "Đang hoạt động" },
                      { value: "LOCKED", label: "Đã khóa" },
                    ],
                    hint: "Khóa tài khoản sẽ thu hồi phiên refresh hiện có.",
                  },
                ]
              : [
                  {
                    name: "role",
                    label: "Quyền mới",
                    type: "select",
                    required: true,
                    options: roles,
                    hint: "Đổi quyền sẽ thu hồi phiên refresh. Cấp quyền Đối tác ở màn hình Đối tác.",
                  },
                ]
          }
          submit={async (body) => {
            await api(
              `admin/users/${action.user.id}${action.kind === "role" ? "/role" : ""}`,
              { method: "PATCH", body: JSON.stringify(body) },
            );
            close();
            setMessage("Đã cập nhật tài khoản.");
            list.reload();
          }}
        />
      )}
      {action?.kind === "detail" && (
        <section className="surface-card editor-card">
          <div className="editor-heading">
            <h2>Chi tiết tài khoản</h2>
            <button className="text-link" onClick={close}>
              Đóng
            </button>
          </div>
          {detail.loading ? (
            <p role="status">Đang tải tài khoản…</p>
          ) : detail.error ? (
            <ErrorBox message={detail.error} retry={detail.reload} />
          ) : (
            detail.data && (
              <dl className="account-facts">
                <dt>Họ tên</dt>
                <dd>{detail.data.fullName}</dd>
                <dt>Email</dt>
                <dd>{detail.data.email}</dd>
                <dt>Quyền</dt>
                <dd>{roleName[detail.data.role]}</dd>
                <dt>Ngày tạo</dt>
                <dd>{time(detail.data.createdAt)}</dd>
                <dt>Cập nhật</dt>
                <dd>{time(detail.data.updatedAt)}</dd>
              </dl>
            )
          )}
        </section>
      )}
      {action?.kind === "delete" && (
        <section
          className="surface-card editor-card"
          role="region"
          aria-label="Xác nhận xóa tài khoản"
        >
          <h2>Xóa tài khoản {action.user.fullName}?</h2>
          <p>
            Tài khoản phải được khóa và không có hồ sơ Partner, booking hoặc ảnh
            đã tải lên. Máy chủ sẽ kiểm tra lại trước khi xóa.
          </p>
          <div className="button-row">
            <button
              className="danger-button"
              disabled={busy}
              onClick={async () => {
                if (busy) return;
                setBusy(true);
                setError("");
                try {
                  await api(`admin/users/${action.user.id}`, { method: "DELETE" });
                  setAction(null);
                  setMessage("Đã xóa tài khoản.");
                  if (page > 0 && list.data?.content.length === 1)
                    setPage(page - 1);
                  else list.reload();
                } catch (cause) {
                  setError(
                    cause instanceof Error
                      ? cause.message
                      : "Chưa xóa được tài khoản.",
                  );
                } finally {
                  setBusy(false);
                }
              }}
            >
              {busy ? "Đang xóa…" : "Xác nhận xóa"}
            </button>
            <button className="outline-button" disabled={busy} onClick={close}>
              Giữ tài khoản
            </button>
          </div>
        </section>
      )}
      {list.loading && <p role="status">Đang tải người dùng…</p>}
      {!list.loading && list.data?.content.length === 0 && (
        <Empty>Không có tài khoản phù hợp với bộ lọc.</Empty>
      )}
      {!!list.data?.content.length && (
        <div className="surface-card table-scroll">
          <table>
            <thead>
              <tr>
                <th>Tài khoản</th>
                <th>Quyền</th>
                <th>Trạng thái</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {list.data.content.map((u) => (
                <tr key={u.id}>
                  <td>
                    <strong>{u.fullName}</strong>
                    <small className="management-subline">
                      #{u.id} · {u.email}
                    </small>
                  </td>
                  <td>{roleName[u.role]}</td>
                  <td>
                    {u.status === "LOCKED" ? "Đã khóa" : "Đang hoạt động"}
                  </td>
                  <td>
                    <div className="button-row">
                      <button
                        className="outline-button"
                        onClick={() => select("detail", u)}
                      >
                        Chi tiết
                      </button>
                      <button
                        className="outline-button"
                        disabled={u.id === actor?.id}
                        onClick={() => select("status", u)}
                      >
                        Đổi trạng thái
                      </button>
                      <button
                        className="outline-button"
                        disabled={u.id === actor?.id || u.role === "PARTNER"}
                        onClick={() => select("role", u)}
                      >
                        Đổi quyền
                      </button>
                      <button
                        className="danger-button"
                        disabled={
                          u.id === actor?.id ||
                          u.status !== "LOCKED" ||
                          u.role === "PARTNER"
                        }
                        onClick={() => select("delete", u)}
                      >
                        Xóa
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {list.data && (
        <Pager
          page={page}
          total={list.data.meta.totalPages}
          onChange={setPage}
        />
      )}
    </>
  );
}
