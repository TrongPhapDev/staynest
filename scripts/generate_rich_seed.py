import datetime
import hashlib
import random
import subprocess
import sys

def sha256(val):
    return hashlib.sha256(val.encode('utf-8')).hexdigest()

sql_lines = [
    "USE staynest;",
    "SET FOREIGN_KEY_CHECKS = 0;",
]

# 1. Add extra guest users
pw_hash = "$2a$10$.nm3bpUNxzZx4hr.S4DP6eNke63WJ1MReQ/trxQuPADLHo4LlELji" # DemoPass123!
guests = [
    ("long.nguyen@example.test", "Nguyễn Hoàng Long", "0903123456"),
    ("ha.tran@example.test", "Trần Thu Hà", "0912987654"),
    ("tuan.le@example.test", "Lê Anh Tuấn", "0988776655"),
    ("quynhanh.pham@example.test", "Phạm Quỳnh Anh", "0934567890"),
    ("huy.dang@example.test", "Đặng Quốc Huy", "0977112233"),
    ("phuong.bui@example.test", "Bùi Mai Phương", "0966334455"),
    ("trung.vo@example.test", "Võ Thành Trung", "0944889900"),
    ("ngoc.do@example.test", "Đỗ Bích Ngọc", "0911224466"),
    ("duy.hoang@example.test", "Hoàng Khánh Duy", "0922334455"),
    ("lan.nguyen@example.test", "Nguyễn Tuyết Lan", "0933445566")
]

user_ids = []
user_map = {}
for email, name, phone in guests:
    sql_lines.append(
        f"INSERT INTO users (created_at, email, full_name, password_hash, role, status) "
        f"VALUES (NOW(6), '{email}', '{name}', '{pw_hash}', 'GUEST', 'ACTIVE') "
        f"ON DUPLICATE KEY UPDATE full_name='{name}', status='ACTIVE';"
    )

sql_lines.append("SET FOREIGN_KEY_CHECKS = 1;")

# Let's write temporary script to insert users first and get their IDs
with open("scripts/temp_users.sql", "w", encoding="utf-8") as f:
    f.write("\n".join(sql_lines))

print("Wrote temp_users.sql")

