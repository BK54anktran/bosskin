#!/bin/sh
# Kiểm tra sức khoẻ từng bản API mỗi CHECK_INTERVAL giây; danh sách bản sống đổi thì sinh lại cấu hình và nginx reload.
# Tất cả đều hỏng → vẫn dùng đủ danh sách (thà thử còn hơn từ chối hết). Một bản duy nhất → không bao giờ bị loại.
HOSTS=$1
CUR=""
while true; do
  LIVE=""
  for h in $HOSTS; do
    if curl -fsS -m 4 "${UPSTREAM_SCHEME:-https}://$h${HEALTH_PATH:-/actuator/health}" 2>/dev/null | grep -q '"UP"'; then LIVE="$LIVE $h"; fi
  done
  LIVE=$(echo $LIVE)
  [ -n "$LIVE" ] || LIVE=$HOSTS
  if [ "$LIVE" != "$CUR" ]; then
    if /usr/local/bin/lb-gen.sh $LIVE && nginx -t >/dev/null 2>&1; then
      nginx -s reload 2>/dev/null || true
      echo "lb: bản đang nhận tải: $LIVE"
      CUR=$LIVE
    else
      echo "lb: cấu hình lỗi, giữ nguyên" >&2
    fi
  fi
  sleep "${CHECK_INTERVAL:-5}"
done
