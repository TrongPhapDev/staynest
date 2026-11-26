"use client";
import { useEffect, useState } from "react";
import Link from "next/link";
import { useApiClient } from "./auth-provider";
import { PortalApiError as ApiError } from "../../lib/shared/session-client";
import { useAuth } from "./auth-provider";
import type { Reviews, ReviewItem } from "../../types/shared/experience";
import { useInlineValidation } from "./inline-validation";

export function PropertyReviews({
  propertyId,
  propertyName,
  management = false,
}: {
  propertyId: string;
  propertyName?: string;
  management?: boolean;
}) {
  const { api } = useApiClient();
  const { user } = useAuth();
  const validation = useInlineValidation({
    booking: { required: "Vui lòng chọn lượt lưu trú." },
    comment: { required: "Vui lòng nhập nhận xét của bạn." },
  });
  const [data, setData] = useState<Reviews | null>(null),
    [error, setError] = useState("");
  const [page, setPage] = useState(0),
    [rating, setRating] = useState(""),
    [sort, setSort] = useState("NEWEST"),
    [revision, setRevision] = useState(0);
  const [loading, setLoading] = useState(true),
    [owner, setOwner] = useState(false);
  const [eligibleError, setEligibleError] = useState("");
  const [eligible, setEligible] = useState<
    { id: number; checkIn: string; checkOut: string }[]
  >([]);
  const [booking, setBooking] = useState(""),
    [score, setScore] = useState("5"),
    [comment, setComment] = useState(""),
    [saving, setSaving] = useState(false),
    [notice, setNotice] = useState("");
  useEffect(() => {
    const c = new AbortController();
    setLoading(true);
    setError("");
    api<Reviews>(
      `reviews/property/${propertyId}?page=${page}&sort=${sort}${rating ? `&rating=${rating}` : ""}`,
      { signal: c.signal },
      management,
    )
      .then(setData)
      .catch((e) => {
        if (e.name !== "AbortError") setError(e.message);
      })
      .finally(() => {
        if (!c.signal.aborted) setLoading(false);
      });
    return () => c.abort();
  }, [propertyId, page, rating, sort, revision, management]);
  useEffect(() => {
    let live = true;
    setOwner(false);
    setEligible([]);
    setEligibleError("");
    if (user?.role === "GUEST") {
      api<typeof eligible>(`reviews/eligible?propertyId=${propertyId}`)
        .then((x) => {
          if (live) {
            setEligible(x);
            setBooking(String(x[0]?.id || ""));
          }
        })
        .catch((e) => {
          if (live) setEligibleError(e.message);
        });
    }
    if (user?.role === "ADMIN" || user?.role === "PARTNER")
      api(`properties/mine/${propertyId}/experience`).then(() => { if (live) setOwner(true); }).catch(() => {});
    return () => {
      live = false;
    };
  }, [user, propertyId, revision]);
  async function submit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (saving || !validation.validate(e.currentTarget)) return;
    setSaving(true);
    setNotice("");
    try {
      await api("reviews", {
        method: "POST",
        body: JSON.stringify({
          bookingId: Number(booking),
          rating: Number(score),
          comment,
        }),
      });
      setComment("");
      setNotice("Đã đăng đánh giá của bạn.");
      setPage(0);
      setRevision((v) => v + 1);
    } catch (e) {
      setNotice((e as Error).message);
    } finally {
      setSaving(false);
    }
  }
  return (
    <section
      id="danh-gia"
      className={management ? "property-reviews performance-card" : "property-reviews"}
      tabIndex={-1}
      aria-busy={loading}
    >
      <div className="staynest-reviews-top-bar">
        <div className="staynest-reviews-title-wrap">
          <h2>Bài đánh giá {propertyName || "chỗ nghỉ"} từ khách thật <span className="info-circle">ⓘ</span></h2>
        </div>
        <div className="staynest-reviews-source-brand">
          <span>Đánh giá từ khách hàng đã xác thực trên <strong>StayNest</strong></span>
        </div>
      </div>

      {data && (
        <div className="staynest-review-summary-card">
          {/* LEFT: HERO SCORE */}
          <div className="staynest-review-hero-left">
            <span className="staynest-hero-source-lbl">Điểm số qua StayNest</span>
            <div className="staynest-hero-score-row">
              <span className="staynest-hero-big-num">
                {data.average != null
                  ? (data.average * 2).toFixed(1).replace(".", ",")
                  : "—"}
              </span>
              <span className="staynest-hero-scale">/10</span>
            </div>
            <strong className="staynest-hero-verdict">
              {data.average == null ? "Chưa có điểm đánh giá" : data.average * 2 >= 8.5
                ? "Tuyệt vời"
                : data.average * 2 >= 8
                  ? "Rất tốt"
                  : "Hài lòng"}{" "}
              <span className="info-circle">ⓘ</span>
            </strong>
            <span className="staynest-hero-count-link">
              <span className="check-mark">✔</span> Dựa trên {data.count} bài đánh giá
            </span>
          </div>

        </div>
      )}

      {/* SORT ROW */}
      <div className="staynest-review-sort-container">
        <label className="staynest-review-sort-box">
          <span>Điểm đánh giá</span>
          <select aria-label="Điểm đánh giá" value={rating} onChange={(event) => { setRating(event.target.value); setPage(0); }}>
            <option value="">Tất cả điểm</option>
            {[5, 4, 3, 2, 1].map((score) => <option key={score} value={score}>{score * 2}/10</option>)}
          </select>
        </label>
        <label className="staynest-review-sort-box">
          <span>Sắp xếp theo</span>
          <select
            value={sort}
            onChange={(e) => {
              setSort(e.target.value);
              setPage(0);
            }}
          >
            <option value="NEWEST">Mới nhất</option>
            <option value="HIGHEST">Điểm cao nhất</option>
            <option value="LOWEST">Điểm thấp nhất</option>
          </select>
        </label>
      </div>
      {loading && <p role="status">Đang tải đánh giá…</p>}
      {eligibleError && (
        <div role="alert">
          <p>
            Chưa kiểm tra được lượt lưu trú có thể đánh giá: {eligibleError}
          </p>
          <button
            className="outline-button"
            onClick={() => setRevision((v) => v + 1)}
          >
            Kiểm tra lại lượt lưu trú
          </button>
        </div>
      )}
      {error && (
        <div role="alert">
          <p>{error}</p>
          <button onClick={() => setRevision((v) => v + 1)}>
            Thử lại đánh giá
          </button>
        </div>
      )}
      {!error && data && (
        <>
          {data.reviews.content.length ? (
            data.reviews.content.map((r) => (
              <ReviewCard
                key={r.id}
                review={r}
                owner={owner}
                refreshing={loading}
                onSaved={() => setRevision((v) => v + 1)}
              />
            ))
          ) : (
            <div className="review-empty">
              <h3>
                {rating
                  ? "Chưa có đánh giá ở mức điểm này"
                  : "Chuyến đi của bạn sẽ là câu chuyện đầu tiên"}
              </h3>
              <p>
                Đánh giá sẽ xuất hiện sau khi khách hoàn tất kỳ nghỉ và gửi nhận
                xét.
              </p>
            </div>
          )}
          {data.reviews.meta.totalPages > 1 && (
            <div className="staynest-reviews-pagination-wrap">
              <nav className="staynest-pagination-bar" aria-label="Phân trang nhận xét">
                <button
                  type="button"
                  className="staynest-page-nav-arrow"
                  disabled={page === 0}
                  onClick={() => setPage((v) => Math.max(0, v - 1))}
                  aria-label="Trang trước"
                >
                  ‹
                </button>
                {Array.from({ length: Math.min(5, data.reviews.meta.totalPages) }, (_, i) => (
                  <button
                    key={i}
                    type="button"
                    className={`staynest-page-num-circle ${page === i ? "active" : ""}`}
                    onClick={() => setPage(i)}
                  >
                    {i + 1}
                  </button>
                ))}
                <button
                  type="button"
                  className="staynest-page-nav-arrow"
                  disabled={page + 1 >= data.reviews.meta.totalPages}
                  onClick={() => setPage((v) => v + 1)}
                  aria-label="Trang sau"
                >
                  ›
                </button>
              </nav>
            </div>
          )}
        </>
      )}
      {user && eligible.length > 0 && (
        <form {...validation.formProps} className="review-form" onSubmit={submit}>
          <h3>Chia sẻ trải nghiệm của bạn</h3>
          <label>
            Lượt lưu trú
            <select
              {...validation.field("booking")}
              value={booking}
              onChange={(e) => setBooking(e.target.value)}
              required
            >
              {eligible.map((b) => (
                <option key={b.id} value={b.id}>
                  Đơn #{b.id} · {b.checkIn} → {b.checkOut}
                </option>
              ))}
            </select>
            {validation.error("booking")}
          </label>
          <label>
            Điểm của bạn
            <select value={score} onChange={(e) => setScore(e.target.value)}>
              {[5, 4, 3, 2, 1].map((n) => (
                <option key={n} value={n}>
                  {n} sao
                </option>
              ))}
            </select>
          </label>
          <label>
            Nhận xét
            <textarea
              {...validation.field("comment")}
              required
              maxLength={2000}
              value={comment}
              onChange={(e) => setComment(e.target.value)}
              rows={4}
            />
            {validation.error("comment")}
          </label>
          <small>{comment.length}/2000 ký tự</small>
          <button disabled={saving} className="blue-button">
            {saving ? "Đang gửi…" : "Gửi đánh giá"}
          </button>
        </form>
      )}
      {!user && (
        <p>
          <Link
            href={`/login?next=${encodeURIComponent(`/properties/${propertyId}#danh-gia`)}`}
          >
            Đăng nhập
          </Link>{" "}
          để đánh giá sau chuyến đi.
        </p>
      )}
      {notice && <p role="status">{notice}</p>}
    </section>
  );
}
function ReviewCard({
  review: r,
  owner,
  refreshing,
  onSaved,
}: {
  review: ReviewItem;
  owner: boolean;
  refreshing: boolean;
  onSaved: () => void;
}) {
  const { api } = useApiClient();
  const validation = useInlineValidation({ response: { required: "Vui lòng nhập phản hồi." } });
  const [editing, setEditing] = useState(false),
    [text, setText] = useState(r.ownerResponse || ""),
    [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  const [conflict, setConflict] = useState(false);
  async function save(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (busy || refreshing || !validation.validate(e.currentTarget)) return;
    setBusy(true);
    setError("");
    setConflict(false);
    try {
      await api(`reviews/${r.id}/response`, {
        method: "PATCH",
        body: JSON.stringify({ response: text, version: r.version }),
      });
      setEditing(false);
      onSaved();
    } catch (e) {
      setError((e as Error).message);
      setConflict(e instanceof ApiError && e.status === 409);
    } finally {
      setBusy(false);
    }
  }
  const score10 = (r.rating * 2).toFixed(1).replace(".", ",");
  const scoreWord =
    r.rating * 2 >= 9
      ? "Trên cả tuyệt vời"
      : r.rating * 2 >= 8.5
        ? "Tuyệt vời"
        : r.rating * 2 >= 8
          ? "Rất tốt"
          : "Hài lòng";

  return (
    <article className="staynest-review-card">
      <aside className="staynest-review-author-col">
        <div className="staynest-review-score-bubble">
          <strong>{score10}</strong> <span>{scoreWord}</span>
        </div>
        <h3 className="staynest-review-author-name">{r.author}</h3>
        <span className="staynest-review-verified-badge">✓ Lưu trú đã xác thực</span>
        <small className="staynest-review-stayed">Đã hoàn tất lưu trú</small>
        {r.checkIn && r.checkOut && (
          <p className="staynest-review-dates">
            Thời gian: {r.checkIn} → {r.checkOut}
          </p>
        )}
      </aside>
      <div className="staynest-review-bubble">
        <blockquote className="staynest-review-quote">“{r.comment}”</blockquote>
        <small className="staynest-review-date">
          Đã nhận xét vào ngày {new Date(r.createdAt).toLocaleDateString("vi-VN")}
        </small>
        {r.ownerResponse && (
          <div className="staynest-owner-response-card">
            <div className="staynest-owner-response-header">
              <strong>Phản hồi của chủ cơ sở:</strong>
            </div>
            <p className="staynest-owner-response-text">{r.ownerResponse}</p>
          </div>
        )}
        {owner && (
          <button className="text-link" onClick={() => setEditing((v) => !v)}>
            {editing
              ? "Hủy chỉnh sửa"
              : r.ownerResponse
                ? "Sửa phản hồi"
                : "Phản hồi khách"}
          </button>
        )}
        {editing && (
          <form {...validation.formProps} onSubmit={save}>
            <label>
              Phản hồi
              <textarea
                {...validation.field("response")}
                required
                maxLength={2000}
                rows={3}
                value={text}
                onChange={(e) => setText(e.target.value)}
              />
              {validation.error("response")}
            </label>
            <button disabled={busy || refreshing} className="blue-button">
              {busy ? "Đang lưu…" : "Lưu phản hồi"}
            </button>
            {error && <p role="alert">{error}</p>}
            {conflict && (
              <div>
                <p>
                  Phản hồi có thể đã được cập nhật ở nơi khác. Tải bản mới và
                  đối chiếu trước khi lưu lại; nội dung bạn đang nhập được giữ
                  nguyên.
                </p>
                <button
                  className="outline-button"
                  type="button"
                  onClick={() => {
                    onSaved();
                    setConflict(false);
                    setError("");
                  }}
                >
                  Tải phản hồi mới nhất
                </button>
              </div>
            )}
          </form>
        )}
      </div>
    </article>
  );
}
export function ReviewSnapshot({ propertyId }: { propertyId: string }) {
  const { api } = useApiClient();
  const [summary, setSummary] = useState<Reviews | null>(null);
  useEffect(() => {
    const c = new AbortController();
    api<Reviews>(
      `reviews/property/${propertyId}?size=1`,
      { signal: c.signal },
      false,
    )
      .then(setSummary)
      .catch(() => {});
    return () => c.abort();
  }, [propertyId]);
  return (
    <a href="#danh-gia" className="summary-review-card">
      <div className="snapshot-score">
        {summary?.average == null
          ? "—"
          : summary.average.toLocaleString("vi-VN")}
      </div>
      <div>
        <strong>
          {summary?.count ? "Đánh giá từ khách lưu trú" : "Chưa có đánh giá"}
        </strong>
        <p>
          {summary?.count
            ? `${summary.count} đánh giá · Thang điểm 5`
            : "Đọc trải nghiệm sau chuyến đi"}
        </p>
        <span>Xem đánh giá →</span>
      </div>
    </a>
  );
}
