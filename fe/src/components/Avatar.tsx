import Image from "next/image";
import profileBlue from "./icons/profile-blue.svg";
import profileYellow from "./icons/profile.svg";

const SIZES = { S: "size-9", M: "size-10", L: "size-20" };
const COLORS = { yellow: profileYellow, blue: profileBlue };

type AvatarProps = { size: keyof typeof SIZES; color?: keyof typeof COLORS };

// shortcut: 시안에 나온 기본 이미지 두 색만 그린다, 프로필 사진 API가 나오면 나머지 색과 사진 주소를 받는다
export function Avatar({ size, color = "yellow" }: AvatarProps) {
  return <Image src={COLORS[color]} alt="" className={`shrink-0 ${SIZES[size]}`} />;
}
