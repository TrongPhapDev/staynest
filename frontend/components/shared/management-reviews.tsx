"use client";
import { useAuth } from "./auth-provider";
import { ErrorBox, useApiData } from "./app-ui";
import type { Page } from "../../types/shared/booking";
import { useSearchParams, useRouter } from "next/navigation";
import { PropertySelect } from "./partner-selection";
import { PropertyReviews } from "./property-reviews";
import { Icon } from "./icon";

export function ManagementReviews() {
  const searchParams = useSearchParams();
  const router = useRouter();
  const { user } = useAuth();
  const role = user?.role === "ADMIN" ? "admin" : "partner";
  const properties = useApiData<Page<{id: number}>>(`${role}/properties/mine?page=0&size=1`);
  const property = searchParams.get("propertyId") || String(properties.data?.content[0]?.id ?? "");

  const handlePropertyChange = (newId: string) => {

    if (newId) {
      router.replace(`/${role}/reviews?propertyId=${encodeURIComponent(newId)}`);
    } else {
      router.replace(`/${role}/reviews`);
    }
  };

  return (
    <>
      <div className="page-heading">
        <span className="eyebrow">QUẢN LÝ DANH TIẾNG &amp; TRẢI NGHIỆM</span>
        <h1>Đánh giá từ khách lưu trú</h1>
        <p>
          Xem nhận xét của khách sau chuyến đi, phân tích điểm số và gửi phản hồi chính thức từ chủ chỗ nghỉ.
        </p>
      </div>

      <div className="surface-card" style={{ marginBottom: 20 }}>
        <PropertySelect value={property} onChange={handlePropertyChange} />
      </div>

      {property ? (
        <PropertyReviews key={property} propertyId={property} management />
      ) : properties.error ? <ErrorBox message={properties.error} retry={properties.reload} /> : properties.loading ? <p role="status">Đang tải chỗ nghỉ…</p> : (
        <div className="surface-card" style={{ padding: 36, textAlign: "center" }}>
          <Icon name="document" size={36} />
          <h2 style={{ fontSize: 17, margin: "12px 0 6px" }}>Chưa chọn cơ sở</h2>
          <p style={{ color: "#64748b", fontSize: 13, margin: 0 }}>
            Vui lòng chọn cơ sở lưu trú ở trên để tải danh sách đánh giá và phản hồi của khách.
          </p>
        </div>
      )}
    </>
  );
}
