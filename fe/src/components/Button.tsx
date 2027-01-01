import type { ComponentProps } from "react";

const VARIANTS = {
  primary: "bg-gray-900 text-gray-00 disabled:bg-gray-300 disabled:text-gray-500",
  secondary: "bg-gray-200 text-gray-1000",
  outline: "border border-gray-400 bg-gray-00 text-gray-900",
  text: "text-gray-700",
  kakao: "bg-kakao text-kakao-label",
};

const SIZES = {
  L: "h-13 rounded-r5 px-5 font-semibold",
  M: "h-10 rounded-r4 px-4 font-medium",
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
  return (
    <button
      type={type}
      className={`flex items-center justify-center gap-2 text-body-2 ${full ? "w-full" : ""} ${SIZES[size]} ${VARIANTS[variant]}`}
      {...props}
    />
  );
}
