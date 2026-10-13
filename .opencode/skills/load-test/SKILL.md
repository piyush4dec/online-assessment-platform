---
name: load-test
description: Use when asked to load-test, stress-test, benchmark, or measure concurrency/throughput/capacity of the online assessment platform (candidate exam flow), or to gather per-service resource metrics for cloud cost optimisation. Trigger keywords: load test, stress test, benchmark, 20k concurrent users, k6, throughput, capacity, rps, resource metrics, right-size, cloud cost.
---

# Load test (candidate exam flow)

Drives the real candidate exam journey — **verify → start → answer each question → auto-submit** —
against the running `oap` stack with **k6**, at a chosen number of concurrent virtual users (VUs).
Also captures per-service resource metrics used for cloud right-sizing / cost optimisation.

Bundled files (all stdlib / no pip dependencies):

| File | Purpose |
| --- | --- |
| `scripts/setup_exam.py` | Create a LIVE exam + bulk-insert N candidates with invite tokens; writes a token file for k6 |
| `scripts/exam.js` | k6 scenario: each VU runs one full exam |
| `scripts/docker-compose.loadtest.yml` | Compose override raising the API rate limits so VUs aren't 429'd |
| `scripts/sample_resources.sh` | Samples `docker stats` to a log for the duration of a run |
| `scripts/run.sh` | One-shot orchestrator (override + setup + smoke + full + stats + restore) |

Full results and analysis: `docs/load-test-report.html` (served by `oap-docs` at
`http://localhost:8085/load-test-report.html`).

## Prerequisites

- `oap` stack up; backend healthy on `http://localhost:8080` (`curl -s http://localhost:8080/actuator/health` → 200).
- `k6` installed (`brew install k6`) — v2.x.
- Seeded admin: tenant `stxaviers`, `admin@stxaviers.edu` / `changeme123` (`DEV_SEED_*`).
- Postgres reachable via `docker exec oap-db psql -U chalknboard -d chalknboard` (no host port).

Start the stack if needed:

```bash
docker compose --env-file docker/.env -f docker-compose.oap.yml up -d
docker compose --env-file docker/.env -f docker-compose.oap.yml ps   # wait until backend is healthy
```

## The flow each VU exercises

| # | Call | Auth |
| --- | --- | --- |
| 1 | `POST /api/v1/sessions/verify` `{inviteToken,email,examId}` | none |
| 2 | `POST /api/v1/sessions/start` `{inviteToken,email,examId}` → `{sessionId,token,question,...}` | none |
| 3 | `POST /api/v1/sessions/{sessionId}/answers` `{questionId,selectedOptions,timeTakenMs}` (one per question) | `Bearer <token>` |
| — | each answer returns the **next** question; the last returns `submitted:true, question:null` | |

Every request carries `X-Tenant-Subdomain: stxaviers`.

## Runbook

### 0. Raise the API rate limits (else everything 429s from one IP)

The limiter is `RateLimitFilter` (Redis fixed-window, keys `rate:api:<ip>`), configured at
`chalknboard.rate-limit.*`. Override it with a compose override and recreate **only** the backend:

```bash
docker compose --env-file docker/.env \
  -f docker-compose.oap.yml \
  -f .opencode/skills/load-test/scripts/docker-compose.loadtest.yml \
  up -d backend
```

The override sets `SPRING_APPLICATION_JSON` to `1e9/min` for login/submit/api. **Always revert**
(section 5) when finished.

### 1. Seed the exam + candidates

```bash
python3 .opencode/skills/load-test/scripts/setup_exam.py --candidates 20000
# → prints EXAM_ID=... and writes loadtest-candidates.json (list of {token,email})
# → waits until the exam is LIVE (window opens ~30s out; scheduler activates within ~60s)
```

Candidate insertion is a single `INSERT ... SELECT FROM generate_series(1,N)` with
`invite_token = gen_random_uuid()::text` (exactly the app's UUID format), so 20k rows take seconds.
`--out FILE` overrides the token file path; `--base-url/--tenant/--admin-email/--admin-password`
override addressing.

### 2. Smoke test first (validates the flow + candidate data)

```bash
EXAM_ID=<id> CANDIDATES_FILE=loadtest-candidates.json VUS=100 MAXDURATION=3m \
  k6 run .opencode/skills/load-test/scripts/exam.js
# expect: checks 700/700, http_req_failed 0.00%, avg ~200ms
```

### 3. Full run + resource sampling

```bash
# optional: sample container mem/cpu every 5s during the run
.opencode/skills/load-test/scripts/sample_resources.sh /tmp/loadtest-stats.log &

EXAM_ID=<id> CANDIDATES_FILE=loadtest-candidates.json VUS=20000 MAXDURATION=15m \
  k6 run --summary-export=/tmp/loadtest-summary.json \
  .opencode/skills/load-test/scripts/exam.js
```

Environment variables understood by `exam.js`: `BASE` (default `http://localhost:8080`),
`TENANT` (`stxaviers`), `EXAM_ID`, `CANDIDATES_FILE`, `VUS` (20000), `MAXDURATION` (15m).
Scenario executor is `per-vu-iterations` (N VUs × 1 iteration) — each VU takes exactly one exam.

### 4. Read the results

- `checks_succeeded` / `http_req_failed` — correctness under load.
- `http_req_duration` p(95)/p(99) — latency.
- `iterations` vs dropped — completed exams.
- `docker stats` log — per-service RSS/CPU (see cost section).

### 5. Cleanup / restore (important)

```bash
# revert the rate-limit override (back to application.yml defaults)
docker compose --env-file docker/.env -f docker-compose.oap.yml up -d backend

# flush limiter keys
docker exec oap-redis redis-cli --scan --pattern 'rate:*' | xargs -r docker exec -i oap-redis redis-cli DEL

# optionally close/delete the test exam (as admin, via the API) or leave it LIVE for a demo
```

## Resource metrics & cloud cost optimisation

Measured on this stack (Apple-silicon dev box, Colima 4 vCPU / 5.77 GiB). Use these to right-size:

| Service | Idle RSS | Suggested cloud shape | Keep-alive? |
| --- | --- | --- | --- |
| backend (Spring Boot 4 / JVM 25) | 271 MiB fresh, up to 397 MiB warm; `mem_limit 640m` | 512–640 MiB, 0.5–1 vCPU; **Graviton** for ~20% cheaper | scale-to-zero off-window |
| frontend (Next.js standalone) | 146 MiB | 256 MiB, 0.25 vCPU | yes |
| Postgres 16 | 64 MiB idle | managed `db.t4g.micro` + gp3 | yes (stateful) |
| Redis 7 | 5 MiB | `cache.t4g.micro` | yes (session hot-state) |
| mailpit | ~10 MiB | **drop in prod** (use SES/SMTP) | no |
| docs (nginx) | ~5 MiB | **S3 + CloudFront** instead of a container | no |

- **Whole stack steady-state ≈ 0.62 GiB RAM, < 3% idle CPU** → fits a 2 GB instance for demo, but
  put Postgres/Redis on managed services before any real traffic (the app is **stateless** — session
  state lives in Redis — so the backend scales horizontally behind an ALB).
- Sizing levers already in the stack: `mem_limit: 640m`, `-XX:MaxRAMPercentage=40` (heap ≈ 256 MiB),
  `-XX:+UseSerialGC`, `-XX:ActiveProcessorCount=2`, `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=5`.
- **Throughput caveats that drive cost, not just latency:**
  - **Hikari pool = 5.** Every start/answer is a DB write, so ~5 concurrent DB ops cap throughput;
    raise it (and Postgres `max_connections`) before buying bigger instances.
  - **Rate limiter hot key.** A single Redis key per IP (`rate:api:<ip>`) is INCR'd on *every* request;
    it serialises and throttles single-origin floods. Shard the key or use a different limiter at scale.
  - Scale **horizontally** (more small tasks) rather than vertically; virtual threads make each task
    cheap on CPU.

## Known limitations (read before promising 20k on a laptop)

A single macOS host **cannot** originate 20,000 concurrent connections:

- macOS ephemeral ports = `49152–65535` = **16,384** total → `connect: connection refused` past that.
- `kern.ipc.somaxconn = 128` → accept-queue overflow → `connection reset`.
- Colima's `docker-proxy` loopback hop collapses under a 20k connect storm and can **crash the Docker
  daemon** (observed — recover with `colima restart`).

To actually test ≥ 20k, do **one** of:

1. **Run k6 inside the compose network** (recommended, cheapest): attach a `grafana/k6` container to
   `oap-net` and target `http://backend:8080` — bypasses host loopback and the 16k port ceiling.
2. **Distribute** generators (several hosts/containers, each ≤ ~10k VUs).
3. **Managed** load testing (Grafana Cloud k6, k6 Operator on Kubernetes).

If you must stay local, widen the host: `sudo sysctl -w kern.ipc.somaxconn=1024 net.inet.ip.portrange.first=10240`
— this only buys ~5–15k and still shares CPU with the target.

## Troubleshooting

- **100% `connection refused` at ~16k+ VUs** → ephemeral-port / somaxconn limit (see above), not the app.
- **Docker socket dead / `Cannot connect to the Docker daemon`** → the VM crashed: `colima restart`, then re-`up -d`.
- **All requests `429 RATE_LIMIT_EXCEEDED`** → override not applied; confirm
  `docker exec oap-backend sh -c 'echo $SPRING_APPLICATION_JSON'` shows the raised limits.
- **`EMAIL_MISMATCH`** → the token file's emails must match `exam_candidates.email` exactly.
- **Exam never LIVE** → scheduler runs every 30s; ensure the window has opened and poll again.
- **k6 can't find the file** → pass an absolute `CANDIDATES_FILE` path.
