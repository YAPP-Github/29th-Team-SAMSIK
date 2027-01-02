import { Screen } from "@/components/Screen";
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
    <Screen
      top={
        <>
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
              enterKeyHint="next"
              placeholder="제목을 입력해 주세요."
              value={title}
              onChange={(e) => onDraftChange({ title: e.target.value })}
              className="w-full border-b border-gray-300 py-3 text-headline-1 font-semibold text-gray-900 outline-none placeholder:text-gray-600"
            />
          </div>
        </>
      }
    >
      {/* 높이를 화면에 맞춰 나누면 키보드가 뜰 때마다 칸과 구분선이 움직여서, 시안의 높이로 고정한다 */}
      <GrowingTextarea
        className="min-h-71"
        label="내용"
        placeholder="내용을 자유롭게 작성해주세요."
        value={body}
        onChange={(value) => onDraftChange({ body: value })}
      />
      <div className="h-1.5 shrink-0 bg-gray-100" />
      {/* 사파리는 두 줄짜리 안내 글을 한 줄로 재서, 두 줄 높이를 정해 둔다 */}
      <GrowingTextarea
        className="min-h-20 grow"
        label="상황 (선택)"
        placeholder={"상황을 적어주세요. (선택)\n# 내가 처한 상황은 너겟님에게만 보여요"}
        value={situation}
        onChange={(value) => onDraftChange({ situation: value })}
      />
    </Screen>
  );
}

type GrowingTextareaProps = {
  className: string;
  label: string;
  placeholder: string;
  value: string;
  onChange: (value: string) => void;
};

/** 글이 길어지면 글만큼 늘어난다 */
function GrowingTextarea({ className, label, placeholder, value, onChange }: GrowingTextareaProps) {
  return (
    // textarea는 flex에서 글보다 작게 줄어들 수 있어, 줄어들지 않는 div로 감싼다
    <div className={`flex shrink-0 flex-col ${className}`}>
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
