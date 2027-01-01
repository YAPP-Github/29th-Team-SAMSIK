import { useSyncExternalStore } from "react";
import { getSession, subscribeSession, type Session } from "@/api/session";

const LOADING: Session = { status: "loading" };

/** 로그인 상태. 정적 빌드(서버)에서는 항상 loading으로 그린다 */
export function useSession() {
  return useSyncExternalStore(subscribeSession, getSession, () => LOADING);
}
