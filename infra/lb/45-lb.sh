#!/bin/sh
# Chạy trước nginx (docker-entrypoint.d): dựng cấu hình lần đầu từ UPSTREAMS rồi bật trình theo dõi sức khoẻ nền.
set -eu
RAW=$(echo "${UPSTREAMS:-}" | tr ',;' '  ')
HOSTS=""
for u in $RAW; do
  u=${u#https://}; u=${u#http://}; u=${u%%/*}
  case "$u" in ''|*[!A-Za-z0-9.:-]*) echo "UPSTREAMS: tên miền không hợp lệ: $u" >&2; exit 1;; esac
  HOSTS="$HOSTS $u"
done
HOSTS=$(echo $HOSTS)
[ -n "$HOSTS" ] || { echo "Chưa đặt UPSTREAMS (vd. bosskin-api.n1.tinhgon.xyz)" >&2; exit 1; }
/usr/local/bin/lb-gen.sh $HOSTS
# trình theo dõi chạy nền (nginx là tiến trình chính)
( sleep 3; exec /usr/local/bin/lb-watch.sh "$HOSTS" ) >/proc/1/fd/1 2>/proc/1/fd/2 &
