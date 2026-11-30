# learning-hub

A learning tracker: sign up, build a tree of **topics and sub-topics**, attach a **video / book / link** to each,
take **notes**, mark topics **completed**, set a **reminder**. Built from the MVP wireframe in
`docs/architecture`. One Spring Boot app that also serves its own web UI (plain HTML/CSS/JavaScript, no Node, no build step). Details and decisions:
`docs/ARCHITECTURE.md`.

## Run

```
mvn spring-boot:run        # app and UI at http://localhost:8080  (Java 25+)
```

Another port: `SERVER_PORT=8090 mvn spring-boot:run`. Edit files in `src/main/resources/static/`, then reload the browser
(restart is not needed with an IDE that rebuilds resources; otherwise restart).

Data is kept in `./data/` (H2 file, git-ignored). For PostgreSQL set `DB_URL`, `DB_USER`, `DB_PASSWORD`.
Set `JWT_SECRET` (32+ characters) anywhere that is not your laptop.

## Test

`mvn test` (32 tests: API behaviour, ordering, confidence ratings, ownership, login-to-API flow, UI served, 7 layer rules).

## Layout

```
src/main/java/com/learninghub/
  controller/  HTTP endpoints (UserController, TopicController)
  service/     business rules (UserService, TopicService)
  dao/         repositories (Spring Data)
  model/       entities; model/dto = request and response records
  security/    JWT issuing and the request filter
  config/      beans
src/main/resources/static/   the UI: index.html, app.js (no framework), preview.js (how a resource is shown), styles.css
docs/        ARCHITECTURE.md
```
