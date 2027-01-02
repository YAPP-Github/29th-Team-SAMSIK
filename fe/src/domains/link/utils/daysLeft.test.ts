import assert from "node:assert/strict";
import { test } from "node:test";
import { formatDaysLeft } from "./daysLeft.ts";

test("마감하는 날은 D-Day로 보인다", () => {
  assert.equal(formatDaysLeft(0), "D-Day");
});

test("마감 전에는 남은 날 수가 보인다", () => {
  assert.equal(formatDaysLeft(1), "D-1");
});
