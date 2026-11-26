"use client";

import { useState } from "react";
import { useApiClient } from "../shared/auth-provider";
import { usePartnerWorkspace, type PartnerProperty } from "./partner-shell";
import { Field, Modal } from "./ui";

export type PartnerRoomType = {
  id: number;
  propertyId: number;
  name: string;
  description: string | null;
  maxAdults: number;
  maxChildren: number;
  basePrice: number;
  status: "ACTIVE" | "INACTIVE" | string;
};

export const PROPERTY_TYPES = [
  { value: "HOTEL", label: "Khách sạn (Hotel)" },
  { value: "RESORT", label: "Khu nghỉ dưỡng (Resort)" },
  { value: "HOMESTAY", label: "Homestay" },
  { value: "VILLA", label: "Biệt thự (Villa)" },
  { value: "APARTMENT", label: "Căn hộ (Apartment)" },
];

export function RoomTypeModal({
  propertyId,
  initial,
  onClose,
  onSaved,
}: {
  propertyId: number;
  initial: PartnerRoomType | null;
  onClose: () => void;
  onSaved: () => void;
}) {
  const { api } = useApiClient();
  const { toast } = usePartnerWorkspace();
  const [name, setName] = useState(initial?.name || "");
  const [description, setDescription] = useState(initial?.description || "");
  const [maxAdults, setMaxAdults] = useState(String(initial?.maxAdults ?? 2));
  const [maxChildren, setMaxChildren] = useState(String(initial?.maxChildren ?? 1));
  const [basePrice, setBasePrice] = useState(String(initial?.basePrice ?? 1000000));
  const [status, setStatus] = useState(initial?.status || "ACTIVE");
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");

  async function submit() {
    if (!name.trim()) {
      setErr("Vui lòng nhập tên hạng phòng.");
      return;
    }
    const price = Math.round(Number(basePrice.replace(/[^\d]/g, "")));
    if (!Number.isFinite(price) || price < 0) {
      setErr("Giá cơ bản chưa hợp lệ.");
      return;
    }
    setBusy(true);
    setErr("");
    try {
      if (initial) {
        await api(`partner/room-types/${initial.id}`, {
          method: "PATCH",
          body: JSON.stringify({
            name: name.trim(),
            description: description.trim() || null,
            maxAdults: Number(maxAdults),
            maxChildren: Number(maxChildren),
            basePrice: price,
            status,
          }),
        });
        toast("Đã cập nhật hạng phòng.");
      } else {
        await api("partner/room-types", {
          method: "POST",
          body: JSON.stringify({
            propertyId,
            name: name.trim(),
            description: description.trim() || null,
            maxAdults: Number(maxAdults),
            maxChildren: Number(maxChildren),
            basePrice: price,
            status,
          }),
        });
        toast("Đã tạo hạng phòng mới.");
      }
      onSaved();
    } catch (cause: unknown) {
      setErr(cause instanceof Error ? cause.message : "Chưa lưu được hạng phòng.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal
      title={initial ? "Chỉnh sửa hạng phòng" : "Add New Room Type"}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="snp-btn snp-btn-subtle" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="button" className="snp-btn snp-btn-primary" onClick={() => void submit()} disabled={busy}>
            {busy ? "Đang lưu…" : initial ? "Save changes" : "Create room type"}
          </button>
        </>
      }
    >
      <div className="snp-form-grid">
        <Field label="Room type name" wide>
          <input
            className="snp-input"
            value={name}
            placeholder="VD: Deluxe Room Garden View"
            onChange={(e) => setName(e.target.value)}
            autoFocus
          />
        </Field>
        <Field label="Max adults">
          <input
            type="number"
            min={1}
            max={20}
            className="snp-input"
            value={maxAdults}
            onChange={(e) => setMaxAdults(e.target.value)}
          />
        </Field>
        <Field label="Max children">
          <input
            type="number"
            min={0}
            max={20}
            className="snp-input"
            value={maxChildren}
            onChange={(e) => setMaxChildren(e.target.value)}
          />
        </Field>
        <Field label="Base rate (VND / night)">
          <input
            inputMode="numeric"
            className="snp-input"
            value={basePrice}
            onChange={(e) => setBasePrice(e.target.value)}
          />
        </Field>
        <Field label="Status">
          <select className="snp-select" value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="ACTIVE">ACTIVE</option>
            <option value="INACTIVE">INACTIVE</option>
          </select>
        </Field>
        <Field label="Description" wide>
          <textarea
            className="snp-textarea"
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />
        </Field>
      </div>
      {err && (
        <p role="alert" style={{ marginTop: 10, fontSize: 13, color: "#dc2626" }}>
          {err}
        </p>
      )}
    </Modal>
  );
}

export function AddPropertyModal({
  onClose,
  onCreated,
}: {
  onClose: () => void;
  onCreated: (p: PartnerProperty) => void;
}) {
  const { api } = useApiClient();
  const { toast } = usePartnerWorkspace();
  const [name, setName] = useState("");
  const [propertyType, setPropertyType] = useState("HOTEL");
  const [starRating, setStarRating] = useState("4");
  const [city, setCity] = useState("Đà Lạt");
  const [address, setAddress] = useState("");
  const [description, setDescription] = useState("");
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");

  async function submit() {
    if (!name.trim() || !city.trim() || !address.trim()) {
      setErr("Vui lòng nhập đầy đủ tên, thành phố và địa chỉ.");
      return;
    }
    setBusy(true);
    setErr("");
    try {
      const created = await api<PartnerProperty>("partner/properties", {
        method: "POST",
        body: JSON.stringify({
          name: name.trim(),
          propertyType,
          starRating: starRating ? Number(starRating) : null,
          city: city.trim(),
          address: address.trim(),
          latitude: null,
          longitude: null,
          description: description.trim() || null,
        }),
      });
      toast("Đã tạo cơ sở lưu trú mới (bản nháp).");
      onCreated(created);
    } catch (cause: unknown) {
      setErr(cause instanceof Error ? cause.message : "Chưa tạo được cơ sở lưu trú.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal
      title="Thêm cơ sở lưu trú mới"
      onClose={onClose}
      footer={
        <>
          <button type="button" className="snp-btn snp-btn-subtle" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="button" className="snp-btn snp-btn-primary" onClick={() => void submit()} disabled={busy}>
            {busy ? "Đang tạo…" : "Tạo chỗ nghỉ"}
          </button>
        </>
      }
    >
      <div className="snp-form-grid">
        <Field label="Property name" wide>
          <input className="snp-input" value={name} onChange={(e) => setName(e.target.value)} autoFocus />
        </Field>
        <Field label="Property type">
          <select className="snp-select" value={propertyType} onChange={(e) => setPropertyType(e.target.value)}>
            {PROPERTY_TYPES.map((t) => (
              <option key={t.value} value={t.value}>{t.label}</option>
            ))}
          </select>
        </Field>
        <Field label="Star rating">
          <select className="snp-select" value={starRating} onChange={(e) => setStarRating(e.target.value)}>
            <option value="">Không phân hạng</option>
            {[1, 2, 3, 4, 5].map((s) => (
              <option key={s} value={s}>{s} sao</option>
            ))}
          </select>
        </Field>
        <Field label="City" wide>
          <input className="snp-input" value={city} onChange={(e) => setCity(e.target.value)} />
        </Field>
        <Field label="Address" wide>
          <input className="snp-input" value={address} onChange={(e) => setAddress(e.target.value)} />
        </Field>
        <Field label="Description" wide>
          <textarea className="snp-textarea" rows={3} value={description} onChange={(e) => setDescription(e.target.value)} />
        </Field>
      </div>
      {err && (
        <p role="alert" style={{ marginTop: 10, fontSize: 13, color: "#dc2626" }}>
          {err}
        </p>
      )}
    </Modal>
  );
}
