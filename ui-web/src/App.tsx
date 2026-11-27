import { useEffect } from "preact/hooks";
import { NavLink, matchPath, navigate, usePath } from "./router";
import { OfflineBanner } from "./components";
import { useAuth, useFeatures, useTheme } from "./context";
import FamilyPage from "./pages/FamilyPage";
import GoalDetailPage from "./pages/GoalDetailPage";
import GoalsPage from "./pages/GoalsPage";
import LoginPage from "./pages/LoginPage";
import TimelinePage from "./pages/TimelinePage";
import TodayPage from "./pages/TodayPage";

export default function App() {
  const { user, checking } = useAuth();
  if (checking) return <p className="center muted">Loading…</p>;
  if (!user) return <LoginPage />;
  return <Shell />;
}

function Page() {
  const features = useFeatures();
  const path = usePath();
  const known =
    path === "/" ||
    path === "/goals" ||
    matchPath("/goals/:id", path) !== null ||
    (path === "/timeline" && features.timeline) ||
    (path === "/family" && features.social);
  useEffect(() => {
    if (!known) navigate("/", true);
  }, [known]);
  if (path === "/") return <TodayPage />;
  if (path === "/goals") return <GoalsPage />;
  if (matchPath("/goals/:id", path)) return <GoalDetailPage />;
  if (path === "/timeline" && features.timeline) return <TimelinePage />;
  if (path === "/family" && features.social) return <FamilyPage />;
  return null;
}

function Shell() {
  const { user, signOut } = useAuth();
  const features = useFeatures();
  const { theme, toggle } = useTheme();

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand" aria-label="day-ops">
          <span aria-hidden="true">✔️</span> day-ops
        </div>
        <div className="topbar-actions">
          <button className="btn btn-ghost" onClick={toggle} aria-label="Switch between playful and calm look">
            {theme === "playful" ? "🎈" : "🌿"}
          </button>
          <span className="muted who">{user?.displayName}</span>
          <button className="btn btn-ghost" onClick={signOut}>
            Log out
          </button>
        </div>
      </header>

      <OfflineBanner />

      <main className="content">
        <Page />
      </main>

      <nav className="tabs" aria-label="Main">
        <NavLink to="/" end>
          <span aria-hidden="true">📅</span> Today
        </NavLink>
        <NavLink to="/goals">
          <span aria-hidden="true">🎯</span> Goals
        </NavLink>
        {features.timeline && (
          <NavLink to="/timeline">
            <span aria-hidden="true">🗺️</span> Timeline
          </NavLink>
        )}
        {features.social && (
          <NavLink to="/family">
            <span aria-hidden="true">👨‍👩‍👧</span> Family
          </NavLink>
        )}
      </nav>
    </div>
  );
}
