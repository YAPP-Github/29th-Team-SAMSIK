import { KAKAO_CALLBACK_ROUTE } from "../routes.ts";

const projectId = process.env.NEXT_PUBLIC_CLARITY_PROJECT_ID;

type Clarity = ((...args: unknown[]) => void) & { q?: unknown[] };

declare global {
  interface Window {
    clarity?: Clarity;
  }
}

/** Clarity 녹화를 시작한다. 프로젝트 ID가 없으면(로컬, PR CI) 아무것도 하지 않는다 */
export function startClarity(pathname: string) {
  if (!projectId || window.clarity) return;
  // Clarity는 페이지 주소를 수집한다. 콜백 주소에는 로그인 인증 코드가 있어 다음 화면부터 시작한다
  if (pathname.startsWith(KAKAO_CALLBACK_ROUTE)) return;

  // 스크립트가 뜨기 전의 호출을 모아 두는 Clarity 표준 대기열
  const clarity: Clarity = (...args) => {
    (clarity.q ??= []).push(args);
  };
  window.clarity = clarity;

  const script = document.createElement("script");
  script.async = true;
  script.src = `https://www.clarity.ms/tag/${projectId}`;
  document.head.appendChild(script);
}
