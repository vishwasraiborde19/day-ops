// day-ops UI: plain JavaScript modules, no framework, no build step. Routing is the URL hash (#/goals/42),
// so any static file server works and no server-side fallback is needed.

import { api, getToken, setToken, setUnauthorizedHandler } from "./api.js";
import { familyPage } from "./pages/family.js";
import { goalPage } from "./pages/goal.js";
import { goalsPage } from "./pages/goals.js";
import { loginPage } from "./pages/login.js";
import { timelinePage } from "./pages/timeline.js";
import { todayPage } from "./pages/today.js";
import { fill, h, icon } from "./ui.js";

const app = { user: null, features: { ai: true, social: true, timeline: true } };
const root = document.getElementById("app");

// ---------- theme: follows the device until the person picks one ----------

const THEME_KEY = "dayops.theme";
const systemTheme = () => (matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light");

function savedTheme() {
  try {
    const v = localStorage.getItem(THEME_KEY);
    return v === "light" || v === "dark" ? v : null;
  } catch {
    return null;
  }
}

let theme = savedTheme() ?? systemTheme();
document.documentElement.dataset.theme = theme;

function toggleTheme() {
  theme = theme === "dark" ? "light" : "dark";
  document.documentElement.dataset.theme = theme;
  try {
    localStorage.setItem(THEME_KEY, theme);
  } catch {
    /* ignore */
  }
}

// ---------- routes ----------

function match(path) {
  if (path === "/") return () => todayPage(app);
  if (path === "/goals") return () => goalsPage(app);
  const goal = path.match(/^\/goals\/([^/]+)$/);
  if (goal) return () => goalPage(app, goal[1]);
  if (path === "/timeline" && app.features.timeline) return () => timelinePage(app);
  if (path === "/family" && app.features.social) return () => familyPage(app);
  return null;
}

const currentPath = () => location.hash.replace(/^#/, "") || "/";

// ---------- shell ----------

function showShell() {
  const content = h("main", { class: "content" });
  const links = [
    ["/", "today", "Today"],
    ["/goals", "goals", "Goals"],
    app.features.timeline && ["/timeline", "timeline", "Timeline"],
    app.features.social && ["/family", "family", "Family"],
  ].filter(Boolean);

  const nav = h(
    "nav",
    { class: "nav", "aria-label": "Main" },
    links.map(([to, iconName, label]) => h("a", { href: `#${to}`, "data-to": to }, icon(iconName), h("span", null, label))),
  );

  const themeButton = h("button", { class: "btn-icon", onclick: () => { toggleTheme(); drawThemeButton(); } });
  const drawThemeButton = () => {
    themeButton.setAttribute("aria-label", theme === "dark" ? "Switch to light theme" : "Switch to dark theme");
    themeButton.replaceChildren(icon(theme === "dark" ? "sun" : "moon"));
  };
  drawThemeButton();

  fill(root, 
    h(
      "div",
      { class: "shell" },
      h(
        "aside",
        { class: "sidebar" },
        h("div", { class: "brand", "aria-label": "day-ops" }, h("span", { class: "brand-mark", "aria-hidden": "true" }), "day-ops"),
        nav,
        h(
          "div",
          { class: "sidebar-foot" },
          h("span", { class: "who" }, app.user.displayName),
          themeButton,
          h("button", { class: "btn-icon", "aria-label": "Log out", onclick: signOut }, icon("logout")),
        ),
      ),
      h("div", { class: "main" }, content),
    ),
  );

  function render() {
    const page = match(currentPath());
    if (!page) {
      location.hash = "#/";
      return;
    }
    const path = currentPath();
    nav.querySelectorAll("a").forEach((a) => {
      const to = a.dataset.to;
      const active = to === "/" ? path === "/" : path === to || path.startsWith(`${to}/`);
      a.classList.toggle("active", active);
      if (active) a.setAttribute("aria-current", "page");
      else a.removeAttribute("aria-current");
    });
    fill(content, page());
    window.scrollTo(0, 0);
  }

  window.onhashchange = render;
  render();
}

function showLogin() {
  window.onhashchange = null;
  fill(root, 
    loginPage((user) => {
      app.user = user;
      showShell();
    }),
  );
}

function signOut() {
  setToken(null);
  app.user = null;
  location.hash = "";
  showLogin();
}

// ---------- start ----------

async function start() {
  setUnauthorizedHandler(signOut);
  try {
    app.features = await api.features();
  } catch {
    /* keep the defaults so the app still renders */
  }
  if (getToken()) {
    try {
      app.user = await api.me();
    } catch {
      setToken(null);
    }
  }
  if (app.user) showShell();
  else showLogin();
}

start();
