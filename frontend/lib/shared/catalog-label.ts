export function catalogLabel(value: string | null | undefined, fallback = "") {
  if (!value) return fallback;
  return value
    .replace(/^\[DEMO\]\s*/i, "")
    .replace(/g\?m b\?a s[aá]ng/gi, "gồm bữa sáng")
    .replace(/bao g\?m/gi, "bao gồm")
    .replace(/b\?a s[aá]ng/gi, "bữa sáng")
    || fallback;
}

export function catalogDescription(value: string | null | undefined) {
  return value?.replace("Chỗ nghỉ hư cấu để thử StayNest. ", "").replace("Thông tin, địa chỉ và giá đều là dữ liệu demo.", "").replace("Phòng demo; chưa có ảnh thật trong module File/RoomImage.", "Thông tin loại phòng và điều kiện đặt phòng được cập nhật bên dưới.").trim();
}
