import { useState } from "react";
import { Avatar } from "@/components/Avatar";
import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { Icon } from "@/components/Icon";
import { TopNavigation } from "@/components/TopNavigation";

type ProfileNameScreenProps = {
  name: string;
  onNameChange: (name: string) => void;
  onBack: () => void;
  onNext: () => void;
};

export function ProfileNameScreen({ name, onNameChange, onBack, onNext }: ProfileNameScreenProps) {
  return (
    <main className="mx-auto flex w-full max-w-sm flex-1 flex-col">
      <TopNavigation onBack={onBack} trailing="1/2" />
      <div className="flex flex-col gap-1.5 px-5 pt-4.5">
        <h1 className="text-heading-1 font-semibold">프로필을 설정해보세요</h1>
        <p className="text-body-1 font-normal text-gray-700">내 프로필에서 추후 수정이 가능해요</p>
      </div>
      <div className="flex flex-col items-center gap-8 px-5 py-20">
        {/* shortcut: 사진 변경 배지는 모양만 있다, 사진 고르기 화면이 나오면 버튼으로 바꾼다 */}
        <div className="relative">
          <Avatar size="L" />
          <span className="absolute -right-0.75 -bottom-0.25 flex size-6 items-center justify-center rounded-full border-2 border-gray-00 bg-gray-800">
            <Icon name="image" />
          </span>
        </div>
        <NameEditor name={name} onChange={onNameChange} />
      </div>
      <BottomCta>
        <Button full onClick={onNext}>
          다음
        </Button>
      </BottomCta>
    </main>
  );
}

/** 누르면 입력칸으로 바뀐다. 비워 두고 나가면 원래 이름으로 돌아간다 */
function NameEditor({ name, onChange }: { name: string; onChange: (name: string) => void }) {
  const [draft, setDraft] = useState<string | null>(null);

  function finish(value: string) {
    if (value.trim()) onChange(value.trim());
    setDraft(null);
  }

  if (draft === null) {
    return (
      <button
        type="button"
        onClick={() => setDraft(name)}
        className="flex max-w-full items-center gap-2 rounded-r4 bg-gray-100 px-4.5 py-3.5 text-heading-1 font-semibold text-gray-900"
      >
        <span data-clarity-mask="true" className="truncate">
          {name}
        </span>
        <span className="sr-only">수정</span>
        <Icon name="pencil" />
      </button>
    );
  }
  return (
    <input
      autoFocus
      aria-label="닉네임"
      value={draft}
      onChange={(e) => setDraft(e.target.value)}
      onBlur={() => finish(draft)}
      onKeyDown={(e) => {
        // 한글을 조합하는 중의 Enter는 글자를 확정하는 키라 끝내지 않는다
        if (e.key === "Enter" && !e.nativeEvent.isComposing) e.currentTarget.blur();
      }}
      className="w-full rounded-r4 border border-gray-1000 bg-gray-100 px-4.5 py-3.25 text-heading-1 font-semibold text-gray-900 outline-none"
    />
  );
}
