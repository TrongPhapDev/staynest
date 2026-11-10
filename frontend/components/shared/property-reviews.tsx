"use client";
import { useEffect, useState } from "react";
import Link from "next/link";
import { useApiClient } from "./auth-provider";
import { PortalApiError as ApiError } from "../../lib/shared/session-client";
import { useAuth } from "./auth-provider";
import type { Reviews, ReviewItem } from "../../types/shared/experience";

export function PropertyReviews({ propertyId, management = false }: { propertyId: string; management?: boolean }) {
  const { api } = useApiClient();
  const { user } = useAuth();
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
  async function submit(e: React.FormEvent) {
    e.preventDefault();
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
      <div className="section-heading">
        <div>
          {!management && <span className="eyebrow">TRẢI NGHIỆM SAU CHUYẾN ĐI</span>}
          <h2>{management ? "Điểm tổng hợp và nhận xét" : "Đánh giá từ khách đã lưu trú"}</h2>
          <p>Mỗi đánh giá gắn với một lượt lưu trú đã hoàn tất tại StayNest.</p>
        </div>
      </div>
      {data && (
        <div className="review-summary">
          <div className="review-overall">
            <strong>
              {data.average == null
                ? "—"
                : data.average.toLocaleString("vi-VN")}
            </strong>
            <span>/ 5</span>
            <p>{data.count ? `${data.count} đánh giá` : "Chưa có đánh giá"}</p>
          </div>
          <div className="review-distribution">
            {[5, 4, 3, 2, 1].map((n) => (
              <button
                key={n}
                type="button"
                onClick={() => {
                  setRating(String(n));
                  setPage(0);
                }}
                aria-pressed={rating === String(n)}
                aria-label={`Lọc đánh giá ${n} sao`}
              >
                <span>{n} ★</span>
                <meter
                  min={0}
                  max={Math.max(1, data.count)}
                  value={data.distribution[n] || 0}
                />
                <span>{data.distribution[n] || 0}</span>
              </button>
            ))}
          </div>
          {!management && <div className="review-promise">
            <strong>Góc nhìn từ chuyến đi thật</strong>
            <p>
              Chỉ khách đã hoàn tất lưu trú mới có thể viết đánh giá. Bạn có thể
              đọc phản hồi từ chủ cơ sở ngay dưới nhận xét.
            </p>
          </div>}
        </div>
      )}
      <div className="review-toolbar">
        <label>
          Điểm đánh giá
          <select
            aria-label="Điểm đánh giá"
            value={rating}
            onChange={(e) => {
              setRating(e.target.value);
              setPage(0);
            }}
          >
            <option value="">Tất cả điểm</option>
            {[5, 4, 3, 2, 1].map((n) => (
              <option key={n} value={n}>
                {n} sao
              </option>
            ))}
          </select>
        </label>
        <label>
          Sắp xếp
          <select
            aria-label="Sắp xếp đánh giá"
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
            <div className="pagination">
              <button
                disabled={page === 0}
                onClick={() => setPage((v) => v - 1)}
              >
                Trang trước
              </button>
              <span>
                {page + 1}/{data.reviews.meta.totalPages}
              </span>
              <button
                disabled={page + 1 >= data.reviews.meta.totalPages}
                onClick={() => setPage((v) => v + 1)}
              >
                Trang sau
              </button>
            </div>
          )}
        </>
      )}
      {user && eligible.length > 0 && (
        <form className="review-form" onSubmit={submit}>
          <h3>Chia sẻ trải nghiệm của bạn</h3>
          <label>
            Lượt lưu trú
            <select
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
              required
              maxLength={2000}
              value={comment}
              onChange={(e) => setComment(e.target.value)}
              rows={4}
            />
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
  const [editing, setEditing] = useState(false),
    [text, setText] = useState(r.ownerResponse || ""),
    [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  const [conflict, setConflict] = useState(false);
  async function save(e: React.FormEvent) {
    e.preventDefault();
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
  return (
    <article className="review-card">
      <aside>
        <strong>{r.rating.toFixed(1)} / 5</strong>
        <h3>{r.author}</h3>
        <small>✓ Đã hoàn tất lưu trú</small>
        <p>
          {r.checkIn} → {r.checkOut}
        </p>
      </aside>
      <div>
        <blockquote>{r.comment}</blockquote>
        <small>
          Đánh giá ngày {new Date(r.createdAt).toLocaleDateString("vi-VN")}
        </small>
        {r.ownerResponse && (
          <div className="owner-response">
            <strong>Phản hồi từ chủ cơ sở</strong>
            <p>{r.ownerResponse}</p>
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
          <form onSubmit={save}>
            <label>
              Phản hồi
              <textarea
                required
                maxLength={2000}
                rows={3}
                value={text}
                onChange={(e) => setText(e.target.value)}
              />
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
