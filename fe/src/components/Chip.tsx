type ChipProps = { label: string; selected: boolean; onClick: () => void };

export function Chip({ label, selected, onClick }: ChipProps) {
  return (
    <button
      type="button"
      aria-pressed={selected}
      onClick={onClick}
      className={`h-8 shrink-0 rounded-r3 px-3 text-body-3 font-medium ${selected ? "bg-gray-1000 text-gray-00" : "bg-gray-200 text-gray-700"}`}
    >
      {label}
    </button>
  );
}
