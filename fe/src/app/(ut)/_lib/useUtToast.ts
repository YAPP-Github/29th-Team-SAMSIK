import { usePathname } from "next/navigation";
import { useToast } from "@/components/Toast";
import { saveDone, saveRecord } from "./records";

/** UT에서 쓰는 안내 문구와 미스클릭 기록 */
export function useUtToast() {
  const task = usePathname().split("/")[1];
  const showToast = useToast();

  return {
    /** 이 태스크에서 쓰지 않는 버튼을 눌렀을 때. 다음 태스크의 힌트가 되지 않게 문구는 모두 같다 */
    misclick: (button: string) => {
      saveRecord({ task, field: "미스클릭", text: button });
      showToast("지금은 사용할 수 없어요");
    },
    /** 태스크의 마지막 버튼을 눌렀을 때 */
    endOfTask: () => {
      saveDone(task);
      showToast("여기까지예요. 진행자에게 알려주세요");
    },
  };
}
