export type User = {
  id: number;
  fullName: string;
  email: string;
  role: "GUEST" | "PARTNER" | "ADMIN";
  avatarUrl: string | null;
};
