import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";

const code = readFileSync(new URL("./Code.gs", import.meta.url), "utf8");

/** 시트처럼 앞의 '는 숨기고, '가 없는 수식·숫자·날짜 모양의 글은 바꿔 버린다 */
const show = (value: string | number) => {
  if (typeof value === "number") return String(value);
  if (value.startsWith("'")) return value.slice(1);
  return /^([=+\-@]|[\d/]+$)/.test(value) ? "#바뀜" : value;
};

function useSheet(existing: Record<string, string[][]> = {}) {
  const tabs = new Map(Object.entries(existing));
  let locked = false;
  const whileLocked = <T>(value: T) => {
    assert.ok(locked, "잠그지 않고 시트를 쓰면 동시에 온 기록이 섞인다");
    return value;
  };
  const openTab = (name: string) => {
    const cells = tabs.get(name);
    if (!cells) return null;
    const lastColumn = () => Math.max(0, ...cells.map((row) => row.length));
    let maxColumns = Math.max(1, lastColumn());
    return {
      getLastRow: () => whileLocked(cells.length),
      getLastColumn: () => whileLocked(lastColumn()),
      getDataRange: () => ({
        getDisplayValues: () =>
          whileLocked(
            cells.map((row) => Array.from({ length: lastColumn() }, (_, i) => row[i] ?? "")),
          ),
      }),
      appendRow: (row: string[]) => void whileLocked(cells).push(row.map(show)),
      insertColumnAfter: () => void maxColumns++,
      getRange: (row: number, column: number) => {
        assert.ok(column <= maxColumns, "시트 밖의 칸에는 쓸 수 없다");
        return {
          setValue: (value: string | number) => {
            whileLocked(cells)[row - 1][column - 1] = show(value);
          },
        };
      },
    };
  };
  const spreadsheet = {
    getSheetByName: openTab,
    insertSheet: (name: string) => {
      tabs.set(name, []);
      return openTab(name);
    },
  };
  const doPost = new Function("SpreadsheetApp", "LockService", `${code}\nreturn doPost;`)(
    { getActiveSpreadsheet: () => spreadsheet, flush: () => {} },
    {
      getScriptLock: () => ({
        waitLock: () => void (locked = true),
        releaseLock: () => void (locked = false),
      }),
    },
  );
  return {
    tabs,
    postRaw: (contents: string) => doPost({ postData: { contents } }),
    post: (record: object) =>
      doPost({ postData: { contents: JSON.stringify({ ...RECORD, ...record }) } }),
    log: () => tabs.get("기록"),
    final: () => tabs.get("최종값"),
  };
}

const RECORD = {
  at: "2027-01-01T05:00:00.000Z",
  participant: "A01",
  task: "test2",
  field: "답변",
  text: "저도 블로그부터",
};
const LATER = "2027-01-01T05:01:00.000Z";

test("받은 기록이 한국 시간으로 한 줄씩 쌓인다", () => {
  const sheet = useSheet();
  sheet.post({ at: "2027-01-01T15:30:00.123Z" });
  sheet.post({ at: "2027-01-01T15:31:00.000Z", participant: "B01", text: "" });
  assert.deepEqual(sheet.log(), [
    ["시각", "참가자", "태스크", "항목", "내용"],
    ["2027-01-02 00:30:00.123", "A01", "test2", "답변", "저도 블로그부터"],
    ["2027-01-02 00:31:00.000", "B01", "test2", "답변", ""],
  ]);
});

test("최종값은 참가자마다 한 줄, 태스크와 항목마다 한 열이다", () => {
  const sheet = useSheet();
  sheet.post({ task: "test1", field: "닉네임", text: "용가리" });
  sheet.post({ participant: "B01" });
  sheet.post({});
  assert.deepEqual(sheet.final(), [
    ["참가자", "test1 닉네임", "test2 답변"],
    ["A01", "용가리", "저도 블로그부터"],
    ["B01", , "저도 블로그부터"],
  ]);
});

test("늦게 도착한 옛 글은 마지막 글을 덮지 않는다", () => {
  const sheet = useSheet();
  sheet.post({ at: LATER, text: "둘째 답변" });
  sheet.post({ text: "첫 답변" });
  assert.equal(sheet.final()?.[1][1], "둘째 답변");
});

test("보낸 글은 나중에 쓰다 멈춘 글보다 우선한다", () => {
  const sheet = useSheet();
  sheet.post({ text: "보낸 답변" });
  sheet.post({ at: LATER, field: "답변 (쓰다 멈춤)", text: "고치던 답변" });
  assert.deepEqual(sheet.final(), [
    ["참가자", "test2 답변"],
    ["A01", "보낸 답변"],
  ]);
});

test("보낸 글이 없으면 쓰다 멈춘 글이 표시와 함께 보인다", () => {
  const sheet = useSheet();
  sheet.post({ field: "답변 (쓰다 멈춤)", text: "저도" });
  assert.deepEqual(sheet.final(), [
    ["참가자", "test2 답변"],
    ["A01", "저도 (쓰다 멈춤)"],
  ]);
});

test("비워서 보낸 항목은 아직 하지 않은 항목과 구별된다", () => {
  const sheet = useSheet();
  sheet.post({ text: "" });
  assert.equal(sheet.final()?.[1][1], "(비워 둠)");
});

test("미스클릭은 최종값에서 횟수로 보인다", () => {
  const sheet = useSheet();
  sheet.post({ field: "미스클릭", text: "알림" });
  sheet.post({ at: LATER, field: "미스클릭", text: "링크 관리" });
  assert.equal(sheet.final()?.[1][1], "2");
});

test("다시 보낸 기록은 한 번만 쌓인다", () => {
  const sheet = useSheet();
  sheet.post({ field: "미스클릭", text: "알림" });
  sheet.post({ field: "미스클릭", text: "알림" });
  assert.equal(sheet.log()?.length, 2);
  assert.equal(sheet.final()?.[1][1], "1");
});

for (const text of ["=1+1", "+1", "- 블로그부터", "@너겟", "1/2", "010", "'따옴표"]) {
  test(`참가자의 글은 쓴 그대로 보인다: ${text}`, () => {
    const sheet = useSheet();
    sheet.post({ text });
    assert.equal(sheet.log()?.[1][4], text);
    assert.equal(sheet.final()?.[1][1], text);
  });
}

test("수식처럼 생긴 항목 이름도 글자로 남는다", () => {
  const sheet = useSheet();
  sheet.post({ field: "=1+1" });
  assert.equal(sheet.log()?.[1][3], "=1+1");
});

test("번호 없이 시작한 기록은 최종값에 섞이지 않는다", () => {
  const sheet = useSheet();
  sheet.post({ participant: "번호 없음" });
  assert.equal(sheet.log()?.[1][1], "번호 없음");
  assert.equal(sheet.final(), undefined);
});

test("이미 있는 탭의 내용은 지워지지 않는다", () => {
  const memo = [["회의 메모"]];
  const sheet = useSheet({
    시트1: memo,
    최종값: [
      ["참가자", "진행자 메모", "test2 답변"],
      ["A01", "말이 빠름", "예전 답변"],
    ],
  });
  sheet.post({});
  sheet.post({ task: "test1", field: "닉네임", text: "용가리" });
  assert.deepEqual(sheet.tabs.get("시트1"), [["회의 메모"]]);
  assert.deepEqual(sheet.final(), [
    ["참가자", "진행자 메모", "test2 답변", "test1 닉네임"],
    ["A01", "말이 빠름", "저도 블로그부터", "용가리"],
  ]);
});

const INVALID = {
  "참가자 번호 형식이 다름": { participant: "김용가리" },
  "없는 태스크": { task: "test9" },
  "빈 항목": { field: "" },
  "너무 긴 항목": { field: "가".repeat(101) },
  "너무 긴 글": { text: "가".repeat(5001) },
  "글이 아닌 값": { text: ["글"] },
  "시각 형식이 다름": { at: "어제" },
};
for (const [name, record] of Object.entries(INVALID)) {
  test(`정해진 형태가 아닌 요청은 시트에 쓰이지 않는다: ${name}`, () => {
    const sheet = useSheet();
    sheet.post(record);
    assert.equal(sheet.tabs.size, 0);
  });
}

for (const contents of ["안녕", "null", "[]", "{}"]) {
  test(`정해진 형태가 아닌 요청은 시트에 쓰이지 않는다: ${contents}`, () => {
    const sheet = useSheet();
    try {
      sheet.postRaw(contents);
    } catch {
      // JSON이 아니면 오류로 끝나도 된다. 시트에 쓰이지 않는 것만 지킨다
    }
    assert.equal(sheet.tabs.size, 0);
  });
}
