#!/bin/sh
# 기동 때 NGINX_ENV, UPSTREAM_PORTS를 검사하고 upstream 블록을 만든다.
# 값이 틀리면 nginx를 띄우지 않고 실패해서 ECS 배포가 실패로 판정되게 한다.
set -eu

case "${NGINX_ENV:-}" in
  dev | prd) ;;
  *) echo "NGINX_ENV는 dev 또는 prd여야 합니다: '${NGINX_ENV:-}'" >&2; exit 1 ;;
esac

# snippets/site.conf가 포함할 환경별 설정
ln -sf "/etc/nginx/env/${NGINX_ENV}.conf" /etc/nginx/env/active.conf

if [ -z "${UPSTREAM_PORTS:-}" ]; then
  echo "UPSTREAM_PORTS가 비어 있습니다" >&2
  exit 1
fi

{
  echo "# upstream.sh가 UPSTREAM_PORTS로 만든 파일"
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
} > /etc/nginx/conf.d/00-upstream.conf
