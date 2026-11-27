import type { FormEvent } from "../lib/form";
import { useState } from "preact/hooks";
import { ErrorBanner } from "../components";
import { useAuth } from "../context";
import { messageOf } from "../lib/useLoad";

export default function LoginPage() {
  const { signIn, signUp } = useAuth();
  const [mode, setMode] = useState<"login" | "register">("login");
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      if (mode === "login") await signIn(username, password);
      else await signUp(username, password, displayName);
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login">
      <div className="card login-card">
        <div className="brand login-brand">
          <span className="brand-mark" aria-hidden="true" />
          day-ops
        </div>
        <h1>Plan your goals, together.</h1>

        <div className="segmented" role="tablist" aria-label="Log in or sign up">
          <button role="tab" aria-selected={mode === "login"} onClick={() => setMode("login")} type="button">
            Log in
          </button>
          <button role="tab" aria-selected={mode === "register"} onClick={() => setMode("register")} type="button">
            Sign up
          </button>
        </div>

        <form onSubmit={submit} className="stack">
          {mode === "register" && (
            <label>
              Your name
              <input value={displayName} onChange={(e) => setDisplayName(e.currentTarget.value)} maxLength={60} required />
            </label>
          )}
          <label>
            Username
            <input
              value={username}
              onChange={(e) => setUsername(e.currentTarget.value)}
              autoCapitalize="none"
              autoComplete="username"
              required
            />
          </label>
          <label>
            {mode === "login" ? "Password (kids: your PIN)" : "Password (at least 8 characters)"}
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.currentTarget.value)}
              autoComplete={mode === "login" ? "current-password" : "new-password"}
              minLength={mode === "register" ? 8 : undefined}
              required
            />
          </label>
          <ErrorBanner message={error} />
          <button className="btn btn-primary" disabled={busy}>
            {busy ? "Please wait…" : mode === "login" ? "Log in" : "Create account"}
          </button>
        </form>
      </div>
    </div>
  );
}
