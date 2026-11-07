# Bản web BossKin Kho — phục vụ bằng Nginx gói web đã build sẵn (giống apps/hrm/Dockerfile).
# Địa chỉ backend: đặt biến môi trường API_HOST cho container lúc chạy (ghi vào env.js, không cần build lại).
#
# KHÔNG build Flutter ở đây: gói web do GitHub Actions build sẵn (.github/workflows/warehouse-build.yml → release "web-warehouse-latest")
# và tải về lúc build image (Vibe Host chỉ chờ ~5 phút, cài Flutter + build từ đầu sẽ vượt mốc).
# Quy trình: push main → chờ workflow "Warehouse build" đăng xong gói web → triển khai lại project Vibe Host của app Kho.
FROM nginx:1.27-alpine
ARG WEB_URL=https://github.com/BK54anktran/bosskin-releases/releases/download/web-warehouse-latest/bosskin-warehouse-web.tar.gz
ADD ${WEB_URL} /tmp/bosskin-web.tar.gz
RUN rm -rf /usr/share/nginx/html/* \
 && tar -xzf /tmp/bosskin-web.tar.gz -C /usr/share/nginx/html \
 && rm /tmp/bosskin-web.tar.gz \
 && chmod -R a+rX /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY docker/40-env.sh /docker-entrypoint.d/40-env.sh
RUN chmod 644 /etc/nginx/conf.d/default.conf && chmod 755 /docker-entrypoint.d/40-env.sh
ENV API_HOST=
EXPOSE 8080 3000
