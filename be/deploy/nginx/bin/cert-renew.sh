#!/bin/sh
# 인증서가 없으면 발급하고, 있으면 만료가 가까울 때 갱신한다. 바뀌면 nginx를 reload한다.
# certbot renew는 이미 있는 인증서만 갱신하므로, 첫 발급이 실패해도 다음 실행에서 다시 발급을 시도한다.
#   --wait        nginx가 80번에서 응답할 때까지 기다린다 (기동 직후 실행용)
#   CERT_STAGING  1이면 Let's Encrypt staging(발급 한도 없음, 브라우저가 신뢰하지 않음)에서 받는다.
#                 staging과 실서버를 오가면 있는 인증서를 버리고 새로 받는다
set -eu

# crond에서 실행되면 환경변수가 없으므로 기동 때 tls.sh가 남긴 값을 읽는다
# shellcheck disable=SC1091
[ -n "${CERT_DOMAIN:-}" ] || { [ -f /etc/nginx/cert.env ] && . /etc/nginx/cert.env; }

[ -n "${CERT_DOMAIN:-}" ] || exit 0

if [ "${1:-}" = "--wait" ]; then
  i=0
  until wget -q -O /dev/null http://127.0.0.1/nginx-health 2>/dev/null; do
    i=$((i + 1))
    [ "$i" -le 60 ] || { echo "cert: nginx가 응답하지 않아 발급을 건너뜁니다"; exit 1; }
    sleep 1
  done
fi

live="/etc/letsencrypt/live/${CERT_DOMAIN}"
renewal="/etc/letsencrypt/renewal/${CERT_DOMAIN}.conf"
staging=""
[ "${CERT_STAGING:-}" = "1" ] && staging="--staging"

# 있는 인증서가 원하는 서버(staging/실서버)에서 받은 것인지
same_server() {
  if grep -q "acme-staging" "$renewal" 2>/dev/null; then [ -n "$staging" ]; else [ -z "$staging" ]; fi
}

if [ -s "$live/fullchain.pem" ] && same_server; then
  certbot renew --non-interactive --quiet --deploy-hook "nginx -s reload"
  echo "cert: 갱신 확인 완료 (${CERT_DOMAIN})"
  exit 0
fi

echo "cert: 인증서 발급 시도 (${CERT_DOMAIN}${staging:+, staging})"
# shellcheck disable=SC2086
if certbot certonly --webroot -w /var/www/certbot -d "$CERT_DOMAIN" $staging \
    --cert-name "$CERT_DOMAIN" --force-renewal \
    --non-interactive --agree-tos --register-unsafely-without-email; then
  /usr/local/bin/cert-link.sh
  nginx -s reload
  echo "cert: 발급 완료, nginx reload (${CERT_DOMAIN})"
else
  echo "cert: 발급 실패. DNS가 이 서버를 가리키는지, 80번 포트가 열려 있는지 확인하세요 (${CERT_DOMAIN})" >&2
  exit 1
fi
