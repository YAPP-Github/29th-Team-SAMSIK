import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { Icon } from "@/components/Icon";
import { Screen } from "@/components/Screen";
import { TopNavigation } from "@/components/TopNavigation";

type AnswerSentScreenProps = { onBack: () => void; onGoHome: () => void };

export function AnswerSentScreen({ onBack, onGoHome }: AnswerSentScreenProps) {
  return (
    <Screen
      top={<TopNavigation onBack={onBack} />}
      bottom={
        <BottomCta>
          <Button variant="outline" full onClick={onGoHome}>
            홈으로
          </Button>
        </BottomCta>
      }
    >
      <div className="flex flex-1 flex-col items-center justify-center gap-3 px-5 pb-20 text-center">
        <span className="flex size-13 items-center justify-center rounded-full bg-gray-200">
          <Icon name="check" />
        </span>
        <h1 className="text-heading-1 font-semibold text-gray-900">답변을 보냈어요</h1>
        <p className="text-body-2 font-medium text-gray-800">질문한 분에게 알림을 보냈어요.</p>
      </div>
    </Screen>
  );
}
