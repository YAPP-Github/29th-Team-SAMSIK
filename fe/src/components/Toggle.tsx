type ToggleProps = { label: string; checked: boolean; onChange: (checked: boolean) => void };

export function Toggle({ label, checked, onChange }: ToggleProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-label={label}
      aria-checked={checked}
      onClick={() => onChange(!checked)}
      className={`h-7 w-12 shrink-0 rounded-full p-0.75 transition-colors ${checked ? "bg-gray-1000" : "bg-gray-400"}`}
    >
      <span
        className={`block size-5.5 rounded-full bg-gray-00 transition-transform ${checked ? "translate-x-5" : ""}`}
      />
    </button>
  );
}
