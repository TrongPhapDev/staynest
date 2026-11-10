# Kiến trúc

StayNest gồm backend Spring Boot và frontend Next.js trong cùng repository.

```text
staynest/
├── backend/       # Java, Maven, source/tests và Dockerfile
├── frontend/      # Next.js, React, TypeScript và Dockerfile
├── docs/public/   # Tài liệu chia sẻ
├── scripts/       # Build và kiểm chứng
├── .github/       # CI
└── compose.yaml
```

Backend là monolith theo feature. Controller nhận request/validate DTO, Service xử lý quyền và nghiệp vụ/transaction, Repository truy cập MySQL qua JPA. Frontend gọi API thông qua lớp proxy phía server. Xác thực dùng JWT; role và kiểm tra ownership kết hợp để giới hạn tài nguyên.

Compose phối hợp các dịch vụ local. Cấu hình và biến môi trường xem RUNNING.md; secrets không lưu trên Git. Output Maven ở backend/target; log của công cụ có thể ở target gốc. Chạy script build và verify-backend từ gốc repository.

## Luồng nghiệp vụ backend

```mermaid
flowchart LR
    A[Partner / Property] --> B[Room / Rate / Inventory]
    B --> C[Search / Booking / Coupon]
    C --> D[Payment / IPN / Refund obligation]
    D --> E[Check-in / Complete / Review]
    F[User / Auth] --> C
    G[Media metadata / S3] --> A
```

Coupon được giữ và trả lượt cùng transaction đặt/hủy phòng. Giá và chính sách chốt trên booking để thay đổi catalog không sửa lịch sử. Admin quản trị tài khoản bằng kiểm quyền hiện tại, khóa User và thu hồi refresh session; avatar liên kết metadata ảnh.

File ảnh nằm trong object storage S3-compatible, MySQL giữ metadata/ownership/associations. Cleanup có grace period và marker để không xóa ảnh đang attach. Email xác nhận gửi sau commit, qua SMTP ngoài transaction; chưa có bảo đảm outbox khi process crash.

VNPAY sandbox hỗ trợ tạo URL, IPN và tiếp tục thanh toán. Query/refund tự động nằm ngoài MVP; hủy/tiền đến muộn hoặc trùng vẫn ghi nhận số tiền cần hoàn và giữ lịch sử. REFUND_PENDING không phải đã hoàn tiền.
