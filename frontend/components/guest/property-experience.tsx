"use client";
import { useRef, useState } from "react";
import { DetailDialog } from "./detail-dialog";
import { StayImage } from "../shared/stay-image";
import { Icon } from "../shared/icon";
import type { Photo, Facility, RoomContent } from "../../types/shared/experience";

export function PhotoGallery({
  photos: source,
  groups = [],
  name,
  compact = false,
}: {
  photos: Photo[];
  groups?: { label: string; photos: Photo[] }[];
  name: string;
  compact?: boolean;
}) {
  const [index, setIndex] = useState(0);
  const [group, setGroup] = useState(0);
  const visibleGroups = groups.filter((g) => g.photos.length > 0);
  const photos =
    group === 0 ? source : visibleGroups[group - 1]?.photos || source;
  const dialog = useRef<HTMLDialogElement>(null);
  const current = photos[index];
  const move = (amount: number) =>
    setIndex((v) => (v + amount + photos.length) % photos.length);
  if (!source.length)
    return (
      <div className="photo-empty">
        <Icon name="home" size={40} />
        <p>Chỗ nghỉ chưa bổ sung ảnh</p>
      </div>
    );
  return (
    <>
      <div className={compact ? "room-gallery" : "property-gallery"}>
        {source.slice(0, compact ? 1 : 5).map((photo, i) => (
          <button
            key={photo.id}
            type="button"
            className="gallery-tile"
            aria-label={`Xem ảnh ${photo.caption}`}
            onClick={() => {
              setGroup(0);
              setIndex(i);
              dialog.current?.showModal();
            }}
          >
            <StayImage
              src={photo.url}
              ai={photo.illustrative}
              name={photo.caption}
            />
            {i === 0 && (
              <span className="gallery-caption">
                {compact
                  ? `${source.length} ảnh · Xem chi tiết`
                  : "Khám phá không gian"}
              </span>
            )}
            {i === Math.min(4, source.length - 1) && !compact && (
              <span className="gallery-all">
                Xem tất cả {source.length} ảnh
              </span>
            )}
          </button>
        ))}
      </div>
      <dialog
        ref={dialog}
        className="photo-dialog"
        aria-label={`Thư viện ảnh ${name}`}
        onKeyDown={(e) => {
          if (e.key === "ArrowRight") move(1);
          if (e.key === "ArrowLeft") move(-1);
        }}
      >
        <header>
          <div>
            <small>STAYNEST · THƯ VIỆN ẢNH</small>
            <h2>{name}</h2>
          </div>
          <button
            type="button"
            aria-label="Đóng thư viện ảnh"
            className="dialog-close"
            onClick={() => dialog.current?.close()}
          >
            ×
          </button>
        </header>
        {visibleGroups.length > 0 && (
          <nav className="gallery-groups" aria-label="Nhóm ảnh">
            <button
              type="button"
              aria-pressed={group === 0}
              onClick={() => {
                setGroup(0);
                setIndex(0);
              }}
            >
              Tất cả ảnh ({source.length})
            </button>
            {visibleGroups.map((g, i) => (
              <button
                type="button"
                key={g.label}
                aria-pressed={group === i + 1}
                onClick={() => {
                  setGroup(i + 1);
                  setIndex(0);
                }}
              >
                {g.label} ({g.photos.length})
              </button>
            ))}
          </nav>
        )}
        <div className="gallery-stage">
          <button
            type="button"
            aria-label="Ảnh trước"
            disabled={photos.length < 2}
            onClick={() => move(-1)}
          >
            ‹
          </button>
          {current && (
            <figure>
              <img src={current.url} alt={current.caption} />
              <figcaption>
                {current.caption} · {index + 1}/{photos.length}
                {current.illustrative ? " · Ảnh minh họa" : ""}
              </figcaption>
            </figure>
          )}
          <button
            type="button"
            aria-label="Ảnh sau"
            disabled={photos.length < 2}
            onClick={() => move(1)}
          >
            ›
          </button>
        </div>
        <div className="gallery-thumbnails">
          {photos.map((p, i) => (
            <button
              type="button"
              key={p.id}
              aria-label={`Chọn ảnh ${i + 1}: ${p.caption}`}
              aria-pressed={i === index}
              onClick={() => setIndex(i)}
            >
              <img src={p.url} alt="" loading="lazy" />
            </button>
          ))}
        </div>
      </dialog>
    </>
  );
}
export function Amenities({
  items,
  preview = false,
}: {
  items: Facility[];
  preview?: boolean;
}) {
  if (!items.length)
    return <p className="muted-note">Chủ cơ sở chưa bổ sung tiện nghi.</p>;
  const groups = [...new Set(items.map((x) => x.category))];
  return (
    <>
      <ul className="facility-grid">
        {(preview ? items.slice(0, 8) : items).map((a) => (
          <li key={a.code}>
            <Icon name="check" size={17} />
            {a.label}
          </li>
        ))}
      </ul>
      {preview && (
        <DetailDialog
          label={`Xem tất cả ${items.length} tiện nghi`}
          title="Tiện nghi tại chỗ nghỉ"
        >
          {groups.map((g) => (
            <section key={g}>
              <h3>{g}</h3>
              <Amenities items={items.filter((x) => x.category === g)} />
            </section>
          ))}
        </DetailDialog>
      )}
    </>
  );
}
export function RoomFacts({ content }: { content?: RoomContent }) {
  if (!content) return null;
  return (
    <>
      <div className="room-specs">
        {content.areaSqm && <span>{content.areaSqm} m²</span>}
        {content.bedCount && (
          <span>
            {content.bedCount}{" "}
            {content.bedType?.toLocaleLowerCase("vi") || "giường"}
          </span>
        )}
        {content.viewDescription && <span>{content.viewDescription}</span>}
      </div>
      <Amenities items={content.amenities} />
    </>
  );
}
