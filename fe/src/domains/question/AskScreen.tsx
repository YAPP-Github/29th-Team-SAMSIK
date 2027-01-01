import { TopNavigation, TopNavigationAction } from "@/components/TopNavigation";

type QuestionDraft = {
  title: string;
  body: string;
  /** 질문을 받는 사람에게만 보여주는 상황 설명. 비워도 된다 */
  situation: string;
};

type AskScreenProps = {
  draft: QuestionDraft;
  onDraftChange: (changed: Partial<QuestionDraft>) => void;
  onBack: () => void;
  onDone: () => void;
};

export function AskScreen({ draft, onDraftChange, onBack, onDone }: AskScreenProps) {
  const { title, body, situation } = draft;
  const isEmpty = !title && !body && !situation;

  return (
    <main className="flex w-full flex-1 flex-col">
      {/* shortcut: top-8은 UT 진행자용 띠의 높이다, 띠를 지우면 top-0으로 바꾼다.
          아이폰에서 키보드가 화면을 밀어 올린 만큼 내려, '완료'가 보이게 한다 */}
      <div className="sticky top-8 translate-y-(--keyboard-pan) bg-background">
        <TopNavigation
          title="질문 작성"
          onBack={onBack}
          trailing={
            !isEmpty && (
              <TopNavigationAction onClick={onDone} disabled={!title.trim() || !body.trim()}>
                완료
              </TopNavigationAction>
            )
          }
        />
        <div className="px-5">
          <input
            aria-label="제목"
            placeholder="제목을 입력해 주세요."
            value={title}
            onChange={(e) => onDraftChange({ title: e.target.value })}
            className="w-full border-b border-gray-300 py-3 text-headline-1 font-semibold text-gray-900 outline-none placeholder:text-gray-600"
          />
        </div>
      </div>
      <GrowingTextarea
        label="내용"
        placeholder="내용을 자유롭게 작성해주세요."
        value={body}
        onChange={(value) => onDraftChange({ body: value })}
      />
      <div className="h-1.5 shrink-0 bg-gray-100" />
      <GrowingTextarea
        label="상황 (선택)"
        placeholder={"상황을 적어주세요. (선택)\n# 내가 처한 상황은 너겟님에게만 보여요"}
        value={situation}
        onChange={(value) => onDraftChange({ situation: value })}
      />
    </main>
  );
}

type GrowingTextareaProps = {
  label: string;
  placeholder: string;
  value: string;
  onChange: (value: string) => void;
};

/** 남은 높이를 똑같이 나눠 갖다가, 글이 길어지면 글만큼 늘어난다 */
function GrowingTextarea({ label, placeholder, value, onChange }: GrowingTextareaProps) {
  return (
    // textarea는 flex에서 글보다 작게 줄어들 수 있어, 줄어들지 않는 div로 감싼다.
    // flex-1은 부모 높이가 정해지지 않으면 글 길이부터 재므로, 0에서 시작하게 한다
    <div className="flex grow basis-0 flex-col">
      <textarea
        aria-label={label}
        placeholder={placeholder}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="field-sizing-content w-full shrink-0 grow resize-none px-5 py-4 text-body-1 font-normal text-gray-900 outline-none placeholder:text-gray-600"
      />
    </div>
  );
}
