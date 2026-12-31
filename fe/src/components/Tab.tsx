type TabProps = { label: string; selected: boolean; onClick: () => void };

export function Tab({ label, selected, onClick }: TabProps) {
  return (
    <button
      type="button"
      aria-pressed={selected}
      onClick={onClick}
      className={`shrink-0 border-b-2 pt-2 pb-1.5 text-body-1 ${selected ? "border-gray-1000 font-semibold text-gray-1000" : "border-transparent font-medium text-gray-600"}`}
    >
      {label}
    </button>
  );
}
