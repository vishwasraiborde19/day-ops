import { api } from "../api.js";
import { attempt, errorBanner, fill, h, loading, percent, progressBar } from "../ui.js";

export function goalsPage() {
  const root = h("section");
  const s = { categories: null, tasks: null, filter: null, showForm: false, error: "", categoryId: "", title: "", targetDate: "", newCategory: "" };

  async function load() {
    await attempt(
      (m) => (s.error = m),
      async () => {
        [s.categories, s.tasks] = await Promise.all([api.categories(), api.tasks()]);
      },
    );
    draw();
  }

  const act = async (fn) => {
    await attempt((m) => (s.error = m), fn);
    draw();
  };

  const addCategory = (e) => {
    e.preventDefault();
    act(async () => {
      const created = await api.createCategory(s.newCategory);
      s.newCategory = "";
      s.categoryId = created.id;
      s.categories = await api.categories();
    });
  };

  const addTask = (e) => {
    e.preventDefault();
    act(async () => {
      await api.createTask({
        categoryId: s.categoryId || s.categories[0]?.id || "",
        title: s.title,
        targetDate: s.targetDate || null,
      });
      s.title = "";
      s.targetDate = "";
      s.showForm = false;
      s.tasks = await api.tasks();
    });
  };

  function removeCategory(category) {
    const hasTasks = s.tasks.some((t) => t.categoryId === category.id);
    const message = hasTasks
      ? `Delete "${category.name}" and all the goals inside it? This can't be undone.`
      : `Delete the category "${category.name}"?`;
    if (!confirm(message)) return;
    act(async () => {
      await api.deleteCategory(category.id, hasTasks);
      if (s.filter === category.id) s.filter = null;
      await load();
    });
  }

  function draw() {
    if (!s.categories || !s.tasks) {
      fill(root, h("h1", null, "My goals"), errorBanner(s.error), !s.error && loading("Loading your goals"));
      return;
    }
    const noCategories = s.categories.length === 0;
    const visible = s.tasks.filter((t) => !s.filter || t.categoryId === s.filter);
    const categoryName = (id) => s.categories.find((c) => c.id === id)?.name ?? "";

    fill(root, 
      h(
        "div",
        { class: "row-between" },
        h("h1", null, "My goals"),
        !noCategories && h("button", { class: "btn btn-primary", onclick: () => { s.showForm = !s.showForm; draw(); } }, s.showForm ? "Close" : "+ New goal"),
      ),
      errorBanner(s.error),
      h(
        "div",
        { class: "chips", role: "group", "aria-label": "Categories" },
        h("button", { class: `chip${s.filter === null ? " chip-on" : ""}`, onclick: () => { s.filter = null; draw(); } }, "All"),
        s.categories.map((c) =>
          h(
            "span",
            { class: "chip-with-action" },
            h("button", { class: `chip${s.filter === c.id ? " chip-on" : ""}`, onclick: () => { s.filter = c.id; draw(); } }, c.name),
            h("button", { class: "chip-x", "aria-label": `Delete category ${c.name}`, onclick: () => removeCategory(c) }, "×"),
          ),
        ),
      ),
      h(
        "form",
        { class: "inline-form", onsubmit: addCategory },
        h("input", {
          placeholder: "New category, e.g. Learning, Health, Money",
          maxlength: 60,
          "aria-label": "New category name",
          required: true,
          value: s.newCategory,
          oninput: (e) => (s.newCategory = e.target.value),
        }),
        h("button", { class: "btn" }, "Add category"),
      ),
      s.showForm && !noCategories && taskForm(addTask),
      noCategories && h("div", { class: "card empty" }, h("p", null, "Start by creating a category above (like “Learning”). Then you can add goals to it.")),
      h(
        "ul",
        { class: "cards" },
        visible.map((task) =>
          h(
            "li",
            { class: "card" },
            h(
              "a",
              { href: `#/goals/${task.id}`, class: "card-link" },
              h("div", { class: "row-between" }, h("h3", null, task.title), h("span", { class: "chip-static" }, categoryName(task.categoryId))),
              progressBar(task.progress, `${task.title} progress`),
              h(
                "p",
                { class: "muted" },
                `${percent(task.progress)} done · ${task.steps.length} step${task.steps.length === 1 ? "" : "s"}`,
                task.targetDate ? ` · by ${task.targetDate}` : "",
                task.status === "DONE" ? " · finished" : "",
              ),
            ),
          ),
        ),
      ),
      visible.length === 0 && !noCategories && h("p", { class: "muted" }, "No goals here yet. Tap “New goal” to add one."),
    );
    root.querySelector("[data-focus]")?.focus();
  }

  function taskForm(onsubmit) {
    return h(
      "form",
      { class: "card stack", onsubmit },
      h("h2", null, "What do you want to achieve?"),
      h("label", null, "Goal", h("input", { placeholder: "e.g. Learn Python", maxlength: 120, required: true, "data-focus": true, value: s.title, oninput: (e) => (s.title = e.target.value) })),
      h(
        "div",
        { class: "grid-2" },
        h(
          "label",
          null,
          "Category",
          h("select", { value: s.categoryId || s.categories[0].id, onchange: (e) => (s.categoryId = e.target.value) }, s.categories.map((c) => h("option", { value: c.id }, c.name))),
        ),
        h("label", null, "Finish by (optional)", h("input", { type: "date", value: s.targetDate, oninput: (e) => (s.targetDate = e.target.value) })),
      ),
      h("button", { class: "btn btn-primary" }, "Create goal"),
    );
  }

  draw();
  load();
  return root;
}
