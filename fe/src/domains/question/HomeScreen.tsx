import Image from "next/image";
import type { ReactNode } from "react";
import { BottomTabBar, type BottomTab } from "@/components/BottomTabBar";
import { Icon } from "@/components/Icon";
import { Screen } from "@/components/Screen";
import wordmark from "./images/wordmark.svg";

const FILTERS = ["미답변", "답변 완료"] as const;

export type QuestionFilter = (typeof FILTERS)[number];

type QuestionSummary = { id: string; title: string; askedAt: string; isNew: boolean };

type HomeScreenProps<Question extends QuestionSummary> = {
  banner: ReactNode;
  questions: readonly Question[];
  filter: QuestionFilter;
  onFilterChange: (filter: QuestionFilter) => void;
  onSelectQuestion: (question: Question) => void;
  onManageLinks: () => void;
  onOpenNotifications: () => void;
  onSelectTab: (tab: BottomTab) => void;
};

export function HomeScreen<Question extends QuestionSummary>({
  banner,
  questions,
  filter,
  onFilterChange,
  onSelectQuestion,
  onManageLinks,
  onOpenNotifications,
  onSelectTab,
}: HomeScreenProps<Question>) {
  return (
    <Screen
      top={
        <header className="flex h-14 shrink-0 items-center justify-between px-5">
          <h1>
            <Image src={wordmark} alt="nugett" />
          </h1>
          <div className="flex gap-1.5">
            <button
              type="button"
              onClick={onManageLinks}
              className="h-9 rounded-full bg-gray-100 px-4 text-body-3 font-semibold text-gray-900"
            >
              링크 관리
            </button>
            <button
              type="button"
              aria-label="알림"
              onClick={onOpenNotifications}
              className="flex size-9 items-center justify-center rounded-full bg-gray-100"
            >
              <Icon name="bell" />
            </button>
          </div>
        </header>
      }
      bottom={<BottomTabBar active="홈" onSelect={onSelectTab} />}
    >
      <div className="px-5 pt-2">{banner}</div>
      <div className="flex gap-2 px-5 pt-6">
        {FILTERS.map((label) => (
          <button
            key={label}
            type="button"
            aria-pressed={label === filter}
            onClick={() => onFilterChange(label)}
            className={`rounded-r3 px-3 py-1.5 text-body-2 font-medium ${label === filter ? "bg-gray-900 text-gray-00" : "bg-gray-100 text-gray-800"}`}
          >
            {label}
          </button>
        ))}
      </div>
      <ul className="flex flex-col divide-y divide-gray-200 px-5 pt-2 pb-6">
        {questions.map((question) => (
          <li key={question.id}>
            <button
              type="button"
              onClick={() => onSelectQuestion(question)}
              className="flex w-full flex-col items-start gap-1 py-4 text-left"
            >
              {question.isNew && (
                <span className="rounded-r2 bg-gray-200 px-1.5 py-0.5 text-caption-2 font-medium text-gray-900">
                  new
                </span>
              )}
              <span className="w-full truncate text-body-1 font-semibold text-gray-900">
                {question.title}
              </span>
              <span className="text-caption-1 font-medium text-gray-700">{question.askedAt}</span>
            </button>
          </li>
        ))}
      </ul>
    </Screen>
  );
}
