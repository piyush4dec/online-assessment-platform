---
name: load-test
description: Use when asked to load-test, stress-test, benchmark, or measure concurrency/throughput/capacity of the online assessment platform (candidate exam flow), or to gather per-service resource metrics for cloud cost optimisation. Trigger keywords: load test, stress test, benchmark, 20k concurrent users, k6, throughput, capacity, rps, resource metrics, right-size, cloud cost.
---

# Load test (candidate exam flow)

Drives the real candidate exam journey — **verify → start → answer each question** —
against the running `oap` stack with **k6**, at a chosen number of concurrent virtual users (VUs).
Also captures per-service resource metrics used for cloud right-sizing / cost optimisation.

> **Key lesson (see `docs/load-test-report.html`):** a single macOS host cannot *originate* 20k
> connections, so the generator must run **inside the compose network**. But at 20k the generator
> also needs ~4 vCPU / ~4 GiB, which is enough to starve — and even crash — the target VM. Treat
> 20k as a **distributed / managed** test; use the in-network container here for ≤ ~10k.

Bundled files (all stdlib / no pip dependencies):

| File | Purpose |
| --- | --- |
| `scripts/setup_exam.py` | Create a LIVE exam + bulk-insert N candidates with invite tokens; writes a token file for k6 |
| `scripts/exam.js` | k6 scenario: each VU runs one full exam |
| `scripts/docker-compose.loadtest.yml` | Compose override: raises API rate limits **and** tunes backend heap/GC/pool, Tomcat conns, Postgres for concurrency |
| `scripts/sample_resources.sh` | Samples `docker stats` to a log for the duration of a run |
| `scripts/run.sh` | One-shot orchestrator (override + setup + smoke + full + stats + restore) |

Full results and analysis: `docs/load-test-report.html` (served by `oap-docs` at
`http://localhost:8085/load-test-report.html`).

## Prerequisites

- `oap` stack up; backend healthy on `http://localhost:8080` (`curl -s http://localhost:8080/actuator/health` → 200).
- Docker + the `grafana/k6` image (`docker pull grafana/k6:latest`) — the generator runs as a container.
- Seeded admin: tenant `stxaviers`, `admin@stxaviers.edu` / `changeme123` (`DEV_SEED_*`).
- Postgres reachable via `docker exec oap-db psql -U chalknboard -d chalknboard` (no host port).
- **Colima does not export `/tmp`** — mount a directory under `$HOME` (e.g. `~/oap-loadtest`).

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

Every request carries `X-Tenant-Subdomain: stxaviers`.

## Resource tuning for concurrency (what the override does)

The default stack cannot survive a 20k burst: the backend heap is ~256 MiB
(`MaxRAMPercentage=40` of `mem_limit 640m`), GC is `SerialGC`, the Hikari pool is 5, and Tomcat's
connection limits are below 20k. `scripts/docker-compose.loadtest.yml` changes:

| Setting | Default | Load-test |
| --- | --- | --- |
| backend `mem_limit` | 640m | **6g** |
| `JAVA_OPTS` | `MaxRAMPercentage=40 ... UseSerialGC ... TieredStopAtLevel=1` | `MaxRAMPercentage=70 ... UseG1GC` (`ActiveProcessorCount` = vCPU) |
| Hikari pool / conn timeout | 5 / 30s | **100** / 120s |
| Tomcat `max-connections` / `accept-count` | 8192 / 100 | **25000 / 2000** |
| Postgres | `max_connections=100` | **400**, `shared_buffers=512MB`, `effective_cache_size=3GB` |
| rate limits | 10/60/300 per min | **1e9** per min |

Expected JVM heap with `mem_limit 6g` + `MaxRAMPercentage=70` ≈ **4.5 GiB** (verify with
`docker exec oap-backend sh -c 'java $JAVA_OPTS -XX:+PrintFlagsFinal -version 2>/dev/null | grep MaxHeapSize'`).
Sizing (what this exercise actually showed): **memory is the binding constraint** — budget **~8 GiB** for the
app stack (backend heap ≥ 4 GiB ⇒ container ~6 GiB, plus Postgres/Redis/OS). CPU was **not isolated**: the
8 vCPU / 16 GiB used here (`colima start --cpu 8 --memory 16`) only covered target **plus a co-located
generator**, so treat the app's core count as unproven — run the generator off-box and measure. Revert the
box afterwards (`colima start --cpu 4 --memory 6`).

## Runbook

### 0. Apply the override (rate limits + concurrency tuning)

```bash
docker compose --env-file docker/.env \
  -f docker-compose.oap.yml \
  -f .opencode/skills/load-test/scripts/docker-compose.loadtest.yml \
  up -d db backend
```

**Always revert** (section 5) when finished.

### 1. Seed the exam + candidates

```bash
python3 .opencode/skills/load-test/scripts/setup_exam.py --candidates 20000 --out ~/oap-loadtest/candidates.json
# → prints EXAM_ID=... and writes {"token","email"} records
# → waits until the exam is LIVE (window opens ~30s out; scheduler activates within ~60s)
```

Candidate insertion is a single `INSERT ... SELECT FROM generate_series(1,N)` with
`invite_token = gen_random_uuid()::text` (exactly the app's UUID format), so 20k rows take seconds.
`--out FILE` overrides the token file path; `--base-url/--tenant/--admin-email/--admin-password`
override addressing. Put `--out` under `$HOME` so the k6 container can read it.

### 2. Smoke test (validates flow + data + in-network path)

```bash
IMAGE=grafana/k6:latest
docker run --rm --network oap-net -v ~/oap-loadtest:/scripts \
  -e BASE=http://backend:8080 -e EXAM_ID=<id> -e CANDIDATES_FILE=/scripts/candidates.json \
  -e VUS=100 -e MAXDURATION=3m --ulimit nofile=1048576:1048576 \
  "$IMAGE" run /scripts/exam.js
# expect: checks 700/700, http_req_failed 0.00%, avg ~130ms
```

Copy `scripts/exam.js` into `~/oap-loadtest/` first (the mount must contain both the script and
`candidates.json`).

### 3. Full run + resource sampling

```bash
# sample container CPU/RSS in the background
.opencode/skills/load-test/scripts/sample_resources.sh /tmp/loadtest-stats.log 900 5 &

# cap the generator (--cpus/--memory) so it doesn't take the whole VM
docker run --rm --network oap-net -v ~/oap-loadtest:/scripts --cpus 4 --memory 8g \
  -e BASE=http://backend:8080 -e EXAM_ID=<id> -e CANDIDATES_FILE=/scripts/candidates.json \
  -e VUS=20000 -e MAXDURATION=15m --ulimit nofile=1048576:1048576 \
  grafana/k6 run --summary-export=/scripts/summary.json /scripts/exam.js
```

Environment variables understood by `exam.js`: `BASE` (default `http://localhost:8080`),
`TENANT` (`stxaviers`), `EXAM_ID`, `CANDIDATES_FILE`, `VUS` (20000), `MAXDURATION` (15m).
Scenario executor is `per-vu-iterations` (N VUs × 1 iteration) — each VU takes exactly one exam.

### 4. Read the results

- `checks_succeeded` / `http_req_failed` — correctness under load.
- `http_req_duration` p(95)/p(99) — latency (**60s client timeout** is the default; timeouts show as failures).
- `iterations` vs dropped — completed exams.
- `docker stats` log — per-service RSS/CPU (see cost section).
- Backend log for the real story: `docker logs oap-backend 2>&1 | grep -iE 'OutOfMemory|error'`.

### 5. Cleanup / restore (important)

```bash
# revert the load-test override (back to application.yml + 640m defaults)
docker compose --env-file docker/.env -f docker-compose.oap.yml up -d db backend

# flush limiter keys
docker exec oap-redis redis-cli --scan --pattern 'rate:*' | xargs -r docker exec -i oap-redis redis-cli DEL

# optionally close/delete the test exam (as admin, via the API) or leave it LIVE for a demo
```

## What actually breaks at 20k (measured)

| Symptom | Cause | Fix |
| --- | --- | --- |
| Every request hits the **60s timeout**; `start ok 0%` | backend **`OutOfMemoryError: Java heap space`** — 20k in-flight requests need more than 1.4 GiB (NIO socket buffers ≈ 16 KB/conn ≈ 320 MiB alone) | heap ≥ 4 GiB (`mem_limit 6g`, `MaxRAMPercentage=70`) |
| Backend pegged at ~100% of **one** core | `UseSerialGC` + `TieredStopAtLevel=1` under heap pressure | `UseG1GC` |
| Low throughput even without OOM | Hikari pool 5 caps concurrent DB writes; generator steals ~4–5 cores | pool 100 + Postgres 400; run generator off-box |
| Docker VM restarts mid-run | generator (~4 GiB) + stack co-located on one VM | distribute the generator, or ≥ 8 vCPU / 16 GiB for the target alone |

## Resource metrics & cloud cost optimisation

Idle / steady state (dev box): backend 271 MiB fresh (up to ~397 MiB warm), frontend 146 MiB,
Postgres 64 MiB, Redis ~5 MiB, mailpit ~10 MiB, docs ~5 MiB ⇒ **≈ 0.62 GiB, < 3% CPU**.

| Service | Idle RSS | Suggested cloud shape | Keep-alive? |
| --- | --- | --- | --- |
| backend (Spring Boot 4 / JVM 25) | 271 MiB fresh, ~397 MiB warm | 512–640 MiB, 0.5–1 vCPU at idle; **≥ 6 GiB for a 20k burst** | scale-to-zero off-window |
| frontend (Next.js standalone) | 146 MiB | 256 MiB, 0.25 vCPU | yes |
| Postgres 16 | 64 MiB idle | managed `db.t4g.micro` + gp3 | yes (stateful) |
| Redis 7 | ~5 MiB | `cache.t4g.micro` | yes (session hot-state) |
| mailpit | ~10 MiB | **drop in prod** (use SES/SMTP) | no |
| docs (nginx) | ~5 MiB | **S3 + CloudFront** instead of a container | no |

- The app is **stateless** (session state in Redis) — the backend scales horizontally behind an ALB.
  Prefer many small tasks over one huge VM.
- Use Graviton (arm64) for ~20% cheaper compute at equal performance.
- Throughput caveats that drive cost: **Hikari pool** gates DB writes, and the rate limiter INCRs a
  **single Redis key per IP** (`rate:api:<ip>`) on every request — shard it or use another limiter at scale.

## Known limitations (read before promising 20k on a laptop)

A single macOS host **cannot** originate 20,000 concurrent connections:

- macOS ephemeral ports = `49152–65535` = **16,384** total → `connect: connection refused` past that.
- `kern.ipc.somaxconn = 128` → accept-queue overflow → `connection reset`.
- Colima's `docker-proxy` loopback hop collapses under a 20k connect storm and can **crash the Docker
  daemon** (observed — recover with `colima restart`).

**In-network generation removes the port ceiling**, but co-locating generator + target at 20k still
destabilises the VM (observed even at 8 vCPU / 16 GiB). To actually measure 20k, do **one** of:

1. **Distribute** generators (several hosts/containers, each ≤ ~10k VUs).
2. **Managed** load testing (Grafana Cloud k6, k6 Operator on Kubernetes).
3. Use the in-network container here for **≤ ~10k** VUs only.

## Troubleshooting

- **Backend `OutOfMemoryError: Java heap space`** → heap too small for the VU count; raise
  `mem_limit`/`MaxRAMPercentage` and switch to G1 (see override).
- **All requests `429 RATE_LIMIT_EXCEEDED`** → override not applied; confirm
  `docker exec oap-backend sh -c 'echo $SPRING_APPLICATION_JSON'` shows the raised limits.
- **k6 "moduleSpecifier couldn't be found"** → the mount is empty because `/tmp` isn't exported by
  Colima; mount a directory under `$HOME`.
- **100% `connection refused` at ~16k+ VUs (host generator)** → ephemeral-port / somaxconn limit; use
  the in-network container instead.
- **Docker socket dead / VM restarts mid-run** → `colima restart`, reduce VUs, or move the generator off-box.
- **`EMAIL_MISMATCH`** → the token file's emails must match `exam_candidates.email` exactly.
- **Exam never LIVE** → scheduler runs every 30s; ensure the window has opened and poll again.
