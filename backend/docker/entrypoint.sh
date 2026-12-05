#!/bin/sh
# Chuẩn hoá biến kết nối CSDL rồi chạy app.
# 1. Có DB_URL: dùng nó; dạng mysql://… được thêm tiền tố jdbc: (có nền tảng chỉ nhận scheme://).
# 2. Không có DB_URL nhưng nền tảng cấp CSDL kèm website (Vibe Host tiêm MYSQL_HOST / MYSQL_PORT / MYSQL_DATABASE /
#    MYSQL_USER / MYSQL_PASSWORD): dùng CSDL đó.
set -e
if [ -n "$DB_URL" ]; then
  case "$DB_URL" in mysql://*) export DB_URL="jdbc:$DB_URL" ;; esac
  # Vibe Host tiêm DB_URL + MYSQL_USER nhưng không có DB_USERNAME
  [ -n "$DB_USERNAME" ] || [ -z "$MYSQL_USER" ] || export DB_USERNAME="$MYSQL_USER"
elif [ -n "$MYSQL_HOST" ] && [ -n "$MYSQL_DATABASE" ]; then
  export DB_URL="jdbc:mysql://${MYSQL_HOST}:${MYSQL_PORT:-3306}/${MYSQL_DATABASE}?sslMode=PREFERRED&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8"
  export DB_USERNAME="$MYSQL_USER"
  export DB_PASSWORD="$MYSQL_PASSWORD"
  echo "entrypoint: dùng CSDL nền tảng cấp ${MYSQL_HOST}:${MYSQL_PORT:-3306}/${MYSQL_DATABASE}"
fi

# Tunnel SSH qua Tailscale (tuỳ chọn, MẶC ĐỊNH TẮT): chỉ chạy khi đặt TS_AUTHKEY (auth key dùng một lần, nên chọn Ephemeral).
# Tailscale SSH cần root nên container khởi động bằng root, bật tunnel xong rồi hạ xuống user `app` để chạy API (như trước đây).
# Lỗi tunnel KHÔNG được làm API không lên. Khoá bị xoá khỏi môi trường trước khi chạy Java, không ghi ra log.
# Muốn tắt: bỏ biến TS_AUTHKEY rồi triển khai lại. Máy hiện tên TS_HOSTNAME (mặc định bosskin-api) trong tailnet; vào: ssh root@<tên>.
if [ -n "$TS_AUTHKEY" ]; then
  echo "entrypoint: TS_AUTHKEY có đặt → bật Tailscale SSH (userspace)"
  mkdir -p /var/run/tailscale /var/lib/tailscale
  # Nhật ký tailscaled đưa ra log container (có tiền tố) để đọc được trên Vibe Host; không chứa khoá
  tailscaled --tun=userspace-networking --state=mem: --statedir=/var/lib/tailscale --socket=/var/run/tailscale/tailscaled.sock 2>&1 \
    | while IFS= read -r l; do echo "tailscaled: $l"; done &
  (
    sleep 3
    if timeout 60 tailscale up --auth-key="$TS_AUTHKEY" --ssh --accept-dns=false --accept-routes=false \
         --hostname="${TS_HOSTNAME:-bosskin-api}" >/tmp/tailscale-up.log 2>&1; then
      echo "entrypoint: Tailscale đã nối, tên máy ${TS_HOSTNAME:-bosskin-api}"
      sleep 5
      echo "entrypoint: tailscale prefs: $(tailscale debug prefs 2>&1 | grep -E 'RunSSH|Hostname|ShieldsUp' | tr -s ' \n' ' ')"
      echo "entrypoint: tailscale status: $(tailscale status 2>&1 | head -n 6 | tr '\n' '|')"
    else
      echo "entrypoint: Tailscale KHÔNG nối được (API vẫn chạy): $(tail -n 3 /tmp/tailscale-up.log | tr '\n' ' ')"
    fi
  ) &
fi
unset TS_AUTHKEY
if [ "$(id -u)" = "0" ]; then
  # /data là ổ gắn ngoài, tệp cũ (nhật ký, tài liệu, ô bản đồ) có thể do root tạo từ các lần chạy trước: đặt lại chủ sở hữu
  # để user `app` ghi được (thiếu bước này logback báo "/data/logs/bosskin.log (Permission denied)"), rồi chạy API bằng user thường
  chown -R app:app /data 2>/dev/null || echo "entrypoint: không chown được /data (bỏ qua)"
  exec su-exec app java $JAVA_OPTS -jar app.jar
fi
exec java $JAVA_OPTS -jar app.jar
