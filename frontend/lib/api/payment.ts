import { api } from "../api-client";
import type { PaymentHistory } from "../../types/booking";
export const getPaymentHistory = (id: string | number, page = 0) => api<PaymentHistory>(`payments/booking/${id}?page=${page}&size=10`);

export const initiatePayment = (payload: import("../../types/booking").InitiatePaymentRequest, key: string) => api<import("../../types/booking").InitiatePaymentResponse>("payments", { method: "POST", headers: { "Idempotency-Key": key }, body: JSON.stringify(payload) });
