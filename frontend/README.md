# StayNest frontend

Footer có Trợ giúp/FAQ tại `/help`, Giới thiệu tại `/about` và các link đặt/hủy/thanh toán/điểm đến/tài khoản đang dùng được. `pnpm test:footer` kiểm18link,12FAQ và responsive; [UX-04](../GTcode/ux04_essential_footer.md).

Home có city tabs tải dữ liệu thật;5 thẻ điểm đến dẫn tới `/destinations/[slug]` với form chọn sẵn thành phố. [UX-03](../GTcode/ux03_home_click_interactions.md) có ma trận sau click/đề xuất nhỏ. Chạy `pnpm test:home` để kiểm từng nhóm tương tác.

Khảo sát theo luồng và trang return đối chiếu API: [UX-02](../GTcode/ux02_agoda_flow_audit.md). Test mới: `pnpm test:journey`. REA ghi trạng thái sau thao tác Playwright; `capture-browser-scenario` bị lỗi thực thi trong phiên này. Không có nghiệm thu giao dịch Agoda hay gateway thật.

Next.js 16.4.3 · React 19 · TypeScript · CSS thuần. Spring Boot ở thư mục gốc vẫn phụ trách nghiệp vụ, phân quyền và database.

## Chạy dự án

Dùng Node.js 24 và pnpm. Nếu máy chưa có pnpm: `npm install -g pnpm@11.25.0`.

```sh
cd frontend
pnpm install --frozen-lockfile
pnpm dev
```

Mở http://127.0.0.1:3000. Backend mặc định http://127.0.0.1:8080. Copy `.env.example` thành `.env.local` nếu cần đổi `STAYNEST_API_URL`; khởi động lại Next sau khi đổi env.

```sh
pnpm typecheck
pnpm build
pnpm start
```

Production cần HTTPS và `APP_ORIGIN` bằng chính xác origin công khai của frontend. Không đặt JWT secret hoặc credential gateway trong biến `NEXT_PUBLIC_*`.

Bộ dữ liệu demo trên backend chính8080 và ba tài khoản Guest/Partner/Admin: xem [DEMO_DATA.md](DEMO_DATA.md). Đã tạo11 chỗ nghỉ,22 loại phòng,44 gói giá và lịch đến hết14/12/2026; dùng trực tiếp trên frontend3000.

## Các màn hình đã nối API

| Người dùng | Đường dẫn | Chức năng |
|---|---|---|
| Công khai | `/`, `/search` | Điểm đến/ngày/khách/phòng, loại chỗ nghỉ, filter, giá tổng, pagination, loading/empty/error |
| Công khai | `/properties/[id]` | Mô tả/vị trí, phòng/gói giá phân trang, kiểm từng đêm và sức chứa, chọn gói |
| Tài khoản | `/login`, `/register`, `/account` | Đăng nhập/đăng ký, refresh cookie, quyền, thông tin tài khoản, đăng xuất |
| Khách | `/checkout` | Liên hệ, tạo đơn, stable Idempotency-Key khi retry, không tin tổng tiền client |
| Khách | `/bookings`, `/bookings/[id]` | Danh sách/lọc/phân trang, giá snapshot từng đêm, countdown, hủy, payment/refund history, polling |
| Khách | `/payment/return` | Hướng dẫn đối chiếu trạng thái đơn, không xác nhận tiền từ query URL |
| Partner/Admin | `/partner`, `/partner/properties/[id]` | Tạo/sửa cơ sở, gửi duyệt/ngừng/xóa bản nháp; CRUD phòng/gói giá theo quyền |
| Partner/Admin | `/partner/inventory` | Lịch 7/14/30/90 ngày, bulk edit có expectedVersion, reserved/available và xử lý409 |
| Partner/Admin | `/partner/bookings` | Đơn theo cơ sở; check-in, complete, no-show trong chi tiết đơn khi có quyền |
| Admin | `/admin` | Thống kê tiền/trạng thái từ backend, khoảng thời gian theo giờ Việt Nam |
| Admin | `/admin/partners`, `/admin/properties`, `/admin/policies`, `/admin/bookings` | Partner lifecycle, duyệt/từ chối có lý do, policy CRUD, toàn bộ đơn và retry refund trong detail |
| Công khai | `/image-credits` | Tác giả, nguồn, giấy phép ảnh điểm đến |

Các nút ghi dữ liệu gọi Spring thật; mock chỉ có trong tests. Refresh token là HttpOnly cookie, access token chỉ nằm trong bộ nhớ tab. Không lưu password/token trong localStorage/sessionStorage. sessionStorage chỉ lưu hash/key của thao tác đặt phòng/thanh toán để tránh tạo trùng.

`/api/v1/[...path]` là proxy có danh sách API cho phép, timeout, kiểm Origin cho mutation, giữ cookie auth/Idempotency-Key, lọc lỗi500. Hai public route nhỏ `/api/properties` và `/api/room-options` ghép dữ liệu đọc cho trang chi tiết. Không có giá/tồn kho giả khi backend lỗi.

## Giới hạn theo backend hiện tại

- Gateway registry chưa được người dùng cấu hình: UI khởi tạo và đối chiếu qua API đã có, nhưng chưa nghiệm thu một lần thanh toán/refund thành công qua nhà cung cấp thật. Không dựng callback hay đánh dấu đã trả tiền ở client.
- Backend chưa có File/RoomImage, Review, Promotion, User management API: chưa upload/gallery ảnh khách sạn, gửi review, coupon, đổi hồ sơ/khóa user qua UI. Không thêm nút giả cho các chức năng chưa có API.
- `referenceNightlyPrice` là giá tham khảo, khác tổng chính thức trên BookingResponse. Search/chọn gói chưa giữ phòng.
- Single-flight áp dụng trong một tab; chưa điều phối refresh giữa nhiều tab, family replay hay hardening đầy đủ của backend Auth.
- Chưa deployment production, load test, kiểm Safari/iOS thật hoặc bảo đảm trải nghiệm ngang toàn bộ Agoda.

## Kiểm thử

Cần Chrome. Chạy server trước, sau đó trong `frontend`:

```sh
pnpm test:browser
pnpm test:detail
pnpm test:workflows
pnpm test:ux
pnpm test:journey
```

Các script dùng fixture chặn response trong browser riêng, không seed DB học. 31/10/2026:8 nhóm home/search,7 nhóm detail,18 nhóm workflow PASS; ảnh/log ở `test-results` (gitignored). Test không chỉ chụp ảnh: có assert query, payload/key retry,401 đến trễ, quyền, inventory version409, check-in/complete/no-show và mobile.

Nghiệm thu thật còn có **14 nhóm luồng** xuyên Next → Spring → MySQL8.0.45 cô lập PASS, gồm tạo catalog, đăng ký/refresh/logout, tìm phòng700.000đ/2 đêm, giữ kho, hủy/hoàn kho, xung đột version, lỗi gateway chưa cấu hình và REA kiểm lại Admin. Nhóm MVC/security liên quan **96 tests PASS**, không datasource.

Bằng chứng của phiên: `../target/frontend-complete-2026-10-31/`. Script live chỉ cho phép opt-in và cổng riêng18080/13000. `scripts/start-frontend-verification.ps1` ở gốc chạy MySQL native với datadir/port riêng, dùng classes Maven profile `isolated-verification`, cần backend IDE đang chạy để lấy runtime classpath. Đây là helper của môi trường máy hiện tại, có đường dẫn Node/Java/MySQL cụ thể; không phải yêu cầu deploy ứng dụng.

Dừng đúng môi trường nghiệm thu bằng `scripts/stop-frontend-verification.ps1 -RunDirectory <run-dir>`; helper kiểm prefix/command line trước khi dừng process, không dừng service MySQL hay backend chính. Manifest và thư mục hiện tại ghi trong `target/frontend-complete-2026-10-31/live-run-path.txt`. Không chạy live test vào backend8080/database đang học.

## Tham khảo giao diện bằng REA

Đã dùng CLI [rea-agents6.8.0](https://github.com/morluto/rea) khảo sát DOM/accessibility/viewport Agoda tiếng Việt rồi viết lại bằng StayNest. Evidence Agoda: `../target/rea-agoda-2026-10-31/`. Đã dùng REA khảo sát lại UI local và Admin thật trong nghiệm thu; ảnh/evidence cuối ở `test-results/rea-admin*`. REA không phải dependency chạy app và không sao chép toàn bộ logic Agoda.

Ảnh năm điểm đến Việt Nam từ Wikimedia Commons, tác giả/giấy phép trong `lib/image-credits.json` và trang `/image-credits`; ảnh hero/banner từ Unsplash. Ảnh phong cảnh không phải ảnh chỗ nghỉ trong database. Font Be Vietnam Pro có fallback Arial khi offline.

Bài giải thích thiết kế: `../GTcode/ui03_frontend_workflows.md`; hai bài UI-02.1/.2 giữ bằng chứng lịch sử của các bước đầu.

Cải thiện UI-04 sau khảo sát REA: `../GTcode/ui04_rea_ux_refinement.md`. Bổ sung lịch2tháng, gợi ý điểm đến bằng bàn phím, mobile filter/chip, tiến trình đặt phòng và checkout loading/error. Evidence mới `test-results/ux-refinement/`, `test-results/ux-live/`, `../target/rea-ux-2026-10-31/`. `tests/ux-live.cts` dành riêng bộ demo local3000/3001, chỉ đọc catalog/chọn gói và login, không gửi tạo đơn.
