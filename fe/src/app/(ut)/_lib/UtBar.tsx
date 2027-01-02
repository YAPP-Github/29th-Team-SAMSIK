"use client";

import { usePathname } from "next/navigation";
import { useEffect, useSyncExternalStore } from "react";
import { startClarity } from "@/utils/clarity";
import { getParticipant } from "./participant";
import { saveDrafts } from "./records";

const LAST_TASK = 6;
const noSubscribe = () => () => {};

/**
 * 진행자용 띠. 참가자가 앱 기능으로 착각하지 않게 앱 화면 밖에 둔다.
 * Link가 아니라 a로 페이지를 새로 열어, 앞 태스크에서 입력하거나 누른 상태를 지운다.
 */
export function UtBar() {
  const pathname = usePathname();
  const participant = useSyncExternalStore(noSubscribe, getParticipant, () => null);
  const task = Number(/^\/test(\d)/.exec(pathname)?.[1] ?? 0);

  useEffect(() => {
    if (!participant || !task) return;
    startClarity(pathname);
    window.clarity?.("set", "participant", participant);
  }, [participant, task, pathname]);

  useEffect(() => {
    // 다른 앱으로 간 사이에 휴대폰이 탭을 닫으면 pagehide가 오지 않아서, 가려질 때도 남긴다
    const saveWhenHidden = () => {
      if (document.visibilityState === "hidden") saveDrafts();
    };
    window.addEventListener("pagehide", saveDrafts);
    document.addEventListener("visibilitychange", saveWhenHidden);
    return () => {
      window.removeEventListener("pagehide", saveDrafts);
      document.removeEventListener("visibilitychange", saveWhenHidden);
    };
  }, []);

  if (!task) return null;
  return (
    <nav
      aria-label="진행자용"
      className="flex h-6 shrink-0 items-center justify-between bg-gray-300 px-3 text-caption-1 font-normal text-gray-800"
    >
      <TaskLink task={task - 1} label="이전 태스크" />
      <a href="/test">
        {participant ?? "참가자 없음"} · test{task}
      </a>
      <TaskLink task={task + 1} label="다음 태스크" />
    </nav>
  );
}

function TaskLink({ task, label }: { task: number; label: string }) {
  if (task < 1 || task > LAST_TASK) return <span className="text-gray-500">{label}</span>;
  return <a href={`/test${task}`}>{label}</a>;
}
