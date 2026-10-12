# Handoff — ChalkNBoard Online Assessment Platform

Session date: 2026-10-13
Scope of this session: (1) build/run a separately-named Docker stack for the current backend + new
Next.js frontend and smoke-test it end to end; (2) replace a `@Lazy`-annotation workaround for a
cross-context circular dependency with a real architectural fix; (3) document handoff.

---

## 1. TL;DR / current state

- The full stack builds, boots and passes an end-to-end candidate→admin smoke test (16/16) under a new
  Docker project named **`oap`** (kept separate from the legacy `chalknboard` stack).
- The exam context's circular dependency is fixed fundamentally (no `@Lazy` anywhere). Backend context
  now loads cleanly; see §4.
- Backend unit suite: **538 tests, 0 failures** (`mvn test`).
- Frontend: typecheck, lint (0 errors), 16 unit tests, production build all green.
- All work is **uncommitted** — see §8 before starting anything.

---

## 2. Run the whole stack (Docker `oap`)

Prerequisites: Docker running; a `docker/.env` with base64-encoded RSA keys (see `docker/.env.example`).

```bash
# from the repo root
docker compose --env-file docker/.env -f docker-compose.oap.yml up -d --build
```

- Frontend: http://localhost:3000
- Backend API: http://localhost:8080  (health: http://localhost:8080/actuator/health)
- Mailpit (captured email): http://localhost:8025

Manage it:

```bash
docker compose --env-file docker/.env -f docker-compose.oap.yml ps
docker compose --env-file docker/.env -f docker-compose.oap.yml logs -f backend
docker compose --env-file docker/.env -f docker-compose.oap.yml down        # keep data volume
docker compose --env-file docker/.env -f docker-compose.oap.yml down -v     # wipe DB too
```

Dev seed (enabled by the compose file) provisions on first boot:

- subdomain `stxaviers`
- admin login `admin@stxaviers.edu` / `DEV_SEED_ADMIN_PASSWORD` (compose default `changeme123`)

Gotcha: the compose file interpolates `${JWT_PRIVATE_KEY}` / `${JWT_PUBLIC_KEY}` from the env file. If
you omit `--env-file docker/.env` the interpolation fails before containers start.

Files: `Dockerfile` (backend, multi-stage, non-root), `frontend/Dockerfile`, `.dockerignore`,
`frontend/.dockerignore`, `docker-compose.oap.yml`, `docker/.env` (gitignored), `docker/.env.example`.

---

## 3. End-to-end smoke test

`docker/oap_smoke.py` is a dependency-free Python script that exercises the whole candidate lifecycle
against a running backend:

```
login → create exam → add question → add candidate → publish → invite token
→ wait LIVE (scheduler) → verify + start session → status → submit answer
→ assert result withheld → force-close → result computed → admin reports
```

Run it:

```bash
python3 docker/oap_smoke.py
# RESULT: 16 passed, 0 failed
```

It assumes the `oap` backend on `localhost:8080`, tenant `stxaviers`, and admin `changeme123`. It is
the fastest way to validate a change that touches wiring, lifecycle, or the session/result path. The
scheduler runs every 30 s, so step 7 can take up to ~30 s.

`docker/oap_sample_test.py` is the larger oracle for
`docs/MVP1_Persona_Usage_Guide_and_Sample_Test.md`: it seeds the 10-question / 3-candidate sample
test, replays each answer sheet (with deliberate blanks), force-closes, and asserts every
per-candidate result, the summary, the rank list, and the question analysis (`26 passed, 0 failed`).

---

## 4. Architecture: the exam-context circular dependency (fixed this session)

### Root cause (a class-design failure, not a wiring accident)

`ExamApplicationService` carried two responsibilities at once:

1. exam **write orchestration** — create/edit/publish/pause/resume/close and scheduled transitions; and
2. the **cross-context read service** (`GetExamUseCase`) that other contexts called.

Combined with consumers, this produced cycles at the bean level:

```
exam → question   (publish validates question counts)   and   question → exam (reads status)
exam → session    (pause/resume/close drive sessions)   and   session  → exam (reads config/state)
```

`@Lazy` on the constructor params and the port `@Bean` methods only deferred instantiation; the
bidirectional design remained (and would bite again on any new consumer).

### The fix: a leaf read contract, `ExamQueryPort`

Cross-context readers now depend on a narrow, dependency-free read contract implemented directly over
`ExamRepository` (a leaf), instead of on the exam orchestrator:

- New: `exam/domain/ports/in/ExamQueryPort.java` — `statusForCurrentTenant(...)` (tenant-scoped) and
  `runtimeView(...)` returning an immutable `ExamRuntimeView` (id, name, status, config, window).
- New: `exam/infra/query/ExamQueryAdapter.java` — implemented over `ExamRepository`; depends on nothing
  that depends back on the exam context.
- New bean in `ExamModuleConfig`; all `@Lazy` removed from the config and from
  `ExamApplicationService`.
- Migrated consumers to the new port: `question/infra/ExamStatusAclAdapter`,
  `session/infra/ExamStateAclAdapter`, `result/infra/ResultExamAclAdapter`,
  `notification/infra/ExamDetailsAdapter` (and their `*Config` beans).

`GetExamUseCase` / `ExamApplicationService` is now used **only** by the admin REST controller (driving
adapter), which is correct.

### Resulting graph (acyclic)

```
REST ────────────────────────────────┐
exam (ExamApplicationService) ───────┼─→ QuestionQueryUseCase ─→ ExamQueryPort
  │                                  │
  ├─→ CandidateCountUseCase          │
  └─→ AutoSubmitAllUseCase(session) ─┴─→ ExamQueryPort, QuestionPort, CandidatePort
result ─→ ExamQueryPort, Question, Session, Candidate
notification ─→ ExamQueryPort, Candidate
ExamQueryPort ─→ ExamRepository   (leaf)
```

### Invariant to preserve going forward

> **A context must not depend on another context's write/orchestration service to read state.**
> Publish a focused read port (implemented over that context's repository) and let consumers depend on
> that. If you are tempted to add `@Lazy` to make Spring start, the design is wrong — find the
> bidirectional read edge and invert it.

### Important testing gap

`mvn test` never boots the Spring context (the suite is pure unit tests), so **bean cycles are invisible
to it** — this is exactly why the cycle only showed up at runtime. Verify wiring-dependent changes with
the Docker stack, not (only) with `mvn test`. Recommended follow-up: add a `@SpringBootTest`
context-load test (with Testcontainers for Postgres/Redis, or a stub profile) to catch cycles in CI.

---

## 5. Other fixes from this session

| Area | Problem | Fix |
| --- | --- | --- |
| Session creation 500 | `exam_sessions.ip_address` was Postgres `inet`, but the JPA entity bound a `String`, so any session insert failed (`column "ip_address" is of type inet but expression is of type character varying`) | New migration `V3__fix_session_ip_address.sql` alters the column to `VARCHAR(45)`; entity mapping updated in `SessionEntity` |
| Candidate token lifetime | `exam-token-ttl` was `15m`, but there is no candidate refresh endpoint; a candidate could be locked out mid-exam | `application.yml` now `${EXAM_TOKEN_TTL:4h}` (the umbrella timer already bounds an attempt) |
| Stale artifact | `ExamApplicationService.java.tmp` committed to the tree | deleted |

Migration note: `V1__init_schema.sql` was **not** edited (that would break Flyway checksum validation on
already-migrated databases); the `inet → varchar` change is delivered as `V3`.

---

## 6. Verification status

| Check | Command | Result |
| --- | --- | --- |
| Backend unit tests | `mvn test` | 538 passed, 0 failed |
| Backend compiles (incl. tests) | `mvn test-compile` | BUILD SUCCESS |
| No lazy wiring | `grep -rn "@Lazy" src/main/java` | none (only a comment in `ExamModuleConfig`) |
| Context boots | Docker backend logs | `Started ChalknBoardApplication` — no `BeanCurrentlyInCreation` |
| E2E smoke | `python3 docker/oap_smoke.py` | 16 passed, 0 failed |
| Frontend unit tests | `cd frontend && npm run test` | 16 passed |
| Frontend lint / typecheck / build | `npm run lint`, `npm run typecheck`, `npm run build` | 0 errors / clean / success |
| Frontend routes | curl `/`, `/admin/login`, `/admin`, `/invite`, `/runner`, `/result` | all HTTP 200 |
| CORS | OPTIONS preflight from `localhost:3000` | allowed origin/methods/headers, credentials true |
| Email | Mailpit `http://localhost:8025/api/v1/messages` | invitation emails captured |

---

## 7. Known gaps / recommended next steps

1. **Add a Spring context-load test** (see §4) so wiring regressions fail in CI, not at runtime.
2. **Bring the runner/result flows under an automated browser test.** The Python smoke test covers the
   API contract; the React pages (`/invite`, `/runner`, `/result`) are only verified by manual curl/200
   checks right now.
3. **Document the `oap` stack in a root README.** There is currently no root `README.md`; `frontend/README.md`
   covers frontend env/scripts/backend prerequisites but not the Docker stack. This handoff covers it.
4. Legacy `chalknboard` stack still runs separately on the host (containers `chalknboard-*-local`,
   compose `docker-compose.local.yml` at `/Users/pmishra/IdeaProjects/chalknboard`). Do not confuse the
   two; the `oap` stack uses project name `oap` and images `oap-backend:local` / `oap-frontend:local`.
5. `chalknboard.scheduler.exam-state-ms` default is 30 s; a full smoke run waits for the scheduler. If
   you need faster local iteration, override it in the compose env.

---

## 8. Uncommitted work inventory (important before you start)

Nothing has been committed. `git status` at handoff:

**New (untracked):** `Dockerfile`, `.dockerignore`, `docker-compose.oap.yml`, `docker/` (incl. gitignored
`docker/.env` and committed `docker/.env.example`, `docker/oap_smoke.py`, `docker/oap_sample_test.py`),
`docs/MVP1_Persona_Usage_Guide_and_Sample_Test.md`, `frontend/` (whole new
Next.js app), `src/main/java/com/chalknboard/bootstrap/DevSeedRunner.java`,
`src/main/java/com/chalknboard/exam/domain/ports/in/ExamQueryPort.java`,
`src/main/java/com/chalknboard/exam/infra/query/ExamQueryAdapter.java`,
`src/main/resources/db/migration/V3__fix_session_ip_address.sql`.

**Modified (backend):** `ExamModuleConfig`, `ExamApplicationService` (removed `@Lazy`),
`question/ExamStatusAclAdapter`, `question/QuestionModuleConfig`, `session/ExamStateAclAdapter`,
`session/SessionConfig`, `session/SessionEntity`, `result/ResultExamAclAdapter`, `result/ResultConfig`,
`notification/ExamDetailsAdapter`, `notification/NotificationConfig`, `application.yml`.

**Modified (tests):** `session/infra/ExamStateAclAdapterTest`, `result/infra/ResultExamAclAdapterTest`,
`notification/infra/ExamDetailsAdapterTest` (fakes migrated to `ExamQueryPort`).

**Deleted:** `ExamApplicationService.java.tmp`.

**Pre-existing, unrelated to this session** (already dirty when this session began): `.idea/sqldialects.xml`
(staged), `auth/domain/User.java`, `candidate/application/CandidateResponse.java`,
`candidate/infra/CandidateControllerTest.java`. Review separately before committing.

Secrets: `docker/.env` holds generated JWT keys and the dev admin password and is gitignored
(`.env`/`.env.*`, with `!.env.example`). Never commit it.

---

## 9. Layout quick reference

```
Dockerfile                      backend image (multi-stage maven → temurin JRE, non-root, healthcheck)
docker-compose.oap.yml          the `oap` stack (db, redis, mailpit, backend, frontend)
docker/.env.example             key generation + dev-seed password template
docker/oap_smoke.py             end-to-end API smoke test (single candidate, 16 checks)
docker/oap_sample_test.py       sample-test oracle asserting docs/..._Sample_Test.md §6 (26 checks)
docs/MVP1_Persona_Usage_Guide_and_Sample_Test.md   persona guide + 10-question V&V sample test
frontend/                       Next.js app (see frontend/README.md)
src/main/java/.../exam/domain/ports/in/ExamQueryPort.java   the leaf read contract (see §4)
src/main/resources/db/migration/V3__fix_session_ip_address.sql
```
