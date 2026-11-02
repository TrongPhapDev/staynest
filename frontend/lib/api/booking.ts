import { api } from "../api-client";
import type { Booking } from "../../types/booking";
export const getBooking = (id: string | number) => api<Booking>(`bookings/${id}`);

export const createBooking = (payload: import("../../types/booking").CreateBookingRequest, key: string) => api<Booking>("bookings", { method: "POST", headers: { "Idempotency-Key": key }, body: JSON.stringify(payload) });
