# Bộ cân bằng tải cho API BossKin (nginx) — dùng khi chạy NHIỀU bản API (docs/runbook.md mục "Chạy nhiều bản API").
# Một project Vibe Host riêng, thư mục gốc infra/lb. Chỉ cần biến UPSTREAMS; một địa chỉ = chạy như proxy trong suốt tới 1 server.
FROM nginx:1.27-alpine
RUN apk add --no-cache curl
COPY lb-gen.sh /usr/local/bin/lb-gen.sh
COPY lb-watch.sh /usr/local/bin/lb-watch.sh
COPY lb-proxy.conf /etc/nginx/lb-proxy.conf
COPY 45-lb.sh /docker-entrypoint.d/45-lb.sh
RUN chmod 755 /usr/local/bin/lb-gen.sh /usr/local/bin/lb-watch.sh /docker-entrypoint.d/45-lb.sh \
 && rm -f /etc/nginx/conf.d/default.conf
# Danh sách tên miền của các bản API, cách nhau dấu phẩy, vd: bosskin-api.n1.tinhgon.xyz,bosskin-api-2.n1.tinhgon.xyz
ENV UPSTREAMS=
ENV LB_PORT=8080 HEALTH_PATH=/actuator/health CHECK_INTERVAL=5 UPSTREAM_SCHEME=https
EXPOSE 8080
