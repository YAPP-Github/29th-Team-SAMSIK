import { Collapsible } from "@base-ui/react/collapsible";
import Image from "next/image";
import { Avatar } from "@/components/Avatar";
import { Button } from "@/components/Button";
import { Icon } from "@/components/Icon";
import { Screen } from "@/components/Screen";
import { TopNavigation } from "@/components/TopNavigation";
import chevronDown from "./images/manage-chevron-down.svg";
import more from "./images/manage-more.svg";
import { formatDaysLeft } from "./utils/daysLeft";

type ClosedLink = { id: string; name: string; questionCount: number };
/** closesAt: 화면에 그대로 보이는 마감 시각. 예: "12월 31일 23:59" */
type OpenLink = ClosedLink & { daysLeft: number; closesAt: string };

type LinkManageScreenProps = {
  openLinks: readonly OpenLink[];
  closedLinks: readonly ClosedLink[];
  onBack: () => void;
  onOpenProfileMenu: () => void;
  onShareProfile: () => void;
  onExpandLink?: (link: OpenLink) => void;
  onCloseLink: (link: OpenLink) => void;
  onShareLink: (link: OpenLink) => void;
  onSelectClosedLink: (link: ClosedLink) => void;
  onCreateLink: () => void;
};

export function LinkManageScreen({
  openLinks,
  closedLinks,
  onBack,
  onOpenProfileMenu,
  onShareProfile,
  onExpandLink,
  onCloseLink,
  onShareLink,
  onSelectClosedLink,
  onCreateLink,
}: LinkManageScreenProps) {
  return (
    <Screen
      top={<TopNavigation onBack={onBack} />}
      bottom={
        // 본문 위에 떠 있는 버튼이라 아래 영역의 높이는 차지하지 않는다
        <div className="relative">
          <button
            type="button"
            aria-label="새 링크 만들기"
            onClick={onCreateLink}
            className="absolute right-5 bottom-5 flex size-14 items-center justify-center rounded-full bg-gray-900"
          >
            <Icon name="plus" />
          </button>
        </div>
      }
    >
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
          <OpenLinkCard
            key={link.id}
            link={link}
            onExpand={() => onExpandLink?.(link)}
            onClose={() => onCloseLink(link)}
            onShare={() => onShareLink(link)}
          />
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
      {/* 끝까지 스크롤하면 마지막 링크가 떠 있는 버튼에 가리지 않는다 */}
      <div className="h-19 shrink-0" />
    </Screen>
  );
}

type OpenLinkCardProps = {
  link: OpenLink;
  onExpand: () => void;
  onClose: () => void;
  onShare: () => void;
};

/** 누르면 마감 시각과 버튼이 펼쳐진다 */
function OpenLinkCard({ link, onExpand, onClose, onShare }: OpenLinkCardProps) {
  return (
    <Collapsible.Root
      onOpenChange={(open) => {
        if (open) onExpand();
      }}
      className="group rounded-r5 border border-gray-100 bg-gray-100 transition-colors duration-200 data-open:border-gray-300 data-open:bg-gray-00 motion-reduce:transition-none"
    >
      <Collapsible.Trigger className="flex w-full items-center gap-3 p-3.75 text-left">
        <Avatar size="M" color="blue" />
        <span className="flex min-w-0 flex-1 flex-col gap-0.5 transition-all duration-200 group-data-open:gap-0 motion-reduce:transition-none">
          <span className="truncate text-body-2 font-semibold text-gray-900 transition-all duration-200 group-data-open:text-body-1 motion-reduce:transition-none">
            {link.name}
          </span>
          <span className="text-body-3 font-medium text-gray-700 group-data-open:text-gray-800">
            {formatDaysLeft(link.daysLeft)} · 받은 질문 {link.questionCount}개
          </span>
        </span>
        <Image
          src={chevronDown}
          alt=""
          className="shrink-0 transition-transform duration-200 group-data-open:rotate-180 motion-reduce:transition-none"
        />
      </Collapsible.Trigger>
      <Collapsible.Panel className="h-(--collapsible-panel-height) overflow-hidden transition-all duration-200 ease-out data-ending-style:h-0 data-starting-style:h-0 motion-reduce:transition-none">
        <div className="flex flex-col gap-3 px-3.75 pb-3.75">
          <p className="-mt-0.75 text-caption-1 font-medium text-gray-800">
            {link.closesAt}에 링크가 닫혀요.
          </p>
          <div className="flex gap-2">
            <span className="shrink-0">
              <Button variant="outline" size="M" onClick={onClose}>
                지금 닫기
              </Button>
            </span>
            <Button size="M" full onClick={onShare}>
              링크 공유하기
            </Button>
          </div>
        </div>
      </Collapsible.Panel>
    </Collapsible.Root>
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
