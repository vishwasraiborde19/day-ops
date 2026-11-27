import { useEffect, useState } from "preact/hooks";
import { Link } from "../router";
import { api, subscribeSynced } from "../api/client";
import { ErrorBanner, Loading, Toast, useToast } from "../components";
import { messageOf, useLoad } from "../lib/useLoad";

const BUDGETS: { label: string; value: number | undefined }[] = [
  { label: "Any time", value: undefined },
  { label: "30 min", value: 30 },
  { label: "1 hour", value: 60 },
  { label: "2 hours", value: 120 },
];

export default function TodayPage() {
  const [minutes, setMinutes] = useState<number | undefined>(undefined);
  const today = useLoad(() => api.today(minutes), [minutes]);
  const { toast, show } = useToast();
  const [error, setError] = useState<string | null>(null);
  const [busyStep, setBusyStep] = useState<string | null>(null);
  /** Steps ticked off while offline: hidden here until they have been sent. */
  const [queued, setQueued] = useState<string[]>([]);

  // When queued ticks reach the server, show the real picture again.
  useEffect(
    () =>
      subscribeSynced(() => {
        setQueued([]);
        today.reload();
      }),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  async function finish(taskId: string, stepId: string) {
    setBusyStep(stepId);
    setError(null);
    try {
      if ((await api.completeStepOrQueue(taskId, stepId)) === "queued") {
        setQueued((q) => [...q, stepId]);
        show("Saved on this device. It will be sent when you're back online. ⭐");
        return;
      }
      show("Nice work! ⭐");
      today.reload();
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setBusyStep(null);
    }
  }

  return (
    <section>
      <h1>Today</h1>
      <p className="muted">A few small steps, picked for you.</p>

      <div className="chips" role="group" aria-label="How much time do you have?">
        {BUDGETS.map((budget) => (
          <button
            key={budget.label}
            className={`chip ${minutes === budget.value ? "chip-on" : ""}`}
            aria-pressed={minutes === budget.value}
            onClick={() => setMinutes(budget.value)}
          >
            {budget.label}
          </button>
        ))}
      </div>

      <ErrorBanner message={error ?? today.error} />
      {today.loading && !today.data && <Loading what="Picking your steps" />}

      {today.data && today.data.filter((item) => !queued.includes(item.stepId)).length === 0 && (
        <div className="card empty">
          <div className="empty-icon" aria-hidden="true">
            🎉
          </div>
          <p>
            Nothing to do right now. <Link to="/goals">Add a goal</Link> or add steps to one you have.
          </p>
        </div>
      )}

      <ul className="cards">
        {today.data?.filter((item) => !queued.includes(item.stepId)).map((item) => (
          <li key={item.stepId} className="card today-card">
            <div>
              <span className="chip-static">{item.categoryName}</span>
              <h3>{item.stepTitle}</h3>
              <p className="muted">
                <Link to={`/goals/${item.taskId}`}>{item.taskTitle}</Link>
                {item.estimateMinutes ? ` · about ${item.estimateMinutes} min` : ""}
              </p>
            </div>
            <button
              className="btn btn-primary btn-round"
              disabled={busyStep === item.stepId}
              onClick={() => finish(item.taskId, item.stepId)}
              aria-label={`Mark done: ${item.stepTitle}`}
            >
              ✓ Done
            </button>
          </li>
        ))}
      </ul>
      <Toast message={toast} />
    </section>
  );
}
