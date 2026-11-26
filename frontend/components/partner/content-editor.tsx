"use client";

import { useInlineValidation } from "../shared/inline-validation";
import { useEffect, useRef, useState } from "react";
import { useApiClient } from "../shared/auth-provider";
import { Icon } from "../shared/icon";
import { Badge, Card, Field, NoticeBanner } from "./ui";
import { catalogLabel } from "../../lib/shared/catalog-label";
import type {
  Experience,
  Facility,
  Photo,
  RoomContent,
} from "../../types/shared/experience";

export function ContentEditor({ propertyId }: { propertyId: string }) {
  const { api } = useApiClient();
  const [data, setData] = useState<Experience | null>(null);
  const [facilities, setFacilities] = useState<Facility[]>([]);
  const [target, setTarget] = useState("property");
  const [revision, setRevision] = useState(0);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  useEffect(() => {
    let live = true;
    setError("");
    Promise.all([
      api<Experience>(`properties/mine/${propertyId}/experience`),
      api<Facility[]>("amenities", {}, false),
    ])
      .then(([a, b]) => {
        if (live) {
          setData(a);
          setFacilities(b);
        }
      })
      .catch((e: unknown) => {
        if (live) setError(e instanceof Error ? e.message : "Chưa tải được nội dung.");
      });
    return () => {
      live = false;
    };
  }, [api, propertyId, revision]);

  const room = data?.rooms.find((r) => String(r.id) === target);

  return (
    <Card className="snp-stack-sm" >
      <div id="noi-dung-co-so" style={{ display: "flex", flexWrap: "wrap", alignItems: "flex-start", justifyContent: "space-between", gap: 12 }}>
        <div>
          <h2 className="snp-card-title" style={{ marginBottom: 4 }}>
            Ảnh, tiện nghi &amp; thông tin phòng
          </h2>
          <p className="snp-card-sub" style={{ margin: 0 }}>
            Ảnh đầu tiên sẽ hiển thị làm ảnh đại diện. Bạn có thể sắp xếp thứ tự, chỉnh mô tả ảnh và chọn các tiện nghi có sẵn.
          </p>
        </div>
        <a href="#loai-phong" className="snp-link" style={{ fontSize: 13 }}>
          Về danh sách loại phòng ↑
        </a>
      </div>

      {error && (
        <NoticeBanner
          tone="error"
          action={
            <button
              type="button"
              className="snp-btn snp-btn-outline snp-btn-sm"
              onClick={() => setRevision((v) => v + 1)}
            >
              Thử lại
            </button>
          }
        >
          {error}
        </NoticeBanner>
      )}

      {notice && (
        <NoticeBanner tone="info">{notice}</NoticeBanner>
      )}

      {data ? (
        <>
          {/* Modern Segmented Tab Switcher */}
          <div className="snp-ce-tabs" role="tablist" aria-label="Chọn đối tượng chỉnh sửa nội dung">
            <button
              type="button"
              role="tab"
              aria-selected={target === "property"}
              onClick={() => { setTarget("property"); setNotice(""); }}
              className={`snp-ce-tab${target === "property" ? " snp-ce-tab--active" : ""}`}
            >
              <Icon name="building" size={15} />
              <span>Thông tin chỗ nghỉ</span>
              <Badge tone={data.photos.length >= 5 ? "g" : "n"}>{data.photos.length}/5 ảnh</Badge>
            </button>
            {data.rooms.map((r) => {
              const active = String(r.id) === target;
              return (
                <button
                  key={r.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => { setTarget(String(r.id)); setNotice(""); }}
                  className={`snp-ce-tab${active ? " snp-ce-tab--active" : ""}`}
                >
                  <Icon name="bed" size={15} />
                  <span>{catalogLabel(r.name)}</span>
                  <Badge tone={r.photos.length >= 2 ? "g" : "n"}>{r.photos.length}/2 ảnh</Badge>
                </button>
              );
            })}
          </div>

          <Editor
            key={`${target}-${revision}`}
            propertyId={propertyId}
            room={room}
            photos={room?.photos || data.photos}
            amenities={room?.amenities || data.amenities}
            facilities={facilities}
            saved={() => {
              setNotice("Đã lưu nội dung thành công.");
              setRevision((v) => v + 1);
            }}
          />
        </>
      ) : (
        !error && <div className="snp-skeleton" style={{ height: 220 }} />
      )}
    </Card>
  );
}

function Editor({
  propertyId,
  room,
  photos: initialPhotos,
  amenities,
  facilities,
  saved,
}: {
  propertyId: string;
  room?: RoomContent;
  photos: Photo[];
  amenities: Facility[];
  facilities: Facility[];
  saved: () => void;
}) {
  const { api, mediaPreview } = useApiClient();
  const previews = useRef<string[]>([]);
  const [photos, setPhotos] = useState(initialPhotos);
  const [selected, setSelected] = useState(amenities.map((a) => a.code));
  const [busy, setBusy] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [dragging, setDragging] = useState(false);
  const [message, setMessage] = useState("");

  useEffect(() => {
    let live = true;
    for (const p of initialPhotos) {
      mediaPreview(p.id)
        .then((blob) => {
          if (!live) return;
          const url = URL.createObjectURL(blob);
          previews.current.push(url);
          setPhotos((v) => v.map((x) => (x.id === p.id ? { ...x, url } : x)));
        })
        .catch(() => {});
    }
    return () => {
      live = false;
    };
  }, [initialPhotos, mediaPreview]);

  useEffect(
    () => () => previews.current.forEach((url) => URL.revokeObjectURL(url)),
    []
  );

  const validation = useInlineValidation({
    ...Object.fromEntries(
      photos.map((photo) => [
        `caption-${photo.id}`,
        { required: "Vui lòng nhập mô tả ảnh." },
      ])
    ),
    area: { invalid: "Nhập diện tích từ 1 đến 9.999 m², tối đa một chữ số thập phân." },
    bedCount: { invalid: "Nhập số nguyên từ 1 đến 20 giường." },
  });

  const [area, setArea] = useState(String(room?.areaSqm || ""));
  const [bed, setBed] = useState(room?.bedType || "");
  const [count, setCount] = useState(String(room?.bedCount || ""));
  const [view, setView] = useState(room?.viewDescription || "");

  async function uploadFile(file: File | undefined) {
    if (!file) return;
    if (photos.length >= 20) {
      setMessage("Tối đa 20 ảnh trong một thư viện.");
      return;
    }
    setUploading(true);
    setMessage("");
    try {
      const form = new FormData();
      form.append("file", file);
      const p = await api<Photo>("media", { method: "POST", body: form });
      const preview = URL.createObjectURL(file);
      previews.current.push(preview);
      setPhotos((v) => [
        ...v,
        {
          ...p,
          url: preview,
          caption: file.name.replace(/\.[^.]+$/, "").slice(0, 200),
        },
      ]);
      setMessage("Đã tải ảnh lên. Nhấn “Lưu nội dung” để hoàn tất cập nhật thư viện.");
    } catch (e: unknown) {
      setMessage(e instanceof Error ? e.message : "Chưa tải được ảnh.");
    } finally {
      setUploading(false);
    }
  }

  async function save(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (busy || uploading || !validation.validate(e.currentTarget)) return;
    setBusy(true);
    setMessage("");
    try {
      await api(
        `properties/${propertyId}${room ? `/rooms/${room.id}` : ""}/experience`,
        {
          method: "PUT",
          body: JSON.stringify({
            photos: photos.map((p) => ({ assetId: p.id, caption: p.caption })),
            amenities: selected,
            areaSqm: area ? Number(area) : null,
            bedType: bed || null,
            bedCount: count ? Number(count) : null,
            viewDescription: view || null,
          }),
        }
      );
      setMessage("Đã lưu nội dung.");
      saved();
    } catch (e: unknown) {
      setMessage(e instanceof Error ? e.message : "Chưa lưu được nội dung.");
    } finally {
      setBusy(false);
    }
  }

  function move(i: number, offset: number) {
    setPhotos((v) => {
      const a = [...v];
      [a[i], a[i + offset]] = [a[i + offset], a[i]];
      return a;
    });
  }

  function toggleAmenity(code: string) {
    setSelected((prev) =>
      prev.includes(code) ? prev.filter((x) => x !== code) : [...prev, code]
    );
  }

  const requiredMin = room ? 2 : 5;

  return (
    <form {...validation.formProps} onSubmit={save} className="snp-stack">
      {/* 1. Photo Gallery & Modern Dropzone */}
      <div>
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginBottom: 10 }}>
          <strong style={{ fontSize: 15, color: "#0f172a" }}>
            Thư viện hình ảnh ({photos.length}/20)
          </strong>
          <Badge tone={photos.length >= requiredMin ? "g" : "a"}>
            {photos.length >= requiredMin
              ? `Đạt chuẩn (${photos.length}/${requiredMin})`
              : `Khuyến nghị tối thiểu ${requiredMin} ảnh`}
          </Badge>
        </div>

        {photos.length > 0 && (
          <div className="snp-ce-photo-grid">
            {photos.map((p, i) => (
              <div key={p.id} className="snp-ce-photo-card">
                <div className="snp-ce-photo-media">
                  <img
                    src={p.url}
                    alt={p.caption}
                    onError={(e) => {
                      e.currentTarget.style.visibility = "hidden";
                    }}
                  />
                  {i === 0 && <span className="snp-ce-cover-tag">Ảnh đại diện</span>}
                </div>
                <div className="snp-ce-photo-body">
                  <Field label={`Mô tả ảnh ${i + 1}`}>
                    <input
                      {...validation.field(`caption-${p.id}`)}
                      className="snp-input"
                      style={{ padding: "6px 10px", fontSize: 12.5 }}
                      required
                      maxLength={200}
                      value={p.caption}
                      onChange={(e) =>
                        setPhotos((v) =>
                          v.map((x) =>
                            x.id === p.id ? { ...x, caption: e.target.value } : x
                          )
                        )
                      }
                    />
                    {validation.error(`caption-${p.id}`)}
                  </Field>
                  <div className="snp-ce-photo-actions">
                    <div style={{ display: "flex", gap: 4 }}>
                      <button
                        type="button"
                        className="snp-btn snp-btn-subtle snp-btn-sm"
                        disabled={i === 0 || busy}
                        aria-label={`Đưa ảnh ${i + 1} lên trước`}
                        onClick={() => move(i, -1)}
                      >
                        ←
                      </button>
                      <button
                        type="button"
                        className="snp-btn snp-btn-subtle snp-btn-sm"
                        disabled={i + 1 === photos.length || busy}
                        aria-label={`Đưa ảnh ${i + 1} ra sau`}
                        onClick={() => move(i, 1)}
                      >
                        →
                      </button>
                    </div>
                    <button
                      type="button"
                      className="snp-btn snp-btn-danger-outline snp-btn-sm"
                      disabled={busy}
                      onClick={() => setPhotos((v) => v.filter((x) => x.id !== p.id))}
                    >
                      Gỡ ảnh
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}

        <label
          className={`snp-ce-dropzone${dragging ? " snp-ce-dropzone--drag" : ""}${uploading || busy || photos.length >= 20 ? " snp-ce-dropzone--disabled" : ""}`}
          onDragOver={(e) => {
            e.preventDefault();
            setDragging(true);
          }}
          onDragLeave={() => setDragging(false)}
          onDrop={(e) => {
            e.preventDefault();
            setDragging(false);
            if (!uploading && !busy && photos.length < 20) {
              void uploadFile(e.dataTransfer.files?.[0]);
            }
          }}
        >
          <span className="snp-ce-dropzone-icon">
            <Icon name="sparkles" size={20} />
          </span>
          <strong style={{ fontSize: 14, color: "#0f172a" }}>
            {uploading ? "Đang tải ảnh lên máy chủ…" : "Kéo thả ảnh vào đây hoặc nhấn để chọn tệp"}
          </strong>
          <span style={{ fontSize: 12.5, color: "#64748b" }}>
            Hỗ trợ JPEG, PNG, WebP · Tối đa 2 MB mỗi ảnh ·{" "}
            {room
              ? "Nên có ảnh phòng ngủ và phòng tắm."
              : "Nên có ảnh mặt tiền, sảnh, phòng và tiện ích."}
          </span>
          <input
            type="file"
            hidden
            accept="image/jpeg,image/png,image/webp"
            onChange={(e) => {
              void uploadFile(e.target.files?.[0]);
              e.target.value = "";
            }}
            disabled={uploading || busy || photos.length >= 20}
          />
        </label>
      </div>

      {/* 2. Interactive Selectable Amenity Cards */}
      <div>
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginBottom: 10 }}>
          <strong style={{ fontSize: 15, color: "#0f172a" }}>Tiện nghi</strong>
          <span style={{ fontSize: 12.5, color: "#64748b" }}>
            Đã chọn <strong>{selected.length}</strong> / {facilities.length}
          </span>
        </div>
        <div className="snp-ce-amenity-grid">
          {facilities.map((a) => {
            const checked = selected.includes(a.code);
            return (
              <label
                key={a.code}
                className={`snp-ce-amenity${checked ? " snp-ce-amenity--checked" : ""}`}
              >
                <input
                  type="checkbox"
                  hidden
                  checked={checked}
                  onChange={() => toggleAmenity(a.code)}
                />
                <span className="snp-ce-check" aria-hidden="true">
                  {checked ? "✓" : ""}
                </span>
                <span>{a.label}</span>
              </label>
            );
          })}
        </div>
      </div>

      {/* 3. Room Specifications (Only when editing a Room Type) */}
      {room && (
        <div>
          <strong style={{ display: "block", fontSize: 15, color: "#0f172a", marginBottom: 10 }}>
            Thông số chi tiết hạng phòng
          </strong>
          <div className="snp-form-grid">
            <Field label="Diện tích (m²)">
              <input
                type="number"
                min="1"
                max="9999"
                step="0.1"
                className="snp-input"
                placeholder="VD: 32"
                {...validation.field("area")}
                value={area}
                onChange={(e) => setArea(e.target.value)}
              />
              {validation.error("area")}
            </Field>
            <Field label="Loại giường">
              <input
                maxLength={50}
                className="snp-input"
                placeholder="VD: 1 giường King"
                value={bed}
                onChange={(e) => setBed(e.target.value)}
              />
            </Field>
            <Field label="Số giường">
              <input
                type="number"
                min="1"
                max="20"
                className="snp-input"
                placeholder="VD: 1"
                {...validation.field("bedCount")}
                value={count}
                onChange={(e) => setCount(e.target.value)}
              />
              {validation.error("bedCount")}
            </Field>
            <Field label="Hướng nhìn">
              <input
                maxLength={100}
                className="snp-input"
                placeholder="VD: Hướng biển / Hướng vườn"
                value={view}
                onChange={(e) => setView(e.target.value)}
              />
            </Field>
          </div>
        </div>
      )}

      {/* 4. Action Footer */}
      <div className="snp-ce-footer">
        <span role="status" style={{ fontSize: 13.5, color: message.includes("lỗi") || message.includes("Chưa") ? "#dc2626" : "#15803d", fontWeight: 500 }}>
          {message}
        </span>
        <button type="submit" className="snp-btn snp-btn-primary" disabled={busy || uploading}>
          {busy ? "Đang lưu…" : "Lưu nội dung"}
        </button>
      </div>
    </form>
  );
}
