#!/usr/bin/env bash
# PR의 승인 조건 충족 여부를 계산한다. discord-notify, review-reminder가 함께 쓴다.
# 병합을 막지는 않는다. 알림에서 "승인 완료"와 리마인더 대상을 정하는 데만 쓴다.
#   spec/ 변경  FE 1명 이상 + BE 1명 이상 (팀 약속)
#   fe/ 변경    FE 1명 이상
#   be/ 변경    BE 1명 이상
#   그 외 공통   누구든 1명 이상
# 담당자는 base 브랜치의 .github/CODEOWNERS(/fe/, /be/ 줄)에서 읽는다 (PR에서 바꿔 우회 불가).
#
# 입력(env): GH_TOKEN, REPO, PR_NUMBER, BASE_SHA, HEAD_SHA
#            EXCLUDE_REVIEWER  (선택) 이 사람의 리뷰를 빼고 계산 — "이 승인으로 조건이 채워졌는지" 판단용
# 출력(stdout, key=value): spec, epic_spec, has_fe, has_be, need_fe, need_be, met, missing,
#                          approvers, changes_requested, fe_owners, be_owners (목록은 쉼표 구분)
set -euo pipefail

owners_file() {
  gh api "repos/$REPO/contents/.github/CODEOWNERS?ref=$1" -H 'Accept: application/vnd.github.raw' 2>/dev/null
}
CODEOWNERS=$(owners_file "$BASE_SHA" || owners_file "$HEAD_SHA" || true)
owners() { printf '%s\n' "$CODEOWNERS" | awk -v p="$1" '$1==p { for (i=2;i<=NF;i++) { sub(/^@/,"",$i); print tolower($i) } }'; }

FILES=$(gh api "repos/$REPO/pulls/$PR_NUMBER/files" --paginate --jq '.[].filename')
has() { printf '%s\n' "$FILES" | grep -q "^$1/"; }
SPEC=false; EPIC_SPEC=false; HAS_FE=false; HAS_BE=false
has spec && SPEC=true
printf '%s\n' "$FILES" | grep -qE '^spec/[^/]+/epic\.md$' && EPIC_SPEC=true
has fe && HAS_FE=true
has be && HAS_BE=true
NEED_FE=$HAS_FE; NEED_BE=$HAS_BE
if $SPEC; then NEED_FE=true; NEED_BE=true; fi

# 사람별 마지막 리뷰 상태 (COMMENTED는 상태를 바꾸지 않음)
EXCLUDE=$(printf '%s' "${EXCLUDE_REVIEWER:-}" | tr '[:upper:]' '[:lower:]')
LATEST=$(gh api "repos/$REPO/pulls/$PR_NUMBER/reviews" --paginate \
  | jq -rs --arg ex "$EXCLUDE" 'add // [] | map(select(.state != "COMMENTED" and .state != "PENDING"))
          | map(select((.user.login | ascii_downcase) != $ex))
          | group_by(.user.login | ascii_downcase) | map(last)
          | .[] | "\(.user.login | ascii_downcase) \(.state)"')
APPROVERS=$(printf '%s\n' "$LATEST" | awk '$2=="APPROVED"{print $1}')
CHANGES=$(printf '%s\n' "$LATEST" | awk '$2=="CHANGES_REQUESTED"{print $1}' | paste -sd, -)

count() { comm -12 <(printf '%s\n' "$1" | sort -u) <(printf '%s\n' "$APPROVERS" | sort -u) | grep -c . || true; }
MISSING=()
if $NEED_FE && [ "$(count "$(owners /fe/)")" -lt 1 ]; then MISSING+=(FE); fi
if $NEED_BE && [ "$(count "$(owners /be/)")" -lt 1 ]; then MISSING+=(BE); fi
if ! $NEED_FE && ! $NEED_BE && [ -z "$APPROVERS" ]; then MISSING+=("1명"); fi

echo "spec=$SPEC"
echo "epic_spec=$EPIC_SPEC"
echo "has_fe=$HAS_FE"
echo "has_be=$HAS_BE"
echo "need_fe=$NEED_FE"
echo "need_be=$NEED_BE"
echo "met=$([ ${#MISSING[@]} -eq 0 ] && echo true || echo false)"
echo "missing=$(IFS=,; echo "${MISSING[*]:-}")"
echo "approvers=$(printf '%s\n' "$APPROVERS" | paste -sd, -)"
echo "changes_requested=$CHANGES"
echo "fe_owners=$(owners /fe/ | paste -sd, -)"
echo "be_owners=$(owners /be/ | paste -sd, -)"
