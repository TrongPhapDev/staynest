# Dữ liệu demo trên backend chính

> Đã tạo ngày31/10/2026 theo yêu cầu. Dữ liệu được lưu thật qua API vào backend8080, dùng ngay ở **http://127.0.0.1:3000**. Không cần dùng bản cô lập13000 để xem bộ dữ liệu này.

## Tài khoản

Mật khẩu chung của các tài khoản **demo mới**: `DemoPass123!`

| Vai trò | Email | Dùng để |
|---|---|---|
| GUEST | demo.guest@example.test | Xem3 đơn mẫu, tìm/đặt/hủy phòng |
| PARTNER | demo.host@example.test | Quản lý nhóm cơ sởA, phòng/gói giá/tồn kho/đơn |
| ADMIN | demo.admin@example.test | Xem toàn hệ thống, duyệt hồ sơ, quản lý Partner và Policy |

Có thêm `demo.host2@example.test` (PartnerB) và `demo.guest2@example.test` (Guest thứ hai), cùng mật khẩu trên, để thử phân quyền giữa hai chủ cơ sở/hai khách. Các tài khoản, mật khẩu và role cũ của bạn không bị sửa.

Admin demo được đăng ký mới rồi bootstrap role đúng một tài khoản đó bằng helper local. Không mở endpoint public cho phép người đăng ký tự chọn ADMIN.

## Bộ dữ liệu

- **11 chỗ nghỉ public** ở Đà Lạt, Đà Nẵng, Hà Nội, Hồ Chí Minh, Vũng Tàu; tên đều bắt đầu `[DEMO]`.
- **22 loại phòng**: phòng đôi (2 người lớn+1 trẻ em), gia đình (4 người lớn+2 trẻ em).
- **44 gói giá**: linh hoạt và tiết kiệm không hoàn; có một cơ sở gói0đ để thử CONFIRMED không cần gateway.
- Lịch **45 ngày,31/10 đến hết14/12/2026**: giá thay thế vào thứ Sáu/Bảy; Homestay Nhà Bên Dốc chỉ1 phòng mỗi loại để thử thiếu tồn.
- **2 chính sách hủy** và một hồ sơ **chờ kiểm duyệt** của PartnerB (ID14 trong lượt hiện tại).
- Guest chính có đơn **#1 PENDING**, **#2 CANCELLED**, **#3 CONFIRMED giá0đ** trong lượt seed hiện tại. PENDING giữ phòng15 phút rồi có thể hết hạn theo nghiệp vụ; rerun seed không kéo dài thời hạn.

Tất cả chỗ nghỉ/địa chỉ/giá là hư cấu. Không seed payment SUCCESS hay giao dịch/refund giả. Ảnh phòng chưa có vì API File/RoomImage chưa triển khai; ảnh điểm đến trên trang chủ vẫn riêng với ảnh chỗ nghỉ.

## Thử ngay

1. Mở trang3000, tìm **Đà Lạt**, nhận **01/11/2026**, trả **03/11/2026**,2 người lớn/1 phòng: có3 chỗ nghỉ demo.
2. Đổi thành Đà Nẵng/Hà Nội/Hồ Chí Minh/Vũng Tàu: mỗi thành phố có2 chỗ nghỉ demo.
3. Chọn Homestay Nhà Bên Dốc, đổi số phòng thành2: từng loại chỉ có1, không được ghép hai loại để lách điều kiện.
4. Tìm4 người lớn+2 trẻ em/1 phòng: kiểm tra chỉ loại phòng đủ sức chứa được chọn.
5. Đăng nhập Guest chính → Đơn của tôi: xem chờ/hủy/xác nhận; gói0đ không cần gateway. Không thể check-in sớm hơn giờ/ngày backend cho phép.
6. Đăng nhập PartnerA/B: mỗi người thấy cơ sở của mình. Mở lịch, chỉnh một ngày, thử cùng ngày ở hai tab để kiểm tra409/version.
7. Đăng nhập Admin: thử duyệt/từ chối hồ sơ `[DEMO] Hồ sơ chờ duyệt — Chủ cơ sở B`.

## Chạy lại seed

`scripts/seed-demo-data.cjs` chỉ gọi localhost8080/18080; cần env `STAYNEST_SEED_ADMIN_EMAIL`, `STAYNEST_SEED_ADMIN_PASSWORD`, tùy chọn `STAYNEST_SEED_URL`. Có thể dùng chính Admin demo để chạy lại.

Script dùng manifest ID và tên, không xóa/truncate bảng; chỉ thêm ngày tồn kho còn thiếu, không ghi đè ngày đã chỉnh/đã giữ. Nếu Partner/Policy demo đã bị bạn khóa, script dừng thay vì tự kích hoạt lại. Đơn mẫu dùng key ổn định theo ngày để rerun cùng ngày không nhân đôi. Giữ `target/demo-seed/manifest-8080.json` để nhận diện dữ liệu sau khi bạn đổi tên bản ghi demo.

Kiểm chứng: tìm kiếm cả5 thành phố có kết quả từ DB; chạy lại seed bằng Admin demo không tạo trùng; Chrome3000 hiển thị3 kết quả Đà Lạt và3 đơn Guest, không pageerror. Login mới cả3 tài khoản trả đúng role và gọi API theo quyền đều200. Log, manifest và ảnh ở `target/demo-seed/`.
