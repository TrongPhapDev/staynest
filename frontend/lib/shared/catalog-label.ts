export function catalogLabel(value: string | null | undefined, fallback = "") {
  return value?.replace(/^\[DEMO\]\s*/i, "") || fallback;
}

export function catalogDescription(value: string | null | undefined) {
  return value?.replace("Chỗ nghỉ hư cấu để thử StayNest. ", "").replace("Thông tin, địa chỉ và giá đều là dữ liệu demo.", "").replace("Phòng demo; chưa có ảnh thật trong module File/RoomImage.", "Thông tin loại phòng và điều kiện đặt phòng được cập nhật bên dưới.").trim();
}
