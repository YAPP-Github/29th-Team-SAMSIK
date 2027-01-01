import { BottomSheet } from "@/components/BottomSheet";
import { Button } from "@/components/Button";
import { Checkbox } from "@/components/Checkbox";

type AskSheetProps = {
  open: boolean;
  onDismiss: () => void;
  isPublicAllowed: boolean;
  onPublicAllowedChange: (isPublicAllowed: boolean) => void;
  onSend: () => void;
};

/** 질문을 보내기 전에 공개 여부를 정한다 */
export function AskSheet({
  open,
  onDismiss,
  isPublicAllowed,
  onPublicAllowedChange,
  onSend,
}: AskSheetProps) {
  return (
    <BottomSheet
      open={open}
      onDismiss={onDismiss}
      title="질문을 보낼게요"
      description="보낸 뒤에는 고칠 수 없으니 유의해 주세요."
    >
      <label className="flex items-center gap-3 rounded-r5 bg-gray-100 p-4">
        <Checkbox checked={isPublicAllowed} onChange={onPublicAllowedChange} />
        <span className="flex flex-col gap-0.5">
          <span className="text-body-2 font-semibold text-gray-900">질문 공개 허용하기</span>
          <span className="text-body-3 font-medium text-gray-700">
            체크하면 질문과 답변이 외부에 공개될 수 있어요.
          </span>
        </span>
      </label>
      {/* 돌아가기의 누르는 영역이 시안의 글자 영역보다 위아래로 6px씩 커서 그만큼 당긴다 */}
      <div className="-mb-1.5 flex flex-col items-center gap-2.5 pt-5">
        <Button full onClick={onSend}>
          보내기
        </Button>
        <Button variant="text" size="M" onClick={onDismiss}>
          돌아가기
        </Button>
      </div>
    </BottomSheet>
  );
}
