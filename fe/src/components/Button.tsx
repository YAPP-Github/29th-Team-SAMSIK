import type { ComponentProps } from "react";

const VARIANTS = {
  primary: "bg-gray-900 font-medium text-gray-00 disabled:bg-gray-300 disabled:text-gray-500",
  secondary: "bg-gray-200 font-medium text-gray-1000",
  outline: "border border-gray-400 bg-gray-00 font-medium text-gray-1000",
  text: "font-normal text-gray-700",
  kakao: "bg-kakao font-medium text-kakao-label",
};

const SIZES = {
  L: "h-13 rounded-r4 px-5",
  M: "h-11 rounded-r3 px-4",
};

type ButtonProps = Omit<ComponentProps<"button">, "className"> & {
  variant?: keyof typeof VARIANTS;
  /** 하단 CTA는 L, 시트와 카드 안은 M */
  size?: keyof typeof SIZES;
  /** 부모 너비를 채운다 */
  full?: boolean;
};

export function Button({
  variant = "primary",
  size = "L",
  full = false,
  type = "button",
  ...props
}: ButtonProps) {
  // 텍스트 버튼은 보조 동작이라 L에서도 글자가 작다
  const hasSmallLabel = size === "M" || variant === "text";
  return (
    <button
      type={type}
      className={`flex items-center justify-center gap-2 ${full ? "w-full" : ""} ${hasSmallLabel ? "text-body-2" : "text-body-1"} ${SIZES[size]} ${VARIANTS[variant]}`}
      {...props}
    />
  );
}
