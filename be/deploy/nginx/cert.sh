#!/bin/sh
# Let's Encrypt 인증서 (HTTP-01, webroot). 인증서는 /etc/letsencrypt(호스트 볼륨)에 둔다.
#   cert.sh link            /etc/nginx/tls에 발급된 인증서를, 없으면 임시 자체 서명 인증서를 연결한다
#   cert.sh renew [--wait]  없으면 발급, 있으면 만료가 가까울 때 갱신하고 nginx를 reload한다.
#                           --wait은 nginx가 80번에서 응답할 때까지 기다린다 (기동 직후 실행용)
# certbot renew는 이미 있는 인증서만 갱신하므로, 첫 발급이 실패해도 다음 renew에서 다시 발급을 시도한다.
# CERT_STAGING=1이면 staging에서 받는다. staging과 실서버를 오가면 있는 인증서를 버리고 새로 받는다
set -eu
# crond는 PATH를 짧게 준다. certbot, nginx, openssl을 찾을 수 있게 맞춘다
export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin

# crond에서 실행되면 환경변수가 없으므로 기동 때 entrypoint.sh가 남긴 값을 읽는다
# shellcheck disable=SC1091
[ -n "${CERT_DOMAIN:-}" ] || { [ -f /etc/nginx/cert.env ] && . /etc/nginx/cert.env; }
[ -n "${CERT_DOMAIN:-}" ] || exit 0

live="/etc/letsencrypt/live/${CERT_DOMAIN}"
renewal="/etc/letsencrypt/renewal/${CERT_DOMAIN}.conf"
tls=/etc/nginx/tls

link() {
  mkdir -p "$tls"
  if [ -s "$live/fullchain.pem" ] && [ -s "$live/privkey.pem" ]; then
    ln -sfn "$live/fullchain.pem" "$tls/fullchain.pem"
    ln -sfn "$live/privkey.pem" "$tls/privkey.pem"
    return
  fi
  echo "cert: 발급된 인증서가 없어 임시 자체 서명 인증서를 씁니다 (${CERT_DOMAIN})"
  openssl req -x509 -nodes -newkey rsa:2048 -days 30 -subj "/CN=${CERT_DOMAIN}" \
    -keyout "$tls/selfsigned.key" -out "$tls/selfsigned.crt" 2>/dev/null
  ln -sfn "$tls/selfsigned.crt" "$tls/fullchain.pem"
  ln -sfn "$tls/selfsigned.key" "$tls/privkey.pem"
}

renew() {
  if [ "${1:-}" = "--wait" ]; then
    i=0
    until wget -q -O /dev/null http://127.0.0.1/nginx-health 2>/dev/null; do
      i=$((i + 1))
      [ "$i" -le 60 ] || { echo "cert: nginx가 응답하지 않아 발급을 건너뜁니다"; exit 1; }
      sleep 1
    done
  fi

  staging=""
  [ "${CERT_STAGING:-}" = "1" ] && staging="--staging"

  # 있는 인증서가 원하는 서버(staging/실서버)에서 받은 것이면 갱신만 한다
  if [ -s "$live/fullchain.pem" ]; then
    if grep -q "acme-staging" "$renewal" 2>/dev/null; then was=1; else was=""; fi
    if [ "$was" = "${staging:+1}" ]; then
      # 지금 도메인만 갱신한다. 도메인을 바꾼 뒤 볼륨에 남은 옛 인증서의 갱신 실패가 전체를 실패로 만들지 않게 한다
      certbot renew --cert-name "$CERT_DOMAIN" --non-interactive --quiet --deploy-hook "nginx -s reload"
      echo "cert: 갱신 확인 완료 (${CERT_DOMAIN})"
      return
    fi
  fi

  echo "cert: 인증서 발급 시도 (${CERT_DOMAIN}${staging:+, staging})"
  # shellcheck disable=SC2086
  if certbot certonly --webroot -w /var/www/certbot -d "$CERT_DOMAIN" $staging \
      --cert-name "$CERT_DOMAIN" --force-renewal \
      --non-interactive --agree-tos --register-unsafely-without-email; then
    link
    nginx -s reload
    echo "cert: 발급 완료, nginx reload (${CERT_DOMAIN})"
  else
    echo "cert: 발급 실패. DNS가 이 서버를 가리키는지, 80번 포트가 열려 있는지 확인하세요 (${CERT_DOMAIN})" >&2
    exit 1
  fi
}

case "${1:-}" in
  link) link ;;
  renew) shift; renew "$@" ;;
  *) echo "사용: cert.sh link | renew [--wait]" >&2; exit 2 ;;
esac
