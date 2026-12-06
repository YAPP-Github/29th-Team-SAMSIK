#!/usr/bin/env bash
# 매일 아침(9시 KST) 열린 PR의 디스코드 스레드에 리뷰 리마인더를 남긴다.
#   생성 후 REMINDER_HOURS(기본 24) 이상, 승인 조건 미충족, 수정 요청 상태가 아닌 PR에
#   "리뷰 대기 N일째". 부족한 쪽(FE/BE) 담당자 중 아직 승인하지 않은 사람을 멘션
# 대상 PR: int 외 모든 브랜치 대상, draft 아님
# 입력(env): discord-lib.sh 입력 + REMINDER_HOURS
set -euo pipefail
DIR=$(cd "$(dirname "$0")" && pwd)
source "$DIR/discord-lib.sh"
if [ -z "${BOT_TOKEN:-}" ]; then echo "::warning::DISCORD_BOT_TOKEN이 없어 건너뜁니다."; exit 0; fi
QUIET_HOURS=0-0  # 이 작업의 메시지는 알림이 가야 한다
HOURS=${REMINDER_HOURS:-24}
NOW=$(date -u +%s)
to_epoch() { date -u -d "$1" +%s 2>/dev/null || date -u -j -f '%Y-%m-%dT%H:%M:%SZ' "$1" +%s; }

gh api "repos/$REPO/pulls?state=open&per_page=100" --paginate \
  --jq '.[] | select(.draft | not) | select(.base.ref != "int")
        | [.number, .created_at, .user.login, .base.sha, .head.sha] | @tsv' |
while IFS=$'\t' read -r PR_NUMBER CREATED AUTHOR BASE_SHA HEAD_SHA; do
  LINE=$(state_comment "$PR_NUMBER")
  if [ -z "$LINE" ]; then echo "#$PR_NUMBER 스레드 없음: 건너뜀"; continue; fi
  BODY=${LINE#*$'\t'}
  FORUM=$(state_get "$BODY" forum); THREAD=$(state_get "$BODY" thread)

  # 리뷰 리마인더 대상인지 계산
  REMIND=""; REMIND_IDS=""
  AGE_H=$(( (NOW - $(to_epoch "$CREATED")) / 3600 ))
  if [ "$AGE_H" -ge "$HOURS" ]; then
    STATUS=$(PR_NUMBER=$PR_NUMBER BASE_SHA=$BASE_SHA HEAD_SHA=$HEAD_SHA "$DIR/approval-status.sh")
    if [ "$(get met "$STATUS")" != true ] && [ -z "$(get changes_requested "$STATUS")" ]; then
      MISSING=$(get missing "$STATUS")
      WHO=""
      in_list FE "$MISSING" && WHO="$WHO,$(get fe_owners "$STATUS")"
      in_list BE "$MISSING" && WHO="$WHO,$(get be_owners "$STATUS")"
      [ -z "$WHO" ] && WHO=$(gh api "repos/$REPO/pulls/$PR_NUMBER/requested_reviewers" --jq '[.users[].login] | join(",")')
      WHO=$(minus "$WHO" "$AUTHOR,$(get approvers "$STATUS")")
      REMIND="⏰ **리뷰 대기 $(( AGE_H / 24 ))일째**: $(printf '%s' "$MISSING" | sed 's/,/·/g') 승인 필요 $(mentions "$WHO")"
      REMIND_IDS=$(mention_ids "$WHO")
    fi
  fi

  if [ -n "$REMIND" ]; then
    post_in_thread "$THREAD" "$REMIND" "$REMIND_IDS"
    echo "#$PR_NUMBER 리마인더 → $FORUM"
  fi
done
