#!/usr/bin/env bash
# 마이그레이션(src/main/resources/db/migration)으로 ERD 문서를 be/docs/erd에 생성한다. Docker가 필요하다.
# 로컬 DB에는 다른 브랜치의 테이블이 남을 수 있어 매번 임시 DB를 새로 띄우고, 끝나면 지운다.
# docs/erd는 통째로 다시 만드는 폴더라 직접 쓴 문서를 두지 않는다. 설정은 .tbls.yml
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

# 생성 결과가 사람마다 달라지지 않게 버전을 고정한다. PostgreSQL은 compose.yaml, Flyway는 Spring Boot가 쓰는 버전에 맞춘다
POSTGRES_IMAGE=postgres:18.7-alpine
FLYWAY_IMAGE=flyway/flyway:12.11.0
TBLS_IMAGE=ghcr.io/k1low/tbls:v1.98.0

NAME=samsik-erd-$$
cleanup() {
  docker rm -fv "$NAME" >/dev/null 2>&1 || true
  docker network rm "$NAME" >/dev/null 2>&1 || true
}
trap cleanup EXIT

docker network create "$NAME" >/dev/null
docker run -d --name "$NAME" --network "$NAME" \
  -e POSTGRES_DB=samsik -e POSTGRES_USER=erd -e POSTGRES_PASSWORD=erd \
  "$POSTGRES_IMAGE" >/dev/null

docker run --rm --network "$NAME" \
  -v "$PWD/src/main/resources/db/migration:/flyway/sql:ro" \
  "$FLYWAY_IMAGE" \
  -url="jdbc:postgresql://$NAME:5432/samsik" -user=erd -password=erd \
  -connectRetries=30 -validateMigrationNaming=true migrate

docker run --rm --network "$NAME" --user "$(id -u):$(id -g)" \
  -v "$PWD:/work" -w /work \
  -e TBLS_DSN="postgres://erd:erd@$NAME:5432/samsik?sslmode=disable" \
  "$TBLS_IMAGE" doc -c .tbls.yml --rm-dist
