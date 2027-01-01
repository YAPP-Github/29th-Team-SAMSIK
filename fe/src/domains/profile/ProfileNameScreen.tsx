import { useEffect, useState } from "react";
import { Avatar } from "@/components/Avatar";
import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { Icon, IconButton } from "@/components/Icon";
import { Screen } from "@/components/Screen";
import { TopNavigation } from "@/components/TopNavigation";

type ProfileNameScreenProps = {
  name: string;
  onNameChange: (name: string) => void;
  onBack: () => void;
  onNext: () => void;
};

export function ProfileNameScreen({ name, onNameChange, onBack, onNext }: ProfileNameScreenProps) {
  return (
    <Screen
      top={<TopNavigation onBack={onBack} trailing="1/2" />}
      bottom={
        <BottomCta>
          <Button full onClick={onNext}>
            다음
          </Button>
        </BottomCta>
      }
    >
      <div className="flex flex-col gap-1 px-5 pt-4">
        <h1 className="text-heading-1 font-semibold text-gray-900">프로필을 설정해보세요</h1>
        <p className="text-body-1 font-normal text-gray-700">내 프로필에서 추후 수정이 가능해요</p>
      </div>
      {/* 시안은 누르기 전 위 여백이 16px 더 크다. 누를 때 화면이 튀지 않게 입력할 때의 여백으로 맞춘다 */}
      <div className="flex flex-col items-center gap-6 px-5 pt-12 pb-6">
        {/* shortcut: 사진 변경 배지는 모양만 있다, 사진 고르기 화면이 나오면 버튼으로 바꾼다 */}
        <div className="relative">
          <Avatar size="L" />
          <span className="absolute -right-1.25 -bottom-0.75 flex size-7 items-center justify-center rounded-full border-2 border-gray-00 bg-gray-800">
            <Icon name="image" />
          </span>
        </div>
        <NameEditor name={name} onChange={onNameChange} />
      </div>
    </Screen>
  );
}

/** autoFocus로 포커스하면 아이폰이 화면을 통째로 밀어 올린다 */
const focusInPlace = (input: HTMLInputElement | null) => input?.focus({ preventScroll: true });

/** 누르면 입력칸으로 바뀐다 */
function NameEditor({ name, onChange }: { name: string; onChange: (name: string) => void }) {
  /** 누른 버튼의 너비. 입력칸이 이 너비에서 늘어난다 */
  const [pillWidth, setPillWidth] = useState<number>();

  if (pillWidth !== undefined) {
    return (
      <NameInput
        name={name}
        startWidth={pillWidth}
        onChange={onChange}
        onFinish={() => setPillWidth(undefined)}
      />
    );
  }
  return (
    <button
      type="button"
      onClick={(e) => setPillWidth(e.currentTarget.offsetWidth)}
      className="flex max-w-full items-center gap-2 rounded-r5 border border-gray-100 bg-gray-100 px-4 py-3 text-heading-2 font-semibold text-gray-900"
    >
      <span data-clarity-mask="true" className="truncate">
        {name}
      </span>
      <span className="sr-only">수정</span>
      <Icon name="pencil" />
    </button>
  );
}

/**
 * 비워 두면 고치기 전 이름을 쓴다.
 * 아이폰은 버튼을 눌러도 입력칸의 포커스가 남아서, 포커스가 빠질 때가 아니라 글자를 칠 때마다 알린다
 */
function NameInput({
  name,
  startWidth,
  onChange,
  onFinish,
}: {
  name: string;
  startWidth: number;
  onChange: (name: string) => void;
  onFinish: () => void;
}) {
  const [original] = useState(name);
  const [value, setValue] = useState(name);
  const [isGrown, setIsGrown] = useState(false);

  // 아이폰은 키보드를 띄우는 동안 화면을 잠깐 멈춘다. 바로 늘리면 그사이에 끝나 버려서, 멈춤이 풀린 다음 프레임에 시작한다
  useEffect(() => {
    let frame = requestAnimationFrame(() => {
      frame = requestAnimationFrame(() => setIsGrown(true));
    });
    return () => cancelAnimationFrame(frame);
  }, []);

  function change(text: string) {
    setValue(text);
    onChange(text.trim() || original);
  }

  return (
    <div
      style={{ width: isGrown ? "100%" : startWidth }}
      className={`flex items-center gap-2 rounded-r5 border bg-gray-100 px-4 py-3 transition-all duration-200 ease-out motion-reduce:transition-none ${isGrown ? "border-gray-900" : "border-gray-100"}`}
    >
      <input
        ref={focusInPlace}
        enterKeyHint="done"
        aria-label="닉네임"
        value={value}
        onChange={(e) => change(e.target.value)}
        onBlur={onFinish}
        className="min-w-0 flex-1 text-heading-2 font-semibold text-gray-900 outline-none"
      />
      {value && (
        // 누르는 순간 입력칸의 포커스가 풀려 수정이 끝나는 것을 막는다
        <span className="flex" onMouseDown={(e) => e.preventDefault()}>
          <IconButton name="closeCircle" label="지우기" onClick={() => change("")} />
        </span>
      )}
    </div>
  );
}
