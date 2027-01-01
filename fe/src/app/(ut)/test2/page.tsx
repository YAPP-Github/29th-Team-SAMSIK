"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";

/** 태스크 이동 띠가 여는 주소. 히트맵이 화면별로 쌓이게 /test2/home으로 보낸다 */
export default function Test2Page() {
  const router = useRouter();
  useEffect(() => router.replace("/test2/home"), [router]);
  return null;
}
