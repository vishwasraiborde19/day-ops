import { api } from "../api.js";
import { axisTicks, barGeometry, formatShort, parseDate, percentOfBar, positionPct, windowFor } from "../timeline.js";
import { errorBanner, fill, h, icon, infoBanner, loading, percent, progressBar, STATUS_CLASS, STATUS_ICON, statusBadge } from "../ui.js";

const ZOOMS = [["week", "Week"], ["month", "Month"], ["quarter", "Quarter"]];
const STATUSES = [
  ["ON_TRACK", "On track"],
  ["AT_RISK", "Almost there"],
  ["BEHIND", "Needs a boost"],
  ["DONE", "Done"],
];

export function timelinePage(app) {
  const root = h("section");
  const s = { data: null, error: "", zoom: "month", member: "all", status: "all", category: "all", selected: null };

  async function load() {
    try {
      s.data = await api.timeline();
    } catch (e) {
      s.error = e.message;
    }
    draw();
  }

  const select = (label, value, options, onchange) =>
    h("label", { class: "inline-label" }, label, h("select", { value, onchange: (e) => { onchange(e.target.value); draw(); } }, options.map(([v, text]) => h("option", { value: v }, text))));

  function draw() {
    const data = s.data;
    if (!data) {
      fill(root, h("h1", null, "Family timeline"), errorBanner(s.error), !s.error && loading("Building the timeline"));
      return;
    }
    const win = windowFor(s.zoom, data.today);
    const categories = [...new Set(data.lanes.flatMap((l) => l.goals.map((g) => g.categoryName).filter(Boolean)))].sort();
    const lanes = data.lanes
      .filter((l) => s.member === "all" || l.userId === s.member)
      .map((l) => ({ ...l, goals: l.goals.filter((g) => (s.status === "all" || g.status === s.status) && (s.category === "all" || g.categoryName === s.category)) }));
    const attention = data.lanes.flatMap((l) => l.goals.filter((g) => g.status === "BEHIND" || g.status === "AT_RISK").map((goal) => ({ lane: l, goal })));
    const who = (lane) => (lane.self ? "Me" : lane.displayName);

    fill(root, 
      h("h1", null, "Family timeline"),
      h("p", { class: "muted" }, "See how everyone's goals are going, side by side."),
      errorBanner(s.error),
      h(
        "div",
        { class: "toolbar" },
        h("div", { class: "segmented", role: "group", "aria-label": "Zoom" }, ZOOMS.map(([v, text]) => h("button", { "aria-pressed": s.zoom === v, onclick: () => { s.zoom = v; draw(); } }, text))),
        select("Who", s.member, [["all", "Everyone"], ...data.lanes.map((l) => [l.userId, who(l)])], (v) => (s.member = v)),
        select("Status", s.status, [["all", "Any"], ...STATUSES], (v) => (s.status = v)),
        select("Category", s.category, [["all", "All"], ...categories.map((c) => [c, c])], (v) => (s.category = v)),
      ),
      attention.length > 0 &&
        infoBanner(h("strong", null, "Could use some support:"), " ", attention.map(({ lane, goal }) => `${lane.self ? "You" : lane.displayName} — ${goal.title}`).join(" · ")),
      legend(),
      chart(lanes, data, win, who),
      h(
        "div",
        { class: "timeline-list" },
        lanes.map((lane) =>
          h(
            "div",
            { class: "card" },
            h("h2", null, who(lane)),
            lane.goals.length === 0 && h("p", { class: "muted" }, "No goals to show"),
            h(
              "ul",
              { class: "stack" },
              lane.goals.map((goal) =>
                h(
                  "li",
                  null,
                  h(
                    "button",
                    { class: "goal-row", onclick: () => { s.selected = { lane, goal }; draw(); } },
                    h("span", { class: "row-between" }, h("strong", null, goal.title), statusBadge(goal.status, goal.statusLabel)),
                    progressBar(goal.actualProgress, `${goal.title} progress`),
                    h("span", { class: "muted" }, `${percent(goal.actualProgress)} done`, goal.plannedProgress != null ? ` · plan says ${percent(goal.plannedProgress)}` : ""),
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
      s.selected && goalSheet(s.selected, app, () => { s.selected = null; draw(); }),
    );
  }

  function chart(lanes, data, win, who) {
    return h(
      "div",
      { class: "chart", "aria-label": "Timeline chart" },
      h(
        "div",
        { class: "chart-axis" },
        h("div", { class: "lane-label" }),
        h("div", { class: "lane-track axis-track" }, axisTicks(win).map((t) => h("span", { class: "tick", style: `left:${t.pct}%` }, formatShort(t.date)))),
      ),
      lanes.map((lane) =>
        h(
          "div",
          { class: "lane" },
          h(
            "div",
            { class: "lane-label" },
            h("span", { class: "avatar", "aria-hidden": "true" }, lane.displayName.charAt(0).toUpperCase()),
            h("span", null, h("strong", null, who(lane)), lane.role && !lane.self && h("span", { class: "muted" }, ` · ${lane.role.toLowerCase()}`)),
          ),
          h(
            "div",
            { class: "lane-track" },
            h("span", { class: "today-line", style: `left:${positionPct(parseDate(data.today), win)}%` }, h("span", { class: "today-flag" }, "today")),
            lane.goals.length === 0 && h("span", { class: "lane-empty muted" }, "No goals to show"),
            lane.goals.map((goal) => {
              const geo = barGeometry(goal, win);
              if (!geo.visible) return null;
              return h(
                "button",
                {
                  class: `bar ${STATUS_CLASS[goal.status]}`,
                  style: `left:${geo.left}%;width:${geo.width}%`,
                  "aria-label": `${lane.displayName}: ${goal.title}, ${goal.statusLabel}, ${percent(goal.actualProgress)} done`,
                  onclick: () => { s.selected = { lane, goal }; draw(); },
                },
                h("span", { class: "bar-fill", style: `width:${percentOfBar(geo.actualEnd, geo)}%` }),
                geo.plannedAt !== null && h("span", { class: "bar-planned", style: `left:${percentOfBar(geo.plannedAt, geo)}%`, title: "Where you'd be if on schedule" }),
                h("span", { class: "bar-text" }, icon(STATUS_ICON[goal.status], 14), " ", goal.title),
              );
            }),
          ),
        ),
      ),
    );
  }

  draw();
  load();
  return root;
}

function legend() {
  return h(
    "ul",
    { class: "legend", "aria-label": "What the symbols mean" },
    STATUSES.map(([value, label]) => h("li", null, h("span", { class: `badge ${STATUS_CLASS[value]}` }, icon(STATUS_ICON[value], 14), " ", label))),
    h("li", { class: "muted" }, "▏ marks where each goal would be if on schedule"),
  );
}

function goalSheet({ lane, goal }, app, onClose) {
  const masked = goal.visibility === "STATUS_ONLY";
  return h(
    "div",
    { class: "sheet-backdrop", onclick: onClose },
    h(
      "div",
      { class: "sheet card", role: "dialog", "aria-modal": "true", "aria-label": `Goal details: ${goal.title}`, onclick: (e) => e.stopPropagation() },
      h("div", { class: "row-between" }, h("h2", null, goal.title), h("button", { class: "btn btn-ghost", onclick: onClose, "aria-label": "Close" }, "✕")),
      h("p", { class: "muted" }, lane.self ? "Your goal" : `${lane.displayName}'s goal`, goal.categoryName ? ` · ${goal.categoryName}` : ""),
      statusBadge(goal.status, goal.statusLabel),
      progressBar(goal.actualProgress, "Actual progress"),
      h(
        "p",
        null,
        h("strong", null, percent(goal.actualProgress)),
        " done",
        goal.plannedProgress != null && [" · on schedule it would be ", h("strong", null, percent(goal.plannedProgress))],
      ),
      h("p", { class: "muted" }, goal.startDate, goal.targetDate ? ` → ${goal.targetDate}` : " → no end date"),
      masked
        ? h("p", { class: "muted" }, "This goal is private, so only its status is shared.")
        : h("ul", { class: "sheet-steps" }, goal.steps.map((step) => h("li", { class: step.done ? "step-done" : "" }, h("span", { "aria-hidden": "true" }, step.done ? "✓" : "○"), ` ${step.title}`))),
      lane.self && !masked && h("a", { href: `#/goals/${goal.taskId}`, onclick: onClose }, "Open this goal →"),
    ),
  );
}
