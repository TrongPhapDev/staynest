package vn.staynest.dto;

import java.util.List;

public record ResultPageDTO<T>(
        Meta meta, // Thông tin phân trang
        List<T> content // Danh sách dữ liệu thực tế
) {
    public record Meta(
            int page, // Trang hiện tại bắt đầu từ 0
            int pageSize, // số item mỗi trang
            long totalElements, // Tổng số item
            int totalPages // Tổng số trang
    ) {
    }

    public static <T> ResultPageDTO<T> of(
            List<T> content,
            int page,
            int pageSize,
            long totalElements) {
        // Dùng Math.ciel để làm tròn lên
        // VD: 25 item / 10 per page = 2.5 -> lam tron thanh 3 trang
        int totalPages = (int) Math.ceil((double) totalElements / pageSize);
        Meta meta = new Meta(page, pageSize, totalElements, totalPages);
        return new ResultPageDTO<>(meta, content);

    }
}
