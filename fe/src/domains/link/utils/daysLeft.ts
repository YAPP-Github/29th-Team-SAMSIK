/** 마감까지 남은 날. 마감하는 날은 D-0이 아니라 D-Day다 */
export const formatDaysLeft = (daysLeft: number) => (daysLeft === 0 ? "D-Day" : `D-${daysLeft}`);
