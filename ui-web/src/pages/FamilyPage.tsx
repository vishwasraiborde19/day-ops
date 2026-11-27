import type { FormEvent } from "../lib/form";
import { useState } from "preact/hooks";
import { api } from "../api/client";
import type { Circle, CircleRole, Invitation } from "../api/types";
import { ErrorBanner, Loading } from "../components";
import { useAuth } from "../context";
import { attempt, useLoad } from "../lib/useLoad";

const ROLE_LABEL: Record<CircleRole, string> = { PARENT: "Parent", CHILD: "Child", FRIEND: "Friend" };

export default function FamilyPage() {
  const { user } = useAuth();
  const circles = useLoad(() => api.circles());
  const [error, setError] = useState<string | null>(null);
  const [circleName, setCircleName] = useState("");

  const isAdult = user?.type === "ADULT";

  async function createCircle(event: FormEvent) {
    event.preventDefault();
    await attempt(setError, async () => {
      await api.createCircle(circleName);
      setCircleName("");
      circles.reload();
    });
  }

  return (
    <section>
      <h1>Family & friends</h1>
      <p className="muted">Add the people you plan with. They keep their own goals, and you choose what you share.</p>
      <ErrorBanner message={error ?? circles.error} />
      {circles.loading && !circles.data && <Loading what="Loading your circles" />}

      {isAdult && <Invitations onAnswered={circles.reload} onError={setError} />}

      {isAdult && <ChildCreator onCreated={circles.reload} onError={setError} />}

      {circles.data?.map((circle) => (
        <CircleCard
          key={circle.id}
          circle={circle}
          myId={user!.id}
          onChanged={circles.reload}
          onError={setError}
        />
      ))}

      {circles.data && circles.data.length === 0 && (
        <div className="card empty">
          <div className="empty-icon" aria-hidden="true">
            🏡
          </div>
          <p>{isAdult ? "Create a circle to start, or add a child profile above." : "A parent can add you to a circle."}</p>
        </div>
      )}

      {isAdult && (
        <form className="inline-form" onSubmit={createCircle}>
          <input
            value={circleName}
            onChange={(e) => setCircleName(e.currentTarget.value)}
            placeholder="New circle, e.g. Our family"
            aria-label="New circle name"
            maxLength={60}
            required
          />
          <button className="btn">Create circle</button>
        </form>
      )}
    </section>
  );
}

function CircleCard({
  circle,
  myId,
  onChanged,
  onError,
}: {
  circle: Circle;
  myId: string;
  onChanged: () => void;
  onError: (message: string | null) => void;
}) {
  const [username, setUsername] = useState("");
  const [role, setRole] = useState<CircleRole>("FRIEND");
  const [note, setNote] = useState<string | null>(null);
  const amParent = circle.members.some((m) => m.userId === myId && m.role === "PARENT");

  async function add(event: FormEvent) {
    event.preventDefault();
    await attempt(onError, async () => {
      setNote(null);
      if (role === "CHILD") {
        await api.addChildToCircle(circle.id, username);
      } else {
        await api.invite(circle.id, username, role);
        setNote(`Invitation sent to ${username}. They join when they accept.`);
      }
      setUsername("");
      onChanged();
    });
  }

  async function remove(userId: string, name: string) {
    const leaving = userId === myId;
    if (!window.confirm(leaving ? `Leave "${circle.name}"?` : `Remove ${name} from "${circle.name}"?`)) return;
    await attempt(onError, async () => {
      await api.removeMember(circle.id, userId);
      onChanged();
    });
  }

  return (
    <div className="card stack">
      <h2>{circle.name}</h2>
      <ul className="members">
        {circle.members.map((member) => (
          <li key={member.userId}>
            <span className="avatar" aria-hidden="true">
              {member.displayName.charAt(0).toUpperCase()}
            </span>
            <span>
              <strong>{member.displayName}</strong>
              {member.userId === myId ? " (you)" : ""}
              <span className="muted"> · {ROLE_LABEL[member.role]}</span>
            </span>
            {(amParent || member.userId === myId) && (
              <button className="btn btn-ghost" onClick={() => remove(member.userId, member.displayName)}>
                {member.userId === myId ? "Leave" : "Remove"}
              </button>
            )}
          </li>
        ))}
      </ul>

      {amParent && (
        <form className="inline-form" onSubmit={add}>
          <input
            value={username}
            onChange={(e) => setUsername(e.currentTarget.value)}
            placeholder="Their username"
            aria-label="Username to add"
            autoCapitalize="none"
            required
          />
          <select value={role} onChange={(e) => setRole(e.currentTarget.value as CircleRole)} aria-label="Their role">
            <option value="FRIEND">Friend</option>
            <option value="PARENT">Parent</option>
            <option value="CHILD">My child</option>
          </select>
          <button className="btn">{role === "CHILD" ? "Add" : "Invite"}</button>
        </form>
      )}
      {note && <p className="muted" role="status">{note}</p>}
    </div>
  );
}

function Invitations({ onAnswered, onError }: { onAnswered: () => void; onError: (message: string | null) => void }) {
  const invitations = useLoad(() => api.invitations());

  async function answer(invitation: Invitation, accept: boolean) {
    await attempt(onError, async () => {
      if (accept) await api.acceptInvitation(invitation.id);
      else await api.declineInvitation(invitation.id);
      invitations.reload();
      onAnswered();
    });
  }

  if (!invitations.data || invitations.data.length === 0) return null;
  return (
    <div className="card stack">
      <h2>Invitations</h2>
      <ul className="members">
        {invitations.data.map((invitation) => (
          <li key={invitation.id}>
            <span className="avatar" aria-hidden="true">
              💌
            </span>
            <span>
              <strong>{invitation.inviterName}</strong> invited you to <strong>{invitation.circleName}</strong>
              <span className="muted"> · as {ROLE_LABEL[invitation.role]}</span>
            </span>
            <button className="btn btn-primary" onClick={() => answer(invitation, true)}>
              Join
            </button>
            <button className="btn btn-ghost" onClick={() => answer(invitation, false)}>
              No thanks
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

function ChildCreator({ onCreated, onError }: { onCreated: () => void; onError: (message: string | null) => void }) {
  const children = useLoad(() => api.children());
  const [open, setOpen] = useState(false);
  const [displayName, setDisplayName] = useState("");
  const [username, setUsername] = useState("");
  const [pin, setPin] = useState("");

  async function create(event: FormEvent) {
    event.preventDefault();
    await attempt(onError, async () => {
      await api.createChild(displayName, username, pin);
      setDisplayName("");
      setUsername("");
      setPin("");
      setOpen(false);
      children.reload();
      onCreated();
    });
  }

  return (
    <div className="card stack">
      <div className="row-between">
        <h2>Kids</h2>
        <button className="btn" onClick={() => setOpen((o) => !o)}>
          {open ? "Close" : "＋ Add a child"}
        </button>
      </div>
      {children.data && children.data.length > 0 && (
        <p className="muted">
          {children.data.map((c) => `${c.displayName} (${c.username})`).join(", ")}
        </p>
      )}
      {open && (
        <form className="stack" onSubmit={create}>
          <div className="grid-3">
            <label>
              Their name
              <input value={displayName} onChange={(e) => setDisplayName(e.currentTarget.value)} maxLength={60} required />
            </label>
            <label>
              Username
              <input value={username} onChange={(e) => setUsername(e.currentTarget.value)} autoCapitalize="none" required />
            </label>
            <label>
              PIN (4–6 digits)
              <input
                value={pin}
                onChange={(e) => setPin(e.currentTarget.value.replace(/\D/g, ""))}
                inputMode="numeric"
                minLength={4}
                maxLength={6}
                required
              />
            </label>
          </div>
          <p className="muted">Your child signs in with this username and PIN. They join your circle automatically.</p>
          <button className="btn btn-primary">Create profile</button>
        </form>
      )}
    </div>
  );
}
