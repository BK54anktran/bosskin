#!/usr/bin/env bash
# Chạy thử cân bằng tải NHIỀU bản API ngay trên máy: MySQL (Docker) + 2 bản API thật (cổng 8081, 8082) + nginx (cổng 8080).
# Cần: Docker, Java 17+, và jar đã dựng (cd backend && mvn -q -DskipTests package). Không đụng DB dev: dùng MySQL riêng trong container.
#   tools/lb-local/run.sh up      # dựng MySQL + 2 bản API + nginx, chờ sống
#   tools/lb-local/run.sh test    # chạy các kiểm tra (chia tải, token dùng chéo, khoá đăng nhập chung, một bản chết, bản sống lại)
#   tools/lb-local/run.sh down    # dọn
set -u
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
JAR="$ROOT/backend/app/target/bosskin-1.0.0.jar"
WORK="${LB_LOCAL_DIR:-/tmp/bosskin-lb-local}"
DBPORT=33310; LB=http://localhost:8080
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
  start_api 1 8081; wait_health 8081 || exit 1       # bản 1 chạy migration trước
  start_api 2 8082; wait_health 8082 || exit 1
  docker build -q -t bosskin-lb "$ROOT/infra/lb" >/dev/null
  # Không dùng --network host (Docker Desktop trên Windows/macOS không hỗ trợ): xuất cổng 8080 và gọi bản API qua host.docker.internal
  docker run -d --name lb-local-lb -p 8080:8080 --add-host host.docker.internal:host-gateway \
    -e UPSTREAMS="host.docker.internal:8081,host.docker.internal:8082" -e UPSTREAM_SCHEME=http \
    -e LB_PORT=8080 -e CHECK_INTERVAL=2 bosskin-lb >/dev/null
  for _ in $(seq 1 20); do curl -fs $LB/lb-health >/dev/null 2>&1 && break; sleep 1; done
  for _ in $(seq 1 15); do curl -s $LB/lb-status 2>/dev/null | grep -q 8082 && break; sleep 1; done
  ST=$(curl -s $LB/lb-status 2>/dev/null)
  [ -n "$ST" ] || { echo "nginx chưa nối được tới hai bản API (xem: docker logs lb-local-lb)"; exit 1; }
  echo "Sẵn sàng: LB $LB  |  API1 :8081  API2 :8082  |  $ST"
  ;;
test)
  FAIL=0
  ok()   { echo "  ✔ $1"; }
  bad()  { echo "  ✘ $1"; FAIL=1; }
  upstream_of() { curl -s -o /dev/null -D - "$@" | tr -d '\r' | awk -F': ' 'tolower($1)=="x-lb-upstream"{print $2}'; }

  echo "1) Chia tải: 20 lượt /actuator/health qua nginx"
  CNT=$(for _ in $(seq 1 20); do upstream_of $LB/actuator/health; done | sort | uniq -c | tr '\n' ' ')
  echo "     $CNT"; echo "$CNT" | grep -q 8081 && echo "$CNT" | grep -q 8082 && ok "cả hai bản đều nhận tải" || bad "một bản không nhận tải"

  echo "2) Đăng nhập qua nginx, dùng token ở CẢ HAI bản (stateless, cùng JWT_SECRET)"
  TOKEN=$(curl -s -X POST $LB/admin/auth/login -H 'Content-Type: application/json' -d "{\"email\":\"$SYS_EMAIL\",\"password\":\"$SYS_PASS\"}" | python3 -c 'import sys,json;print(json.load(sys.stdin).get("accessToken",""))')
  [ -n "$TOKEN" ] && ok "đăng nhập được" || { bad "đăng nhập thất bại"; }
  for P in 8081 8082; do
    C=$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $TOKEN" http://localhost:$P/admin/companies)
    [ "$C" = 200 ] && ok "token dùng được ở :$P" || bad "token ở :$P trả $C"
  done

  echo "3) Khoá đăng nhập dùng chung: sai mật khẩu 5 lần qua nginx, rồi thử trực tiếp từng bản"
  U="locktest-$RANDOM@lb.local"
  for _ in 1 2 3 4 5; do curl -s -o /dev/null -X POST $LB/api/v1/auth/login -H 'Content-Type: application/json' -d "{\"email\":\"$U\",\"password\":\"sai-mat-khau-1\"}"; done
  for P in 8081 8082; do
    C=$(curl -s -o /dev/null -w '%{http_code}' -X POST http://localhost:$P/api/v1/auth/login -H 'Content-Type: application/json' -d "{\"email\":\"$U\",\"password\":\"sai-mat-khau-1\"}")
    [ "$C" = 429 ] && ok ":$P báo bị khoá (429)" || bad ":$P trả $C (kỳ vọng 429)"
  done

  echo "4) Tắt bản 2: nginx loại sau vài giây, mọi yêu cầu sang bản 1"
  stop_api 2; sleep 8
  echo "     $(curl -s $LB/lb-status)"
  BAD=0; for _ in $(seq 1 15); do C=$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $TOKEN" $LB/admin/companies); [ "$C" = 200 ] || BAD=1; done
  [ $BAD = 0 ] && ok "15/15 yêu cầu qua nginx đều 200 khi chỉ còn bản 1" || bad "có yêu cầu lỗi khi chỉ còn bản 1"

  echo "5) Bật lại bản 2: được đưa vào lại"
  start_api 2 8082; wait_health 8082 && sleep 6
  echo "     $(curl -s $LB/lb-status)"
  curl -s $LB/lb-status | grep -q 8082 && ok "bản 2 nhận tải lại" || bad "bản 2 chưa được đưa vào lại"

  echo "6) Việc nền không chạy đôi: hai bản cùng sống, bảng chiếm lượt tồn tại"
  docker exec lb-local-mysql mysql -uroot -plbpw bosskin -N -e "select count(*) from job_run_claims" >/dev/null 2>&1 && ok "job_run_claims có (V76)" || bad "thiếu bảng job_run_claims"
  [ $FAIL = 0 ] && echo "TẤT CẢ ĐẠT" || { echo "CÓ LỖI"; exit 1; }
  ;;
down)
  stop_api 1; stop_api 2
  docker rm -f lb-local-mysql lb-local-lb >/dev/null 2>&1; echo "đã dọn"
  ;;
*) echo "Dùng: $0 up | test | down"; exit 1;;
esac
