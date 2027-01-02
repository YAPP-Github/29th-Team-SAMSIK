export const LINK_NAME = "상시 링크";

/** UT용으로 기획이 정한 질문 */
export const QUESTIONS = [
  {
    id: "career-change",
    linkName: "YAPP PM 멘토 특강",
    asker: "든든한 너겟",
    askedAt: "3시간 전",
    isNew: true,
    title: "마케터에서 PM, 뭐부터 하셨어요?",
    body: "마케팅 2년 차인데 PM으로 옮기고 싶어요. 회사 안에서 먼저 기회를 찾으셨나요, 바로 이직을 준비하셨나요? 포트폴리오에 마케팅 경험은 어떻게 녹이셨는지도 궁금해요.",
    situation: "마케팅하다 PM 되셨단 얘기가 기억났는데, 고민하다 너겟으로 연락드리게 되었습니다..!",
  },
  {
    id: "final-interview",
    linkName: "내 프로필",
    asker: "든든한 너겟",
    askedAt: "12시간 전",
    isNew: false,
    title: "최종 면접 준비법",
    body: "1차는 붙는데 최종 면접에서 계속 떨어져요. 혹시 지금 용가리컴퍼니에 다니고 계신 것으로 아는데, 최종을 준비할 때 1차와 다르게 하신 게 있다면 알려주실 수 있을까요..?",
    situation: "다음 주에 용가리님께서 다니는 회사에 면접이 잡혔는데 꼭 붙고 싶어요.",
  },
  {
    id: "first-company",
    linkName: "용가리대학교 컴공인의밤",
    asker: "든든한 너겟",
    askedAt: "5일 전",
    isNew: false,
    title: "첫 회사 고를 때 뭘 먼저 보셨어요?",
    body: "작은 회사의 원하는 직무와 큰 회사의 조금 다른 직무 사이에서 고민 중이에요. 첫 회사를 고를 때 뭘 제일 중요하게 보셨나요? 지금 다시 골라도 같은 선택을 하실지 궁금해요.",
    situation:
      "저번주 동아리 멘토링 때 작은 회사에서 시작하신 얘기 듣고 여쭤보고 싶었는데, 줄이 길어서 그냥 나왔어요ㅜㅜ",
  },
];

export type UtQuestion = (typeof QUESTIONS)[number];
