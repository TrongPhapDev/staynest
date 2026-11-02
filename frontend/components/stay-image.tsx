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
  const illustrative = ai || fallback;
  return (
    <span className="stay-image">
      <img
        src={
          fallback ? `/images/ai/${room ? "room" : "courtyard"}.webp` : src
        }
        alt={
          illustrative
            ? "Không gian minh họa bằng AI, không phải ảnh thực tế chỗ nghỉ"
            : name
        }
        loading="lazy"
        decoding="async"
        onError={fallback ? undefined : () => setFailedSrc(src)}
      />
      {illustrative && <span className="ai-image-label">Ảnh minh họa AI</span>}
    </span>
  );
}
