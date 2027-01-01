const DAYS_LEFT = 7;
const closingDay = new Date(Date.now() + DAYS_LEFT * 24 * 60 * 60 * 1000).toLocaleDateString(
  "ko-KR",
  { month: "long", day: "numeric" },
);

/** UT용으로 기획이 정한 링크. 질문(_lib/questions.ts)에 나오는 이름과 같다 */
export const OPEN_LINKS = [
  {
    id: "yapp-pm",
    name: "YAPP PM 멘토 특강",
    daysLeft: DAYS_LEFT,
    closesAt: `${closingDay} 23:59`,
    questionCount: 5,
  },
];
export const CLOSED_LINKS = [
  { id: "computer-night", name: "용가리대학교 컴공인의밤", questionCount: 8 },
];
