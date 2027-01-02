import { useId } from "react";

type TextFieldProps = {
  label: string;
  value: string;
  onChange: (value: string) => void;
  /** 이보다 길게 입력할 수 없다 */
  maxLength?: number;
  /** 있으면 도움말 대신 오류로 보여준다 */
  error?: string;
  helper?: string;
  placeholder?: string;
  multiline?: boolean;
  /** 키보드 Enter 키의 모양과 역할. next: 다음 칸, done: 키보드 닫기 */
  enterKeyHint?: "next" | "done";
};

export function TextField({
  label,
  value,
  onChange,
  maxLength,
  error,
  helper,
  placeholder,
  multiline = false,
  enterKeyHint,
}: TextFieldProps) {
  const id = useId();
  const hasError = error !== undefined;
  const message = error ?? helper;
  const borderColor = hasError ? "border-danger" : "border-transparent focus:border-gray-900";
  const field = {
    id,
    value,
    maxLength,
    placeholder,
    enterKeyHint,
    "aria-invalid": hasError,
    "aria-describedby": message ? `${id}-message` : undefined,
    className: `w-full rounded-r5 border bg-gray-100 px-4 py-2.75 text-body-1 font-normal text-gray-900 outline-none placeholder:text-gray-600 ${multiline ? "h-24 resize-none" : ""} ${borderColor}`,
  };

  return (
    <div className="flex w-full flex-col gap-2">
      <label htmlFor={id} className="text-body-2 font-medium text-gray-800">
        {label}
      </label>
      {multiline ? (
        <textarea {...field} onChange={(e) => onChange(e.target.value)} />
      ) : (
        <input {...field} onChange={(e) => onChange(e.target.value)} />
      )}
      {message && (
        <p
          id={`${id}-message`}
          className={`text-caption-1 font-normal ${hasError ? "text-danger" : "text-gray-600"}`}
        >
          {message}
        </p>
      )}
    </div>
  );
}
