import { api, setToken } from "../api.js";
import { errorBanner, fill, h } from "../ui.js";

/** Log in or sign up. `onSignedIn(user)` is called once there is a token. */
export function loginPage(onSignedIn) {
  const root = h("div", { class: "login" });
  const s = { register: false, error: "", busy: false };
  const f = {};

  function draw() {
    const field = (label, name, attrs) => h("label", null, label, (f[name] = h("input", { name, ...attrs })));
    const tab = (register, text) =>
      h(
        "button",
        {
          type: "button",
          role: "tab",
          "aria-selected": s.register === register,
          onclick: () => {
            s.register = register;
            s.error = "";
            draw();
          },
        },
        text,
      );

    fill(root, 
      h(
        "div",
        { class: "card login-card" },
        h("div", { class: "brand login-brand" }, h("span", { class: "brand-mark", "aria-hidden": "true" }), "day-ops"),
        h("h1", null, "Plan your goals, together."),
        h("div", { class: "segmented", role: "tablist", "aria-label": "Log in or sign up" }, tab(false, "Log in"), tab(true, "Sign up")),
        h(
          "form",
          { class: "stack", onsubmit: submit },
          s.register && field("Your name", "displayName", { maxlength: 60, required: true }),
          field("Username", "username", { autocapitalize: "none", autocomplete: "username", required: true, "data-focus": true }),
          field(s.register ? "Password (at least 8 characters)" : "Password (kids: your PIN)", "password", {
            type: "password",
            autocomplete: s.register ? "new-password" : "current-password",
            minlength: s.register ? 8 : null,
            required: true,
          }),
          errorBanner(s.error),
          h("button", { class: "btn btn-primary", disabled: s.busy }, s.busy ? "Please wait…" : s.register ? "Create account" : "Log in"),
        ),
      ),
    );
    root.querySelector("[data-focus]")?.focus();
  }

  async function submit(event) {
    event.preventDefault();
    const [username, password] = [f.username.value, f.password.value];
    s.busy = true;
    s.error = "";
    try {
      const result = s.register
        ? await api.register(username, password, f.displayName.value)
        : await api.login(username, password);
      setToken(result.token);
      onSignedIn(result.user);
    } catch (e) {
      s.error = e.message;
      s.busy = false;
      draw();
    }
  }

  draw();
  return root;
}
