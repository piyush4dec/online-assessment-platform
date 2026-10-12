# ChalkNBoard Assessment Frontend

Next.js (App Router) front end for the ChalkNBoard online assessment platform. It is a monorepo
companion to the Spring Boot backend in the repository root and talks to its `/api/v1` API over
`X-Tenant-Subdomain` multi-tenancy.

## Stack

- Next.js 16 (App Router, Turbopack) + React 19
- TanStack Query v5 for server state
- Tailwind CSS v4 (hand-rolled UI kit — no Radix/sonner dependency)
- Vitest + jsdom for unit tests, ESLint (flat config) for linting

## Getting started

```bash
cd frontend
cp .env.example .env.local   # adjust values if needed
npm install
npm run dev                  # http://localhost:3000
```

### Run the full stack with Docker

The backend and this frontend can be brought up together with the `oap` Compose stack (Postgres, Redis,
Mailpit, backend, frontend). From the repository root:

```bash
docker compose --env-file docker/.env -f docker-compose.oap.yml up -d --build
```

Frontend http://localhost:3000, API http://localhost:8080, Mailpit http://localhost:8025. The stack
provisions the dev seed (`stxaviers` / `admin@stxaviers.edu`) on first boot. Run the end-to-end smoke
test with `python3 docker/oap_smoke.py`. See `HANDOFF.md` at the repository root for details.

### Environment variables

| Variable | Default | Purpose |
| --- | --- | --- |
| `NEXT_PUBLIC_API_BASE_URL` | `http://localhost:8080` | Backend base URL |
| `NEXT_PUBLIC_TENANT_SUBDOMAIN` | `stxaviers` | Value sent as the `X-Tenant-Subdomain` header |
| `NEXT_PUBLIC_EXAM_BASE_URL` | `http://localhost:3000` | Public URL used to build candidate invite links |

The active tenant can be overridden at runtime; it is persisted in `localStorage` under
`cb_tenant_subdomain` and sent on every request.

### Scripts

| Command | Description |
| --- | --- |
| `npm run dev` | Start the dev server on port 3000 |
| `npm run build` | Production build |
| `npm run start` | Serve the production build on port 3000 |
| `npm run lint` | ESLint |
| `npm run typecheck` | `tsc --noEmit` |
| `npm run test` | Vitest (single run) |

## Backend prerequisites

The backend needs PostgreSQL, Redis and SMTP, plus base64-encoded RS256 keys. To exercise the app
end-to-end without hand-crafting SQL, enable the dev seed which provisions a demo institution and
institution-admin on first boot.

Generate a key pair (base64-encoded DER: PKCS#8 private, X.509 public):

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out key.pem
openssl pkcs8 -topk8 -nocrypt -outform DER -in key.pem -out private.der
openssl rsa -in key.pem -pubout -outform DER -out public.der
JWT_PRIVATE_KEY=$(base64 -i private.der | tr -d '\n')
JWT_PUBLIC_KEY=$(base64 -i public.der | tr -d '\n')
```

Run the backend (from the repository root) with:

```bash
DB_URL=jdbc:postgresql://localhost:5432/chalknboard \
DB_USERNAME=chalknboard DB_PASSWORD=chalknboard \
REDIS_HOST=localhost REDIS_PORT=6379 \
JWT_PRIVATE_KEY="$JWT_PRIVATE_KEY" JWT_PUBLIC_KEY="$JWT_PUBLIC_KEY" \
DEV_SEED_ENABLED=true DEV_SEED_ADMIN_PASSWORD=changeme123 \
mvn spring-boot:run
```

The dev seed creates:

- subdomain: `stxaviers`
- admin login: `admin@stxaviers.edu` / (your `DEV_SEED_ADMIN_PASSWORD`)

Sign in at <http://localhost:3000/admin/login>.

## Routes

| Route | Audience | Purpose |
| --- | --- | --- |
| `/` | public | Landing page |
| `/admin/login`, `/admin/forgot-password` | admin | Authentication |
| `/admin` | admin | Exam list |
| `/admin/exams/new` | admin | Create exam |
| `/admin/exams/[examId]` | admin | Workspace: settings, questions, candidates, reports |
| `/invite?token=…&examId=…` | candidate | Verify email and start the exam |
| `/runner?token=…` | candidate | The live exam runner |
| `/result?token=…` | candidate | Result view |

## Auth model

- Admin access tokens are short-lived JWTs kept in memory (`api.ts`). A httpOnly refresh cookie is
  rotated on load so a page reload keeps the session alive.
- Candidate access is proven by `inviteToken` + typed email (`/sessions/verify` then `/sessions/start`).
  The issued exam token and session id are persisted per invite token in `localStorage`
  (`cb_candidate_session:<inviteToken>`) so a refresh can resync via `/sessions/{id}/status`.

## Adaptations from the legacy assessment frontend

This app mirrors the legacy chalknboard assessment UI but is wired to the current backend contract.
Notable differences:

- **No admin monitoring / recovery board.** The current backend exposes no attempt-board or
  recovery-list read API, so that UI was dropped.
- **Per-question timers are advisory.** The server enforces only the umbrella timer (and pauses); the
  runner's per-question countdown auto-advances the client, and umbrella expiry triggers auto-submit.
- **Results are asynchronous.** Results are computed once the exam is complete; early finishers poll
  `/sessions/{id}/result` until it stops returning `RESULT_NOT_YET_COMPUTED`.
- **Invite links include `examId`.** Verification requires the exam id, so invite links are built as
  `${EXAM_BASE_URL}/invite?token=…&examId=…`.
- **Candidate exam tokens outlive a single sitting.** `chalknboard.jwt.exam-token-ttl` defaults to `4h`
  (was `15m`) because there is no candidate refresh endpoint and the umbrella timer already bounds an
  attempt server-side.
