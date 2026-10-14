# Online Assessment Platform (ChalkNBoard)

Multi-tenant online exam platform: institutions run timed MCQ exams, candidates sit them via emailed invite links, and admins get scored results, rank lists, and per-question analytics.

**Modular monolith** — Spring Boot 4 / Java 25 backend + Next.js 16 frontend, one deployable with strict context boundaries (no cross-context orchestration reads).

## What it does

**Institution Admin** (`/admin/*`):
- Sign in per tenant (`X-Tenant-Subdomain` header, e.g. `stxaviers`)
- Create exams (window, umbrella timer, scoring, randomisation, recovery, reminders)
- Author questions manually or bulk-import CSV (`MCQ_SINGLE`, `MCQ_MULTI`, `TRUE_FALSE`), template via `GET /questions/template`
- Manage candidates manually or bulk-upload CSV, template via `GET /candidates/template`
- Publish → scheduler auto-advances `PUBLISHED → SCHEDULED → LIVE` → pause / resume / force-close / archive
- Reports: per-candidate result, summary, rank list, question analysis, async CSV export

**Candidate** (`/invite` → `/runner` → `/result`):
- Open invite link (token emailed on publish, captured by Mailpit locally)
- Verify token → start session (only when exam is `LIVE`) → answer with per-question + umbrella timers → submit / auto-submit → view score (if enabled by exam config)

**Exam lifecycle:** `DRAFT → PUBLISHED → SCHEDULED → LIVE ⇄ PAUSED → COMPLETED → ARCHIVED`

## Tech stack

| Layer | Tech |
|---|---|
| Backend | Java 25, Spring Boot 4.1, Spring MVC + Security (RS256 JWT), JPA/Hibernate, Flyway, Redis (sessions/rate limits), JavaMail |
| Frontend | Next.js 16 (App Router) + React 19, TanStack Query, Tailwind v4, Vitest |
| Infra | Postgres 16, Redis 7 (AOF), Mailpit (local SMTP), Docker multi-stage builds (non-root) |
| Contexts | `auth`, `tenant`, `exam`, `question`, `candidate`, `session`, `result`, `notification`, `proctoring`, `shared` |

Key invariant: a context never reads another context's orchestrator service — it reads a narrow leaf port (e.g. `ExamQueryPort` over `ExamRepository`). If you need `@Lazy` to boot, the design is wrong.

## API surface (`/api/v1`)

| Router | Endpoints |
|---|---|
| `auth` | `POST /auth/login|logout|refresh|request-password-reset|reset-password` |
| `exams` | `POST /exams`, `GET /exams`, `GET /exams/{id}`, `PUT /exams/{id}`, `POST /exams/{id}/publish|pause|resume|force-close|archive` |
| `questions` | `GET/POST /exams/{id}/questions`, `PUT/DELETE .../questions/{qid}`, `POST .../questions/import`, `GET .../questions/template` |
| `candidates` | `GET/POST /exams/{id}/candidates`, `DELETE .../candidates/{cid}`, `POST .../candidates/upload`, `GET .../candidates/template` |
| `sessions` | `POST /sessions/verify|start` (public), `POST /sessions/{sid}/answers|auto-submit|reconnect|approve-recovery`, `GET /sessions/{sid}/status|result` |
| `reports` | `GET /exams/{id}/reports/summary|ranklist|questions`, `POST .../reports/export`, `GET .../reports/export/{jobId}` |
| `proctoring` | `POST /sessions/{sid}/events` (client heartbeats/flags) |
| `tenants` | `POST/GET /internal/institutions` |

Auth: admin JWT (`INSTITUTION_ADMIN`) for exam/question/candidate/report routes; candidate exam token (`CANDIDATE`, 4 h TTL) for session routes. Tenancy via `X-Tenant-Subdomain` on every request.

## Project layout

```
Dockerfile                  backend image (maven build → temurin JRE, healthcheck)
frontend/Dockerfile         frontend image (deps → build → runner)
docker-compose.oap.yml      local stack: db, redis, mailpit, backend, frontend, docs
docker/.env.example         JWT key + seed password template (copy to docker/.env)
docker/oap_smoke.py         16-check E2E smoke (login → publish → LIVE → submit → report)
docker/oap_sample_test.py   26-check oracle for docs/MVP1_Persona_Usage_Guide_and_Sample_Test.md
src/main/java/.../          backend contexts + bootstrap/DevSeedRunner.java
src/main/resources/db/migration/  Flyway V1–V4
frontend/src/app/           routes: /, /admin/*, /invite, /runner, /result
docs/                       PRD, HLD/LLD, persona guide + 10-question V&V test
```

## Prerequisites

- Docker Desktop (running)
- Optional for native dev: Java 25, Node 22, Postgres 16, Redis 7

## Start the app on local (Docker — recommended)

1. **Create `docker/.env`** (required — compose interpolates JWT keys from it):

```bash
cp docker/.env.example docker/.env
# then fill JWT_PRIVATE_KEY / JWT_PUBLIC_KEY (base64 DER, no newlines):
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out key.pem
openssl pkcs8 -topk8 -nocrypt -outform DER -in key.pem -out private.der
openssl rsa -in key.pem -pubout -outform DER -out public.der
# paste into docker/.env:
base64 -i private.der | tr -d '\n'   # → JWT_PRIVATE_KEY
base64 -i public.der  | tr -d '\n'   # → JWT_PUBLIC_KEY
# set a dev admin password (min 8 chars):
# DEV_SEED_ADMIN_PASSWORD=changeme123
```

2. **Build + start:**

```bash
# from repo root
docker compose --env-file docker/.env -f docker-compose.oap.yml up -d --build
```

3. **Open it:**

| Service | URL |
|---|---|
| Frontend | http://localhost:3001 (`/` → `/invite`, admin at `/admin/login`) |
| Backend API | http://localhost:8080 (health: `/actuator/health`) |
| Mailpit (invites) | http://localhost:8025 |
| Docs site | http://localhost:8085 |

4. **Sign in (dev seed, first boot only):** tenant `stxaviers`, `admin@stxaviers.edu` / value of `DEV_SEED_ADMIN_PASSWORD` (default `changeme123`).

Manage it:

```bash
docker compose --env-file docker/.env -f docker-compose.oap.yml ps
docker compose --env-file docker/.env -f docker-compose.oap.yml logs -f backend frontend
docker compose --env-file docker/.env -f docker-compose.oap.yml down        # keep DB volume
docker compose --env-file docker/.env -f docker-compose.oap.yml down -v     # wipe DB too
```

> Gotcha: you must pass `--env-file docker/.env` — without it `${JWT_PRIVATE_KEY}` interpolation fails before anything starts.

## Local dev without Docker

**Backend** (needs Postgres + Redis + SMTP on localhost, or point env vars at the Docker infra):

```bash
export DB_URL=jdbc:postgresql://localhost:5432/chalknboard DB_USERNAME=chalknboard DB_PASSWORD=chalknboard
export REDIS_HOST=localhost REDIS_PORT=6379 SMTP_HOST=localhost SMTP_PORT=1025
export JWT_PRIVATE_KEY="$(cat private.der | base64 | tr -d '\n')" JWT_PUBLIC_KEY="..."
export DEV_SEED_ENABLED=true DEV_SEED_ADMIN_PASSWORD=changeme123
mvn spring-boot:run   # http://localhost:8080
```

**Frontend:**

```bash
cd frontend
npm install
npm run dev           # http://localhost:3000
```

Frontend env (`NEXT_PUBLIC_API_BASE_URL`, `NEXT_PUBLIC_TENANT_SUBDOMAIN=stxaviers`, `NEXT_PUBLIC_EXAM_BASE_URL`) is baked at `next build` time for Docker, runtime-overridable via `localStorage.cb_tenant_subdomain` in the browser.

## Verify it works
```bash
curl -s http://localhost:8080/actuator/health   # {"status":"UP"}
python3 docker/oap_smoke.py          # 16 passed — full candidate lifecycle
python3 docker/oap_sample_test.py    # 26 passed — scoring/rank/question-analysis oracle
mvn test                             # backend unit suite (~565 tests)
cd frontend && npm run test && npm run lint && npm run typecheck && npm run build
```

The suite includes a Testcontainers context-load test (`ChalknBoardApplicationContextTest`) that boots
the real app against Postgres/Redis containers — the wiring guard. On Colima it needs the daemon
address and Ryuk disabled, otherwise it silently skips:

```bash
export DOCKER_HOST=unix://$HOME/.colima/default/docker.sock TESTCONTAINERS_RYUK_DISABLED=true
mvn test
```

`ModulithArchitectureTest` verifies the module DAG (no cycles) and that cross-module access
goes only through named interfaces (`ports`, `use-cases`, `domain`, `model`) or the open
`shared` kernel — no `allowedDependencies` (they reject named-interface use in Modulith 2.x).

Note: the exam-state scheduler ticks every 30 s, so the smoke test waits ~30 s for `PUBLISHED → LIVE`.

## Logging

- Default profile (native `mvn spring-boot:run`): human-readable lines with `[trace=… tenant=…]`.
- `prod` profile (`SPRING_PROFILES_ACTIVE=prod`, default in `docker-compose.oap.yml`): ECS JSON to stdout — `traceId`/`tenantId` become top-level fields for Loki/ELK.
- Every request gets a trace id (`RequestIdFilter`; honours incoming `X-Request-Id`) that also appears as `traceId` in all `{"error": …}` bodies. Readable docker logs: `SPRING_PROFILES_ACTIVE=dev docker compose --env-file docker/.env -f docker-compose.oap.yml up`.

## Observability (metrics + logs)

Side-stack in `docker-compose.observability.yml` (start the app stack first — it owns `oap-net`):

```bash
docker compose -f docker-compose.observability.yml up -d
```

| UI | URL | Creds |
|---|---|---|
| Grafana | http://localhost:3000 | admin / admin |
| OpenObserve | http://localhost:5080 | root@example.com / Complexpass#123 (org `default`) |
| Prometheus | http://localhost:9090 | — |

- **Metrics:** backend exposes `/actuator/prometheus` (JVM, Tomcat, Hikari, `http.server.requests` + `oap.*` business counters: exam lifecycle, sessions, answers, invitations, results, login failures, rate-limit/email/job failures). Grafana ships two provisioned dashboards: *OAP Service Health* and *OAP Business Funnel*. Postgres/Redis exporters included. Business events are counted by a single AspectJ aspect (`BusinessMetricsAspect`, observability module) observing service/adapter methods — services carry zero metrics code; the only direct call is in `RateLimitFilter`, which Spring AOP cannot advise (instantiated with `new`, private path). Counting engine is the framework-free `MetricsRecorder` port bridged by `MicrometerMetricsRecorder`. No tenant/exam ids as tags (cardinality); drill down via logs.
- **Logs:** backend ships stdout via the `fluentd` Docker driver → `oap-fluent-bit` (parses the ECS JSON, mirrors to its own stdout) → OpenObserve stream `oap_logs`. Search with SQL, e.g. `select message, traceid from oap_logs where traceid = '…'`. Caveats: `docker logs oap-backend` no longer works (use `docker logs oap-fluent-bit` or OpenObserve); field names are lowercased in OpenObserve (`traceid`, not `traceId`). The backend reconnects its log driver on restart; if fluent-bit is recreated, recreate the backend too.
- Local-only note: `/actuator/prometheus` is unauthenticated — restrict it before exposing beyond localhost.

## Connection bulkhead

One routing `DataSource` fronts three Hikari pools (`DataSourceConfig`): `oap-write` (3, request writes), `oap-read` (2, `@Transactional(readOnly = true)` reads), `oap-bg` (2, schedulers + job handlers flagged via `BackgroundRoute`). Background work can never starve live exam traffic, and read/write splitting is already in place for a future replica (`DB_READ_URL` defaults to `DB_URL`). Background `@Scheduled` pollers also run on their own bounded `oap-jobs-*` pool (4 threads), not the default single scheduler thread. Sizes via `DB_POOL_WRITE_SIZE` / `DB_POOL_READ_SIZE` / `DB_POOL_BG_SIZE` (compose sets 3/2/2). Pool saturation is visible in Grafana (`hikaricp_*` by `pool`).

## Flows (happy path)

**Admin:** login → `Exams → New` (window start must be future, umbrella ≥ 300 s) → Questions tab (manual or CSV import) → Candidates tab (manual or CSV upload) → **Publish** (needs ≥1 question, ≥1 candidate) → wait for `LIVE` → monitor → **Force-close** → Reports (summary / rank list / question analysis / CSV export).

**Candidate:** receive invite email (Mailpit) → `/invite?token=…` → verify → `/runner` start → answer (umbrella + per-question timers enforced server-side) → submit → `/result` (score/answers only if exam config allows).

## Troubleshooting

| Symptom | Fix |
|---|---|
| `JWT_PRIVATE_KEY is required` at compose time | You forgot `--env-file docker/.env`, or `.env` has empty keys |
| Smoke test stuck waiting for `LIVE` | Normal — scheduler is 30 s; wait one tick |
| `EXAM_WINDOW_IN_PAST` on publish | Window start must be in the future at publish time |
| `EXAM_HAS_NO_QUESTIONS / CANDIDATES` | Add ≥1 of each before publishing |
| Candidate can't start | Exam must be `LIVE` (not `PUBLISHED`/`SCHEDULED`) |
| Port clash on 8080/3001/8025 | Legacy `chalknboard` stack may be running — `docker ps`, stop one of them |

Secrets: `docker/.env` is gitignored — never commit it. See `docs/` (PRD, HLD/LLD, persona guide) and `frontend/README.md` for detail.
