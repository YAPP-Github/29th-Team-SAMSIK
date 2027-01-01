import { Icon } from "./Icon";

type CheckboxProps = { checked: boolean; onChange: (checked: boolean) => void };

/** 이름과 누르는 영역은 감싸는 label이 정한다 */
export function Checkbox({ checked, onChange }: CheckboxProps) {
  return (
    <span className="relative flex size-5 shrink-0 items-center justify-center">
      <input
        type="checkbox"
        checked={checked}
        onChange={(e) => onChange(e.target.checked)}
        className="absolute inset-0 appearance-none rounded-r2 border border-gray-400 bg-gray-00 checked:border-gray-900 checked:bg-gray-900"
      />
      {checked && (
        <span className="pointer-events-none relative">
          <Icon name="checkWhite" />
        </span>
      )}
    </span>
  );
}
