"use client";
import { useInlineValidation } from "../shared/inline-validation";
import type { AdminStats as Stats } from "../../types/shared/catalog";
import { useState } from "react";
import { AdminActivity } from "./admin-activity";
import { Icon } from "../shared/icon";
import { useApiClient } from "../shared/auth-provider";
import { type Page, money, time, statusNames } from "../../types/shared/booking";
import { dateInVietnam } from "../shared/search-form";
import { PartnerSelect } from "../shared/partner-selection";
import { useApiData, Status, ErrorBox, Pager, Empty } from "../shared/app-ui";
import {
  ResourceForm,
  policyFields,
  type Field,
  type Row,
} from "../shared/resource-form";

export function AdminOverview() {
  const [from, setFrom] = useState(dateInVietnam(-30)),
    [to, setTo] = useState(dateInVietnam(1));
  const query = new URLSearchParams({
    from: new Date(`${from}T00:00:00+07:00`).toISOString(),
    to: new Date(`${to}T00:00:00+07:00`).toISOString(),
  });
  const { data, error, loading, reload } = useApiData<Stats>(
    `admin/stats?${query}`,
  );
  const counts = Object.values(data?.bookingCountByStatus || {}),
    max = Math.max(1, ...counts);
  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">TỔNG QUAN HOẠT ĐỘNG</span>
        <h1>Bảng điều khiển StayNest</h1>
        <p>
          Theo dõi đơn đặt phòng và kết quả thanh toán trong khoảng thời gian đã chọn.
        </p>
      </div>
      <div className="surface-card table-toolbar">
        <label>
          Từ ngày (giờ Việt Nam)
          <input
            type="date"
            value={from}
            onChange={(e) => {
              if (e.target.value) setFrom(e.target.value);
            }}
          />
        </label>
        <label>
          Đến trước ngày
          <input
            type="date"
            value={to}
            onChange={(e) => {
              if (e.target.value) setTo(e.target.value);
            }}
          />
        </label>
        <button className="outline-button" onClick={reload}>
          Cập nhật
        </button>
      </div>
      {error && <ErrorBox message={error} retry={reload} />}{" "}
      {loading && <p>Đang tổng hợp…</p>}
      {data && (
        <>
          <div className="metric-grid">
            {[
              { label: "Tiền đã thu", value: money(data.grossPaid), icon: "briefcase" },
              { label: "Tiền đã hoàn", value: money(data.refundsPaid), icon: "ticket" },
              { label: "Thực thu", value: money(data.netCollected), icon: "building" },
              { label: "Đơn đặt phòng", value: counts.reduce((sum, count) => sum + count, 0).toLocaleString("vi-VN"), icon: "calendar" },
            ].map((item) => (
              <section className="surface-card metric" key={item.label}>
                <p><Icon name={item.icon} size={19} />{item.label}</p>
                <strong>{item.value}</strong>
              </section>
            ))}
          </div>
          <section className="surface-card">
            <h2>Đơn theo trạng thái</h2>
            <p className="muted-note">
              Ảnh chụp trạng thái tại {time(data.statusAsOf)}
            </p>
            <div className="stats-bars">
              {Object.entries(data.bookingCountByStatus).map(
                ([status, count]) => (
                  <div key={status}>
                    <Status value={status} />
                    <div className="stats-track">
                      <i style={{ width: `${(count / max) * 100}%` }} />
                    </div>
                    <b>{count}</b>
                  </div>
                ),
              )}
            </div>
          </section>
          <AdminActivity />
        </>
      )}
    </>
  );
}

export function AdminResources({ kind }: { kind: "partners" | "policies" }) {
  const { api } = useApiClient();
  const [page, setPage] = useState(0),
    [status, setStatus] = useState(""),
    [edit, setEdit] = useState<Row | null | undefined>(undefined),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false);
  const partner = kind === "partners",
    label = partner ? "Đối tác" : "Chính sách hủy",
    base = partner ? "admin/partners" : "admin/cancellation-policies";
  const query = new URLSearchParams({ page: String(page), size: "10" });
  if (status) query.set("status", status);
  const {
    data,
    loading,
    error: loadError,
    reload,
  } = useApiData<Page<Row>>(`${base}?${query}`);
  const fields: Field[] = partner
    ? edit
      ? [
          {
            name: "companyName",
            label: "Tên công ty",
            required: true,
            maxLength: 200,
          },
          {
            name: "status",
            label: "Trạng thái Partner",
            type: "select",
            required: true,
            options: [
              { value: "PENDING", label: "Chờ kích hoạt" },
              { value: "ACTIVE", label: "Đang hoạt động" },
              { value: "SUSPENDED", label: "Tạm khóa" },
            ],
          },
        ]
      : [
          {
            name: "userId",
            label: "Mã tài khoản người dùng",
            type: "number",
            required: true,
            min: 1,
            hint: "Người dùng cần đăng ký trước; mã tài khoản hiển thị ở trang Tài khoản.",
          },
          {
            name: "companyName",
            label: "Tên công ty",
            required: true,
            maxLength: 200,
          },
        ]
    : policyFields;
  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">QUẢN TRỊ DANH MỤC</span>
        <h1>{label}</h1>
        <p>
          {partner
            ? "Tạo hồ sơ cho người dùng và quản lý trạng thái hoạt động."
            : "Thiết lập điều kiện hủy cho các gói giá."}
        </p>
        <button className="blue-button" onClick={() => setEdit(null)}>
          + Thêm {partner ? "đối tác" : "chính sách"}
        </button>
      </div>
      <div className="table-toolbar">
        <label>
          Trạng thái
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
          >
            <option value="">Tất cả</option>
            {(partner
              ? ["PENDING", "ACTIVE", "SUSPENDED"]
              : ["ACTIVE", "INACTIVE"]
            ).map((s) => (
              <option key={s} value={s}>
                {statusNames[s] || s}
              </option>
            ))}
          </select>
        </label>
        <button className="outline-button" onClick={reload}>
          Làm mới
        </button>
      </div>
      {(loadError || error) && (
        <ErrorBox message={loadError || error} retry={reload} />
      )}{" "}
      {edit !== undefined && (
        <ResourceForm
          key={edit?.id || "new"}
          title={`${edit ? "Chỉnh sửa" : "Tạo"} ${label.toLowerCase()}`}
          fields={fields}
          initial={
            edit || {
              status: "ACTIVE",
              freeCancelBeforeHours: 24,
              penaltyPercent: 100,
            }
          }
          onCancel={() => setEdit(undefined)}
          submit={async (body) => {
            await api(edit ? `${base}/${edit.id}` : base, {
              method: edit ? "PATCH" : "POST",
              body: JSON.stringify(body),
            });
            setEdit(undefined);
            reload();
          }}
        />
      )}
      {loading && <p>Đang tải danh mục…</p>}
      {data?.content.length === 0 && (
        <Empty>Chưa có {label.toLowerCase()} phù hợp.</Empty>
      )}
      <div className="surface-card table-scroll">
        <table>
          <thead>
            <tr>
              <th>Mã</th>
              <th>Tên</th>
              <th>{partner ? "Người dùng" : "Điều kiện"}</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {data?.content.map((row) => (
              <tr key={row.id}>
                <td>#{row.id}</td>
                <td>{String(partner ? row.companyName : row.name)}</td>
                <td>
                  {partner
                    ? `Tài khoản #${row.userId}`
                    : `Trước ${row.freeCancelBeforeHours} giờ · phạt ${row.penaltyPercent}%`}
                </td>
                <td>
                  <Status value={String(row.status)} />
                </td>
                <td>
                  <div className="button-row">
                    <button
                      className="outline-button"
                      onClick={() => setEdit(row)}
                    >
                      Chỉnh sửa
                    </button>
                    <button
                      className="danger-button"
                      disabled={busy}
                      onClick={async () => {
                        if (
                          !confirm(
                            "Xóa mục chưa được sử dụng? Máy chủ sẽ từ chối nếu còn tham chiếu.",
                          )
                        )
                          return;
                        setBusy(true);
                        try {
                          await api(`${base}/${row.id}`, { method: "DELETE" });
                          reload();
                        } catch (cause) {
                          setError(
                            cause instanceof Error
                              ? cause.message
                              : "Không xóa được mục.",
                          );
                        } finally {
                          setBusy(false);
                        }
                      }}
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
      {data && (
        <Pager page={page} total={data.meta.totalPages} onChange={setPage} />
      )}
    </>
  );
}

type Moderated = { property: Row; moderationNote: string | null };
export function Moderation() {
  const rejection = useInlineValidation({ reason: { required: "Vui lòng nhập lý do từ chối." } });
  const { api } = useApiClient();
  const [partnerId, setPartnerId] = useState("");
  const [status, setStatus] = useState("PENDING"),
    [page, setPage] = useState(0),
    [reject, setReject] = useState<number | null>(null),
    [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  const query = new URLSearchParams({ page: String(page), size: "10" });
  if (status) query.set("status", status);
  if (partnerId) query.set("partnerId", partnerId);
  const {
    data,
    error: loadError,
    loading,
    reload,
  } = useApiData<Page<Moderated>>(`admin/properties?${query}`);
  async function decide(id: number, approved: boolean, reason?: string) {
    setBusy(true);
    setError("");
    try {
      await api(`admin/properties/${id}/${approved ? "approve" : "reject"}`, {
        method: "POST",
        ...(approved ? {} : { body: JSON.stringify({ reason }) }),
      });
      setReject(null);
      reload();
    } catch (cause) {
      setError(
        cause instanceof Error ? cause.message : "Chưa xử lý được duyệt.",
      );
    } finally {
      setBusy(false);
    }
  }
  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">CHẤT LƯỢNG NỘI DUNG</span>
        <h1>Kiểm duyệt chỗ nghỉ</h1>
        <p>Chỉ cơ sở đủ điều kiện mới được hiển thị cho khách.</p>
      </div>
      <div className="table-toolbar">
        <PartnerSelect
          value={partnerId}
          onChange={(value) => {
            setPartnerId(value);
            setPage(0);
          }}
        />
        <label>
          Trạng thái
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
          >
            <option value="">Tất cả</option>
            {["PENDING", "ACTIVE", "REJECTED", "INACTIVE"].map((s) => (
              <option key={s} value={s}>
                {statusNames[s] || s}
              </option>
            ))}
          </select>
        </label>
        <button className="outline-button" onClick={reload}>
          Làm mới
        </button>
      </div>
      {(error || loadError) && (
        <ErrorBox message={error || loadError} retry={reload} />
      )}{" "}
      {loading && <p>Đang tải hồ sơ…</p>}
      {data?.content.length === 0 && (
        <Empty>Không có chỗ nghỉ ở trạng thái này.</Empty>
      )}
      <div className="management-grid">
        {data?.content.map(({ property: p, moderationNote }) => (
          <section className="surface-card" key={p.id}>
            <div className="card-top">
              <span>
                #{p.id} · Partner #{String(p.partnerId)}
              </span>
              <Status value={String(p.status)} />
            </div>
            <h2>{p.name}</h2>
            <p>
              {String(p.address)}, {String(p.city)}
            </p>
            <p className="description-text">
              {String(p.description || "Chưa có mô tả")}
            </p>
            {moderationNote && (
              <p className="moderation-note">Ghi chú: {moderationNote}</p>
            )}
            {p.status === "PENDING" && (
              <div className="button-row">
                <button
                  className="blue-button"
                  disabled={busy}
                  onClick={() => {
                    if (confirm("Duyệt công khai chỗ nghỉ này?"))
                      void decide(p.id, true);
                  }}
                >
                  Duyệt chỗ nghỉ
                </button>
                <button
                  className="danger-button"
                  disabled={busy}
                  onClick={() => setReject(p.id)}
                >
                  Từ chối
                </button>
              </div>
            )}
            {reject === p.id && (
              <form
                {...rejection.formProps}
                className="app-form"
                onSubmit={(e) => {
                  e.preventDefault();
                  if (busy || !rejection.validate(e.currentTarget)) return;
                  void decide(
                    p.id,
                    false,
                    String(new FormData(e.currentTarget).get("reason")),
                  );
                }}
              >
                <label>
                  Lý do từ chối
                  <textarea {...rejection.field("reason")} maxLength={1000} required />
                  {rejection.error("reason")}
                </label>
                <div className="button-row">
                  <button className="danger-button" disabled={busy}>
                    Xác nhận từ chối
                  </button>
                  <button
                    type="button"
                    className="outline-button"
                    onClick={() => setReject(null)}
                  >
                    Đóng
                  </button>
                </div>
              </form>
            )}
          </section>
        ))}
      </div>
      {data && (
        <Pager page={page} total={data.meta.totalPages} onChange={setPage} />
      )}
    </>
  );
}
