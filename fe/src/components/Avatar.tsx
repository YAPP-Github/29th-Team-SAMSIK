import Image from "next/image";
import profile from "./icons/profile.svg";

const SIZES = { S: "size-9", M: "size-10", L: "size-20" };

// shortcut: 노란 기본 이미지만 그린다, 프로필 사진 API가 나오면 색 종류와 사진 주소를 받는다
export function Avatar({ size }: { size: keyof typeof SIZES }) {
  return <Image src={profile} alt="" className={`shrink-0 ${SIZES[size]}`} />;
}
