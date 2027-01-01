/**
 * 키보드가 떠 있을 때의 동작을 모은 곳. 화면은 enterKeyHint로 Enter 키의 역할만 정한다.
 * 누를 때: 아이폰이 페이지를 밀지 않게 포커스한다 / 뜰 때: 틀을 키보드 위로 줄이고 쓰는 줄을 보여준다
 * 칸을 옮길 때: Enter / 닫을 때: 마지막 칸의 Enter나 빈 곳 누르기
 */
import type { FocusEvent, KeyboardEvent, MouseEvent, SyntheticEvent } from "react";

const FIELD = "input:not([type=checkbox]), textarea";

type Field = HTMLInputElement | HTMLTextAreaElement;
const isField = (target: unknown): target is Field =>
  target instanceof HTMLElement && target.matches(FIELD);

/** 키보드가 없을 때의 높이 */
let closedHeight = 0;
const setHeight = (height: number) =>
  document.documentElement.style.setProperty("--visible-height", `${height}px`);

/** iOS 27.3 전의 사파리에는 키보드를 뺀 높이를 쓰는 CSS가 없어, 쓰는 동안 틀의 높이를 직접 맞춘다 */
export function trackKeyboard() {
  const viewport = window.visualViewport;
  if (!viewport) return;
  closedHeight = viewport.height;

  // 누르기와 Enter는 밀리지 않는다. 길게 눌러 포커스할 때처럼 막을 수 없는 경우에만 되돌린다
  const undoPush = () => {
    if (viewport.scale <= 1.01) window.scrollTo(0, 0);
  };
  viewport.addEventListener("resize", fit);
  viewport.addEventListener("scroll", undoPush);
  // React의 onTouchMove로는 끌기를 막을 수 없다
  document.addEventListener("touchmove", blockPageDrag, { passive: false });
  return () => {
    viewport.removeEventListener("resize", fit);
    viewport.removeEventListener("scroll", undoPush);
    document.removeEventListener("touchmove", blockPageDrag);
    document.documentElement.style.removeProperty("--visible-height");
  };
}

function fit() {
  const viewport = window.visualViewport;
  // 손가락으로 확대했을 때도 높이가 바뀌므로, 그때는 맞추지 않는다
  if (!viewport || viewport.scale > 1.01) return;
  const field = document.activeElement;
  if (isField(field)) {
    setHeight(viewport.height);
    showWriting(field);
  } else {
    closedHeight = viewport.height;
    document.documentElement.style.removeProperty("--visible-height");
  }
}

/**
 * 아이폰은 칸을 누르면 이미 보이는 칸도 가운데에 오도록 페이지를 통째로 민다. preventScroll로 포커스하면 밀지 않는다.
 * 한 번 누르는 동안 브라우저도 포커스하는데 iOS 26까지는 처음 것, 27부터는 마지막 것을 따라서 앞뒤로 모두 부른다.
 */
const focusInPlace = (field: Field) => field.focus({ preventScroll: true });

/** mousedown과 click에 모두 쓴다. 기본 동작은 그대로 두어 누른 곳에 커서가 놓인다 */
export function focusTapped(event: MouseEvent) {
  const target = event.target as Element;
  const field = target.closest("label")?.control ?? target;
  if (!isField(field)) return;
  // 이름표는 click이 끝난 뒤 브라우저가 다시 포커스해서, 그 동작을 대신한다
  if (field !== target) event.preventDefault();
  focusInPlace(field);
}

export function handleFocus({ target }: FocusEvent) {
  if (!isField(target)) return;
  focusInPlace(target);
  // autoFocus는 이 이벤트가 끝난 뒤에 브라우저가 포커스 방식을 기록한다
  queueMicrotask(() => {
    if (document.activeElement === target) focusInPlace(target);
  });
  fit();
}

/** 아이폰은 키보드가 다 내려간 뒤에야 높이를 알려준다. 기다리면 화면이 늦게 튀어서 먼저 되돌린다 */
export function handleBlur({ relatedTarget }: FocusEvent) {
  if (!isField(relatedTarget)) setHeight(closedHeight);
}

/** Enter: enterKeyHint가 next면 다음 칸으로 가고, done이면 키보드를 닫는다 */
export function moveByEnter(event: KeyboardEvent<HTMLElement>) {
  const { target, currentTarget, nativeEvent } = event;
  // 한글을 조합하는 중의 Enter는 글자를 확정하는 키다. 사파리는 이때 isComposing 대신 keyCode 229를 준다
  if (event.key !== "Enter" || nativeEvent.isComposing || event.keyCode === 229) return;
  if (!isField(target)) return;
  if (target.enterKeyHint === "next") {
    event.preventDefault();
    const fields = [...currentTarget.querySelectorAll<Field>(FIELD)];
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

/**
 * 넘치지 않는 본문을 끌면 아이폰은 문서를 끈다(WebKit 버그 243452). 평소에는 globals.css의 html 규칙이 막지만,
 * 키보드가 떠 있으면 문서에 실제로 스크롤할 거리가 생겨서 끌기 자체를 막는다
 */
function blockPageDrag(event: TouchEvent) {
  const field = document.activeElement;
  // 두 손가락 확대는 막지 않는다
  if (!isField(field) || event.touches.length > 1 || scrollArea(event.target as Element)) return;
  // 선택한 글의 손잡이는 끌 수 있게 둔다
  if (field.selectionStart === field.selectionEnd) event.preventDefault();
}

/** 쓰는 줄이 보이게 본문이나 입력칸 안을 스크롤한다. 이미 보이면 움직이지 않는다 */
function showWriting(field: Field) {
  const area = scrollArea(field.parentElement);
  // 본문보다 큰 칸은 통째로 보여줄 수 없어 쓰는 줄만 맞춘다
  if (area && field.offsetHeight <= area.clientHeight) field.scrollIntoView({ block: "nearest" });
  if (!(field instanceof HTMLTextAreaElement)) return;

  const { top, bottom } = field.getBoundingClientRect();
  const visibleBottom = Math.min(bottom, area?.getBoundingClientRect().bottom ?? bottom);
  const hidden = top - field.scrollTop + caretBottom(field) - visibleBottom;
  if (hidden > 0) scrollArea(field)?.scrollBy(0, hidden);
}

/** 넘쳐서 스크롤할 수 있는 가장 가까운 영역 */
function scrollArea(from: Element | null) {
  let area = from;
  while (area && !canScroll(area)) area = area.parentElement;
  return area;
}

const canScroll = (el: Element) =>
  el.scrollHeight > el.clientHeight + 1 && /auto|scroll/.test(getComputedStyle(el).overflowY);

/** 커서 위치를 알려주는 API가 없어, 커서까지의 글만 넣은 복사본의 높이로 잰다 */
function caretBottom(field: HTMLTextAreaElement) {
  const copy = field.cloneNode() as HTMLTextAreaElement;
  copy.value = field.value.slice(0, field.selectionEnd);
  copy.style.cssText = `position:absolute;visibility:hidden;height:0;min-height:0;width:${field.offsetWidth}px`;
  field.after(copy);
  const height = copy.scrollHeight;
  copy.remove();
  return height;
}
