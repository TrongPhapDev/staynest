"use client";

export function StaySearchLoadingModal({
  open,
  title = "Xin chờ một lát!",
  message = "Chúng tôi đang tìm các kỳ lưu trú tuyệt vời cho ngày và điểm đến của quý khách.",
}: {
  open: boolean;
  title?: string;
  message?: string;
}) {
  if (!open) return null;

  return (
    <div className="stay-loading-backdrop">
      <div className="stay-loading-modal" role="dialog" aria-modal="true">
        <div className="stay-loading-icon">
          {/* Animated Mascot / Travel Icon */}
          <svg width="72" height="72" viewBox="0 0 72 72" fill="none" xmlns="http://www.w3.org/2000/svg">
            {/* Parachute Canopy */}
            <path
              d="M16 26C16 14.9543 24.9543 6 36 6C47.0457 6 56 14.9543 56 26C50 26 46 22 42 22C38 22 34 26 30 26C26 26 22 22 16 26Z"
              fill="#2468E5"
            />
            <path
              d="M23 25C23 17.8203 28.8203 12 36 12C43.1797 12 49 17.8203 49 25C44.5 25 41.5 22 38.5 22C35.5 22 32.5 25 29.5 25C26.5 25 23.5 22 23 25Z"
              fill="#5692FA"
            />
            {/* Ropes */}
            <line x1="20" y1="26" x2="34" y2="40" stroke="#8CAEEB" strokeWidth="1.5" strokeLinecap="round" />
            <line x1="52" y1="26" x2="38" y2="40" stroke="#8CAEEB" strokeWidth="1.5" strokeLinecap="round" />
            <line x1="36" y1="26" x2="36" y2="40" stroke="#8CAEEB" strokeWidth="1.5" strokeLinecap="round" />
            {/* Character Body (Bee / Mascot) */}
            <ellipse cx="36" cy="45" rx="10" ry="8" fill="#FFB703" />
            {/* Mascot stripes */}
            <path d="M33 37.5C34 37.2 35 37 36 37C37 37 38 37.2 39 37.5V52.5C38 52.8 37 53 36 53C35 53 34 52.8 33 52.5V37.5Z" fill="#212529" />
            <path d="M29 39C30 38.5 31 38.2 32 38V52C31 51.8 30 51.5 29 51V39Z" fill="#212529" />
            {/* Eyes */}
            <circle cx="34" cy="44" r="1.5" fill="#212529" />
            <circle cx="38" cy="44" r="1.5" fill="#212529" />
            <ellipse cx="36" cy="48" rx="2" ry="1" fill="#FB8500" />
            {/* Wings */}
            <ellipse cx="27" cy="43" rx="4" ry="2.5" fill="#E2EAFC" stroke="#8CAEEB" strokeWidth="1" transform="rotate(-20 27 43)" />
            <ellipse cx="45" cy="43" rx="4" ry="2.5" fill="#E2EAFC" stroke="#8CAEEB" strokeWidth="1" transform="rotate(20 45 43)" />
          </svg>
        </div>
        <h3>{title}</h3>
        <p>{message}</p>
        <div className="stay-loading-spinner" />
      </div>
    </div>
  );
}



