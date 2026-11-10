"use client";
import { useAuth } from "./auth-provider";
import { useState } from "react";
import { type Page } from "../../types/shared/booking";
import { type Row } from "./resource-form";
import { useApiData, Pager, ErrorBox } from "./app-ui";
export function PartnerSelect({
  value,
  onChange,
}: {
  value: string;
  onChange: (value: string) => void;
}) {
  const [page, setPage] = useState(0);
  const { data, error, reload } = useApiData<Page<Row>>(
    `admin/partners?page=${page}&size=50`,
  );
  return (
    <div className="resource-select">
      <label>
        Đối tác sở hữu
        <select
          value={value}
          onChange={(event) => onChange(event.target.value)}
        >
          <option value="">Tất cả đối tác</option>
          {value && !data?.content.some((row) => String(row.id) === value) && (
            <option value={value}>Đối tác #{value}</option>
          )}
          {data?.content.map((row) => (
            <option key={row.id} value={row.id}>
              {String(row.companyName)} · #{row.id}
            </option>
          ))}
        </select>
      </label>
      {error && <ErrorBox message={error} retry={reload} />}
      {data && (
        <Pager page={page} total={data.meta.totalPages} onChange={setPage} />
      )}
    </div>
  );
}
export function PropertySelect({
  value,
  onChange,
  allowAll = false,
}: {
  value: string;
  onChange: (value: string) => void;
  allowAll?: boolean;
}) {
  const { user } = useAuth();
  const [page, setPage] = useState(0);
  const { data, error, reload } = useApiData<Page<Row>>(
    `${user?.role === "ADMIN" ? "admin" : "partner"}/properties/mine?page=${page}&size=50`,
  );
  return (
    <div className="resource-select">
      <label>
        Chỗ nghỉ
        <select value={value} onChange={(e) => onChange(e.target.value)}>
          <option value="">
            {allowAll ? "Tất cả chỗ nghỉ" : "Chọn chỗ nghỉ"}
          </option>
          {value && !data?.content.some((row) => String(row.id) === value) && (
            <option value={value}>Cơ sở #{value} (đã chọn)</option>
          )}
          {data?.content.map((row) => (
            <option key={row.id} value={row.id}>
              {row.name} · #{row.id}
            </option>
          ))}
        </select>
      </label>
      {error && <ErrorBox message={error} retry={reload} />}{" "}
      {data && (
        <Pager page={page} total={data.meta.totalPages} onChange={setPage} />
      )}
    </div>
  );
}
export function RoomSelect({
  propertyId,
  value,
  onChange,
}: {
  propertyId: string;
  value: string;
  onChange: (value: string) => void;
}) {
  const [page, setPage] = useState(0);
  const { data, error, reload } = useApiData<Page<Row>>(
    propertyId
      ? `room-types/mine?propertyId=${propertyId}&page=${page}&size=50`
      : null,
  );
  return (
    <div className="resource-select">
      <label>
        Loại phòng
        <select
          value={value}
          disabled={!propertyId}
          onChange={(e) => onChange(e.target.value)}
        >
          <option value="">Chọn loại phòng</option>
          {value && !data?.content.some((row) => String(row.id) === value) && (
            <option value={value}>Phòng #{value} (đã chọn)</option>
          )}
          {data?.content.map((row) => (
            <option key={row.id} value={row.id}>
              {row.name} · #{row.id}
            </option>
          ))}
        </select>
      </label>
      {error && <ErrorBox message={error} retry={reload} />}{" "}
      {data && (
        <Pager page={page} total={data.meta.totalPages} onChange={setPage} />
      )}
    </div>
  );
}
