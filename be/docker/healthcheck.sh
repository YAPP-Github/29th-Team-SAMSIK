#!/bin/bash
# 컨테이너 헬스체크. 실행 이미지에 curl이 없어서 bash의 /dev/tcp로 Actuator를 호출한다.
# DB를 보지 않는 liveness를 쓴다. DB 장애로 모든 태스크가 동시에 교체되지 않게 하려는 것이다 (README "운영").
# 응답이 HTTP 200이고 본문이 UP이면 0, 아니면 1로 끝난다.
set -euo pipefail

port="${SERVER_PORT:-8080}"

exec 3<>"/dev/tcp/127.0.0.1/${port}"
printf 'GET /actuator/health/liveness HTTP/1.0\r\nHost: localhost\r\n\r\n' >&3
response="$(timeout 3 cat <&3)"
exec 3<&-

head -n 1 <<<"$response" | grep -q ' 200 ' && grep -q '"status":"UP"' <<<"$response"
