import { api } from "../api.js";
import { attempt, errorBanner, fill, h, loading } from "../ui.js";

const ROLE_LABEL = { PARENT: "Parent", CHILD: "Child", FRIEND: "Friend" };
const avatar = (name) => h("span", { class: "avatar", "aria-hidden": "true" }, name.charAt(0).toUpperCase());

export function familyPage(app) {
  const root = h("section");
  const adult = app.user.type === "ADULT";
  const s = { circles: null, circleName: "" };
  // One error box, updated in place, so showing an error never rebuilds the forms people are typing in.
  const errorBox = h("div");
  const setError = (m) => errorBox.replaceChildren(...(m ? [errorBanner(m)] : []));

  async function load() {
    await attempt(setError, async () => (s.circles = await api.circles()));
    s.settled = true;
    draw();
  }

  function draw() {
    fill(root, 
      h("h1", null, "Family & friends"),
      h("p", { class: "muted" }, "Add the people you plan with. They keep their own goals, and you choose what you share."),
      errorBox,
      !s.settled && loading("Loading your circles"),
      adult && invitationsPanel(load, setError),
      adult && kidsPanel(load, setError),
      (s.circles || []).map((c) => circleCard(c, app.user.id, load, setError)),
      s.circles && s.circles.length === 0 &&
        h("div", { class: "card empty" }, h("p", null, adult ? "Create a circle to start, or add a child profile above." : "A parent can add you to a circle.")),
      adult &&
        h(
          "form",
          {
            class: "inline-form",
            onsubmit: async (e) => {
              e.preventDefault();
              const name = s.circleName;
              s.circleName = "";
              await attempt(setError, () => api.createCircle(name));
              load();
            },
          },
          h("input", { placeholder: "New circle, e.g. Our family", "aria-label": "New circle name", maxlength: 60, required: true, value: s.circleName, oninput: (e) => (s.circleName = e.target.value) }),
          h("button", { class: "btn" }, "Create circle"),
        ),
    );
  }

  draw();
  load();
  return root;
}

function circleCard(circle, myId, reload, setError) {
  const root = h("div", { class: "card stack" });
  const s = { username: "", role: "FRIEND", note: "" };
  const amParent = circle.members.some((m) => m.userId === myId && m.role === "PARENT");

  async function add(e) {
    e.preventDefault();
    const ok = await attempt(setError, async () => {
      if (s.role === "CHILD") await api.addChildToCircle(circle.id, s.username);
      else await api.invite(circle.id, s.username, s.role);
    });
    if (!ok) return;
    s.note = s.role === "CHILD" ? "" : `Invitation sent to ${s.username}. They join when they accept.`;
    s.username = "";
    s.role === "CHILD" ? reload() : draw();
  }

  function remove(member) {
    const leaving = member.userId === myId;
    if (!confirm(leaving ? `Leave "${circle.name}"?` : `Remove ${member.displayName} from "${circle.name}"?`)) return;
    attempt(setError, () => api.removeMember(circle.id, member.userId)).then(reload);
  }

  function draw() {
    fill(root, 
      h("h2", null, circle.name),
      h(
        "ul",
        { class: "members" },
        circle.members.map((m) =>
          h(
            "li",
            null,
            avatar(m.displayName),
            h("span", null, h("strong", null, m.displayName), m.userId === myId ? " (you)" : "", h("span", { class: "muted" }, ` · ${ROLE_LABEL[m.role]}`)),
            (amParent || m.userId === myId) && h("button", { class: "btn btn-ghost", onclick: () => remove(m) }, m.userId === myId ? "Leave" : "Remove"),
          ),
        ),
      ),
      amParent &&
        h(
          "form",
          { class: "inline-form", onsubmit: add },
          h("input", { placeholder: "Their username", "aria-label": "Username to add", autocapitalize: "none", required: true, value: s.username, oninput: (e) => (s.username = e.target.value) }),
          h(
            "select",
            { "aria-label": "Their role", value: s.role, onchange: (e) => { s.role = e.target.value; draw(); } },
            h("option", { value: "FRIEND" }, "Friend"),
            h("option", { value: "PARENT" }, "Parent"),
            h("option", { value: "CHILD" }, "My child"),
          ),
          h("button", { class: "btn" }, s.role === "CHILD" ? "Add" : "Invite"),
        ),
      s.note && h("p", { class: "muted", role: "status" }, s.note),
    );
  }

  draw();
  return root;
}

function invitationsPanel(reloadCircles, setError) {
  const root = h("div");
  api.invitations().then((list) => draw(list)).catch((e) => setError(e.message));

  function answer(invitation, accept) {
    attempt(setError, () => (accept ? api.acceptInvitation(invitation.id) : api.declineInvitation(invitation.id))).then(reloadCircles);
  }

  function draw(list) {
    if (list.length === 0) return fill(root);
    fill(root, 
      h(
        "div",
        { class: "card stack" },
        h("h2", null, "Invitations"),
        h(
          "ul",
          { class: "members" },
          list.map((i) =>
            h(
              "li",
              null,
              avatar(i.inviterName),
              h("span", null, h("strong", null, i.inviterName), " invited you to ", h("strong", null, i.circleName), h("span", { class: "muted" }, ` · as ${ROLE_LABEL[i.role]}`)),
              h("button", { class: "btn btn-primary", onclick: () => answer(i, true) }, "Join"),
              h("button", { class: "btn btn-ghost", onclick: () => answer(i, false) }, "No thanks"),
            ),
          ),
        ),
      ),
    );
  }
  return root;
}

function kidsPanel(reloadCircles, setError) {
  const root = h("div", { class: "card stack" });
  const s = { children: [], open: false, displayName: "", username: "", pin: "" };
  api.children().then((list) => { s.children = list; draw(); }).catch((e) => setError(e.message));

  async function create(e) {
    e.preventDefault();
    const ok = await attempt(setError, () => api.createChild(s.displayName, s.username, s.pin));
    if (!ok) return;
    Object.assign(s, { displayName: "", username: "", pin: "", open: false });
    s.children = await api.children();
    draw();
    reloadCircles();
  }

  function draw() {
    fill(root, 
      h("div", { class: "row-between" }, h("h2", null, "Kids"), h("button", { class: "btn", onclick: () => { s.open = !s.open; draw(); } }, s.open ? "Close" : "+ Add a child")),
      s.children.length > 0 && h("p", { class: "muted" }, s.children.map((c) => `${c.displayName} (${c.username})`).join(", ")),
      s.open &&
        h(
          "form",
          { class: "stack", onsubmit: create },
          h(
            "div",
            { class: "grid-3" },
            h("label", null, "Their name", h("input", { maxlength: 60, required: true, value: s.displayName, oninput: (e) => (s.displayName = e.target.value) })),
            h("label", null, "Username", h("input", { autocapitalize: "none", required: true, value: s.username, oninput: (e) => (s.username = e.target.value) })),
            h("label", null, "PIN (4–6 digits)", h("input", { inputmode: "numeric", minlength: 4, maxlength: 6, required: true, value: s.pin, oninput: (e) => { e.target.value = e.target.value.replace(/\D/g, ""); s.pin = e.target.value; } })),
          ),
          h("p", { class: "muted" }, "Your child signs in with this username and PIN. They join your circle automatically."),
          h("button", { class: "btn btn-primary" }, "Create profile"),
        ),
    );
  }

  draw();
  return root;
}
