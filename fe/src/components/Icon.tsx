import Image from "next/image";
import bell from "./icons/bell.svg";
import checkCircle from "./icons/check-circle.svg";
import checkWhite from "./icons/check-white.svg";
import check from "./icons/check.svg";
import chevronDown from "./icons/chevron-down.svg";
import chevronLeft from "./icons/chevron-left.svg";
import closeCircle from "./icons/close-circle.svg";
import close from "./icons/close.svg";
import copy from "./icons/copy.svg";
import image from "./icons/image.svg";
import link from "./icons/link.svg";
import lock from "./icons/lock.svg";
import moreVertical from "./icons/more-vertical.svg";
import pencil from "./icons/pencil.svg";
import plus from "./icons/plus.svg";
import send from "./icons/send.svg";
import settings from "./icons/settings.svg";

const ICONS = {
  bell,
  check,
  checkCircle,
  checkWhite,
  chevronDown,
  chevronLeft,
  close,
  closeCircle,
  copy,
  image,
  link,
  lock,
  moreVertical,
  pencil,
  plus,
  send,
  settings,
};

type IconProps = { name: keyof typeof ICONS };

/** 장식용 아이콘. 색은 Figma에서 내보낸 SVG에 들어 있다 */
export function Icon({ name }: IconProps) {
  return <Image src={ICONS[name]} alt="" className="shrink-0" />;
}

/** 아이콘만 있는 버튼. 보이는 크기는 24px이고 누르는 영역은 40px이다 */
export function IconButton({
  name,
  label,
  onClick,
}: IconProps & { label: string; onClick: () => void }) {
  return (
    <button type="button" aria-label={label} onClick={onClick} className="-m-2 p-2">
      <Icon name={name} />
    </button>
  );
}
