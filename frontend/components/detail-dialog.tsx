"use client";

import { useEffect, useId, useRef, useState } from "react";

export function DetailDialog({
  label,
  title,
  children,
  className = "text-link",
}: {
  label: string;
  title: string;
  children: React.ReactNode;
  className?: string;
}) {
  const [open, setOpen] = useState(false);
  const dialog = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  useEffect(() => {
    if (open && !dialog.current?.open) dialog.current?.showModal();
  }, [open]);
  return (
    <>
      <button
        type="button"
        className={className}
        onClick={() => setOpen(true)}
        aria-haspopup="dialog"
      >
        {label}
      </button>
      <dialog
        ref={dialog}
        className="detail-dialog"
        aria-labelledby={titleId}
        onClose={() => setOpen(false)}
        onClick={(event) => {
          if (event.target === event.currentTarget) {
            const rect = event.currentTarget.getBoundingClientRect();
            if (
              event.clientX < rect.left ||
              event.clientX > rect.right ||
              event.clientY < rect.top ||
              event.clientY > rect.bottom
            )
              dialog.current?.close();
          }
        }}
      >
        {open && (
          <>
            <header>
              <h2 id={titleId}>{title}</h2>
              <button
                type="button"
                aria-label={`Đóng ${title}`}
                className="dialog-close"
                onClick={() => dialog.current?.close()}
              >
                ×
              </button>
            </header>
            <div className="detail-dialog-body">{children}</div>
          </>
        )}
      </dialog>
    </>
  );
}
