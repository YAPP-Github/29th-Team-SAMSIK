import Image from "next/image";
import { Icon } from "@/components/Icon";
import character from "./images/character.svg";

type LinkBannerProps = { name: string; address: string; onCopy: () => void };

/** 홈 맨 위에서 내 링크 하나를 보여주고 복사하게 한다 */
export function LinkBanner({ name, address, onCopy }: LinkBannerProps) {
  return (
    <section className="relative overflow-hidden rounded-r5 bg-yellow-100 px-4 pt-4 pb-3">
      <Image
        src={character}
        alt=""
        className="absolute top-4.5 right-8.5 -scale-y-100 -rotate-165"
      />
      <h2 className="truncate pr-24 pl-1 text-headline-1 font-semibold text-gray-900">{name}</h2>
      <div className="relative mt-2 flex h-10.5 items-center justify-between gap-2 rounded-r4 bg-gray-00 px-3.5">
        <p className="truncate text-body-2 font-medium text-gray-900">{address}</p>
        <button
          type="button"
          onClick={onCopy}
          className="-m-2 flex shrink-0 items-center gap-1 p-2 text-body-3 font-semibold text-gray-700"
        >
          <Icon name="copy" />
          복사
        </button>
      </div>
    </section>
  );
}
