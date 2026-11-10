export type Page<T> = {
  meta: {
    page: number;
    pageSize: number;
    totalElements: number;
    totalPages: number;
  };
  content: T[];
};
export type BookingSummary = {
  id: number;
  propertyId: number;
  checkInDate: string;
  checkOutDate: string;
  adults: number;
  children: number;
  totalPrice: number;
  currency: string;
  status: string;
  expiresAt: string | null;
  createdAt?: string;
};
export type Booking = BookingSummary & {
  checkInAt: string;
  checkOutAt: string;
  contactName: string;
  contactEmail: string;
  contactPhone: string;
  originalPrice: number;
  discountAmount: number;
  details: {
    roomTypeId: number;
    ratePlanId: number;
    stayDate: string;
    quantity: number;
    pricePerNight: number;
  }[];
  policySnapshot: {
    policyName: string;
    freeCancelBeforeHours: number;
    freeCancelDeadlineAt: string | null;
    penaltyPercent: number;
    isRefundable: boolean;
  };
};
export type PaymentAttempt = {
  paymentId: number;
  paymentMethod: string;
  paymentStatus: string;
  amount: number;
  refundAmount: number;
  refundReason: string | null;
  paidAt: string | null;
  refundedAt: string | null;
  createdAt: string;
};
export type PaymentHistory = {
  bookingId: number;
  bookingStatus: string;
  bookingExpiresAt: string | null;
  acceptedPaymentId: number | null;
  attempts: Page<PaymentAttempt>;
};
export const statusNames: Record<string, string> = {
  PENDING: "Đang chờ",
  CONFIRMED: "Đã xác nhận",
  CANCELLED: "Đã hủy",
  EXPIRED: "Hết hạn",
  CHECKED_IN: "Đang lưu trú",
  COMPLETED: "Hoàn tất",
  NO_SHOW: "Khách không đến",
  ACTIVE: "Đang hoạt động",
  LOCKED: "Đã khóa",
  INACTIVE: "Ngừng hoạt động",
  SUSPENDED: "Tạm khóa",
  REJECTED: "Bị từ chối",
  SUCCESS: "Thành công",
  FAILED: "Thất bại",
  REFUND_PENDING: "Cần xử lý hoàn tiền",
  REFUNDED: "Đã hoàn tiền",
  REFUND_FAILED: "Hoàn tiền thất bại",
};
export const money = (amount: number) =>
  new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(amount);
export const time = (value: string | null | undefined) =>
  value
    ? new Intl.DateTimeFormat("vi-VN", {
        dateStyle: "medium",
        timeStyle: "short",
        timeZone: "Asia/Ho_Chi_Minh",
      }).format(new Date(value))
    : "—";

export type CreateBookingRequest = {
  propertyId: number;
  roomTypeId: number;
  ratePlanId: number;
  quantity: number;
  adults: number;
  children: number;
  checkInDate: string;
  checkOutDate: string;
  contactName: string;
  contactEmail: string;
  contactPhone: string;
  promotionCode?: string;
};
export type InitiatePaymentRequest = {
  bookingId: number;
  paymentMethod: string;
};
export type InitiatePaymentResponse = {
  paymentUrl: string | null;
  paymentStatus: string;
};
