# Nghiệp vụ và dữ liệu chính

Guest tìm và đặt phòng; Partner quản lý cơ sở; Admin kiểm duyệt và quản trị.

Quan hệ chính: User → Partner → Property → RoomType. RatePlan chứa lựa chọn giá/chính sách; RoomAvailability quản lý tồn kho theo ngày. Booking đặt một loại phòng và gói giá, có số lượng và các dòng giá/snapshot. Payment lưu các lần thử thanh toán của booking.

Kỳ lưu trú tính theo các đêm [checkIn, checkOut). Booking PENDING giữ phòng trong 15 phút; xác nhận không trừ kho lần nữa. Hủy hoặc hết hạn hoàn kho đúng một lần. Callback thanh toán phải xác minh và xử lý lặp an toàn. Tiền đến trễ không tự khôi phục booking hết hạn.

Dữ liệu đầu vào không quyết định user sở hữu, giá chính thức hay trạng thái thanh toán. Backend kiểm quyền và tính toán từ dữ liệu hệ thống. Transaction, constraint và khóa bảo vệ các thao tác cạnh tranh; test đơn vị không thay thế kiểm chứng trên MySQL.

API docs khi backend chạy: /swagger-ui/index.html và /v3/api-docs. Prefix REST API: /api/v1. Việc provider refund, tải lớn và production cần nghiệm thu riêng.
