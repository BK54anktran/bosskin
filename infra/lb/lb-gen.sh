#!/bin/sh
# Sinh /etc/nginx/conf.d/lb.conf từ danh sách bản API ĐANG SỐNG (tham số: các tên miền, cách nhau khoảng trắng).
# Mỗi bản API là một project Vibe Host riêng nên cần đặt Host đúng tên miền của nó (ingress chọn project theo Host) —
# vì vậy không dùng khối `upstream` (một Host cho cả nhóm) mà chia khách bằng split_clients vào từng location có Host riêng.
# Dự phòng khi kết nối tới bản đã chọn thất bại (502): chỉ với GET/HEAD/OPTIONS thử bản kế tiếp (không thử lại POST/PUT để khỏi làm hai lần).
set -eu
OUT=${LB_CONF:-/etc/nginx/conf.d/lb.conf}
PORT=${LB_PORT:-8080}
SCHEME=${UPSTREAM_SCHEME:-https}
RESOLVER=${LB_RESOLVER:-$(awk '/^nameserver/ {print $2; exit}' /etc/resolv.conf)}
N=$#

# proxy_pass có biến chỉ hỏi DNS (resolver), bỏ qua /etc/hosts. Tên nào có trong /etc/hosts (vd. host.docker.internal do
# `docker run --add-host`) thì dùng thẳng IP đó làm đích; Host / SNI vẫn là tên gốc. Tên công khai (….tinhgon.xyz) đi qua DNS như thường.
target_of() {
  _h=${1%%:*}; _p=""; case "$1" in *:*) _p=":${1#*:}";; esac
  _ip=$(awk -v h="$_h" '$1 !~ /^#/ { for (i = 2; i <= NF; i++) if ($i == h) { print $1; exit } }' /etc/hosts 2>/dev/null)
  if [ -n "$_ip" ]; then echo "${_ip}${_p}"; else echo "$1"; fi
}
[ "$N" -ge 1 ] || { echo "lb-gen: không có bản API nào" >&2; exit 1; }

{
  echo "resolver ${RESOLVER:-127.0.0.11} valid=20s ipv6=off;"
  if [ "$N" -eq 1 ]; then
    echo 'map $request_id $lb_target { default @b1; }'
  else
    echo 'split_clients "${request_id}" $lb_target {'
    i=1; pct=$((100 / N))
    while [ $i -lt $N ]; do echo "  ${pct}% @b$i;"; i=$((i + 1)); done
    echo "  * @b$N;"
    echo '}'
  fi
  cat <<CONF
server {
  listen ${PORT};
  client_max_body_size 20m;
  server_tokens off;
  recursive_error_pages on;

  location = /lb-health { access_log off; default_type text/plain; return 200 "ok\n"; }
  location = /lb-status { access_log off; default_type text/plain; return 200 "live: $*\n"; }

  location / {
    error_page 418 = \$lb_target;
    return 418;
  }
CONF
  i=1
  for h in "$@"; do
    nxt=$(( i % N + 1 ))
    nxt_host=$(eval echo "\${$nxt}")
    cat <<CONF

  location @b$i {
    set \$up_host $(target_of "$h");
    proxy_pass ${SCHEME}://\$up_host;
    include /etc/nginx/lb-proxy.conf;
    proxy_set_header Host $h;
    proxy_ssl_name $h;
    add_header X-LB-Upstream $h always;
$( [ "$N" -gt 1 ] && echo "    proxy_intercept_errors off;
    error_page 502 = @b${i}_retry;" )
  }
CONF
    if [ "$N" -gt 1 ]; then
      cat <<CONF

  location @b${i}_retry {
    if (\$request_method !~ ^(GET|HEAD|OPTIONS)\$) { return 502; }
    set \$up_host $(target_of "$nxt_host");
    proxy_pass ${SCHEME}://\$up_host;
    include /etc/nginx/lb-proxy.conf;
    proxy_set_header Host $nxt_host;
    proxy_ssl_name $nxt_host;
    add_header X-LB-Upstream $nxt_host always;
  }
CONF
    fi
    i=$((i + 1))
  done
  echo "}"
} > "$OUT.tmp"
mv "$OUT.tmp" "$OUT"
