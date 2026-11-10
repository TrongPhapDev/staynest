# -*- coding: utf-8 -*-
import datetime
import hashlib
import random

def sha256(text):
    return hashlib.sha256(text.encode('utf-8')).hexdigest()

# Guest accounts list (id, name, email, phone)
guests = [
    (6, 'Khách Du Lịch Demo', 'demo.guest@example.test', '0901234567'),
    (7, 'Khách Thứ Hai Demo', 'demo.guest2@example.test', '0909876543'),
    (9, 'Nguyễn Hoàng Long', 'long.nguyen@example.test', '0903123456'),
    (10, 'Trần Thu Hà', 'ha.tran@example.test', '0912987654'),
    (11, 'Lê Anh Tuấn', 'tuan.le@example.test', '0988776655'),
    (12, 'Phạm Quỳnh Anh', 'quynhanh.pham@example.test', '0934567890'),
    (13, 'Đặng Quốc Huy', 'huy.dang@example.test', '0977112233'),
    (14, 'Bùi Mai Phương', 'phuong.bui@example.test', '0966334455'),
    (15, 'Võ Thành Trung', 'trung.vo@example.test', '0944889900'),
    (16, 'Đỗ Bích Ngọc', 'ngoc.do@example.test', '0911224466'),
    (17, 'Hoàng Khánh Duy', 'duy.hoang@example.test', '0922334455'),
    (18, 'Nguyễn Tuyết Lan', 'lan.nguyen@example.test', '0933445566'),
]

# Properties configuration for demo.host (user_id = 4)
# Property ID -> Room types & Rate plans
props = [
    {
        'id': 3, 'name': 'Thông Xanh Retreat (Đà Lạt)',
        'rooms': [
            {'room_id': 1, 'name': 'Phòng đôi', 'rate_id': 1, 'price': 450000},
            {'room_id': 2, 'name': 'Phòng gia đình', 'rate_id': 3, 'price': 900000},
        ]
    },
    {
        'id': 5, 'name': 'Biển Sáng Hotel (Đà Nẵng)',
        'rooms': [
            {'room_id': 5, 'name': 'Phòng đôi', 'rate_id': 9, 'price': 650000},
            {'room_id': 6, 'name': 'Phòng gia đình', 'rate_id': 11, 'price': 1300000},
        ]
    },
    {
        'id': 7, 'name': 'Phố Nhỏ Boutique (Hà Nội)',
        'rooms': [
            {'room_id': 9, 'name': 'Phòng đôi', 'rate_id': 17, 'price': 520000},
            {'room_id': 10, 'name': 'Phòng gia đình', 'rate_id': 19, 'price': 1040000},
        ]
    },
    {
        'id': 9, 'name': 'Sài Gòn City Stay (Hồ Chí Minh)',
        'rooms': [
            {'room_id': 13, 'name': 'Phòng đôi', 'rate_id': 25, 'price': 720000},
            {'room_id': 14, 'name': 'Phòng gia đình', 'rate_id': 27, 'price': 1440000},
        ]
    },
    {
        'id': 11, 'name': 'Sóng Xanh Villa (Vũng Tàu)',
        'rooms': [
            {'room_id': 17, 'name': 'Phòng đôi', 'rate_id': 33, 'price': 1200000},
            {'room_id': 18, 'name': 'Phòng gia đình', 'rate_id': 35, 'price': 2400000},
        ]
    },
]

# Scenario Booking templates relative to 2026-11-07
# (check_in_offset, check_out_offset, status, adults, children, reason)
scenarios = [
    # Arrivals today (2026-11-07) - CONFIRMED
    (0, 2, 'CONFIRMED', 2, 0, None),
    (0, 3, 'CONFIRMED', 4, 1, None),
    (0, 1, 'CONFIRMED', 1, 0, None),

    # In-House / Checked-in currently
    (-2, 0, 'CHECKED_IN', 2, 0, None), # Departing today (2026-11-07)
    (-1, 2, 'CHECKED_IN', 2, 1, None), # In-house until 2026-11-09
    (-3, 1, 'CHECKED_IN', 3, 0, None), # In-house until 2026-11-08

    # Upcoming stays next week - CONFIRMED
    (1, 3, 'CONFIRMED', 2, 0, None),
    (2, 5, 'CONFIRMED', 2, 2, None),
    (4, 7, 'CONFIRMED', 2, 0, None),
    (7, 10, 'CONFIRMED', 4, 1, None),

    # Past completed stays - COMPLETED (with reviews)
    (-10, -7, 'COMPLETED', 2, 0, None),
    (-7, -4, 'COMPLETED', 2, 1, None),
    (-5, -2, 'COMPLETED', 3, 0, None),

    # Cancelled stays - CANCELLED
    (3, 5, 'CANCELLED', 2, 0, 'Khách bận lịch công tác đột xuất'),
    (-3, -1, 'CANCELLED', 2, 1, 'Thời tiết chuyển mưa bão, xin dời ngày'),

    # No show - NO_SHOW
    (-2, 0, 'NO_SHOW', 1, 0, 'Khách không đến nhận phòng và không liên lạc được'),
]

reviews_pool = [
    (5, "Chỗ nghỉ rất đẹp, không gian yên tĩnh và trong lành. Nhân viên hỗ trợ nhiệt tình, phòng sạch sẽ đầy đủ tiện nghi."),
    (5, "Vị trí tuyệt vời, gần trung tâm và các điểm tham quan. Bữa sáng ngon miệng, nhất định sẽ quay lại lần sau!"),
    (4, "Kỳ nghỉ gia đình rất trọn vẹn, phòng gia đình rộng rãi view đồi thông cực chill. Điểm trừ nhỏ là wifi hơi chập chờn vào buổi tối."),
    (5, "Dịch vụ tốt, thủ tục nhận phòng nhanh gọn. Điểm 10 cho sự chu đáo và thân thiện của chủ nhà."),
    (5, "Không gian ấm cúng, thiết kế hiện đại và rất sạch sẽ. Giá cả hợp lý so với chất lượng dịch vụ."),
    (4, "Phòng ốc thoáng mát, đồ dùng mới và sạch. Nhân viên thân thiện, hỗ trợ chỉ đường nhiệt tình."),
]

today = datetime.date(2026, 11, 7)

sql_statements = [
    "USE staynest;",
    "SET NAMES utf8mb4;",
    "SET FOREIGN_KEY_CHECKS = 0;",
    "DELETE FROM reviews WHERE id >= 50;",
    "DELETE FROM payments WHERE id >= 100;",
    "DELETE FROM booking_policy_snapshots WHERE id >= 100;",
    "DELETE FROM booking_details WHERE id >= 1000;",
    "DELETE FROM bookings WHERE id >= 100;",
]

booking_counter = 100
payment_counter = 100
detail_counter = 1000
snapshot_counter = 100
review_counter = 50

random.seed(42)

for prop_idx, prop in enumerate(props):
    for s_idx, (in_off, out_off, status, adults, children, cancel_reason) in enumerate(scenarios):
        check_in = today + datetime.timedelta(days=in_off)
        check_out = today + datetime.timedelta(days=out_off)
        nights = (check_out - check_in).days

        # Pick guest and room
        guest = guests[(prop_idx * 3 + s_idx) % len(guests)]
        room = prop['rooms'][s_idx % len(prop['rooms'])]

        price_per_night = room['price']
        total_price = price_per_night * nights

        booking_counter += 1
        b_id = booking_counter

        payment_counter += 1
        p_id = payment_counter

        created_offset = in_off - 5 if in_off <= 0 else -2
        b_created = today + datetime.timedelta(days=created_offset)
        created_str = f"{b_created.isoformat()} 08:30:00.000000"
        check_in_at = f"{check_in.isoformat()} 14:00:00.000000"
        check_out_at = f"{check_out.isoformat()} 12:00:00.000000"

        idempotency_key = f"demo-seed-b{b_id}-{s_idx}"
        req_hash = sha256(f"{guest[0]}:{b_id}:{prop['id']}")

        cancelled_at_val = "NULL"
        cancel_reason_val = "NULL"
        if status == 'CANCELLED':
            cancelled_at_val = f"'{today - datetime.timedelta(days=1)} 10:00:00.000000'"
            cancel_reason_val = f"'{cancel_reason}'"
        elif status == 'NO_SHOW':
            cancelled_at_val = f"'{check_in.isoformat()} 22:00:00.000000'"
            cancel_reason_val = f"'{cancel_reason}'"

        conf_pay_id = p_id if status in ('CONFIRMED', 'CHECKED_IN', 'COMPLETED', 'NO_SHOW', 'CANCELLED') else "NULL"

        # 1. Insert Booking
        sql_statements.append(f"""
INSERT INTO bookings (
    id, user_id, property_id, check_in_date, check_out_date,
    check_in_at, check_out_at, adults, children, contact_name,
    contact_email, contact_phone, original_price, discount_amount, total_price,
    currency, status, expires_at, idempotency_key, request_hash,
    confirmed_payment_id, cancelled_at, cancel_reason, created_at, updated_at
) VALUES (
    {b_id}, {guest[0]}, {prop['id']}, '{check_in.isoformat()}', '{check_out.isoformat()}',
    '{check_in_at}', '{check_out_at}', {adults}, {children}, '{guest[1]}',
    '{guest[2]}', '{guest[3]}', {total_price}, 0, {total_price},
    'VND', '{status}', NULL, '{idempotency_key}', '{req_hash}',
    {conf_pay_id}, {cancelled_at_val}, {cancel_reason_val}, '{created_str}', '{created_str}'
);
""")

        # 2. Insert Booking Details (night by night)
        curr = check_in
        while curr < check_out:
            detail_counter += 1
            sql_statements.append(f"""
INSERT INTO booking_details (
    id, booking_id, room_type_id, rate_plan_id, stay_date, quantity, price_per_night
) VALUES (
    {detail_counter}, {b_id}, {room['room_id']}, {room['rate_id']}, '{curr.isoformat()}', 1, {price_per_night}
);
""")
            # Update room availability if active
            if status in ('CONFIRMED', 'CHECKED_IN'):
                sql_statements.append(f"""
UPDATE room_availability SET rooms_available = GREATEST(0, rooms_available - 1)
WHERE room_type_id = {room['room_id']} AND stay_date = '{curr.isoformat()}';
""")
            curr += datetime.timedelta(days=1)

        # 3. Insert Booking Policy Snapshot
        snapshot_counter += 1
        free_cancel_deadline = f"{(check_in - datetime.timedelta(days=1)).isoformat()} 14:00:00.000000"
        sql_statements.append(f"""
INSERT INTO booking_policy_snapshots (
    id, booking_id, cancellation_policy_id, policy_name, free_cancel_before_hours,
    free_cancel_deadline_at, penalty_percent, is_refundable, created_at
) VALUES (
    {snapshot_counter}, {b_id}, 1, '[DEMO] Linh hoạt — miễn phí trước 24 giờ', 24,
    '{free_cancel_deadline}', 50.00, b'1', '{created_str}'
);
""")

        # 4. Insert Payment record
        pay_stat = 'REFUNDED' if status == 'CANCELLED' else 'SUCCESS'
        refund_amt = total_price if status == 'CANCELLED' else 0
        refund_reason_sql = "'GUEST_CANCELLATION'" if status == 'CANCELLED' else "NULL"
        refund_ref_sql = f"'REFUND-{p_id}'" if status == 'CANCELLED' else "NULL"
        refunded_at_sql = f"'{today} 10:05:00.000000'" if status == 'CANCELLED' else "NULL"
        pay_ref = f"REQ-PAY-{p_id}"
        trans_ref = f"VNPAY{random.randint(10000000, 99999999)}"

        sql_statements.append(f"""
INSERT INTO payments (
    id, booking_id, amount, currency, payment_method, payment_status,
    paid_at, refund_amount, refund_reason, refund_ref, refunded_at,
    request_ref, idempotency_key, request_hash, transaction_ref, created_at, updated_at
) VALUES (
    {p_id}, {b_id}, {total_price}, 'VND', 'VNPAY', '{pay_stat}',
    '{created_str}', {refund_amt}, {refund_reason_sql}, {refund_ref_sql}, {refunded_at_sql},
    '{pay_ref}', 'pay-key-{p_id}', '{sha256(pay_ref)}', '{trans_ref}', '{created_str}', '{created_str}'
);
""")

        # 5. Insert Review for completed bookings
        if status == 'COMPLETED':
            review_counter += 1
            rating, comment = random.choice(reviews_pool)
            rev_date = f"{(check_out + datetime.timedelta(days=1)).isoformat()} 15:00:00.000000"
            sql_statements.append(f"""
INSERT INTO reviews (
    id, booking_id, property_id, rating, comment, created_at, version
) VALUES (
    {review_counter}, {b_id}, {prop['id']}, {rating}, '{comment}', '{rev_date}', 0
);
""")

sql_statements.append("SET FOREIGN_KEY_CHECKS = 1;")

output_file = "scripts/rich_seed_data.sql"
with open(output_file, "w", encoding="utf-8") as f:
    f.write("\n".join(sql_statements))

print(f"Generated {booking_counter - 100} bookings in {output_file}")
