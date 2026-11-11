#!/usr/bin/env bash
# Chạy thử cân bằng tải NHIỀU bản API ngay trên máy: MySQL (Docker) + N bản API thật (cổng 8081, 8082, …; mặc định N=2, tối đa 9) + nginx (cổng 8080).
# Mỗi bản Java cần ~0,5–0,8 GB RAM. Ví dụ 4 bản: N=4 tools/lb-local/run.sh up  (rồi N=4 ... test, N=4 ... down — mọi lệnh phải cùng N).
# Cần: Docker, Java 17+, và jar đã dựng (cd backend && mvn -q -DskipTests package). Không đụng DB dev: dùng MySQL riêng trong container.
#   tools/lb-local/run.sh up      # dựng MySQL + 2 bản API + nginx, chờ sống
#   tools/lb-local/run.sh test    # chạy các kiểm tra (chia tải, token dùng chéo, khoá đăng nhập chung, một bản chết, bản sống lại)
#   tools/lb-local/run.sh down    # dọn
set -u
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
JAR="$ROOT/backend/app/target/bosskin-1.0.0.jar"
WORK="${LB_LOCAL_DIR:-/tmp/bosskin-lb-local}"
DBPORT=33310; LB=http://localhost:8080
N=${N:-2}; case "$N" in [2-9]) ;; *) echo "N phải từ 2 đến 9"; exit 1;; esac
port() { echo $((8080 + $1)); }   # cổng của bản thứ i
SECRET="lb-local-test-secret-0123456789-abcdefghijklmnopqrstuvwxyz"
SYS_EMAIL="sysadmin@lb.local"; SYS_PASS="Lb-Local-Test-123"
mkdir -p "$WORK"

api_env() {  # $1 = id bản
  echo "DB_URL=jdbc:mysql://127.0.0.1:$DBPORT/bosskin?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh DB_USERNAME=root DB_PASSWORD=lbpw JWT_SECRET=$SECRET REQUIRE_SYSADMIN_2FA=false BOOTSTRAP_SYSADMIN_EMAIL=$SYS_EMAIL BOOTSTRAP_SYSADMIN_PASSWORD=$SYS_PASS APP_INSTANCE_ID=api-$1 TRUST_FORWARDED_FOR=true TRUSTED_PROXY_HOPS=1"
}
start_api() {  # $1 = id, $2 = cổng
  env $(api_env "$1") nohup java -jar "$JAR" --server.port="$2" > "$WORK/api$1.log" 2>&1 &
  echo $! > "$WORK/api$1.pid"
}
stop_api() {  # $1 = id bản; Git Bash trên Windows cần taskkill cho tiến trình Java
  local f="$WORK/api$1.pid"; [ -f "$f" ] || return 0
  local p; p=$(cat "$f")
  if command -v taskkill >/dev/null 2>&1; then
    local w; w=$(ps -W 2>/dev/null | awk -v p="$p" '$1==p {print $4}')
    [ -n "$w" ] && taskkill //F //PID "$w" >/dev/null 2>&1
  fi
  kill "$p" 2>/dev/null; kill -9 "$p" 2>/dev/null; rm -f "$f"; return 0
}
wait_health() { for _ in $(seq 1 90); do curl -fs "http://localhost:$1/actuator/health" 2>/dev/null | grep -q UP && return 0; sleep 2; done; echo "API cổng $1 không lên"; return 1; }

case "${1:-}" in
up)
  [ -f "$JAR" ] || { echo "Chưa có $JAR — chạy: cd backend && mvn -q -DskipTests package"; exit 1; }
  docker rm -f lb-local-mysql lb-local-lb >/dev/null 2>&1
  docker run -d --name lb-local-mysql -e MYSQL_ROOT_PASSWORD=lbpw -e MYSQL_DATABASE=bosskin -p $DBPORT:3306 mysql:8.0 >/dev/null
  until docker exec lb-local-mysql mysqladmin -uroot -plbpw ping 2>/dev/null | grep -q alive; do sleep 2; done; sleep 5
  start_api 1 8081; wait_health 8081 || exit 1       # bản 1 chạy migration trước, các bản còn lại khởi động song song
  for i in $(seq 2 $N); do start_api $i $(port $i); done
  for i in $(seq 2 $N); do wait_health $(port $i) || exit 1; done
  docker build -q -t bosskin-lb "$ROOT/infra/lb" >/dev/null
  # Không dùng --network host (Docker Desktop trên Windows/macOS không hỗ trợ): xuất cổng 8080 và gọi bản API qua host.docker.internal
  docker run -d --name lb-local-lb -p 8080:8080 --add-host host.docker.internal:host-gateway \
    -e UPSTREAMS="$(for i in $(seq 1 $N); do printf 'host.docker.internal:%s,' $(port $i); done | sed 's/,$//')" -e UPSTREAM_SCHEME=http \
    -e LB_PORT=8080 -e CHECK_INTERVAL=2 bosskin-lb >/dev/null
  for _ in $(seq 1 20); do curl -fs $LB/lb-health >/dev/null 2>&1 && break; sleep 1; done
  for _ in $(seq 1 15); do [ "$(curl -s $LB/lb-status 2>/dev/null | wc -w)" -ge $((N + 1)) ] && break; sleep 1; done
  ST=$(curl -s $LB/lb-status 2>/dev/null)
  [ -n "$ST" ] || { echo "nginx chưa nối được tới hai bản API (xem: docker logs lb-local-lb)"; exit 1; }
  echo "Sẵn sàng: LB $LB  |  $N bản API (:8081…:$(port $N))  |  $ST"
  ;;
test)
  FAIL=0
  ok()   { echo "  ✔ $1"; }
  bad()  { echo "  ✘ $1"; FAIL=1; }
  upstream_of() { curl -s -o /dev/null -D - "$@" | tr -d '\r' | awk -F': ' 'tolower($1)=="x-lb-upstream"{print $2}'; }
  live_count() { curl -s $LB/lb-status | tr ' ' '\n' | grep -c ':8'; }
  spread() {  # $1 = số lượt; in số lượt của từng cổng, trả về số bản có nhận tải
    for _ in $(seq 1 "$1"); do upstream_of $LB/actuator/health; done | sort | uniq -c | awk '{printf "%s×%s  ", $1, $2}'
  }

  echo "1) Chia tải: $((N * 10)) lượt /actuator/health qua nginx, $N bản"
  OUT=$(for _ in $(seq 1 $((N * 10))); do upstream_of $LB/actuator/health; done | sort | uniq -c)
  echo "$OUT" | awk '{printf "     %s lượt → %s\n", $1, $2}'
  GOT=$(echo "$OUT" | grep -c .)
  [ "$GOT" = "$N" ] && ok "cả $N bản đều nhận tải" || bad "chỉ $GOT/$N bản nhận tải"

  echo "2) Đăng nhập qua nginx, dùng token ở TẤT CẢ $N bản (stateless, cùng JWT_SECRET)"
  TOKEN=$(curl -s -X POST $LB/admin/auth/login -H 'Content-Type: application/json' -d "{\"email\":\"$SYS_EMAIL\",\"password\":\"$SYS_PASS\"}" | python3 -c 'import sys,json;print(json.load(sys.stdin).get("accessToken",""))' 2>/dev/null)
  [ -n "$TOKEN" ] && ok "đăng nhập được" || bad "đăng nhập thất bại"
  BADP=""
  for i in $(seq 1 $N); do P=$(port $i)
    C=$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $TOKEN" http://localhost:$P/admin/companies)
    [ "$C" = 200 ] || BADP="$BADP :$P=$C"
  done
  [ -z "$BADP" ] && ok "token dùng được ở cả $N bản" || bad "token lỗi ở:$BADP"

  echo "3) Khoá đăng nhập dùng chung: sai mật khẩu 5 lần qua nginx (rải đều các bản), rồi thử trực tiếp từng bản"
  U="locktest-$RANDOM@lb.local"
  for _ in 1 2 3 4 5; do curl -s -o /dev/null -X POST $LB/api/v1/auth/login -H 'Content-Type: application/json' -d "{\"email\":\"$U\",\"password\":\"sai-mat-khau-1\"}"; done
  BADP=""
  for i in $(seq 1 $N); do P=$(port $i)
    C=$(curl -s -o /dev/null -w '%{http_code}' -X POST http://localhost:$P/api/v1/auth/login -H 'Content-Type: application/json' -d "{\"email\":\"$U\",\"password\":\"sai-mat-khau-1\"}")
    [ "$C" = 429 ] || BADP="$BADP :$P=$C"
  done
  [ -z "$BADP" ] && ok "cả $N bản đều báo bị khoá (429)" || bad "bản không báo khoá:$BADP"

  echo "4) Tải song song: 100 yêu cầu có token, 20 luồng cùng lúc, qua nginx"
  CODES=$(seq 1 100 | xargs -P 20 -I{} curl -s -o /dev/null -w '%{http_code}\n' -H "Authorization: Bearer $TOKEN" $LB/admin/companies | sort | uniq -c | tr '\n' ' ')
  echo "     $CODES"; echo "$CODES" | grep -q "100 200" && ok "100/100 yêu cầu đều 200" || bad "có yêu cầu không phải 200"

  echo "5) Tắt dần: tắt bản $N, rồi tắt tiếp cho tới khi chỉ còn bản 1"
  for i in $(seq $N -1 2); do
    stop_api $i; sleep 8
    L=$(live_count); EXP=$((i - 1))
    BAD=0; for _ in $(seq 1 20); do C=$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $TOKEN" $LB/admin/companies); [ "$C" = 200 ] || BAD=$((BAD + 1)); done
    [ "$L" = "$EXP" ] && [ "$BAD" = 0 ] && ok "còn $EXP bản: nginx thấy $L bản, 20/20 yêu cầu 200" || bad "còn $EXP bản: nginx thấy $L bản, $BAD/20 yêu cầu lỗi"
  done

  echo "6) Bật lại tất cả: các bản được đưa vào lại và cùng nhận tải"
  for i in $(seq 2 $N); do start_api $i $(port $i); done
  for i in $(seq 2 $N); do wait_health $(port $i); done
  sleep 8
  L=$(live_count); echo "     nginx thấy $L/$N bản"
  OUT=$(for _ in $(seq 1 $((N * 10))); do upstream_of $LB/actuator/health; done | sort | uniq -c | wc -l)
  [ "$L" = "$N" ] && [ "$OUT" = "$N" ] && ok "cả $N bản nhận tải lại" || bad "chỉ $OUT/$N bản nhận tải sau khi bật lại"

  echo "7) Kết nối MySQL: $N bản × tối đa 10 kết nối mỗi bản"
  MAXC=$(docker exec lb-local-mysql mysql -uroot -plbpw -N -e "show variables like 'max_connections'" 2>/dev/null | awk '{print $2}')
  USED=$(docker exec lb-local-mysql mysql -uroot -plbpw -N -e "show status like 'Max_used_connections'" 2>/dev/null | awk '{print $2}')
  echo "     đã dùng tối đa $USED / $MAXC kết nối (giới hạn MySQL); cần dự phòng ≈ $((N * 10)) + vài kết nối quản trị"
  [ "$USED" -lt "$MAXC" ] && ok "chưa chạm giới hạn kết nối" || bad "chạm giới hạn kết nối MySQL"

  echo "8) Bảng chiếm lượt việc nền"
  docker exec lb-local-mysql mysql -uroot -plbpw bosskin -N -e "select count(*) from job_run_claims" >/dev/null 2>&1 && ok "job_run_claims có (V76)" || bad "thiếu bảng job_run_claims"
  [ $FAIL = 0 ] && echo "TẤT CẢ ĐẠT ($N bản)" || { echo "CÓ LỖI"; exit 1; }
  ;;
down)
  for i in $(seq 1 9); do stop_api $i; done
  docker rm -f lb-local-mysql lb-local-lb >/dev/null 2>&1; echo "đã dọn"
  ;;
*) echo "Dùng: $0 up | test | down"; exit 1;;
esac
