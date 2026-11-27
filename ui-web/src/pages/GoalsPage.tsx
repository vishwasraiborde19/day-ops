import type { FormEvent } from "../lib/form";
import { useState } from "preact/hooks";
import { Link } from "../router";
import { api } from "../api/client";
import { ErrorBanner, Loading, ProgressBar } from "../components";
import { attempt, useLoad } from "../lib/useLoad";
import { percent } from "../lib/status";

export default function GoalsPage() {
  const categories = useLoad(() => api.categories());
  const tasks = useLoad(() => api.tasks());
  const [filter, setFilter] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [newCategory, setNewCategory] = useState("");
  const [title, setTitle] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [targetDate, setTargetDate] = useState("");
  const [showForm, setShowForm] = useState(false);

  async function addCategory(event: FormEvent) {
    event.preventDefault();
    await attempt(setError, async () => {
      const created = await api.createCategory(newCategory);
      setNewCategory("");
      setCategoryId(created.id);
      categories.reload();
    });
  }

  async function addTask(event: FormEvent) {
    event.preventDefault();
    await attempt(setError, async () => {
      await api.createTask({
        categoryId: categoryId || categories.data?.[0]?.id || "",
        title,
        targetDate: targetDate || null,
      });
      setTitle("");
      setTargetDate("");
      setShowForm(false);
      tasks.reload();
    });
  }

  async function removeCategory(id: string, name: string) {
    const hasTasks = tasks.data?.some((t) => t.categoryId === id);
    const message = hasTasks
      ? `Delete "${name}" and all the goals inside it? This can't be undone.`
      : `Delete the category "${name}"?`;
    if (!window.confirm(message)) return;
    await attempt(setError, async () => {
      await api.deleteCategory(id, Boolean(hasTasks));
      if (filter === id) setFilter(null);
      categories.reload();
      tasks.reload();
    });
  }

  const visible = (tasks.data ?? []).filter((t) => !filter || t.categoryId === filter);
  const categoryName = (id: string) => categories.data?.find((c) => c.id === id)?.name ?? "";
  const noCategories = categories.data !== undefined && categories.data.length === 0;

  return (
    <section>
      <div className="row-between">
        <h1>My goals</h1>
        {!noCategories && (
          <button className="btn btn-primary" onClick={() => setShowForm((s) => !s)}>
            {showForm ? "Close" : "＋ New goal"}
          </button>
        )}
      </div>

      <ErrorBanner message={error ?? categories.error ?? tasks.error} />

      <div className="chips" role="group" aria-label="Categories">
        <button className={`chip ${filter === null ? "chip-on" : ""}`} onClick={() => setFilter(null)}>
          All
        </button>
        {categories.data?.map((category) => (
          <span key={category.id} className="chip-with-action">
            <button
              className={`chip ${filter === category.id ? "chip-on" : ""}`}
              onClick={() => setFilter(category.id)}
            >
              {category.name}
            </button>
            <button
              className="chip-x"
              aria-label={`Delete category ${category.name}`}
              onClick={() => removeCategory(category.id, category.name)}
            >
              ×
            </button>
          </span>
        ))}
      </div>

      <form className="inline-form" onSubmit={addCategory}>
        <input
          value={newCategory}
          onChange={(e) => setNewCategory(e.currentTarget.value)}
          placeholder="New category, e.g. Learning, Health, Money"
          maxLength={60}
          aria-label="New category name"
          required
        />
        <button className="btn">Add category</button>
      </form>

      {showForm && !noCategories && (
        <form className="card stack" onSubmit={addTask}>
          <h2>What do you want to achieve?</h2>
          <label>
            Goal
            <input
              value={title}
              onChange={(e) => setTitle(e.currentTarget.value)}
              placeholder="e.g. Learn Python"
              maxLength={120}
              required
              autoFocus
            />
          </label>
          <div className="grid-2">
            <label>
              Category
              <select value={categoryId || categories.data?.[0]?.id} onChange={(e) => setCategoryId(e.currentTarget.value)}>
                {categories.data?.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Finish by (optional)
              <input type="date" value={targetDate} onChange={(e) => setTargetDate(e.currentTarget.value)} />
            </label>
          </div>
          <button className="btn btn-primary">Create goal</button>
        </form>
      )}

      {noCategories && (
        <div className="card empty">
          <div className="empty-icon" aria-hidden="true">
            🌱
          </div>
          <p>Start by creating a category above (like “Learning”). Then you can add goals to it.</p>
        </div>
      )}

      {(tasks.loading || categories.loading) && !tasks.data && <Loading what="Loading your goals" />}

      <ul className="cards">
        {visible.map((task) => (
          <li key={task.id} className="card">
            <Link to={`/goals/${task.id}`} className="card-link">
              <div className="row-between">
                <h3>{task.title}</h3>
                <span className="chip-static">{categoryName(task.categoryId)}</span>
              </div>
              <ProgressBar value={task.progress} label={`${task.title} progress`} />
              <p className="muted">
                {percent(task.progress)} done · {task.steps.length} step{task.steps.length === 1 ? "" : "s"}
                {task.targetDate ? ` · by ${task.targetDate}` : ""}
                {task.status === "DONE" ? " · 🏆 finished" : ""}
              </p>
            </Link>
          </li>
        ))}
      </ul>
      {tasks.data && visible.length === 0 && !noCategories && (
        <p className="muted">No goals here yet. Tap “New goal” to add one.</p>
      )}
    </section>
  );
}
