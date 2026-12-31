const TABS = ["홈", "보낸 질문", "마이페이지"] as const;

export type BottomTab = (typeof TABS)[number];

type BottomTabBarProps = { active: BottomTab; onSelect: (tab: BottomTab) => void };

// shortcut: 버튼으로 이동을 알린다, 각 탭의 경로가 정해지면 Link로 바꾼다
export function BottomTabBar({ active, onSelect }: BottomTabBarProps) {
  return (
    <nav
      aria-label="주요 메뉴"
      className="sticky bottom-0 mt-auto flex h-14 shrink-0 border-t border-gray-300 bg-background"
    >
      {TABS.map((tab) => (
        <button
          key={tab}
          type="button"
          aria-current={tab === active ? "page" : undefined}
          onClick={() => onSelect(tab)}
          className={`flex-1 text-caption-1 ${tab === active ? "font-semibold text-gray-1000" : "font-normal text-gray-600"}`}
        >
          {tab}
        </button>
      ))}
    </nav>
  );
}
