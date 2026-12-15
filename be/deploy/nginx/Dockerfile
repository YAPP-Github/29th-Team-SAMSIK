# syntax=docker/dockerfile:1
# BE 앞단 nginx 이미지. 빌드 컨텍스트는 be/deploy/nginx/ 이다.
# 이미지 하나를 DEV와 PRD가 함께 쓰고, 환경 차이는 기동할 때 환경변수로 정한다 (entrypoint.sh 맨 위 주석).
# 베이스 이미지는 태그와 멀티 아키텍처 digest로 고정한다. 올릴 때는 태그와 digest를 함께 바꾼다.
#   docker buildx imagetools inspect nginx:<버전>-alpine

ARG NGINX_IMAGE=nginx:1.30.9-alpine@sha256:f4d899d80aace5e118306956588eb256be0a1bcac97058d98e4788cd1c9082d5
FROM ${NGINX_IMAGE}

# certbot은 인증서 발급·갱신, crond(busybox)가 하루 두 번(정각을 피해 03:17, 15:17 UTC) 돌린다
RUN rm -f /etc/nginx/conf.d/default.conf \
 && apk add --no-cache certbot openssl \
 && mkdir -p /var/www/certbot /etc/letsencrypt \
 && echo '17 3,15 * * * /usr/local/bin/cert.sh renew > /proc/1/fd/1 2>&1' > /etc/crontabs/root

# common.conf는 그대로 쓰고, 사이트(http.conf/https.conf)와 환경별 설정은 entrypoint.sh가 기동 때 연결한다
COPY conf/ /etc/nginx/samsik/
RUN ln -s /etc/nginx/samsik/common.conf /etc/nginx/conf.d/common.conf
COPY --chmod=0755 entrypoint.sh /docker-entrypoint.d/40-samsik.sh
COPY --chmod=0755 cert.sh /usr/local/bin/cert.sh
