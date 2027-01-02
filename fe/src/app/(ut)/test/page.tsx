"use client";

import { useState, useSyncExternalStore, type FormEvent } from "react";
import { Button } from "@/components/Button";
import { Screen } from "@/components/Screen";
import { parseParticipant, startParticipant } from "../_lib/participant";
import { readRecords, toCsv } from "../_lib/records";

const noSubscribe = () => () => {};

/** 진행자가 참가자 번호를 넣고 휴대폰을 건네는 화면 */
export default function UtStartPage() {
  const [error, setError] = useState<string | null>(null);
  // JS가 뜨기 전에 누르면 브라우저가 폼을 직접 제출해 참가자 번호가 주소에 남는다
  const ready = useSyncExternalStore(
    noSubscribe,
    () => true,
    () => false,
  );

  function start(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const id = parseParticipant(String(new FormData(e.currentTarget).get("participant")));
    if (!id) {
      setError("A01처럼 알파벳 하나와 숫자 두 자리로 입력해 주세요");
      return;
    }
    startParticipant(id);
  }

  return (
    <Screen>
      <div className="flex flex-1 flex-col gap-4 px-5 pt-20 pb-8">
        <h1 className="text-heading-1 font-semibold">UT 시작</h1>
        <form onSubmit={start} className="flex flex-col gap-3">
          <label htmlFor="participant" className="text-body-3 font-normal text-gray-700">
            참가자 번호
          </label>
          <input
            id="participant"
            name="participant"
            autoComplete="off"
            autoCapitalize="characters"
            enterKeyHint="go"
            placeholder="A01"
            aria-invalid={error !== null}
            aria-describedby="participant-error"
            className="rounded-r4 bg-gray-200 px-4 py-3 text-body-1 font-normal"
          />
          <p id="participant-error" role="alert" className="text-caption-1 font-normal text-danger">
            {error}
          </p>
          <Button type="submit" full disabled={!ready}>
            시작
          </Button>
        </form>
        <div className="mt-auto flex justify-center">
          <Button variant="text" size="M" onClick={downloadCsv}>
            이 휴대폰의 입력 기록 내려받기
          </Button>
        </div>
      </div>
    </Screen>
  );
}

function downloadCsv() {
  // 맨 앞의 BOM이 있어야 엑셀에서 한글이 깨지지 않는다
  const url = URL.createObjectURL(new Blob(["\uFEFF", toCsv(readRecords())], { type: "text/csv" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = "ut-records.csv";
  // 아이폰은 click이 끝난 뒤에 파일을 읽을 수 있어서 주소를 바로 해제하지 않는다
  link.click();
}
