export const LINK_NAME = "상시 링크";

/** Figma 시안의 질문. 본문은 첫 질문에만 있다 */
export const QUESTIONS = [
  {
    id: "portfolio",
    asker: "든든한 너겟",
    askedAt: "1시간 전",
    isNew: true,
    title: "첫 포트폴리오, 뭐부터 만들었어요?",
    body: "경영학과 4학년이고 마케팅 직무로 지원하려고 해요. 관련 경험이 동아리 홍보부 하나뿐이라 포트폴리오를 어떻게 시작해야 할지 막막해요. 블로그, 공모전, 인턴 중에 실제로 도움이 된 걸 듣고 싶어요",
    situation: "주변에 마케팅으로 간 선배가 없어요. 졸업까지 한 학기 남았어요",
  },
  {
    id: "choice",
    asker: "든든한 너겟",
    askedAt: "12시간 전",
    isNew: false,
    title: "올해 제일 잘한 선택이 궁금해요",
  },
  {
    id: "dayoff",
    asker: "든든한 너겟",
    askedAt: "3일 전",
    isNew: false,
    title: "쉬는 날에는 주로 뭐 하면서 보내세요?",
  },
];

export type UtQuestion = (typeof QUESTIONS)[number];
