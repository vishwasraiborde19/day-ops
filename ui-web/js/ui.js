// Small shared helpers: DOM builder, icons, progress bar, status badge, banners, toast.
// All user text goes in as text nodes or attributes, never as HTML, so it cannot inject markup.

/** h("div", {class: "x", onclick: fn}, child, "text", [more children]) -> Element */
export function h(tag, props, ...kids) {
  const el = document.createElement(tag);
  let value;
  for (const [key, v] of Object.entries(props || {})) {
    if (v == null || v === false) continue;
    if (key.startsWith("on")) el.addEventListener(key.slice(2), v);
    else if (key === "class") el.className = v;
    else if (key === "value") value = v; // set after children so <select> finds its option
    else if (key === "checked") el.checked = true;
    else el.setAttribute(key, v === true ? "" : v);
  }
  for (const kid of kids.flat(Infinity)) {
    if (kid != null && kid !== false) el.append(kid);
  }
  if (value !== undefined) el.value = value;
  return el;
}

/** Replaces everything inside `parent`. Like h(): false, null and undefined are skipped, arrays are flattened. */
export function fill(parent, ...kids) {
  parent.replaceChildren(...kids.flat(Infinity).filter((kid) => kid != null && kid !== false));
}

// ---------- icons (24px grid, 1.75 stroke). Constant markup written here, never user input. ----------

const ICONS = {
  today: '<rect x="3.5" y="5" width="17" height="15" rx="2.5"/><path d="M3.5 10h17M8 3v4M16 3v4M9 15l2 2 4-4"/>',
  goals: '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="4.5"/><circle cx="12" cy="12" r="0.8"/>',
  timeline: '<path d="M4 6.5h9M8 12h12M6 17.5h8"/>',
  family:
    '<circle cx="9" cy="8" r="3.4"/><path d="M2.8 19.5c0-3.4 2.8-5.6 6.2-5.6s6.2 2.2 6.2 5.6"/>' +
    '<path d="M16 4.8a3.4 3.4 0 010 6.4M18.3 14.2c1.8.7 2.9 2.4 2.9 5.3"/>',
  sun:
    '<circle cx="12" cy="12" r="4"/>' +
    '<path d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4"/>',
  moon: '<path d="M20 14.5A8.5 8.5 0 019.5 4a8.5 8.5 0 1010.5 10.5z"/>',
  logout: '<path d="M9 4H5.5A1.5 1.5 0 004 5.5v13A1.5 1.5 0 005.5 20H9M15 8l4 4-4 4M19 12H9"/>',
  "on-track": '<circle cx="12" cy="12" r="8.5"/><path d="M8.3 12.4l2.5 2.5 4.9-5.2"/>',
  "at-risk": '<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5V12l3 1.8"/>',
  behind: '<path d="M5.5 20.5V4M5.5 4.5h12l-2.6 4 2.6 4h-12"/>',
  done: '<path d="M3.5 12.8l4.2 4.2L14 9.5M11 16.5l.5.5L20.5 8"/>',
};

export function icon(name, size = 18) {
  const t = document.createElement("template");
  t.innerHTML =
    `<svg class="icon" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" ` +
    `stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">${ICONS[name]}</svg>`;
  return t.content.firstChild;
}

// ---------- status: always an icon AND a label, never colour alone ----------

export const STATUS_ICON = { ON_TRACK: "on-track", AT_RISK: "at-risk", BEHIND: "behind", DONE: "done" };
export const STATUS_CLASS = {
  ON_TRACK: "status-on-track",
  AT_RISK: "status-at-risk",
  BEHIND: "status-behind",
  DONE: "status-done",
};

export const percent = (value) => `${Math.round(value * 100)}%`;

export function statusBadge(status, label) {
  return h("span", { class: `badge ${STATUS_CLASS[status]}` }, icon(STATUS_ICON[status], 14), " ", label);
}

export function progressBar(value, label = "Progress") {
  return h(
    "div",
    {
      class: "progress",
      role: "progressbar",
      "aria-valuemin": 0,
      "aria-valuemax": 100,
      "aria-valuenow": Math.round(value * 100),
      "aria-label": label,
    },
    h("div", { class: "progress-fill", style: `width:${percent(value)}` }),
  );
}

// ---------- messages ----------

export const errorBanner = (message) => message && h("div", { class: "banner banner-error", role: "alert" }, message);
export const infoBanner = (...kids) => h("div", { class: "banner banner-info", role: "status" }, ...kids);
export const loading = (what = "Loading") => h("p", { class: "muted", role: "status" }, `${what}…`);

let toastTimer;
export function toast(message) {
  document.querySelector(".toast")?.remove();
  clearTimeout(toastTimer);
  const el = h("div", { class: "toast", role: "status", "aria-live": "polite" }, message);
  document.body.append(el);
  toastTimer = setTimeout(() => el.remove(), 2500);
}

/** Runs something the user asked for; shows a friendly error if it fails. Returns true on success. */
export async function attempt(setError, action) {
  setError("");
  try {
    await action();
    return true;
  } catch (e) {
    setError(e instanceof Error ? e.message : "Something went wrong. Please try again.");
    return false;
  }
}
