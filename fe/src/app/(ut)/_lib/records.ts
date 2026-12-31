import { getParticipant } from "./participant.ts";

export type UtRecord = {
  at: string;
  participant: string;
  task: string;
  field: string;
  text: string;
};

const KEY = "ut.records";
const COLUMNS = ["at", "participant", "task", "field", "text"] as const;

export const readRecords = (): UtRecord[] => JSON.parse(localStorage.getItem(KEY) ?? "[]");

/**
 * 참가자가 입력한 글을 휴대폰에 남기고, 주소가 설정돼 있으면 시트로도 보낸다.
 * shortcut: 전송 실패를 다시 보내지 않는다, 시트에 빠진 기록은 /test의 CSV로 채운다
 */
export function saveRecord(record: Pick<UtRecord, "task" | "field" | "text">) {
  const saved = {
    at: new Date().toISOString(),
    participant: getParticipant() ?? "번호 없음",
    ...record,
  };
  localStorage.setItem(KEY, JSON.stringify([...readRecords(), saved]));

  const sheetUrl = process.env.NEXT_PUBLIC_UT_SHEET_URL;
  if (!sheetUrl) return;
  // Apps Script는 우리 API가 아니라 fetcher를 거치지 않는다. 응답을 읽지 않아 no-cors로 충분하다
  void fetch(sheetUrl, {
    method: "POST",
    mode: "no-cors",
    keepalive: true,
    body: JSON.stringify(saved),
  }).catch(() => {});
}

export function toCsv(records: UtRecord[]) {
  const cell = (value: string) => `"${value.replaceAll('"', '""')}"`;
  return [
    COLUMNS.join(","),
    ...records.map((record) => COLUMNS.map((column) => cell(record[column])).join(",")),
  ].join("\r\n");
}
