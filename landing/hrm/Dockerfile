# Trang giới thiệu + trang trợ giúp (/help/) bằng Nginx — cho Vibe Host / nền tảng Docker.
# Ngữ cảnh build là thư mục landing/hrm/ nên trang trợ giúp (help/ ở gốc repo) lấy từ gói bosskin-help.tar.gz ở repo công khai
# bosskin-releases (release help-latest, do .github/workflows/site-check.yml đăng mỗi lần push main) — repo mã nguồn để private vẫn build được.
FROM alpine:3.20 AS help
ARG HELP_URL=https://github.com/BK54anktran/bosskin-releases/releases/download/help-latest/bosskin-help.tar.gz
ADD ${HELP_URL} /tmp/bosskin-help.tar.gz
RUN mkdir -p /out && tar -xzf /tmp/bosskin-help.tar.gz -C /out

FROM nginx:1.30-alpine
# Vá gói hệ điều hành của ảnh nền (Trivy 21/11/2026: libxml2, openssl, zlib) — lấy bản mới nhất trong kho Alpine
RUN apk upgrade --no-cache
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY . /usr/share/nginx/html
COPY --from=help /out /usr/share/nginx/html/help
RUN cd /usr/share/nginx/html && rm -f Dockerfile nginx.conf \
 && chmod -R a+rX /usr/share/nginx/html
EXPOSE 8080 3000
