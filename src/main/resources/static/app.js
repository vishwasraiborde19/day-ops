// learning-hub UI: plain JavaScript, no framework, no build step.
// All user text goes in through textContent / attributes (never innerHTML), so it cannot inject markup.

import { previewFor } from "./preview.js";

const TOKEN_KEY = "learninghub.token";
const REF_TYPES = ["VIDEO", "BOOK", "ARTICLE", "LINK"];
// How sure the learner is about a topic. Red means "revise this".
const CONFIDENCE = [
  ["RED", "Red", "Need to revise"],
  ["AMBER", "Amber", "Getting there"],
  ["GREEN", "Green", "Confident"],
];
const confidenceHint = (value) => CONFIDENCE.find((c) => c[0] === value)?.[2];

const state = {
  token: read(),
  signUp: false,
  tree: [],
  selected: null, // topic id
  detail: null, // draft of the selected topic's detail
  adding: null, // "root" | parent topic id | null
  revise: false, // show only topics rated red
  saved: false,
  error: "",
};

function read() {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}
function setToken(t) {
  state.token = t;
  try {
    t ? localStorage.setItem(TOKEN_KEY, t) : localStorage.removeItem(TOKEN_KEY);
  } catch {
    /* storage unavailable: the session just will not survive a reload */
  }
}

// ---------- API ----------

async function call(method, path, body) {
  const res = await fetch(path, {
    method,
    headers: {
      ...(body !== undefined ? { "Content-Type": "application/json" } : {}),
      ...(state.token ? { Authorization: `Bearer ${state.token}` } : {}),
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  if (res.status === 401 && state.token) {
    signOut();
    throw new Error("Please log in again");
  }
  if (!res.ok) {
    let message = res.statusText;
    try {
      const j = await res.json();
      message = j.message || j.error || message;
    } catch {
      /* no JSON body */
    }
    throw new Error(message || "Something went wrong");
  }
  return res.status === 204 ? null : res.json();
}

const api = {
  register: (b) => call("POST", "/api/users/register", b),
  login: (b) => call("POST", "/api/users/login", b),
  tree: () => call("GET", "/api/learning/topics"),
  addTopic: (title, parentId) => call("POST", "/api/learning/topics", { title, parentId }),
  rate: (id, confidence) => call("PUT", `/api/learning/topics/${id}/confidence`, { confidence }),
  reorder: (parentId, ids) => call("PUT", "/api/learning/topics/order", { parentId, ids }),
  deleteTopic: (id) => call("DELETE", `/api/learning/topics/${id}`),
  complete: (id) => call("POST", `/api/learning/topics/${id}/complete`),
  detail: (id) => call("GET", `/api/learning/topics/${id}/detail`),
  saveDetail: (id, d) => call("PUT", `/api/learning/topics/${id}/detail`, d),
};

// ---------- tiny DOM helper ----------

function h(tag, props, ...kids) {
  const el = document.createElement(tag);
  let value;
  for (const [k, v] of Object.entries(props || {})) {
    if (v == null || v === false) continue;
    if (k.startsWith("on")) el.addEventListener(k.slice(2), v);
    else if (k === "class") el.className = v;
    else if (k === "value") value = v; // set after children so <select> finds its option
    else el.setAttribute(k, v === true ? "" : v);
  }
  for (const kid of kids.flat()) {
    if (kid != null && kid !== false) el.append(kid);
  }
  if (value !== undefined) el.value = value;
  return el;
}

function render() {
  const app = document.getElementById("app");
  app.replaceChildren(state.token ? learnView() : authView());
  const focus = app.querySelector("[data-focus]");
  if (focus) focus.focus();
}

function fail(e) {
  state.error = e.message || "Something went wrong";
  render();
}

// ---------- login / sign-up ----------

function authView() {
  const f = {};
  const field = (label, name, attrs) =>
    h("label", null, label, (f[name] = h("input", { name, ...attrs })));

  const form = h(
    "form",
    {
      class: "card",
      onsubmit: async (e) => {
        e.preventDefault();
        state.error = "";
        try {
          const creds = { username: f.username.value, password: f.password.value };
          if (state.signUp) {
            await api.register({ ...creds, email: f.email.value, contact: f.contact.value });
          }
          setToken((await api.login(creds)).token);
          await openApp();
        } catch (err) {
          fail(err);
        }
      },
    },
    h("h1", null, "learning-hub"),
    h("p", { class: "muted" }, state.signUp ? "Create your account" : "Log in to keep learning"),
    field("Username", "username", { autocomplete: "username", required: true, "data-focus": true }),
    field("Password", "password", {
      type: "password",
      required: true,
      autocomplete: state.signUp ? "new-password" : "current-password",
      minlength: state.signUp ? 8 : null,
    }),
    state.signUp && field("Email", "email", { type: "email", required: true }),
    state.signUp && field("Contact (optional)", "contact", {}),
    state.error && h("p", { role: "alert", class: "error" }, state.error),
    h("button", { class: "primary" }, state.signUp ? "Sign up" : "Log in"),
    h(
      "button",
      {
        type: "button",
        class: "link",
        onclick: () => {
          state.signUp = !state.signUp;
          state.error = "";
          render();
        },
      },
      state.signUp ? "I already have an account" : "Sign up",
    ),
  );
  return h("main", { class: "auth" }, form);
}

// ---------- learning screen ----------

function find(nodes, id) {
  for (const n of nodes) {
    if (n.id === id) return n;
    const c = find(n.children, id);
    if (c) return c;
  }
  return undefined;
}

async function openApp() {
  state.tree = await api.tree();
  render();
}

function signOut() {
  setToken(null);
  Object.assign(state, { tree: [], selected: null, detail: null, adding: null, error: "" });
  render();
}

async function run(fn) {
  state.error = "";
  try {
    await fn();
  } catch (e) {
    state.error = e.message || "Something went wrong";
  }
  render();
}

async function select(id) {
  state.selected = id;
  state.detail = null;
  state.saved = false;
  render();
  await run(async () => {
    state.detail = await api.detail(id);
  });
}

/** Saves the learner's own confidence rating for a topic (null clears it). */
function rate(topic, value) {
  return run(async () => {
    await api.rate(topic.id, value);
    state.tree = await api.tree();
  });
}

function learnView() {
  const topic = find(state.tree, state.selected);
  const all = state.tree.flatMap((t) => [t, ...t.children]);
  const done = all.filter((t) => t.status === "DONE").length;

  return h(
    "div",
    { class: "learn" },
    h(
      "header",
      { class: "top" },
      h("strong", null, "learning-hub"),
      h(
        "div",
        { class: "progress", role: "img", "aria-label": `${done} of ${all.length} topics completed` },
        h("div", { style: `width:${all.length ? (done / all.length) * 100 : 0}%` }),
      ),
      h("span", { class: "muted" }, `${done}/${all.length} done`),
      h("button", { class: "link", onclick: signOut }, "Log out"),
    ),
    state.error && h("p", { role: "alert", class: "error banner" }, state.error),
    h(
      "div",
      { class: "panes" },
      topicList(),
      topic
        ? [centerPane(topic), sidePane(topic)]
        : h("section", { class: "empty muted" }, "Pick a topic on the left, or add your first one."),
    ),
  );
}

function topicList() {
  const addForm = (placeholder, parentId) =>
    h(
      "form",
      {
        class: "add",
        onsubmit: (e) => {
          e.preventDefault();
          const title = e.currentTarget.elements.title.value.trim();
          state.adding = null;
          if (!title) return render();
          run(async () => {
            await api.addTopic(title, parentId);
            state.tree = await api.tree();
          });
        },
      },
      h("input", { name: "title", placeholder, maxlength: 200, "data-focus": true, "aria-label": placeholder }),
      h("button", { class: "primary small" }, "Add"),
      h("button", { type: "button", class: "link", onclick: () => { state.adding = null; render(); } }, "Cancel"),
    );

  /** Swaps a topic with its neighbour and saves the new order for that level (position = index in the list). */
  const move = (siblings, index, direction, parentId) => {
    const ids = siblings.map((s) => s.id);
    const target = index + direction;
    if (target < 0 || target >= ids.length) return;
    [ids[index], ids[target]] = [ids[target], ids[index]];
    run(async () => {
      state.tree = await api.reorder(parentId, ids);
    });
  };

  // The index shown to the person: "2" for a topic, "2.1" for its first sub-topic. Taken from the full tree, so the
  // numbers stay the same while the "Revise" filter hides other topics.
  const labels = new Map();
  state.tree.forEach((t, i) => {
    labels.set(t.id, String(i + 1));
    t.children.forEach((c, j) => labels.set(c.id, `${i + 1}.${j + 1}`));
  });

  const row = (t, sub, siblings, index, parentId, label) =>
    h(
      "li",
      null,
      h(
        "div",
        { class: `row${sub ? " sub" : ""}${state.selected === t.id ? " active" : ""}` },
        h(
          "button",
          { class: "row-main", onclick: () => select(t.id) },
          h("span", { class: "index" }, label),
          h("span", { class: `dot${t.status === "DONE" ? " done" : ""}`, "aria-hidden": "true" }),
          h("span", { class: t.status === "DONE" ? "struck" : "" }, t.title),
          t.status === "DONE" && h("span", { class: "sr" }, " (completed)"),
          t.confidence && h("span", { class: `rag rag-${t.confidence.toLowerCase()}`, title: confidenceHint(t.confidence) }, t.confidence[0]),
          t.confidence && h("span", { class: "sr" }, ` (confidence: ${t.confidence.toLowerCase()})`),
        ),
        // Moving is only offered on the full list: in the "Revise" view the neighbours are hidden.
        !state.revise && h("button", { class: "icon-btn", "aria-label": `Move ${t.title} up`, disabled: index === 0, onclick: () => move(siblings, index, -1, parentId) }, "↑"),
        !state.revise && h("button", { class: "icon-btn", "aria-label": `Move ${t.title} down`, disabled: index === siblings.length - 1, onclick: () => move(siblings, index, 1, parentId) }, "↓"),
        !sub &&
          h(
            "button",
            {
              class: "icon-btn",
              "aria-label": `Add sub-topic to ${t.title}`,
              onclick: () => { state.adding = t.id; render(); },
            },
            "+",
          ),
        h(
          "button",
          {
            class: "icon-btn",
            "aria-label": `Delete ${t.title}`,
            onclick: () => {
              const extra = t.children.length ? " and its sub-topics" : "";
              if (!confirm(`Delete "${t.title}"${extra}?`)) return;
              run(async () => {
                if (state.selected === t.id || t.children.some((c) => c.id === state.selected)) {
                  state.selected = null;
                  state.detail = null;
                }
                await api.deleteTopic(t.id);
                state.tree = await api.tree();
              });
            },
          },
          "×",
        ),
      ),
      (t.children.length > 0 || state.adding === t.id) &&
        h(
          "ul",
          null,
          t.children.map((c, i) => row(c, true, t.children, i, t.id, labels.get(c.id))),
          state.adding === t.id && h("li", null, addForm("Sub-topic name", t.id)),
        ),
    );

  const flat = state.tree.flatMap((t) => [t, ...t.children]);
  const count = (level) => flat.filter((t) => t.confidence === level).length;
  const isRed = (t) => t.confidence === "RED";
  const shown = state.revise
    ? state.tree.map((t) => ({ ...t, children: t.children.filter(isRed) })).filter((t) => isRed(t) || t.children.length > 0)
    : state.tree;

  return h(
    "nav",
    { class: "list", "aria-label": "Topics" },
    flat.length > 0 &&
      h(
        "div",
        { class: "revise" },
        h(
          "button",
          { class: `chip${state.revise ? " chip-on" : ""}`, "aria-pressed": state.revise, onclick: () => { state.revise = !state.revise; render(); } },
          `Revise: ${count("RED")} red`,
        ),
        h("span", { class: "muted" }, `${count("AMBER")} amber · ${count("GREEN")} green`),
      ),
    state.revise && shown.length === 0 && h("p", { class: "muted" }, "Nothing in red. Nice work."),
    h("ul", null, shown.map((t, i) => row(t, false, shown, i, undefined, labels.get(t.id)))),
    state.adding === "root"
      ? addForm("Topic name", undefined)
      : h("button", { class: "add-topic", onclick: () => { state.adding = "root"; render(); } }, "+ Add topic"),
  );
}

const TYPE_LABEL = { VIDEO: "Video", BOOK: "Book", ARTICLE: "Article", LINK: "Link" };

function openLink(url, label) {
  return h("a", { class: "open-link", href: url, target: "_blank", rel: "noopener noreferrer" }, label);
}

/** The resource area: a player for videos we can embed, otherwise a card. Chosen by ref type, see preview.js. */
function viewer(d) {
  const view = d && previewFor(d.refType, d.url);
  if (!view) {
    return h("div", { class: "viewer" }, h("p", { class: "muted" }, "No resource yet. Add a video, book or link on the right."));
  }
  const title = d.resourceTitle || view.host;
  const caption = h("p", { class: "res-caption" }, title, " · ", openLink(d.url, "Open in new tab"));

  if (view.kind === "youtube" || view.kind === "vimeo") {
    return h(
      "div",
      { class: "viewer media" },
      h("iframe", {
        class: "player",
        src: view.src,
        title,
        loading: "lazy",
        allow: "encrypted-media; picture-in-picture; fullscreen",
        allowfullscreen: true,
        referrerpolicy: "strict-origin-when-cross-origin",
      }),
      caption,
    );
  }
  if (view.kind === "video") {
    return h(
      "div",
      { class: "viewer media" },
      h("video", { class: "player", src: view.src, controls: true, preload: "metadata" }),
      caption,
    );
  }
  return h(
    "div",
    { class: "viewer" },
    h("span", { class: "tag" }, TYPE_LABEL[d.refType] || "Link"),
    h("p", { class: "res-title" }, title),
    h("p", { class: "muted res-host" }, view.host),
    h("a", { class: "primary as-link", href: d.url, target: "_blank", rel: "noopener noreferrer" }, "Open resource"),
    d.refType === "VIDEO" && h("p", { class: "muted hint" }, "This site can't be played here, so it opens in a new tab."),
  );
}

function centerPane(topic) {
  const d = state.detail;
  return h(
    "section",
    { class: "center" },
    h("h2", null, topic.title),
    viewer(d),
    h(
      "div",
      { class: "confidence", role: "group", "aria-label": "How confident are you?" },
      h("span", { class: "conf-title" }, "How confident are you?"),
      CONFIDENCE.map(([value, name, hint]) =>
        h(
          "button",
          {
            type: "button",
            class: `conf-btn rag-${value.toLowerCase()}${topic.confidence === value ? " on" : ""}`,
            "aria-pressed": topic.confidence === value,
            title: hint,
            onclick: () => rate(topic, value),
          },
          name,
        ),
      ),
      topic.confidence && h("button", { type: "button", class: "link", onclick: () => rate(topic, null) }, "Clear"),
    ),
    h("p", { class: "muted" }, topic.confidence ? confidenceHint(topic.confidence) : "Rate yourself, so you know what to revise."),
    h(
      "label",
      { class: "notes" },
      "Notes",
      h("textarea", {
        rows: 8,
        maxlength: 10000,
        value: (d && d.note) || "",
        disabled: !d,
        oninput: (e) => { d.note = e.target.value || null; state.saved = false; },
      }),
    ),
    topic.status === "DONE"
      ? h("p", { class: "done-msg" }, `Completed on ${topic.completedOn}`)
      : h(
          "button",
          {
            class: "primary",
            onclick: () => run(async () => {
              await api.complete(topic.id);
              state.tree = await api.tree();
            }),
          },
          "Topic completed",
        ),
  );
}

function sidePane(topic) {
  const d = state.detail;
  const text = (label, key, attrs) =>
    h("label", null, label, h("input", {
      ...attrs,
      value: (d && d[key]) || "",
      disabled: !d,
      oninput: (e) => { d[key] = e.target.value || null; state.saved = false; },
    }));

  return h(
    "form",
    {
      class: "side",
      onsubmit: (e) => {
        e.preventDefault();
        run(async () => {
          state.detail = await api.saveDetail(topic.id, d);
          state.saved = true;
        });
      },
    },
    h("label", null, "Topic", h("input", { value: topic.title, readonly: true })),
    h(
      "label",
      null,
      "Ref type",
      h(
        "select",
        {
          value: (d && d.refType) || "",
          disabled: !d,
          onchange: (e) => { d.refType = e.target.value || null; state.saved = false; },
        },
        h("option", { value: "" }, "Choose…"),
        REF_TYPES.map((r) => h("option", { value: r }, r.charAt(0) + r.slice(1).toLowerCase())),
      ),
    ),
    text("Resource name", "resourceTitle", { maxlength: 200 }),
    text("Link", "url", { type: "url", placeholder: "https://…", maxlength: 2000 }),
    h("label", null, "Completion date", h("input", { value: topic.completedOn || "Not completed yet", readonly: true })),
    text("Reminder", "remindOn", { type: "date" }),
    h("button", { class: "primary", disabled: !d }, "Save"),
    state.saved && h("p", { class: "muted", role: "status" }, "Saved"),
  );
}

// ---------- start ----------

if (state.token) {
  openApp().catch(() => { /* a 401 already signed out and rendered */ });
} else {
  render();
}
