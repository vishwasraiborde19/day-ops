// Pure date/geometry helpers for the family timeline. No DOM here, so they are easy to test (see test/).

const DAY_MS = 86_400_000;

/** "2026-06-15" as a local midnight date (avoids the UTC off-by-one of new Date("2026-06-15")). */
export function parseDate(value) {
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day);
}

export function daysBetween(from, to) {
  return Math.round((to.getTime() - from.getTime()) / DAY_MS);
}

function addDays(date, days) {
  const copy = new Date(date);
  copy.setDate(copy.getDate() + days);
  return copy;
}

/** How many days before and after today each zoom level shows. Today sits about a third from the left. */
const WINDOWS = { week: [2, 5], month: [10, 20], quarter: [30, 60] };

/** @returns {{start: Date, end: Date, days: number}} */
export function windowFor(zoom, today) {
  const [before, after] = WINDOWS[zoom];
  const now = parseDate(today);
  const start = addDays(now, -before);
  const end = addDays(now, after);
  return { start, end, days: daysBetween(start, end) };
}

const clampPct = (value) => Math.max(0, Math.min(100, value));

export function positionPct(date, window) {
  return clampPct((daysBetween(window.start, date) / window.days) * 100);
}

/**
 * Where a goal's bar sits in the window, in percent of the window: left edge, width, where the actual-progress
 * fill ends, and where progress "should" be today (null for open-ended goals).
 */
export function barGeometry(goal, window) {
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
  const along = (fraction) => positionPct(addDays(start, fraction * spanDays), window);

  const actualEnd = openEnded ? left + width * goal.actualProgress : Math.max(left, along(goal.actualProgress));
  const plannedAt = openEnded || goal.plannedProgress == null ? null : along(goal.plannedProgress);

  return { visible: true, left, width, actualEnd, plannedAt, openEnded };
}

/** Tick marks for the axis: roughly one per week for longer windows, one per day for a week. */
export function axisTicks(window) {
  const step = window.days <= 10 ? 1 : window.days <= 40 ? 7 : 14;
  const ticks = [];
  for (let offset = 0; offset <= window.days; offset += step) {
    ticks.push({ date: addDays(window.start, offset), pct: (offset / window.days) * 100 });
  }
  return ticks;
}

export function formatShort(date) {
  return date.toLocaleDateString(undefined, { month: "short", day: "numeric" });
}

/** Converts a position expressed in window-percent into percent of the bar itself. */
export function percentOfBar(position, geometry) {
  if (geometry.width <= 0) return 0;
  return Math.max(0, Math.min(100, ((position - geometry.left) / geometry.width) * 100));
}
