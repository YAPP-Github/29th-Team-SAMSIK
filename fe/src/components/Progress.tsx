type ProgressProps = { label: string; value: number; max: number };

export function Progress({ label, value, max }: ProgressProps) {
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuenow={value}
      aria-valuemin={0}
      aria-valuemax={max}
      className="h-0.75 w-full overflow-hidden rounded-full bg-gray-300"
    >
      <div
        className="h-full rounded-full bg-gray-1000"
        style={{ width: `${(value / max) * 100}%` }}
      />
    </div>
  );
}
