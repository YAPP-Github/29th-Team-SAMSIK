"use client";

import { useState } from "react";
import { Avatar } from "@/components/Avatar";
import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { Icon, IconButton } from "@/components/Icon";
import { TopNavigation } from "@/components/TopNavigation";

type Question = {
  asker: string;
  askedAt: string;
  title: string;
  body?: string;
  /** 질문자가 답변자에게만 보여주는 상황 설명 */
  situation?: string;
};

type AnswerScreenProps = {
  linkName: string;
  question: Question;
  answer: string;
  onAnswerChange: (answer: string) => void;
  onBack: () => void;
  onSend: () => void;
  onDelete: () => void;
};

/** 받은 질문을 읽고 답한다. 답변을 쓰기 시작하면 질문을 제목만 남기고 접는다 */
export function AnswerScreen({
  linkName,
  question,
  answer,
  onAnswerChange,
  onBack,
  onSend,
  onDelete,
}: AnswerScreenProps) {
  const [isCollapsed, setIsCollapsed] = useState(false);

  return (
    <main className="flex w-full flex-1 flex-col">
      <TopNavigation
        title={linkName}
        onBack={onBack}
        trailing={<QuestionMenu onDelete={onDelete} />}
      />
      {isCollapsed ? (
        <div className="px-5 pt-3">
          <button
            type="button"
            aria-expanded={false}
            onClick={() => setIsCollapsed(false)}
            className="flex w-full items-center gap-2 rounded-r4 bg-gray-100 px-4 py-3 text-left"
          >
            <span className="min-w-0 flex-1 truncate text-body-2 font-semibold text-gray-900">
              {question.title}
            </span>
            <Icon name="chevronDown" />
          </button>
        </div>
      ) : (
        <QuestionDetail question={question} />
      )}
      <textarea
        aria-label="답변"
        placeholder="내 경험을 편하게 들려주세요."
        value={answer}
        onChange={(e) => onAnswerChange(e.target.value)}
        onFocus={() => setIsCollapsed(true)}
        className="field-sizing-content min-h-30 w-full flex-1 resize-none px-5 pt-4 text-body-1 font-normal text-gray-900 outline-none placeholder:text-gray-700"
      />
      <BottomCta>
        <Button full disabled={!answer.trim()} onClick={onSend}>
          답변 보내기
        </Button>
      </BottomCta>
    </main>
  );
}

function QuestionDetail({ question }: { question: Question }) {
  return (
    <article className="flex flex-col border-b-6 border-gray-100 px-5 pt-3 pb-6 text-gray-900">
      <div className="flex gap-3">
        <Avatar size="S" />
        <div className="flex flex-col gap-0.5">
          <p className="text-body-3 font-semibold">{question.asker}</p>
          <p className="text-caption-1 font-medium text-gray-700">{question.askedAt}</p>
        </div>
      </div>
      <h2 className="pt-4 text-heading-2 font-semibold">{question.title}</h2>
      {question.body && <p className="pt-2 text-body-1 font-normal">{question.body}</p>}
      {question.situation && (
        <div className="mt-6 flex flex-col gap-2 rounded-r4 bg-gray-100 px-4 pt-4 pb-3.5 text-body-2 font-medium">
          <p className="flex items-center gap-2 text-gray-700">
            <Icon name="lock" />
            나에게만 보여요
          </p>
          <p>{question.situation}</p>
        </div>
      )}
    </article>
  );
}

function QuestionMenu({ onDelete }: { onDelete: () => void }) {
  const [isOpen, setIsOpen] = useState(false);
  const close = () => setIsOpen(false);

  return (
    <div
      className="relative flex"
      onKeyDown={(e) => {
        if (e.key === "Escape") close();
      }}
    >
      <IconButton name="moreVertical" label="더보기" onClick={() => setIsOpen(!isOpen)} />
      {isOpen && (
        <>
          {/* 메뉴 바깥을 누르면 닫는다 */}
          <div aria-hidden onClick={close} className="fixed inset-0 z-10" />
          <button
            type="button"
            onClick={() => {
              close();
              onDelete();
            }}
            className="absolute top-full right-0 z-20 mt-2 rounded-r4 border border-gray-300 bg-gray-00 px-4 py-3 text-body-2 font-medium whitespace-nowrap text-gray-900 shadow-lg"
          >
            질문 삭제
          </button>
        </>
      )}
    </div>
  );
}
