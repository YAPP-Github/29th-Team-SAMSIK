#!/bin/sh
# 기동 때 환경변수를 검사하고 설정을 준비한다. 공식 nginx 이미지가 nginx를 띄우기 전에 실행한다(/docker-entrypoint.d/).
# 값이 틀리면 nginx를 띄우지 않고 실패해서 ECS 배포가 실패로 판정되게 한다.
#   NGINX_ENV       dev | prd. prd면 conf/prd.conf(문서·actuator 차단)를 포함한다
#   UPSTREAM_PORTS  앱 컨테이너의 호스트 포트, 공백 구분. DEV "8080", PRD "8080 8081"
#   CERT_DOMAIN     비어 있으면 HTTP만(conf/http.conf). 있으면 HTTPS(conf/https.conf)와 Let's Encrypt
#   CERT_STAGING    1이면 Let's Encrypt staging에서 받는다. 빈 값과 1만 받는다
#   CERT_SKIP_ISSUE 1이면 발급을 시도하지 않는다 (test.sh 전용)
set -eu

conf=/etc/nginx/samsik

# 1. 환경별 설정
case "${NGINX_ENV:-}" in
  prd) ln -sf "$conf/prd.conf" "$conf/env.conf" ;;
  dev) : > "$conf/env.conf" ;;
  *) echo "NGINX_ENV는 dev 또는 prd여야 합니다: '${NGINX_ENV:-}'" >&2; exit 1 ;;
esac

# 2. upstream
[ -n "${UPSTREAM_PORTS:-}" ] || { echo "UPSTREAM_PORTS가 비어 있습니다" >&2; exit 1; }
{
  echo "upstream be {"
  for port in $UPSTREAM_PORTS; do
    case "$port" in
      *[!0-9]* | '') echo "UPSTREAM_PORTS에 숫자가 아닌 값이 있습니다: '$port'" >&2; exit 1 ;;
    esac
    # 서버를 빼지 않는다. 같은 호스트라 연결 거부가 바로 돌아오고, proxy_next_upstream이 요청마다 다른 서버로 넘긴다.
    # max_fails=1이면 갱신 중 거부 한 번에 서버가 빠지고, blue와 green이 모두 빠지면 502가 난다 (PRD blue/green 갱신 중)
    echo "    server 127.0.0.1:${port} max_fails=0;"
  done
  echo "}"
} > /etc/nginx/conf.d/upstream.conf

# true, yes 같은 값을 조용히 실서버 발급으로 처리하지 않는다 (staging 확인 단계에서 실수하기 쉽다)
case "${CERT_STAGING:-}" in
  '' | 1) ;;
  *) echo "CERT_STAGING은 비우거나 1이어야 합니다: '${CERT_STAGING}'" >&2; exit 1 ;;
esac

# 3. HTTP 전용 / HTTPS
if [ -z "${CERT_DOMAIN:-}" ]; then
  echo "CERT_DOMAIN이 비어 있어 HTTP만 씁니다"
  ln -sf "$conf/http.conf" /etc/nginx/conf.d/site.conf
  exit 0
fi

case "$CERT_DOMAIN" in
  *[!a-z0-9.-]* | .* | *.) echo "CERT_DOMAIN 형식이 잘못되었습니다: '$CERT_DOMAIN'" >&2; exit 1 ;;
esac
ln -sf "$conf/https.conf" /etc/nginx/conf.d/site.conf

# crond 작업은 컨테이너 환경변수를 물려받지 않는다. cert.sh가 읽을 값을 남긴다
printf 'CERT_DOMAIN=%s\nCERT_STAGING=%s\n' "$CERT_DOMAIN" "${CERT_STAGING:-}" > /etc/nginx/cert.env

# 발급된 인증서가 있으면 그것을, 없으면 임시 인증서를 연결한다 (nginx는 인증서 없이 뜨지 않는다)
cert.sh link

# 발급·갱신: 기동 직후 한 번, 이후 crond가 하루 두 번. 출력은 컨테이너 로그(CloudWatch)로 보낸다
[ "${CERT_SKIP_ISSUE:-}" = "1" ] && exit 0
crond -b -l 8
nohup cert.sh renew --wait > /proc/1/fd/1 2>&1 &
