/**
 * 키보드가 떠 있을 때의 동작을 모은 곳. 화면은 enterKeyHint로 Enter 키의 역할만 정한다.
 * 뜰 때: 높이를 한 번 맞추고 쓰는 칸을 보여준다 / 칸을 옮길 때: Enter / 닫을 때: 마지막 칸의 Enter나 빈 곳 누르기
 */
import type { FocusEvent, KeyboardEvent, MouseEvent, SyntheticEvent } from "react";

const FIELD = "input:not([type=checkbox]), textarea";

const fieldsIn = (content: HTMLElement) => [...content.querySelectorAll<HTMLElement>(FIELD)];
const isField = (target: EventTarget | null): target is HTMLElement =>
  target instanceof HTMLElement && target.matches(FIELD);

/** 사파리에는 키보드를 뺀 높이를 쓰는 CSS가 없어, 키보드가 뜨고 닫힐 때 틀의 높이를 맞춘다 */
export function fitAboveKeyboard(content: HTMLElement) {
  const viewport = window.visualViewport;
  if (!viewport) return;
  const root = document.documentElement.style;
  let settled: number | undefined;

  function fit() {
    // 손가락으로 확대했을 때도 높이가 바뀌므로, 그때는 맞추지 않는다
    if (!viewport || viewport.scale > 1.01) return;
    root.setProperty("--visible-height", `${viewport.height}px`);

    // 높이를 줄이기 전에 아이폰이 화면을 밀었으면 되돌린다
    const pushed = viewport.offsetTop + window.scrollY;
    if (pushed >= 1) window.scrollTo(0, 0);

    const field = document.activeElement;
    if (!isField(field)) return;
    if (isLong(field, content)) scrollNearest(field, pushed);
    else showField(field, content);
  }
  function fitWhenSettled() {
    window.clearTimeout(settled);
    settled = window.setTimeout(fit, 100);
  }

  fit();
  viewport.addEventListener("resize", fit);
  viewport.addEventListener("scroll", fitWhenSettled);
  return () => {
    window.clearTimeout(settled);
    viewport.removeEventListener("resize", fit);
    viewport.removeEventListener("scroll", fitWhenSettled);
    root.removeProperty("--visible-height");
  };
}

/** 키보드가 떠 있는 채 다른 칸으로 옮겼을 때 */
export function showFocused(event: FocusEvent<HTMLElement>) {
  const { target, currentTarget: content } = event;
  if (!isField(target) || isLong(target, content)) return;
  // 브라우저가 포커스를 옮기며 하는 스크롤이 끝난 뒤에 맞춘다
  requestAnimationFrame(() => showField(target, content));
}

/** Enter: enterKeyHint가 next면 다음 칸으로 가고, done이면 키보드를 닫는다 */
export function moveByEnter(event: KeyboardEvent<HTMLElement>) {
  const { target, currentTarget: content, nativeEvent } = event;
  // 한글을 조합하는 중의 Enter는 글자를 확정하는 키다. 사파리는 이때 isComposing 대신 keyCode 229를 준다
  if (event.key !== "Enter" || nativeEvent.isComposing || event.keyCode === 229) return;
  if (!isField(target)) return;
  if (target.enterKeyHint === "next") {
    event.preventDefault();
    const fields = fieldsIn(content);
    fields[fields.indexOf(target) + 1]?.focus();
  } else if (target.enterKeyHint === "done") {
    event.preventDefault();
    target.blur();
  }
}

/** 아이폰은 빈 곳을 눌러도 입력칸의 포커스가 남을 수 있다 */
export function closeByBlankTap(event: MouseEvent) {
  if ((event.target as Element).closest("input, textarea, button, a, label")) return;
  if (isField(document.activeElement)) document.activeElement.blur();
}

/** 길게 눌렀을 때의 이미지·링크 메뉴와 끌기를 막는다. 입력칸에서는 붙여넣기를 쓸 수 있게 둔다 */
export function blockOutsideField(event: SyntheticEvent) {
  if (!isField(event.target)) event.preventDefault();
}

/** 화면 절반이 넘는 글쓰기 칸. 칸 전체가 아니라 쓰는 줄이 보여야 해서 따로 다룬다 */
const isLong = (field: HTMLElement, content: HTMLElement) =>
  field.clientHeight > content.clientHeight / 2;

/** 가려졌을 때만 스크롤한다. 마지막 칸이면 바로 아래의 버튼까지 보여준다 */
function showField(field: HTMLElement, content: HTMLElement) {
  if (fieldsIn(content).at(-1) === field) content.scrollTo(0, content.scrollHeight);
  field.scrollIntoView({ block: "nearest" });
}

/** 아이폰이 쓰는 줄을 보여주려고 민 만큼 본문을 대신 스크롤한다 */
function scrollNearest(field: HTMLElement, distance: number) {
  let area: Element | null = field;
  while (area && area.scrollHeight <= area.clientHeight + 1) area = area.parentElement;
  area?.scrollBy(0, distance);
}
