#!/usr/bin/env bash
# release-collect.sh 자체 검사. 임시 git 저장소에서 돌린다.  실행: bash .github/scripts/release-collect.test.sh
set -euo pipefail

COLLECT="$(cd "$(dirname "$0")" && pwd)/release-collect.sh"
REPO=$(mktemp -d)
trap 'rm -rf "$REPO"' EXIT
cd "$REPO"

# 개인 git 설정(hook, 서명)의 영향을 받지 않게 한다
export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1
export GIT_AUTHOR_NAME=t GIT_AUTHOR_EMAIL=t@example.com GIT_COMMITTER_NAME=t GIT_COMMITTER_EMAIL=t@example.com

commit() { mkdir -p "$(dirname "$1")"; echo "$2" >> "$1"; git add -A; git commit -qm "$2"; }
check() { # 이름, 기대 from-ref, 기대 keys, 인자...
  local name=$1 want="from-ref=$2"$'\n'"keys=$3" got; shift 3
  got=$(bash "$COLLECT" "$@")
  if [ "$got" != "$want" ]; then printf '실패: %s\n기대:\n%s\n결과:\n%s\n' "$name" "$want" "$got"; exit 1; fi
  echo "통과: $name"
}

git init -q -b main
commit README.md "초기 커밋"
check "티켓 없음" "" "" fe
commit fe/a "SAM-1 feat: fe"
FIRST=$(git rev-parse HEAD)
commit be/a "SAM-2 feat: be"
commit fe/b "sam-10 fix: 소문자"
commit fe/c "$(printf 'fix: 본문에 key\n\nSAM-3 관련, SAM-1 다시. NOTSAM-99는 아님')"

# 커밋에는 key가 없고 병합 커밋의 브랜치 이름에만 있다. 브랜치에서 main을 한 번 당겨온다
git checkout -qb SAM-27-fe-deploy-prod "$FIRST"
commit fe/d "chore: key 없는 커밋"
git merge -q --no-ff -m "SAM-77 Merge main into SAM-77-x" main
git checkout -q main
git merge -q --no-ff -m "Merge pull request #23 from YAPP-Github/SAM-27-fe-deploy-prod" SAM-27-fe-deploy-prod
# fe/가 앞서 있을 때 옛 커밋에서 갈라진 be PR. fe 수집에 섞이면 안 된다
git checkout -qb SAM-40-be "$FIRST"
commit be/b "chore: key 없는 be 커밋"
git checkout -q main
git merge -q --no-ff -m "Merge pull request #24 from YAPP-Github/SAM-40-be" SAM-40-be

check "fe 전체 기록" "" "SAM-1 SAM-3 SAM-10 SAM-27" fe
check "be 전체 기록" "" "SAM-2 SAM-40" be
check "since 이후" "$FIRST" "SAM-1 SAM-3 SAM-10 SAM-27" fe "$FIRST"
if bash "$COLLECT" fe no-such-ref > /dev/null 2>&1; then echo "실패: 잘못된 since를 받아들임"; exit 1; fi

git tag fe-deploy-20260101-0900 "$FIRST"
git tag fe-deploy-20260102-0900
check "태그 직후에는 비어 있음" "fe-deploy-20260102-0900" "" fe
commit fe/e "SAM-50 feat: 태그 이후"
check "최신 태그 이후만, since보다 태그 우선" "fe-deploy-20260102-0900" "SAM-50" fe "$FIRST"
check "다른 파트 태그는 무시" "" "SAM-2 SAM-40" be
git checkout -qb other; commit fe/f "SAM-60 other"; git tag fe-deploy-20260103-0900; git checkout -q main
check "HEAD에 없는 태그는 무시" "fe-deploy-20260102-0900" "SAM-50" fe
