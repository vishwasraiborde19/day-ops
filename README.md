# day-ops

Plan goals, get AI-drafted steps, plan together with family and friends, and see on one timeline who is on track.
Requirements live in [`requirements/`](requirements/), the design is in [`ARCHITECTURE.md`](ARCHITECTURE.md); this file is how to run what has been built.

## Layout (one repository, one project per module)

```
day-ops/
├── api-contract/openapi.yaml     REST contract; the UI's types are generated from it
├── backend/                      Maven multi-module build (Java 21, Spring Boot 3.3)
│   ├── shared-kernel             ids, error types, cross-module events (kept tiny)
│   ├── day-ops-model             plain data types: User, Task, Step, Circle, TimelineGoal, ... (no framework)
│   ├── identity                  accounts, child profiles (login: username + password / kid PIN)
│   ├── planning                  categories, tasks, steps, and the "Today" view (package runtimeplanner)
│   ├── ai-agent                  AI interface, stub provider, retry + timeout
│   ├── plan-curation             AI draft steps -> cached plan -> template fallback
│   ├── social                    circles, roles, per-goal privacy
│   ├── timeline                  on-track status + the combined family view
│   ├── persistence-inmemory      in-memory repositories (MVP)
│   └── app-bootstrap             wires modules together, REST API, security
├── ui-web/                       Preact + TypeScript + Vite PWA
└── infra/                        Kubernetes (Kustomize) manifests for the homelab
```

Rules between modules (no cycles, no reaching into another module's `internal` package, features
talk through interfaces or events) are enforced by `ArchitectureTest`.

## Requirements

JDK 21, Maven 3.8+, Node 20+. (If your default `JAVA_HOME` is older, set it for the session:
`$env:JAVA_HOME='C:\Program Files\Amazon Corretto\jdk21.0.13_1'`.)

## Run it locally

```powershell
# 1. backend on :8080 (the "demo" profile loads a sample family)
cd backend
mvn -DskipTests package
java -jar app-bootstrap/target/app-bootstrap-0.1.0-SNAPSHOT.jar --spring.profiles.active=demo

# 2. UI on :5173 (proxies /api to the backend)
cd ../ui-web
npm install
npm run dev
```

Open http://localhost:5173 and log in as one of the demo users:

| User | Password / PIN | Role |
|---|---|---|
| `alex` | `password123` | parent |
| `sam` | `password123` | friend (has one private goal) |
| `mia` | `1234` | child |

Without the `demo` profile the app starts empty and you register your own account.
Data is in memory: it is gone when the backend restarts.

## Test it

```powershell
cd backend ; mvn test          # unit tests per module + ArchUnit rules + REST end-to-end tests
cd ui-web  ; npm test          # timeline geometry tests
cd ui-web  ; npm run build     # type-check + production build
```

After changing `api-contract/openapi.yaml`: `cd ui-web ; npm run gen:api`.

## Configure behaviour (no code changes)

Everything is in `backend/app-bootstrap/src/main/resources/application.yml` and can be overridden by environment
variables (`dayops.ai.enabled` -> `DAYOPS_AI_ENABLED`). Useful switches:

| Setting | Effect |
|---|---|
| `dayops.ai.enabled=false` | no AI; the app offers a built-in template instead |
| `dayops.ai.simulate-outage=true` | the AI stub fails, so you can watch retries and the fallback |
| `dayops.social.enabled=false` | no circles or sharing (this also turns the timeline off) |
| `dayops.timeline.on-track-tolerance` / `at-risk-tolerance` | what counts as On track / At risk / Behind |
| `dayops.social.default-share-mode` | whether new goals start shared (`SHARED_ALL`) or `PRIVATE` |

The UI hides features that are switched off (it reads `GET /api/v1/features`).

## Deploy to the homelab cluster

See [`infra/README.md`](infra/README.md). The Dockerfiles and manifests are written and the manifests render, but they
have **not** been built or applied yet.

## What is built, and what is not

Built and verified (backend tests, ArchUnit rules, contract test and UI build all pass): login (adult + kid PIN),
categories / tasks / steps, AI-drafted steps with approval and fallback, Today view, circles and roles,
invite-and-accept, per-goal privacy, the family timeline (chart on wide screens, cards on phones, zoom and filters),
safe retries via `Idempotency-Key`, OpenAPI contract test, feature toggles, themes (playful and calm), PWA shell
with offline reads.

Deliberately removed: gamification (XP, levels, streaks, companion), notifications (inbox, reminders, preferences)
and cheers / nudges (they only ever delivered through notifications).

Not built (see "Known gaps" in `requirements/technical-requirements.md`): shared goals (US-6.6), step resources and
time-fit planning (US-4.5, US-5.2, US-5.3), a real AI provider, circuit breaker, relational persistence, CI, and a
verified container build / cluster deploy.
