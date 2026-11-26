"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { useApiClient } from "../../../components/shared/auth-provider";
import { Icon } from "../../../components/shared/icon";
import { usePartnerWorkspace } from "../../../components/partner/partner-shell";
import {
  AddPropertyModal,
  PROPERTY_TYPES,
  RoomTypeModal,
  type PartnerRoomType as RoomType,
} from "../../../components/partner/property-modals";
import {
  Badge,
  type BadgeTone,
  Card,
  EmptyState,
  Field,
  LoadingState,
  NoticeBanner,
  PageHeader,
  Toggle,
  formatVnd,
} from "../../../components/partner/ui";
import { catalogDescription, catalogLabel } from "../../../lib/shared/catalog-label";
import type { Page } from "../../../types/shared/booking";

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

const PROP_STATUS_TONE: Record<string, BadgeTone> = {
  ACTIVE: "g",
  PENDING_REVIEW: "a",
  DRAFT: "n",
  INACTIVE: "n",
  REJECTED: "r",
};

export default function PartnerPropertiesPage() {
  const { api } = useApiClient();
  const {
    selectedProperty,
    propertyId,
    propertiesLoading,
    reloadProperties,
    selectProperty,
    toast,
  } = usePartnerWorkspace();

  const [rooms, setRooms] = useState<RoomType[]>([]);
  const [roomsLoading, setRoomsLoading] = useState(false);
  const [roomsError, setRoomsError] = useState("");
  const [togglingId, setTogglingId] = useState<number | null>(null);

  // Rate plans & policies for right card
  const [policies, setPolicies] = useState<CancellationPolicy[]>([]);
  const [policyRoomId, setPolicyRoomId] = useState<number | null>(null);
  const [ratePlans, setRatePlans] = useState<RatePlan[]>([]);
  const [newPlanName, setNewPlanName] = useState("");
  const [newPlanPolicyId, setNewPlanPolicyId] = useState("");
  const [newPlanModifier, setNewPlanModifier] = useState("0");
  const [newPlanRefundable, setNewPlanRefundable] = useState(true);
  const [savingPlan, setSavingPlan] = useState(false);

  // Property details form state
  const [propForm, setPropForm] = useState({
    name: "",
    propertyType: "HOTEL",
    starRating: "",
    city: "",
    address: "",
    latitude: "",
    longitude: "",
    description: "",
  });
  const [savingProp, setSavingProp] = useState(false);
  const [lifecycleBusy, setLifecycleBusy] = useState(false);

  // Modals
  const [roomModal, setRoomModal] = useState<"create" | RoomType | null>(null);
  const [addPropOpen, setAddPropOpen] = useState(false);

  // Sync property details form when selectedProperty changes
  useEffect(() => {
    if (!selectedProperty) return;
    setPropForm({
      name: selectedProperty.name || "",
      propertyType: selectedProperty.propertyType || "HOTEL",
      starRating: selectedProperty.starRating != null ? String(selectedProperty.starRating) : "",
      city: selectedProperty.city || "",
      address: selectedProperty.address || "",
      latitude: selectedProperty.latitude != null ? String(selectedProperty.latitude) : "",
      longitude: selectedProperty.longitude != null ? String(selectedProperty.longitude) : "",
      description: selectedProperty.description || "",
    });
  }, [selectedProperty]);

  // Load room types
  const loadRooms = useCallback(() => {
    if (!propertyId) return;
    setRoomsLoading(true);
    setRoomsError("");
    api<Page<RoomType>>(`partner/room-types/mine?propertyId=${encodeURIComponent(propertyId)}&page=0&size=50`)
      .then((res) => {
        const list = res.content || [];
        setRooms(list);
        setPolicyRoomId((prev) => (prev && list.some((r) => r.id === prev) ? prev : list[0]?.id ?? null));
      })
      .catch((cause: unknown) =>
        setRoomsError(cause instanceof Error ? cause.message : "Chưa tải được danh sách hạng phòng.")
      )
      .finally(() => setRoomsLoading(false));
  }, [api, propertyId]);

  useEffect(() => {
    loadRooms();
  }, [loadRooms]);

  // Load cancellation policies once
  useEffect(() => {
    api<Page<CancellationPolicy>>("public/cancellation-policies?page=0&size=50", {}, false)
      .then((res) => {
        const list = res.content || [];
        setPolicies(list);
        if (list[0]) setNewPlanPolicyId(String(list[0].id));
      })
      .catch(() => {});
  }, [api]);

  // Load rate plans for selected room in Policies card
  const loadRatePlans = useCallback(() => {
    if (!policyRoomId) {
      setRatePlans([]);
      return;
    }
    api<Page<RatePlan>>(`partner/rate-plans/mine?roomTypeId=${policyRoomId}&page=0&size=20`)
      .then((res) => setRatePlans(res.content || []))
      .catch(() => setRatePlans([]));
  }, [api, policyRoomId]);

  useEffect(() => {
    loadRatePlans();
  }, [loadRatePlans]);

  async function toggleRoomSale(room: RoomType, open: boolean) {
    setTogglingId(room.id);
    try {
      await api(`partner/room-types/${room.id}`, {
        method: "PATCH",
        body: JSON.stringify({
          name: room.name,
          description: room.description || "",
          maxAdults: room.maxAdults,
          maxChildren: room.maxChildren,
          basePrice: Math.round(Number(room.basePrice)),
          status: open ? "ACTIVE" : "INACTIVE",
        }),
      });
      toast(open ? `Đã mở bán ${catalogLabel(room.name)}` : `Đã tạm ngưng ${catalogLabel(room.name)}`);
      loadRooms();
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Không cập nhật được trạng thái phòng.");
    } finally {
      setTogglingId(null);
    }
  }

  async function savePropertyDetails(e: React.FormEvent) {
    e.preventDefault();
    if (!selectedProperty) return;
    if (!propForm.name.trim() || !propForm.city.trim() || !propForm.address.trim()) {
      toast("Vui lòng điền đầy đủ tên cơ sở, thành phố và địa chỉ.");
      return;
    }
    const hasLat = propForm.latitude.trim() !== "";
    const hasLng = propForm.longitude.trim() !== "";
    if (hasLat !== hasLng) {
      toast("Cần nhập cả vĩ độ và kinh độ hoặc để trống cả hai.");
      return;
    }
    setSavingProp(true);
    try {
      await api(`partner/properties/${selectedProperty.id}`, {
        method: "PATCH",
        body: JSON.stringify({
          name: propForm.name.trim(),
          propertyType: propForm.propertyType,
          starRating: propForm.starRating ? Number(propForm.starRating) : null,
          city: propForm.city.trim(),
          address: propForm.address.trim(),
          latitude: hasLat ? Number(propForm.latitude) : null,
          longitude: hasLng ? Number(propForm.longitude) : null,
          description: propForm.description.trim() || null,
        }),
      });
      toast("Đã lưu thông tin cơ sở lưu trú.");
      reloadProperties();
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Chưa lưu được thông tin cơ sở.");
    } finally {
      setSavingProp(false);
    }
  }

  async function handleLifecycle(action: "submit" | "deactivate") {
    if (!selectedProperty) return;
    setLifecycleBusy(true);
    try {
      await api(`partner/properties/${selectedProperty.id}/${action}`, { method: "POST" });
      toast(action === "submit" ? "Đã gửi duyệt cơ sở lưu trú." : "Đã ngừng hiển thị cơ sở.");
      reloadProperties();
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Chưa thực hiện được thao tác.");
    } finally {
      setLifecycleBusy(false);
    }
  }

  async function handleAddRatePlan(e: React.FormEvent) {
    e.preventDefault();
    if (!policyRoomId || !newPlanName.trim() || !newPlanPolicyId) {
      toast("Vui lòng nhập tên gói giá và chọn chính sách hủy.");
      return;
    }
    setSavingPlan(true);
    try {
      await api("partner/rate-plans", {
        method: "POST",
        body: JSON.stringify({
          roomTypeId: policyRoomId,
          cancellationPolicyId: Number(newPlanPolicyId),
          name: newPlanName.trim(),
          isRefundable: newPlanRefundable,
          priceModifierPercent: Number(newPlanModifier || 0),
          status: "ACTIVE",
        }),
      });
      setNewPlanName("");
      setNewPlanModifier("0");
      toast("Đã thêm gói giá mới.");
      loadRatePlans();
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Chưa tạo được gói giá.");
    } finally {
      setSavingPlan(false);
    }
  }

  if (propertiesLoading) return <LoadingState message="Đang tải thông tin chỗ nghỉ…" />;

  if (!selectedProperty) {
    return (
      <>
        <EmptyState
          icon="building"
          title="Chưa có cơ sở lưu trú nào"
          description="Tạo hồ sơ chỗ nghỉ đầu tiên để bắt đầu quản lý hạng phòng, gói giá và nhận đặt phòng."
          action={
            <button type="button" className="snp-btn snp-btn-primary" onClick={() => setAddPropOpen(true)}>
              + Thêm chỗ nghỉ mới
            </button>
          }
        />
        {addPropOpen && (
          <AddPropertyModal
            onClose={() => setAddPropOpen(false)}
            onCreated={(p) => {
              setAddPropOpen(false);
              reloadProperties();
              selectProperty(String(p.id));
            }}
          />
        )}
      </>
    );
  }

  return (
    <div className="snp-stack">
      <PageHeader
        title={`Property & Room Setup (${rooms.length} hạng phòng)`}
        sub={
          <span style={{ display: "inline-flex", flexWrap: "wrap", alignItems: "center", gap: 8 }}>
            <span>{catalogLabel(selectedProperty.name)}</span>
            <Badge tone={PROP_STATUS_TONE[selectedProperty.status] || "n"}>
              {selectedProperty.status}
            </Badge>
          </span>
        }
        actions={
          <div style={{ display: "flex", flexWrap: "wrap", gap: 8 }}>
            <Link
              href={`/partner/properties/${selectedProperty.id}`}
              className="snp-btn snp-btn-outline"
            >
              Ảnh &amp; tiện nghi
            </Link>
            <button
              type="button"
              className="snp-btn snp-btn-subtle"
              onClick={() => setAddPropOpen(true)}
            >
              + Thêm cơ sở
            </button>
            <button
              type="button"
              className="snp-btn snp-btn-primary"
              onClick={() => setRoomModal("create")}
            >
              + Add New Room Type
            </button>
          </div>
        }
      />

      {roomsError && <NoticeBanner tone="error">{roomsError}</NoticeBanner>}

      {/* 2-Column Room Type Cards (Matches Artifact Property Page) */}
      {roomsLoading ? (
        <div className="snp-grid-2">
          <div className="snp-skeleton" style={{ height: 150 }} />
          <div className="snp-skeleton" style={{ height: 150 }} />
        </div>
      ) : rooms.length > 0 ? (
        <div className="snp-grid-2">
          {rooms.map((r) => {
            const isActive = r.status === "ACTIVE";
            return (
              <Card key={r.id} flush className="snp-room-card">
                <div className="snp-room-thumb">
                  <Icon name="bed" size={34} />
                </div>
                <div className="snp-room-body">
                  <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 8 }}>
                    <span style={{ fontSize: 12, color: "#64748b" }}>ID: {r.id}</span>
                    <Badge tone={isActive ? "g" : "n"}>{isActive ? "Active" : "Inactive"}</Badge>
                  </div>
                  <h2 style={{ margin: "6px 0 4px", fontSize: 17.5, fontWeight: 700, color: "#0f172a" }}>
                    {catalogLabel(r.name)}
                  </h2>
                  <p style={{ margin: 0, fontSize: 13, color: "#64748b", lineHeight: 1.4 }}>
                    Tối đa {r.maxAdults} người lớn{r.maxChildren > 0 ? `, ${r.maxChildren} trẻ em` : ""}
                    {r.description ? ` • ${catalogDescription(r.description)}` : ""}
                  </p>

                  <div className="snp-room-foot">
                    <div>
                      <p style={{ margin: 0, fontSize: 11.5, color: "#64748b" }}>Giá cơ bản</p>
                      <p style={{ margin: "2px 0 0", fontSize: 15.5, fontWeight: 700, color: "#0f172a" }}>
                        {formatVnd(r.basePrice)} / đêm
                      </p>
                    </div>
                    <div style={{ display: "flex", flexDirection: "column", alignItems: "flex-end", gap: 8 }}>
                      <div style={{ display: "flex", alignItems: "center", gap: 12 }}>
                        <button
                          type="button"
                          className="snp-link"
                          style={{ fontSize: 12.5 }}
                          onClick={() => setRoomModal(r)}
                        >
                          Sửa phòng
                        </button>
                        <Link
                          href={`/partner/inventory?propertyId=${encodeURIComponent(propertyId)}&roomTypeId=${r.id}`}
                          className="snp-link"
                          style={{ fontSize: 13 }}
                        >
                          Chỉnh lịch &amp; giá →
                        </Link>
                      </div>
                      <span style={{ display: "inline-flex", alignItems: "center", gap: 8, fontSize: 12, color: "#64748b" }}>
                        Open for sale
                        <Toggle
                          label={`Mở bán ${r.name}`}
                          on={isActive}
                          disabled={togglingId === r.id}
                          onChange={(next) => void toggleRoomSale(r, next)}
                        />
                      </span>
                    </div>
                  </div>
                </div>
              </Card>
            );
          })}
        </div>
      ) : (
        <EmptyState
          icon="bed"
          title="Chưa có hạng phòng nào"
          description="Nhấn “Add New Room Type” để tạo hạng phòng đầu tiên cho cơ sở này."
          action={
            <button type="button" className="snp-btn snp-btn-primary" onClick={() => setRoomModal("create")}>
              + Add New Room Type
            </button>
          }
        />
      )}

      {/* Bottom 2-Column Grid: Property Details (Left) & Policies / Rate Plans (Right) */}
      <div className="snp-grid-2" style={{ alignItems: "start" }}>
        <Card>
          <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginBottom: 14 }}>
            <h2 className="snp-card-title" style={{ margin: 0 }}>Property details</h2>
            <div style={{ display: "flex", gap: 8 }}>
              {selectedProperty.status === "DRAFT" && (
                <button
                  type="button"
                  disabled={lifecycleBusy}
                  className="snp-btn snp-btn-outline snp-btn-sm"
                  onClick={() => void handleLifecycle("submit")}
                >
                  Gửi duyệt
                </button>
              )}
              {selectedProperty.status === "ACTIVE" && (
                <button
                  type="button"
                  disabled={lifecycleBusy}
                  className="snp-btn snp-btn-danger-outline snp-btn-sm"
                  onClick={() => void handleLifecycle("deactivate")}
                >
                  Ngừng hiển thị
                </button>
              )}
            </div>
          </div>

          <form onSubmit={(e) => void savePropertyDetails(e)}>
            <div className="snp-form-grid">
              <Field label="Property name">
                <input
                  className="snp-input"
                  required
                  maxLength={255}
                  value={propForm.name}
                  onChange={(e) => setPropForm({ ...propForm, name: e.target.value })}
                />
              </Field>
              <Field label="Star rating">
                <select
                  className="snp-select"
                  value={propForm.starRating}
                  onChange={(e) => setPropForm({ ...propForm, starRating: e.target.value })}
                >
                  <option value="">Không phân hạng</option>
                  {[1, 2, 3, 4, 5].map((s) => (
                    <option key={s} value={s}>{s} sao</option>
                  ))}
                </select>
              </Field>
              <Field label="Property type">
                <select
                  className="snp-select"
                  value={propForm.propertyType}
                  onChange={(e) => setPropForm({ ...propForm, propertyType: e.target.value })}
                >
                  {PROPERTY_TYPES.map((t) => (
                    <option key={t.value} value={t.value}>{t.label}</option>
                  ))}
                </select>
              </Field>
              <Field label="City">
                <input
                  className="snp-input"
                  required
                  maxLength={100}
                  value={propForm.city}
                  onChange={(e) => setPropForm({ ...propForm, city: e.target.value })}
                />
              </Field>
              <Field label="Address" wide>
                <input
                  className="snp-input"
                  required
                  maxLength={500}
                  value={propForm.address}
                  onChange={(e) => setPropForm({ ...propForm, address: e.target.value })}
                />
              </Field>
              <Field label="Latitude">
                <input
                  className="snp-input"
                  value={propForm.latitude}
                  placeholder="11.9404"
                  onChange={(e) => setPropForm({ ...propForm, latitude: e.target.value })}
                />
              </Field>
              <Field label="Longitude">
                <input
                  className="snp-input"
                  value={propForm.longitude}
                  placeholder="108.4583"
                  onChange={(e) => setPropForm({ ...propForm, longitude: e.target.value })}
                />
              </Field>
              <Field label="Description" wide>
                <textarea
                  className="snp-textarea"
                  rows={3}
                  value={propForm.description}
                  onChange={(e) => setPropForm({ ...propForm, description: e.target.value })}
                />
              </Field>
            </div>
            <button type="submit" disabled={savingProp} className="snp-btn snp-btn-primary" style={{ marginTop: 16 }}>
              {savingProp ? "Đang lưu…" : "Save changes"}
            </button>
          </form>
        </Card>

        <Card>
          <h2 className="snp-card-title">Policies &amp; Rate Plans</h2>
          {rooms.length > 0 ? (
            <>
              <Field label="Chọn hạng phòng để quản lý gói giá">
                <select
                  className="snp-select"
                  value={policyRoomId ?? ""}
                  onChange={(e) => setPolicyRoomId(Number(e.target.value))}
                >
                  {rooms.map((r) => (
                    <option key={r.id} value={r.id}>
                      {catalogLabel(r.name)}
                    </option>
                  ))}
                </select>
              </Field>

              <div style={{ marginTop: 14, display: "flex", flexDirection: "column", gap: 8 }}>
                {ratePlans.map((rp) => (
                  <div
                    key={rp.id}
                    style={{
                      padding: "10px 12px",
                      borderRadius: 10,
                      border: "1px solid #e2e8f0",
                      background: "#f8fafc",
                      display: "flex",
                      justifyContent: "space-between",
                      alignItems: "center",
                      gap: 10,
                      fontSize: 13,
                    }}
                  >
                    <div>
                      <strong>{catalogLabel(rp.name)}</strong>
                      <div style={{ fontSize: 12, color: "#64748b" }}>
                        {rp.isRefundable ? "Hoàn tiền theo chính sách" : "Không hoàn tiền"} · Điều chỉnh{" "}
                        {rp.priceModifierPercent >= 0 ? `+${rp.priceModifierPercent}%` : `${rp.priceModifierPercent}%`}
                      </div>
                    </div>
                    <strong>
                      {formatVnd(
                        rp.referenceNightlyPrice ??
                          (() => {
                            const rm = rooms.find((x) => x.id === policyRoomId);
                            return rm
                              ? Math.round(
                                  Number(rm.basePrice) *
                                    (1 + Number(rp.priceModifierPercent || 0) / 100)
                                )
                              : null;
                          })()
                      )}
                    </strong>
                  </div>
                ))}
                {!ratePlans.length && (
                  <p style={{ margin: 0, fontSize: 13, color: "#64748b" }}>
                    Hạng phòng này chưa có gói giá nào.
                  </p>
                )}
              </div>

              <hr className="snp-divider" style={{ margin: "16px 0" }} />

              <form onSubmit={(e) => void handleAddRatePlan(e)}>
                <strong style={{ display: "block", fontSize: 14, marginBottom: 10 }}>
                  Thêm gói giá mới
                </strong>
                <div className="snp-form-grid">
                  <Field label="Tên gói giá" wide>
                    <input
                      className="snp-input"
                      placeholder="VD: Gói linh hoạt kèm bữa sáng"
                      value={newPlanName}
                      onChange={(e) => setNewPlanName(e.target.value)}
                      required
                    />
                  </Field>
                  <Field label="Cancellation policy" wide>
                    <select
                      className="snp-select"
                      value={newPlanPolicyId}
                      onChange={(e) => setNewPlanPolicyId(e.target.value)}
                      required
                    >
                      {policies.map((pol) => (
                        <option key={pol.id} value={pol.id}>
                          {pol.name} (Phạt {pol.penaltyPercent}%)
                        </option>
                      ))}
                    </select>
                  </Field>
                  <Field label="Điều chỉnh giá (%)">
                    <input
                      type="number"
                      min={-90}
                      max={300}
                      className="snp-input"
                      value={newPlanModifier}
                      onChange={(e) => setNewPlanModifier(e.target.value)}
                    />
                  </Field>
                  <Field label="Loại hoàn tiền">
                    <select
                      className="snp-select"
                      value={newPlanRefundable ? "yes" : "no"}
                      onChange={(e) => setNewPlanRefundable(e.target.value === "yes")}
                    >
                      <option value="yes">Có hoàn tiền</option>
                      <option value="no">Không hoàn tiền</option>
                    </select>
                  </Field>
                </div>
                <p style={{ margin: "10px 0 12px", fontSize: 12, color: "#64748b" }}>
                  Thay đổi chỉ áp dụng cho booking mới. Booking đã xác nhận giữ chính sách lúc khách đặt.
                </p>
                <button type="submit" disabled={savingPlan} className="snp-btn snp-btn-primary">
                  {savingPlan ? "Đang lưu…" : "Thêm gói giá"}
                </button>
              </form>
            </>
          ) : (
            <p style={{ margin: 0, fontSize: 13.5, color: "#64748b" }}>
              Tạo ít nhất một hạng phòng để thiết lập gói giá và chính sách hủy.
            </p>
          )}
        </Card>
      </div>

      {roomModal && (
        <RoomTypeModal
          propertyId={selectedProperty.id}
          initial={roomModal === "create" ? null : roomModal}
          onClose={() => setRoomModal(null)}
          onSaved={() => {
            setRoomModal(null);
            loadRooms();
          }}
        />
      )}

      {addPropOpen && (
        <AddPropertyModal
          onClose={() => setAddPropOpen(false)}
          onCreated={(p) => {
            setAddPropOpen(false);
            reloadProperties();
            selectProperty(String(p.id));
          }}
        />
      )}
    </div>
  );
}
