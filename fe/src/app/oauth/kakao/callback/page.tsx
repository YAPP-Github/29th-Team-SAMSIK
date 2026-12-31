import type { Metadata } from "next";
import { KakaoCallback } from "@/domains/auth/KakaoCallback";

/** 이 화면 주소에는 로그인 인증 코드가 있다. 다음 화면의 document.referrer로 넘어가면 Clarity 같은 도구가 수집한다 */
export const metadata: Metadata = { referrer: "strict-origin" };

export default function KakaoCallbackPage() {
  return <KakaoCallback />;
}
