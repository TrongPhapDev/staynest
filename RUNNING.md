# Chạy và kiểm tra StayNest

## Chạy bằng Docker

Đây là bộ chạy local, chưa phải cấu hình production. Cần Docker Desktop đang chạy.

1. Sao chép `.env.example` thành `.env`, thay ba giá trị mẫu bằng mật khẩu và JWT secret của bạn (secret ít nhất 32 byte). `.env` không đưa lên Git.
2. Tại thư mục gốc: `docker compose up --build -d`.
3. Mở **http://localhost:3001**; backend ở **http://localhost:8081**. Dùng đúng `localhost`, vì proxy kiểm tra origin.
4. Xem lỗi: `docker compose logs -f backend frontend`.
5. Dừng và giữ dữ liệu: `docker compose down`.

MySQL nằm trong mạng Docker, không mở cổng ra máy. Volume `mysql-data` riêng không sử dụng DB MySQL đang học trên máy. Thay mật khẩu trong `.env` sau khi volume đã khởi tạo không tự đổi mật khẩu MySQL đã lưu.

Backend đợi MySQL healthy trước khi khởi chạy. Frontend có thể khởi động trước khi backend sẵn sàng; đợi backend xuất hiện thông báo `Started StayNestApplication` rồi thử lại. Chưa có readiness probe cho backend.

Không tự seed tài khoản hoặc giả thanh toán. DB mới sẽ trống; đăng ký tài khoản qua giao diện, việc cấp ADMIN cần thực hiện theo quy trình local hiện có. Các worker và `ddl-auto: update` theo cấu hình ứng dụng hiện tại. Trước production cần migrations, HTTPS, secrets, backup và readiness probe; sandbox VNPAY vẫn là việc riêng chưa nghiệm thu.

## Build chung không dùng Docker

Cần JDK 25, Maven, Node 24 và pnpm 10.11.0. Cài frontend trước bằng `cd frontend` rồi `pnpm install --frozen-lockfile`.

Tại thư mục gốc chạy PowerShell: `./scripts/build.ps1`. Script đóng gói backend, kiểm TypeScript và build Next.js; dừng khi có lỗi. Đây là build, không chạy test nghiệp vụ. Có thể đặt `MAVEN_CMD` bằng đường dẫn Maven nếu wrapper trên máy không chạy được.

## Kiểm tra và CI

`./scripts/verify-backend.ps1` chọn unit/MVC có `@ExtendWith` hoặc `@WebMvcTest`, loại tên `IntegrationTest`. Không chạy toàn suite với profile `test` lên DB cá nhân. Script không thay thế MySQL integration, browser E2E hoặc kiểm thử tải.

`.github/workflows/verify.yml` chạy script này, đóng gói backend, cài dependency từ lockfile, typecheck và build frontend trên push/pull request. Workflow không deploy. Nó chỉ có thể kiểm tra các file đã có trong commit được đẩy lên; các feature/frontend còn untracked trên máy chưa hiện diện trên GitHub.

`lib/api-client.ts` quản lý session/fetch, `lib/public-api.ts` gọi API phía server. Phân chia domain và DTO xem phần cập nhật bên dưới.

## Cập nhật tổ chức code 02/11

Frontend có module `lib/api/booking.ts`, `payment.ts`, `catalog.ts`; client chung vẫn quản lý refresh và retry. Session Auth giữ trong một module để không tạo vòng phụ thuộc giữa token và fetch. CRUD động của Admin/Partner vẫn dùng client chung vì endpoint được chọn theo tài nguyên, không nhân đôi wrapper chỉ để đổi tên.

DTO chia sẻ nằm ở `types/auth.ts`, `types/booking.ts`, `types/catalog.ts`. Các kiểu chỉ mô tả form/draft/trip UI vẫn ở component. Các view có tập trường khác nhau được giữ kiểu riêng, không ép thành một DTO thiếu chính xác. `lib/booking-types.ts` giữ re-export tương thích.

Các browser/REA script đã chuyển sang `.cts` (TypeScript dùng CommonJS). Dùng Node 24 để chạy trực tiếp; `pnpm typecheck:tests` kiểm kiểu riêng, có typings Playwright. Đây là chế độ chuyển tiếp `strict: false`, không có `ts-nocheck`; ứng dụng vẫn bật strict. CI và build chung kiểm cả hai cấu hình. Không tự chạy khảo sát Agoda trong CI.

Backend có nhóm `web`, `booking/read`, `payment/gateway`. Helper có truy cập package-private vẫn ở gốc. AuthExceptionHandler và PaymentExceptionHandler ưu tiên trước global generic fallback; GlobalExceptionHandler import chúng để các MVC slice hiện có cũng dùng đúng mapping. Cả ba vẫn dùng cùng envelope/status HTTP.

Khi chạy standalone thủ công, chép `public` và `.next/static` vào `.next/standalone` **trước** khi khởi động `server.js`. Dockerfile đã thực hiện thứ tự này. Không dùng `next start` để nghiệm thu bản standalone.

## Repository layout

Backend source, Maven Wrapper and Dockerfile are in `backend/`; Next.js is in `frontend/`. Run Compose and shared scripts from the repository root. Run Maven from `backend/`; its output is `backend/target/`. Shared evidence logs remain in root `target/`. Public documentation is in `docs/public/`; AI instructions and internal notes stay local.
