import type { FormEvent } from "../lib/form";
import { useEffect, useState } from "preact/hooks";
import { Link, matchPath, navigate, usePath } from "../router";
import { api } from "../api/client";
import type { DraftStep, Drafts, PrivateAppearance, ShareMode, Task } from "../api/types";
import { ErrorBanner, Loading, Notice, ProgressBar, Toast, useToast } from "../components";
import { useFeatures } from "../context";
import { percent } from "../lib/status";
import { attempt, messageOf, useLoad } from "../lib/useLoad";

export default function GoalDetailPage() {
  const id = matchPath("/goals/:id", usePath())?.id ?? "";
  const features = useFeatures();
  const { toast, show } = useToast();

  const loaded = useLoad(() => api.task(id), [id]);
  const [task, setTask] = useState<Task>();
  const [error, setError] = useState<string | null>(null);
  const [newStep, setNewStep] = useState("");

  useEffect(() => setTask(loaded.data), [loaded.data]);

  async function run(action: () => Promise<Task | void>, celebrate = false) {
    await attempt(setError, async () => {
      const result = await action();
      if (result) setTask(result);
      if (celebrate) {
        show("Great job! ⭐");
      }
    });
  }

  if (loaded.loading && !task) return <Loading what="Loading your goal" />;
  if (!task) {
    return (
      <section>
        <ErrorBanner message={loaded.error ?? "We couldn't find that goal."} />
        <Link to="/goals">← Back to goals</Link>
      </section>
    );
  }

  const done = task.status === "DONE";

  function move(index: number, direction: -1 | 1) {
    const ids = task!.steps.map((s) => s.id);
    const target = index + direction;
    if (target < 0 || target >= ids.length) return;
    [ids[index], ids[target]] = [ids[target], ids[index]];
    void run(() => api.reorderSteps(task!.id, ids));
  }

  async function addStep(event: FormEvent) {
    event.preventDefault();
    const title = newStep.trim();
    if (!title) return;
    await run(() => api.addSteps(task!.id, [{ title }]));
    setNewStep("");
  }

  async function removeGoal() {
    if (!window.confirm(`Delete "${task!.title}" and its steps? This can't be undone.`)) return;
    await attempt(setError, async () => {
      await api.deleteTask(task!.id);
      navigate("/goals");
    });
  }

  return (
    <section>
      <Link to="/goals">← All goals</Link>
      <div className="row-between">
        <h1>{task.title}</h1>
        {done && <span className="badge status-done">🏆 Finished</span>}
      </div>
      <ProgressBar value={task.progress} label="Goal progress" />
      <p className="muted">
        {percent(task.progress)} done
        {task.startDate ? ` · started ${task.startDate}` : ""}
        {task.targetDate ? ` · finish by ${task.targetDate}` : ""}
      </p>
      <ErrorBanner message={error} />

      <h2>Steps</h2>
      {task.steps.length === 0 && (
        <p className="muted">No steps yet. Add your own below, or let the helper suggest some.</p>
      )}
      <ol className="steps">
        {task.steps.map((step, index) => (
          <li key={step.id} className={`step ${step.done ? "step-done" : ""}`}>
            <button
              className="check"
              disabled={step.done}
              aria-label={step.done ? `${step.title} (done)` : `Mark done: ${step.title}`}
              onClick={() => run(() => api.completeStep(task.id, step.id), true)}
            >
              {step.done ? "✓" : ""}
            </button>
            <span className="step-title">
              {step.title}
              {step.estimateMinutes ? <span className="muted"> · {step.estimateMinutes} min</span> : null}
            </span>
            <span className="step-actions">
              <button className="btn-icon" aria-label="Move up" disabled={index === 0} onClick={() => move(index, -1)}>
                ↑
              </button>
              <button
                className="btn-icon"
                aria-label="Move down"
                disabled={index === task.steps.length - 1}
                onClick={() => move(index, 1)}
              >
                ↓
              </button>
              <button
                className="btn-icon"
                aria-label={`Remove step ${step.title}`}
                onClick={() => run(() => api.removeStep(task.id, step.id))}
              >
                ✕
              </button>
            </span>
          </li>
        ))}
      </ol>

      <form className="inline-form" onSubmit={addStep}>
        <input
          value={newStep}
          onChange={(e) => setNewStep(e.currentTarget.value)}
          placeholder="Add a step"
          maxLength={120}
          aria-label="New step"
        />
        <button className="btn">Add step</button>
      </form>

      <DraftPanel task={task} onAccepted={setTask} aiEnabled={features.ai !== false} />

      {features.social && <PrivacyPanel taskId={task.id} />}

      <div className="row-actions">
        {!done && (
          <button className="btn btn-primary" onClick={() => run(() => api.completeTask(task.id), true)}>
            🏆 I finished this goal
          </button>
        )}
        <button className="btn btn-danger" onClick={removeGoal}>
          Delete goal
        </button>
      </div>
      <Toast message={toast} />
    </section>
  );
}

// ---------------------------------------------------------------- AI step suggestions

function DraftPanel({ task, onAccepted, aiEnabled }: { task: Task; onAccepted: (task: Task) => void; aiEnabled: boolean }) {
  const [drafts, setDrafts] = useState<Drafts>();
  const [rows, setRows] = useState<(DraftStep & { keep: boolean })[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function suggest() {
    setBusy(true);
    setError(null);
    try {
      const result = await api.draftSteps(task.id);
      setDrafts(result);
      setRows(result.drafts.map((d) => ({ ...d, keep: true })));
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setBusy(false);
    }
  }

  async function accept() {
    const chosen = rows.filter((r) => r.keep && r.title.trim()).map(({ title, estimateMinutes }) => ({ title, estimateMinutes }));
    if (chosen.length === 0) {
      setError("Pick at least one step to add.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      onAccepted(await api.acceptDrafts(task.id, chosen));
      setDrafts(undefined);
      setRows([]);
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="card stack">
      <div className="row-between">
        <h2>{aiEnabled ? "✨ Suggest steps" : "Starter steps"}</h2>
        {!drafts && (
          <button className="btn" onClick={suggest} disabled={busy}>
            {busy ? "Thinking…" : aiEnabled ? "Help me plan" : "Show a template"}
          </button>
        )}
      </div>
      <ErrorBanner message={error} />
      {drafts && (
        <>
          {drafts.notice && <Notice>{drafts.notice}</Notice>}
          <p className="muted">
            {drafts.source === "AI" && "These are suggestions. Change anything you like, then add the ones you want."}
            {drafts.source !== "AI" && "Edit or untick anything, then add the ones you want."}
          </p>
          <ul className="drafts">
            {rows.map((row, index) => (
              <li key={index}>
                <input
                  type="checkbox"
                  checked={row.keep}
                  aria-label={`Include step ${index + 1}`}
                  onChange={(e) => setRows(rows.map((r, i) => (i === index ? { ...r, keep: e.currentTarget.checked } : r)))}
                />
                <input
                  value={row.title}
                  maxLength={120}
                  aria-label={`Step ${index + 1} text`}
                  onChange={(e) => setRows(rows.map((r, i) => (i === index ? { ...r, title: e.currentTarget.value } : r)))}
                />
              </li>
            ))}
          </ul>
          <div className="row-actions">
            <button className="btn btn-primary" onClick={accept} disabled={busy}>
              Add selected steps
            </button>
            <button className="btn btn-ghost" onClick={() => setDrafts(undefined)} disabled={busy}>
              Not now
            </button>
          </div>
        </>
      )}
    </div>
  );
}

// ---------------------------------------------------------------- privacy

function PrivacyPanel({ taskId }: { taskId: string }) {
  const privacy = useLoad(() => api.privacy(taskId), [taskId]);
  const circles = useLoad(() => api.circles());
  const [mode, setMode] = useState<ShareMode>("SHARED_ALL");
  const [appearance, setAppearance] = useState<PrivateAppearance>("STATUS_ONLY");
  const [allowed, setAllowed] = useState<string[]>([]);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!privacy.data) return;
    setMode(privacy.data.mode);
    setAppearance(privacy.data.appearance);
    setAllowed(privacy.data.allowedUserIds ?? []);
  }, [privacy.data]);

  const people = new Map<string, string>();
  circles.data?.forEach((c) => c.members.forEach((m) => people.set(m.userId, m.displayName)));
  // Remove the owner: the API lists them too, and they never need to be "selected".
  const { data: me } = useLoad(() => api.me());
  if (me) people.delete(me.id);

  if (people.size === 0 && circles.data) {
    return (
      <div className="card">
        <h2>Who can see this?</h2>
        <p className="muted">Only you, for now. Add people on the Family page to share your goals.</p>
      </div>
    );
  }

  async function save() {
    setError(null);
    setSaved(false);
    await attempt(setError, async () => {
      await api.setPrivacy(taskId, { mode, appearance, allowedUserIds: mode === "SELECTED" ? allowed : [] });
      setSaved(true);
    });
  }

  return (
    <div className="card stack">
      <h2>Who can see this?</h2>
      <ErrorBanner message={error} />
      <div className="radio-group" role="radiogroup" aria-label="Who can see this goal">
        {(
          [
            ["SHARED_ALL", "Everyone in my circles"],
            ["SELECTED", "Only people I pick"],
            ["PRIVATE", "Only me"],
          ] as [ShareMode, string][]
        ).map(([value, label]) => (
          <label key={value} className="radio">
            <input type="radio" name="mode" checked={mode === value} onChange={() => setMode(value)} /> {label}
          </label>
        ))}
      </div>

      {mode === "SELECTED" && (
        <div className="chips" role="group" aria-label="People who can see this goal">
          {[...people.entries()].map(([userId, name]) => (
            <button
              key={userId}
              className={`chip ${allowed.includes(userId) ? "chip-on" : ""}`}
              aria-pressed={allowed.includes(userId)}
              onClick={() => setAllowed(allowed.includes(userId) ? allowed.filter((a) => a !== userId) : [...allowed, userId])}
            >
              {name}
            </button>
          ))}
        </div>
      )}

      {mode !== "SHARED_ALL" && (
        <label>
          Everyone else sees…
          <select value={appearance} onChange={(e) => setAppearance(e.currentTarget.value as PrivateAppearance)}>
            <option value="STATUS_ONLY">a “Private goal” with only its status</option>
            <option value="HIDDEN">nothing at all</option>
          </select>
        </label>
      )}
      <p className="muted">Parents can always see their children's goals.</p>
      <div className="row-actions">
        <button className="btn" onClick={save}>
          Save sharing
        </button>
        {saved && <span className="muted">Saved ✓</span>}
      </div>
    </div>
  );
}
