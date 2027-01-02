import assert from "node:assert/strict";
import { test, type TestContext } from "node:test";
import { setImmediate } from "node:timers/promises";
import { parseParticipant } from "./participant.ts";
import {
  keepDraft,
  readRecords,
  resendUnsent,
  saveDone,
  saveDrafts,
  saveRecord,
  toCsv,
} from "./records.ts";

function usePhone(t: TestContext) {
  const store = new Map([["ut.participant", "A01"]]);
  Object.defineProperty(globalThis, "localStorage", {
    configurable: true,
    value: {
      getItem: (key: string) => store.get(key) ?? null,
      setItem: (key: string, value: string) => store.set(key, value),
    },
  });
  // 앞 테스트에서 쓰다 만 글이 다음 테스트로 넘어가지 않게 비운다
  t.after(saveDrafts);
}

test("쉼표, 따옴표, 줄바꿈이 든 답변도 CSV 한 칸에 담긴다", () => {
  const record = {
    at: "2027-01-01T00:00:00.000Z",
    participant: "A01",
    task: "test2",
    field: "답변",
    text: '저도, "블로그"부터\n시작했어요',
  };
  assert.equal(
    toCsv([record]),
    'at,participant,task,field,text\r\n"2027-01-01T00:00:00.000Z","A01","test2","답변","저도, ""블로그""부터\n시작했어요"',
  );
});

for (const text of ["- 블로그부터", "=1+1", "+1", "@너겟"]) {
  test(`엑셀이 수식으로 읽을 답변은 글로 남는다: ${text}`, () => {
    const csv = toCsv([{ at: "", participant: "A01", task: "test2", field: "답변", text }]);
    assert.ok(csv.endsWith(`"'${text}"`));
  });
}

test("시트에 보내지 못해도 입력한 글은 휴대폰에 남는다", (t) => {
  usePhone(t);
  t.mock.method(globalThis, "fetch", () => Promise.reject(new Error("offline")));
  process.env.NEXT_PUBLIC_UT_SHEET_URL = "https://sheet.invalid";
  t.after(() => delete process.env.NEXT_PUBLIC_UT_SHEET_URL);

  saveRecord({ task: "test2", field: "답변", text: "첫 답변" });
  saveRecord({ task: "test2", field: "답변", text: "둘째 답변" });

  assert.deepEqual(
    readRecords().map(({ participant, text }) => [participant, text]),
    [
      ["A01", "첫 답변"],
      ["A01", "둘째 답변"],
    ],
  );
});

test("시트에 보내지 못한 기록만 다시 보낸다", async (t) => {
  usePhone(t);
  process.env.NEXT_PUBLIC_UT_SHEET_URL = "https://sheet.invalid";
  t.after(() => delete process.env.NEXT_PUBLIC_UT_SHEET_URL);
  let online = true;
  const arrived: string[] = [];
  t.mock.method(globalThis, "fetch", async (_url: string, { body }: { body: string }) => {
    if (!online) throw new Error("offline");
    arrived.push(JSON.parse(body).text);
  });

  saveRecord({ task: "test2", field: "답변", text: "도착한 답변" });
  online = false;
  saveRecord({ task: "test2", field: "답변", text: "끊긴 답변" });
  await setImmediate();
  online = true;
  resendUnsent();
  await setImmediate();
  resendUnsent();

  assert.deepEqual(arrived, ["도착한 답변", "끊긴 답변"]);
});

test("보내지 않고 떠나도 쓰던 글이 남는다", (t) => {
  usePhone(t);
  keepDraft({ task: "test2", field: "답변", text: "저도 블로그" });
  keepDraft({ task: "test2", field: "답변", text: "저도 블로그부터" });
  saveDrafts();
  assert.deepEqual(
    readRecords().map(({ field, text }) => [field, text]),
    [["답변 (쓰다 멈춤)", "저도 블로그부터"]],
  );
});

test("이미 보낸 글은 쓰던 글로 다시 남지 않는다", (t) => {
  usePhone(t);
  keepDraft({ task: "test2", field: "답변", text: "저도 블로그부터" });
  saveRecord({ task: "test2", field: "답변", text: "저도 블로그부터" });
  saveDrafts();
  assert.deepEqual(
    readRecords().map(({ field }) => field),
    ["답변"],
  );
});

test("썼다가 모두 지운 글은 남지 않는다", (t) => {
  usePhone(t);
  keepDraft({ task: "test2", field: "답변", text: "저도" });
  keepDraft({ task: "test2", field: "답변", text: "" });
  saveDrafts();
  assert.deepEqual(readRecords(), []);
});

test("참가자 번호는 소문자와 공백을 섞어 써도 같은 번호가 된다", () => {
  assert.equal(parseParticipant(" a01 "), "A01");
});

for (const value of ["", "A1", "01", "A001", "김용가리"]) {
  test(`형식이 다른 참가자 번호는 받지 않는다: ${JSON.stringify(value)}`, () => {
    assert.equal(parseParticipant(value), null);
  });
}

test("끝낸 태스크는 여러 번 눌러도 완료가 한 번만 남는다", (t) => {
  usePhone(t);
  saveDone("test3");
  saveDone("test3");
  saveDone("test5");
  assert.deepEqual(
    readRecords().map(({ task, field, text }) => [task, field, text]),
    [
      ["test3", "완료", "예"],
      ["test5", "완료", "예"],
    ],
  );
});

test("같은 휴대폰을 이어 쓴 다음 참가자의 완료도 남는다", (t) => {
  usePhone(t);
  saveDone("test3");
  localStorage.setItem("ut.participant", "B01");
  saveDone("test3");
  assert.deepEqual(
    readRecords().map(({ participant }) => participant),
    ["A01", "B01"],
  );
});
