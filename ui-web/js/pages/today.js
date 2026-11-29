import { api } from "../api.js";
import { errorBanner, fill, h, loading, toast } from "../ui.js";

const BUDGETS = [
  { label: "Any time", value: undefined },
  { label: "30 min", value: 30 },
  { label: "1 hour", value: 60 },
  { label: "2 hours", value: 120 },
];

export function todayPage() {
  const root = h("section");
  const s = { minutes: undefined, items: null, error: "", busyStep: null };

  async function load() {
    try {
      s.items = await api.today(s.minutes);
      s.error = "";
    } catch (e) {
      s.error = e.message;
    }
    draw();
  }

  async function finish(item) {
    s.busyStep = item.stepId;
    s.error = "";
    draw();
    try {
      await api.completeStep(item.taskId, item.stepId);
      toast("Done. Nice work.");
    } catch (e) {
      s.error = e.message;
    }
    s.busyStep = null;
    await load();
  }

  function draw() {
    fill(root, 
      h("h1", null, "Today"),
      h("p", { class: "muted" }, "A few small steps, picked for you."),
      h(
        "div",
        { class: "chips", role: "group", "aria-label": "How much time do you have?" },
        BUDGETS.map((b) =>
          h(
            "button",
            {
              class: `chip${s.minutes === b.value ? " chip-on" : ""}`,
              "aria-pressed": s.minutes === b.value,
              onclick: () => {
                s.minutes = b.value;
                load();
              },
            },
            b.label,
          ),
        ),
      ),
      errorBanner(s.error),
      !s.items && !s.error && loading("Picking your steps"),
      s.items && s.items.length === 0 &&
        h("div", { class: "card empty" }, h("p", null, "Nothing to do right now. ", h("a", { href: "#/goals" }, "Add a goal"), " or add steps to one you have.")),
      h(
        "ul",
        { class: "cards" },
        (s.items || []).map((item) =>
          h(
            "li",
            { class: "card today-card" },
            h(
              "div",
              null,
              h("span", { class: "chip-static" }, item.categoryName),
              h("h3", null, item.stepTitle),
              h(
                "p",
                { class: "muted" },
                h("a", { href: `#/goals/${item.taskId}` }, item.taskTitle),
                item.estimateMinutes ? ` · about ${item.estimateMinutes} min` : "",
              ),
            ),
            h(
              "button",
              {
                class: "btn btn-primary btn-round",
                disabled: s.busyStep === item.stepId,
                "aria-label": `Mark done: ${item.stepTitle}`,
                onclick: () => finish(item),
              },
              "Done",
            ),
          ),
        ),
      ),
    );
  }

  draw();
  load();
  return root;
}
