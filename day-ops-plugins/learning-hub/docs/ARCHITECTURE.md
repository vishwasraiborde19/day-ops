# Architecture: learning-hub MVP

Source: the MVP wireframe in `platform-cloud/documentation/architecture/mvp/mvp view - inception .jpg`.

## 1. Shape: one app, four layers

The wireframe draws separate user-mgmt and learning-mgmt services. For an MVP and a learning project that is more
moving parts than value (two deployables, two databases, a shared secret), so it is **one Spring Boot app**, organised
by layer. User management and learning management are two *areas* inside each layer and can be split out later.

```
 browser  <---->  learning-hub (one jar, one database)

   controller   HTTP in/out, validation, no logic         UserController, TopicController
       |
   service      business rules, transactions              UserService, TopicService
       |
   dao          Spring Data repositories, queries only    UserRepository, TopicRepository, TopicDetailRepository
       |
   model        entities (User, Topic, TopicDetail)       model.dto: requests / responses the API speaks in

   security     JWT issue + verify, request filter        (used by controller and service)
   config       beans (Clock)
   static/      index.html, app.js, preview.js, styles.css (the UI, no build step)
```

Rules, enforced by `ArchitectureTest` (ArchUnit) so they fail the build rather than rot in a document:

- controller -> service only (never dao), and never returns an entity: the API speaks in DTOs, so a password hash cannot leak.
- service -> dao and model; services never know controllers.
- dao is used only by services, and knows only the model.
- model has no dependencies on the other layers or on Spring.
- Topic classes never use User classes: the learning area knows a user only as the id inside the token.

## 2. Data model (one database)

- `app_user(id, username unique, password_hash, email, contact, created_at)`
- `topic(id, user_id, parent_id null, title, position, status[TODO|DONE], completed_on, confidence null|RED|AMBER|GREEN)`: two levels only.
  `position` is the 0-based index among siblings (same parent); the tree is returned in that order. New topics go to
  the end, deleting one closes the gap, and reordering rewrites the positions of that level.
  `confidence` is the learner's own rating of how well they know the topic (RED = needs revising, null = not rated).
  It is independent of `status`: a completed topic can still be red.
- `topic_detail(topic_id, ref_type[VIDEO|BOOK|ARTICLE|LINK], resource_title, url, note, remind_on)`: one per topic

`learning` tables hold `user_id` without a foreign key to `app_user`, preserving the boundary above.

## 3. API

```
POST /api/users/register   {username,password,email,contact?}        -> 201
POST /api/users/login      {username,password} -> {token,expiresInSeconds}

Authorization: Bearer <token> required below
GET    /api/learning/topics                         tree of topics + sub-topics
POST   /api/learning/topics           {title,parentId?}
DELETE /api/learning/topics/{id}                    also deletes sub-topics
PUT    /api/learning/topics/order    {parentId?,ids[]}   new order of one level; returns the tree
PUT    /api/learning/topics/{id}/confidence {confidence}   RED | AMBER | GREEN, null clears it
POST   /api/learning/topics/{id}/complete           sets today's date; repeatable
GET    /api/learning/topics/{id}/detail
PUT    /api/learning/topics/{id}/detail {refType,resourceTitle,url,note,remindOn}   url must be http(s)
```

`ids` must name exactly the topics at that level, each once (else 400, nothing changes), so a stale screen can never lose or
duplicate a topic. Other users' topics answer 404. Wrong password and unknown user both answer 401.

## 4. Web screens (from the wireframe)

Plain HTML, CSS and one JavaScript file served by Spring Boot from `src/main/resources/static/`. No framework, no
Node, no build: one process, one URL, same origin as the API (so no CORS or proxy). All user text is inserted with
`textContent`, never `innerHTML`.

- Login / sign-up (one card, toggled).
- Learning screen, three panes:
  - **Left, the topic tree**: numbered 1, 1.1, 1.2, 2 ...; add topic, add sub-topic, move up / down, delete. Each rated
    topic has an R / A / G marker (a letter, never colour alone). A **Revise** filter lists only the red topics, keeping
    their numbers; moving is hidden while filtered. Counts of red / amber / green are shown above the list.
  - **Centre**: resource card, **"How confident are you?"** (Red, Amber, Green, Clear), notes, "Topic completed".
  - **Right**: topic, ref type, resource name and link, completion date, reminder, Save.
- The resource area depends on the **ref type** (`static/preview.js`):
  - Video + YouTube or Vimeo link: embedded player (we build the embed URL from the video id; YouTube uses the
    no-cookie host).
  - Video + direct `.mp4/.webm/.ogv/.m4v` link: native player.
  - Video from any other site, and Book / Article / Link: a card (type, title, host) with "Open resource" in a new tab.
  - The app never puts an arbitrary URL in an iframe; lookalike hosts and `javascript:` links get a card or nothing.
  - Not covered yet: PDFs, audio, other video hosts (add a case in `previewFor`).

## 5. Build order

1. DONE: accounts (register, login, JWT).
2. DONE: topic tree, delete, complete.
3. DONE: resource, note, reminder per topic.
4. DONE: web UI (plain JavaScript, served by the app).
5. Next: reminder delivery (today a date is only stored), global plans (curated later), admin and analytics, real
   deployment (PostgreSQL, container image, lab cluster).

## 6. Component options

| # | Component | Chosen | Alternatives |
|---|---|---|---|
| 1 | Web UI | Plain JS + CSS served by Spring Boot | Preact/React + Vite when screens multiply |
| 2 | Backend | Spring Boot 3.4, Java 17, one jar | Quarkus; split into services |
| 3 | Database | H2 file for dev; PostgreSQL via `DB_URL` | MySQL, MongoDB |
| 4 | Auth | Own JWT (HS256) | `platform-auth-service`, Keycloak |
| 5 | Reminders | stored date only | scheduled job, `platform-messaging` event |
| 6 | Email/contact protection | none | `platform-data-management` (KMS) |
| 7 | Deploy | `java -jar` (UI inside) | docker compose, lab Kubernetes |

## 7. Open items

- Reminder delivery channel (email, in-app, push)?
- Secrets: `JWT_SECRET` must be set outside dev; the default is public in the repo.
- Global plans: curated later.
