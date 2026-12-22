#!/usr/bin/env bash
# nginx 이미지의 설정을 DEV와 PRD 값, HTTP 전용과 HTTPS로 각각 검사한다. 하나라도 실패하면 1로 끝난다.
# PRD 전용 설정은 DEV에서 실행되지 않으므로 배포 전에 여기서 문법 오류를 잡는다.
# HTTPS는 임시 자체 서명 인증서로 띄워 본다. Let's Encrypt에는 요청하지 않는다(CERT_SKIP_ISSUE=1).
#   사용: be/deploy/nginx/test.sh <이미지>
set -euo pipefail

image="$1"
domain="api.example.test"

check() {
  echo "nginx -t: NGINX_ENV=$1 UPSTREAM_PORTS=\"$2\" CERT_DOMAIN=\"$3\""
  docker run --rm -e NGINX_ENV="$1" -e UPSTREAM_PORTS="$2" -e CERT_DOMAIN="$3" -e CERT_SKIP_ISSUE=1 \
    "$image" nginx -t
}
check dev "8080" ""
check prd "8080 8081" ""
check dev "8080" "$domain"
check prd "8080 8081" "$domain"

# 잘못된 값이면 nginx를 띄우지 않아야 ECS 배포가 실패로 판정된다
reject() { # 설명, 환경변수...
  local name="$1"; shift
  echo "기동하지 않아야 함: $name"
  if docker run --rm -e NGINX_ENV=dev -e UPSTREAM_PORTS=8080 -e CERT_SKIP_ISSUE=1 "$@" "$image" nginx -t; then
    echo "실패: $name 값으로 기동했다" >&2
    exit 1
  fi
}
reject "CERT_DOMAIN 공백" -e CERT_DOMAIN='bad domain'
reject "CERT_STAGING=true" -e CERT_DOMAIN="$domain" -e CERT_STAGING=true
reject "CERT_STAGING=yes" -e CERT_DOMAIN="$domain" -e CERT_STAGING=yes
check_staging_ok() {
  echo "CERT_STAGING=1은 기동한다"
  docker run --rm -e NGINX_ENV=dev -e UPSTREAM_PORTS=8080 -e CERT_SKIP_ISSUE=1 \
    -e CERT_DOMAIN="$domain" -e CERT_STAGING=1 "$image" nginx -t
}
check_staging_ok

# 띄워서 응답을 본다. 앱이 없으므로 앱으로 가는 요청은 502가 정상이다
expect() { # 이름, 기대 코드, curl 인자...
  local name="$1" want="$2"; shift 2
  local got
  got=$(curl -s -o /dev/null -w '%{http_code}' --max-time 5 "$@")
  if [ "$got" != "$want" ]; then echo "실패: $name: $want 기대, $got 받음" >&2; exit 1; fi
  echo "ok: $name ($got)"
}

run() { # 컨테이너 이름, CERT_DOMAIN
  docker run -d --rm --name "$1" -p 127.0.0.1::80 -p 127.0.0.1::443 \
    -e NGINX_ENV=prd -e UPSTREAM_PORTS=8080 -e CERT_DOMAIN="$2" -e CERT_SKIP_ISSUE=1 "$image" >/dev/null
  for _ in $(seq 20); do
    docker exec "$1" wget -q -O /dev/null http://127.0.0.1/nginx-health 2>/dev/null && return 0
    sleep 0.5
  done
  docker logs "$1" >&2; return 1
}

http_name="nginx-test-http-$$"
https_name="nginx-test-https-$$"
trap 'docker rm -f "$http_name" "$https_name" >/dev/null 2>&1 || true' EXIT

echo "HTTP 전용 (CERT_DOMAIN 비어 있음)"
run "$http_name" ""
p80=$(docker port "$http_name" 80/tcp | head -1)
expect "헬스체크" 200 "http://$p80/nginx-health"
expect "앱으로 프록시" 502 "http://$p80/api"
expect "PRD actuator 차단" 404 "http://$p80/actuator/env"

echo "HTTPS (CERT_DOMAIN=$domain, 임시 인증서)"
run "$https_name" "$domain"
p80=$(docker port "$https_name" 80/tcp | head -1)
p443=$(docker port "$https_name" 443/tcp | head -1)
expect "80번 헬스체크는 리다이렉트하지 않는다" 200 "http://$p80/nginx-health"
expect "80번은 https로 리다이렉트" 301 -H "Host: $domain" "http://$p80/api"
expect "acme 경로는 리다이렉트하지 않는다" 404 "http://$p80/.well-known/acme-challenge/x"
expect "443 앱으로 프록시" 502 -k --resolve "$domain:${p443##*:}:127.0.0.1" "https://$domain:${p443##*:}/api"
expect "443 PRD actuator 차단" 404 -k --resolve "$domain:${p443##*:}:127.0.0.1" "https://$domain:${p443##*:}/actuator/env"
location=$(curl -s -o /dev/null -w '%{redirect_url}' -H "Host: $domain" "http://$p80/api?a=1")
[ "$location" = "https://$domain/api?a=1" ] || { echo "실패: 리다이렉트 위치 $location" >&2; exit 1; }
echo "ok: 리다이렉트 위치 ($location)"
