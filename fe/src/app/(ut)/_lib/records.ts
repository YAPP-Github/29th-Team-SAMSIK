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
const UNSENT_KEY = "ut.unsent";
const COLUMNS = ["at", "participant", "task", "field", "text"] as const;

const read = (key: string): UtRecord[] => JSON.parse(localStorage.getItem(key) ?? "[]");
const append = (key: string, record: UtRecord) =>
  localStorage.setItem(key, JSON.stringify([...read(key), record]));

export const readRecords = () => read(KEY);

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

/** 참가자가 입력한 글을 휴대폰에 남기고, 주소가 설정돼 있으면 시트로도 보낸다 */
export function saveRecord(record: Entry) {
  drafts.delete(draftKey(record));
  const saved = {
    at: new Date().toISOString(),
    participant: getParticipant() ?? "번호 없음",
    ...record,
  };
  append(KEY, saved);

  if (!process.env.NEXT_PUBLIC_UT_SHEET_URL) return;
  append(UNSENT_KEY, saved);
  send(saved);
}

/**
 * Apps Script는 우리 API가 아니라 fetcher를 거치지 않는다. 헤더를 넣으면 preflight가 생겨 막힌다.
 * shortcut: no-cors라 시트 쪽 오류는 알 수 없다, 시트에 빠진 기록은 /test의 CSV로 채운다
 */
function send(record: UtRecord) {
  const body = JSON.stringify(record);
  fetch(process.env.NEXT_PUBLIC_UT_SHEET_URL!, {
    method: "POST",
    mode: "no-cors",
    keepalive: true,
    body,
  }).then(
    () => {
      const unsent = read(UNSENT_KEY).filter((other) => JSON.stringify(other) !== body);
      localStorage.setItem(UNSENT_KEY, JSON.stringify(unsent));
    },
    () => {},
  );
}

/** 도착을 확인하지 못한 기록을 다시 보낸다. 이미 도착한 기록은 시트가 거른다 */
export function resendUnsent() {
  if (process.env.NEXT_PUBLIC_UT_SHEET_URL) read(UNSENT_KEY).forEach(send);
}

// 태스크를 옮길 때마다 페이지를 새로 여므로, 그때 한 번이면 충분하다
if (typeof window !== "undefined") resendUnsent();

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
