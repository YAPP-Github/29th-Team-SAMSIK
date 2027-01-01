import { getParticipant } from "./participant.ts";

export type UtRecord = {
  at: string;
  participant: string;
  task: string;
  field: string;
  text: string;
};

type Entry = Pick<UtRecord, "task" | "field" | "text">;

const KEY = "ut.records";
const COLUMNS = ["at", "participant", "task", "field", "text"] as const;

export const readRecords = (): UtRecord[] => JSON.parse(localStorage.getItem(KEY) ?? "[]");

const drafts = new Map<string, Entry>();
const draftKey = ({ task, field }: Entry) => `${task}/${field}`;

/** 쓰는 중인 글을 들고 있는다. 저장하지 않고 태스크를 떠나면 saveDrafts가 남긴다 */
export const keepDraft = (entry: Entry) => void drafts.set(draftKey(entry), entry);

/** 저장 버튼을 누르지 않은 글을 따로 표시해 남긴다 */
export function saveDrafts() {
  const unsaved = [...drafts.values()].filter(({ text }) => text.trim());
  drafts.clear();
  for (const entry of unsaved) saveRecord({ ...entry, field: `${entry.field} (쓰다 멈춤)` });
}

/**
 * 참가자가 입력한 글을 휴대폰에 남기고, 주소가 설정돼 있으면 시트로도 보낸다.
 * shortcut: 전송 실패를 다시 보내지 않는다, 시트에 빠진 기록은 /test의 CSV로 채운다
 */
export function saveRecord(record: Entry) {
  drafts.delete(draftKey(record));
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

/** 태스크를 끝냈다는 기록. 끝낸 뒤 버튼을 또 눌러도 참가자마다 한 번만 남긴다 */
export function saveDone(task: string) {
  const participant = getParticipant() ?? "번호 없음";
  const isSaved = readRecords().some(
    (record) =>
      record.participant === participant && record.task === task && record.field === "완료",
  );
  if (!isSaved) saveRecord({ task, field: "완료", text: "예" });
}

export function toCsv(records: UtRecord[]) {
  // 엑셀은 "- 블로그부터"처럼 시작하는 글을 수식으로 읽어서, 앞에 '를 붙여 글로 읽게 한다
  const asText = (value: string) => (/^[=+\-@]/.test(value) ? `'${value}` : value);
  const cell = (value: string) => `"${asText(value).replaceAll('"', '""')}"`;
  return [
    COLUMNS.join(","),
    ...records.map((record) => COLUMNS.map((column) => cell(record[column])).join(",")),
  ].join("\r\n");
}
