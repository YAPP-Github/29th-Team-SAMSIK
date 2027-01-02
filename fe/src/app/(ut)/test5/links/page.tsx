"use client";

import { useRouter } from "next/navigation";
import { useEffect, useEffectEvent } from "react";
import { LinkManageScreen } from "@/domains/link/LinkManageScreen";
import { useUtToast } from "../../_lib/useUtToast";
import { CLOSED_LINKS, OPEN_LINKS } from "../../test4/links";

export default function Test5LinksPage() {
  const router = useRouter();
  const { endOfTask } = useUtToast();
  const onArrive = useEffectEvent(endOfTask);
  useEffect(() => onArrive(), []);

  return (
    <LinkManageScreen
      openLinks={OPEN_LINKS}
      closedLinks={CLOSED_LINKS}
      onBack={() => router.push("/test5")}
      onOpenProfileMenu={endOfTask}
      onShareProfile={endOfTask}
      onCloseLink={endOfTask}
      onShareLink={endOfTask}
      onSelectClosedLink={endOfTask}
      onCreateLink={endOfTask}
    />
  );
}
