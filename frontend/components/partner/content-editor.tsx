"use client";
import { useEffect, useRef, useState } from "react";
import { useApiClient } from "../shared/auth-provider";
import type {
  Experience,
  Facility,
  Photo,
  RoomContent,
} from "../../types/shared/experience";

export function ContentEditor({ propertyId }: { propertyId: string }) {
  const { api, mediaPreview } = useApiClient();
  const [data, setData] = useState<Experience | null>(null),
    [facilities, setFacilities] = useState<Facility[]>([]),
    [target, setTarget] = useState("property"),
    [revision, setRevision] = useState(0),
    [error, setError] = useState(""),
    [notice, setNotice] = useState("");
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
      .catch((e) => {
        if (live) setError(e.message);
      });
    return () => {
      live = false;
    };
  }, [propertyId, revision]);
  const room = data?.rooms.find((r) => String(r.id) === target);
  return (
    <section className="content-manager" id="noi-dung-co-so">
      <h2>Ảnh, tiện nghi &amp; thông tin phòng</h2>
      <p>
        Ảnh đầu tiên là ảnh đại diện. Kéo xuống từng ảnh để đổi thứ tự hoặc gỡ
        khỏi thư viện. <a href="#loai-phong">Về danh sách loại phòng</a>.
      </p>
      {error && <p role="alert">{error} <button type="button" className="text-link" onClick={() => setRevision(value => value + 1)}>Thử lại</button></p>}
      {notice && <p role="status">{notice}</p>}
      {data ? (
        <>
          <label>
            Nội dung cần chỉnh
            <select value={target} onChange={(e) => setTarget(e.target.value)}>
              <option value="property">Thông tin chỗ nghỉ</option>
              {data.rooms.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.name}
                </option>
              ))}
            </select>
          </label>
          <Editor
            key={`${target}-${revision}`}
            propertyId={propertyId}
            room={room}
            photos={room?.photos || data.photos}
            amenities={room?.amenities || data.amenities}
            facilities={facilities}
            saved={() => {
              setNotice("Đã lưu nội dung.");
              setRevision((v) => v + 1);
            }}
          />
        </>
      ) : (
        !error && <p role="status">Đang tải nội dung…</p>
      )}
    </section>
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
  useEffect(() => {
    let live = true;
    for (const p of initialPhotos)
      mediaPreview(p.id)
        .then((blob) => {
          if (!live) return;
          const url = URL.createObjectURL(blob);
          previews.current.push(url);
          setPhotos((v) => v.map((x) => (x.id === p.id ? { ...x, url } : x)));
        })
        .catch(() => {});
    return () => {
      live = false;
    };
  }, [initialPhotos]);
  useEffect(
    () => () => previews.current.forEach((url) => URL.revokeObjectURL(url)),
    [],
  );
  const [photos, setPhotos] = useState(initialPhotos),
    [selected, setSelected] = useState(amenities.map((a) => a.code)),
    [busy, setBusy] = useState(false),
    [uploading, setUploading] = useState(false),
    [message, setMessage] = useState("");
  const [area, setArea] = useState(String(room?.areaSqm || "")),
    [bed, setBed] = useState(room?.bedType || ""),
    [count, setCount] = useState(String(room?.bedCount || "")),
    [view, setView] = useState(room?.viewDescription || "");
  async function upload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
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
      setMessage("Đã tải ảnh. Bấm Lưu nội dung để đưa vào thư viện.");
    } catch (e) {
      setMessage((e as Error).message);
    } finally {
      setUploading(false);
      e.target.value = "";
    }
  }
  async function save(e: React.FormEvent) {
    e.preventDefault();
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
        },
      );
      setMessage("Đã lưu nội dung.");
      saved();
    } catch (e) {
      setMessage((e as Error).message);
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
  return (
    <form onSubmit={save} className="catalog-editor">
      <div className="editor-photos">
        {photos.map((p, i) => (
          <div key={p.id}>
            <span className="editor-image">
              <img
                src={p.url}
                alt={p.caption}
                onError={(e) => {
                  e.currentTarget.style.visibility = "hidden";
                }}
              />
            </span>
            <label>
              Mô tả ảnh {i + 1}
              <input
                required
                maxLength={200}
                value={p.caption}
                onChange={(e) =>
                  setPhotos((v) =>
                    v.map((x) =>
                      x.id === p.id ? { ...x, caption: e.target.value } : x,
                    ),
                  )
                }
              />
            </label>
            <div className="editor-photo-actions">
              <button
                type="button"
                disabled={i === 0 || busy}
                aria-label={`Đưa ảnh ${i + 1} lên trước`}
                onClick={() => move(i, -1)}
              >
                ←
              </button>
              <button
                type="button"
                disabled={i + 1 === photos.length || busy}
                aria-label={`Đưa ảnh ${i + 1} ra sau`}
                onClick={() => move(i, 1)}
              >
                →
              </button>
              <button
                type="button"
                disabled={busy}
                onClick={() => setPhotos((v) => v.filter((x) => x.id !== p.id))}
              >
                Gỡ ảnh
              </button>
            </div>
          </div>
        ))}
      </div>
      <label className="image-upload">
        {uploading
          ? "Đang tải ảnh…"
          : "Thêm ảnh (JPEG, PNG, WebP · tối đa 2 MB)"}
        <input
          type="file"
          accept="image/jpeg,image/png,image/webp"
          onChange={upload}
          disabled={uploading || busy || photos.length >= 20}
        />
      </label>
      <fieldset>
        <legend>Tiện nghi</legend>
        <div className="editor-amenities">
          {facilities.map((a) => (
            <label key={a.code}>
              <input
                type="checkbox"
                checked={selected.includes(a.code)}
                onChange={(e) =>
                  setSelected((v) =>
                    e.target.checked
                      ? [...v, a.code]
                      : v.filter((x) => x !== a.code),
                  )
                }
              />
              {a.label}
            </label>
          ))}
        </div>
      </fieldset>
      {room && (
        <div className="editor-room-fields">
          <label>
            Diện tích (m²)
            <input
              type="number"
              min="1"
              max="9999"
              step="0.1"
              value={area}
              onChange={(e) => setArea(e.target.value)}
            />
          </label>
          <label>
            Loại giường
            <input
              maxLength={50}
              value={bed}
              onChange={(e) => setBed(e.target.value)}
            />
          </label>
          <label>
            Số giường
            <input
              type="number"
              min="1"
              max="20"
              value={count}
              onChange={(e) => setCount(e.target.value)}
            />
          </label>
          <label>
            Hướng nhìn
            <input
              maxLength={100}
              value={view}
              onChange={(e) => setView(e.target.value)}
            />
          </label>
        </div>
      )}
      <button className="blue-button" disabled={busy || uploading}>
        {busy ? "Đang lưu…" : "Lưu nội dung"}
      </button>
      {message && <p role="status">{message}</p>}
    </form>
  );
}
