# syntax=docker/dockerfile:1
# BE 앞단 nginx 이미지. 빌드 컨텍스트는 be/deploy/nginx/ 이다.
# 이미지 하나를 DEV와 PRD가 함께 쓰고, 환경 차이는 기동할 때 환경변수로 정한다.
#   NGINX_ENV       dev | prd. env/<값>.conf를 server 블록에 포함한다
#   UPSTREAM_PORTS  앱 컨테이너의 호스트 포트, 공백 구분. DEV "8080", PRD "8080 8081"
#   CERT_DOMAIN     HTTPS 도메인. 비우면 HTTP만 쓴다. 있으면 Let's Encrypt로 받아 443에서 TLS를 종단한다
#   CERT_STAGING    1이면 Let's Encrypt staging에서 받는다 (처음 확인용)
# 베이스 이미지는 태그와 멀티 아키텍처 digest로 고정한다. 올릴 때는 태그와 digest를 함께 바꾼다.
#   docker buildx imagetools inspect nginx:<버전>-alpine

ARG NGINX_IMAGE=nginx:1.30.9-alpine@sha256:f4d899d80aace5e118306956588eb256be0a1bcac97058d98e4788cd1c9082d5
FROM ${NGINX_IMAGE}

# 기본 사이트 설정을 지우고 우리 설정만 둔다. certbot은 인증서 발급·갱신, crond(busybox)가 하루 두 번 돌린다
RUN rm -f /etc/nginx/conf.d/default.conf \
 && apk add --no-cache certbot openssl \
 && mkdir -p /var/www/certbot /etc/letsencrypt

# templates/는 공식 이미지의 20-envsubst-on-templates.sh가 기동 때 conf.d/로 렌더링한다
COPY templates/ /etc/nginx/templates/
COPY snippets/ /etc/nginx/snippets/
COPY env/ /etc/nginx/env/
COPY --chmod=0755 docker-entrypoint.d/upstream.sh docker-entrypoint.d/tls.sh /docker-entrypoint.d/
COPY --chmod=0755 bin/ /usr/local/bin/
COPY crontabs/root /etc/crontabs/root
