# 🏡 StayNest — Mini OTA Booking System (Backend API)

StayNest là hệ thống backend cung cấp RESTful APIs cho nền tảng đặt phòng trực tuyến (Online Travel Agency - OTA), được phát triển trên nền tảng Spring Boot và kiến trúc phân lớp chuẩn hóa.

---

## 🛠️ Công nghệ sử dụng

- **Ngôn ngữ:** Java 25
- **Framework:** Spring Boot 4.0.2
- **Bảo mật:** Spring Security 7, OAuth2 Resource Server, JWT (HS256 Nimbus JOSE)
- **Cơ sở dữ liệu:** Spring Data JPA, Hibernate, MySQL Connector
- **Tài liệu API:** Springdoc OpenAPI / Swagger UI
- **Kiểm thử:** JUnit 5, Mockito, Spring Boot Test

---

## 📦 Kiến trúc & Các phân hệ chính

1. **Authentication (`/api/v1/auth`)**: Đăng ký, đăng nhập, cấp phát Access Token & Refresh Token, xác thực người dùng.
2. **User Management (`/api/v1/users`)**: Quản lý hồ sơ cá nhân, phân quyền (ADMIN, HOST, GUEST).
3. **Properties & Rooms (`/api/v1/properties`)**: Quản lý phòng/chỗ ở, tiện ích đi kèm, cập nhật trạng thái phòng.
4. **Bookings (`/api/v1/bookings`)**: Quy trình tạo đơn đặt chỗ, cập nhật và hủy đơn, tính giá phòng.
5. **Reviews (`/api/v1/reviews`)**: Đánh giá và nhận xét trải nghiệm lưu trú.
6. **Promotions (`/api/v1/promotions`)**: Quản lý mã giảm giá, khuyến mãi cho khách hàng.
7. **File Storage (`/api/v1/files`)**: Quản lý upload ảnh đại diện và hình ảnh bất động sản.

---

## 🚀 Hướng dẫn cài đặt & khởi chạy

### Yêu cầu môi trường
- **Java**: JDK 25
- **Cơ sở dữ liệu**: MySQL 8.x+
- **Build tool**: Maven Wrapper đi kèm dự án

### Cấu hình cơ sở dữ liệu
Thiết lập thông tin kết nối MySQL trong file `src/main/resources/application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/staynest?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
    username: root
    password: your_password
```

### Khởi chạy dự án
Chạy lệnh trực tiếp qua Maven Wrapper:
```bash
# Windows
.\mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
```
Hoặc chạy qua file script tiện ích:
```cmd
run.cmd
```

### Kiểm thử
Chạy toàn bộ unit test và integration test:
```bash
.\mvnw.cmd test
```

---

## 📑 Tài liệu API (Swagger UI)

Khi ứng dụng đã khởi động thành công, truy cập giao diện Swagger UI tại:
```
http://localhost:8080/swagger-ui.html
```
hoặc OpenAPI Spec JSON:
```
http://localhost:8080/v3/api-docs
```
