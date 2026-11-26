"use client";
import { useState } from "react";
import { ErrorBox } from "./app-ui";
import { useInlineValidation } from "./inline-validation";
export type Field = {
  name: string;
  label: string;
  type?:
    | "text"
    | "number"
    | "textarea"
    | "select"
    | "checkbox"
    | "date"
    | "email"
    | "password";
  required?: boolean;
  readOnly?: boolean;
  options?: { value: string; label: string }[];
  min?: number;
  max?: number;
  step?: string;
  maxLength?: number;
  hint?: string;
};
export type Row = Record<string, unknown> & {
  id: number;
  name?: string;
  status?: string;
};
export function ResourceForm({
  fields,
  initial = {},
  submit,
  onCancel,
  title,
}: {
  fields: Field[];
  initial?: Record<string, unknown>;
  submit: (data: Record<string, unknown>) => Promise<void>;
  onCancel: () => void;
  title: string;
}) {
  const [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  const validation = useInlineValidation(Object.fromEntries(
    fields.map((field) => [field.name, {
      required: `Vui lòng điền mục “${field.label}”.`,
      invalid: field.type === "email" ? "Email chưa đúng định dạng." : undefined,
    }]),
  ));
  return (
    <section className="surface-card editor-card">
      <div className="editor-heading">
        <h2>{title}</h2>
        <button className="text-link" onClick={onCancel} disabled={busy}>
          Đóng
        </button>
      </div>
      <form
        {...validation.formProps}
        className="app-form form-grid"
        onSubmit={async (event) => {
          event.preventDefault();
          if (busy) return;
          if (!validation.validate(event.currentTarget)) return;
          const values = new FormData(event.currentTarget);
          const body: Record<string, unknown> = {};
          for (const field of fields) {
            const value = values.get(field.name);
            body[field.name] =
              field.type === "checkbox"
                ? value === "on"
                : field.type === "number"
                  ? value === ""
                    ? null
                    : Number(value)
                  : value === "" && !field.required
                    ? null
                    : String(value ?? "");
          }
          setBusy(true);
          setError("");
          try {
            await submit(body);
          } catch (cause) {
            setError(
              cause instanceof Error ? cause.message : "Chưa lưu được dữ liệu.",
            );
          } finally {
            setBusy(false);
          }
        }}
      >
        <fieldset disabled={busy}>
          {fields.map((field) => (
            <label
              key={field.name}
              className={field.type === "textarea" ? "form-wide" : ""}
            >
              {field.label}
              {field.required && " *"}
              {field.type === "textarea" ? (
                <textarea
                  {...validation.field(field.name)}
                  defaultValue={String(initial[field.name] ?? "")}
                  maxLength={field.maxLength || 10000}
                  required={field.required}
                />
              ) : field.type === "select" ? (
                <select
                  {...validation.field(field.name)}
                  defaultValue={String(
                    initial[field.name] ?? field.options?.[0]?.value ?? "",
                  )}
                  required={field.required}
                >
                  {field.options?.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
              ) : field.type === "checkbox" ? (
                <input
                  className="checkbox-input"
                  {...validation.field(field.name)}
                  type="checkbox"
                  defaultChecked={initial[field.name] === true}
                />
              ) : (
                <input
                  {...validation.field(field.name)}
                  readOnly={field.readOnly}
                  autoComplete={
                    field.type === "password" ? "new-password" : undefined
                  }
                  type={field.type || "text"}
                  defaultValue={String(initial[field.name] ?? "")}
                  min={field.min}
                  max={field.max}
                  step={field.step || "1"}
                  maxLength={field.maxLength}
                  required={field.required}
                />
              )}{" "}
              {field.hint && <small>{field.hint}</small>}
              {validation.error(field.name)}
            </label>
          ))}
        </fieldset>
        {error && <ErrorBox message={error} />}
        <div className="form-actions">
          <button className="blue-button" disabled={busy}>
            {busy ? "Đang lưu…" : "Lưu thông tin"}
          </button>
          <button
            type="button"
            className="outline-button"
            onClick={onCancel}
            disabled={busy}
          >
            Hủy chỉnh sửa
          </button>
        </div>
      </form>
    </section>
  );
}
export const statusField: Field = {
  name: "status",
  label: "Trạng thái",
  type: "select",
  required: true,
  options: [
    { value: "ACTIVE", label: "Đang hoạt động" },
    { value: "INACTIVE", label: "Ngừng hoạt động" },
  ],
};
export const propertyFields: Field[] = [
  { name: "name", label: "Tên chỗ nghỉ", required: true, maxLength: 255 },
  {
    name: "propertyType",
    label: "Loại chỗ nghỉ",
    type: "select",
    required: true,
    options: [
      { value: "HOTEL", label: "Khách sạn" },
      { value: "HOMESTAY", label: "Homestay" },
      { value: "VILLA", label: "Biệt thự" },
      { value: "RESORT", label: "Khu nghỉ dưỡng" },
    ],
  },
  {
    name: "starRating",
    label: "Hạng sao (có thể để trống)",
    type: "number",
    min: 1,
    max: 5,
  },
  { name: "city", label: "Thành phố", required: true, maxLength: 100 },
  { name: "address", label: "Địa chỉ", required: true, maxLength: 500 },
  {
    name: "latitude",
    label: "Vĩ độ",
    type: "number",
    min: -90,
    max: 90,
    step: "0.0000001",
    hint: "Nhập cả vĩ độ và kinh độ hoặc cùng để trống.",
  },
  {
    name: "longitude",
    label: "Kinh độ",
    type: "number",
    min: -180,
    max: 180,
    step: "0.0000001",
  },
  {
    name: "description",
    label: "Mô tả chỗ nghỉ",
    type: "textarea",
    maxLength: 10000,
  },
];
export const roomFields: Field[] = [
  { name: "name", label: "Tên loại phòng", required: true, maxLength: 150 },
  {
    name: "maxAdults",
    label: "Tối đa người lớn / phòng",
    type: "number",
    required: true,
    min: 1,
  },
  {
    name: "maxChildren",
    label: "Tối đa trẻ em / phòng",
    type: "number",
    required: true,
    min: 0,
  },
  {
    name: "basePrice",
    label: "Giá cơ bản (VND / phòng / đêm)",
    type: "number",
    required: true,
    min: 0,
  },
  { name: "description", label: "Mô tả", type: "textarea" },
  statusField,
];
export const policyFields: Field[] = [
  { name: "name", label: "Tên chính sách", required: true, maxLength: 150 },
  {
    name: "freeCancelBeforeHours",
    label: "Miễn phí trước nhận phòng (giờ)",
    type: "number",
    required: true,
    min: 0,
  },
  {
    name: "penaltyPercent",
    label: "Mức phạt sau mốc miễn phí (%)",
    type: "number",
    required: true,
    min: 0,
    max: 100,
    step: "0.01",
  },
  statusField,
];
