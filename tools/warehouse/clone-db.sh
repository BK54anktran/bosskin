#!/usr/bin/env bash
# Sao chép database dev của Kho (bosskin_warehouse) sang một database mới để thử riêng, không đụng bản gốc.
# Dùng:  tools/warehouse/clone-db.sh <tên-db-mới> [tên-db-gốc=bosskin_warehouse]
# Cần MySQL cloud (socket /tmp/my8.sock, xem tools/mobile-audit/run.sh). Từ chối ghi đè DB đã tồn tại.
set -euo pipefail
NEW="${1:?Dùng: $0 <tên-db-mới> [tên-db-gốc]}"; SRC="${2:-bosskin_warehouse}"
M="mysql --no-defaults -uroot -S /tmp/my8.sock"
case "$NEW" in bosskin|bosskin_warehouse) echo "Không được dùng tên $NEW"; exit 1;; esac
if $M -N -e "SHOW DATABASES LIKE '$NEW'" | grep -q .; then echo "DB $NEW đã có, bỏ qua"; exit 0; fi
$M -e "CREATE DATABASE \`$NEW\` CHARACTER SET utf8mb4; GRANT ALL ON \`$NEW\`.* TO 'bosskin'@'%';"
mysqldump --no-defaults -uroot -S /tmp/my8.sock --routines --triggers --single-transaction "$SRC" | $M "$NEW"
echo "Đã sao $SRC → $NEW"
