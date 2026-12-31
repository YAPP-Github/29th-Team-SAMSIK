import { useId } from "react";

type TextFieldProps = {
  label: string;
  value: string;
  onChange: (value: string) => void;
  /** 글자 수 옆에 보여줄 최대 글자 수. 입력을 막지는 않는다 */
  countLimit: number;
  /** 있으면 도움말 대신 오류로 보여준다 */
  error?: string;
  helper?: string;
  placeholder?: string;
  multiline?: boolean;
};

export function TextField({
  label,
  value,
  onChange,
  countLimit,
  error,
  helper,
  placeholder,
  multiline = false,
}: TextFieldProps) {
  const id = useId();
  const hasError = error !== undefined;
  const boxColor = hasError
    ? "border-danger bg-gray-00"
    : "border-transparent bg-gray-200 focus:border-blue-700 focus:bg-gray-00";
  const field = {
    id,
    value,
    placeholder,
    "aria-invalid": hasError,
    "aria-describedby": `${id}-helper`,
    className: `w-full rounded-r4 border px-4 py-3 text-body-1 font-normal outline-none placeholder:text-gray-600 ${multiline ? "h-24 resize-none" : ""} ${boxColor}`,
  };

  return (
    <div className="flex w-full flex-col gap-2">
      <label htmlFor={id} className="text-body-3 font-normal text-gray-700">
        {label}
      </label>
      {multiline ? (
        <textarea {...field} onChange={(e) => onChange(e.target.value)} />
      ) : (
        <input {...field} onChange={(e) => onChange(e.target.value)} />
      )}
      <div
        id={`${id}-helper`}
        className={`flex justify-between gap-2 text-caption-1 font-normal ${hasError ? "text-danger" : "text-gray-600"}`}
      >
        <span>{error ?? helper}</span>
        <span>
          {value.length}/{countLimit}
        </span>
      </div>
    </div>
  );
}
