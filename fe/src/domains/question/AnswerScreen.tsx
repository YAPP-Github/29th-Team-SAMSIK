"use client";

import { useEffect, useRef, useState } from "react";
import { Icon } from "@/components/Icon";
import { TopNavigation, TopNavigationAction } from "@/components/TopNavigation";

type Question = {
  title: string;
  body?: string;
  /** 질문자가 답변자에게만 보여주는 상황 설명 */
  situation?: string;
};

type AnswerScreenProps = {
  question: Question;
  answer: string;
  onAnswerChange: (answer: string) => void;
  onBack: () => void;
  onSend: () => void;
};

/** 답변을 쓴다. 질문은 제목만 접어 두고, 누르면 펼쳐서 다시 읽는다 */
export function AnswerScreen({
  question,
  answer,
  onAnswerChange,
  onBack,
  onSend,
}: AnswerScreenProps) {
  const [isExpanded, setIsExpanded] = useState(false);
  const answerRef = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    // autoFocus는 쓰던 답변이 있어도 커서를 맨 앞에 둔다
    const field = answerRef.current;
    field?.setSelectionRange(field.value.length, field.value.length);
    field?.focus();
  }, []);

  return (
    <main className="flex w-full flex-1 flex-col">
      {/* shortcut: top-8은 UT 진행자용 띠의 높이다, 띠를 지우면 top-0으로 바꾼다.
          아이폰에서 키보드가 화면을 밀어 올린 만큼 내려, '완료'가 보이게 한다 */}
      <div className="sticky top-8 z-10 translate-y-(--keyboard-pan)">
        <TopNavigation
          title="답변 작성"
          onBack={onBack}
          trailing={
            <TopNavigationAction disabled={!answer.trim()} onClick={onSend}>
              완료
            </TopNavigationAction>
          }
        />
      </div>
      <div className="px-5 pt-3">
        <div className="relative flex max-h-48 flex-col overflow-hidden rounded-r5 bg-gray-100 text-body-2 text-gray-900">
          <button
            type="button"
            aria-expanded={isExpanded}
            onClick={() => {
              // 아이폰은 버튼을 눌러도 입력칸의 포커스가 남아 키보드가 내려가지 않는다
              answerRef.current?.blur();
              setIsExpanded(!isExpanded);
            }}
            className="flex shrink-0 items-center gap-2 px-4 py-3 text-left"
          >
            <span className="min-w-0 flex-1 truncate font-semibold">{question.title}</span>
            <Icon name="chevronDown" />
          </button>
          {isExpanded && <QuestionContent question={question} />}
        </div>
      </div>
      {/* 답변이 길어져도 '완료'가 화면에 남도록, 페이지가 늘어나지 않고 입력칸 안에서 스크롤한다 */}
      <div className="relative mt-4 min-h-30 flex-1">
        <textarea
          ref={answerRef}
          aria-label="답변"
          placeholder="내 경험을 편하게 들려주세요."
          data-clarity-mask="true"
          value={answer}
          onChange={(e) => onAnswerChange(e.target.value)}
          onFocus={() => setIsExpanded(false)}
          className="absolute inset-0 size-full resize-none px-5 pb-5 text-body-1 font-normal text-gray-900 outline-none placeholder:text-gray-600"
        />
      </div>
    </main>
  );
}

function QuestionContent({ question: { body, situation } }: { question: Question }) {
  if (!body && !situation) return null;
  return (
    <>
      <div className="-mt-1 flex min-h-0 flex-col gap-2 overflow-y-auto px-4 pb-7 font-normal">
        {body && <p>{body}</p>}
        {body && situation && <hr className="border-gray-300" />}
        {situation && (
          <div className="flex flex-col gap-1">
            <p className="flex items-center gap-2 font-medium text-gray-700">
              <Icon name="lock" />
              나에게만 보여요
            </p>
            <p>{situation}</p>
          </div>
        )}
      </div>
      <div
        aria-hidden
        className="pointer-events-none absolute inset-x-0 bottom-0 h-7 bg-linear-to-t from-gray-100 to-transparent"
      />
    </>
  );
}
