"use client";

import Link from "next/link";
import { useCallback, useEffect, useMemo, useState } from "react";
import { useApiClient } from "../../../components/shared/auth-provider";
import { Icon } from "../../../components/shared/icon";
import { usePartnerWorkspace } from "../../../components/partner/partner-shell";
import {
  Card,
  EmptyState,
  LoadingState,
  NoticeBanner,
  PageHeader,
  formatFullDate,
} from "../../../components/partner/ui";

type ReviewItem = {
  id: number;
  bookingId: number;
  author: string;
  rating: number;
  comment: string;
  createdAt: string;
  checkIn: string;
  checkOut: string;
  ownerResponse: string | null;
  responseAt: string | null;
  version: number;
};

type ReviewSummary = {
  count: number;
  average: number | null;
  distribution: Record<string, number>;
  reviews: {
    content: ReviewItem[];
    meta?: { page: number; pageSize: number; totalElements: number; totalPages: number };
    totalElements?: number;
    totalPages?: number;
  };
};

const FILTERS = ["All", "Needs reply", "Replied"] as const;

function ratingWord(score10: number): string {
  if (score10 >= 9) return "Wonderful";
  if (score10 >= 8) return "Excellent";
  if (score10 >= 7) return "Good";
  if (score10 >= 6) return "Fair";
  return "Poor";
}

function badgeClass(score10: number): string {
  if (score10 >= 8) return "snp-score-badge snp-score-badge--high";
  if (score10 >= 7) return "snp-score-badge snp-score-badge--mid";
  return "snp-score-badge snp-score-badge--low";
}

export default function PartnerReviewsPage() {
  const { api } = useApiClient();
  const { propertyId, toast } = usePartnerWorkspace();

  const [data, setData] = useState<ReviewSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [filter, setFilter] = useState<(typeof FILTERS)[number]>("All");
  const [sort, setSort] = useState("NEWEST");
  const [page, setPage] = useState(0);

  const [replyOpenId, setReplyOpenId] = useState<number | null>(null);
  const [draft, setDraft] = useState("");
  const [sendingId, setSendingId] = useState<number | null>(null);

  const loadReviews = useCallback(() => {
    if (!propertyId) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError("");
    const qs = new URLSearchParams({
      page: String(page),
      size: "10",
      sort,
    });
    api<ReviewSummary>(`partner/reviews/property/${encodeURIComponent(propertyId)}?${qs.toString()}`)
      .then((res) => setData(res))
      .catch((cause: unknown) =>
        setError(cause instanceof Error ? cause.message : "Chưa tải được đánh giá khách hàng.")
      )
      .finally(() => setLoading(false));
  }, [api, propertyId, page, sort]);

  useEffect(() => {
    loadReviews();
  }, [loadReviews]);

  const list = data?.reviews?.content || [];
  const needsReplyCount = useMemo(() => list.filter((r) => !r.ownerResponse).length, [list]);
  const shown = useMemo(
    () =>
      list.filter((r) =>
        filter === "All" ? true : filter === "Replied" ? !!r.ownerResponse : !r.ownerResponse
      ),
    [list, filter]
  );

  async function sendReply(review: ReviewItem) {
    if (!draft.trim()) {
      toast("Vui lòng nhập nội dung phản hồi.");
      return;
    }
    setSendingId(review.id);
    try {
      await api(`partner/reviews/${review.id}/response`, {
        method: "PATCH",
        body: JSON.stringify({
          response: draft.trim(),
          expectedVersion: review.version,
        }),
      });
      toast("Đã lưu phản hồi công khai.");
      setReplyOpenId(null);
      setDraft("");
      loadReviews();
    } catch (cause: unknown) {
      toast(cause instanceof Error ? cause.message : "Chưa lưu được phản hồi.");
    } finally {
      setSendingId(null);
    }
  }

  if (!propertyId) {
    return (
      <EmptyState
        icon="document"
        title="Chưa có cơ sở lưu trú"
        description="Vui lòng chọn chỗ nghỉ để xem và phản hồi đánh giá từ khách lưu trú."
        action={
          <Link href="/partner/properties" className="snp-btn snp-btn-primary">
            Quản lý chỗ nghỉ
          </Link>
        }
      />
    );
  }

  const totalCount = data?.count ?? 0;
  const avg10 = data?.average != null ? data.average * 2 : null;
  const totalPages = data?.reviews?.meta?.totalPages ?? data?.reviews?.totalPages ?? 1;

  return (
    <div className="snp-stack">
      <PageHeader
        title="Guest reviews"
        sub={`${totalCount} đánh giá · ${needsReplyCount} đánh giá trên trang này cần phản hồi`}
        actions={
          <select
            aria-label="Sắp xếp đánh giá"
            value={sort}
            onChange={(e) => {
              setSort(e.target.value);
              setPage(0);
            }}
            className="snp-pill-select snp-pill-select--white"
          >
            <option value="NEWEST">Mới nhất</option>
            <option value="HIGHEST">Điểm cao nhất</option>
            <option value="LOWEST">Điểm thấp nhất</option>
          </select>
        }
      />

      {error && (
        <NoticeBanner
          tone="error"
          title="Chưa tải được đánh giá"
          action={
            <button type="button" className="snp-btn snp-btn-outline snp-btn-sm" onClick={loadReviews}>
              Thử lại
            </button>
          }
        >
          {error}
        </NoticeBanner>
      )}

      {loading && !data ? (
        <LoadingState message="Đang tải đánh giá khách hàng…" />
      ) : (
        <div className="snp-grid-reviews">
          {/* Left Score Summary Card (Matches Artifact Reviews) */}
          <Card>
            <p style={{ margin: 0, fontSize: 38, fontWeight: 700, lineHeight: 1.05, color: "#0f172a" }}>
              {avg10 != null ? avg10.toFixed(1) : "—"}
            </p>
            <p style={{ margin: "4px 0 0", fontSize: 14, color: "#64748b" }}>
              {avg10 != null ? ratingWord(avg10) : "Chưa có đánh giá"} · {totalCount} reviews
            </p>

            <div style={{ marginTop: 18, display: "flex", flexDirection: "column", gap: 12 }}>
              {[
                { star: "5", label: "5 sao (Tuyệt vời)" },
                { star: "4", label: "4 sao (Rất tốt)" },
                { star: "3", label: "3 sao (Khá tốt)" },
                { star: "2", label: "2 sao (Trung bình)" },
                { star: "1", label: "1 sao (Cần cải thiện)" },
              ].map((row) => {
                const cnt = Number(data?.distribution?.[row.star] || 0);
                const pct = totalCount > 0 ? Math.round((cnt / totalCount) * 100) : 0;
                return (
                  <div key={row.star} style={{ fontSize: 13 }}>
                    <div style={{ display: "flex", justifyContent: "space-between", color: "#334155" }}>
                      <span>{row.label}</span>
                      <span>{pct}%</span>
                    </div>
                    <div className="snp-progress-track">
                      <div className="snp-progress-fill" style={{ width: `${pct}%` }} />
                    </div>
                  </div>
                );
              })}
            </div>
          </Card>

          {/* Right Column: Filter Tabs + Review Cards */}
          <div className="snp-stack-sm">
            <Card compact>
              <div className="snp-tabs snp-tabs--card">
                {FILTERS.map((f) => (
                  <button
                    key={f}
                    type="button"
                    onClick={() => setFilter(f)}
                    className={`snp-tab-btn${filter === f ? " snp-tab-btn--active" : ""}`}
                  >
                    {f}
                  </button>
                ))}
              </div>
            </Card>

            {shown.map((r) => {
              const score10 = r.rating * 2;
              return (
                <Card key={r.id}>
                  <div style={{ display: "flex", gap: 12, alignItems: "flex-start" }}>
                    <span className={badgeClass(score10)}>{score10.toFixed(1)}</span>
                    <div style={{ flex: 1 }}>
                      <p style={{ margin: 0, fontSize: 15 }}>
                        <strong>{r.author}</strong>{" "}
                        <span style={{ fontSize: 13, color: "#64748b" }}>· Đơn #{r.bookingId}</span>
                      </p>
                      <p style={{ margin: "2px 0 0", fontSize: 12.5, color: "#64748b" }}>
                        Lưu trú {formatFullDate(r.checkIn)} – {formatFullDate(r.checkOut)} ·{" "}
                        {ratingWord(score10)} · Đăng ngày {formatFullDate(r.createdAt)}
                      </p>
                    </div>
                  </div>

                  <p style={{ margin: "12px 0 0", fontSize: 14.5, lineHeight: 1.55, color: "#1e293b" }}>
                    {r.comment}
                  </p>

                  {r.ownerResponse ? (
                    <div className="snp-reply-box">
                      <p style={{ margin: "0 0 4px", fontSize: 12, fontWeight: 600, color: "#64748b" }}>
                        Reply from property{r.responseAt ? ` · ${formatFullDate(r.responseAt)}` : ""}
                      </p>
                      <div>{r.ownerResponse}</div>
                    </div>
                  ) : replyOpenId === r.id ? (
                    <div style={{ marginTop: 14 }}>
                      <textarea
                        className="snp-textarea"
                        rows={3}
                        value={draft}
                        onChange={(e) => setDraft(e.target.value)}
                        placeholder="Viết phản hồi công khai gửi tới khách lưu trú…"
                      />
                      <p style={{ margin: "6px 0 10px", fontSize: 12, color: "#64748b" }}>
                        Phản hồi hiển thị công khai trên trang chỗ nghỉ.
                      </p>
                      <div style={{ display: "flex", gap: 8 }}>
                        <button
                          type="button"
                          disabled={sendingId === r.id}
                          onClick={() => void sendReply(r)}
                          className="snp-btn snp-btn-primary snp-btn-sm"
                        >
                          {sendingId === r.id ? "Đang gửi…" : "Send reply"}
                        </button>
                        <button
                          type="button"
                          disabled={sendingId === r.id}
                          onClick={() => setReplyOpenId(null)}
                          className="snp-btn snp-btn-subtle snp-btn-sm"
                        >
                          Cancel
                        </button>
                      </div>
                    </div>
                  ) : (
                    <button
                      type="button"
                      onClick={() => {
                        setReplyOpenId(r.id);
                        setDraft("");
                      }}
                      className="snp-btn snp-btn-outline snp-btn-sm"
                      style={{ marginTop: 12 }}
                    >
                      <Icon name="document" size={14} /> Reply
                    </button>
                  )}
                </Card>
              );
            })}

            {!shown.length && (
              <Card>
                <p style={{ margin: 0, textAlign: "center", color: "#64748b", padding: "18px 0" }}>
                  Không có đánh giá nào trong mục này.
                </p>
              </Card>
            )}

            {totalPages > 1 && (
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", paddingTop: 6 }}>
                <span style={{ fontSize: 13, color: "#64748b" }}>
                  Trang {page + 1} / {totalPages}
                </span>
                <div style={{ display: "flex", gap: 8 }}>
                  <button
                    type="button"
                    className="snp-btn snp-btn-subtle snp-btn-sm"
                    disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Trang trước
                  </button>
                  <button
                    type="button"
                    className="snp-btn snp-btn-subtle snp-btn-sm"
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Trang sau
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
