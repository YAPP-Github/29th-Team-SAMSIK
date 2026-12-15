#!/bin/sh
# /etc/nginx/tls/{fullchain,privkey}.pem을 Let's Encrypt 인증서에 연결한다.
# 아직 발급 전이면 임시 자체 서명 인증서를 만들어 연결한다(nginx가 인증서 없이는 뜨지 않으므로).
set -eu

live="/etc/letsencrypt/live/${CERT_DOMAIN}"
tls=/etc/nginx/tls
mkdir -p "$tls"

if [ -s "$live/fullchain.pem" ] && [ -s "$live/privkey.pem" ]; then
  ln -sfn "$live/fullchain.pem" "$tls/fullchain.pem"
  ln -sfn "$live/privkey.pem" "$tls/privkey.pem"
  exit 0
fi

echo "발급된 인증서가 없어 임시 자체 서명 인증서를 씁니다: ${CERT_DOMAIN}"
openssl req -x509 -nodes -newkey rsa:2048 -days 30 -subj "/CN=${CERT_DOMAIN}" \
  -keyout "$tls/selfsigned.key" -out "$tls/selfsigned.crt" 2>/dev/null
ln -sfn "$tls/selfsigned.crt" "$tls/fullchain.pem"
ln -sfn "$tls/selfsigned.key" "$tls/privkey.pem"
