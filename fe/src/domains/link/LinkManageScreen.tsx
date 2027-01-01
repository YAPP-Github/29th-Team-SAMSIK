import Image from "next/image";
import { Avatar } from "@/components/Avatar";
import { Button } from "@/components/Button";
import { Icon } from "@/components/Icon";
import { TopNavigation } from "@/components/TopNavigation";
import chevronDown from "./images/manage-chevron-down.svg";
import more from "./images/manage-more.svg";

type ClosedLink = { id: string; name: string; questionCount: number };
type OpenLink = ClosedLink & { daysLeft: number };

type LinkManageScreenProps = {
  openLinks: readonly OpenLink[];
  closedLinks: readonly ClosedLink[];
  onBack: () => void;
  onOpenProfileMenu: () => void;
  onShareProfile: () => void;
  onSelectOpenLink: (link: OpenLink) => void;
  onSelectClosedLink: (link: ClosedLink) => void;
  onCreateLink: () => void;
};

export function LinkManageScreen({
  openLinks,
  closedLinks,
  onBack,
  onOpenProfileMenu,
  onShareProfile,
  onSelectOpenLink,
  onSelectClosedLink,
  onCreateLink,
}: LinkManageScreenProps) {
  return (
    <main className="flex w-full flex-1 flex-col">
      <TopNavigation onBack={onBack} />
      <div className="flex flex-col gap-3 px-5 pt-3">
        <section className="flex flex-col gap-3 rounded-r5 border border-gray-300 p-4">
          <div className="flex items-center gap-3">
            <Avatar size="M" />
            <div className="min-w-0 flex-1">
              <h2 className="text-body-1 font-semibold text-gray-900">내 프로필</h2>
              <p className="flex items-center gap-1.5 text-caption-1 font-medium text-gray-800">
                <span aria-hidden className="size-1.5 rounded-full bg-blue-500" />
                질문 받는 중
              </p>
            </div>
            <button
              type="button"
              aria-label="내 프로필 더보기"
              onClick={onOpenProfileMenu}
              className="-my-1 -mr-2 shrink-0 py-3 pr-2 pl-4"
            >
              <Image src={more} alt="" />
            </button>
          </div>
          <p className="text-caption-1 font-medium text-gray-800">
            내 프로필을 방문한 사람에게 언제든 질문을 받을 수 있어요.
          </p>
          <Button size="M" full onClick={onShareProfile}>
            링크 공유하기
          </Button>
        </section>
        {openLinks.map((link) => (
          <button
            key={link.id}
            type="button"
            onClick={() => onSelectOpenLink(link)}
            className="flex w-full items-center gap-3 rounded-r5 bg-gray-100 p-4 text-left"
          >
            <Avatar size="M" color="blue" />
            <LinkSummary
              name={link.name}
              detail={`D-${link.daysLeft} · 받은 질문 ${link.questionCount}개`}
            />
            <Image src={chevronDown} alt="" className="shrink-0" />
          </button>
        ))}
      </div>
      {closedLinks.length > 0 && (
        <section className="flex flex-col gap-2 px-5 pt-8 pb-6">
          <h2 className="flex gap-1 text-body-2 font-semibold text-gray-900">
            닫힌 링크 <span className="text-gray-600">{closedLinks.length}</span>
          </h2>
          {closedLinks.map((link) => (
            <button
              key={link.id}
              type="button"
              onClick={() => onSelectClosedLink(link)}
              className="flex w-full items-center gap-3 rounded-r5 bg-gray-100 p-4 text-left"
            >
              <LinkSummary name={link.name} detail={`받은 질문 ${link.questionCount}개`} />
              <span className="shrink-0 text-caption-1 font-normal text-gray-800">더보기</span>
            </button>
          ))}
        </section>
      )}
      {/* fixed는 넓은 화면에서 창 끝에 붙어서, 앱 폭 안에 머무는 sticky를 쓴다 */}
      <button
        type="button"
        aria-label="새 링크 만들기"
        onClick={onCreateLink}
        className="sticky bottom-5 mt-auto mr-5 mb-5 flex size-14 shrink-0 items-center justify-center self-end rounded-full bg-gray-900"
      >
        <Icon name="plus" />
      </button>
    </main>
  );
}

function LinkSummary({ name, detail }: { name: string; detail: string }) {
  return (
    <span className="flex min-w-0 flex-1 flex-col gap-0.5">
      <span className="truncate text-body-2 font-semibold text-gray-900">{name}</span>
      <span className="text-body-3 font-medium text-gray-700">{detail}</span>
    </span>
  );
}
