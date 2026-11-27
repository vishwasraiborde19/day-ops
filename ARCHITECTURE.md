# day-ops architecture

A map of how day-ops is put together and why. For how to run it, see [`README.md`](README.md); for what it must do,
see [`requirements/`](requirements/).

## 1. The big picture

```mermaid
flowchart LR
    subgraph Browser
        UI["ui-web<br/>Preact PWA"]
    end
    subgraph Cluster["Homelab Kubernetes"]
        NGINX["nginx<br/>static files + /api proxy"]
        API["backend<br/>Spring Boot, one deployable"]
    end
    UI -- "HTTPS" --> NGINX
    NGINX -- "/api/v1/*  (REST + JWT)" --> API
    API -. "stub today,<br/>real provider later" .-> AI[(AI provider)]
```

- **One repository, one project per module.** `backend/` is a Maven multi-module build, `ui-web/` is a Vite app,
  `api-contract/` holds the OpenAPI spec, `infra/` the Kubernetes manifests.
- **The UI and backend share only the REST contract.** The UI's TypeScript types are generated from
  `api-contract/openapi.yaml`; the backend is checked against the same file by `ApiContractTest`.
- **One deployable backend for now**, but module boundaries are kept clean enough that a module (e.g. `ai-agent`)
  could become its own service later.
- **Data lives in memory** (MVP). A restart loses it. The `demo` profile seeds a sample family.

## 2. Backend modules

| Module | Responsibility |
|---|---|
| `shared-kernel` | Ids, error types, the two cross-module events. Kept tiny on purpose. |
| `day-ops-model` | Plain data types: `User`, `Task`, `Step`, `Category`, `Circle`, `GoalPrivacy`, `TimelineGoal`, `DraftStep`, ... No framework, no behaviour that calls other modules. |
| `identity` | Accounts, child profiles, login (username + password, or username + PIN for kids). |
| `planning` | Categories, tasks, steps, completion and progress. Also hosts the Today planner (package `runtimeplanner`). |
| `ai-agent` | The `AiAgent` interface, a keyword-based stub, and a wrapper that adds timeout + retry (Resilience4j). |
| `plan-curation` | Turns a task into draft steps: AI first, then cached plan, then built-in template. |
| `social` | Circles, roles, invitations, per-goal privacy and what a viewer may see. |
| `timeline` | On-track status per goal and the combined family timeline, with privacy applied on the server. |
| `persistence-inmemory` | In-memory implementations of every repository interface. |
| `app-bootstrap` | Composition root: wires modules, REST controllers, security, idempotency filter, feature toggles endpoint, demo seeder. |

### Dependency direction

Arrows mean "depends on". Everything points downward; there are no cycles.

```mermaid
flowchart TD
    APP[app-bootstrap] --> PER[persistence-inmemory]
    APP --> TL[timeline]
    APP --> CUR[plan-curation]
    APP --> SOC[social]
    APP --> PLN[planning]
    APP --> AI[ai-agent]
    APP --> IDN[identity]
    PER --> SOC
    PER --> PLN
    PER --> IDN
    TL --> SOC
    TL --> PLN
    TL --> IDN
    CUR --> PLN
    CUR --> AI
    SOC --> IDN
    IDN --> MODEL[day-ops-model]
    PLN --> MODEL
    AI --> MODEL
    SOC --> MODEL
    TL --> MODEL
    CUR --> MODEL
    PER --> MODEL
    IDN --> K[shared-kernel]
    PLN --> K
    SOC --> K
    CUR --> K
```

### Rules that keep it that way

These are enforced by `ArchitectureTest` (ArchUnit), not by convention:

1. **Each module has a small public surface and a private `internal` package.** Nobody outside a module may touch its
   `internal` classes.
2. **Depend on interfaces, never on implementations.** Only `app-bootstrap` knows the implementations.
3. **Repository interfaces belong to the module that uses them** (e.g. `planning` defines `TaskRepository`);
   `persistence-inmemory` implements them. No feature module may depend on persistence. This is what lets a relational
   database replace the in-memory store by changing `app-bootstrap` wiring only.
4. **The model is plain data**: it may use the JDK and the kernel only (no Spring, no feature, no persistence).
5. **The kernel depends on nothing** in the system.
6. **No dependency cycles** between modules.

### Cross-module events

Modules react to each other with Spring in-process events defined in `shared-kernel`, so the publisher never calls the
listener directly:

| Event | Published by | Handled by | Effect |
|---|---|---|---|
| `TaskDeleted` | `planning` | `social` | Removes the goal's privacy settings. |
| `ChildProfileCreated` | `identity` | `social` | Adds the child to the parent's circle. |

## 3. Key flows

### Getting AI-drafted steps (US-4.3, US-4.4)

```mermaid
sequenceDiagram
    participant UI
    participant C as CurationController
    participant PC as plan-curation
    participant AI as ai-agent (timeout + retry)
    UI->>C: POST /tasks/{id}/step-drafts
    C->>PC: draftSteps(owner, task)
    alt AI turned off
        PC-->>C: TEMPLATE drafts + notice
    else AI available
        PC->>AI: draftSteps(title, category)
        alt answers in time (after retries)
            AI-->>PC: drafts
            PC-->>C: AI drafts (and remembered in the cache)
        else unavailable
            PC-->>C: CACHE drafts if seen before, otherwise TEMPLATE
        end
    end
    C-->>UI: drafts + source + friendly notice
    Note over UI: Nothing is saved yet. The user edits, then calls<br/>POST /step-drafts/accept with the steps they keep.
```

The AI never writes data on its own: drafts are suggestions until the user accepts them.

### The Today view (US-5.1)

`GET /today` asks `planning` for the user's open tasks, takes the next open step of each, sorts tasks by urgency
(target date, then age) and picks round-robin across categories, up to `dayops.planner.max-steps`. An optional
`minutes` parameter keeps the total estimate within the time the user has.

### Family timeline and privacy (US-6.x, US-7.x)

```mermaid
flowchart LR
    REQ["GET /timeline"] --> TLS[timeline service]
    TLS -->|"who shares a circle with me?"| SOC[social]
    TLS -->|"each member's tasks"| PLN[planning]
    TLS -->|"may the viewer see this goal?"| SOC
    TLS --> RULE["StatusRule<br/>planned vs actual progress"]
    RULE --> OUT["lanes: goals + status<br/>private goals masked or dropped"]
```

- **Planned progress** is the share of the schedule that has passed; **actual progress** is the share of steps done.
  The gap decides *On track / At risk / Behind / Done*, with thresholds from configuration
  (`dayops.timeline.on-track-tolerance`, `at-risk-tolerance`).
- **Privacy is applied on the server, on every read.** A private goal is either hidden or shown as "private goal" with
  status only, according to its owner's choice. The UI never receives data it should not show.
- Parents see their children's goals in full; friends see only what is shared with them.

## 4. Backend request path (`app-bootstrap`)

```mermaid
flowchart LR
    R[request] --> SEC["Spring Security<br/>JWT resource server"]
    SEC --> IDEM["IdempotencyFilter<br/>(POST + Idempotency-Key)"]
    IDEM --> CTL["controller<br/>validation + DTOs"]
    CTL --> SVC["module service<br/>ownership, privacy, rules"]
    SVC --> REPO["repository interface"]
    REPO --> MEM["in-memory store"]
    SVC --> EVT(("events"))
```

- **Security**: stateless HS256 JWT (12 h). Ownership and privacy checks live inside the modules, so a controller
  cannot forget them. Role rules (parent / child / friend) live in `social` and `identity`.
- **Safe retries**: a POST sent twice with the same `Idempotency-Key` (same user, path and method) replays the first
  successful response instead of running again. Only successes are remembered. Keys are held in memory.
- **Errors**: `ApiExceptionHandler` maps domain errors to problem responses; stack traces and messages are not leaked.
- **Feature toggles**: `dayops.<feature>.enabled` switches `ai`, `social` and `timeline`. `/features` reports them so
  the UI can hide what is off. The timeline needs social, so it turns off with it.
- **Resilience**: AI calls have a timeout and retries, then fall back (section 3). Actuator exposes liveness and
  readiness probes for Kubernetes.

## 5. UI (`ui-web`)

```
src/
├── main.tsx          mounts the app inside the providers
├── App.tsx           shell (top bar, tabs) and page selection
├── router.tsx        ~60-line History-API router: Link, NavLink, usePath, matchPath
├── icons.tsx         small line-icon set (nav and goal status)
├── context.tsx       auth, feature toggles, theme (light / dark)
├── components.tsx    banners, progress bar, status badge, toast, offline banner
├── pages/            Today, Goals, GoalDetail, Timeline, Family, Login
├── lib/              timeline geometry (pure, unit tested), status labels, useLoad
├── api/
│   ├── schema.d.ts   generated from the OpenAPI spec (`npm run gen:api`)
│   ├── client.ts     typed REST client
│   └── offline.ts    saved reads and a queue of steps ticked off while offline
└── styles.css        light and dark themes via CSS variables
```

- **Preact + Vite**, delivered as a PWA. The service worker caches the app shell but never `/api`.
- **Reads retry on network errors; writes never retry automatically.** Creating things is protected by the backend
  idempotency key mechanism rather than blind retries.
- **Offline tolerance**: the Today view and timeline are saved as last seen; steps ticked off offline are queued and
  sent when the connection returns.
- **Timeline**: a lane chart on wide screens, cards on phones, with zoom (week / month / quarter) and filters.
  Status always shows an icon and a label, never colour alone.
- **Layout and themes**: a sidebar on wide screens, a top bar plus bottom tabs on phones. Light and dark themes follow the device until chosen, switched with `<html data-theme>`.
- Hosting: a separate nginx container serves the static files and forwards `/api` to the backend, so the UI needs no
  CORS configuration or backend address.

## 6. Configuration over code

Everything tunable lives in `backend/app-bootstrap/src/main/resources/application.yml` and can be overridden by
environment variables (`dayops.ai.enabled` becomes `DAYOPS_AI_ENABLED`). In Kubernetes they come from the
`dayops-config` ConfigMap in `infra/base`; the JWT secret comes from a Secret created by hand.

| Area | Properties |
|---|---|
| AI | `dayops.ai.enabled`, `provider`, `timeout`, `max-attempts`, `retry-wait`, `simulate-outage` |
| Social | `dayops.social.enabled`, `default-share-mode` |
| Timeline | `dayops.timeline.enabled`, `on-track-tolerance`, `at-risk-tolerance` |
| Planner | `dayops.planner.max-steps`, `default-step-minutes` |
| Safe retries | `dayops.idempotency.enabled`, `ttl` |
| Security | `dayops.security.token-ttl`, JWT secret (`DAYOPS_SECURITY_JWT_SECRET`) |

## 7. Testing

| Layer | What | Where |
|---|---|---|
| Unit | Each module on its own, with fakes of other modules' interfaces | `backend/<module>/src/test` |
| Architecture | Module boundaries, no cycles, model and kernel purity | `ArchitectureTest` |
| End to end | REST API through MockMvc with the whole app wired | `EndToEndTest` |
| Contract | Live responses validated against `openapi.yaml` | `ApiContractTest` |
| UI | Timeline geometry and offline queue (Vitest) | `ui-web/src/**/*.test.ts` |

## 8. Deployment

Multi-stage Dockerfiles build the backend (JRE 21, non-root) and the UI (unprivileged nginx). Kustomize manifests in
`infra/base` and `infra/overlays/homelab` describe both deployments, the ConfigMap and probes. The manifests render
with `kubectl kustomize`, but the images have **not** been built and nothing has been applied to a cluster yet.

## 9. How to change things

| I want to... | Change |
|---|---|
| Swap in-memory storage for a relational database | Add a `persistence-rdbms` module implementing the repository interfaces; change the dependency and wiring in `app-bootstrap`. |
| Use a real AI provider | Implement `AiAgent` in `ai-agent`; nothing else changes. |
| Change what "On track" means | `dayops.timeline.*` properties, or `StatusRule` in `timeline`. |
| Add a field to an entity | The type in `day-ops-model`, then the owning module, its repository implementation and the OpenAPI spec (then `npm run gen:api`). |
| Add an endpoint | `api-contract/openapi.yaml` first, then the controller; `ApiContractTest` catches drift. |
| Remove a feature | Delete its module and its wiring in `app-bootstrap`; no other module should reference it. |
| Redesign the UI | `ui-web` only, as long as the OpenAPI contract holds. |

## 10. Known limits

- In-memory data and idempotency keys are lost on restart and are per instance.
- Only a stub AI provider exists; there is no circuit breaker yet.
- No CI, and the container images and cluster deployment are unverified.
- Not built: shared goals, step resources, catch-up re-planning, category templates.

Gamification, notifications and cheers/nudges were deliberately removed from scope.
