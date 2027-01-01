"use client";

import { Collapsible } from "@base-ui/react/collapsible";
import { useEffect, useRef, useState } from "react";
import { Icon } from "@/components/Icon";
import { Screen } from "@/components/Screen";
import { TopNavigation, TopNavigationAction } from "@/components/TopNavigation";

type Question = {
  title: string;
  body: string;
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
    // autoFocus는 쓰던 답변이 있어도 커서를 맨 앞에 두고, 아이폰에서는 화면을 통째로 밀어 올린다
    const field = answerRef.current;
    field?.setSelectionRange(field.value.length, field.value.length);
    field?.focus({ preventScroll: true });
  }, []);

  return (
    <Screen
      top={
        <TopNavigation
          title="답변 작성"
          onBack={onBack}
          trailing={
            <TopNavigationAction disabled={!answer.trim()} onClick={onSend}>
              완료
            </TopNavigationAction>
          }
        />
      }
    >
      <div className="px-5 pt-3">
        <Collapsible.Root
          open={isExpanded}
          onOpenChange={(open) => {
            // 아이폰은 버튼을 눌러도 입력칸의 포커스가 남아 키보드가 내려가지 않는다
            answerRef.current?.blur();
            setIsExpanded(open);
          }}
          className="overflow-hidden rounded-r5 bg-gray-100 text-body-2 text-gray-900"
        >
          <Collapsible.Trigger className="flex w-full items-center gap-2 px-4 py-3 text-left transition-all duration-200 ease-out data-panel-open:pb-2 motion-reduce:transition-none">
            <span className="min-w-0 flex-1 truncate font-semibold">{question.title}</span>
            <Icon name="chevronDown" />
          </Collapsible.Trigger>
          <Collapsible.Panel className="relative h-(--collapsible-panel-height) overflow-hidden transition-all duration-200 ease-out data-ending-style:h-0 data-starting-style:h-0 motion-reduce:transition-none">
            <QuestionContent question={question} />
          </Collapsible.Panel>
        </Collapsible.Root>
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
          className="absolute inset-0 size-full resize-none overscroll-none px-5 pb-5 text-body-1 font-normal text-gray-900 outline-none placeholder:text-gray-600"
        />
      </div>
    </Screen>
  );
}

function QuestionContent({ question: { body, situation } }: { question: Question }) {
  return (
    <>
      <div className="flex max-h-38 flex-col gap-2 overflow-y-auto px-4 pb-7 font-normal">
        <p>{body}</p>
        {situation && (
          <div className="flex flex-col gap-1 border-t border-gray-300 pt-2">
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
