import type { ReactNode } from "react";
import { Avatar } from "@/components/Avatar";
import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { TopNavigation } from "@/components/TopNavigation";

type Profile = { name: string; affiliation: string; intro: string };

type ShareLinkScreenProps = {
  profile: Profile;
  onBack: () => void;
  onSkip: () => void;
  onShareLinkedIn: () => void;
  onShareInstagram: () => void;
  onShareLink: () => void;
};

export function ShareLinkScreen({
  profile,
  onBack,
  onSkip,
  onShareLinkedIn,
  onShareInstagram,
  onShareLink,
}: ShareLinkScreenProps) {
  return (
    <main className="mx-auto flex w-full max-w-sm flex-1 flex-col">
      <TopNavigation
        onBack={onBack}
        trailing={
          <button type="button" onClick={onSkip} className="-m-2 p-2">
            건너뛰기
          </button>
        }
      />
      <div className="flex flex-col gap-1.5 px-5 pt-4.5">
        <h1 className="text-heading-1 font-semibold">이제 질문을 받을 수 있어요!</h1>
        <p className="text-body-1 font-normal text-gray-700">
          내 경험이 궁금한 사람에게 링크를 공유해 보세요
        </p>
      </div>
      <div className="flex shrink-0 snap-x snap-mandatory scroll-px-14.5 gap-4 overflow-x-auto px-14.5 pt-9.5 pb-2">
        <ProfileCard profile={profile}>
          <button
            type="button"
            onClick={onShareLinkedIn}
            className="h-11 w-full rounded-r4 bg-gray-1000 text-body-3 font-medium text-gray-00"
          >
            링크드인에 공유하기
          </button>
        </ProfileCard>
        <ProfileCard profile={profile}>
          <p className="text-body-3 font-semibold">nugett</p>
        </ProfileCard>
      </div>
      <BottomCta>
        <Button full onClick={onShareInstagram}>
          인스타그램 스토리에 공유
        </Button>
        <Button variant="text" size="M" onClick={onShareLink}>
          링크 공유하기
        </Button>
      </BottomCta>
    </main>
  );
}

function ProfileCard({ profile, children }: { profile: Profile; children: ReactNode }) {
  return (
    <section className="flex h-85 w-62 shrink-0 snap-start flex-col items-center rounded-r5 bg-gray-100 px-5 py-6.5 text-center">
      <Avatar size="L" />
      <div data-clarity-mask="true" className="flex w-full flex-col items-center gap-3 pt-3">
        <p className="w-full truncate text-body-2 font-semibold">{profile.name}</p>
        {profile.affiliation && (
          <p className="w-full truncate text-caption-1 font-normal text-gray-700">
            {profile.affiliation}
          </p>
        )}
        {profile.intro && (
          <p className="line-clamp-2 w-full border-t border-gray-300 pt-3 text-caption-1 font-normal text-gray-900">
            {profile.intro}
          </p>
        )}
      </div>
      <div className="mt-auto w-full">{children}</div>
    </section>
  );
}
