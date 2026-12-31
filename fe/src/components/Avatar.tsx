const SIZES = { S: "size-8", M: "size-14", L: "size-24" };

// shortcut: 기본 이미지만 그린다, 프로필 사진 API가 나오면 사진 주소를 받는다
export function Avatar({ size }: { size: keyof typeof SIZES }) {
  return <div aria-hidden className={`shrink-0 rounded-full bg-gray-400 ${SIZES[size]}`} />;
}
