import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { Icon } from "@/components/Icon";
import { Screen } from "@/components/Screen";

export function AskSentScreen({ onViewSent }: { onViewSent: () => void }) {
  return (
    <Screen
      bottom={
        <BottomCta>
          <Button variant="outline" full onClick={onViewSent}>
            보낸 질문 보기
          </Button>
        </BottomCta>
      }
    >
      <div className="mt-14 flex flex-1 flex-col items-center justify-center gap-3 px-12 pb-20 text-center">
        <span className="flex size-13 items-center justify-center rounded-full bg-gray-200">
          <Icon name="check" />
        </span>
        <h1 className="text-heading-1 font-semibold text-gray-900">질문을 보냈어요</h1>
        <p className="text-body-2 font-medium text-gray-800">답변이 오면 카톡으로 알려드릴게요.</p>
      </div>
    </Screen>
  );
}
