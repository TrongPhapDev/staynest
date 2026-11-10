import type { SessionClient } from "../session-client";
import type {
  Booking,
  CreateBookingRequest,
  InitiatePaymentRequest,
  InitiatePaymentResponse,
  PaymentHistory,
} from "../../../types/shared/booking";

type Api = SessionClient["api"];

export const getBooking = (api: Api, id: string | number) =>
  api<Booking>(`bookings/${id}`);

export const createBooking = (api: Api, payload: CreateBookingRequest, key: string) =>
  api<Booking>("bookings", {
    method: "POST",
    headers: { "Idempotency-Key": key },
    body: JSON.stringify(payload),
  });

export const getPaymentHistory = (api: Api, id: string | number, page = 0) =>
  api<PaymentHistory>(`payments/booking/${id}?page=${page}&size=10`);

export const initiatePayment = (api: Api, payload: InitiatePaymentRequest, key: string) =>
  api<InitiatePaymentResponse>("payments", {
    method: "POST",
    headers: { "Idempotency-Key": key },
    body: JSON.stringify(payload),
  });

export const resumePayment = (api: Api, id: string | number) =>
  api<InitiatePaymentResponse>(`payments/booking/${id}/resume`, { method: "POST" });
