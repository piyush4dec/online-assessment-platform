---
name: demo-assessment
description: Use when asked to create a demo exam or assessment for N candidates, seed candidates with invite links, or stand up a client demo of the online assessment platform (rank list, results dashboard). Trigger keywords: demo exam, demo assessment, N candidates, client demo, seed candidates, invite links, sample candidates.
---

# Demo assessment generator

Creates a real, published exam on the running chalknboard stack with a chosen number of
candidates, then either leaves it **LIVE** for a client to attempt or **simulates** every
attempt and force-closes so the results dashboard and rank list are populated.

Bundled script (stdlib only, no dependencies): `scripts/create_demo_exam.py`

## Prerequisites

- The `oap` stack is up and the backend answers on `http://localhost:8080`.
- A seeded institution admin exists: tenant subdomain `stxaviers`,
  `admin@stxaviers.edu` / `changeme123` (from `DEV_SEED_*`).

The script checks reachability first: if the backend is down it prints the start command below
and exits with status 2 instead of tracing back.

## Start the stack if it is not running

From the repository root:

```bash
docker compose --env-file docker/.env -f docker-compose.oap.yml up -d --build
```

Then wait until it reports healthy:

```bash
docker compose --env-file docker/.env -f docker-compose.oap.yml ps
curl -s http://localhost:8080/actuator/health      # expect {"status":"UP", ...} (takes ~30-60s)
```

Notes:
- `--env-file docker/.env` is required — the compose file interpolates `${JWT_PRIVATE_KEY}`/
  `${JWT_PUBLIC_KEY}`; without it the stack fails before starting. If `docker/.env` is missing,
  create it from `docker/.env.example` (which documents generating the base64-encoded RSA keys).
- First boot also runs the dev seed, so the `stxaviers` tenant and admin exist afterwards.
- To just confirm a running stack: `curl -s http://localhost:8080/actuator/health`.
- Stop it later with `docker compose --env-file docker/.env -f docker-compose.oap.yml down`.

## Quick start

Interactive demo (client attempts it themselves):

```bash
python3 .opencode/skills/demo-assessment/scripts/create_demo_exam.py --candidates 25
```

Prints the admin login plus a per-candidate invite link
(`http://localhost:3000/invite?token=<token>&examId=<id>`) and leaves the exam LIVE. The
candidate opens the link, types **the matching email** (shown next to the link), verifies,
and starts.

Results demo (populate the dashboard before the client joins):

```bash
python3 .opencode/skills/demo-assessment/scripts/create_demo_exam.py --candidates 50 --simulate --seed 42
```

`--simulate` auto-answers each candidate with a random skill level, force-closes, waits for the
asynchronous results worker, and prints the summary and top ranks.

## Options

| Flag | Default | Purpose |
| --- | --- | --- |
| `--candidates N` | 10 | number of candidates (`demo001@example.com` …) |
| `--simulate` | off | auto-answer all candidates, then force-close |
| `--keep-live` | off | with `--simulate`, do not force-close (leave results pending) |
| `--seed INT` | random | make simulated scores reproducible |
| `--accuracy-min` / `--accuracy-max` | 0.35 / 0.95 | skill spread for simulated candidates |
| `--name TEXT` | timestamped | exam name shown in the admin console |
| `--questions FILE` | built-in bank | custom question bank (JSON, see below) |
| `--window-minutes` | 120 | how long the exam stays open |
| `--umbrella-secs` | 1800 | per-candidate total time (config minimum is 300) |
| `--base-url` / `--tenant` / `--admin-email` / `--admin-password` | local defaults | override stack addressing |
| `--exam-base-url` | `http://localhost:3000` | frontend URL used in invite links |

## Custom question bank

Pass `--questions my_bank.json`. Labels are `A`…`F` (2–6 options). Rules enforced by the API:

- `MCQ_SINGLE` needs exactly one correct option; `MCQ_MULTI` needs at least two; `TRUE_FALSE`
  needs exactly two options and one correct.
- `marksOverride` may be `null` (use exam `marksPerCorrect`) or an integer > 0.

```json
[
  { "text": "What is 2 + 2?", "type": "MCQ_SINGLE", "timeLimitSecs": 60, "marksOverride": null,
    "options": [ {"label":"A","text":"3","correct":false},
                 {"label":"B","text":"4","correct":true} ] }
]
```

## How results get revealed (explain this to the client)

Candidates finish their own attempt when they submit the last answer or the umbrella timer
fires, but results are only computed when **the exam closes** — either:

- the admin force-closes it (any in-progress attempts are auto-submitted, remaining questions
  marked unanswered), or
- the scheduler auto-completes it when the window ends.

Until then the candidate's result page shows "Your result is being computed"
(`RESULT_NOT_YET_COMPUTED`); the admin reports endpoint returns `RESULTS_NOT_COMPUTED`. The
script's `wait_for_results` handles the brief async delay after closing.

## Presenting the demo

1. Run with `--simulate` to pre-fill the dashboard, then open `http://localhost:3000/admin`
   → the exam → **Reports** tab for summary, rank list, and per-question analysis.
2. Or run interactively and hand the client the invite links; they attempt as a candidate.
3. Invitation emails are captured in Mailpit at `http://localhost:8025`.

## Troubleshooting

- **`EMAIL_MISMATCH`** on verify: the email typed must match the one in the invite link.
- **Exam never goes LIVE**: the scheduler runs every 30s; the script starts the window ~8s out
  and polls up to 120s. Confirm the backend is healthy.
- **`INVALID_MARKS` / `MCQ_MULTI_NEEDS_TWO_CORRECT`**: fix the custom bank per the rules above.
- **`RESULTS_NOT_COMPUTED`**: expected until close + the async worker finishes; the script polls.
- Sessions use `X-Tenant-Subdomain`; the script sets it from `--tenant` on every call.

See `docs/MVP1_Persona_Usage_Guide_and_Sample_Test.md` for the persona flows and the reference
10-question bank this default matches.
