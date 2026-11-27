import { useEffect } from "preact/hooks";
import { NavLink, matchPath, navigate, usePath } from "./router";
import { OfflineBanner } from "./components";
import { useAuth, useFeatures, useTheme } from "./context";
import { Icon } from "./icons";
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
      <aside className="sidebar">
        <div className="brand" aria-label="day-ops">
          <span className="brand-mark" aria-hidden="true" />
          day-ops
        </div>

        <nav className="nav" aria-label="Main">
          <NavLink to="/" end>
            <Icon name="today" />
            <span>Today</span>
          </NavLink>
          <NavLink to="/goals">
            <Icon name="goals" />
            <span>Goals</span>
          </NavLink>
          {features.timeline && (
            <NavLink to="/timeline">
              <Icon name="timeline" />
              <span>Timeline</span>
            </NavLink>
          )}
          {features.social && (
            <NavLink to="/family">
              <Icon name="family" />
              <span>Family</span>
            </NavLink>
          )}
        </nav>

        <div className="sidebar-foot">
          <span className="who">{user?.displayName}</span>
          <button
            className="btn-icon"
            onClick={toggle}
            aria-label={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
          >
            <Icon name={theme === "dark" ? "sun" : "moon"} />
          </button>
          <button className="btn-icon" onClick={signOut} aria-label="Log out">
            <Icon name="logout" />
          </button>
        </div>
      </aside>

      <div className="main">
        <OfflineBanner />
        <main className="content">
          <Page />
        </main>
      </div>
    </div>
  );
}
