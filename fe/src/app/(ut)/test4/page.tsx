"use client";

import { LinkManageScreen } from "@/domains/link/LinkManageScreen";
import { saveRecord } from "../_lib/records";
import { useUtToast } from "../_lib/useUtToast";
import { CLOSED_LINKS, OPEN_LINKS } from "./links";

export default function Test4Page() {
  const { misclick } = useUtToast();

  return (
    <LinkManageScreen
      openLinks={OPEN_LINKS}
      closedLinks={CLOSED_LINKS}
      onBack={() => misclick("뒤로 가기")}
      onOpenProfileMenu={() => misclick("내 프로필 더보기")}
      onShareProfile={() => misclick("링크 공유하기")}
      onExpandLink={(link) => saveRecord({ task: "test4", field: "링크 펼침", text: link.name })}
      onCloseLink={(link) => misclick(`${link.name} 지금 닫기`)}
      onShareLink={(link) => misclick(`${link.name} 링크 공유하기`)}
      onSelectClosedLink={(link) => misclick(`${link.name} 더보기`)}
      onCreateLink={() => misclick("새 링크 만들기")}
    />
  );
}
