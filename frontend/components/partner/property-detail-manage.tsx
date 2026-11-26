"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { useApiClient } from "../shared/auth-provider";
import { Icon } from "../shared/icon";
import { usePartnerWorkspace } from "./partner-shell";
import {
  Badge,
  Card,
  EmptyState,
  Field,
  Modal,
  NoticeBanner,
  PageHeader,
  Toggle,
  formatVnd,
} from "./ui";
import { ContentEditor } from "./content-editor";
import { catalogLabel } from "../../lib/shared/catalog-label";
import type { Page } from "../../types/shared/booking";

type RoomType = {
  id: number;
  propertyId: number;
  name: string;
  description: string | null;
  maxAdults: number;
  maxChildren: number;
  basePrice: number;
  status: string;
};

type CancellationPolicy = {
  id: number;
  name: string;
  freeCancelBeforeHours: number;
  penaltyPercent: number;
};

type RatePlan = {
  id: number;
  roomTypeId: number;
  name: string;
  isRefundable: boolean;
  priceModifierPercent: number;
  referenceNightlyPrice: number;
  status: string;
  cancellationPolicy?: CancellationPolicy;
};

export function PropertyDetailManage({ propertyId }: { propertyId: string }) {
  const { api } = useApiClient();
  const { selectedProperty, toast } = usePartnerWorkspace();

  const [rooms, setRooms] = useState<RoomType[]>([]);
  const [roomsLoading, setRoomsLoading] = useState(true);
  const [roomsError, setRoomsError] = useState("");
  const [activeRoomId, setActiveRoomId] = useState<number | null>(null);

  const [ratePlans, setRatePlans] = useState<RatePlan[]>([]);
  const [plansLoading, setPlansLoading] = useState(false);
  const [policies, setPolicies] = useState<CancellationPolicy[]>([]);

  const [planModal, setPlanModal] = useState<"create" | RatePlan | null>(null);
  const [deletingPlanId, setDeletingPlanId] = useState<number | null>(null);

  const loadRooms = useCallback(() => {
    setRoomsLoading(true);
    setRoomsError("");
    api<Page<RoomType>>(`partner/room-types/mine?propertyId=${encodeURIComponent(propertyId)}&page=0&size=50`)
      .then((res) => {
        const list = res.content || [];
        setRooms(list);
        setActiveRoomId((prev) => (prev && list.some((r) => r.id === prev) ? prev : list[0]?.id ?? null));
      })
      .catch((cause: unknown) =>
        setRoomsError(cause instanceof Error ? cause.message : "Chưa tải được danh sách loại phòng.")
      )
      .finally(() => setRoomsLoading(false));
  }, [api, propertyId]);

  useEffect(() => {
    loadRooms();
  }, [loadRooms]);

  useEffect(() => {
    api<Page<CancellationPolicy>>("public/cancellation-policies?page=0&size=50", {}, false)
      .then((res) => setPolicies(res.content || []))
      .catch(() => {});
  }, [api]);

  const loadPlans = useCallback(() => {
    if (!activeRoomId) {
      setRatePlans([]);
      return;
    }
    setPlansLoading(true);
    api<Page<RatePlan>>(`partner/rate-plans/mine?roomTypeId=${activeRoomId}&page=0&size=50`)
      .then((res) => setRatePlans(res.content || []))
      .catch(() => setRatePlans([]))
      .finally(() => setPlansLoading(false));
  }, [api, activeRoomId]);

  useEffect(() => {
    loadPlans();
  }, [loadPlans]);

  async function deletePlan(planId: number) {
    setDeletingPlanId(planId);
    try {
      await api(`partner/rate-plans/${planId}`, { method: "DELETE" });
      toast("Đã xóa gói giá.");
      loadPlans();
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Không thể xóa gói giá này.");
    } finally {
      setDeletingPlanId(null);
    }
  }

  const activeRoom = rooms.find((r) => r.id === activeRoomId) ?? null;

  return (
    <div className="snp-stack">
      <div className="snp-breadcrumb">
        <Link href={`/partner/properties?propertyId=${encodeURIComponent(propertyId)}`}>Property</Link>
        <span>›</span>
        <span>{selectedProperty ? catalogLabel(selectedProperty.name) : `Cơ sở #${propertyId}`}</span>
        <span>›</span>
        <span>Gói giá, ảnh &amp; tiện nghi</span>
      </div>

      <PageHeader
        title={selectedProperty ? catalogLabel(selectedProperty.name) : `Quản lý cơ sở #${propertyId}`}
        sub="Thiết lập gói giá cho từng hạng phòng, thư viện hình ảnh và tiện nghi hiển thị trên trang khách."
        actions={
          <div style={{ display: "flex", gap: 8 }}>
            <Link
              href={`/partner/properties?propertyId=${encodeURIComponent(propertyId)}`}
              className="snp-btn snp-btn-subtle"
            >
              ← Về Property Setup
            </Link>
            <Link
              href={`/partner/inventory?propertyId=${encodeURIComponent(propertyId)}`}
              className="snp-btn snp-btn-outline"
            >
              Lịch giá &amp; phòng trống
            </Link>
          </div>
        }
      />

      {/* Compact Room & Rate Plans Manager */}
      <Card>
        <div id="loai-phong" style={{ display: "flex", flexWrap: "wrap", alignItems: "center", justifyContent: "space-between", gap: 12, marginBottom: 14 }}>
          <div>
            <h2 className="snp-card-title" style={{ marginBottom: 3 }}>
              Gói giá theo hạng phòng
            </h2>
            <p className="snp-card-sub" style={{ margin: 0 }}>
              Chọn hạng phòng để xem, thêm hoặc chỉnh sửa các gói giá &amp; chính sách hủy.
            </p>
          </div>
          {activeRoom && (
            <button
              type="button"
              className="snp-btn snp-btn-primary snp-btn-sm"
              onClick={() => setPlanModal("create")}
            >
              + Thêm gói giá
            </button>
          )}
        </div>

        {roomsError && <NoticeBanner tone="error">{roomsError}</NoticeBanner>}

        {roomsLoading ? (
          <div className="snp-skeleton" style={{ height: 120 }} />
        ) : rooms.length === 0 ? (
          <EmptyState
            icon="bed"
            title="Chưa có hạng phòng nào"
            description="Hãy tạo hạng phòng tại trang Property Setup trước khi thiết lập gói giá."
            action={
              <Link href={`/partner/properties?propertyId=${encodeURIComponent(propertyId)}`} className="snp-btn snp-btn-primary snp-btn-sm">
                Tạo hạng phòng
              </Link>
            }
          />
        ) : (
          <>
            {/* Room Tabs */}
            <div className="snp-ce-tabs" role="tablist" aria-label="Chọn hạng phòng">
              {rooms.map((r) => {
                const active = r.id === activeRoomId;
                return (
                  <button
                    key={r.id}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    onClick={() => setActiveRoomId(r.id)}
                    className={`snp-ce-tab${active ? " snp-ce-tab--active" : ""}`}
                  >
                    <Icon name="bed" size={15} />
                    <span>{catalogLabel(r.name)}</span>
                    <span style={{ fontSize: 12, color: "#64748b" }}>
                      {formatVnd(r.basePrice)}
                    </span>
                  </button>
                );
              })}
            </div>

            {/* Rate Plans Table or Clean Empty State (Never Both!) */}
            {plansLoading ? (
              <div className="snp-skeleton" style={{ height: 90 }} />
            ) : ratePlans.length === 0 ? (
              <div
                style={{
                  padding: "28px 16px",
                  textAlign: "center",
                  borderRadius: 12,
                  border: "1px dashed #cbd5e1",
                  background: "#f8fafc",
                }}
              >
                <p style={{ margin: "0 0 10px", fontSize: 14, color: "#475569" }}>
                  Hạng phòng <strong>{activeRoom ? catalogLabel(activeRoom.name) : ""}</strong> chưa có gói giá nào.
                </p>
                <button
                  type="button"
                  className="snp-btn snp-btn-primary snp-btn-sm"
                  onClick={() => setPlanModal("create")}
                >
                  + Thêm gói giá đầu tiên
                </button>
              </div>
            ) : (
              <div className="snp-table-wrap" style={{ border: "1px solid #e2e8f0", borderRadius: 12 }}>
                <table className="snp-table">
                  <thead>
                    <tr>
                      <th>Gói giá</th>
                      <th>Điều chỉnh</th>
                      <th>Giá tham khảo / đêm</th>
                      <th>Hoàn tiền</th>
                      <th>Trạng thái</th>
                      <th style={{ textAlign: "right" }}>Thao tác</th>
                    </tr>
                  </thead>
                  <tbody>
                    {ratePlans.map((rp) => (
                      <tr key={rp.id}>
                        <td>
                          <strong>{catalogLabel(rp.name)}</strong>
                          {rp.cancellationPolicy && (
                            <div style={{ fontSize: 12, color: "#64748b" }}>
                              {rp.cancellationPolicy.name}
                            </div>
                          )}
                        </td>
                        <td>
                          {rp.priceModifierPercent >= 0
                            ? `+${rp.priceModifierPercent}%`
                            : `${rp.priceModifierPercent}%`}
                        </td>
                        <td>
                          <strong>
                            {formatVnd(
                              rp.referenceNightlyPrice ??
                                (activeRoom
                                  ? Math.round(
                                      Number(activeRoom.basePrice) *
                                        (1 + Number(rp.priceModifierPercent || 0) / 100)
                                    )
                                  : null)
                            )}
                          </strong>
                        </td>
                        <td>
                          <Badge tone={rp.isRefundable ? "b" : "n"}>
                            {rp.isRefundable ? "Có hoàn tiền" : "Không hoàn tiền"}
                          </Badge>
                        </td>
                        <td>
                          <Badge tone={rp.status === "ACTIVE" ? "g" : "n"}>
                            {rp.status === "ACTIVE" ? "Đang bán" : "Tạm ngưng"}
                          </Badge>
                        </td>
                        <td style={{ textAlign: "right", whiteSpace: "nowrap" }}>
                          <div style={{ display: "inline-flex", gap: 6 }}>
                            <button
                              type="button"
                              className="snp-btn snp-btn-subtle snp-btn-sm"
                              onClick={() => setPlanModal(rp)}
                            >
                              Sửa
                            </button>
                            <button
                              type="button"
                              disabled={deletingPlanId === rp.id}
                              className="snp-btn snp-btn-danger-outline snp-btn-sm"
                              onClick={() => void deletePlan(rp.id)}
                            >
                              {deletingPlanId === rp.id ? "…" : "Xóa"}
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </>
        )}
      </Card>

      {/* Modern Media & Amenities Studio */}
      <ContentEditor propertyId={propertyId} />

      {/* Clean Modal for Adding / Editing Rate Plan */}
      {planModal && activeRoom && (
        <RatePlanModal
          room={activeRoom}
          policies={policies}
          initial={planModal === "create" ? null : planModal}
          onClose={() => setPlanModal(null)}
          onSaved={() => {
            setPlanModal(null);
            loadPlans();
          }}
        />
      )}
    </div>
  );
}

function RatePlanModal({
  room,
  policies,
  initial,
  onClose,
  onSaved,
}: {
  room: RoomType;
  policies: CancellationPolicy[];
  initial: RatePlan | null;
  onClose: () => void;
  onSaved: () => void;
}) {
  const { api } = useApiClient();
  const { toast } = usePartnerWorkspace();

  const [name, setName] = useState(initial?.name || "");
  const [policyId, setPolicyId] = useState(
    String(initial?.cancellationPolicy?.id ?? policies[0]?.id ?? "")
  );
  const [modifier, setModifier] = useState(String(initial?.priceModifierPercent ?? 0));
  const [refundable, setRefundable] = useState(initial?.isRefundable ?? true);
  const [status, setStatus] = useState(initial?.status || "ACTIVE");
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");

  async function submit() {
    if (!name.trim()) {
      setErr("Vui lòng nhập tên gói giá.");
      return;
    }
    if (!policyId) {
      setErr("Vui lòng chọn chính sách hủy.");
      return;
    }
    setBusy(true);
    setErr("");
    try {
      if (initial) {
        await api(`partner/rate-plans/${initial.id}`, {
          method: "PATCH",
          body: JSON.stringify({
            cancellationPolicyId: Number(policyId),
            name: name.trim(),
            isRefundable: refundable,
            priceModifierPercent: Number(modifier || 0),
            status,
          }),
        });
        toast("Đã cập nhật gói giá.");
      } else {
        await api("partner/rate-plans", {
          method: "POST",
          body: JSON.stringify({
            roomTypeId: room.id,
            cancellationPolicyId: Number(policyId),
            name: name.trim(),
            isRefundable: refundable,
            priceModifierPercent: Number(modifier || 0),
            status,
          }),
        });
        toast("Đã tạo gói giá mới.");
      }
      onSaved();
    } catch (cause: unknown) {
      setErr(cause instanceof Error ? cause.message : "Chưa lưu được gói giá.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal
      title={`${initial ? "Chỉnh sửa gói giá" : "Gói giá mới"} · ${catalogLabel(room.name)}`}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="snp-btn snp-btn-subtle" onClick={onClose} disabled={busy}>
            Hủy
          </button>
          <button type="button" className="snp-btn snp-btn-primary" onClick={() => void submit()} disabled={busy}>
            {busy ? "Đang lưu…" : "Lưu gói giá"}
          </button>
        </>
      }
    >
      <div className="snp-form-grid">
        <Field label="Tên gói giá *" wide>
          <input
            className="snp-input"
            placeholder="VD: Gói linh hoạt kèm bữa sáng"
            value={name}
            onChange={(e) => setName(e.target.value)}
            autoFocus
          />
        </Field>
        <Field label="Chính sách hủy *" wide>
          <select className="snp-select" value={policyId} onChange={(e) => setPolicyId(e.target.value)}>
            <option value="">Chọn chính sách</option>
            {policies.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} (Phạt {p.penaltyPercent}%)
              </option>
            ))}
          </select>
        </Field>
        <Field label="Điều chỉnh so với giá cơ bản (%) *">
          <input
            type="number"
            min={-90}
            max={300}
            className="snp-input"
            value={modifier}
            onChange={(e) => setModifier(e.target.value)}
          />
        </Field>
        <Field label="Trạng thái *">
          <select className="snp-select" value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="ACTIVE">Đang hoạt động</option>
            <option value="INACTIVE">Tạm ngưng</option>
          </select>
        </Field>
        <div className="snp-field--wide" style={{ display: "flex", alignItems: "center", justifyContent: "space-between", padding: "10px 12px", borderRadius: 10, background: "#f8fafc", border: "1px solid #e2e8f0" }}>
          <div>
            <strong style={{ fontSize: 13.5, color: "#0f172a" }}>Cho phép hoàn tiền theo chính sách</strong>
            <div style={{ fontSize: 12, color: "#64748b" }}>
              Bật nếu gói này hỗ trợ hoàn tiền khi khách hủy đúng hạn.
            </div>
          </div>
          <Toggle label="Cho phép hoàn tiền" on={refundable} onChange={setRefundable} />
        </div>
      </div>
      {err && (
        <p role="alert" style={{ marginTop: 10, fontSize: 13, color: "#dc2626" }}>
          {err}
        </p>
      )}
    </Modal>
  );
}
