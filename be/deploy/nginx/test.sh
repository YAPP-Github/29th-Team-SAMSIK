#!/usr/bin/env bash
# nginx 이미지의 설정을 DEV와 PRD 값으로 각각 검사한다. 하나라도 실패하면 1로 끝난다.
# PRD 전용 설정은 DEV에서 실행되지 않으므로 배포 전에 여기서 문법 오류를 잡는다.
#   사용: be/deploy/nginx/test.sh <이미지>
set -euo pipefail

image="$1"
check() {
  echo "nginx -t: NGINX_ENV=$1 UPSTREAM_PORTS=\"$2\""
  docker run --rm -e NGINX_ENV="$1" -e UPSTREAM_PORTS="$2" "$image" nginx -t
}
check dev "8080"
check prd "8080 8081"
