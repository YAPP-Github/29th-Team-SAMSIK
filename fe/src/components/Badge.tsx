import type { ReactNode } from "react";

const TYPES = {
  info: "bg-blue-100 text-blue-700",
  neutral: "bg-gray-200 text-gray-700",
  deadline: "bg-blue-100 text-blue-700",
  error: "bg-red-100 text-red-700",
};

export function Badge({ type, children }: { type: keyof typeof TYPES; children: ReactNode }) {
  return (
    <span
      className={`inline-block rounded-r1 px-1.5 py-0.5 text-caption-2 font-medium ${TYPES[type]}`}
    >
      {children}
    </span>
  );
}
