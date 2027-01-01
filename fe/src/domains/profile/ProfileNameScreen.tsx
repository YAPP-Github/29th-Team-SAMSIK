import { useState } from "react";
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
      <div className="flex flex-col items-center gap-6 px-5 pt-16 pb-6">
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

/** 이름 길이에 맞는 크기로 있다가 누르면 늘어난다. 비워 두면 고치기 전 이름을 쓴다 */
function NameEditor({ name, onChange }: { name: string; onChange: (name: string) => void }) {
  const [original, setOriginal] = useState(name);
  const [value, setValue] = useState(name);

  function change(text: string) {
    setValue(text);
    onChange(text.trim() || original);
  }

  return (
    <div className="flex w-full justify-center">
      <div className="group relative flex max-w-full items-center gap-2 rounded-r5 border border-gray-100 bg-gray-100 px-4 py-3 text-heading-2 font-semibold text-gray-900 transition-all duration-200 ease-out focus-within:grow focus-within:border-gray-900 motion-reduce:transition-none">
        {/* input은 글자 길이에 맞춰 늘지 않아서, 보이지 않는 같은 글자로 너비를 잡는다 */}
        <span
          aria-hidden
          data-clarity-mask="true"
          className="invisible min-w-0 grow overflow-hidden whitespace-pre"
        >
          {value || " "}
        </span>
        {/* -scroll-my: 키보드에 조금 걸릴 때 Screen의 스크롤 여백(24px)까지 더해 크게 움직이지 않게 한다 */}
        <input
          enterKeyHint="done"
          aria-label="닉네임"
          value={value}
          onFocus={() => setOriginal(name)}
          onChange={(e) => change(e.target.value)}
          onBlur={() => setValue(name)}
          className="absolute inset-0 -scroll-my-5 rounded-r5 pr-10 pl-4 text-ellipsis outline-none focus:pr-12"
        />
        <span className="pointer-events-none relative flex group-focus-within:hidden">
          <Icon name="pencil" />
        </span>
        {/* 누르는 순간 입력칸의 포커스가 풀려 수정이 끝나는 것을 막는다 */}
        <span
          onMouseDown={(e) => e.preventDefault()}
          className={`relative hidden ${value && "group-focus-within:flex"}`}
        >
          <IconButton name="closeCircle" label="지우기" onClick={() => change("")} />
        </span>
      </div>
    </div>
  );
}
