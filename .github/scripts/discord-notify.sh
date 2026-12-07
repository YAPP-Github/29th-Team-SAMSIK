#!/usr/bin/env bash
# PR 이벤트를 디스코드 포럼으로 알린다. PR 하나 = 포럼 글(스레드) 하나, 상태는 포럼 태그로 표시.
#   PR 등록·리뷰 준비   포럼 글 생성(리뷰 중), 리뷰어 멘션, PR에 스레드 링크 댓글(스레드 정보 저장)
#                      명세 PR이면 SPEC_WATCHERS(기획 등 참고할 사람)도 이 글에서 한 번만 멘션
#   변경 요청          수정 요청 태그, 작성자 멘션
#   수정 요청 뒤 커밋   리뷰 중 태그, 변경 요청한 리뷰어 멘션
#   승인              승인 조건이 이번 승인으로 처음 채워졌을 때만 승인됨 태그, 작성자 멘션
#   병합·닫힘          카드 수정, 병합됨/닫힘 태그, 스레드 닫기(보관). 메시지는 남기지 않음
#   다시 열림          스레드 다시 열기, 리뷰 중 태그, 리뷰어 멘션
# 조용한 시간(기본 23~9시 KST)에는 알림 없이 보낸다. 멘션 배지는 남아 아침에 확인할 수 있다.
# 입력(env): discord-lib.sh 입력 + EVENT, ACTION, REVIEW_STATE, MERGED, PR_NUMBER, PR_TITLE, PR_URL,
#            PR_AUTHOR, PR_AUTHOR_AVATAR, HEAD_REF, BASE_REF, BASE_SHA, HEAD_SHA, SENDER
#            SPEC_WATCHERS (선택, github 아이디 쉼표 목록)
set -euo pipefail
DIR=$(cd "$(dirname "$0")" && pwd)
source "$DIR/discord-lib.sh"

if [ -z "${BOT_TOKEN:-}" ]; then echo "::warning::DISCORD_BOT_TOKEN이 없어 건너뜁니다."; exit 0; fi

STATUS=$("$DIR/approval-status.sh")
KIND=$(decide_kind "$STATUS")
SPEC=$(get spec "$STATUS")
JIRA=$(jira_key "$HEAD_REF $PR_TITLE")
LINE=$(state_comment "$PR_NUMBER")
BODY=${LINE#*$'\t'}
FORUM=$(state_get "$BODY" forum); THREAD=$(state_get "$BODY" thread); MESSAGE=$(state_get "$BODY" message)
[ -z "$FORUM" ] && FORUM=$(decide_forum "$STATUS" "$PR_AUTHOR")
FORUM_ID=$(forum_id "$FORUM")
if [ -z "$FORUM_ID" ]; then echo "::warning::$FORUM 포럼 채널 ID(DISCORD_FORUM_$FORUM)가 없어 건너뜁니다."; exit 0; fi

# PR 카드 (포럼 글의 첫 메시지). $1=태그 이름
COLOR_OPEN=$([ "$SPEC" = true ] && echo 15844367 || echo 3899126)
card() {
  local color=$COLOR_OPEN title="#${PR_NUMBER} ${PR_TITLE}" jira="-"
  case "$1" in "$TAG_APPROVED") color=2991182 ;; "$TAG_CHANGES") color=15105570 ;; "$TAG_MERGED") color=9000933 ;; "$TAG_CLOSED") color=9807270 ;; esac
  [ "$SPEC" = true ] && title="📜 [SPEC] $title"
  [ -n "$JIRA" ] && jira="[$JIRA]($JIRA_BROWSE/$JIRA)"
  jq -nc --arg t "${title:0:256}" --arg u "$PR_URL" --argjson c "$color" --arg s "$(tag_label "$FORUM_ID" "$1")" \
    --arg kind "$KIND" --arg author "$PR_AUTHOR" --arg av "$PR_AUTHOR_AVATAR" --arg jira "$jira" \
    --arg branch "\`$HEAD_REF\` → \`$BASE_REF\`" \
    '{title: $t, url: $u, color: $c, description: ("**" + $s + "**"),
      author: {name: $author, icon_url: $av},
      fields: [{name: "종류", value: $kind, inline: true}, {name: "Jira", value: $jira, inline: true},
               {name: "브랜치", value: $branch}]}'
}
update_card() { # $1=태그 이름
  discord PATCH "/channels/$THREAD/messages/$MESSAGE" "$(jq -nc --argjson e "$(card "$1")" '{embeds: [$e]}')" >/dev/null
}

# 리뷰어: 리뷰 요청된 사람 + (명세면) FE·BE 담당자, 작성자 제외
reviewers() {
  local requested
  requested=$(gh api "repos/$REPO/pulls/$PR_NUMBER/requested_reviewers" --jq '[.users[].login] | join(",")' 2>/dev/null || true)
  [ "$FORUM" = SPEC ] && requested="$requested,$(get fe_owners "$STATUS"),$(get be_owners "$STATUS")"
  minus "$requested" "$PR_AUTHOR"
}

create_thread() { # 포럼 글 생성 + PR 댓글에 저장
  local who ids content name tag flags=0 resp guild
  who=$(reviewers); ids=$(mention_ids "$who")
  content="🙋 **리뷰 요청** $(mentions "$who")"
  [ "$SPEC" = true ] && content="📜 **${KIND} 합의 요청**: FE·BE 모두 확인해 주세요. $(mentions "$who")"
  # 기획 등 참고할 사람: 명세 PR 첫 글에만, 리뷰어·작성자와 겹치면 빼고
  local watchers=""
  [ "$SPEC" = true ] && watchers=$(minus "${SPEC_WATCHERS:-}" "$PR_AUTHOR,$who")
  if [ -n "$watchers" ]; then
    content="$content
👀 기획 참고: $(mentions "$watchers")"
    ids=$(mention_ids "$who,$watchers")
  fi
  name="$PR_TITLE"; [ "$SPEC" = true ] && name="[SPEC] $name"  # 글 제목은 PR 제목 그대로 ([SAM-n] 제목)
  tag=$(tag_id "$FORUM_ID" "$TAG_REVIEW")
  is_quiet && [ -n "$ids" ] && flags=$SUPPRESS_NOTIFICATIONS
  resp=$(discord POST "/channels/$FORUM_ID/threads" "$(jq -nc --arg n "${name:0:100}" --arg c "$content" \
      --argjson e "$(card "$TAG_REVIEW")" --argjson u "$(ids_json "$ids")" --arg tag "$tag" --argjson f "$flags" \
      '{name: $n, applied_tags: (if $tag == "" then [] else [$tag] end),
        message: {content: $c, embeds: [$e], flags: $f, allowed_mentions: {users: $u}}}')")
  THREAD=$(printf '%s' "$resp" | jq -r '.id'); MESSAGE=$(printf '%s' "$resp" | jq -r '.message.id // .id')
  guild=$(printf '%s' "$resp" | jq -r '.guild_id')
  gh api "repos/$REPO/issues/$PR_NUMBER/comments" -f body="💬 디스코드 스레드: https://discord.com/channels/$guild/$THREAD
<!-- $MARKER forum=$FORUM thread=$THREAD message=$MESSAGE -->" >/dev/null
  echo "$FORUM 포럼에 글 생성: $name"
}
ensure_thread() { [ -n "$THREAD" ] || create_thread; }

case "$EVENT:${ACTION:-}:${REVIEW_STATE:-}" in
  pull_request:opened:*|pull_request:ready_for_review:*)
    if [ -z "$THREAD" ]; then create_thread; exit 0; fi
    WHO=$(reviewers)
    post_in_thread "$THREAD" "🙋 **리뷰 요청** $(mentions "$WHO")" "$(mention_ids "$WHO")" "$PR_NUMBER"
    ;;
  pull_request:reopened:*)
    if [ -z "$THREAD" ]; then create_thread; exit 0; fi
    WHO=$(reviewers)
    set_tag "$THREAD" "$FORUM_ID" "$TAG_REVIEW"
    update_card "$TAG_REVIEW"
    post_in_thread "$THREAD" "🔁 **다시 열림, 리뷰 요청** $(mentions "$WHO")" "$(mention_ids "$WHO")" "$PR_NUMBER"
    ;;
  pull_request:synchronize:*)
    [ -z "$THREAD" ] && { echo "스레드 없음: 건너뜀"; exit 0; }
    [ "$(current_tag "$THREAD" "$FORUM_ID")" != "$TAG_CHANGES" ] && { echo "수정 요청 상태가 아님: 건너뜀"; exit 0; }
    WHO=$(minus "$(get changes_requested "$STATUS")" "$PR_AUTHOR")
    set_tag "$THREAD" "$FORUM_ID" "$TAG_REVIEW"
    update_card "$TAG_REVIEW"
    post_in_thread "$THREAD" "🔄 **수정했어요, 다시 확인 부탁해요** $(mentions "$WHO")" "$(mention_ids "$WHO")" "$PR_NUMBER"
    ;;
  pull_request_review:*:approved)
    BEFORE=$(EXCLUDE_REVIEWER="$SENDER" "$DIR/approval-status.sh")
    if [ "$(get met "$STATUS")" != true ] || [ "$(get met "$BEFORE")" = true ]; then
      echo "이번 승인으로 승인 조건이 처음 채워진 게 아니라 건너뜁니다. 부족: $(get missing "$STATUS")"; exit 0
    fi
    ensure_thread
    APPROVERS=$(get approvers "$STATUS" | sed 's/,/, /g')
    TEXT="✅ **승인 완료** ($APPROVERS). 병합해도 돼요. $(mentions "$PR_AUTHOR")"
    [ "$SPEC" = true ] && TEXT="📜 **${KIND} 합의 완료**: FE·BE 승인 ($APPROVERS). 병합해도 돼요. $(mentions "$PR_AUTHOR")"
    set_tag "$THREAD" "$FORUM_ID" "$TAG_APPROVED"
    update_card "$TAG_APPROVED"
    post_in_thread "$THREAD" "$TEXT" "$(mention_ids "$PR_AUTHOR")" "$PR_NUMBER"
    ;;
  pull_request_review:*:changes_requested)
    ensure_thread
    set_tag "$THREAD" "$FORUM_ID" "$TAG_CHANGES"
    update_card "$TAG_CHANGES"
    post_in_thread "$THREAD" "✏️ **수정 요청** (\`$SENDER\`) $(mentions "$PR_AUTHOR")" "$(mention_ids "$PR_AUTHOR")" "$PR_NUMBER"
    ;;
  pull_request:closed:*)
    [ -z "$THREAD" ] && { echo "스레드 없음: 건너뜀"; exit 0; }
    if [ "$MERGED" = true ]; then TAG=$TAG_MERGED; else TAG=$TAG_CLOSED; fi
    update_card "$TAG"
    set_tag "$THREAD" "$FORUM_ID" "$TAG"
    archive_thread "$THREAD"
    ;;
  *) echo "알림 대상 아님: $EVENT ${ACTION:-} ${REVIEW_STATE:-}" ;;
esac
