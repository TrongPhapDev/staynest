# VNPAY sandbox

StayNest tạo URL thanh toán sandbox và nhận GET IPN tại `/api/v1/payments/callback/vnpay`. Không sử dụng adapter này cho thanh toán thật.

## Cấu hình local

Trong `.env` (không commit): đặt `VNPAY_ENABLED=true`, `VNPAY_TERMINAL` và `VNPAY_SECRET` theo email merchant sandbox. Compose chuyển các giá trị này vào backend. Chạy lại `docker compose up --build -d backend` sau khi sửa code/cấu hình.

Return URL mặc định là `http://localhost:3001/payment/return?bookingId=...`; chỉ trình duyệt của người test dùng URL này. Trang Return đọc Booking/Payment từ API, không dùng query `vnp_ResponseCode` để xác nhận đơn.

IPN cần URL HTTPS công khai. Chạy `node scripts/vnpay-ipn-proxy.cjs`, sau đó mở tunnel tới `http://127.0.0.1:18081` và cấu hình URL nhận được + `/api/v1/payments/callback/vnpay` trong **VNPAY gateway SIT Testing → Cấu hình IPN URL → Sửa → Cập nhật**. Proxy chỉ cho phép GET đúng path này, không công khai các API khác. Không mở tunnel thẳng vào backend.

Quick Tunnel đổi URL khi khởi động lại; phải cập nhật lại SIT. Muốn dùng lâu dài cần tên miền/tunnel hoặc môi trường deploy ổn định. Giữ cả Docker, proxy và tunnel chạy khi kiểm thử.

## Luồng và giới hạn

1. API tạo payment attempt, commit reference/số tiền trước khi gọi adapter.
2. Adapter tạo URL HMAC-SHA512 từ số tiền DB nhân100, VND, reference và hạn giữ phòng; chưa xác nhận đã nhận tiền.
3. VNPAY gọi IPN. Backend kiểm chữ ký, terminal, tham số trùng, amount và kết quả hai mã response/status trước khi gọi lõi transaction.
4. Lõi khóa Booking/payment, xử lý expiry và replay; callback trùng không trừ kho hoặc xác nhận lại.
5. IPN trả JSON theo giao thức VNPAY: 00 cập nhật, 02 đã xử lý, 01 không thấy reference, 04 amount sai, 97 chữ ký/fields sai, 99 lỗi xử lý có thể retry.

Hiện chỉ tích hợp **khởi tạo thanh toán + IPN sandbox**. Chưa có VNPAY query/reconciliation API hoặc chuyển tiền refund thật. Late/duplicate payment vẫn được lõi đưa vào hàng đợi hoàn tiền; không coi REFUND_PENDING là đã hoàn tiền.

## Bằng chứng local 02/11/2026

- 374 unit/MVC PASS, gồm 7 ca adapter/ACK mới; mock không chứng minh ngân hàng đã gửi IPN.
- Giao dịch thẻ NCB test được VNPAY xử lý: Booking5 CONFIRMED, Payment2 SUCCESS450000VND, acceptedPaymentId2. Server nhận IPN thật qua tunnel, không set status bằng SQL.
- Gửi lại query đã ký thật trả02; sửa amount nhưng giữ chữ ký trả97; đơn vẫn CONFIRMED.
- Docker kiểm thêm idempotency đặt đơn, wrong owner404, giảm kho một lần và hủy lặp không hoàn kho hai lần. Guest/Partner/Admin đăng nhập và dashboard qua frontend Docker PASS.

Log và response chi tiết lưu riêng trong target/structure03, không commit session URL/token/merchant secret. Tài liệu giao thức: [VNPAY Payment](https://sandbox.vnpayment.vn/apis/docs/thanh-toan-pay/pay.html).
