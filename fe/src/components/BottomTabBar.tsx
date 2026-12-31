import home from "./icons/home.svg";
import sent from "./icons/sent.svg";
import user from "./icons/user.svg";

const TABS = [
  { label: "홈", icon: home },
  { label: "보낸 질문", icon: sent },
  { label: "마이 페이지", icon: user },
] as const;

export type BottomTab = (typeof TABS)[number]["label"];

type BottomTabBarProps = { active: BottomTab; onSelect: (tab: BottomTab) => void };

// shortcut: 버튼으로 이동을 알린다, 각 탭의 경로가 정해지면 Link로 바꾼다
export function BottomTabBar({ active, onSelect }: BottomTabBarProps) {
  return (
    <nav
      aria-label="주요 메뉴"
      className="sticky bottom-0 mt-auto flex shrink-0 bg-background px-4"
    >
      {TABS.map(({ label, icon }) => (
        <button
          key={label}
          type="button"
          aria-current={label === active ? "page" : undefined}
          onClick={() => onSelect(label)}
          className={`flex h-15 flex-1 flex-col items-center justify-center gap-1 text-caption-2 font-medium ${label === active ? "text-gray-900" : "text-gray-700"}`}
        >
          {/* 선택 여부에 따라 색이 바뀌어, 아이콘을 글자색으로 칠한다 */}
          <span
            aria-hidden
            className="size-6 bg-current"
            style={{ maskImage: `url("${icon.src}")` }}
          />
          {label}
        </button>
      ))}
    </nav>
  );
}
