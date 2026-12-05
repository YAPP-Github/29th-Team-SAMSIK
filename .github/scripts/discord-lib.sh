#!/usr/bin/env bash
# 디스코드 포럼 알림 공통 함수. discord-notify.sh, review-reminder.sh가 source 한다.
# 봇 "삼식이"의 토큰으로 디스코드 API를 호출한다 (봇 서버 없음).
# 입력(env): GH_TOKEN, REPO, BOT_TOKEN, FORUM_FE, FORUM_BE, FORUM_SPEC (포럼 채널 ID),
#            USER_MAP(선택, {"github아이디": "디스코드ID"}), QUIET_HOURS(선택, 기본 "23-9", 한국 시간)

API=${DISCORD_API:-https://discord.com/api/v10}
JIRA_BROWSE=${JIRA_BROWSE:-https://samsik.atlassian.net/browse}
PROJECT_KEYS=${PROJECT_KEYS:-SAM}
MARKER=discord-thread
SUPPRESS_NOTIFICATIONS=4096

# 포럼 태그 이름 (각 포럼에 같은 이름으로 만들어 둠)
TAG_REVIEW="리뷰 중"; TAG_CHANGES="수정 요청"; TAG_APPROVED="승인됨"; TAG_MERGED="병합됨"; TAG_CLOSED="닫힘"

# key=value 출력에서 값 꺼내기:  get key "$STATUS"
get() { printf '%s\n' "$2" | sed -n "s/^$1=//p"; }

# 쉼표 목록에 들어 있는지 (대소문자 무시)
in_list() { printf '%s' "$2" | tr ',' '\n' | grep -qix "$1"; }

forum_id() {
  case "$1" in FE) printf '%s' "${FORUM_FE:-}" ;; BE) printf '%s' "${FORUM_BE:-}" ;; SPEC) printf '%s' "${FORUM_SPEC:-}" ;; esac
}

# 어느 포럼에 올릴지: 명세 또는 FE·BE 동시 변경 → SPEC, fe/ → FE, be/ → BE, 공통 → 작성자 쪽 (모르면 FE)
decide_forum() { # $1=STATUS $2=author
  if [ "$(get spec "$1")" = true ] || { [ "$(get has_fe "$1")" = true ] && [ "$(get has_be "$1")" = true ]; }; then echo SPEC
  elif [ "$(get has_fe "$1")" = true ]; then echo FE
  elif [ "$(get has_be "$1")" = true ]; then echo BE
  elif in_list "$2" "$(get be_owners "$1")"; then echo BE
  else echo FE
  fi
}

# 종류 표시: Epic 명세 / Feature 명세 / 버그 수정 / Feature 개발
decide_kind() { # $1=STATUS $2=head_ref
  if [ "$(get epic_spec "$1")" = true ]; then echo "Epic 명세"
  elif [ "$(get spec "$1")" = true ]; then echo "Feature 명세"
  elif [[ "$2" == fix/* ]]; then echo "버그 수정"
  else echo "Feature 개발"
  fi
}

discord_id() { # github 아이디 → 디스코드 ID (없으면 빈 값)
  local map="${USER_MAP:-}"; [ -z "$map" ] && map='{}'
  printf '%s' "$map" | jq -r --arg l "$1" 'to_entries[] | select((.key|ascii_downcase)==($l|ascii_downcase)) | .value' 2>/dev/null | head -1
}

# 쉼표 목록 → "멘션 문자열" (매핑 없으면 `아이디`)
mentions() {
  local out="" l id
  for l in $(printf '%s' "$1" | tr ',' ' '); do
    id=$(discord_id "$l")
    if [ -n "$id" ]; then out="$out <@$id>"; else out="$out \`$l\`"; fi
  done
  printf '%s' "${out# }"
}

# 쉼표 목록 → 디스코드 ID 쉼표 목록
mention_ids() {
  local l id out=""
  for l in $(printf '%s' "$1" | tr ',' ' '); do id=$(discord_id "$l"); [ -n "$id" ] && out="$out,$id"; done
  printf '%s' "${out#,}"
}
ids_json() { printf '%s' "$1" | tr ',' '\n' | grep . | jq -R . | jq -sc .; }

# 쉼표 목록 빼기:  minus "a,b,c" "b"  → a,c
minus() { comm -23 <(printf '%s' "$1" | tr ',' '\n' | tr '[:upper:]' '[:lower:]' | grep . | sort -u) <(printf '%s' "$2" | tr ',' '\n' | tr '[:upper:]' '[:lower:]' | grep . | sort -u) | paste -sd, -; }

jira_key() { printf '%s' "$1" | grep -oiE "($(printf '%s' "$PROJECT_KEYS" | tr -s ' ' '|'))-[0-9]+" | head -1 | tr '[:lower:]' '[:upper:]' || true; }

# 조용한 시간인지 (한국 시간, QUIET_HOURS="시작-끝")
is_quiet() {
  local range=${QUIET_HOURS:-23-9} h s e
  h=$((10#$(TZ=Asia/Seoul date +%H))); s=${range%-*}; e=${range#*-}
  if [ "$s" -le "$e" ]; then [ "$h" -ge "$s" ] && [ "$h" -lt "$e" ]; else [ "$h" -ge "$s" ] || [ "$h" -lt "$e" ]; fi
}

# ---- 디스코드 API ----
discord() { # $1=method $2=path [$3=json] → 응답 JSON
  local args=(-sSf -X "$1" "$API$2" -H "Authorization: Bot $BOT_TOKEN" -H "User-Agent: DiscordBot (github-actions, 1)")
  [ -n "${3:-}" ] && args+=(-H "Content-Type: application/json" -d "$3")
  curl "${args[@]}"
}

# 포럼 태그 이름 → ID
tag_id() { # $1=forum channel id $2=tag name
  discord GET "/channels/$1" | jq -r --arg n "$2" '.available_tags[]? | select(.name == $n) | .id' | head -1
}
# 포럼 태그 이름 → "이모지 이름" (카드 상태 문구용)
tag_label() { # $1=forum channel id $2=tag name
  local e; e=$(discord GET "/channels/$1" | jq -r --arg n "$2" '.available_tags[]? | select(.name == $n) | .emoji_name // empty' | head -1)
  printf '%s' "${e:+$e }$2"
}

# 스레드 태그 바꾸기 (보관된 스레드면 먼저 다시 연다)
set_tag() { # $1=thread $2=forum $3=tag name
  local id; id=$(tag_id "$2" "$3")
  [ -z "$id" ] && { echo "::warning::포럼에 '$3' 태그가 없어 태그 변경을 건너뜁니다."; return 0; }
  discord PATCH "/channels/$1" '{"archived": false}' >/dev/null
  discord PATCH "/channels/$1" "$(jq -nc --arg t "$id" '{applied_tags: [$t]}')" >/dev/null
}
current_tag() { # $1=thread $2=forum → 지금 붙은 태그 이름
  local t; t=$(discord GET "/channels/$1" | jq -r '.applied_tags[0] // empty')
  [ -n "$t" ] && discord GET "/channels/$2" | jq -r --arg t "$t" '.available_tags[]? | select(.id == $t) | .name'
}
archive_thread() { discord PATCH "/channels/$1" '{"archived": true}' >/dev/null; }

# ---- PR 댓글에 저장한 스레드 정보 ----
# <!-- discord-thread forum=FE thread=123 message=123 quiet=id1,id2 -->
state_comment() { # $1=PR 번호 → "댓글ID<TAB>본문" 한 줄
  gh api "repos/$REPO/issues/$1/comments" --paginate \
    --jq ".[] | select(.body | contains(\"<!-- $MARKER\")) | [.id, .body] | @tsv" | head -1
}
state_get() { { printf '%s' "$1" | grep -o "<!-- $MARKER [^>]*-->" || true; } | tr ' ' '\n' | sed -n "s/^$2=//p"; }

# 조용한 시간에 보낸 멘션을 저장해 두었다가 9시 작업이 다시 멘션한다
remember_quiet() { # $1=PR 번호 $2=디스코드 ID 쉼표 목록
  [ -z "$2" ] && return 0
  local line cid body old new
  line=$(state_comment "$1"); [ -z "$line" ] && return 0
  cid=${line%%$'\t'*}; body=$(gh api "repos/$REPO/issues/comments/$cid" --jq .body)
  old=$(state_get "$body" quiet)
  new=$(printf '%s,%s' "$old" "$2" | tr ',' '\n' | grep . | sort -u | paste -sd, -)
  body=$(printf '%s' "$body" | sed -E "s/ quiet=[^ ]*//; s/ -->/ quiet=$new -->/")
  gh api -X PATCH "repos/$REPO/issues/comments/$cid" -f body="$body" >/dev/null
}
clear_quiet() { # $1=댓글 ID
  local body; body=$(gh api "repos/$REPO/issues/comments/$1" --jq .body)
  gh api -X PATCH "repos/$REPO/issues/comments/$1" -f body="$(printf '%s' "$body" | sed -E 's/ quiet=[^ ]*//')" >/dev/null
}

# 스레드에 메시지. 조용한 시간이면 알림 없이 보내고 멘션을 기억해 둔다.
post_in_thread() { # $1=thread $2=content $3=디스코드 ID 쉼표 목록 [$4=PR 번호] [$5=embed json]
  local flags=0
  if is_quiet && [ -n "$3" ]; then flags=$SUPPRESS_NOTIFICATIONS; [ -n "${4:-}" ] && remember_quiet "$4" "$3"; fi
  discord POST "/channels/$1/messages" "$(jq -nc --arg c "$2" --argjson u "$(ids_json "$3")" --argjson f "$flags" \
    --argjson e "${5:-null}" '{content: $c, flags: $f, allowed_mentions: {users: $u}} + (if $e == null then {} else {embeds: [$e]} end)')" >/dev/null
}
