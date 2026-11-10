export type Photo = {
  id: number;
  url: string;
  caption: string;
  illustrative: boolean;
};
export type Facility = { code: string; label: string; category: string };
export type RoomContent = {
  id: number;
  name: string;
  areaSqm: number | null;
  bedType: string | null;
  bedCount: number | null;
  viewDescription: string | null;
  amenities: Facility[];
  photos: Photo[];
};
export type Experience = {
  photos: Photo[];
  amenities: Facility[];
  rooms: RoomContent[];
};
export type ReviewItem = {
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
export type Reviews = {
  count: number;
  average: number | null;
  distribution: Record<number, number>;
  reviews: {
    meta: { page: number; totalPages: number; totalElements: number };
    content: ReviewItem[];
  };
};
