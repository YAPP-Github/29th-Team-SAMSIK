#!/bin/sh
# 기동 때 CERT_DOMAIN으로 HTTP 전용인지 HTTPS인지 정하고 mode/ 아래 설정을 만든다.
#   CERT_DOMAIN 비어 있음  80번에서 바로 앱으로 프록시한다 (도메인이 생기기 전)
#   CERT_DOMAIN 있음      443에서 TLS를 종단하고 80번은 https로 리다이렉트한다
# 인증서는 Let's Encrypt(HTTP-01, webroot)로 받고 /etc/letsencrypt(호스트 볼륨)에 둔다.
# 인증서가 아직 없으면 임시 자체 서명 인증서로 nginx를 띄운 뒤, 백그라운드에서 발급하고 reload한다.
set -eu

mode=/etc/nginx/mode
mkdir -p "$mode"

if [ -z "${CERT_DOMAIN:-}" ]; then
  echo "CERT_DOMAIN이 비어 있어 HTTP만 씁니다"
  echo "include /etc/nginx/snippets/site.conf;" > "$mode/80.conf"
  : > "$mode/443.conf"
  exit 0
fi

case "$CERT_DOMAIN" in
  *[!a-z0-9.-]* | .* | *.) echo "CERT_DOMAIN 형식이 잘못되었습니다: '$CERT_DOMAIN'" >&2; exit 1 ;;
esac

echo 'location / { return 301 https://$host$request_uri; }' > "$mode/80.conf"
cat > "$mode/443.conf" <<CONF
server {
    listen 443 ssl default_server;
    http2 on;
    server_name ${CERT_DOMAIN};

    ssl_certificate     /etc/nginx/tls/fullchain.pem;
    ssl_certificate_key /etc/nginx/tls/privkey.pem;
    ssl_protocols TLSv1.2 TLSv1.3;
    ssl_session_cache shared:SSL:10m;
    ssl_session_timeout 1d;

    include /etc/nginx/snippets/site.conf;
}
CONF

# crond 작업은 컨테이너 환경변수를 물려받지 않는다. cert-renew.sh가 읽을 값을 남긴다
printf 'CERT_DOMAIN=%s\nCERT_STAGING=%s\n' "$CERT_DOMAIN" "${CERT_STAGING:-}" > /etc/nginx/cert.env

# 발급된 인증서가 있으면 그것을, 없으면 임시 인증서를 /etc/nginx/tls에 연결한다
/usr/local/bin/cert-link.sh

# 발급·갱신: 기동 직후 한 번, 이후 crond가 하루 두 번. 출력은 컨테이너 로그(CloudWatch)로 보낸다
# CERT_SKIP_ISSUE=1은 test.sh 전용이다. 발급 요청을 Let's Encrypt로 보내지 않는다
[ "${CERT_SKIP_ISSUE:-}" = "1" ] && exit 0
crond -b -l 8
nohup /usr/local/bin/cert-renew.sh --wait > /proc/1/fd/1 2>&1 &
