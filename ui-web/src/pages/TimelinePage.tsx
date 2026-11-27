import { useMemo, useState } from "preact/hooks";
import { Link } from "../router";
import { api } from "../api/client";
import type { GoalStatus, TimelineGoal, TimelineLane } from "../api/types";
import { ErrorBanner, Loading, ProgressBar, StatusBadge } from "../components";
import { Icon } from "../icons";
import { STATUS_CLASS, STATUS_ICON, percent } from "../lib/status";
import { axisTicks, barGeometry, formatShort, parseDate, positionPct, windowFor, type Zoom } from "../lib/timeline";
import { useLoad } from "../lib/useLoad";

const ZOOMS: { value: Zoom; label: string }[] = [
  { value: "week", label: "Week" },
  { value: "month", label: "Month" },
  { value: "quarter", label: "Quarter" },
];

const STATUSES: { value: GoalStatus; label: string }[] = [
  { value: "ON_TRACK", label: "On track" },
  { value: "AT_RISK", label: "Almost there" },
  { value: "BEHIND", label: "Needs a boost" },
  { value: "DONE", label: "Done" },
];

interface Selected {
  lane: TimelineLane;
  goal: TimelineGoal;
}

export default function TimelinePage() {
  const timeline = useLoad(() => api.timeline());
  const [zoom, setZoom] = useState<Zoom>("month");
  const [member, setMember] = useState<string>("all");
  const [status, setStatus] = useState<GoalStatus | "all">("all");
  const [category, setCategory] = useState<string>("all");
  const [selected, setSelected] = useState<Selected | null>(null);

  const data = timeline.data;
  const window = useMemo(() => (data ? windowFor(zoom, data.today) : null), [data, zoom]);

  const categories = useMemo(() => {
    const names = new Set<string>();
    data?.lanes.forEach((l) => l.goals.forEach((g) => g.categoryName && names.add(g.categoryName)));
    return [...names].sort();
  }, [data]);

  const lanes = useMemo(() => {
    if (!data) return [];
    return data.lanes
      .filter((lane) => member === "all" || lane.userId === member)
      .map((lane) => ({
        ...lane,
        goals: lane.goals.filter(
          (goal) =>
            (status === "all" || goal.status === status) &&
            (category === "all" || goal.categoryName === category),
        ),
      }));
  }, [data, member, status, category]);

  const attention = useMemo(
    () =>
      data
        ? data.lanes.flatMap((lane) =>
            lane.goals.filter((g) => g.status === "BEHIND" || g.status === "AT_RISK").map((goal) => ({ lane, goal })),
          )
        : [],
    [data],
  );

  return (
    <section>
      <h1>Family timeline</h1>
      <p className="muted">See how everyone's goals are going, side by side.</p>
      <ErrorBanner message={timeline.error} />
      {timeline.loading && !data && <Loading what="Building the timeline" />}

      {data && window && (
        <>
          <div className="toolbar">
            <div className="segmented" role="group" aria-label="Zoom">
              {ZOOMS.map((z) => (
                <button key={z.value} aria-pressed={zoom === z.value} onClick={() => setZoom(z.value)}>
                  {z.label}
                </button>
              ))}
            </div>
            <label className="inline-label">
              Who
              <select value={member} onChange={(e) => setMember(e.currentTarget.value)}>
                <option value="all">Everyone</option>
                {data.lanes.map((l) => (
                  <option key={l.userId} value={l.userId}>
                    {l.self ? "Me" : l.displayName}
                  </option>
                ))}
              </select>
            </label>
            <label className="inline-label">
              Status
              <select value={status} onChange={(e) => setStatus(e.currentTarget.value as GoalStatus | "all")}>
                <option value="all">Any</option>
                {STATUSES.map((s) => (
                  <option key={s.value} value={s.value}>
                    {s.label}
                  </option>
                ))}
              </select>
            </label>
            <label className="inline-label">
              Category
              <select value={category} onChange={(e) => setCategory(e.currentTarget.value)}>
                <option value="all">All</option>
                {categories.map((c) => (
                  <option key={c} value={c}>
                    {c}
                  </option>
                ))}
              </select>
            </label>
          </div>

          {attention.length > 0 && (
            <div className="banner banner-info" role="status">
              <strong>Could use some support:</strong>{" "}
              {attention.map(({ lane, goal }) => `${lane.self ? "You" : lane.displayName} — ${goal.title}`).join(" · ")}
            </div>
          )}

          <Legend />

          {/* Wide screens: the chart */}
          <div className="chart" aria-label="Timeline chart">
            <div className="chart-axis">
              <div className="lane-label" />
              <div className="lane-track axis-track">
                {axisTicks(window).map((tick) => (
                  <span key={tick.date.toISOString()} className="tick" style={{ left: `${tick.pct}%` }}>
                    {formatShort(tick.date)}
                  </span>
                ))}
              </div>
            </div>
            {lanes.map((lane) => (
              <div key={lane.userId} className="lane">
                <div className="lane-label">
                  <span className="avatar" aria-hidden="true">
                    {lane.displayName.charAt(0).toUpperCase()}
                  </span>
                  <span>
                    <strong>{lane.self ? "Me" : lane.displayName}</strong>
                    {lane.role && !lane.self && <span className="muted"> · {lane.role.toLowerCase()}</span>}
                  </span>
                </div>
                <div className="lane-track">
                  <span className="today-line" style={{ left: `${positionPct(parseDate(data.today), window)}%` }}>
                    <span className="today-flag">today</span>
                  </span>
                  {lane.goals.length === 0 && <span className="lane-empty muted">No goals to show</span>}
                  {lane.goals.map((goal) => {
                    const geo = barGeometry(goal, window);
                    if (!geo.visible) return null;
                    return (
                      <button
                        key={goal.taskId}
                        className={`bar ${STATUS_CLASS[goal.status]}`}
                        style={{ left: `${geo.left}%`, width: `${geo.width}%` }}
                        onClick={() => setSelected({ lane, goal })}
                        aria-label={`${lane.displayName}: ${goal.title}, ${goal.statusLabel}, ${percent(goal.actualProgress)} done`}
                      >
                        <span className="bar-fill" style={{ width: `${percentOf(geo.actualEnd, geo)}%` }} />
                        {geo.plannedAt !== null && (
                          <span
                            className="bar-planned"
                            style={{ left: `${percentOf(geo.plannedAt, geo)}%` }}
                            title="Where you'd be if on schedule"
                          />
                        )}
                        <span className="bar-text">
                          <Icon name={STATUS_ICON[goal.status]} size={14} /> {goal.title}
                        </span>
                      </button>
                    );
                  })}
                </div>
              </div>
            ))}
          </div>

          {/* Narrow screens: the same data as cards */}
          <div className="timeline-list">
            {lanes.map((lane) => (
              <div key={lane.userId} className="card">
                <h2>{lane.self ? "Me" : lane.displayName}</h2>
                {lane.goals.length === 0 && <p className="muted">No goals to show</p>}
                <ul className="stack">
                  {lane.goals.map((goal) => (
                    <li key={goal.taskId}>
                      <button className="goal-row" onClick={() => setSelected({ lane, goal })}>
                        <span className="row-between">
                          <strong>{goal.title}</strong>
                          <StatusBadge status={goal.status} label={goal.statusLabel} />
                        </span>
                        <ProgressBar value={goal.actualProgress} label={`${goal.title} progress`} />
                        <span className="muted">
                          {percent(goal.actualProgress)} done
                          {goal.plannedProgress != null ? ` · plan says ${percent(goal.plannedProgress)}` : ""}
                        </span>
                      </button>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </>
      )}

      {selected && <GoalSheet selected={selected} onClose={() => setSelected(null)} />}
    </section>
  );
}

/** Converts a position expressed in window-percent into percent of the bar itself. */
function percentOf(position: number, geo: { left: number; width: number }): number {
  if (geo.width <= 0) return 0;
  return Math.max(0, Math.min(100, ((position - geo.left) / geo.width) * 100));
}

function Legend() {
  return (
    <ul className="legend" aria-label="What the symbols mean">
      {STATUSES.map((s) => (
        <li key={s.value}>
          <span className={`badge ${STATUS_CLASS[s.value]}`}>
            <Icon name={STATUS_ICON[s.value]} size={14} /> {s.label}
          </span>
        </li>
      ))}
      <li className="muted">▏ marks where each goal would be if on schedule</li>
    </ul>
  );
}

function GoalSheet({ selected, onClose }: { selected: Selected; onClose: () => void }) {
  const { lane, goal } = selected;
  const masked = goal.visibility === "STATUS_ONLY";
  return (
    <div className="sheet-backdrop" onClick={onClose}>
      <div
        className="sheet card"
        role="dialog"
        aria-modal="true"
        aria-label={`Goal details: ${goal.title}`}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="row-between">
          <h2>{goal.title}</h2>
          <button className="btn btn-ghost" onClick={onClose} aria-label="Close">
            ✕
          </button>
        </div>
        <p className="muted">
          {lane.self ? "Your goal" : `${lane.displayName}'s goal`}
          {goal.categoryName ? ` · ${goal.categoryName}` : ""}
        </p>
        <StatusBadge status={goal.status} label={goal.statusLabel} />
        <ProgressBar value={goal.actualProgress} label="Actual progress" />
        <p>
          <strong>{percent(goal.actualProgress)}</strong> done
          {goal.plannedProgress != null && (
            <>
              {" "}
              · on schedule it would be <strong>{percent(goal.plannedProgress)}</strong>
            </>
          )}
        </p>
        <p className="muted">
          {goal.startDate}
          {goal.targetDate ? ` → ${goal.targetDate}` : " → no end date"}
        </p>
        {masked ? (
          <p className="muted">This goal is private, so only its status is shared.</p>
        ) : (
          <ul className="sheet-steps">
            {goal.steps.map((step) => (
              <li key={step.id} className={step.done ? "step-done" : ""}>
                <span aria-hidden="true">{step.done ? "✓" : "○"}</span> {step.title}
              </li>
            ))}
          </ul>
        )}
        {lane.self && !masked && <Link to={`/goals/${goal.taskId}`}>Open this goal →</Link>}
      </div>
    </div>
  );
}
