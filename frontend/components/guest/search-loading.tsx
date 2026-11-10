"use client";

import { useEffect, useId, useRef } from "react";
import { displayDate } from "../shared/trip-ui";

export function SearchLoading({ city, checkIn, checkOut }: { city?: string; checkIn?: string; checkOut?: string }) {
  const dialog = useRef<HTMLDialogElement>(null);
  const headingId = useId();
  useEffect(() => {
    const element = dialog.current;
    const timer = setTimeout(() => {
      if (element?.isConnected && !element.open) element.showModal();
    }, 350);
    return () => {
      clearTimeout(timer);
      if (element?.open) element.close();
    };
  }, []);
  return (
    <dialog ref={dialog} className="stay-search-loading" aria-labelledby={headingId}>
      <div className="stay-search-loading-art" aria-hidden="true">
        <svg viewBox="0 0 240 150" fill="none">
          <path d="M42 116C9 88 42 25 102 24c78-2 120 63 89 95" fill="#e5eee6" />
          <path d="M29 133c36-39 50 22 89-8s55-19 91-40" stroke="#c17b4d" strokeWidth="2" strokeDasharray="5 7" className="stay-search-trail" />
          <g className="stay-search-home" stroke="#285c50" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round">
            <path d="m78 76 42-35 42 35" />
            <path d="M87 72v43h66V72" fill="#fffdf5" />
            <path d="M109 115V91a11 11 0 0 1 22 0v24" fill="#e0b18a" />
            <path d="M97 83h3m40 0h3" />
          </g>
          <path d="M168 41c4-14 16-17 25-15-1 12-12 19-25 15Z" fill="#7c9c7a" />
          <path d="m167 45 13-12" stroke="#285c50" strokeWidth="2" strokeLinecap="round" />
        </svg>
      </div>
      <span className="stay-search-loading-kicker">STAYNEST · MỘT NƠI DỪNG CHÂN</span>
      <h2 id={headingId}>Chuyến đi của bạn đang thành hình</h2>
      <p>Đang tìm phòng còn trống và mức giá phù hợp{city ? <> tại <strong>{city}</strong></> : " cho kỳ nghỉ của bạn"}.</p>
      {checkIn && checkOut && <div className="stay-search-loading-dates">{displayDate(checkIn)} <span aria-hidden="true">→</span> {displayDate(checkOut)}</div>}
      <div className="stay-search-loading-line" aria-hidden="true"><span /></div>
      <button type="button" onClick={() => dialog.current?.close()}>Tiếp tục chỉnh tìm kiếm</button>
    </dialog>
  );
}
