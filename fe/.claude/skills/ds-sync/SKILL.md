---
name: ds-sync
description: Figma DS CORE의 디자인 토큰(색, 글자, 모서리)을 FE 코드의 tokens.css로 동기화한다. "디자인 시스템 동기화", "DS sync", "토큰 업데이트해줘", "피그마 색 바뀌었어", "피그마랑 코드 토큰 비교해줘" 같은 요청이나, 화면을 만들다가 Figma에 있는 토큰이 코드에 없을 때 이 스킬을 쓴다. 화면이나 컴포넌트를 Figma대로 구현하는 요청에는 쓰지 않는다.
---

# 디자인 토큰 동기화

Figma가 기준이다. Figma → 코드 한 방향으로만 옮기고, Figma 파일은 고치지 않는다.

| 항목 | 값 |
|---|---|
| Figma 파일 | DS CORE, fileKey `DeGDxmYBtoDw6Rx6xJxaVv` |
| 만들어지는 파일 | `fe/src/app/tokens.css` (직접 고치지 않는다) |
| 손으로 관리하는 파일 | `fe/src/app/globals.css` (용도 별칭, 카카오 색, 글꼴) |

Figma 연결(MCP)이 필요하다. 없거나 로그인이 풀렸으면 사용자에게 연결해 달라고 안내하고 멈춘다. 스크린샷이나 기억으로 값을 채우지 않는다.

## 순서

1. **읽기**: `figma-use` 스킬을 먼저 읽고, 이 폴더의 `figma-tokens.js` 내용을 그대로 `use_figma`의 `code`로 실행한다. `css`와 `sum`이 돌아온다.
   - 오류로 멈추면 Figma 구조가 바뀐 것이다(다크 모드, 용도별 색 변수, 새 변수 종류 등). 값을 손으로 채우지 말고, 토큰을 어떻게 만들지 사용자와 정한 뒤 스크립트를 고친다.

2. **쓰기**: `css`를 `fe/src/app/tokens.css`에 그대로 쓰고, `fe/`에서 검사값이 `sum`과 같은지 확인한다. 다르면 옮기다 틀린 것이니 다시 쓴다.
   ```
   node -e 'let s=0;for(const c of require("fs").readFileSync("src/app/tokens.css","utf8"))s=(s*31+c.codePointAt(0))>>>0;console.log(s)'
   ```

3. **비교**: `git diff src/app/tokens.css`로 추가, 값 변경, 삭제를 나눠 사용자에게 보여준다. 차이가 없으면 "이미 같다"고 알리고 끝낸다. 비교만 요청했으면 `git restore src/app/tokens.css`로 되돌리고 끝낸다.

4. **따라 고치기**
   - 이름이 바뀌거나 사라진 토큰: `pnpm lint`가 쓰는 곳을 찾아 준다. 이름만 바뀌었으면 새 이름으로 바꾸고, 사라졌으면 무엇으로 바꿀지 사용자에게 묻는다.
   - `globals.css`의 별칭이 가리키는 토큰이 `tokens.css`에 남아 있는지 직접 확인한다. lint가 잡지 못한다.
   - 머리말의 글꼴이 바뀌었으면 `globals.css`의 글꼴 import와 `--font-sans`를 고친다.
   - 간격은 토큰이 없다. 머리말의 간격 목록이 바뀌었으면 사용자에게 알리기만 한다.

5. **확인**: `pnpm check`와 `pnpm build`를 통과시킨다. 값이 바뀐 토큰을 쓰는 화면을 사용자에게 알려 눈으로 볼 수 있게 한다.

6. **올리기**: 사용자가 원하면 `jira`, `commit`, `pr` 스킬로 이어간다. PR 본문에는 3번의 비교 결과를 넣는다.
