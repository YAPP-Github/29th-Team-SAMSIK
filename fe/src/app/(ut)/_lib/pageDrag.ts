import { isField, scrollArea } from "./keyboard";

/**
 * 넘치지 않는 본문을 끌면 아이폰은 문서를 통째로 끈다(WebKit 버그 243452).
 * globals.css의 html 규칙은 튕김만 끄므로, 세로로 스크롤할 것이 없는 곳에서는 끌기 자체를 막는다
 */
export function blockPageDrag() {
  let start = { x: 0, y: 0, time: 0 };

  const remember = ({ touches: [touch], timeStamp }: TouchEvent) => {
    start = { x: touch.clientX, y: touch.clientY, time: timeStamp };
  };
  const block = (event: TouchEvent) => {
    // 두 손가락 확대와, 확대한 화면을 한 손가락으로 옮기는 것은 둔다
    if (event.touches.length > 1 || (window.visualViewport?.scale ?? 1) > 1.01) return;
    const [touch] = event.touches;
    const moved = Math.abs(touch.clientY - start.y);
    // 좌우 넘기기는 둔다. 아이폰은 touchmove를 막으면 탭도 취소할 수 있어, 누르다 조금 흔들린 것도 둔다
    if (moved < 5 || moved < Math.abs(touch.clientX - start.x)) return;
    // 입력칸을 길게 눌러 커서를 옮기는 것과, 선택한 글의 손잡이를 끄는 것은 둔다
    if (isField(event.target) && event.timeStamp - start.time > 400) return;
    const field = document.activeElement;
    if (isField(field) && field.selectionStart !== field.selectionEnd) return;
    if (!scrollArea(event.target as Element)) event.preventDefault();
  };

  document.addEventListener("touchstart", remember, { passive: true });
  // React의 onTouchMove로는 끌기를 막을 수 없다
  document.addEventListener("touchmove", block, { passive: false });
  return () => {
    document.removeEventListener("touchstart", remember);
    document.removeEventListener("touchmove", block);
  };
}
