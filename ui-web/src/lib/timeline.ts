// Pure date/geometry helpers for the family timeline. No React here, so they are easy to test.

export type Zoom = "week" | "month" | "quarter";

export interface TimeWindow {
  start: Date;
  end: Date;
  days: number;
}

export interface BarGeometry {
  visible: boolean;
  /** Left edge and width of the bar, in percent of the window. */
  left: number;
  width: number;
  /** Where the actual-progress fill ends and where progress "should" be today, in percent of the window. */
  actualEnd: number;
  plannedAt: number | null;
  openEnded: boolean;
}

const DAY_MS = 86_400_000;

/** "2026-06-15" as a local midnight date (avoids the UTC off-by-one of new Date("2026-06-15")). */
export function parseDate(value: string): Date {
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day);
}

export function daysBetween(from: Date, to: Date): number {
  return Math.round((to.getTime() - from.getTime()) / DAY_MS);
}

export function addDays(date: Date, days: number): Date {
  const copy = new Date(date);
  copy.setDate(copy.getDate() + days);
  return copy;
}

/** How many days before and after today each zoom level shows. Today sits about a third from the left. */
const WINDOWS: Record<Zoom, [number, number]> = {
  week: [2, 5],
  month: [10, 20],
  quarter: [30, 60],
};

export function windowFor(zoom: Zoom, today: string): TimeWindow {
  const [before, after] = WINDOWS[zoom];
  const now = parseDate(today);
  const start = addDays(now, -before);
  const end = addDays(now, after);
  return { start, end, days: daysBetween(start, end) };
}

const clampPct = (value: number) => Math.max(0, Math.min(100, value));

export function positionPct(date: Date, window: TimeWindow): number {
  return clampPct((daysBetween(window.start, date) / window.days) * 100);
}

export function barGeometry(
  goal: { startDate: string; targetDate?: string | null; actualProgress: number; plannedProgress?: number | null },
  window: TimeWindow,
): BarGeometry {
  const start = parseDate(goal.startDate);
  const openEnded = !goal.targetDate;
  const end = goal.targetDate ? parseDate(goal.targetDate) : window.end;

  if (end < window.start || start > window.end) {
    return { visible: false, left: 0, width: 0, actualEnd: 0, plannedAt: null, openEnded };
  }

  const left = positionPct(start, window);
  const right = positionPct(end, window);
  const width = Math.max(right - left, 1.5);

  const spanDays = Math.max(daysBetween(start, end), 1);
  const along = (fraction: number) => positionPct(addDays(start, fraction * spanDays), window);

  const actualEnd = openEnded
    ? left + (width * goal.actualProgress)
    : Math.max(left, along(goal.actualProgress));
  const plannedAt =
    openEnded || goal.plannedProgress == null ? null : along(goal.plannedProgress);

  return { visible: true, left, width, actualEnd, plannedAt, openEnded };
}

/** Tick marks for the axis: roughly one per week for longer windows, one per day for a week. */
export function axisTicks(window: TimeWindow): { date: Date; pct: number }[] {
  const step = window.days <= 10 ? 1 : window.days <= 40 ? 7 : 14;
  const ticks: { date: Date; pct: number }[] = [];
  for (let offset = 0; offset <= window.days; offset += step) {
    const date = addDays(window.start, offset);
    ticks.push({ date, pct: (offset / window.days) * 100 });
  }
  return ticks;
}

export function formatShort(date: Date): string {
  return date.toLocaleDateString(undefined, { month: "short", day: "numeric" });
}
