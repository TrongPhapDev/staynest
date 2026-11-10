USE staynest;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
DELETE FROM reviews WHERE id >= 50;
DELETE FROM payments WHERE id >= 100;
DELETE FROM booking_policy_snapshots WHERE id >= 100;
DELETE FROM booking_details WHERE id >= 1000;
DELETE FROM bookings WHERE id >= 100;

INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    101, 6, 3, '2026-11-07', '2026-11-09',
    '2026-11-07 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 0, 'Khách Du Lịch Demo',
    'demo.guest@example.test', '0901234567', 900000, 0, 900000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b101-0', 'c5d0f5f5f96c80e6699393e5adbc12009e3bd7b4f890c9aa4c9baeccbd2d260d',
    101, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1001, 101, 1, 1, '2026-11-07', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1002, 101, 1, 1, '2026-11-08', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    101, 101, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    101, 101, 900000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-101', 'pay-key-101', 'fe5d6b9d82cf0309a22e61fe41b2f04463d3d6c9a0a29a80e92d89e6b806cae4', 'VNPAY95822412', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    102, 7, 3, '2026-11-07', '2026-11-10',
    '2026-11-07 14:00:00.000000', '2026-11-10 12:00:00.000000', 4, 1, 'Khách Thứ Hai Demo',
    'demo.guest2@example.test', '0909876543', 2700000, 0, 2700000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b102-1', 'ce564430a5fb1fbd1bdf4d69b3aee331c6735728a84ae71093bae5b1b0c9827c',
    102, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1003, 102, 2, 3, '2026-11-07', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1004, 102, 2, 3, '2026-11-08', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1005, 102, 2, 3, '2026-11-09', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    102, 102, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    102, 102, 2700000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-102', 'pay-key-102', '121d8e0f42f38d1f39083461a1161eeeb01694d36628a8c83c75cbf403b8dd3a', 'VNPAY24942603', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    103, 9, 3, '2026-11-07', '2026-11-08',
    '2026-11-07 14:00:00.000000', '2026-11-08 12:00:00.000000', 1, 0, 'Nguyễn Hoàng Long',
    'long.nguyen@example.test', '0903123456', 450000, 0, 450000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b103-2', 'e4a4e48e52bae7399910e3bbbaeef7e1b0814368a136a3ab9116709201726920',
    103, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1006, 103, 1, 1, '2026-11-07', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    103, 103, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    103, 103, 450000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-103', 'pay-key-103', 'b42b55a513b4a8f3d9029e034dfdd9f1e38e22ca4342a6a8a90a14bb322a0460', 'VNPAY13356886', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    104, 10, 3, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 2, 0, 'Trần Thu Hà',
    'ha.tran@example.test', '0912987654', 1800000, 0, 1800000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b104-3', 'ce1d961c319e4e5fe0f54882d0bc5b3f7e5f9fa60a411c399159756f75dcf6f8',
    104, NULL, NULL, '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1007, 104, 2, 3, '2026-11-05', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1008, 104, 2, 3, '2026-11-06', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-06';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    104, 104, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    104, 104, 1800000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-104', 'pay-key-104', '4ad342cd1ae5443c0d0140ce5b4baef86815a3ac86ef35b618718d0c602a73e7', 'VNPAY46913810', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    105, 11, 3, '2026-11-06', '2026-11-09',
    '2026-11-06 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 1, 'Lê Anh Tuấn',
    'tuan.le@example.test', '0988776655', 1350000, 0, 1350000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b105-4', '654dc4788b3d32c0329491ff14f7efcda50557917c6475e1fe6c369262174645',
    105, NULL, NULL, '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1009, 105, 1, 1, '2026-11-06', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1010, 105, 1, 1, '2026-11-07', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1011, 105, 1, 1, '2026-11-08', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    105, 105, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-05 14:00:00.000000', 50.00, b'1', '2026-11-01 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    105, 105, 1350000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-01 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-105', 'pay-key-105', '9e944e53bc729631790aaa70270f24545d43a990aacb43c0ccf2019c4ef87642', 'VNPAY42868828', '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    106, 12, 3, '2026-11-04', '2026-11-08',
    '2026-11-04 14:00:00.000000', '2026-11-08 12:00:00.000000', 3, 0, 'Phạm Quỳnh Anh',
    'quynhanh.pham@example.test', '0934567890', 3600000, 0, 3600000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b106-5', '8f6343a050738b1fcaf8e630a28a5d5d5d5944df42525cc27e79ef9b1ee629a4',
    106, NULL, NULL, '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1012, 106, 2, 3, '2026-11-04', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-04';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1013, 106, 2, 3, '2026-11-05', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1014, 106, 2, 3, '2026-11-06', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1015, 106, 2, 3, '2026-11-07', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    106, 106, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    106, 106, 3600000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-30 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-106', 'pay-key-106', '760921af04a3a5799c78fca55cab8e295434a584b6081c60e187e104c822546d', 'VNPAY39958838', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    107, 13, 3, '2026-11-08', '2026-11-10',
    '2026-11-08 14:00:00.000000', '2026-11-10 12:00:00.000000', 2, 0, 'Đặng Quốc Huy',
    'huy.dang@example.test', '0977112233', 900000, 0, 900000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b107-6', '42c16b4e57a8c58bf330f7f59be09e6eeeddb68dfabd71c5ae820d9d70b09415',
    107, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1016, 107, 1, 1, '2026-11-08', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1017, 107, 1, 1, '2026-11-09', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    107, 107, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-07 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    107, 107, 900000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-107', 'pay-key-107', '1f7afd181f92822fcc4803ac508964d20f54b224ccfbc294360fb7c55f6e7013', 'VNPAY28728463', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    108, 14, 3, '2026-11-09', '2026-11-12',
    '2026-11-09 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 2, 'Bùi Mai Phương',
    'phuong.bui@example.test', '0966334455', 2700000, 0, 2700000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b108-7', '43f0a9e3062289eaded901c265fea0c366566647ee8a1d2dd6e2739cf5af1b5d',
    108, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1018, 108, 2, 3, '2026-11-09', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-09';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1019, 108, 2, 3, '2026-11-10', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-10';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1020, 108, 2, 3, '2026-11-11', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-11';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    108, 108, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-08 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    108, 108, 2700000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-108', 'pay-key-108', 'c1327796fc25b05c38d47347effde33fcfb416a61c8cce90e02a7ac96af1a863', 'VNPAY23756669', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    109, 15, 3, '2026-11-11', '2026-11-14',
    '2026-11-11 14:00:00.000000', '2026-11-14 12:00:00.000000', 2, 0, 'Võ Thành Trung',
    'trung.vo@example.test', '0944889900', 1350000, 0, 1350000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b109-8', '86b1c76d5ce3f89b063ba5b1108ad195453594ff170fbcb5674f920b36e285c4',
    109, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1021, 109, 1, 1, '2026-11-11', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-11';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1022, 109, 1, 1, '2026-11-12', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-12';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1023, 109, 1, 1, '2026-11-13', 1, 450000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 1 AND stay_date = '2026-11-13';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    109, 109, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-10 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    109, 109, 1350000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-109', 'pay-key-109', '080fce317a40150b73a674241458e99c48a4e7d2fe5138b5a23742a74e879e6d', 'VNPAY83197857', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    110, 16, 3, '2026-11-14', '2026-11-17',
    '2026-11-14 14:00:00.000000', '2026-11-17 12:00:00.000000', 4, 1, 'Đỗ Bích Ngọc',
    'ngoc.do@example.test', '0911224466', 2700000, 0, 2700000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b110-9', '1e8b0ae45760bfa5f3f086475770705a520bb3c37c260fe5a647c783a35de47d',
    110, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1024, 110, 2, 3, '2026-11-14', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-14';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1025, 110, 2, 3, '2026-11-15', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-15';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1026, 110, 2, 3, '2026-11-16', 1, 900000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 2 AND stay_date = '2026-11-16';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    110, 110, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-13 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    110, 110, 2700000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-110', 'pay-key-110', '15c609303a1064b2c1252f31ad4ef7abfdfbece03d02b4ce0872585acc496b85', 'VNPAY21668732', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    111, 17, 3, '2026-10-28', '2026-10-31',
    '2026-10-28 14:00:00.000000', '2026-10-31 12:00:00.000000', 2, 0, 'Hoàng Khánh Duy',
    'duy.hoang@example.test', '0922334455', 1350000, 0, 1350000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b111-10', '34096c011cb4d015d516c0176d0ba2606ca1a93d1e054af84234770ddde971ae',
    111, NULL, NULL, '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1027, 111, 1, 1, '2026-10-28', 1, 450000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1028, 111, 1, 1, '2026-10-29', 1, 450000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1029, 111, 1, 1, '2026-10-30', 1, 450000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    111, 111, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-27 14:00:00.000000', 50.00, b'1', '2026-10-23 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    111, 111, 1350000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-23 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-111', 'pay-key-111', 'e1055255b2efff361feeead4e6e6636a3e1709a2e2f720965ba2cfd663a3c287', 'VNPAY89254563', '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    51, 111, 3, 5, 'Dịch vụ tốt, thủ tục nhận phòng nhanh gọn. Điểm 10 cho sự chu đáo và thân thiện của chủ nhà.', '2026-11-01 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    112, 18, 3, '2026-10-31', '2026-11-03',
    '2026-10-31 14:00:00.000000', '2026-11-03 12:00:00.000000', 2, 1, 'Nguyễn Tuyết Lan',
    'lan.nguyen@example.test', '0933445566', 2700000, 0, 2700000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b112-11', '6568a1cc309ada9c87f8d4ba9c5ea3503191e4ab4ec6f8acd3c0f276fc0895f9',
    112, NULL, NULL, '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1030, 112, 2, 3, '2026-10-31', 1, 900000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1031, 112, 2, 3, '2026-11-01', 1, 900000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1032, 112, 2, 3, '2026-11-02', 1, 900000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    112, 112, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-30 14:00:00.000000', 50.00, b'1', '2026-10-26 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    112, 112, 2700000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-26 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-112', 'pay-key-112', '6d8e92da9d78279e614552f1ffcad1e0f112fa7945c6e27a54aa3169cd59ff1b', 'VNPAY14265799', '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    52, 112, 3, 5, 'Chỗ nghỉ rất đẹp, không gian yên tĩnh và trong lành. Nhân viên hỗ trợ nhiệt tình, phòng sạch sẽ đầy đủ tiện nghi.', '2026-11-04 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    113, 6, 3, '2026-11-02', '2026-11-05',
    '2026-11-02 14:00:00.000000', '2026-11-05 12:00:00.000000', 3, 0, 'Khách Du Lịch Demo',
    'demo.guest@example.test', '0901234567', 1350000, 0, 1350000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b113-12', '3f25ed280e676e16aafef5b37c3654bf0fbddae5e8f533b4d4d0d8d4498483fd',
    113, NULL, NULL, '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1033, 113, 1, 1, '2026-11-02', 1, 450000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1034, 113, 1, 1, '2026-11-03', 1, 450000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1035, 113, 1, 1, '2026-11-04', 1, 450000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    113, 113, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-01 14:00:00.000000', 50.00, b'1', '2026-10-28 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    113, 113, 1350000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-28 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-113', 'pay-key-113', 'a61196e8eb0529d240f4db3f13d5c5fee313aa70999ba038d7a72c4d2100d305', 'VNPAY22575562', '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    53, 113, 3, 5, 'Vị trí tuyệt vời, gần trung tâm và các điểm tham quan. Bữa sáng ngon miệng, nhất định sẽ quay lại lần sau!', '2026-11-06 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    114, 7, 3, '2026-11-10', '2026-11-12',
    '2026-11-10 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 0, 'Khách Thứ Hai Demo',
    'demo.guest2@example.test', '0909876543', 1800000, 0, 1800000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b114-13', 'f845707e691371bc134a716dc867f2211d30601031e37d738f6bf2f4a51b5342',
    114, '2026-11-06 10:00:00.000000', 'Khách bận lịch công tác đột xuất', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1036, 114, 2, 3, '2026-11-10', 1, 900000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1037, 114, 2, 3, '2026-11-11', 1, 900000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    114, 114, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-09 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    114, 114, 1800000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-11-05 08:30:00.000000', 1800000, 'GUEST_CANCELLATION', 'REFUND-114', '2026-11-07 10:05:00.000000',
    'REQ-PAY-114', 'pay-key-114', '3bf1cb9b19df390a42a29495be0815287186b692eafd533d1dd1f12803c44ffb', 'VNPAY41227216', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    115, 9, 3, '2026-11-04', '2026-11-06',
    '2026-11-04 14:00:00.000000', '2026-11-06 12:00:00.000000', 2, 1, 'Nguyễn Hoàng Long',
    'long.nguyen@example.test', '0903123456', 900000, 0, 900000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b115-14', '09c17d1e58f45608f87dee246993d0ee9f859ebb7cc86565d9e9ae7371d54eaf',
    115, '2026-11-06 10:00:00.000000', 'Thời tiết chuyển mưa bão, xin dời ngày', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1038, 115, 1, 1, '2026-11-04', 1, 450000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1039, 115, 1, 1, '2026-11-05', 1, 450000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    115, 115, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    115, 115, 900000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-10-30 08:30:00.000000', 900000, 'GUEST_CANCELLATION', 'REFUND-115', '2026-11-07 10:05:00.000000',
    'REQ-PAY-115', 'pay-key-115', '078df0a6cd4e6b78358f0c37a0b4fe13c626a8294b4cb765e83dcf588ef4f8bd', 'VNPAY77827638', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    116, 10, 3, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 1, 0, 'Trần Thu Hà',
    'ha.tran@example.test', '0912987654', 1800000, 0, 1800000,
    'VND', 'NO_SHOW', NULL, 'demo-seed-b116-15', '15f2b66e7715c5f70c03fd95cd4e0ae5e000d217238ed4e543349f30aece2651',
    116, '2026-11-05 22:00:00.000000', 'Khách không đến nhận phòng và không liên lạc được', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1040, 116, 2, 3, '2026-11-05', 1, 900000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1041, 116, 2, 3, '2026-11-06', 1, 900000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    116, 116, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    116, 116, 1800000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-116', 'pay-key-116', '408e195aeedd12c25d0983185636ec64021983a4fe9f78cc2dc6b29cfd0ca257', 'VNPAY90801586', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    117, 10, 5, '2026-11-07', '2026-11-09',
    '2026-11-07 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 0, 'Trần Thu Hà',
    'ha.tran@example.test', '0912987654', 1300000, 0, 1300000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b117-0', '4f10cd025152630a95bca0b8c9dee372d3f7376e05388d0626ae1067e1594198',
    117, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1042, 117, 5, 9, '2026-11-07', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1043, 117, 5, 9, '2026-11-08', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    117, 117, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    117, 117, 1300000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-117', 'pay-key-117', '8cfd6d662367064532f2b4a45b747009a30ddbbc444b0a852de406bdaed2a259', 'VNPAY13561597', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    118, 11, 5, '2026-11-07', '2026-11-10',
    '2026-11-07 14:00:00.000000', '2026-11-10 12:00:00.000000', 4, 1, 'Lê Anh Tuấn',
    'tuan.le@example.test', '0988776655', 3900000, 0, 3900000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b118-1', '1232063bf937558e8bf7f32aa45a382541b46aca359976574077360c6a98a35b',
    118, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1044, 118, 6, 11, '2026-11-07', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1045, 118, 6, 11, '2026-11-08', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1046, 118, 6, 11, '2026-11-09', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    118, 118, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    118, 118, 3900000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-118', 'pay-key-118', '43069cf13b60fd224201adabe1bcb9fc86b3423e57e1321e89490aa26b67b824', 'VNPAY85329037', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    119, 12, 5, '2026-11-07', '2026-11-08',
    '2026-11-07 14:00:00.000000', '2026-11-08 12:00:00.000000', 1, 0, 'Phạm Quỳnh Anh',
    'quynhanh.pham@example.test', '0934567890', 650000, 0, 650000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b119-2', '46fa81f8bac2669ffa48b0ebb0d8257134fa0d541faabe04b27fd39b47ef50bb',
    119, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1047, 119, 5, 9, '2026-11-07', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    119, 119, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    119, 119, 650000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-119', 'pay-key-119', 'ac31e12ed6db5ee0e47ab14505e8a5c9bdc110e929ffb6813457b0162b2d0828', 'VNPAY36687537', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    120, 13, 5, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 2, 0, 'Đặng Quốc Huy',
    'huy.dang@example.test', '0977112233', 2600000, 0, 2600000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b120-3', '2d910177eb75aa68d5620755ec7da2b898ffe34aa037fd32ac4dbc1026b5bbcf',
    120, NULL, NULL, '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1048, 120, 6, 11, '2026-11-05', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1049, 120, 6, 11, '2026-11-06', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-06';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    120, 120, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    120, 120, 2600000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-120', 'pay-key-120', '1c8cd63fa7d39a8c9f618ac96ebfe60fcd34a0cfb9a0b15641865bca2f88e22c', 'VNPAY97226012', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    121, 14, 5, '2026-11-06', '2026-11-09',
    '2026-11-06 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 1, 'Bùi Mai Phương',
    'phuong.bui@example.test', '0966334455', 1950000, 0, 1950000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b121-4', '30a8ed89e97acc280528e28b05e5df57204c85fed67440efe70e2136cabb2a7d',
    121, NULL, NULL, '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1050, 121, 5, 9, '2026-11-06', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1051, 121, 5, 9, '2026-11-07', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1052, 121, 5, 9, '2026-11-08', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    121, 121, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-05 14:00:00.000000', 50.00, b'1', '2026-11-01 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    121, 121, 1950000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-01 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-121', 'pay-key-121', 'b142a9636bff89caa0a2374ea5bc516a00350245b3752a763c8b024741b45bae', 'VNPAY83140807', '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    122, 15, 5, '2026-11-04', '2026-11-08',
    '2026-11-04 14:00:00.000000', '2026-11-08 12:00:00.000000', 3, 0, 'Võ Thành Trung',
    'trung.vo@example.test', '0944889900', 5200000, 0, 5200000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b122-5', '16768287c170a17003cf3cd9fd3cb787ce226914c4ca5d29bbca6e355f91386f',
    122, NULL, NULL, '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1053, 122, 6, 11, '2026-11-04', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-04';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1054, 122, 6, 11, '2026-11-05', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1055, 122, 6, 11, '2026-11-06', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1056, 122, 6, 11, '2026-11-07', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    122, 122, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    122, 122, 5200000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-30 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-122', 'pay-key-122', '74cdf39ebc8a4b357098ce5b34e5a605e8679bc84f51f33c632fa464dcece27b', 'VNPAY66306997', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    123, 16, 5, '2026-11-08', '2026-11-10',
    '2026-11-08 14:00:00.000000', '2026-11-10 12:00:00.000000', 2, 0, 'Đỗ Bích Ngọc',
    'ngoc.do@example.test', '0911224466', 1300000, 0, 1300000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b123-6', 'a2baf8ef6f97c076b21edc74a4240cf1a77671fdc68aadf26d1e2ac21709d3e3',
    123, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1057, 123, 5, 9, '2026-11-08', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1058, 123, 5, 9, '2026-11-09', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    123, 123, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-07 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    123, 123, 1300000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-123', 'pay-key-123', 'c239f2e4f80a788d71a16ed0236e9e9cc8f13b0e8cde20e39774adb709d5d1e2', 'VNPAY39587039', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    124, 17, 5, '2026-11-09', '2026-11-12',
    '2026-11-09 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 2, 'Hoàng Khánh Duy',
    'duy.hoang@example.test', '0922334455', 3900000, 0, 3900000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b124-7', '95ff5733bb0140eebc56c7ca52bc4f48ee68536315870b89f74cf276a0ca78d0',
    124, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1059, 124, 6, 11, '2026-11-09', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-09';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1060, 124, 6, 11, '2026-11-10', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-10';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1061, 124, 6, 11, '2026-11-11', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-11';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    124, 124, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-08 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    124, 124, 3900000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-124', 'pay-key-124', '0a2d0190da4da614b10e5d34106decf18be23ab919a2e0e0813d89929c44a395', 'VNPAY70291817', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    125, 18, 5, '2026-11-11', '2026-11-14',
    '2026-11-11 14:00:00.000000', '2026-11-14 12:00:00.000000', 2, 0, 'Nguyễn Tuyết Lan',
    'lan.nguyen@example.test', '0933445566', 1950000, 0, 1950000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b125-8', 'ad4ed1d8cb6983bfa8cf5c9a9f39b06452a2130ed752faaaa46273ddc9267392',
    125, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1062, 125, 5, 9, '2026-11-11', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-11';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1063, 125, 5, 9, '2026-11-12', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-12';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1064, 125, 5, 9, '2026-11-13', 1, 650000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 5 AND stay_date = '2026-11-13';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    125, 125, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-10 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    125, 125, 1950000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-125', 'pay-key-125', '30787583a0a5321564ae04463dd17e22f68eca0e975a38420be7727fd4d183df', 'VNPAY89089901', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    126, 6, 5, '2026-11-14', '2026-11-17',
    '2026-11-14 14:00:00.000000', '2026-11-17 12:00:00.000000', 4, 1, 'Khách Du Lịch Demo',
    'demo.guest@example.test', '0901234567', 3900000, 0, 3900000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b126-9', '02046d26bbad74fee0d44dc9adc15aba8056920d2895c463b3247f0f91b41212',
    126, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1065, 126, 6, 11, '2026-11-14', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-14';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1066, 126, 6, 11, '2026-11-15', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-15';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1067, 126, 6, 11, '2026-11-16', 1, 1300000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 6 AND stay_date = '2026-11-16';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    126, 126, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-13 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    126, 126, 3900000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-126', 'pay-key-126', '75b7f40d20630da8a76dbcb6af8aa659f728d8e10ad948803cd145856eee6e56', 'VNPAY47338124', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    127, 7, 5, '2026-10-28', '2026-10-31',
    '2026-10-28 14:00:00.000000', '2026-10-31 12:00:00.000000', 2, 0, 'Khách Thứ Hai Demo',
    'demo.guest2@example.test', '0909876543', 1950000, 0, 1950000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b127-10', '0cdfae5d355b5aaf6c271d3fb5618d6b9ac655c1d1d175f4d11423722c8bc35c',
    127, NULL, NULL, '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1068, 127, 5, 9, '2026-10-28', 1, 650000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1069, 127, 5, 9, '2026-10-29', 1, 650000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1070, 127, 5, 9, '2026-10-30', 1, 650000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    127, 127, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-27 14:00:00.000000', 50.00, b'1', '2026-10-23 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    127, 127, 1950000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-23 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-127', 'pay-key-127', 'cc89d0a3d750eea32f71eceb4828e9b5a8aef8e783dae65cf2104521a6cbf543', 'VNPAY10872248', '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    54, 127, 5, 5, 'Vị trí tuyệt vời, gần trung tâm và các điểm tham quan. Bữa sáng ngon miệng, nhất định sẽ quay lại lần sau!', '2026-11-01 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    128, 9, 5, '2026-10-31', '2026-11-03',
    '2026-10-31 14:00:00.000000', '2026-11-03 12:00:00.000000', 2, 1, 'Nguyễn Hoàng Long',
    'long.nguyen@example.test', '0903123456', 3900000, 0, 3900000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b128-11', '31f1c85233fc2268e84b1b8abe2a603e2a6c4f5f43c5116cdbc239ceb84aa4ee',
    128, NULL, NULL, '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1071, 128, 6, 11, '2026-10-31', 1, 1300000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1072, 128, 6, 11, '2026-11-01', 1, 1300000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1073, 128, 6, 11, '2026-11-02', 1, 1300000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    128, 128, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-30 14:00:00.000000', 50.00, b'1', '2026-10-26 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    128, 128, 3900000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-26 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-128', 'pay-key-128', '7df78094a110f63ff381506dc532e6bfa4f4e201b16dee406ea503c577f7cca6', 'VNPAY66722344', '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    55, 128, 5, 4, 'Kỳ nghỉ gia đình rất trọn vẹn, phòng gia đình rộng rãi view đồi thông cực chill. Điểm trừ nhỏ là wifi hơi chập chờn vào buổi tối.', '2026-11-04 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    129, 10, 5, '2026-11-02', '2026-11-05',
    '2026-11-02 14:00:00.000000', '2026-11-05 12:00:00.000000', 3, 0, 'Trần Thu Hà',
    'ha.tran@example.test', '0912987654', 1950000, 0, 1950000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b129-12', 'd36498f25296fc8f117cbf9784cef1145b92dcf2f9d962f8f834ea9de41d41cf',
    129, NULL, NULL, '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1074, 129, 5, 9, '2026-11-02', 1, 650000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1075, 129, 5, 9, '2026-11-03', 1, 650000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1076, 129, 5, 9, '2026-11-04', 1, 650000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    129, 129, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-01 14:00:00.000000', 50.00, b'1', '2026-10-28 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    129, 129, 1950000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-28 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-129', 'pay-key-129', '57f53a56d889368e15d59a154028470b329a435c3897844fb059e813210acf2e', 'VNPAY47295260', '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    56, 129, 5, 5, 'Vị trí tuyệt vời, gần trung tâm và các điểm tham quan. Bữa sáng ngon miệng, nhất định sẽ quay lại lần sau!', '2026-11-06 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    130, 11, 5, '2026-11-10', '2026-11-12',
    '2026-11-10 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 0, 'Lê Anh Tuấn',
    'tuan.le@example.test', '0988776655', 2600000, 0, 2600000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b130-13', 'ee5c34514694e5c700c3252a6837d81f5b4d3aaf578d5282cfb399ec1663e69c',
    130, '2026-11-06 10:00:00.000000', 'Khách bận lịch công tác đột xuất', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1077, 130, 6, 11, '2026-11-10', 1, 1300000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1078, 130, 6, 11, '2026-11-11', 1, 1300000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    130, 130, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-09 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    130, 130, 2600000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-11-05 08:30:00.000000', 2600000, 'GUEST_CANCELLATION', 'REFUND-130', '2026-11-07 10:05:00.000000',
    'REQ-PAY-130', 'pay-key-130', 'e640f8d450fa6a9155ae40a4a035aa4d34c047c3d9b5f9566f93b96439f2a436', 'VNPAY38898923', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    131, 12, 5, '2026-11-04', '2026-11-06',
    '2026-11-04 14:00:00.000000', '2026-11-06 12:00:00.000000', 2, 1, 'Phạm Quỳnh Anh',
    'quynhanh.pham@example.test', '0934567890', 1300000, 0, 1300000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b131-14', '419b72513885b5916b7fc5134f04823688a4bf7342c4a4903971cb844359da52',
    131, '2026-11-06 10:00:00.000000', 'Thời tiết chuyển mưa bão, xin dời ngày', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1079, 131, 5, 9, '2026-11-04', 1, 650000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1080, 131, 5, 9, '2026-11-05', 1, 650000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    131, 131, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    131, 131, 1300000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-10-30 08:30:00.000000', 1300000, 'GUEST_CANCELLATION', 'REFUND-131', '2026-11-07 10:05:00.000000',
    'REQ-PAY-131', 'pay-key-131', '924a42b53212b282fdd01ef50741238cf0ae4ae934976eae916bf6cbafb8b897', 'VNPAY55176955', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    132, 13, 5, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 1, 0, 'Đặng Quốc Huy',
    'huy.dang@example.test', '0977112233', 2600000, 0, 2600000,
    'VND', 'NO_SHOW', NULL, 'demo-seed-b132-15', '283b0b8584c1a2af26c0e04caf822a9323a14dcaec2981dc9b5db950094ab516',
    132, '2026-11-05 22:00:00.000000', 'Khách không đến nhận phòng và không liên lạc được', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1081, 132, 6, 11, '2026-11-05', 1, 1300000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1082, 132, 6, 11, '2026-11-06', 1, 1300000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    132, 132, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    132, 132, 2600000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-132', 'pay-key-132', '4aad6d7a80d1b83d2cdeb35f3b7eb838f89434119ec00f760b4945339ebbe58a', 'VNPAY23718431', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    133, 13, 7, '2026-11-07', '2026-11-09',
    '2026-11-07 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 0, 'Đặng Quốc Huy',
    'huy.dang@example.test', '0977112233', 1040000, 0, 1040000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b133-0', 'a0b30c391b235c4c755aa35ae3e889800f1d239c11b97faa42db669497880055',
    133, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1083, 133, 9, 17, '2026-11-07', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1084, 133, 9, 17, '2026-11-08', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    133, 133, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    133, 133, 1040000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-133', 'pay-key-133', 'f8b03e3b0c2ab2cb1b28ecc8671c0eafb46807293582634fd62406661d09f413', 'VNPAY22448136', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    134, 14, 7, '2026-11-07', '2026-11-10',
    '2026-11-07 14:00:00.000000', '2026-11-10 12:00:00.000000', 4, 1, 'Bùi Mai Phương',
    'phuong.bui@example.test', '0966334455', 3120000, 0, 3120000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b134-1', '16432442fc63ad4233488ad7a4600a978aa4819db886611ccfe156e37747dd2f',
    134, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1085, 134, 10, 19, '2026-11-07', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1086, 134, 10, 19, '2026-11-08', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1087, 134, 10, 19, '2026-11-09', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    134, 134, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    134, 134, 3120000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-134', 'pay-key-134', '3a84d25443148d95f192a274bf4e079554b93a7f9081ff5efeb9f553da2fb66a', 'VNPAY60992979', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    135, 15, 7, '2026-11-07', '2026-11-08',
    '2026-11-07 14:00:00.000000', '2026-11-08 12:00:00.000000', 1, 0, 'Võ Thành Trung',
    'trung.vo@example.test', '0944889900', 520000, 0, 520000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b135-2', '1aa137005c0aceab3988f12f234f791149bdfd05654e7cf602a1911334607e16',
    135, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1088, 135, 9, 17, '2026-11-07', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    135, 135, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    135, 135, 520000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-135', 'pay-key-135', 'ab20b97b80ef542f695221c20e712f5aa2dadbe3e84ac585ef3c9b989e05b41d', 'VNPAY22981052', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    136, 16, 7, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 2, 0, 'Đỗ Bích Ngọc',
    'ngoc.do@example.test', '0911224466', 2080000, 0, 2080000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b136-3', 'f7df97f628e3988bfada1eddc246edca4f502e8b31760932c5a5111866a4953c',
    136, NULL, NULL, '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1089, 136, 10, 19, '2026-11-05', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1090, 136, 10, 19, '2026-11-06', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-06';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    136, 136, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    136, 136, 2080000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-136', 'pay-key-136', 'dd8ac6a552c2c3eec27bbe42b6b24888f3b29dc5584c0ded77591627a2fd9f1e', 'VNPAY58181396', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    137, 17, 7, '2026-11-06', '2026-11-09',
    '2026-11-06 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 1, 'Hoàng Khánh Duy',
    'duy.hoang@example.test', '0922334455', 1560000, 0, 1560000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b137-4', '545849f0a2bcf92ddb437928bb08ba3ca6487457b096b72ae7a11d45564a7a4f',
    137, NULL, NULL, '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1091, 137, 9, 17, '2026-11-06', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1092, 137, 9, 17, '2026-11-07', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1093, 137, 9, 17, '2026-11-08', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    137, 137, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-05 14:00:00.000000', 50.00, b'1', '2026-11-01 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    137, 137, 1560000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-01 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-137', 'pay-key-137', 'b86d2a286cc52d46bdc2b37140971a788dc8d6ef10e8785301da1fe53567f3a8', 'VNPAY56164955', '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    138, 18, 7, '2026-11-04', '2026-11-08',
    '2026-11-04 14:00:00.000000', '2026-11-08 12:00:00.000000', 3, 0, 'Nguyễn Tuyết Lan',
    'lan.nguyen@example.test', '0933445566', 4160000, 0, 4160000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b138-5', 'c408cbabf056b6e564423db9b4bd9f9be211adf89b4fab3d7ab5c2b507a54e87',
    138, NULL, NULL, '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1094, 138, 10, 19, '2026-11-04', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-04';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1095, 138, 10, 19, '2026-11-05', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1096, 138, 10, 19, '2026-11-06', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1097, 138, 10, 19, '2026-11-07', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    138, 138, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    138, 138, 4160000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-30 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-138', 'pay-key-138', 'c9eaa53c8683def174f28f96271fdef7999aa3dba489f4e51eaaf063644f3673', 'VNPAY91030736', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    139, 6, 7, '2026-11-08', '2026-11-10',
    '2026-11-08 14:00:00.000000', '2026-11-10 12:00:00.000000', 2, 0, 'Khách Du Lịch Demo',
    'demo.guest@example.test', '0901234567', 1040000, 0, 1040000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b139-6', '03715ace6c0671a4805178a29a9e682eee9c50923f7c37b014b3d45b0eee6293',
    139, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1098, 139, 9, 17, '2026-11-08', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1099, 139, 9, 17, '2026-11-09', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    139, 139, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-07 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    139, 139, 1040000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-139', 'pay-key-139', 'b4be790985f68089ccbc5223e49370b3f0c3d8eb0fdcd587d675c32d26c723fe', 'VNPAY45503389', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    140, 7, 7, '2026-11-09', '2026-11-12',
    '2026-11-09 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 2, 'Khách Thứ Hai Demo',
    'demo.guest2@example.test', '0909876543', 3120000, 0, 3120000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b140-7', '3e2ed9aa1ad7b411e6e14f725a97c91978e989cf57051d01a00489f738441980',
    140, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1100, 140, 10, 19, '2026-11-09', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-09';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1101, 140, 10, 19, '2026-11-10', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-10';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1102, 140, 10, 19, '2026-11-11', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-11';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    140, 140, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-08 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    140, 140, 3120000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-140', 'pay-key-140', '2eeb9f2bcff2f70572faf920f96f7d6f73eb0068dc42c75d5c22d1667b104bdc', 'VNPAY15831819', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    141, 9, 7, '2026-11-11', '2026-11-14',
    '2026-11-11 14:00:00.000000', '2026-11-14 12:00:00.000000', 2, 0, 'Nguyễn Hoàng Long',
    'long.nguyen@example.test', '0903123456', 1560000, 0, 1560000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b141-8', '64cdbf553ea589fc2c8398a3941d68892dccb9d05ee1ce0869e709d2b2a407e4',
    141, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1103, 141, 9, 17, '2026-11-11', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-11';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1104, 141, 9, 17, '2026-11-12', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-12';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1105, 141, 9, 17, '2026-11-13', 1, 520000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 9 AND stay_date = '2026-11-13';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    141, 141, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-10 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    141, 141, 1560000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-141', 'pay-key-141', '9eda5b864979b6dc180d2bc97f17c733a3211224cdf060bf2dacf6221a29ff28', 'VNPAY71662963', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    142, 10, 7, '2026-11-14', '2026-11-17',
    '2026-11-14 14:00:00.000000', '2026-11-17 12:00:00.000000', 4, 1, 'Trần Thu Hà',
    'ha.tran@example.test', '0912987654', 3120000, 0, 3120000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b142-9', '3e0ed6d1aac26e293608377ff6bc5ad49df6549e8d1f59ba0a46f2a4ee7ed55d',
    142, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1106, 142, 10, 19, '2026-11-14', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-14';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1107, 142, 10, 19, '2026-11-15', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-15';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1108, 142, 10, 19, '2026-11-16', 1, 1040000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 10 AND stay_date = '2026-11-16';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    142, 142, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-13 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    142, 142, 3120000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-142', 'pay-key-142', '2b9f7b68e5387b4831e64e29067bb03376f5de9b6491e77e3fc7aa21c8e25edf', 'VNPAY81971316', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    143, 11, 7, '2026-10-28', '2026-10-31',
    '2026-10-28 14:00:00.000000', '2026-10-31 12:00:00.000000', 2, 0, 'Lê Anh Tuấn',
    'tuan.le@example.test', '0988776655', 1560000, 0, 1560000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b143-10', 'c0e6c43bc65566e51db789efe1bdab4260b56e40c30aef957425990faefe72aa',
    143, NULL, NULL, '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1109, 143, 9, 17, '2026-10-28', 1, 520000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1110, 143, 9, 17, '2026-10-29', 1, 520000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1111, 143, 9, 17, '2026-10-30', 1, 520000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    143, 143, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-27 14:00:00.000000', 50.00, b'1', '2026-10-23 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    143, 143, 1560000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-23 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-143', 'pay-key-143', 'd452f944feff704cd6cbad9292b65f53fbafaf0b444198506e86e2175a5e07cc', 'VNPAY26753883', '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    57, 143, 7, 5, 'Dịch vụ tốt, thủ tục nhận phòng nhanh gọn. Điểm 10 cho sự chu đáo và thân thiện của chủ nhà.', '2026-11-01 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    144, 12, 7, '2026-10-31', '2026-11-03',
    '2026-10-31 14:00:00.000000', '2026-11-03 12:00:00.000000', 2, 1, 'Phạm Quỳnh Anh',
    'quynhanh.pham@example.test', '0934567890', 3120000, 0, 3120000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b144-11', '635870c20de83e8c2708e39e4d0380ee64880df211aa8a63b1c5941c195dbf3e',
    144, NULL, NULL, '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1112, 144, 10, 19, '2026-10-31', 1, 1040000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1113, 144, 10, 19, '2026-11-01', 1, 1040000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1114, 144, 10, 19, '2026-11-02', 1, 1040000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    144, 144, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-30 14:00:00.000000', 50.00, b'1', '2026-10-26 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    144, 144, 3120000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-26 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-144', 'pay-key-144', 'd4d70d35932efeb6a0d5c8ce1d846a67fb1fbc86596e205c90a48a0fd4f54051', 'VNPAY20576383', '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    58, 144, 7, 5, 'Không gian ấm cúng, thiết kế hiện đại và rất sạch sẽ. Giá cả hợp lý so với chất lượng dịch vụ.', '2026-11-04 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    145, 13, 7, '2026-11-02', '2026-11-05',
    '2026-11-02 14:00:00.000000', '2026-11-05 12:00:00.000000', 3, 0, 'Đặng Quốc Huy',
    'huy.dang@example.test', '0977112233', 1560000, 0, 1560000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b145-12', '5a8ea08d7fe841cd5afea0446d5a91814caab2d594d3b216503f5cec385fa3de',
    145, NULL, NULL, '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1115, 145, 9, 17, '2026-11-02', 1, 520000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1116, 145, 9, 17, '2026-11-03', 1, 520000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1117, 145, 9, 17, '2026-11-04', 1, 520000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    145, 145, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-01 14:00:00.000000', 50.00, b'1', '2026-10-28 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    145, 145, 1560000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-28 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-145', 'pay-key-145', 'bf2cf2b2f1478c0cde6de633caa690c382e5134c4f7904476018c9adc6cb2689', 'VNPAY49349722', '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    59, 145, 7, 4, 'Phòng ốc thoáng mát, đồ dùng mới và sạch. Nhân viên thân thiện, hỗ trợ chỉ đường nhiệt tình.', '2026-11-06 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    146, 14, 7, '2026-11-10', '2026-11-12',
    '2026-11-10 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 0, 'Bùi Mai Phương',
    'phuong.bui@example.test', '0966334455', 2080000, 0, 2080000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b146-13', '8edb01f168d671c73c550ae6de8c1c09d878f10f2e63b945d2987ec75fb49cda',
    146, '2026-11-06 10:00:00.000000', 'Khách bận lịch công tác đột xuất', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1118, 146, 10, 19, '2026-11-10', 1, 1040000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1119, 146, 10, 19, '2026-11-11', 1, 1040000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    146, 146, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-09 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    146, 146, 2080000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-11-05 08:30:00.000000', 2080000, 'GUEST_CANCELLATION', 'REFUND-146', '2026-11-07 10:05:00.000000',
    'REQ-PAY-146', 'pay-key-146', '9facab6711441b000a453a597ed9c466e19c9105c609c063b2be1a364db50701', 'VNPAY93016315', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    147, 15, 7, '2026-11-04', '2026-11-06',
    '2026-11-04 14:00:00.000000', '2026-11-06 12:00:00.000000', 2, 1, 'Võ Thành Trung',
    'trung.vo@example.test', '0944889900', 1040000, 0, 1040000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b147-14', '6785c1a856cb502d9c0a4a5151c12fa2f0fb044cab153822dff34690f74796e4',
    147, '2026-11-06 10:00:00.000000', 'Thời tiết chuyển mưa bão, xin dời ngày', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1120, 147, 9, 17, '2026-11-04', 1, 520000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1121, 147, 9, 17, '2026-11-05', 1, 520000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    147, 147, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    147, 147, 1040000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-10-30 08:30:00.000000', 1040000, 'GUEST_CANCELLATION', 'REFUND-147', '2026-11-07 10:05:00.000000',
    'REQ-PAY-147', 'pay-key-147', '2ebde262c50781ef3fcc4c5624637e70ad8c4b428763fc27cdde228ad504cbb8', 'VNPAY58537831', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    148, 16, 7, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 1, 0, 'Đỗ Bích Ngọc',
    'ngoc.do@example.test', '0911224466', 2080000, 0, 2080000,
    'VND', 'NO_SHOW', NULL, 'demo-seed-b148-15', 'c99681c39bc7fd5864f62301603d2b4a329c73601ead9b4b20fab337e8a96a64',
    148, '2026-11-05 22:00:00.000000', 'Khách không đến nhận phòng và không liên lạc được', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1122, 148, 10, 19, '2026-11-05', 1, 1040000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1123, 148, 10, 19, '2026-11-06', 1, 1040000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    148, 148, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    148, 148, 2080000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-148', 'pay-key-148', '01f426fb9efa4f657c25766280ddaa6343c8da1e574e8099033e71104b2e7064', 'VNPAY87490893', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    149, 16, 9, '2026-11-07', '2026-11-09',
    '2026-11-07 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 0, 'Đỗ Bích Ngọc',
    'ngoc.do@example.test', '0911224466', 1440000, 0, 1440000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b149-0', '7f89ab2eb8a3f81c63ceda3b6b347603fcce8baf58943ab5ddccc16e8a0cbf27',
    149, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1124, 149, 13, 25, '2026-11-07', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1125, 149, 13, 25, '2026-11-08', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    149, 149, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    149, 149, 1440000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-149', 'pay-key-149', '37043219180abb2814e580d68aca702dac4e8933e7144da8fc60d8509c6caa2f', 'VNPAY35808537', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    150, 17, 9, '2026-11-07', '2026-11-10',
    '2026-11-07 14:00:00.000000', '2026-11-10 12:00:00.000000', 4, 1, 'Hoàng Khánh Duy',
    'duy.hoang@example.test', '0922334455', 4320000, 0, 4320000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b150-1', 'f354b3fc8acbe22966691390af75c2c5bcd8d04314a1ea777ffbe9e3f6e1dccc',
    150, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1126, 150, 14, 27, '2026-11-07', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1127, 150, 14, 27, '2026-11-08', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1128, 150, 14, 27, '2026-11-09', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    150, 150, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    150, 150, 4320000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-150', 'pay-key-150', 'f158b661b3af9e13ef73c264ba9973106276074b90cf10a4f382483c023b58a2', 'VNPAY19335534', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    151, 18, 9, '2026-11-07', '2026-11-08',
    '2026-11-07 14:00:00.000000', '2026-11-08 12:00:00.000000', 1, 0, 'Nguyễn Tuyết Lan',
    'lan.nguyen@example.test', '0933445566', 720000, 0, 720000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b151-2', '5d9359f9d49e5e186a1dcb85240622babd2a3df11ddb718e3f828f6cd58f3863',
    151, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1129, 151, 13, 25, '2026-11-07', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    151, 151, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    151, 151, 720000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-151', 'pay-key-151', '0af40c941f46ad2be069c1bfa48985ad51326f7ac1b148d62055c18038e1420e', 'VNPAY16150444', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    152, 6, 9, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 2, 0, 'Khách Du Lịch Demo',
    'demo.guest@example.test', '0901234567', 2880000, 0, 2880000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b152-3', '85c8d1eacfd667d317573dd8e79ee53e6101b7cfed826c078d9a5c0f6de2ad68',
    152, NULL, NULL, '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1130, 152, 14, 27, '2026-11-05', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1131, 152, 14, 27, '2026-11-06', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-06';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    152, 152, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    152, 152, 2880000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-152', 'pay-key-152', '89fff45fee4d19c402d181653ebafd4d738d1f54782c2eea146dcb66887795d0', 'VNPAY98753260', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    153, 7, 9, '2026-11-06', '2026-11-09',
    '2026-11-06 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 1, 'Khách Thứ Hai Demo',
    'demo.guest2@example.test', '0909876543', 2160000, 0, 2160000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b153-4', 'b14367b67d36d7dfb5e4fe60c3b8f62e846bf097dc81a59e8b4641e8578fd123',
    153, NULL, NULL, '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1132, 153, 13, 25, '2026-11-06', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1133, 153, 13, 25, '2026-11-07', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1134, 153, 13, 25, '2026-11-08', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    153, 153, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-05 14:00:00.000000', 50.00, b'1', '2026-11-01 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    153, 153, 2160000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-01 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-153', 'pay-key-153', '0b56650757e05e1c620e9d067c70de47978dd4a3d020aca71e4a3423fa7de549', 'VNPAY40587988', '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    154, 9, 9, '2026-11-04', '2026-11-08',
    '2026-11-04 14:00:00.000000', '2026-11-08 12:00:00.000000', 3, 0, 'Nguyễn Hoàng Long',
    'long.nguyen@example.test', '0903123456', 5760000, 0, 5760000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b154-5', '55eff6222dc81d232e78038158953c77e1801564a7cb37a3bc6857081e2cd4cf',
    154, NULL, NULL, '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1135, 154, 14, 27, '2026-11-04', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-04';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1136, 154, 14, 27, '2026-11-05', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1137, 154, 14, 27, '2026-11-06', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1138, 154, 14, 27, '2026-11-07', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    154, 154, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    154, 154, 5760000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-30 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-154', 'pay-key-154', '61c236a402c2127d2bf9da05b5a70da2d107f7b295e415886621fc41da359458', 'VNPAY48840994', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    155, 10, 9, '2026-11-08', '2026-11-10',
    '2026-11-08 14:00:00.000000', '2026-11-10 12:00:00.000000', 2, 0, 'Trần Thu Hà',
    'ha.tran@example.test', '0912987654', 1440000, 0, 1440000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b155-6', 'abc58efa6cc03535fb571dc607ef42f6674c593065b1a88741b07bbad8b40a11',
    155, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1139, 155, 13, 25, '2026-11-08', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1140, 155, 13, 25, '2026-11-09', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    155, 155, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-07 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    155, 155, 1440000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-155', 'pay-key-155', 'ae67acf084a0cf77a37c1e0c10b7c1aac60782782bf30873938b1fc6f22883d9', 'VNPAY20709497', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    156, 11, 9, '2026-11-09', '2026-11-12',
    '2026-11-09 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 2, 'Lê Anh Tuấn',
    'tuan.le@example.test', '0988776655', 4320000, 0, 4320000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b156-7', '7e59513bbfa3d34d813030b323ae5458945e90dd2a68b610169dbf77a551b1b0',
    156, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1141, 156, 14, 27, '2026-11-09', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-09';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1142, 156, 14, 27, '2026-11-10', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-10';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1143, 156, 14, 27, '2026-11-11', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-11';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    156, 156, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-08 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    156, 156, 4320000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-156', 'pay-key-156', 'f3efe0120fd34410fb541717c44f1152892051d2d0b8f7db6929a84d831a8d75', 'VNPAY41244663', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    157, 12, 9, '2026-11-11', '2026-11-14',
    '2026-11-11 14:00:00.000000', '2026-11-14 12:00:00.000000', 2, 0, 'Phạm Quỳnh Anh',
    'quynhanh.pham@example.test', '0934567890', 2160000, 0, 2160000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b157-8', 'd6c678125460687ab934616d83da6565bbaa04bca0cf04173ecc0d9ac407f51e',
    157, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1144, 157, 13, 25, '2026-11-11', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-11';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1145, 157, 13, 25, '2026-11-12', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-12';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1146, 157, 13, 25, '2026-11-13', 1, 720000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 13 AND stay_date = '2026-11-13';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    157, 157, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-10 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    157, 157, 2160000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-157', 'pay-key-157', 'a6fc1aa0c159f36392fba9408ef8e30e96eb3b27ebacd7335126a71e08a8f67e', 'VNPAY23556182', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    158, 13, 9, '2026-11-14', '2026-11-17',
    '2026-11-14 14:00:00.000000', '2026-11-17 12:00:00.000000', 4, 1, 'Đặng Quốc Huy',
    'huy.dang@example.test', '0977112233', 4320000, 0, 4320000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b158-9', 'cbdd82ac3908e7a03eb61443cb68b9dc66d20640b2948ec289d404ce3a0738b9',
    158, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1147, 158, 14, 27, '2026-11-14', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-14';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1148, 158, 14, 27, '2026-11-15', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-15';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1149, 158, 14, 27, '2026-11-16', 1, 1440000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 14 AND stay_date = '2026-11-16';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    158, 158, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-13 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    158, 158, 4320000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-158', 'pay-key-158', '9ea098542fb26d480c248841748ada18bf55da71f35eb4c5890a2c7e2ff7f009', 'VNPAY61019678', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    159, 14, 9, '2026-10-28', '2026-10-31',
    '2026-10-28 14:00:00.000000', '2026-10-31 12:00:00.000000', 2, 0, 'Bùi Mai Phương',
    'phuong.bui@example.test', '0966334455', 2160000, 0, 2160000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b159-10', 'a34939edd6637a88a2ce1bf27a09827a80bb69296ff1bab58cd2fdbcfab57e56',
    159, NULL, NULL, '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1150, 159, 13, 25, '2026-10-28', 1, 720000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1151, 159, 13, 25, '2026-10-29', 1, 720000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1152, 159, 13, 25, '2026-10-30', 1, 720000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    159, 159, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-27 14:00:00.000000', 50.00, b'1', '2026-10-23 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    159, 159, 2160000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-23 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-159', 'pay-key-159', 'f4a6bba6d2f93d531e15923060550972e1ee0fa168e9ec86bf03593798a405a2', 'VNPAY47308985', '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    60, 159, 9, 5, 'Dịch vụ tốt, thủ tục nhận phòng nhanh gọn. Điểm 10 cho sự chu đáo và thân thiện của chủ nhà.', '2026-11-01 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    160, 15, 9, '2026-10-31', '2026-11-03',
    '2026-10-31 14:00:00.000000', '2026-11-03 12:00:00.000000', 2, 1, 'Võ Thành Trung',
    'trung.vo@example.test', '0944889900', 4320000, 0, 4320000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b160-11', 'e9b394efe8f4c7f06465e79b8a19cfb3c8122888e51869a84968c4b2fae5bb41',
    160, NULL, NULL, '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1153, 160, 14, 27, '2026-10-31', 1, 1440000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1154, 160, 14, 27, '2026-11-01', 1, 1440000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1155, 160, 14, 27, '2026-11-02', 1, 1440000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    160, 160, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-30 14:00:00.000000', 50.00, b'1', '2026-10-26 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    160, 160, 4320000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-26 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-160', 'pay-key-160', '4f738b4df667888d94eb2742878f6c0d73ecb3a99133a33ad8cced71c72dbc93', 'VNPAY95320121', '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    61, 160, 9, 4, 'Kỳ nghỉ gia đình rất trọn vẹn, phòng gia đình rộng rãi view đồi thông cực chill. Điểm trừ nhỏ là wifi hơi chập chờn vào buổi tối.', '2026-11-04 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    161, 16, 9, '2026-11-02', '2026-11-05',
    '2026-11-02 14:00:00.000000', '2026-11-05 12:00:00.000000', 3, 0, 'Đỗ Bích Ngọc',
    'ngoc.do@example.test', '0911224466', 2160000, 0, 2160000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b161-12', 'a49ec78450d70c4ff4ec8989b389068abf028c45f8c6740ae70b5c040ac53e8c',
    161, NULL, NULL, '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1156, 161, 13, 25, '2026-11-02', 1, 720000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1157, 161, 13, 25, '2026-11-03', 1, 720000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1158, 161, 13, 25, '2026-11-04', 1, 720000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    161, 161, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-01 14:00:00.000000', 50.00, b'1', '2026-10-28 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    161, 161, 2160000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-28 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-161', 'pay-key-161', 'c9c8152537190d947f1d78b92f6e84bc4cee44c61d31920138980814d680e2e3', 'VNPAY31831063', '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    62, 161, 9, 4, 'Kỳ nghỉ gia đình rất trọn vẹn, phòng gia đình rộng rãi view đồi thông cực chill. Điểm trừ nhỏ là wifi hơi chập chờn vào buổi tối.', '2026-11-06 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    162, 17, 9, '2026-11-10', '2026-11-12',
    '2026-11-10 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 0, 'Hoàng Khánh Duy',
    'duy.hoang@example.test', '0922334455', 2880000, 0, 2880000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b162-13', '1d2953916a0db66901b4ef13b9110eb70ce1c087f948314327962ab25d153bc2',
    162, '2026-11-06 10:00:00.000000', 'Khách bận lịch công tác đột xuất', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1159, 162, 14, 27, '2026-11-10', 1, 1440000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1160, 162, 14, 27, '2026-11-11', 1, 1440000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    162, 162, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-09 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    162, 162, 2880000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-11-05 08:30:00.000000', 2880000, 'GUEST_CANCELLATION', 'REFUND-162', '2026-11-07 10:05:00.000000',
    'REQ-PAY-162', 'pay-key-162', 'b6db46a396f1600c8d599d1ba50f5a012c0ccb54c00105057f1c8e3ee86c6e39', 'VNPAY57683626', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    163, 18, 9, '2026-11-04', '2026-11-06',
    '2026-11-04 14:00:00.000000', '2026-11-06 12:00:00.000000', 2, 1, 'Nguyễn Tuyết Lan',
    'lan.nguyen@example.test', '0933445566', 1440000, 0, 1440000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b163-14', '807d83dd09e7c7de249f7ea9e48c2ba8c6ebcae3c96b38cd4df2df7c0a1cc7b0',
    163, '2026-11-06 10:00:00.000000', 'Thời tiết chuyển mưa bão, xin dời ngày', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1161, 163, 13, 25, '2026-11-04', 1, 720000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1162, 163, 13, 25, '2026-11-05', 1, 720000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    163, 163, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    163, 163, 1440000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-10-30 08:30:00.000000', 1440000, 'GUEST_CANCELLATION', 'REFUND-163', '2026-11-07 10:05:00.000000',
    'REQ-PAY-163', 'pay-key-163', '534083dea634a3c5801883ab94caa8547f8cc7641b7ff15f4d0c009c4a434d93', 'VNPAY38119557', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    164, 6, 9, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 1, 0, 'Khách Du Lịch Demo',
    'demo.guest@example.test', '0901234567', 2880000, 0, 2880000,
    'VND', 'NO_SHOW', NULL, 'demo-seed-b164-15', '42fe5b477428a3f40a9d0c77bf7d9243c145294e2c69e00a9a8723a05297bf5f',
    164, '2026-11-05 22:00:00.000000', 'Khách không đến nhận phòng và không liên lạc được', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1163, 164, 14, 27, '2026-11-05', 1, 1440000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1164, 164, 14, 27, '2026-11-06', 1, 1440000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    164, 164, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    164, 164, 2880000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-164', 'pay-key-164', 'ce779dc8a767c2688f1e84139921d6968f02daee429ddc39fa8e2f8636caebbc', 'VNPAY99949389', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    165, 6, 11, '2026-11-07', '2026-11-09',
    '2026-11-07 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 0, 'Khách Du Lịch Demo',
    'demo.guest@example.test', '0901234567', 2400000, 0, 2400000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b165-0', '66c58468515b356268a9a04633421670c30a7cb68a4598f65d8dad8056bd242a',
    165, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1165, 165, 17, 33, '2026-11-07', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1166, 165, 17, 33, '2026-11-08', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    165, 165, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    165, 165, 2400000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-165', 'pay-key-165', 'bc59f5fd7f95b6e23c00742df3ca1a62374c77a001dbe35fb8c27d6cc65ca749', 'VNPAY45833156', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    166, 7, 11, '2026-11-07', '2026-11-10',
    '2026-11-07 14:00:00.000000', '2026-11-10 12:00:00.000000', 4, 1, 'Khách Thứ Hai Demo',
    'demo.guest2@example.test', '0909876543', 7200000, 0, 7200000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b166-1', '64b4fbdcc86f11f9912e13a01f82d591b57f110a0bf9e06ed505249a31c4fbf5',
    166, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1167, 166, 18, 35, '2026-11-07', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1168, 166, 18, 35, '2026-11-08', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1169, 166, 18, 35, '2026-11-09', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    166, 166, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    166, 166, 7200000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-166', 'pay-key-166', '170ad1bd57a925f4d5361401e6e4414443f99b55a77037414117f4814dfed876', 'VNPAY96977837', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    167, 9, 11, '2026-11-07', '2026-11-08',
    '2026-11-07 14:00:00.000000', '2026-11-08 12:00:00.000000', 1, 0, 'Nguyễn Hoàng Long',
    'long.nguyen@example.test', '0903123456', 1200000, 0, 1200000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b167-2', 'a3368c6a887f84f00448324a92103f1f52d449bed03b3bd4cbc2d9080e93b9dc',
    167, NULL, NULL, '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1170, 167, 17, 33, '2026-11-07', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    167, 167, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-06 14:00:00.000000', 50.00, b'1', '2026-11-02 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    167, 167, 1200000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-02 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-167', 'pay-key-167', '77ac56be1e4fa2ec500239606111a895072805f4859e15391db180a60f04ab81', 'VNPAY19583482', '2026-11-02 08:30:00.000000', '2026-11-02 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    168, 10, 11, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 2, 0, 'Trần Thu Hà',
    'ha.tran@example.test', '0912987654', 4800000, 0, 4800000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b168-3', 'd5f98609b927f0ea03bc2c11259d71924b55173f080a8734c0aeadaac54cd8bb',
    168, NULL, NULL, '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1171, 168, 18, 35, '2026-11-05', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1172, 168, 18, 35, '2026-11-06', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-06';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    168, 168, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    168, 168, 4800000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-168', 'pay-key-168', '4e4fbccc32b2da33994448aa9a1e204955e69a7a918a12f787e5ec38fe4652b6', 'VNPAY91756179', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    169, 11, 11, '2026-11-06', '2026-11-09',
    '2026-11-06 14:00:00.000000', '2026-11-09 12:00:00.000000', 2, 1, 'Lê Anh Tuấn',
    'tuan.le@example.test', '0988776655', 3600000, 0, 3600000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b169-4', '64f7468314ed4e751dc268ec9f1c33b72cb9aa284b3b1b5e3a7d0d2e3563570e',
    169, NULL, NULL, '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1173, 169, 17, 33, '2026-11-06', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1174, 169, 17, 33, '2026-11-07', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-07';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1175, 169, 17, 33, '2026-11-08', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-08';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    169, 169, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-05 14:00:00.000000', 50.00, b'1', '2026-11-01 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    169, 169, 3600000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-01 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-169', 'pay-key-169', '730b5e043687186f538e03f13fbe3df9dbb80838686a6ecc9ae92560d475f616', 'VNPAY95225343', '2026-11-01 08:30:00.000000', '2026-11-01 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    170, 12, 11, '2026-11-04', '2026-11-08',
    '2026-11-04 14:00:00.000000', '2026-11-08 12:00:00.000000', 3, 0, 'Phạm Quỳnh Anh',
    'quynhanh.pham@example.test', '0934567890', 9600000, 0, 9600000,
    'VND', 'CHECKED_IN', NULL, 'demo-seed-b170-5', '00f4e8bf6e2cb94edd4f7ccd4dba6919ff15ddd7decea982b35827a332a87a75',
    170, NULL, NULL, '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1176, 170, 18, 35, '2026-11-04', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-04';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1177, 170, 18, 35, '2026-11-05', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-05';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1178, 170, 18, 35, '2026-11-06', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-06';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1179, 170, 18, 35, '2026-11-07', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-07';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    170, 170, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    170, 170, 9600000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-30 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-170', 'pay-key-170', 'f5ca52f0ca9bc3eeaf66a786acc82f5bf85ea6605c873952ba5e5eb01ade0916', 'VNPAY32969840', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    171, 13, 11, '2026-11-08', '2026-11-10',
    '2026-11-08 14:00:00.000000', '2026-11-10 12:00:00.000000', 2, 0, 'Đặng Quốc Huy',
    'huy.dang@example.test', '0977112233', 2400000, 0, 2400000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b171-6', '4f5ad0e581a99491cf130f02845ed69eed847b46edf12e51b75b83a66d652e4f',
    171, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1180, 171, 17, 33, '2026-11-08', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-08';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1181, 171, 17, 33, '2026-11-09', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-09';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    171, 171, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-07 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    171, 171, 2400000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-171', 'pay-key-171', '1b7acad5a1f22956fbb45c8bab821ed32e08d3c487416372e81ae9e620505f6d', 'VNPAY81691040', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    172, 14, 11, '2026-11-09', '2026-11-12',
    '2026-11-09 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 2, 'Bùi Mai Phương',
    'phuong.bui@example.test', '0966334455', 7200000, 0, 7200000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b172-7', 'b396edd5fe88fe24afd40dfc4d2973c65eef888289c2171fd5bb665fcd67ed82',
    172, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1182, 172, 18, 35, '2026-11-09', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-09';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1183, 172, 18, 35, '2026-11-10', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-10';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1184, 172, 18, 35, '2026-11-11', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-11';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    172, 172, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-08 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    172, 172, 7200000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-172', 'pay-key-172', '83f552b9767744e33d2cd47ed3ee1702a1630c26e730673bb6ea917fa747fd33', 'VNPAY42857966', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    173, 15, 11, '2026-11-11', '2026-11-14',
    '2026-11-11 14:00:00.000000', '2026-11-14 12:00:00.000000', 2, 0, 'Võ Thành Trung',
    'trung.vo@example.test', '0944889900', 3600000, 0, 3600000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b173-8', 'd331cf51f8685d246e3ab494ce5924200537141b9b4c02782a068b5343111dd0',
    173, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1185, 173, 17, 33, '2026-11-11', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-11';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1186, 173, 17, 33, '2026-11-12', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-12';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1187, 173, 17, 33, '2026-11-13', 1, 1200000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 17 AND stay_date = '2026-11-13';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    173, 173, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-10 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    173, 173, 3600000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-173', 'pay-key-173', '53c516391f85ce3516b41039b6742a0b6908bb7fa999b32322469c38ede8fce2', 'VNPAY31931511', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    174, 16, 11, '2026-11-14', '2026-11-17',
    '2026-11-14 14:00:00.000000', '2026-11-17 12:00:00.000000', 4, 1, 'Đỗ Bích Ngọc',
    'ngoc.do@example.test', '0911224466', 7200000, 0, 7200000,
    'VND', 'CONFIRMED', NULL, 'demo-seed-b174-9', '76ad3cb188ff4f688152adb34adf313890ad53f5ed17135a5123418fbfdc8c33',
    174, NULL, NULL, '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1188, 174, 18, 35, '2026-11-14', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-14';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1189, 174, 18, 35, '2026-11-15', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-15';


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1190, 174, 18, 35, '2026-11-16', 1, 2400000
);


UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = 18 AND stay_date = '2026-11-16';


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    174, 174, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-13 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    174, 174, 7200000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-11-05 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-174', 'pay-key-174', '29a0c20361b46e2ef6ffa9748a6b999488fc780fe90bb7b736162636ed3e22b2', 'VNPAY72043515', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    175, 17, 11, '2026-10-28', '2026-10-31',
    '2026-10-28 14:00:00.000000', '2026-10-31 12:00:00.000000', 2, 0, 'Hoàng Khánh Duy',
    'duy.hoang@example.test', '0922334455', 3600000, 0, 3600000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b175-10', 'b52b8043e81d63e911c34e50eaf04a44e4067c167129bd01f401efee01fd5485',
    175, NULL, NULL, '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1191, 175, 17, 33, '2026-10-28', 1, 1200000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1192, 175, 17, 33, '2026-10-29', 1, 1200000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1193, 175, 17, 33, '2026-10-30', 1, 1200000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    175, 175, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-27 14:00:00.000000', 50.00, b'1', '2026-10-23 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    175, 175, 3600000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-23 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-175', 'pay-key-175', '8f0b633cac74fd69ba47c273e75ffc4511d7ad9d26136a387ed29163739e003c', 'VNPAY60929647', '2026-10-23 08:30:00.000000', '2026-10-23 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    63, 175, 11, 4, 'Kỳ nghỉ gia đình rất trọn vẹn, phòng gia đình rộng rãi view đồi thông cực chill. Điểm trừ nhỏ là wifi hơi chập chờn vào buổi tối.', '2026-11-01 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    176, 18, 11, '2026-10-31', '2026-11-03',
    '2026-10-31 14:00:00.000000', '2026-11-03 12:00:00.000000', 2, 1, 'Nguyễn Tuyết Lan',
    'lan.nguyen@example.test', '0933445566', 7200000, 0, 7200000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b176-11', 'a20ee33e2fcb7534c9f8712f7785b2d76c599f6ee109712e2bf80b86d7b8d76b',
    176, NULL, NULL, '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1194, 176, 18, 35, '2026-10-31', 1, 2400000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1195, 176, 18, 35, '2026-11-01', 1, 2400000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1196, 176, 18, 35, '2026-11-02', 1, 2400000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    176, 176, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-10-30 14:00:00.000000', 50.00, b'1', '2026-10-26 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    176, 176, 7200000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-26 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-176', 'pay-key-176', 'f52f366d00f84097a5b1899a2e7ad8d31f926113f8df2c3601a86b2f28b4364d', 'VNPAY95899313', '2026-10-26 08:30:00.000000', '2026-10-26 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    64, 176, 11, 4, 'Phòng ốc thoáng mát, đồ dùng mới và sạch. Nhân viên thân thiện, hỗ trợ chỉ đường nhiệt tình.', '2026-11-04 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    177, 6, 11, '2026-11-02', '2026-11-05',
    '2026-11-02 14:00:00.000000', '2026-11-05 12:00:00.000000', 3, 0, 'Khách Du Lịch Demo',
    'demo.guest@example.test', '0901234567', 3600000, 0, 3600000,
    'VND', 'COMPLETED', NULL, 'demo-seed-b177-12', '25b6c85fdb8e52ccf77e11e3d5ab814368387dc3782682c1852d3be19d5075f0',
    177, NULL, NULL, '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1197, 177, 17, 33, '2026-11-02', 1, 1200000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1198, 177, 17, 33, '2026-11-03', 1, 1200000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1199, 177, 17, 33, '2026-11-04', 1, 1200000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    177, 177, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-01 14:00:00.000000', 50.00, b'1', '2026-10-28 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    177, 177, 3600000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-28 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-177', 'pay-key-177', '5ac4588a0b1e072dd87aaf559a104a975f1d1e02497a9fcd03291e1ddc1b7d68', 'VNPAY84752529', '2026-10-28 08:30:00.000000', '2026-10-28 08:30:00.000000'
);


INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    65, 177, 11, 5, 'Vị trí tuyệt vời, gần trung tâm và các điểm tham quan. Bữa sáng ngon miệng, nhất định sẽ quay lại lần sau!', '2026-11-06 15:00:00.000000', 0
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    178, 7, 11, '2026-11-10', '2026-11-12',
    '2026-11-10 14:00:00.000000', '2026-11-12 12:00:00.000000', 2, 0, 'Khách Thứ Hai Demo',
    'demo.guest2@example.test', '0909876543', 4800000, 0, 4800000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b178-13', '26379aec99d41d16c882e0229ec586e539ca8c166864049ffdf374028c20c0d9',
    178, '2026-11-06 10:00:00.000000', 'Khách bận lịch công tác đột xuất', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1200, 178, 18, 35, '2026-11-10', 1, 2400000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1201, 178, 18, 35, '2026-11-11', 1, 2400000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    178, 178, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-09 14:00:00.000000', 50.00, b'1', '2026-11-05 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    178, 178, 4800000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-11-05 08:30:00.000000', 4800000, 'GUEST_CANCELLATION', 'REFUND-178', '2026-11-07 10:05:00.000000',
    'REQ-PAY-178', 'pay-key-178', '1c0133058e1d09822d1069af56a5f87091c55ffcd80d7085d8a170f195009a80', 'VNPAY53524491', '2026-11-05 08:30:00.000000', '2026-11-05 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    179, 9, 11, '2026-11-04', '2026-11-06',
    '2026-11-04 14:00:00.000000', '2026-11-06 12:00:00.000000', 2, 1, 'Nguyễn Hoàng Long',
    'long.nguyen@example.test', '0903123456', 2400000, 0, 2400000,
    'VND', 'CANCELLED', NULL, 'demo-seed-b179-14', '68ea85d9a14202e9a82f9d4f5ba12be378b9ecc7b0f9ff4ed8145e3973f71def',
    179, '2026-11-06 10:00:00.000000', 'Thời tiết chuyển mưa bão, xin dời ngày', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1202, 179, 17, 33, '2026-11-04', 1, 1200000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1203, 179, 17, 33, '2026-11-05', 1, 1200000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    179, 179, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-03 14:00:00.000000', 50.00, b'1', '2026-10-30 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    179, 179, 2400000, 'VND', 'VNPAY', 'REFUNDED',
    '2026-10-30 08:30:00.000000', 2400000, 'GUEST_CANCELLATION', 'REFUND-179', '2026-11-07 10:05:00.000000',
    'REQ-PAY-179', 'pay-key-179', '1e9328b2d77b6c92366803589d05600807581fd748d08f5945724bf4dafe5215', 'VNPAY17507864', '2026-10-30 08:30:00.000000', '2026-10-30 08:30:00.000000'
);


INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    180, 10, 11, '2026-11-05', '2026-11-07',
    '2026-11-05 14:00:00.000000', '2026-11-07 12:00:00.000000', 1, 0, 'Trần Thu Hà',
    'ha.tran@example.test', '0912987654', 4800000, 0, 4800000,
    'VND', 'NO_SHOW', NULL, 'demo-seed-b180-15', 'd00ae870624544e4b2ac952dbf57b4208da9b929f897f9a6eb465f5e53e5f905',
    180, '2026-11-05 22:00:00.000000', 'Khách không đến nhận phòng và không liên lạc được', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1204, 180, 18, 35, '2026-11-05', 1, 2400000
);


INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    1205, 180, 18, 35, '2026-11-06', 1, 2400000
);


INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    180, 180, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '2026-11-04 14:00:00.000000', 50.00, b'1', '2026-10-31 08:30:00.000000'
);


INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    180, 180, 4800000, 'VND', 'VNPAY', 'SUCCESS',
    '2026-10-31 08:30:00.000000', 0, NULL, NULL, NULL,
    'REQ-PAY-180', 'pay-key-180', '97828d48c5594c26ec9279d61565dd323bad04bb049736041b586019d6957c3c', 'VNPAY40742311', '2026-10-31 08:30:00.000000', '2026-10-31 08:30:00.000000'
);

SET FOREIGN_KEY_CHECKS = 1;