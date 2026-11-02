# Xem và sử dụng bản frontend

## Hai địa chỉ local hiện tại

- **http://127.0.0.1:3000**: frontend nối backend bạn chạy ở8080. Đã bổ sung11 chỗ nghỉ demo và tài khoản GUEST/PARTNER/ADMIN ngày31/10 theo yêu cầu; xem [dữ liệu và tài khoản test](DEMO_DATA.md). Dữ liệu cũ được giữ nguyên.
- **http://127.0.0.1:13000**: cùng frontend, nối backend18080 và MySQL **cô lập** có dữ liệu nghiệm thu. Đây là dữ liệu test riêng, không phải DB học. Các process được giữ để bạn xem thử; sau khi khởi động lại máy cần chạy lại helper nếu muốn dùng môi trường này.

Trong bản cô lập13000, các tài khoản dev do DatabaseSeeder tạo:

| Vai trò | Email | Mật khẩu dev |
|---|---|---|
| Khách | guest@staynest.vn | Password123! |
| Partner | partner@staynest.vn | Password123! |
| Admin | admin@staynest.vn | Password123! |

Những tài khoản này **chỉ bảo đảm tồn tại trong DB cô lập**, không ghi vào DB chính. Tìm Đà Lạt, nhận phòng01/11/2026 và trả phòng03/11/2026 để xem catalog đã nghiệm thu. Sau các ngày đó cần chỉnh/mở lịch mới ở Partner; không giả phòng trống cho ngày chưa có inventory.

## Đi qua ba vai trò

1. Khách: trang chủ → tìm kiếm → mở chỗ nghỉ → xem/chọn gói → nhập liên hệ → tạo đơn → xem tổng tiền/giá từng đêm → hủy và xem trạng thái.
2. Partner: menu tài khoản → Quản lý cơ sở → tạo/sửa phòng/gói, vào Lịch tồn kho, chọn cơ sở/phòng, sửa ngày và lưu. Đơn của cơ sở dẫn tới check-in/complete/no-show, backend kiểm lại thời điểm và owner.
3. Admin: menu → Quản trị hệ thống → Đối tác, Kiểm duyệt chỗ nghỉ, Chính sách hủy, Tất cả đơn và thống kê. Lý do từ chối và lý do hủy là input thật gửi API.

Payment init/history/return UI đã nối. Gateway sandbox chưa cấu hình nên hiện503 an toàn; chưa thể xác nhận tiền hoặc hoàn tiền thật. Promotion/Review/File/User management cũng còn thiếu backend API, không phải các thao tác đã hoạt động trong bản này. Helper nghiệm thu tắt scheduler để test ổn định, không dùng nó làm cấu hình production.

## Kiểm chứng và đọc code

**UX-03 home31/10:**5 tab thành phố đọc API,5 city landing và5 loại chỗ nghỉ có caption/filter thật. Build/TS;6 home+8 smoke+6 live nhóm PASS. Guide `../GTcode/ux03_home_click_interactions.md`, ảnh/log `test-results/home-interactions/`. Không thêm day-use/flights/đa tiền tệ.

**UX-02 bổ sung31/10:** đã khảo sát theo luồng tới checkout Agoda, giữ ma trận quan sát/giới hạn tại `../GTcode/ux02_agoda_flow_audit.md`. Production3000 có policy trước tạo đơn, guard chuyến đi trong URL, lọc nhanh đơn, giải thích trạng thái/hủy và return đối chiếu API có retry/poll hữu hạn. Build/TS PASS;18 workflow+7 UX hồi quy;10 journey mới +5 live trên production PASS. Không tin querysuccess, không fake giao dịch. Evidence `test-results/booking-journey/`, `test-results/ux-live/`. Gateway/gallery/review/coupon/User API vẫn là backlog.

**UI-04 bổ sung31/10:** bản production3000 đã cập nhật lịch2tháng, gợi ý thành phố không dấu/phím, bộ lọc mobile/chip, tóm tắt chuyến đi, CTA chọn phòng, tiến trình đặt phòng, footer/FAQ và cải thiện menu/password/loading. Build+TypeScript PASS;33 nhóm hồi quy,7 nhóm UX mới PASS;4 nhóm live Guest/Partner/Admin/search→detail→checkout chạy lại trên production3000 PASS, không gửi booking. REA đã khảo sát lại Agoda home/property (search trả lỗi) và Admin StayNest thật. Bài `../GTcode/ui04_rea_ux_refinement.md`, ảnh/log `test-results/ux-refinement/`, `test-results/ux-live/`. Server preview3001 chỉ dành kiểm tra và được dọn sau khi chuyển bản production.

Build/TypeScript PASS;96 MVC/security PASS;8 nhóm home/search,7 nhóm detail,18 nhóm workflow fixture và14 nhóm live MySQL8.0.45 cô lập PASS. REA đã khảo sát Agoda và kiểm lại Admin thật. Chi tiết trong `../GTcode/ui03_frontend_workflows.md`, lệnh chạy ở `README.md`, log phiên ở `../target/frontend-complete-2026-10-31/`.

Không push Git trong phiên này. Phiên hoàn thiện frontend trước đó chỉ seed DB cô lập. Sau đó, theo yêu cầu tạo data fake ngày31/10, đã bổ sung dữ liệu demo vào backend chính8080 qua API và bootstrap một Admin demo mới bằng helper local; không reset bảng hay đổi tài khoản cũ. Bằng chứng lượt này ở `../target/demo-seed/`.

Để dừng riêng môi trường cô lập13000: `scripts/stop-frontend-verification.ps1 -RunDirectory <thư mục trong target/frontend-complete-2026-10-31/live-run-path.txt>` từ gốc project.
