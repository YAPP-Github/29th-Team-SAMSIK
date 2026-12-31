import { BottomCta } from "@/components/BottomCta";
import { Button } from "@/components/Button";
import { TextField } from "@/components/TextField";
import { TopNavigation } from "@/components/TopNavigation";

type ProfileIntroScreenProps = {
  intro: string;
  onIntroChange: (intro: string) => void;
  affiliation: string;
  onAffiliationChange: (affiliation: string) => void;
  onBack: () => void;
  onNext: () => void;
};

export function ProfileIntroScreen({
  intro,
  onIntroChange,
  affiliation,
  onAffiliationChange,
  onBack,
  onNext,
}: ProfileIntroScreenProps) {
  return (
    <main className="mx-auto flex w-full max-w-sm flex-1 flex-col">
      <TopNavigation onBack={onBack} trailing="2/2" />
      <div className="flex flex-col gap-1.5 px-5 pt-4.5">
        <h1 className="text-heading-1 font-semibold">어디에서, 무엇을 하나요?</h1>
        <p className="text-body-1 font-normal text-gray-700">
          선택사항으로 비워 둬도 질문을 받을 수 있어요
        </p>
      </div>
      <div className="flex flex-col gap-6 px-5 pt-10.5 pb-6">
        <TextField
          label="한 줄 소개"
          value={intro}
          onChange={onIntroChange}
          placeholder="예: 비전공으로 마케터가 됐어요."
          multiline
        />
        <TextField
          label="현 소속"
          value={affiliation}
          onChange={onAffiliationChange}
          placeholder="커머스 회사 콘텐츠 마케터"
          helper="학교, 회사, 업계, 직무 등을 자유롭게 적어주세요 (최대 20자)"
          maxLength={20}
        />
      </div>
      <BottomCta>
        <Button full onClick={onNext}>
          다음
        </Button>
      </BottomCta>
    </main>
  );
}
