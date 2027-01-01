"use client";

import { useState } from "react";
import { Avatar } from "@/components/Avatar";
import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { Icon, IconButton } from "@/components/Icon";
import { Screen } from "@/components/Screen";
import { TopNavigation } from "@/components/TopNavigation";

type QuestionDetailScreenProps = {
  linkName: string;
  question: {
    asker: string;
    askedAt: string;
    title: string;
    body: string;
    /** 질문자가 답변자에게만 보여주는 상황 설명 */
    situation?: string;
  };
  onBack: () => void;
  onAnswer: () => void;
  onDelete: () => void;
};

/** 받은 질문을 읽는다. 답변은 다음 화면에서 쓴다 */
export function QuestionDetailScreen({
  linkName,
  question,
  onBack,
  onAnswer,
  onDelete,
}: QuestionDetailScreenProps) {
  return (
    <Screen
      top={
        <TopNavigation
          title={linkName}
          onBack={onBack}
          trailing={<QuestionMenu onDelete={onDelete} />}
        />
      }
      bottom={
        <BottomCta>
          <Button full onClick={onAnswer}>
            답변 보내기
          </Button>
        </BottomCta>
      }
    >
      <article className="flex flex-col px-5 pt-3 text-gray-900">
        <div className="flex gap-3">
          <Avatar size="S" />
          <div className="flex flex-col gap-0.5">
            <p className="text-body-3 font-semibold">{question.asker}</p>
            <p className="text-caption-1 font-medium text-gray-700">{question.askedAt}</p>
          </div>
        </div>
        <h2 className="pt-4 text-heading-2 font-semibold">{question.title}</h2>
        <p className="pt-2 text-body-1 font-normal">{question.body}</p>
        {question.situation && (
          <div className="mt-6 flex flex-col gap-2 rounded-r5 bg-gray-100 px-4 pt-4 pb-3.5 text-body-2 font-medium">
            <p className="flex items-center gap-2 text-gray-700">
              <Icon name="lock" />
              나에게만 보여요
            </p>
            <p>{question.situation}</p>
          </div>
        )}
      </article>
    </Screen>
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
            className="absolute top-full right-0 z-20 mt-3 rounded-r4 border border-gray-300 bg-gray-00 px-4 py-3 text-body-2 font-medium whitespace-nowrap text-gray-900 shadow-lg"
          >
            질문 삭제
          </button>
        </>
      )}
    </div>
  );
}
