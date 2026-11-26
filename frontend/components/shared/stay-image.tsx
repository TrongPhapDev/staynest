"use client";

import { useState } from "react";

export function StayImage({
  src,
  name,
  room = false,
  ai = false,
}: {
  src?: string | null;
  name: string;
  room?: boolean;
  ai?: boolean;
}) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  const fallback = !src || failedSrc === src;
  const illustrative = ai;
  return (
    <span className="stay-image">
      {fallback ? <span className="photo-empty" role="img" aria-label={`Chưa có ảnh ${name}`}>Chưa có ảnh</span> : <img
        src={
          src!
        }
        alt={name || "Chỗ nghỉ StayNest"}
        loading="lazy"
        decoding="async"
        onError={fallback ? undefined : () => setFailedSrc(src)}
      />}
    </span>
  );
}
