"use client";
import { useState } from "react";
import { useApiClient } from "../shared/auth-provider";
import { money } from "../../types/shared/booking";
import type { Page } from "../../types/shared/booking";
import type { Promotion } from "../../types/admin/management";
import { Empty, ErrorBox, Pager, Status, useApiData } from "../shared/app-ui";
import { ResourceForm, type Field } from "../shared/resource-form";
import { dateInVietnam } from "../shared/search-form";

export function AdminPromotions() {
  const { api } = useApiClient();
  const [page, setPage] = useState(0),
    [edit, setEdit] = useState<Promotion | null | undefined>(undefined),
    [deleting, setDeleting] = useState<Promotion | null>(null);
  const [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [message, setMessage] = useState("");
  const list = useApiData<Page<Promotion>>(`promotions?page=${page}&size=10`);
  const fields: Field[] = [
    {
      name: "code",
      label: "Mã giảm giá",
      required: true,
      maxLength: 50,
      readOnly: !!edit,
      hint: "Chữ Latin, số, dấu gạch ngang hoặc gạch dưới. Mã không đổi sau khi tạo.",
    },
    {
      name: "type",
      label: "Loại giảm giá",
      type: "select",
      required: true,
      options: [
        { value: "PERCENT", label: "Theo phần trăm" },
        { value: "FIXED_AMOUNT", label: "Số tiền cố định" },
      ],
    },
    {
      name: "value",
      label: "Giá trị giảm",
      type: "number",
      required: true,
      min: 0.01,
      step: "0.01",
      hint: "Phần trăm: lớn hơn 0 đến 100. Số tiền: VND nguyên đồng.",
    },
    {
      name: "minBookingAmount",
      label: "Giá trị đơn tối thiểu (VND)",
      type: "number",
      min: 0,
    },
    {
      name: "maxDiscountAmount",
      label: "Giảm tối đa (VND, không bắt buộc)",
      type: "number",
      min: 0,
    },
    {
      name: "validFrom",
      label: "Có hiệu lực từ ngày",
      type: "date",
      required: true,
    },
    { name: "validTo", label: "Đến hết ngày", type: "date", required: true },
    {
      name: "usageLimit",
      label: "Giới hạn lượt (để trống nếu không giới hạn)",
      type: "number",
      min: 1,
    },
    {
      name: "status",
      label: "Trạng thái",
      type: "select",
      required: true,
      options: [
        { value: "ACTIVE", label: "Đang hoạt động" },
        { value: "INACTIVE", label: "Ngừng hoạt động" },
      ],
    },
  ];
  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">ƯU ĐÃI CHO CHUYẾN ĐI</span>
        <h1>Mã giảm giá</h1>
        <p>Quản lý thời hạn, điều kiện và lượt sử dụng của mã.</p>
      </div>
      <div className="surface-card table-toolbar">
        <button
          className="blue-button"
          onClick={() => {
            setEdit(null);
            setDeleting(null);
            setError("");
            setMessage("");
          }}
        >
          Tạo mã giảm giá
        </button>
        <button className="outline-button" onClick={list.reload}>
          Làm mới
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
      {edit !== undefined && (
        <ResourceForm
          key={edit?.id || "new"}
          title={edit ? `Chỉnh sửa ${edit.code}` : "Tạo mã giảm giá"}
          fields={fields}
          initial={
            edit || {
              type: "PERCENT",
              status: "ACTIVE",
              minBookingAmount: 0,
              validFrom: dateInVietnam(),
              validTo: dateInVietnam(30),
            }
          }
          onCancel={() => setEdit(undefined)}
          submit={async (body) => {
            body.code = String(body.code).trim().toUpperCase();
            body.minBookingAmount = body.minBookingAmount ?? 0;
            if (!/^[A-Z0-9_-]{1,50}$/.test(String(body.code)))
              throw new Error(
                "Mã chỉ gồm chữ Latin, số, gạch ngang hoặc gạch dưới.",
              );
            if (String(body.validTo) < String(body.validFrom))
              throw new Error("Ngày kết thúc phải từ ngày bắt đầu trở đi.");
            if (body.type === "PERCENT" && Number(body.value) > 100)
              throw new Error("Phần trăm giảm không vượt quá 100.");
            if (
              body.type === "FIXED_AMOUNT" &&
              !Number.isInteger(Number(body.value))
            )
              throw new Error("Số tiền giảm phải là VND nguyên đồng.");
            await api(edit ? `promotions/${edit.id}` : "promotions", {
              method: edit ? "PATCH" : "POST",
              body: JSON.stringify(body),
            });
            setEdit(undefined);
            setMessage("Đã lưu mã giảm giá.");
            list.reload();
          }}
        />
      )}
      {deleting && (
        <section className="surface-card editor-card">
          <h2>Xóa mã {deleting.code}?</h2>
          <p>
            Chỉ xóa mã ngừng hoạt động, chưa được sử dụng và không còn liên kết
            với booking.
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
                  await api(`promotions/${deleting.id}`, { method: "DELETE" });
                  setDeleting(null);
                  setMessage("Đã xóa mã giảm giá.");
                  if (page > 0 && list.data?.content.length === 1)
                    setPage(page - 1);
                  else list.reload();
                } catch (cause) {
                  setError(
                    cause instanceof Error
                      ? cause.message
                      : "Chưa xóa được mã.",
                  );
                } finally {
                  setBusy(false);
                }
              }}
            >
              {busy ? "Đang xóa…" : "Xác nhận xóa"}
            </button>
            <button
              className="outline-button"
              disabled={busy}
              onClick={() => setDeleting(null)}
            >
              Giữ mã
            </button>
          </div>
        </section>
      )}
      {list.loading && <p role="status">Đang tải mã giảm giá…</p>}
      {!list.loading && list.data?.content.length === 0 && (
        <Empty>
          Chưa có mã giảm giá. Tạo mã đầu tiên để khách sử dụng khi đặt phòng.
        </Empty>
      )}
      {!!list.data?.content.length && (
        <div className="surface-card table-scroll">
          <table>
            <thead>
              <tr>
                <th>Mã</th>
                <th>Ưu đãi</th>
                <th>Thời hạn</th>
                <th>Lượt sử dụng</th>
                <th>Trạng thái</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {list.data.content.map((p) => (
                <tr key={p.id}>
                  <td>
                    <strong>{p.code}</strong>
                  </td>
                  <td>
                    {p.type === "PERCENT" ? `${p.value}%` : money(p.value)}
                    <small className="management-subline">
                      Đơn từ {money(p.minBookingAmount)}
                      {p.maxDiscountAmount != null
                        ? ` · Tối đa ${money(p.maxDiscountAmount)}`
                        : ""}
                    </small>
                  </td>
                  <td>
                    {p.validFrom} → {p.validTo}
                  </td>
                  <td>
                    {p.usedCount} / {p.usageLimit ?? "Không giới hạn"}
                  </td>
                  <td>
                    <Status value={p.status} />
                  </td>
                  <td>
                    <div className="button-row">
                      <button
                        className="outline-button"
                        onClick={() => {
                          setEdit(p);
                          setDeleting(null);
                          setError("");
                        }}
                      >
                        Chỉnh sửa
                      </button>
                      <button
                        className="danger-button"
                        disabled={p.status !== "INACTIVE" || p.usedCount > 0}
                        onClick={() => {
                          setDeleting(p);
                          setEdit(undefined);
                          setError("");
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
