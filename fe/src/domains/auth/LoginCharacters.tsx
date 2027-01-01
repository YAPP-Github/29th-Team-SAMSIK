"use client";

import type { AnimationItem } from "lottie-web";
import Image from "next/image";
import { useEffect, useRef, useState } from "react";
import characters from "./images/characters.svg";

const SIZES = { L: "size-50", M: "size-45" };

// characters.json의 markers. 등장은 빈 화면에서 시작해 한 번만 보여주고, 처음과 끝이 같은 뒷부분만 반복한다
const INTRO: [number, number] = [0, 192];
const LOOP: [number, number] = [192, 396];

/** 로띠를 못 불러왔거나 움직임 줄이기를 켰으면 정적 그림을 보여준다 */
export function LoginCharacters({ size }: { size: keyof typeof SIZES }) {
  const container = useRef<HTMLDivElement>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    let animation: AnimationItem | undefined;
    let left = false;

    async function play() {
      const [{ default: lottie }, { default: animationData }] = await Promise.all([
        import("lottie-web/build/player/lottie_light"),
        import("./characters.json"),
      ]);
      if (left || !container.current) return;
      const loaded = lottie.loadAnimation({
        container: container.current,
        renderer: "svg",
        loop: true,
        autoplay: false,
        animationData,
      });
      animation = loaded;
      loaded.addEventListener("DOMLoaded", () => loaded.playSegments([INTRO, LOOP], true));
    }
    play().catch(() => setFailed(true));

    return () => {
      left = true;
      animation?.destroy();
    };
  }, []);

  return (
    <div aria-hidden className={`relative shrink-0 ${SIZES[size]}`}>
      <Image
        src={characters}
        alt=""
        className={`size-full ${failed ? "" : "hidden motion-reduce:block"}`}
      />
      {/* 로띠 파일에 여백이 있어 시안의 캐릭터 크기에 맞게 키운다 */}
      <div ref={container} className="absolute inset-0 scale-116" />
    </div>
  );
}
