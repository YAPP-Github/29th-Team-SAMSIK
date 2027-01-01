/**
 * UT 입력 기록을 이 시트에 쌓는 코드. 시트의 확장 프로그램 → Apps Script에 통째로 붙여넣는다.
 * 주소를 누구나 볼 수 있으므로 시트 내용을 돌려주는 기능(doGet 등)은 넣지 않는다.
 */
const DRAFT = " (쓰다 멈춤)";
const NO_PARTICIPANT = "번호 없음";

function doPost(e) {
  const record = JSON.parse(e.postData.contents);
  if (!isValid(record)) return;
  const { participant, task, field, text } = record;
  // 한국 시간. 같은 초에 온 기록도 순서를 알 수 있게 밀리초까지 남긴다
  const at = new Date(Date.parse(record.at) + 9 * 60 * 60 * 1000)
    .toISOString()
    .replace("T", " ")
    .replace("Z", "");

  const lock = LockService.getScriptLock();
  lock.waitLock(30000);

  const log = openTab("기록", ["시각", "참가자", "태스크", "항목", "내용"]);
  const row = [at, participant, task, field, text];
  const rows = log.getDataRange().getDisplayValues();
  // 휴대폰이 도착 여부를 몰라 같은 기록을 다시 보낼 수 있다
  const isResent = rows.some((saved) => row.slice(0, 4).every((value, i) => saved[i] === value));
  if (!isResent) {
    log.appendRow(row.map(asText));
    // 번호가 없으면 여러 사람이 한 줄에 섞이므로 최종값에는 넣지 않는다
    if (participant !== NO_PARTICIPANT) updateFinal([...rows, row], row);
  }

  // 잠금을 풀기 전에 써야 다음 요청이 방금 쓴 줄을 읽는다
  SpreadsheetApp.flush();
  lock.releaseLock();
}

function isValid(record) {
  if (!record) return false;
  const { at, participant, task, field, text } = record;
  return (
    [at, participant, task, field, text].every((value) => typeof value === "string") &&
    /^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d\.\d{3}Z$/.test(at) &&
    !Number.isNaN(Date.parse(at)) &&
    (/^[A-Z]\d{2}$/.test(participant) || participant === NO_PARTICIPANT) &&
    /^test[1-6]$/.test(task) &&
    field.length > 0 &&
    field.length <= 100 &&
    text.length <= 5000
  );
}

/** 방금 받은 기록의 참가자 줄, 항목 열 한 칸만 고친다 */
function updateFinal(rows, [, participant, task, recordField]) {
  const field = recordField.replace(DRAFT, "");
  const column = `${task} ${field}`;
  const final = openTab("최종값", ["참가자"]);
  const cells = final.getDataRange().getDisplayValues();

  let columnIndex = cells[0].indexOf(column);
  if (columnIndex < 0) {
    columnIndex = final.getLastColumn();
    final.insertColumnAfter(columnIndex);
    final.getRange(1, columnIndex + 1).setValue(asText(column));
  }
  let rowIndex = cells.findIndex((cell) => cell[0] === participant);
  if (rowIndex < 0) {
    rowIndex = final.getLastRow();
    final.appendRow([participant]);
  }
  final
    .getRange(rowIndex + 1, columnIndex + 1)
    .setValue(finalValue(rows, participant, task, field));
}

function finalValue(rows, participant, task, field) {
  const textsOf = (name) =>
    rows
      .filter((row) => row[1] === participant && row[2] === task && row[3] === name)
      .sort((a, b) => (a[0] < b[0] ? -1 : 1))
      .map((row) => row[4]);

  const sent = textsOf(field);
  if (field === "미스클릭") return sent.length;
  if (sent.length > 0) return asText(sent.at(-1) || "(비워 둠)");
  return asText(`${textsOf(field + DRAFT).at(-1)}${DRAFT}`);
}

function openTab(name, header) {
  const spreadsheet = SpreadsheetApp.getActiveSpreadsheet();
  const tab = spreadsheet.getSheetByName(name) || spreadsheet.insertSheet(name);
  if (tab.getLastRow() === 0) tab.appendRow(header);
  return tab;
}

/** 앞에 '를 붙이면 시트가 수식, 날짜, 숫자로 바꾸지 않는다. '는 칸에 보이지 않는다 */
function asText(value) {
  return value && `'${value}`;
}
