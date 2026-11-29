# Technical Requirements

## Core principles

1. Code should be broken down into smaller logical modules.
2. Code should be decoupled so modules can grow independently.
3. Configuration over code should be used to change behaviours.
4. Behaviours / features should be controlled via properties / functional toggles.
5. Remove all unwanted code with new changes; no room for dead code.
6. UI should be kept independent of backend code.
7. UI should talk to the backend over REST.
8. UI should have a fun theme.
9. Backend DB should be an in-memory implementation for the MVP, and once the MVP is done it should be possible to harden it to a relational DB.
10. Initial infra on the homelab Kubernetes cluster.

## Modular architecture: one logical module = one separate project

**Goal**: make things easy to change in future and avoid fatigue. A change to one concern should touch one project, and a developer should only need to hold one small project in their head at a time.

### Rules
- Each logical module is its **own project** with its own build, its own tests and its own version. It can be built and tested without building the rest.
- A module exposes a **small public interface** (contracts, DTOs, events). Its internals are private; other modules cannot reach into them.
- Modules depend on **other modules' public interfaces, never their implementations**.
- **No dependency cycles.** Dependencies point one way: edge -> feature modules -> shared kernel.
- Cross-module reactions use **events**, not direct calls (e.g. `social` reacts to "task deleted" instead of planning calling social).
- Only the **application bootstrap** project wires implementations together (composition root).
- The **shared kernel** (common ids, error types, event base types) stays tiny. If something is needed by only two modules, it belongs to one of them or to a new module, not the kernel.
- Each module's toggles and settings live in that module's own configuration namespace (e.g. `timeline.*`).
- Module boundaries and the no-cycles rule are **enforced automatically** (build dependency rules or architecture tests), not by convention.
- Removing a feature means deleting its project and its wiring line in bootstrap (supports the no-dead-code rule).

### Proposed projects

> **Superseded for the backend (2026-11-29):** the backend is now a parent pom with one Maven module per *layer* (`day-ops-model`, `day-ops-dao`, `day-ops-ai`, `day-ops-service`, `day-ops-web`, `day-ops-app`), not one project per feature. The features below are areas inside the service layer. See `ARCHITECTURE.md` section 2. The table is kept as the original intent.

| Project | Responsibility | Depends on |
|---|---|---|
| `shared-kernel` | Ids, error types, event base types. Kept minimal. | nothing |
| `day-ops-model` | Plain data types (entities, value objects, enums) used by several modules: `User`, `Task`, `Step`, `Circle`, `GoalPrivacy`, `TimelineGoal`, `DraftStep`, ... Services, repository interfaces and behaviour stay in the owning module. | nothing (kernel and JDK only; enforced by ArchUnit) |
| `api-contract` | OpenAPI spec for the REST API; the contract UI and backend agree on. | nothing |
| `identity` | Login, users, child profiles, roles (parent, child, friend). | shared-kernel |
| `planning` | Tasks, categories, milestones/steps, CRUD and completion. Also builds the Today view (package `runtimeplanner`) and will re-plan when users fall behind. | shared-kernel |
| `ai-agent` | AI provider interface, stub provider, real provider adapter, timeout/retry/fallback. | shared-kernel |
| `plan-curation` | Uses `ai-agent` to draft steps and pull step information; cached base plans. | planning (interface), ai-agent (interface) |
| `social` | Family and friends, sharing, per-goal privacy, invitations, shared goals. | identity (interface), planning (interface) |
| `timeline` | Computes on-track status and serves the combined family timeline; applies privacy filtering. | planning (interface), social (interface) |
| `persistence-inmemory` | In-memory implementations of the repository interfaces (MVP). | module repository interfaces |
| `persistence-rdbms` | Relational implementations, added after the MVP; replaces in-memory in bootstrap only. | module repository interfaces |
| `app-bootstrap` | Composition root: loads config, wires modules, exposes the REST endpoints. | all backend modules |
| `ui-web` | Responsive web app (plain HTML/CSS/JS). Talks to the backend over REST only; no backend code dependency. | `api-contract` only |
| `infra` | Kubernetes manifests / deployment config for the homelab cluster. | nothing (deploys artifacts) |

Notes on the table:
- Repository **interfaces** are owned by the module that uses them (e.g. `planning` defines its own task repository interface). Persistence projects implement them. This is what lets the in-memory store be swapped for a relational DB without touching business logic.
- The table is a starting point. Merge two projects if one turns out to be too thin; split one if it grows two reasons to change.
- Language, build tool and layout are decided: Java 21, Maven, one repository with one project per module (see Technology stack and Decisions).

## Technology stack

Backend is **Spring Boot**. "Built" means it exists and is verified in the code; "Planned" means it is in the spec but not built yet.

### Backend
| Concern | Technology |
|---|---|
| Language / runtime | Java 21 (LTS) |
| Framework | Spring Boot 3.x |
| Build tool | **Maven** multi-module build (`pom.xml` at the repo root); each logical module is a Maven module. Built. |
| REST | Spring Web (MVC). Built. |
| API contract | Hand-written OpenAPI 3 in `api-contract/openapi.yaml`; the UI's `js/api.js` client is written by hand against it. `ApiContractTest` checks the live API against it. Built. Server interfaces are not generated. |
| Validation | Jakarta Bean Validation on requests, plus rules inside the modules. Built. |
| Configuration and toggles | `@ConfigurationProperties` per module namespace, `@ConditionalOnProperty` / `@ConditionalOnExpression` to switch beans and controllers on/off, Spring profiles (`demo`). Built. |
| Cross-module events | Spring `ApplicationEventPublisher` (in-process). Event types live in `shared-kernel`, so event consumers (e.g. social) depend only on the kernel. Built. |
| Security | Spring Security as an OAuth2 resource server: stateless HS256 JWT, 12h expiry. Ownership and privacy are enforced inside the modules; role rules (parent / child / friend) live in `social` and `identity`. Built. |
| AI | `ai-agent` interface with a keyword-based **stub** provider. A real provider (e.g. Spring AI) is Planned and slots in behind the same interface. |
| Resilience | Resilience4j **retry** plus a per-call timeout around the AI agent, then a fallback to a cached plan or built-in template. Built. Circuit breaker is Planned. |
| Caching | Caffeine cache of AI-curated plans in `plan-curation`. Built. |
| Persistence, MVP | `persistence-inmemory`: plain Java in-memory repositories implementing each module's repository interface |
| Persistence, after MVP | Spring Data JPA with PostgreSQL in `persistence-rdbms`, schema managed by Flyway |
| Observability | Spring Boot Actuator (health, readiness/liveness probes), Micrometer metrics, structured JSON logs |

### Testing
| Concern | Technology |
|---|---|
| Unit tests | JUnit 5, Mockito / hand-written fakes of module interfaces |
| Boundary enforcement | ArchUnit rules run in the `app-bootstrap` test phase: no access to another module's `internal` package, no cycles, modules do not depend on bootstrap or persistence, no module reaches into another module's internals. Built. |
| Integration tests | `@SpringBootTest` + MockMvc end-to-end tests through the REST API in `app-bootstrap`. Built. Testcontainers for PostgreSQL is Planned with `persistence-rdbms`. |
| API contract tests | `ApiContractTest` validates responses against the OpenAPI spec. Built. |
| UI tests | Node's built-in test runner for the timeline geometry helpers. Built. Component tests are Planned. |

### UI (`ui-web`)
| Concern | Technology |
|---|---|
| Framework | None. Plain HTML, CSS and ES modules, hash routing, no bundler and no `npm install` (Node is only used for the dev server and tests). Isolated from the backend: deployed on its own, never bundled into the jar. Built. |
| API access | Hand-written client (`js/api.js`) against `api-contract`; every POST carries an `Idempotency-Key`. Online only: no service worker or offline queue. Built. |
| Hosting | Static files served by nginx in a separate container; nginx forwards `/api` to the backend, so the UI needs no CORS or backend address. Built (image build unverified, see README). |

### Packaging and infrastructure (`infra`)
| Concern | Technology |
|---|---|
| Container images | Multi-stage Dockerfiles: `day-ops-app/Dockerfile` (Maven build, JRE 21, non-root) and `ui-web/Dockerfile` (static files on unprivileged nginx, no build stage). Written; not yet built (no Docker daemon was running). |
| Orchestration | Homelab Kubernetes cluster. |
| Manifests | Kustomize: `infra/base` and `infra/overlays/homelab`. Config in a ConfigMap, the JWT secret in a Secret created by hand. Renders correctly with `kubectl kustomize`; not yet applied to a cluster. |
| Health | Liveness and readiness probes mapped to Actuator endpoints. |
| CI | Planned: build and test all modules, run ArchUnit rules, publish images. |

### How the stack supports the principles
- **Toggles**: `@ConditionalOnProperty` and per-module `@ConfigurationProperties` mean a feature turns off through a property (or environment variable), with no code change.
- **Boundaries**: Maven modules stop accidental dependencies between projects at build time, and ArchUnit catches the rest.
- **Persistence swap**: repository interfaces are owned by modules, so replacing `persistence-inmemory` with `persistence-rdbms` is a dependency and wiring change in `app-bootstrap`.
- **Failure, retries and downtime**: Resilience4j on AI calls, idempotent endpoints, and Kubernetes probes with restarts.

### Change scenarios the structure should make easy
- Swap in-memory storage for a relational DB: add `persistence-rdbms`, change one line in `app-bootstrap`.
- Replace the AI provider: change `ai-agent` only.
- Change what "On track" means: change `timeline` configuration or `timeline` only.
- Redesign the UI: change `ui-web` only, as long as `api-contract` holds.

## Additional technical requirements

11. **Storage abstraction**: access data through repository interfaces so swapping the in-memory store for a relational DB does not touch business logic.
12. **API contract**: define the REST API with an OpenAPI spec (`api-contract`) so UI and backend can be built and tested independently.
13. **Feature toggles** (minimum set): `ai.enabled`, `ai.provider` (real or stub), `social.enabled`, `timeline.enabled`. Each toggle is owned by its module.
14. **AI provider abstraction**: the AI agent sits behind an interface with a stub implementation, so the app can be built and tested without AI calls. AI calls are asynchronous with timeout, retry and fallback (manual plan or cached template).
15. **Curated plan caching**: reuse base plans for common goals and personalise them to reduce cost and latency.
16. **Timeline module**: computes goal status (On track / At risk / Behind / Done) from planned versus completed steps. The status rule is configuration, not hard-coded (e.g. thresholds). It exposes a read-only endpoint returning all visible members' goals with planned progress, actual progress and status for a date range, and it applies privacy filtering on the server side.
17. **Authorization**: role-based access (parent, child, friend) enforced in the backend, not the UI. Privacy settings are applied on every read.
18. **Child data protection**: minimal data collection for child profiles; design with child privacy rules (e.g. COPPA / GDPR-K) in mind.
19. **Multi-platform UI**: a responsive web app is the default approach to cover phone, tablet and desktop.
20. **Per-module testing**: every project has its own unit tests that run without other modules' implementations (using stubs/fakes of their interfaces). A small set of end-to-end tests runs against `app-bootstrap`.
21. **Independent deployability readiness**: modules run in one deployable backend for the MVP, but boundaries are kept clean enough that a module (e.g. `ai-agent`) could later become its own service.

## Decisions made
- Build: **Maven + Java 21** (Gradle was the earlier default; Maven chosen because it is what is installed).
- Layout: **one repository, one project per module** (`day-ops/day-ops-<layer>` modules, `day-ops/ui-web`, `day-ops/infra`, `day-ops/api-contract`).
- Module boundaries: one Maven project per module with a private `internal` package, enforced by ArchUnit. Separate `-api` / `-impl` projects were deferred; split only if boundaries get violated.
- Login: username + password for adults, username + PIN for children (a parent creates the child profile). No email is collected.

## Known gaps against this spec
- **Merged modules**: `feature-toggles` is now part of `app-bootstrap` (`FeaturesController`) and `runtime-planner` is part of `planning`, because each was too thin to justify its own project. The `runtimeplanner` package keeps its own public interface and `dayops.planner.*` settings, so it can be split out again.
- **Idempotent creates (US-10.2)**: built as an opt-in `Idempotency-Key` header; a retried POST with the same key replays the first successful response. Keys are held in memory (lost on restart, single instance).
- **Toggle naming**: `ai.provider` is `dayops.ai.provider`; there is no `ai.provider=real` yet.
- **Not built (stories)**: shared goals (US-6.6), step resources (US-4.5), time-fitting and catch-up planning (US-5.2, US-5.3), category templates (US-3.4).
- **Planned, not built**: real AI provider, circuit breaker, `persistence-rdbms`, CI, verified image build and cluster deploy.

## Open Questions
1. Kustomize (vs. Helm) and PostgreSQL after the MVP: still the defaults, not yet exercised.
2. Where should images be pulled from on the homelab (local registry or loaded into nodes)? The overlay assumes images named `dayops-backend:0.1.0` and `dayops-ui:0.1.0`.
