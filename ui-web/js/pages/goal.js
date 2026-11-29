import { api } from "../api.js";
import { attempt, errorBanner, fill, h, infoBanner, loading, percent, progressBar, toast } from "../ui.js";

export function goalPage(app, id) {
  const root = h("section");
  const s = { task: null, error: "", newStep: "", loadError: "" };
  const panels = [];

  async function load() {
    try {
      s.task = await api.task(id);
    } catch (e) {
      s.loadError = e.message;
    }
    draw();
  }

  /** Runs an action that returns the updated task. */
  async function run(action, message) {
    const ok = await attempt((m) => (s.error = m), async () => {
      const result = await action();
      if (result) s.task = result;
    });
    if (ok && message) toast(message);
    draw();
  }

  function move(index, direction) {
    const ids = s.task.steps.map((x) => x.id);
    const target = index + direction;
    if (target < 0 || target >= ids.length) return;
    [ids[index], ids[target]] = [ids[target], ids[index]];
    run(() => api.reorderSteps(s.task.id, ids));
  }

  function removeGoal() {
    if (!confirm(`Delete "${s.task.title}" and its steps? This can't be undone.`)) return;
    attempt((m) => (s.error = m), async () => {
      await api.deleteTask(s.task.id);
      location.hash = "#/goals";
    }).then(draw);
  }

  function draw() {
    const task = s.task;
    if (!task) {
      fill(root, 
        s.loadError ? errorBanner(s.loadError) : loading("Loading your goal"),
        s.loadError && h("a", { href: "#/goals" }, "← Back to goals"),
      );
      return;
    }
    const done = task.status === "DONE";

    fill(root, 
      h("a", { href: "#/goals" }, "← All goals"),
      h("div", { class: "row-between" }, h("h1", null, task.title), done && h("span", { class: "badge status-done" }, "Finished")),
      progressBar(task.progress, "Goal progress"),
      h("p", { class: "muted" }, `${percent(task.progress)} done`, task.startDate ? ` · started ${task.startDate}` : "", task.targetDate ? ` · finish by ${task.targetDate}` : ""),
      errorBanner(s.error),

      h("h2", null, "Steps"),
      task.steps.length === 0 && h("p", { class: "muted" }, "No steps yet. Add your own below, or let the helper suggest some."),
      h(
        "ol",
        { class: "steps" },
        task.steps.map((step, index) =>
          h(
            "li",
            { class: `step${step.done ? " step-done" : ""}` },
            h(
              "button",
              {
                class: "check",
                disabled: step.done,
                "aria-label": step.done ? `${step.title} (done)` : `Mark done: ${step.title}`,
                onclick: () => run(() => api.completeStep(task.id, step.id), "Goal updated."),
              },
              step.done ? "✓" : "",
            ),
            h("span", { class: "step-title" }, step.title, step.estimateMinutes ? h("span", { class: "muted" }, ` · ${step.estimateMinutes} min`) : null),
            h(
              "span",
              { class: "step-actions" },
              h("button", { class: "btn-icon", "aria-label": "Move up", disabled: index === 0, onclick: () => move(index, -1) }, "↑"),
              h("button", { class: "btn-icon", "aria-label": "Move down", disabled: index === task.steps.length - 1, onclick: () => move(index, 1) }, "↓"),
              h("button", { class: "btn-icon", "aria-label": `Remove step ${step.title}`, onclick: () => run(() => api.removeStep(task.id, step.id)) }, "✕"),
            ),
          ),
        ),
      ),
      h(
        "form",
        {
          class: "inline-form",
          onsubmit: async (e) => {
            e.preventDefault();
            const title = s.newStep.trim();
            if (!title) return;
            s.newStep = "";
            await run(() => api.addSteps(task.id, [{ title }]));
          },
        },
        h("input", { placeholder: "Add a step", maxlength: 120, "aria-label": "New step", value: s.newStep, oninput: (e) => (s.newStep = e.target.value) }),
        h("button", { class: "btn" }, "Add step"),
      ),

      draftPanel(task, app.features.ai !== false, (updated) => { s.task = updated; draw(); }),
      app.features.social && privacyPanel(task.id, app.user),

      h(
        "div",
        { class: "row-actions" },
        !done && h("button", { class: "btn btn-primary", onclick: () => run(() => api.completeTask(task.id), "Goal updated.") }, "Mark goal as finished"),
        h("button", { class: "btn btn-danger", onclick: removeGoal }, "Delete goal"),
      ),
    );
  }

  draw();
  load();
  return root;
}

// ---------------------------------------------------------------- AI step suggestions

function draftPanel(task, aiEnabled, onAccepted) {
  const root = h("div", { class: "card stack" });
  const s = { drafts: null, rows: [], busy: false, error: "" };

  async function suggest() {
    s.busy = true;
    draw();
    await attempt((m) => (s.error = m), async () => {
      s.drafts = await api.draftSteps(task.id);
      s.rows = s.drafts.drafts.map((d) => ({ ...d, keep: true }));
    });
    s.busy = false;
    draw();
  }

  async function accept() {
    const chosen = s.rows.filter((r) => r.keep && r.title.trim()).map(({ title, estimateMinutes }) => ({ title, estimateMinutes }));
    if (chosen.length === 0) {
      s.error = "Pick at least one step to add.";
      return draw();
    }
    s.busy = true;
    draw();
    const ok = await attempt((m) => (s.error = m), async () => onAccepted(await api.acceptDrafts(task.id, chosen)));
    if (!ok) {
      s.busy = false;
      draw();
    }
  }

  function draw() {
    fill(root, 
      h(
        "div",
        { class: "row-between" },
        h("h2", null, aiEnabled ? "Suggest steps" : "Starter steps"),
        !s.drafts && h("button", { class: "btn", onclick: suggest, disabled: s.busy }, s.busy ? "Thinking…" : aiEnabled ? "Help me plan" : "Show a template"),
      ),
      errorBanner(s.error),
      s.drafts && [
        s.drafts.notice && infoBanner(s.drafts.notice),
        h("p", { class: "muted" }, s.drafts.source === "AI" ? "These are suggestions. Change anything you like, then add the ones you want." : "Edit or untick anything, then add the ones you want."),
        h(
          "ul",
          { class: "drafts" },
          s.rows.map((row, index) =>
            h(
              "li",
              null,
              h("input", { type: "checkbox", checked: row.keep, "aria-label": `Include step ${index + 1}`, onchange: (e) => (row.keep = e.target.checked) }),
              h("input", { value: row.title, maxlength: 120, "aria-label": `Step ${index + 1} text`, oninput: (e) => (row.title = e.target.value) }),
            ),
          ),
        ),
        h(
          "div",
          { class: "row-actions" },
          h("button", { class: "btn btn-primary", onclick: accept, disabled: s.busy }, "Add selected steps"),
          h("button", { class: "btn btn-ghost", onclick: () => { s.drafts = null; draw(); }, disabled: s.busy }, "Not now"),
        ),
      ],
    );
  }

  draw();
  return root;
}

// ---------------------------------------------------------------- privacy

const MODES = [
  ["SHARED_ALL", "Everyone in my circles"],
  ["SELECTED", "Only people I pick"],
  ["PRIVATE", "Only me"],
];

function privacyPanel(taskId, me) {
  const root = h("div", { class: "card stack" }, h("h2", null, "Who can see this?"), loading());
  const s = { mode: "SHARED_ALL", appearance: "STATUS_ONLY", allowed: [], people: new Map(), saved: false, error: "" };

  async function load() {
    try {
      const [privacy, circles] = await Promise.all([api.privacy(taskId), api.circles()]);
      s.mode = privacy.mode;
      s.appearance = privacy.appearance;
      s.allowed = privacy.allowedUserIds ?? [];
      circles.forEach((c) => c.members.forEach((m) => s.people.set(m.userId, m.displayName)));
      s.people.delete(me.id); // the owner never needs to be "selected"
    } catch (e) {
      s.error = e.message;
    }
    draw();
  }

  async function save() {
    s.saved = false;
    const ok = await attempt((m) => (s.error = m), () => api.setPrivacy(taskId, { mode: s.mode, appearance: s.appearance, allowedUserIds: s.mode === "SELECTED" ? s.allowed : [] }));
    s.saved = ok;
    draw();
  }

  function draw() {
    if (s.people.size === 0 && !s.error) {
      return fill(root, h("h2", null, "Who can see this?"), h("p", { class: "muted" }, "Only you, for now. Add people on the Family page to share your goals."));
    }
    fill(root, 
      h("h2", null, "Who can see this?"),
      errorBanner(s.error),
      h(
        "div",
        { class: "radio-group", role: "radiogroup", "aria-label": "Who can see this goal" },
        MODES.map(([value, label]) =>
          h("label", { class: "radio" }, h("input", { type: "radio", name: "mode", checked: s.mode === value, onchange: () => { s.mode = value; draw(); } }), ` ${label}`),
        ),
      ),
      s.mode === "SELECTED" &&
        h(
          "div",
          { class: "chips", role: "group", "aria-label": "People who can see this goal" },
          [...s.people].map(([userId, name]) =>
            h(
              "button",
              {
                class: `chip${s.allowed.includes(userId) ? " chip-on" : ""}`,
                "aria-pressed": s.allowed.includes(userId),
                onclick: () => { s.allowed = s.allowed.includes(userId) ? s.allowed.filter((a) => a !== userId) : [...s.allowed, userId]; draw(); },
              },
              name,
            ),
          ),
        ),
      s.mode !== "SHARED_ALL" &&
        h(
          "label",
          null,
          "Everyone else sees…",
          h(
            "select",
            { value: s.appearance, onchange: (e) => (s.appearance = e.target.value) },
            h("option", { value: "STATUS_ONLY" }, "a “Private goal” with only its status"),
            h("option", { value: "HIDDEN" }, "nothing at all"),
          ),
        ),
      h("p", { class: "muted" }, "Parents can always see their children's goals."),
      h("div", { class: "row-actions" }, h("button", { class: "btn", onclick: save }, "Save sharing"), s.saved && h("span", { class: "muted" }, "Saved ✓")),
    );
  }

  load();
  return root;
}
