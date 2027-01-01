const KEY = "ut.participant";

/** 진행자별 알파벳 + 두 자리 숫자. 예: a01 → A01. 형식이 다르면 null */
export function parseParticipant(value: string) {
  const id = value.trim().toUpperCase();
  return /^[A-Z]\d{2}$/.test(id) ? id : null;
}

export const getParticipant = () => localStorage.getItem(KEY);

/** 같은 휴대폰을 이어 써도 Clarity가 새 사람으로 보도록 쿠키를 지우고 페이지를 새로 연다 */
export function startParticipant(id: string) {
  localStorage.setItem(KEY, id);
  const labels = window.location.hostname.split(".");
  for (const name of ["_clck", "_clsk"]) {
    document.cookie = `${name}=; path=/; max-age=0`;
    // Clarity는 상위 도메인에 쿠키를 심으므로 단계마다 지운다
    for (let i = 0; i < labels.length - 1; i++) {
      document.cookie = `${name}=; path=/; max-age=0; domain=.${labels.slice(i).join(".")}`;
    }
  }
  // eslint-disable-next-line @next/next/no-location-assign-relative-destination -- 새로 열어야 Clarity가 다시 시작한다
  window.location.assign("/test1");
}
