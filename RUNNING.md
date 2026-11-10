# Chạy và kiểm tra StayNest

## Cấu trúc repository

- `backend/`: Spring Boot, `src/`, `pom.xml`, Maven Wrapper và Dockerfile backend. Maven sinh output tại `backend/target/`; upload local tương đối nằm trong `backend/uploads/` khi chạy từ thư mục backend.
- `frontend/`: Next.js và Dockerfile frontend.
- `scripts/`, `.github/`, `compose.yaml`: tooling và cấu hình dùng chung ở gốc.
- `target/` ở gốc giữ log/evidence của các script, không phải output Maven mới. Log lịch sử giữ nguyên đường dẫn.

Chạy backend thủ công: `cd backend` rồi `./mvnw.cmd spring-boot:run` (Windows) hoặc `./mvnw spring-boot:run` (Linux/macOS). `run.cmd` ở gốc tự chuyển vào backend. Compose vẫn chạy từ gốc và dùng build context `./backend`, `./frontend`; giữ nguyên volume dữ liệu.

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

## Frontend preview dùng dữ liệu Docker

Docker Desktop chạy chưa đủ để bản frontend13006 có dữ liệu: cần container backend8081 và frontend phải trỏ đúng8081. Docker frontend3001 đã tự dùng backend trong Compose; preview13006 là tiến trình Node riêng.

Khi container StayNest đã chạy, mở preview mới nhất bằng PowerShell từ thư mục project:

```powershell
./scripts/start-frontend-preview.ps1
```

Mặc định13006 → http://127.0.0.1:8081 → MySQL Docker. Script kiểm backend sẵn sàng trước khi mở và in rõ nguồn API. Nếu chủ động dùng backend local18082 thì truyền -ApiUrl http://127.0.0.1:18082; backend đó phải đang chạy. Không trộn ID/tài khoản/đơn của MySQL local với MySQL Docker. Dùng tài khoản Docker trong docs/DOCKER_ACCEPTANCE.md.

### Ảnh trong bản Docker

Compose có `object-storage` (SeaweedFS, S3-compatible), volume `media-data`. Thêm `MEDIA_ACCESS_KEY` và `MEDIA_SECRET_KEY` vào `.env` theo `.env.example`; không commit `.env`. Backend kết nối bằng `APP_MEDIA_ENDPOINT`, `APP_MEDIA_ACCESS_KEY`, `APP_MEDIA_SECRET_KEY`; bucket mặc định `staynest-images`. S3 không mở cổng ra mạng host trong Compose.

`APP_MEDIA_SEED=true` ở bản local nhập ảnh từ `backend/src/main/resources/seed-media` sang bucket, ghi metadata/slot vào MySQL và gắn thư viện cho cơ sở mẫu. File gốc là tài nguyên nhập dữ liệu, frontend không phục vụ ảnh từ `public/images`. Upload mới qua màn hình Partner → quản lý cơ sở → Ảnh, tiện nghi & thông tin phòng. Backend đang giới hạn JPEG/PNG/WebP tối đa2MB/ảnh.

Backup phải giữ **cả mysql-data và media-data**. Đừng dùng `docker compose down -v` để xử lý lỗi Docker. Địa chỉ canonical của frontend Docker là `http://localhost:3001` (APP_ORIGIN cùng hostname); preview riêng mặc định `http://127.0.0.1:13006` trỏ backend8081.


## Refresh cookie theo môi trường

Backend đọc `APP_AUTH_COOKIE_SECURE` (Spring property `app.auth.cookie.secure`). Mặc định false cho HTTP local. Compose nhận `AUTH_COOKIE_SECURE` từ `.env`; `.env.example` có false. Khi browser truy cập deployment bằng HTTPS, đặt true và khởi động lại backend. Không bật true cho bản HTTP local rồi coi refresh lỗi là lỗi database.

Cookie set/clear đều HttpOnly, SameSite=Lax, Path=/api/v1/auth và cùng Secure; logout Max-Age0, login/refresh lấy TTL hiện có. Không thêm Domain. Proxy frontend đã giữ các cờ backend và có xử lý HTTPS riêng; không dùng header X-Forwarded-Proto do client gửi để tự đổi cờ backend.

Response Auth thành công đặt Cache-Control:no-store. Thay đổi này không triển khai Origin/Referer/CSRF, refresh family hoặc logout-vs-refresh atomic. Test có MockMvc secure(true) và HTTP server thật trên loopback để kiểm header; chưa có TLS/browser thật, production HTTPS vẫn cần kiểm sau deploy.

Khi xem header logout trên Tomcat, Cookie Max-Age0 có thể được xuất thành Expires trong quá khứ (không kèm literal Max-Age=0). Đó là định dạng xóa cookie của container; kiểm cùng tên/path và thời hạn đã hết, không chỉ tìm chuỗi Max-Age=0.

## Nâng cấp refresh-token family (AUTH-02.2)

Bản mới thêm cột `refresh_tokens.family_id` nullable và index `idx_refresh_user_family(user_id,family_id)` qua JPA mapping. Database ứng dụng chưa bị thay đổi bởi phiên kiểm thử; tests chỉ chạy MySQL tạm. Với cấu hình local ddl-auto=update đang dùng, khởi động backend bản mới sẽ áp dụng mapping; kiểm log khởi động/cột/index trước khi thử. Production cần migration và backup có kiểm soát, chưa có migration NOT NULL trong bước này.

Cookie từ trước nâng cấp có thể bị401 vì row chưa có family: đăng nhập lại để nhận phiên mới. Không xóa bảng/database để sửa lỗi này. Row cũ giữ lịch sử; refresh một token NULL thu hồi các token NULL active của cùng User, giữ nguyên family mới.

Logout nay đóng cả nhóm token của phiên; replay token đã rotate cũng đóng nhóm đó. Hai tab tự refresh đồng thời có thể đóng phiên do chính sách strict replay; chưa có phối hợp liên tab. Không đổi port/Compose/env của ứng dụng trong bước family. Origin/CSRF/UTC/cleanup vẫn là phần tiếp theo.

## Backend bổ sung 05/11/2026

- Coupon: Admin `/api/v1/promotions`, Guest+ `/promotions/quote`; Booking nhận promotionCode và tính lại giá server. Minimum/cap/quota/date được kiểm lại khi giữ phòng.
- User: role qua PATCH `/api/v1/users/{id}/role`, delete chỉ LOCKED không tham chiếu. Avatar qua POST/PATCH/DELETE `/api/v1/users/me/avatar`; upload multipart file, tối đa2MB JPEG/PNG/WebP, cần object storage đang chạy.
- Origin: AUTH_ALLOWED_ORIGINS là danh sách chính xác scheme/host/port, dùng cho CORS và Auth cookie POST. Postman có cookie cần thêm header Origin tương ứng, ví dụ http://localhost:3001. BFF đã chuyển Origin sau kiểm cùng nguồn.
- Thời gian token: row mới UTC/timestamps_utc=true, row cũ false giữ nguyên raw dữ liệu. AUTH_LEGACY_ZONE để trống dùng timezone JVM; khi chuyển máy/container phải chọn timezone mà dữ liệu legacy thực sự biểu diễn. Không đoán múi giờ từ nơi browser đang chạy. Không sửa giờ User/toàn bảng cũ.
- AUTH_CLEANUP_ENABLED/MEDIA_CLEANUP_ENABLED mặc định true trong Compose. Token giữ ít nhất30ngày sau expiry; media chưa dùng có grace24giờ. File đang dùng/cover/site/avatar được bảo vệ; bytes không xóa trong DB transaction. Mặc định Spring chạy local ngoài Compose chưa bật hai job nếu không set property tương ứng.
- MAIL_ENABLED=false mặc định. Để bật, cấu hình SMTP_HOST/PORT/USERNAME/PASSWORD/AUTH/STARTTLS và MAIL_FROM trong .env, không commit credential. Sau commit, email async không làm rollback đơn; đây chưa phải outbox bền vững.

Chạy `./scripts/verify-backend.ps1` kiểm bộ unit/MVC/metadata không nối DB; bộ chọn đã mở rộng cho các unit thuần Java. Test MySQL dùng runner cô lập theo whitelist, không chạy create-drop lên DB học. Fake SMTP/local gateway fixture không gửi email/tiền ra ngoài.


Payment MVP05/11: chỉ thanh toán sandbox + IPN + resume; đã bỏ querydr/refund tự động/worker/retry. REFUND_PENDING là cần xử lý, không phải đã hoàn tiền. Xem VNPAY_SANDBOX.md.


## Schema có phiên bản — phát triển/test

Mặc định hiện hữu vẫn Hibernate update, Flyway tắt để không đổi DBđang dùng. Với một database mới rỗng đã cấu hình datasource riêng, chạy backend với `--spring.profiles.active=migrations`: Flyway áp dụng V1 rồi Hibernate validate. Không bật profile này lên DBcũ chưa track; không tự bật baseline-on-migrate. V1 đã được kiểm trên MySQL8.0.45 cô lập; chưa áp dụng vào MySQL3306 của bạn. Khi sửa schema tiếp theo viết migration V2, không sửa V1 đã áp dụng. Test dùng scripts/test-inventory-local-mysql.ps1 -TestClass SchemaMigrationMySqlIntegrationTest.


## Kiểm thử kho ảnh native không Docker — 05/11

Chỉ dùng cho runtime cô lập do `scripts/start-sandbox-verification.ps1` tạo, không cấu hình DBứngdụng3306. Cần binary Windows chính thức [SeaweedFS4.52](https://github.com/seaweedfs/seaweedfs/releases/tag/4.52), giải nén vào `target/tools/seaweedfs-4.52/` hoặc truyền `-WeedPath` tới weed.exe.

Chạy PowerShell `./scripts/enable-sandbox-media.ps1`: giữ DBcôlập hiện tại, chạy S3 loopback18333 và restart đúng backend18080 với cấu hình media. Credential/data/log giữ trong run-directory dưới target, không commit. Không cần đổi frontend13006. Các cổng phụ cũng chỉ bind loopback; không đưa kho này ra Internet.

Test có ghi dữ liệu riêng: đặt `STAYNEST_E2E_WRITE=isolated`, rồi Node24 chạy `frontend/tests/media-native-live.cts` (hoặc npm run test:media-native trong frontend). Test khôi phục gallery sau khi nghiệm thu; avatar test bị gỡ, asset rời giữ theo grace cleanup. Bằng chứng `frontend/test-results/media-native-live/report.json`.

Dừng bằng `scripts/stop-sandbox-verification.ps1 -RunDirectory <run-path>`; script kiểm PID/commandline trong manifest, giữ data và không dừng DBứngdụng. Chưa thiết lập tự khởi động sau reboot. Không chạy start-sandbox mới để thay cho khôi phục run cũ.


### Mở lại runtime kiểm thử đã dừng

PowerShell `./scripts/resume-sandbox-verification.ps1` dùng run hiện hành trong `target/sandbox-verification-current.txt`, giữ nguyên MySQL datadir và kho ảnh, không initialize/seed lại DB. Cần JAR, SeaweedFS binary và frontend production đã build. Frontend standalone chạy13006 → backend18080; không khởi động lại tunnel/IPN. Nếu vừa build frontend mới, dùng `-RestartFrontend`. Script chỉ dừng PID frontend/backend khớp commandline trong manifest; PID cũ được tái sử dụng không bị dừng, cổng có process khác sẽ bị từ chối. Dừng bằng stop-sandbox-verification như trên.

Review acceptance có ghi fixture riêng: Node24 chạy `frontend/tests/stay-review-live.cts` với `STAYNEST_E2E_WRITE=isolated`. Không trỏ vào DBứngdụng hoặc suy từ fixture thành luồng thanh toán thật.


Catalog/inventory acceptance: Node24 chạy `frontend/tests/catalog-inventory-live.cts` với `STAYNEST_E2E_WRITE=isolated` (hoặc npm run test:catalog-inventory-live trong frontend). Test có tạo/sửa dữ liệu riêng qua browser/API, cuối luồng hủy booking và ngừng công bố property; không dùng DBứngdụng. Report ở frontend/test-results/catalog-inventory-live/report.json.

Trên Windows, frontend standalone đang chạy có thể khóa thư mục `.next/standalone` và làm build báoEBUSY. Dừng đúng process preview trước khi build; không xóa cưỡng bức thư mục đang chạy. Sau build dùng resume-sandbox-verification để mở lại runtime kiểm thử, giữ datadir. Không cần dừng hoặc reset MySQL/SeaweedFS để build frontend.


### IDE báo main class không nằm trên classpath

Sau khi backend chuyển vào backend/, IDE Java có thể giữ project index cũ. Không thêm backend/src/main/java/vn/staynest làm source root; Maven dùng backend/src/main/java và package vn.staynest. Cấu hình local .vscode/settings.json bật Standard Java/Maven import tự động và JDK25; launch.json chọn mainClass vn.staynest.StayNestApplication, projectName staynest-backend, cwd backend. Các file .vscode là cấu hình máy, đang gitignore.

Trong Antigravity/VS Code, bỏ popup Add to Source Path bằng Skip; Ctrl+Shift+P → Java: Clean Java Language Server Workspace → Restart and delete, đợi Maven import xong rồi chạy cấu hình StayNest Backend (Maven). Nếu IDE chưa nhận Maven, mở riêng thư mục backend/ để import pom.xml. Backend compile ngày05/11 PASS qua Maven/JDK25, log target/ide-backend-compile.log; kết quả compile không tự chứng minh IDE đã reimport hoặc DB ứng dụng đã khởi động.

Run Java chỉ chạy backend theo application.yml (mặc định8080/DB3306); frontend13006 của runtime kiểm thử vẫn dùng backend18080/DBriêng. Để test web đang hướng dẫn, dùng resume-sandbox-verification.ps1 và mở13006, không cần khởi động thêm Java bằng IDE. Không tự đổi cấu hình DB khi chỉ sửa classpath.
