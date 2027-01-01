import { Icon } from "./Icon";

type CheckboxProps = { checked: boolean; onChange: (checked: boolean) => void };

/** 이름과 누르는 영역은 감싸는 label이 정한다 */
export function Checkbox({ checked, onChange }: CheckboxProps) {
  return (
    // 크기는 여기서만 정하고, 상자와 체크는 이 칸에 대한 비율로 따라온다
    <span className="relative size-5 shrink-0">
      {/* 아이폰은 체크박스에 기본 크기 16px이 있어서, size-full이 없으면 칸보다 작게 그려진다 */}
      <input
        type="checkbox"
        checked={checked}
        onChange={(e) => onChange(e.target.checked)}
        className="block size-full appearance-none rounded-r2 border border-gray-400 bg-gray-00 checked:border-gray-900 checked:bg-gray-900"
      />
      {checked && (
        <span className="pointer-events-none absolute inset-0 m-auto size-4/5 *:size-full">
          <Icon name="checkWhite" />
        </span>
      )}
    </span>
  );
}
