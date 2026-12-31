#!/usr/bin/env bash
# 지난 배포 이후 파트 폴더(fe/·be/)를 바꾼 커밋에서 Jira 티켓 key를 모은다.
# 사용: release-collect.sh <fe|be> [since]    저장소 루트에서 실행한다
#   시작점: HEAD에 포함된 최신 {part}-deploy-* 태그 → 없으면 since → 그것도 없으면 전체 기록
# 출력 ($GITHUB_OUTPUT에 그대로 붙일 수 있는 형식):
#   from-ref=fe-deploy-20260101-1200
#   keys=SAM-1 SAM-2
set -euo pipefail

PART=${1:?part(fe 또는 be)가 필요합니다}
SINCE=${2:-}

# 태그 이름에 시각이 있어 이름 역순의 첫 번째가 최신이다
FROM=$(git for-each-ref --merged HEAD --sort=-refname --count=1 --format='%(refname:short)' "refs/tags/$PART-deploy-[0-9]*")
FROM=${FROM:-$SINCE}

RANGE=HEAD
if [ -n "$FROM" ]; then
  START=$(git rev-parse --verify --quiet --end-of-options "$FROM^{commit}") || {
    echo "::error::수집 시작점을 커밋으로 찾을 수 없습니다. since 값을 확인하세요." >&2
    exit 1
  }
  RANGE="$START..HEAD"
fi

# 경로 필터만 쓰면 병합 커밋이 빠져서 둘로 나눠 모은다.
#   일반 커밋: 병합된 브랜치 안쪽까지 모두
#   병합 커밋: main에 직접 병합된 것 중 main 기준으로 파트 폴더를 바꾼 것만.
#     --first-parent가 없으면 다른 파트의 PR 병합이나 main을 브랜치로 당겨온 병합까지 섞인다
LOG=$(
  git log --no-merges --full-history --format=%B "$RANGE" -- "$PART/"
  git log --merges --first-parent --format=%B "$RANGE" -- "$PART/"
)
KEYS=$(printf '%s\n' "$LOG" | grep -oiE '(^|[^A-Za-z])SAM-[0-9]+' | grep -oiE 'SAM-[0-9]+' | tr '[:lower:]' '[:upper:]' | sort -uV | paste -sd ' ' - || true)

echo "from-ref=$FROM"
echo "keys=$KEYS"
