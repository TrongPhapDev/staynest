"use client";
import { useEffect, useState } from "react";
import Link from "next/link";
import { useApiClient } from "./auth-provider";
import { type Page, money } from "../../types/shared/booking";
import { useAuth } from "./auth-provider";
import { Icon } from "./icon";
import { ErrorBox, Empty, Pager, Status, useApiData } from "./app-ui";
import {
  ResourceForm,
  propertyFields,
  roomFields,
  statusField,
  type Field,
  type Row,
} from "./resource-form";

export function PartnerCatalog() {
  const { api } = useApiClient();
  const { user } = useAuth();
  const propertyBase = `${user?.role === "ADMIN" ? "admin" : "partner"}/properties`;
  const [page, setPage] = useState(0),
    [edit, setEdit] = useState<Row | null | undefined>(undefined),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false);
  const {
    data,
    loading,
    error: loadError,
    reload,
  } = useApiData<Page<Row>>(`${propertyBase}/mine?page=${page}&size=10`);
  async function action(id: number, kind: "submit" | "deactivate" | "delete") {
    if (
      !window.confirm(
        kind === "delete"
          ? "Xóa bản nháp chưa được sử dụng? Thao tác này không thể hoàn tác."
          : kind === "submit"
            ? "Gửi cơ sở này lên quản trị viên để duyệt?"
            : "Ngừng hiển thị cơ sở này trên trang khách?",
      )
    )
      return;
    setBusy(true);
    setError("");
    try {
      await api(`${propertyBase}/${id}${kind === "delete" ? "" : `/${kind}`}`, {
        method: kind === "delete" ? "DELETE" : "POST",
      });
      reload();
    } catch (cause) {
      setError(
        cause instanceof Error ? cause.message : "Chưa cập nhật được cơ sở.",
      );
    } finally {
      setBusy(false);
    }
  }
  const fields: Field[] =
    edit === null && user?.role === "ADMIN"
      ? [
          {
            name: "partnerId",
            label: "Mã hồ sơ Partner sở hữu",
            type: "number",
            required: true,
            min: 1,
          },
          ...propertyFields,
        ]
      : propertyFields;
  return (
    <>
      <div className="page-heading partner-catalog-heading">
        <div><span className="eyebrow">QUẢN LÝ DANH MỤC</span>
          <h1>Chỗ nghỉ của bạn</h1>
          <p>Hoàn thiện hồ sơ, loại phòng và nội dung trước khi gửi quản trị viên duyệt.</p></div>
        <button className="blue-button" onClick={() => setEdit(null)}>
          + Thêm chỗ nghỉ
        </button>
      </div>
      {data && <div className="partner-catalog-summary"><span className="partner-summary-icon"><Icon name="building" size={19} /></span><div><strong>{data.meta.totalElements}</strong><span>chỗ nghỉ trong hồ sơ của bạn</span></div><small>Trạng thái duyệt và quyền hiển thị được cập nhật từ máy chủ.</small></div>}
      {(loadError || error) && (
        <ErrorBox message={loadError || error} retry={reload} />
      )}{" "}
      {edit !== undefined && (
        <ResourceForm
          key={edit?.id || "new"}
          title={edit ? "Chỉnh sửa chỗ nghỉ" : "Tạo chỗ nghỉ mới"}
          fields={fields}
          initial={edit || {}}
          onCancel={() => setEdit(undefined)}
          submit={async (body) => {
            await api(edit ? `${propertyBase}/${edit.id}` : propertyBase, {
              method: edit ? "PATCH" : "POST",
              body: JSON.stringify(body),
            });
            setEdit(undefined);
            reload();
          }}
        />
      )}
      {loading && <p>Đang tải cơ sở…</p>}
      {data?.content.length === 0 && (
        <Empty>Chưa có chỗ nghỉ. Thêm cơ sở đầu tiên để bắt đầu.</Empty>
      )}
      <div className="management-grid">
        {data?.content.map((row) => (
          <article className="surface-card partner-property-card" key={row.id}>
            <div className="card-top">
              <span className="eyebrow">CƠ SỞ #{row.id}</span>
              <Status value={String(row.status)} />
            </div>
            <h2>{row.name}</h2>
            <p>
              {String(row.address)}, {String(row.city)}
            </p>
            <div className="button-row">
              <Link
                href={`${user?.role === "ADMIN" ? "/admin/catalog" : "/partner/properties"}/${row.id}`}
                className="blue-button"
              >
                Quản lý chỗ nghỉ
              </Link>
              {user?.role === "PARTNER" && <Link className="outline-button" href={`/partner/inventory?propertyId=${row.id}`}>Lịch giá và tồn phòng</Link>}
              <button className="outline-button" onClick={() => setEdit(row)}>
                Chỉnh sửa
              </button>
              {["REJECTED", "INACTIVE"].includes(String(row.status)) && (
                <button
                  className="outline-button"
                  disabled={busy}
                  onClick={() => void action(row.id, "submit")}
                >
                  Gửi duyệt
                </button>
              )}
              {row.status === "ACTIVE" && (
                <button
                  className="outline-button"
                  disabled={busy}
                  onClick={() => void action(row.id, "deactivate")}
                >
                  Ngừng hiển thị
                </button>
              )}
              {row.status !== "ACTIVE" && (
                <button
                  className="danger-button"
                  disabled={busy}
                  onClick={() => void action(row.id, "delete")}
                >
                  Xóa bản nháp
                </button>
              )}
            </div>
          </article>
        ))}
      </div>
      {data && (
        <Pager page={page} total={data.meta.totalPages} onChange={setPage} />
      )}
    </>
  );
}

export function PropertyRooms({ id }: { id: string }) {
  const { api } = useApiClient();
  const { user } = useAuth();
  const property = useApiData<Row>(`${user?.role === "ADMIN" ? "admin" : "partner"}/properties/mine/${id}`);
  const [page, setPage] = useState(0),
    [edit, setEdit] = useState<Row | null | undefined>(undefined),
    [error, setError] = useState(""),
    [selected, setSelected] = useState<Row | null>(null),
    [deleting, setDeleting] = useState(false);
  const rooms = useApiData<Page<Row>>(
    `room-types/mine?propertyId=${id}&page=${page}&size=10`,
  );
  return (
    <>
      <Link href={user?.role === "ADMIN" ? "/admin/catalog" : "/partner/properties"} className="back-link">
        ← Các chỗ nghỉ
      </Link>
      <div className="page-heading" id="loai-phong">
        <span className="eyebrow">CƠ SỞ #{id}</span>
        <h1>{property.data?.name || "Quản lý loại phòng"}</h1>
        <p>Tạo và chỉnh sửa phòng, sau đó thiết lập gói giá và lịch tồn kho.</p>
        <div className="button-row">
          <button className="blue-button" onClick={() => setEdit(null)}>+ Thêm loại phòng</button>
          {user?.role === "PARTNER" && <>
            <a className="outline-button" href="#noi-dung-co-so">Ảnh và tiện nghi</a>
            <Link className="outline-button" href={`/partner/inventory?propertyId=${id}`}>Mở lịch giá</Link>
          </>}
        </div>
      </div>
      {(rooms.error || property.error || error) && (
        <ErrorBox
          message={rooms.error || property.error || error}
          retry={rooms.reload}
        />
      )}
      {edit !== undefined && (
        <ResourceForm
          key={edit?.id || "new"}
          title={edit ? "Chỉnh sửa loại phòng" : "Loại phòng mới"}
          fields={roomFields}
          initial={
            edit || {
              maxAdults: 2,
              maxChildren: 0,
              basePrice: 0,
              status: "ACTIVE",
            }
          }
          onCancel={() => setEdit(undefined)}
          submit={async (body) => {
            await api(edit ? `room-types/${edit.id}` : "room-types", {
              method: edit ? "PATCH" : "POST",
              body: JSON.stringify(
                edit ? body : { ...body, propertyId: Number(id) },
              ),
            });
            setEdit(undefined);
            rooms.reload();
          }}
        />
      )}
      {rooms.loading && <p>Đang tải phòng…</p>}
      {rooms.data?.content.length === 0 && (
        <Empty>Cơ sở này chưa có loại phòng.</Empty>
      )}
      <div className="management-grid">
        {rooms.data?.content.map((room) => (
          <article className="surface-card" key={room.id}>
            <div className="card-top">
              <span>LOẠI PHÒNG #{room.id}</span>
              <Status value={String(room.status)} />
            </div>
            <h2>{room.name}</h2>
            <p>
              {String(room.maxAdults)} người lớn · {String(room.maxChildren)}{" "}
              trẻ em / phòng
            </p>
            <strong>{money(Number(room.basePrice))} / đêm cơ bản</strong>
            <div className="button-row">
              <button className="blue-button" onClick={() => setSelected(room)}>
                Gói giá
              </button>
              <button className="outline-button" onClick={() => setEdit(room)}>
                Chỉnh sửa
              </button>
              <Link
                className="outline-button"
                href={`/partner/inventory?propertyId=${id}&roomTypeId=${room.id}`}
              >
                Lịch tồn kho
              </Link>
              {room.status === "INACTIVE" && (
                <button
                  disabled={deleting}
                  className="danger-button"
                  onClick={async () => {
                    if (!confirm("Xóa loại phòng chưa được dùng?")) return;
                    setDeleting(true);
                    try {
                      await api(`room-types/${room.id}`, { method: "DELETE" });
                      rooms.reload();
                    } catch (cause) {
                      setError(
                        cause instanceof Error
                          ? cause.message
                          : "Không xóa được phòng.",
                      );
                    } finally {
                      setDeleting(false);
                    }
                  }}
                >
                  Xóa
                </button>
              )}
            </div>
          </article>
        ))}
      </div>
      {rooms.data && (
        <Pager
          page={page}
          total={rooms.data.meta.totalPages}
          onChange={setPage}
        />
      )}{" "}
      {selected && (
        <RateManager
          key={selected.id}
          room={selected}
          close={() => setSelected(null)}
        />
      )}
    </>
  );
}

function RateManager({ room, close }: { room: Row; close: () => void }) {
  const { api } = useApiClient();
  const [policyPage, setPolicyPage] = useState(0);
  const [policyChoices, setPolicyChoices] = useState<Row[]>([]);
  const [page, setPage] = useState(0),
    [edit, setEdit] = useState<Row | null | undefined>(undefined),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false);
  const rates = useApiData<Page<Row>>(
    `rate-plans/mine?roomTypeId=${room.id}&page=${page}&size=10`,
  );
  const policies = useApiData<Page<Row>>(
    `public/cancellation-policies?size=50&page=${policyPage}`,
  );
  useEffect(() => {
    if (policies.data)
      setPolicyChoices((previous) => {
        const combined = new Map(previous.map((row) => [row.id, row]));
        for (const row of policies.data!.content) combined.set(row.id, row);
        return [...combined.values()];
      });
  }, [policies.data]);
  const options = policyChoices.map((policy) => ({
    value: String(policy.id),
    label: policy.name || `Chính sách #${policy.id}`,
  }));
  if (
    edit?.cancellationPolicyId &&
    !options.some(
      (option) => option.value === String(edit.cancellationPolicyId),
    )
  )
    options.push({
      value: String(edit.cancellationPolicyId),
      label: `Chính sách hiện tại #${edit.cancellationPolicyId}`,
    });
  const fields: Field[] = [
    { name: "name", label: "Tên gói giá", required: true, maxLength: 150 },
    {
      name: "cancellationPolicyId",
      label: "Chính sách hủy",
      type: "select",
      required: true,
      options: [{ value: "", label: "Chọn chính sách" }, ...options],
    },
    {
      name: "isRefundable",
      label: "Cho phép hoàn tiền theo chính sách",
      type: "checkbox",
    },
    {
      name: "priceModifierPercent",
      label: "Điều chỉnh so với giá cơ bản (%)",
      type: "number",
      required: true,
      min: -100,
      max: 100,
      step: "0.01",
    },
    statusField,
  ];
  return (
    <section className="surface-card rate-manager">
      <div className="editor-heading">
        <div>
          <span className="eyebrow">LOẠI PHÒNG #{room.id}</span>
          <h2>Gói giá · {room.name}</h2>
        </div>
        <button className="text-link" onClick={close}>
          Đóng
        </button>
      </div>
      <button className="blue-button" onClick={() => setEdit(null)}>
        + Thêm gói giá
      </button>
      {policies.data && policyPage + 1 < policies.data.meta.totalPages && (
        <button
          className="outline-button"
          disabled={policies.loading}
          onClick={() => setPolicyPage((value) => value + 1)}
        >
          Tải thêm chính sách hủy
        </button>
      )}
      {(error || rates.error || policies.error) && (
        <ErrorBox
          message={error || rates.error || policies.error}
          retry={rates.reload}
        />
      )}{" "}
      {edit !== undefined && (
        <ResourceForm
          key={edit?.id || "new"}
          title={edit ? "Chỉnh sửa gói" : "Gói giá mới"}
          fields={fields}
          initial={
            edit || {
              isRefundable: true,
              priceModifierPercent: 0,
              status: "ACTIVE",
            }
          }
          onCancel={() => setEdit(undefined)}
          submit={async (body) => {
            const payload = {
              ...body,
              cancellationPolicyId: Number(body.cancellationPolicyId),
              ...(edit ? {} : { roomTypeId: room.id }),
            };
            await api(edit ? `rate-plans/${edit.id}` : "rate-plans", {
              method: edit ? "PATCH" : "POST",
              body: JSON.stringify(payload),
            });
            setEdit(undefined);
            rates.reload();
          }}
        />
      )}
      {rates.loading && <p>Đang tải gói giá…</p>}
      {rates.data?.content.length === 0 && (
        <Empty>Thêm gói giá để khách chọn phòng.</Empty>
      )}
      <div className="table-scroll">
        <table>
          <thead>
            <tr>
              <th>Gói giá</th>
              <th>Điều chỉnh</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {rates.data?.content.map((rate) => (
              <tr key={rate.id}>
                <td>
                  {rate.name}
                  <small> #{rate.id}</small>
                </td>
                <td>{String(rate.priceModifierPercent)}%</td>
                <td>
                  <Status value={String(rate.status)} />
                </td>
                <td>
                  <div className="button-row">
                    <button
                      className="outline-button"
                      onClick={() => setEdit(rate)}
                    >
                      Sửa
                    </button>
                    {rate.status === "INACTIVE" && (
                      <button
                        className="danger-button"
                        disabled={busy}
                        onClick={async () => {
                          if (!confirm("Xóa gói giá chưa dùng?")) return;
                          setBusy(true);
                          try {
                            await api(`rate-plans/${rate.id}`, {
                              method: "DELETE",
                            });
                            rates.reload();
                          } catch (cause) {
                            setError(
                              cause instanceof Error
                                ? cause.message
                                : "Không xóa được gói.",
                            );
                          } finally {
                            setBusy(false);
                          }
                        }}
                      >
                        Xóa
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {rates.data && (
        <Pager
          page={page}
          total={rates.data.meta.totalPages}
          onChange={setPage}
        />
      )}
    </section>
  );
}
