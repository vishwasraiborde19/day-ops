import assert from "node:assert/strict";
import { test } from "node:test";
import { axisTicks, barGeometry, daysBetween, parseDate, positionPct, windowFor } from "../js/timeline.js";

const today = "2026-06-15";

test("parses dates as local midnight so days do not shift", () => {
  const date = parseDate("2026-06-15");
  assert.deepEqual([date.getFullYear(), date.getMonth(), date.getDate()], [2026, 5, 15]);
});

test("sizes the windows by zoom level and keeps today inside", () => {
  assert.equal(windowFor("week", today).days, 7);
  assert.equal(windowFor("month", today).days, 30);
  assert.equal(windowFor("quarter", today).days, 90);
  const pct = positionPct(parseDate(today), windowFor("month", today));
  assert.ok(pct > 0 && pct < 100);
});

test("clamps positions that fall outside the window", () => {
  const win = windowFor("week", today);
  assert.equal(positionPct(parseDate("2020-01-01"), win), 0);
  assert.equal(positionPct(parseDate("2030-01-01"), win), 100);
});

test("hides goals entirely outside the window", () => {
  const geometry = barGeometry({ startDate: "2026-01-01", targetDate: "2026-02-01", actualProgress: 1 }, windowFor("week", today));
  assert.equal(geometry.visible, false);
});

test("clips a long goal to the window but keeps progress markers aligned to real dates", () => {
  const win = windowFor("month", today); // 2026-06-05 .. 2026-07-05
  const g = barGeometry({ startDate: "2026-05-16", targetDate: "2026-06-25", actualProgress: 0.5, plannedProgress: 0.75 }, win);
  assert.equal(g.visible, true);
  assert.equal(g.left, 0); // clipped at the window start
  // goal spans 40 days: 50% = 20 days in = 2026-06-05 (window start), 75% = 30 days in = 2026-06-15
  assert.ok(Math.abs(g.actualEnd - 0) < 1e-5);
  assert.ok(Math.abs(g.plannedAt - (10 / 30) * 100) < 1e-5);
});

test("draws an open-ended goal to the end of the window with no planned marker", () => {
  const g = barGeometry({ startDate: "2026-06-10", targetDate: null, actualProgress: 0.5 }, windowFor("month", today));
  assert.equal(g.openEnded, true);
  assert.equal(g.plannedAt, null);
  assert.ok(Math.abs(g.left + g.width - 100) < 1e-5);
  assert.ok(g.actualEnd > g.left);
});

test("never lets a bar collapse to nothing", () => {
  const g = barGeometry({ startDate: "2026-06-15", targetDate: "2026-06-15", actualProgress: 0 }, windowFor("quarter", today));
  assert.ok(g.width >= 1.5);
});

test("gives one tick per day for a week and fewer for longer windows", () => {
  assert.equal(axisTicks(windowFor("week", today)).length, 8);
  assert.ok(axisTicks(windowFor("month", today)).length < 8);
  assert.equal(daysBetween(parseDate("2026-06-01"), parseDate("2026-06-15")), 14);
});
