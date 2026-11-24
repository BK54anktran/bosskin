#!/usr/bin/env bash
# Chạy nhanh module Kho (warehouse) trên máy Linux / cloud: MySQL + DB riêng bosskin_warehouse + backend nhân sự (8080, chỉ để migrate lõi) + backend Kho (8081) + công ty mẫu WHDEMO + dữ liệu mẫu + app web (3100).
# Dùng:  tools/warehouse/run.sh up | down | status | reload | seed | shots
#   Tài khoản: admin@whdemo.local / WhDemo2026x   →  http://127.0.0.1:3100
# KHÔNG đụng DB `bosskin`. Không xoá dữ liệu (chạy lại an toàn). Log trong $W (mặc định /tmp/wh).
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
W="${W:-/tmp/wh}"; mkdir -p "$W"
M="mysql --no-defaults -uroot -S /tmp/my8.sock"
DBURL='jdbc:mysql://127.0.0.1:3306/bosskin_warehouse?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true'
FL="${FLUTTER:-/opt/fl/flutter/bin/flutter}"
ENVV=(DB_URL="$DBURL" DB_USERNAME=bosskin DB_PASSWORD=bosskin123 JWT_SECRET="test-secret-for-local-audit-0123456789abcdefghijklmnop" SPRING_JPA_HIBERNATE_DDL_AUTO=none APP_DOCUMENTS_STORAGE=local)
code() { curl -s -o /dev/null -w "%{http_code}" "$1" 2>/dev/null; }
wait_for() { for _ in $(seq 1 "${3:-60}"); do [ "$(code "$1")" = 200 ] && return 0; sleep "${2:-3}"; done; return 1; }

up() {
  if ! mysqladmin --no-defaults -uroot -S /tmp/my8.sock ping >/dev/null 2>&1; then
    [ -d /var/lib/my8/mysql ] || mysqld --no-defaults --initialize-insecure --user=mysql --datadir=/var/lib/my8
    (nohup mysqld --no-defaults --user=mysql --datadir=/var/lib/my8 --socket=/tmp/my8.sock --port=3306 --bind-address=127.0.0.1 > "$W/mysql.log" 2>&1 &)
    for _ in $(seq 1 30); do mysqladmin --no-defaults -uroot -S /tmp/my8.sock ping >/dev/null 2>&1 && break; sleep 2; done
  fi
  $M -e "CREATE DATABASE IF NOT EXISTS bosskin_warehouse CHARACTER SET utf8mb4; CREATE USER IF NOT EXISTS 'bosskin'@'%' IDENTIFIED BY 'bosskin123'; GRANT ALL ON bosskin_warehouse.* TO 'bosskin'@'%';"
  [ -f "$ROOT/backend/app/target/bosskin-1.0.0.jar" ] && [ -f "$ROOT/backend/warehouse/target/bosskin-warehouse.jar" ] || (cd "$ROOT/backend" && mvn -q -DskipTests package) || { echo "Dựng jar lỗi"; exit 1; }
  # Backend nhân sự: chạy trước để Flyway tạo bảng lõi + nhân sự và lập system admin; cần cho bước tạo công ty
  if [ "$(code http://127.0.0.1:8080/actuator/health)" != 200 ]; then
    (cd "$W" && env "${ENVV[@]}" REQUIRE_SYSADMIN_2FA=false BOOTSTRAP_SYSADMIN_EMAIL=sys@bosskin.local BOOTSTRAP_SYSADMIN_PASSWORD='SysAudit2026x' \
       nohup java -jar "$ROOT/backend/app/target/bosskin-1.0.0.jar" > "$W/hrm.log" 2>&1 &)
    wait_for http://127.0.0.1:8080/actuator/health 3 80 || { echo "Backend nhân sự không lên (xem $W/hrm.log)"; exit 1; }
  fi
  # Backend Kho
  if [ "$(code http://127.0.0.1:8081/actuator/health)" != 200 ]; then
    (cd "$W" && env "${ENVV[@]}" PORT=8081 nohup java -jar "$ROOT/backend/warehouse/target/bosskin-warehouse.jar" > "$W/wh.log" 2>&1 &)
    wait_for http://127.0.0.1:8081/actuator/health 3 60 || { echo "Backend Kho không lên (xem $W/wh.log)"; exit 1; }
  fi
  python3 "$ROOT/tools/warehouse/bootstrap_company.py" || exit 1
  python3 "$ROOT/tools/warehouse/seed.py" || exit 1
  if [ "$(code http://127.0.0.1:3100/)" != 200 ]; then
    rm -f "$W/fl.in"; mkfifo "$W/fl.in"
    (cd "$ROOT/apps/warehouse" && nohup bash -c "exec 3<>$W/fl.in; $FL run -d web-server --web-port=3100 --web-hostname=127.0.0.1 --dart-define=API_HOST=http://127.0.0.1:8081 <&3" > "$W/fl.log" 2>&1 &)
    wait_for http://127.0.0.1:3100/ 5 120 || { echo "App web không lên (xem $W/fl.log)"; exit 1; }
  fi
  echo "Sẵn sàng: http://127.0.0.1:3100  (admin@whdemo.local / WhDemo2026x)  — API Kho :8081, log $W"
}

down() {
  for p in 3100 8081 8080; do fuser -k "$p"/tcp >/dev/null 2>&1; done
  echo "Đã dừng app + backend (MySQL và dữ liệu giữ nguyên)"
}

status() { printf "MySQL: %s | nhân sự :8080 %s | Kho :8081 %s | web :3100 %s\n" "$(mysqladmin --no-defaults -uroot -S /tmp/my8.sock ping 2>&1 | head -1)" "$(code http://127.0.0.1:8080/actuator/health)" "$(code http://127.0.0.1:8081/actuator/health)" "$(code http://127.0.0.1:3100/)"; }

case "${1:-}" in
  up) up ;;
  down) down ;;
  status) status ;;
  reload) echo R > "$W/fl.in" ;;
  seed) python3 "$ROOT/tools/warehouse/seed.py" ;;
  *) echo "Dùng: $0 up|down|status|reload|seed"; exit 1 ;;
esac
