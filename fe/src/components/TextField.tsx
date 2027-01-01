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
}: TextFieldProps) {
  const id = useId();
  const hasError = error !== undefined;
  const message = error ?? helper;
  const borderColor = hasError ? "border-danger" : "border-transparent focus:border-gray-1000";
  const field = {
    id,
    value,
    maxLength,
    placeholder,
    "aria-invalid": hasError,
    "aria-describedby": message ? `${id}-message` : undefined,
    className: `w-full rounded-r4 border bg-gray-100 px-4 py-3.5 text-body-1 font-normal outline-none placeholder:text-gray-600 ${multiline ? "h-22 resize-none" : ""} ${borderColor}`,
  };

  return (
    <div className="flex w-full flex-col gap-2">
      <label htmlFor={id} className="text-body-2 font-medium text-gray-700">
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
