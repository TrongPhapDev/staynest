import type { User } from "../shared/auth";
export type AdminUser = {
  id: number;
  email: string;
  fullName: string;
  role: User["role"];
  status: "ACTIVE" | "LOCKED";
  createdAt: string;
  updatedAt: string | null;
};
export type Promotion = {
  id: number;
  code: string;
  type: "PERCENT" | "FIXED_AMOUNT";
  value: number;
  maxDiscountAmount: number | null;
  minBookingAmount: number;
  validFrom: string;
  validTo: string;
  usageLimit: number | null;
  usedCount: number;
  status: "ACTIVE" | "INACTIVE";
};
