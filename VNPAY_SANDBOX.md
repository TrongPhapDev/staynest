# VNPAY sandbox — phạm vi MVP

StayNest chỉ phát triển và kiểm thử bằng merchant/thẻ sandbox, không tiền thật.

## Luồng được hỗ trợ

1. Booking PENDING giữ phòng15phút; server chốt giá và số tiền.
2. POST /api/v1/payments tạo attempt và URL sandbox có HMAC-SHA512.
3. VNPAY gọi GET /api/v1/payments/callback/vnpay; server kiểm chữ ký, merchant, reference, amount và trạng thái.
4. Kết quả hợp lệ, đúng hạn: Payment SUCCESS và Booking CONFIRMED trong transaction. IPN lặp không trừ tồn kho hay xác nhận lại.
5. Return URL chỉ hiển thị kết quả lấy từ backend; không tự tin query string của trình duyệt.
6. Attempt PENDING có thể tiếp tục qua POST /api/v1/payments/booking/{bookingId}/resume.

## Cấu hình và chạy local

.env riêng giữ VNPAY_ENABLED=true, VNPAY_TERMINAL, VNPAY_SECRET; không commit secret. Script scripts/start-local-sandbox.ps1 đọc merchant và chạy backend JAR trực tiếp. Backend dùng MySQL native theo cấu hình datasource hiện có; không cần Docker để test VNPAY.

IPN cần HTTPS công khai: chạy scripts/vnpay-ipn-proxy.cjs với VNPAY_IPN_BACKEND trỏ đúng cổng Java loopback, rồi tunnel tới proxy18081. Chỉ công khai GET đúng endpoint callback. Lưu URL tunnel + /api/v1/payments/callback/vnpay tại VNPAY SIT → Cấu hình IPN URL. Quick Tunnel đổi tên phải cập nhật lại. Giữ Java/proxy/tunnel chạy trong lúc thanh toán.

## Hoàn tiền nằm ngoài MVP

Đã gỡ API merchant querydr/refund, Admin reconcile/refund-retry, worker/backoff gửi hoàn tiền và nút retry. Không có cấu hình để vô tình bật các phần này.

Hủy đơn đã trả tiền, thanh toán trùng hoặc tiền đến muộn vẫn ghi REFUND_PENDING, refundAmount, refundReason, refundRef theo nghiệp vụ và giữ lịch sử. Trạng thái này nghĩa là **cần xử lý hoàn tiền**, không chứng minh tiền đã hoàn. Không có thao tác MVP tự chuyển sang REFUNDED. Các cột/trạng thái lịch sử REFUNDED/REFUND_FAILED vẫn giữ để không mất dữ liệu cũ; stats đọc lịch sử như trước.

Tích hợp hoàn tiền tự động là backlog, không phải điều kiện hoàn thành MVP. Email merchant sandbox hiện có đủ để test thanh toán/IPN; không yêu cầu xin thêm quyền hay merchant production.

## Kiểm thử

Giữ các test ký URL/callback, duplicate, sai amount/signature, resume, expiry, cancellation và late/duplicate payment tạo yêu cầu cần hoàn. Test dispatch/query/refund tự động đã bỏ cùng feature; không tính số PASS lịch sử của chúng vào bản hiện tại. Bằng chứng mới: target/payment-mvp-tests.log và target/payment-mvp-mysql.log. Không lấy unit/mock làm bằng chứng giao dịch sandbox mới thành công.

Giao thức: https://sandbox.vnpayment.vn/apis/docs/thanh-toan-pay/pay.html


## Môi trường nghiệm thu riêng không Docker

`scripts/start-sandbox-verification.ps1` tạo datadir/port MySQL riêng và schema staynest_sandbox_verify, chạy JAR bằng dev,migrations và bind127.0.0.1. Không dùng DB3306 hay xóa/tự migrate dữ liệu app. User mẫu của DatabaseSeeder chỉ trong môi trườngdev/test. Chạy frontend trỏ backend riêng, proxycallback và cloudflared với endpoint sandbox; cần cập nhật IPN URL mới tại SIT trước hoàn tất thẻtest.

`scripts/stop-sandbox-verification.ps1 -RunDirectory <đường dẫn run>` chỉ dừng PID/commandline đúng manifest, MySQL shutdown sạch; giữ logs/datadir, không xóa volume/file app. PowerShellsyntax đã kiểm; startup đã chạy thành công V1+validate và tạo catalog quaAPI.

05/11: browser đã tới NCBTest cho Booking1/Payment1,10000VND trong DBriêng; chưa hoàn tất/nhậnIPN. Chờ user lưu IPN mới theo async question. Hồ sơ acceptance ở target/sandbox-live-61699f55f19a/acceptance.json; không lấy màn hình nhập thẻ làm bằng chứng SUCCESS. Đơn hết15phút phải tạo mới, không sửaSQLhayTTL.


## Kết quả cuối05/11 — PASS

Các ghi chú đang chờ ở trên là lịch sử. User đã cập nhật IPN và xác nhận điều khoản. Lượt thẻ NCB/OTP mẫu hoàn tất trên sandbox, Return hiện “Đơn đã xác nhận thanh toán”.

- Booking1 hết hạn bình thường; không kéoTTL hoặc sửaSQL.
- Booking2: CONFIRMED, total10000VND, confirmed_payment_id2, expires_atNULL.
- Payment2: SUCCESS, amount10000VND, transaction_ref15726517.
- Inventory3phòng, còn2; IPN không trừ lần nữa.
- DB đã ghi nhận CONFIRMED trước khi diagnostic gọi lạicallback, chứng minh luồng serverIPN đã xử lý; Returnpage chỉ đọc trạng thái.
- Gọi lặp payload VNPAY đã ký trả02; sửaamount nhưng giữ chữ ký trả97; payment/booking/stock giữ nguyên.

Evidence target/sandbox-live-61699f55f19a/acceptance.json. Bằng chứng chỉ cho môi trường kiểm thử riêng, không phải DBứng dụng cũ/production. Không querydr/refund tự động, không Docker, không commitpush. Môi trường Java/MySQLnative/Next/proxy/tunnel đang giữ để xem đơn; stop bằng stop-sandbox-verification.ps1 với runpath này nếu không dùng nữa. QuickTunnel khi đổi tên phải cập nhậtSIT.
