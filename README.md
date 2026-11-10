<div align="center">

<h1>StayNest</h1>

<p><strong>Mini OTA Booking System · Backend API</strong></p>
<p>Backend cho nền tảng đặt phòng trực tuyến, xây dựng với Java và Spring Boot.</p>

<p>
  <img src="https://img.shields.io/badge/Java-25-ED8B00?style=flat-square&amp;logo=openjdk&amp;logoColor=white" alt="Java 25" />
  <img src="https://img.shields.io/badge/Spring_Boot-4.0.2-6DB33F?style=flat-square&amp;logo=springboot&amp;logoColor=white" alt="Spring Boot 4.0.2" />
  <img src="https://img.shields.io/badge/MySQL-8.x-4479A1?style=flat-square&amp;logo=mysql&amp;logoColor=white" alt="MySQL 8.x" />
  <img src="https://img.shields.io/badge/Status-In_Development-D97706?style=flat-square" alt="Đang phát triển" />
</p>

<p>
  <a href="#tổng-quan">Tổng quan</a> ·
  <a href="#kiến-trúc">Kiến trúc</a> ·
  <a href="#chạy-local">Chạy local</a> ·
  <a href="#tài-liệu-api">API</a> ·
  <a href="#roadmap">Roadmap</a>
</p>

</div>

## Các khu vực đăng nhập

- Khách: `/login` → `/bookings`, `/account`.
- Đối tác: `/partner/login` → `/partner/overview`, quản lý cơ sở thuộc quyền sở hữu.
- Quản trị: `/admin/login` → `/admin`, quản trị hệ thống.

Ba portal có phiên riêng; Admin không đăng nhập qua Partner. API hiện hành dùng `/api/v1/public`, `/guest`, `/partner`, `/admin` và `/auth/{role}`. Xem [API contract](docs/system/API_SPEC.md) và [kiến trúc](docs/system/ARCHITECTURE.md).

## Tổng quan

**StayNest** là dự án cá nhân xây dựng backend cho một hệ thống đặt phòng trực tuyến — Online Travel Agency (OTA). Dự án hướng đến quy trình từ quản lý chỗ nghỉ, tìm phòng theo ngày lưu trú, giữ phòng và đặt chỗ đến thanh toán, hủy đơn và đánh giá.

Trọng tâm kỹ thuật là thiết kế REST API, xác thực và phân quyền, mô hình dữ liệu quan hệ, transaction và xử lý các thao tác đồng thời trong nghiệp vụ đặt phòng.

| Vai trò | Phạm vi nghiệp vụ mục tiêu |
|---|---|
| **Guest** | Tìm chỗ nghỉ, đặt phòng, thanh toán, quản lý booking và viết đánh giá |
| **Partner** | Quản lý chỗ nghỉ, loại phòng, giá, chính sách hủy và tồn kho |
| **Admin** | Quản lý người dùng và kiểm duyệt chỗ nghỉ |

### Trạng thái phát triển

Frontend local đã có trong [`frontend/`](frontend/README.md), dùng **Next.js, React và TypeScript**: các luồng Guest, Partner và Admin nối với API hiện có. Xem [hướng dẫn chạy và phạm vi nghiệm thu](RUNNING.md). Các phần phụ thuộc gateway, File/Review/Promotion và User management API vẫn đang phát triển; không coi đó là chức năng đã nghiệm thu production.

Dự án đang được triển khai. Đối chiếu chức năng với mã nguồn của phiên bản đang xem; có giao diện hoặc endpoint chưa đồng nghĩa đã tích hợp gateway và nghiệm thu production.

| Phần | Trạng thái hiện tại |
|---|---|
| Cấu trúc backend, DTO chung, exception handling | Đã có mã nguồn nền |
| User, JWT, password encoder, cấu hình security | Đã có mã nguồn; tiếp tục hoàn thiện và kiểm thử |
| Authentication | Đang triển khai; đã có service và một phần endpoint |
| Catalog, inventory, search, booking, payment | Chưa triển khai nghiệp vụ trong mã nguồn hiện tại |
| Kiểm thử | Có test skeleton; phần lớn test feature còn là placeholder |
| Frontend Next.js | Thuộc kế hoạch phát triển |

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Ngôn ngữ | Java 25 |
| Framework | Spring Boot 4.0.2, Spring MVC |
| Security | Spring Security, OAuth2 Resource Server, JWT HS256, BCrypt |
| Persistence | Spring Data JPA, Hibernate, MySQL |
| Validation | Jakarta Bean Validation |
| API documentation | Springdoc OpenAPI 3.0.1, Swagger UI |
| Testing | JUnit 5, Mockito, Spring Boot Test, MockMvc |
| Build | Maven Wrapper |

Version và dependency được quản lý trong [backend/pom.xml](backend/pom.xml).

## Kiến trúc

Backend tổ chức theo **feature**, mỗi feature có các lớp Controller, Service, Repository và DTO liên quan.

```mermaid
flowchart LR
    Client["Swagger UI / API client"] --> Security["Spring Security · JWT"]
    Security --> Controller["Controller"]
    Controller --> Service["Service"]
    Service --> Repository["Repository"]
    Repository --> Database[("MySQL")]
```

Controller nhận và validate request; Service xử lý nghiệp vụ và transaction; Repository truy cập dữ liệu. Response sử dụng DTO riêng và wrapper `ApiResponse<T>`.

```text
staynest/
├── backend/       # Spring Boot: src, pom.xml, Maven Wrapper, Dockerfile
├── frontend/      # Next.js: app, components, package.json, Dockerfile
├── scripts/       # Build, verification và local tooling
├── docs/          # Tài liệu nội bộ
├── .github/       # CI
└── compose.yaml   # Chạy toàn bộ hệ thống
```

Cấu trúc bên trong backend:

```text
backend/src/
├── main/
│   ├── java/vn/staynest/
│   │   ├── config/          # Cấu hình ứng dụng, CORS, upload, dev/test seed
│   │   ├── security/        # JWT và Spring Security
│   │   ├── dto/             # Response wrapper, pagination
│   │   ├── exception/       # Exception và handler chung
│   │   ├── feature/
│   │   │   ├── auth/        # Authentication, refresh token
│   │   │   └── user/        # User entity, repository và DTO
│   │   └── StayNestApplication.java
│   └── resources/
│       ├── application.yml
│       └── application-test.yml
└── test/java/vn/staynest/   # Security tests và skeleton cho các feature
```

### Các quy tắc nghiệp vụ trong thiết kế

- Một booking đặt nhiều phòng cùng **room type** và **rate plan**, thuộc một chỗ nghỉ.
- Booking `PENDING` giữ tồn kho trong **15 phút**. Xác nhận thanh toán không trừ phòng lần thứ hai.
- Hủy hoặc hết hạn booking phải hoàn tồn kho đúng một lần, kể cả khi có request đồng thời.
- Tạo booking và xử lý callback thanh toán cần **idempotency** để tránh tạo đơn hoặc ghi nhận thanh toán trùng.
- Giá và chính sách hủy được snapshot khi tạo booking; tiền đến sau khi booking hết hạn được xử lý hoàn tiền.
- Tiền sử dụng **VND / BigDecimal**; ngày lưu trú theo giờ Việt Nam, timestamp kỹ thuật theo UTC.

Đây là yêu cầu thiết kế cho các phân hệ đang xây dựng. Kiểm thử transaction, concurrency và payment sẽ được bổ sung cùng implementation.

## Chạy local

### Yêu cầu

- **JDK 25**, cấu hình `JAVA_HOME` và `PATH`.
- **MySQL 8.x** đang chạy.
- **Git**. Maven Wrapper đã có trong repo.

### 1. Clone repository

```bash
git clone https://github.com/TrongPhapDev/staynest.git
cd staynest
```

### 2. Tạo database

Chạy trong MySQL bằng tài khoản có quyền tạo database:

```sql
CREATE DATABASE IF NOT EXISTS staynest
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE DATABASE IF NOT EXISTS staynest_test
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 3. Cấu hình và khởi chạy

Ví dụ dưới đây dùng biến môi trường để ghi đè cấu hình trong `application.yml`. Thay tài khoản MySQL bằng tài khoản của bạn có quyền trên database vừa tạo.

**Windows · PowerShell**

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/staynest?serverTimezone=UTC"
$env:SPRING_DATASOURCE_USERNAME = "your_mysql_user"
$env:SPRING_DATASOURCE_PASSWORD = "your_mysql_password"

# Sinh khóa JWT ngẫu nhiên cho môi trường local.
$staynestKeyBytes = New-Object byte[] 32
$staynestRng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$staynestRng.GetBytes($staynestKeyBytes)
$env:JWT_SECRET = [Convert]::ToBase64String($staynestKeyBytes)
$staynestRng.Dispose()

cd backend
.\mvnw.cmd spring-boot:run
```

<details>
<summary><strong>Linux / macOS</strong></summary>

Chạy trong terminal có OpenSSL để sinh khóa JWT:

```bash
export SPRING_DATASOURCE_URL="jdbc:mysql://localhost:3306/staynest?serverTimezone=UTC"
export SPRING_DATASOURCE_USERNAME="your_mysql_user"
export SPRING_DATASOURCE_PASSWORD="your_mysql_password"
export JWT_SECRET="$(openssl rand -base64 32)"

cd backend
chmod +x mvnw
./mvnw spring-boot:run
```

</details>

Ứng dụng sử dụng port mặc định **8080**. Các biến trên có hiệu lực trong terminal hiện tại; cấu hình lại khi mở terminal mới.

| Biến | Mục đích |
|---|---|
| `SPRING_DATASOURCE_URL` | JDBC URL tới database |
| `SPRING_DATASOURCE_USERNAME` | Tài khoản MySQL |
| `SPRING_DATASOURCE_PASSWORD` | Mật khẩu MySQL |
| `JWT_SECRET` | Khóa ký access token HS256 |
| `SERVER_PORT` | Đổi port khi cần; mặc định 8080 |

Cách ghi đè cấu hình được mô tả trong [Spring Boot Externalized Configuration](https://docs.spring.io/spring-boot/4.0/reference/features/external-config.html).

## Tài liệu API

Sau khi ứng dụng khởi động, mở:

- **Swagger UI:** [localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)
- **OpenAPI JSON:** [localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

API dùng prefix `/api/v1`. Swagger phản ánh endpoint có trong mã nguồn hiện tại.

| Method | Endpoint | Chức năng |
|---|---|---|
| POST | `/api/v1/auth/guest/register` | Đăng ký Guest |
| POST | `/api/v1/auth/{guest|partner|admin}/login` | Đăng nhập đúng portal |
| POST | `/api/v1/auth/{guest|partner|admin}/refresh` | Rotate phiên của portal |
| POST | `/api/v1/auth/{guest|partner|admin}/logout` | Đăng xuất riêng portal |
| GET | `/api/v1/auth/{guest|partner|admin}/me` | Hồ sơ hiện tại qua Bearer |
| GET | `/api/v1/auth/{guest|partner|admin}/session` | Xác minh session read-only |

Danh sách API đầy đủ và quyền ở [API_SPEC](docs/system/API_SPEC.md). Các URL auth chung trước đây đã đóng.

## Kiểm thử

Sử dụng **database riêng cho test**. Profile `test` hiện dùng `ddl-auto: create-drop`, nên dữ liệu trong database test có thể được tạo lại và xóa.

Trong terminal đã cấu hình tài khoản MySQL và `JWT_SECRET`, chuyển JDBC URL sang database test trước khi chạy:

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/staynest_test?serverTimezone=UTC"

# Chạy test hiện có.
cd backend
.\mvnw.cmd test

# Chạy riêng một class test.
.\mvnw.cmd "-Dtest=SecurityConfigTest" test
```

Linux/macOS dùng `export SPRING_DATASOURCE_URL="jdbc:mysql://localhost:3306/staynest_test?serverTimezone=UTC"`, sau đó chạy `./mvnw test` trong `backend/`.

Test feature hiện phần lớn là placeholder; test chạy qua chưa chứng minh các luồng nghiệp vụ đã hoàn thành. Roadmap kiểm thử gồm unit test cho quyết định nghiệp vụ, MockMvc cho HTTP/security và integration/concurrency test trên MySQL cho constraint, rollback và khóa tồn kho.

## Roadmap

- [ ] Hoàn thiện Auth: login endpoint, refresh rotation, logout và kiểm tra quyền truy cập.
- [ ] Triển khai Partner, kiểm duyệt Property, Room Type, Rate Plan và chính sách hủy.
- [ ] Quản lý inventory theo ngày, cập nhật capacity và tìm kiếm theo kỳ lưu trú.
- [ ] Tạo booking, snapshot giá/chính sách, giữ phòng, hủy và expiry.
- [x] Payment attempts, callback idempotent và tiếp tục thanh toán sandbox.
- [ ] Backlog ngoài MVP: API đối soát và hoàn tiền tự động.
- [ ] Promotion, review và upload ảnh gắn với quyền sở hữu.
- [ ] Bổ sung test nghiệp vụ, test cạnh tranh và migration quản lý schema.
- [ ] Xây dựng frontend Next.js để sử dụng API.

Bản mô tả hệ thống và schema mục tiêu có trong [tài liệu thiết kế Mini OTA](docs/public/README.md).

## Góp ý

Đề xuất cải tiến hoặc báo lỗi qua [GitHub Issues](https://github.com/TrongPhapDev/staynest/issues). Khi báo lỗi, kèm bước tái hiện, kết quả mong đợi và log liên quan đã loại bỏ thông tin nhạy cảm.

## Chạy local và CI

Xem [RUNNING.md](RUNNING.md) để chạy Docker Compose với MySQL riêng, build chung backend/frontend và kiểm tra unit/MVC. Cấu trúc package nghiệp vụ được giữ nguyên.
