import Image from "next/image";
import { useState } from "react";
import { Avatar } from "@/components/Avatar";
import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { Icon } from "@/components/Icon";
import { Screen } from "@/components/Screen";
import { TopNavigation, TopNavigationAction } from "@/components/TopNavigation";
import shareBlue from "./images/share-blue.svg";
import shareWordmark from "./images/share-wordmark.svg";
import shareYellow from "./images/share-yellow.svg";

type Profile = { name: string; affiliation: string; intro: string };

const CARDS = [
  { color: "yellow", background: "bg-yellow-100", character: shareYellow },
  { color: "blue", background: "bg-blue-100", character: shareBlue },
] as const;

type ShareLinkScreenProps = {
  profile: Profile;
  link: string;
  /** 링크를 복사한 뒤 버튼을 '복사 완료'로 보여준다 */
  copied: boolean;
  onBack: () => void;
  onSkip: () => void;
  onCopyLink: () => void;
  onShareInstagram: () => void;
};

export function ShareLinkScreen({
  profile,
  link,
  copied,
  onBack,
  onSkip,
  onCopyLink,
  onShareInstagram,
}: ShareLinkScreenProps) {
  const [page, setPage] = useState(0);

  return (
    <Screen
      top={
        <TopNavigation
          onBack={onBack}
          trailing={<TopNavigationAction onClick={onSkip}>건너뛰기</TopNavigationAction>}
        />
      }
      bottom={
        <BottomCta>
          <Button full onClick={onShareInstagram}>
            인스타그램 스토리에 공유
          </Button>
        </BottomCta>
      }
    >
      <div className="flex flex-col gap-1 px-5 pt-4">
        <h1 className="text-heading-1 font-semibold text-gray-900">이제 질문을 받을 수 있어요</h1>
        <p className="text-body-1 font-normal text-gray-700">
          내 경험이 궁금한 사람에게 링크를 공유해 보세요
        </p>
      </div>
      {/* 시안 간격은 32px이고, 화면이 낮으면 스크롤이 생기기 전에 먼저 줄어든다 */}
      <div className="h-8 min-h-4" />
      <div
        onScroll={({ currentTarget: { scrollLeft, scrollWidth, clientWidth } }) =>
          setPage(Math.round((scrollLeft / (scrollWidth - clientWidth)) * (CARDS.length - 1)))
        }
        className="flex shrink-0 snap-x snap-mandatory scroll-px-12 scrollbar-none gap-3 overflow-x-auto px-12"
      >
        {CARDS.map((card) => (
          <ShareCard key={card.color} profile={profile} {...card} />
        ))}
      </div>
      <div aria-hidden className="mt-2 flex justify-center gap-1.25">
        {CARDS.map(({ color }, index) => (
          <span
            key={color}
            className={`h-1.5 rounded-full transition-all duration-200 motion-reduce:transition-none ${index === page ? "w-3.5 bg-gray-1000" : "w-1.5 bg-gray-500"}`}
          />
        ))}
      </div>
      <div className="mx-auto mt-4 flex w-68 items-center justify-between">
        <p className="text-body-3 font-normal text-gray-900">{link}</p>
        <button
          type="button"
          onClick={onCopyLink}
          className={`flex items-center gap-1 rounded-r3 bg-gray-100 px-3 py-1.75 text-body-3 font-semibold ${copied ? "text-gray-900" : "text-gray-700"}`}
        >
          <Icon name={copied ? "checkCircle" : "copy"} />
          {copied ? "복사 완료" : "복사"}
        </button>
      </div>
    </Screen>
  );
}

function ShareCard({
  profile,
  color,
  background,
  character,
}: { profile: Profile } & (typeof CARDS)[number]) {
  return (
    <section
      className={`relative flex h-84 w-68 shrink-0 snap-start flex-col justify-between overflow-hidden rounded-r8 p-6 ${background}`}
    >
      <Image src={character} alt="" className="absolute top-19.75 -left-36 max-w-none" />
      <Image src={shareWordmark} alt="nugett" className="relative" />
      <div data-clarity-mask="true" className="relative flex flex-col gap-2.5 text-gray-900">
        <Avatar size="M" color={color} />
        <div className="flex flex-col gap-0.5">
          <p className="truncate text-title-3 font-bold">{profile.name}</p>
          {profile.affiliation && (
            <p className="truncate text-body-2 font-medium">{profile.affiliation}</p>
          )}
        </div>
        {profile.intro && (
          <p className="line-clamp-2 text-body-2 font-medium wrap-break-word text-gray-1000">
            {profile.intro}
          </p>
        )}
      </div>
    </section>
  );
}
