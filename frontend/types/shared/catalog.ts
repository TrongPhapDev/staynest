export type PropertyDetailProperty = {
  primaryImageUrl?: string | null;
  primaryImageAi?: boolean;
  id: number;
  name: string;
  city: string;
  address: string;
  description: string | null;
  propertyType: string;
  starRating: number | null;
  latitude: number | null;
  longitude: number | null;
};

export type PropertyDetailRoom = {
  primaryImageUrl?: string | null;
  primaryImageAi?: boolean;
  id: number;
  propertyId: number;
  name: string;
  description: string | null;
  maxAdults: number;
  maxChildren: number;
  basePrice: number;
};

export type PropertyDetailRate = {
  id: number;
  roomTypeId: number;
  name: string;
  isRefundable: boolean;
  referenceNightlyPrice: number;
  cancellationPolicy: {
    name: string;
    freeCancelBeforeHours: number;
    penaltyPercent: number;
  };
};

export type PropertyDetailStock = { roomTypeId: number; stayDate: string; roomsAvailable: number };

export type SearchResultsProperty = {
  id: number;
  name: string;
  primaryImageUrl: string | null;
  primaryImageAi?: boolean;
  starRating: number | null;
  reviewRating: number | null;
  reviewCount: number | null;
  roomTypeId: number;
  ratePlanId: number;
  nights: number;
  quantity: number;
  totalPrice: number;
  currency: string;
  minRoomsAvailable: number;
  latestReviewComment?: string | null;
};

export type SearchResultsPage = {
  content: SearchResultsProperty[];
  meta: {
    page: number;
    pageSize: number;
    totalElements: number;
    totalPages: number;
  };
};

export type HomeStaysStay = {
  id: number;
  name: string;
  starRating: number | null;
  reviewRating?: number | null;
  reviewCount?: number | null;
  primaryImageUrl: string | null;
  primaryImageAi?: boolean;
  totalPrice: number;
  nights: number;
  quantity: number;
  roomTypeId: number;
  ratePlanId: number;
};

export type InventoryStock = {
  stayDate: string;
  totalRooms: number;
  reservedRooms: number;
  roomsAvailable: number;
  priceOverride: number | null;
  version: number;
};

export type AdminStats = {
  grossPaid: number;
  refundsPaid: number;
  netCollected: number;
  statusAsOf: string;
  bookingCountByStatus: Record<string, number>;
};

export type CheckoutCatalog = {
  id: number;
  propertyId?: number;
  roomTypeId?: number;
  name: string;
  referenceNightlyPrice?: number;
  isRefundable?: boolean;
  cancellationPolicy?: {
    name: string;
    freeCancelBeforeHours: number;
    penaltyPercent: number;
  };
};
