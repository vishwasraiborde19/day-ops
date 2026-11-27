import { describe, expect, it } from "vitest";
import { barGeometry, axisTicks, daysBetween, parseDate, positionPct, windowFor } from "./timeline";

describe("timeline geometry", () => {
  const today = "2026-06-15";

  it("parses dates as local midnight so days do not shift", () => {
    const date = parseDate("2026-06-15");
    expect([date.getFullYear(), date.getMonth(), date.getDate()]).toEqual([2026, 5, 15]);
  });

  it("sizes the windows by zoom level and keeps today inside", () => {
    expect(windowFor("week", today).days).toBe(7);
    expect(windowFor("month", today).days).toBe(30);
    expect(windowFor("quarter", today).days).toBe(90);
    const win = windowFor("month", today);
    const pct = positionPct(parseDate(today), win);
    expect(pct).toBeGreaterThan(0);
    expect(pct).toBeLessThan(100);
  });

  it("clamps positions that fall outside the window", () => {
    const win = windowFor("week", today);
    expect(positionPct(parseDate("2020-01-01"), win)).toBe(0);
    expect(positionPct(parseDate("2030-01-01"), win)).toBe(100);
  });

  it("hides goals entirely outside the window", () => {
    const win = windowFor("week", today);
    const geometry = barGeometry({ startDate: "2026-01-01", targetDate: "2026-02-01", actualProgress: 1 }, win);
    expect(geometry.visible).toBe(false);
  });

  it("clips a long goal to the window but keeps progress markers aligned to real dates", () => {
    const win = windowFor("month", today); // 2026-06-05 .. 2026-07-05
    const geometry = barGeometry(
      { startDate: "2026-05-16", targetDate: "2026-06-25", actualProgress: 0.5, plannedProgress: 0.75 },
      win,
    );
    expect(geometry.visible).toBe(true);
    expect(geometry.left).toBe(0); // clipped at the window start
    // goal spans 40 days: 50% = 20 days in = 2026-06-05 (window start), 75% = 30 days in = 2026-06-15
    expect(geometry.actualEnd).toBeCloseTo(0, 5);
    expect(geometry.plannedAt).toBeCloseTo((10 / 30) * 100, 5);
  });

  it("draws an open-ended goal to the end of the window with no planned marker", () => {
    const win = windowFor("month", today);
    const geometry = barGeometry({ startDate: "2026-06-10", targetDate: null, actualProgress: 0.5 }, win);
    expect(geometry.openEnded).toBe(true);
    expect(geometry.plannedAt).toBeNull();
    expect(geometry.left + geometry.width).toBeCloseTo(100, 5);
    expect(geometry.actualEnd).toBeGreaterThan(geometry.left);
  });

  it("never lets a bar collapse to nothing", () => {
    const win = windowFor("quarter", today);
    const geometry = barGeometry({ startDate: "2026-06-15", targetDate: "2026-06-15", actualProgress: 0 }, win);
    expect(geometry.width).toBeGreaterThanOrEqual(1.5);
  });

  it("gives one tick per day for a week and fewer for longer windows", () => {
    expect(axisTicks(windowFor("week", today))).toHaveLength(8);
    expect(axisTicks(windowFor("month", today)).length).toBeLessThan(8);
    expect(daysBetween(parseDate("2026-06-01"), parseDate("2026-06-15"))).toBe(14);
  });
});
