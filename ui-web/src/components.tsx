import type { ComponentChildren } from "preact";
import { useEffect, useState } from "preact/hooks";
import { pendingChanges, subscribeCached, subscribeSynced, syncOffline } from "./api/client";
import type { GoalStatus } from "./api/types";
import { Icon } from "./icons";
import { STATUS_CLASS, STATUS_ICON, percent } from "./lib/status";

export function ErrorBanner({ message }: { message: string | null | undefined }) {
  if (!message) return null;
  return (
    <div className="banner banner-error" role="alert">
      {message}
    </div>
  );
}

export function Notice({ children }: { children: ComponentChildren }) {
  return (
    <div className="banner banner-info" role="status">
      {children}
    </div>
  );
}

export function Loading({ what = "Loading" }: { what?: string }) {
  return (
    <p className="muted" role="status">
      {what}…
    </p>
  );
}

export function ProgressBar({ value, label }: { value: number; label?: string }) {
  return (
    <div
      className="progress"
      role="progressbar"
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(value * 100)}
      aria-label={label ?? "Progress"}
    >
      <div className="progress-fill" style={{ width: percent(value) }} />
    </div>
  );
}

export function StatusBadge({ status, label }: { status: GoalStatus; label: string }) {
  return (
    <span className={`badge ${STATUS_CLASS[status]}`}>
      <Icon name={STATUS_ICON[status]} size={14} /> {label}
    </span>
  );
}

/** Shows a short message for a few seconds (e.g. "Nice work!"). */
export function useToast(): { toast: string | null; show: (message: string) => void } {
  const [toast, setToast] = useState<string | null>(null);
  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(null), 2500);
    return () => clearTimeout(timer);
  }, [toast]);
  return { toast, show: setToast };
}

export function Toast({ message }: { message: string | null }) {
  if (!message) return null;
  return (
    <div className="toast" role="status" aria-live="polite">
      {message}
    </div>
  );
}

/**
 * Banners for flaky connections: offline, showing a saved view instead of fresh data, and changes that are
 * waiting to be sent. The app shell itself loads from the service worker.
 */
export function OfflineBanner() {
  const [online, setOnline] = useState(navigator.onLine);
  const [savedAt, setSavedAt] = useState<number | null>(null);
  const [waiting, setWaiting] = useState(pendingChanges());

  useEffect(() => {
    const up = () => {
      setOnline(true);
      void syncOffline().finally(() => setWaiting(pendingChanges()));
    };
    const down = () => setOnline(false);
    window.addEventListener("online", up);
    window.addEventListener("offline", down);
    const stopCached = subscribeCached(setSavedAt);
    const stopSynced = subscribeSynced(() => setWaiting(pendingChanges()));
    // Picks up steps queued by the Today page while offline.
    const poll = window.setInterval(() => setWaiting(pendingChanges()), 2000);
    return () => {
      window.removeEventListener("online", up);
      window.removeEventListener("offline", down);
      stopCached();
      stopSynced();
      window.clearInterval(poll);
    };
  }, []);

  return (
    <>
      {!online && (
        <div className="banner banner-warn" role="status">
          You're offline. You can still tick off steps; they'll be sent when you're back.
        </div>
      )}
      {savedAt !== null && (
        <div className="banner banner-info" role="status">
          Showing what you saw at {new Date(savedAt).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}.
        </div>
      )}
      {waiting > 0 && (
        <div className="banner banner-info" role="status">
          {waiting === 1 ? "1 change is" : `${waiting} changes are`} waiting to be sent.
        </div>
      )}
    </>
  );
}
