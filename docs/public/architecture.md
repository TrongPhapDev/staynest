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
