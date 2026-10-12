# MVP1 — Persona Usage Guide & Sample Validation Test

This document is two things in one:

1. **Persona usage guides** — step-by-step how each role uses the platform (what exists today in MVP1
   and what is planned for MVP2).
2. **A sample 10-question test with fully worked expected results** — designed to be loaded into the
   platform and used to **verify and validate** scoring, ranking, reporting and the candidate runner.

Grounded in the actual implementation: `ExamConfig`/`ExamWindow` rules, `AnswerScoring`,
`ExamResult`/`ExamSummary`, `ReportApplicationService`, and the REST contract under `/api/v1`.

---

## 0. Personas at a glance

| Persona | Role enum | Status in MVP1 | Primary surface |
| --- | --- | --- | --- |
| Institution Admin | `INSTITUTION_ADMIN` | **Implemented** | `/admin/*` (web), `/api/v1/exams/**`, `/api/v1/exams/{id}/reports/**` |
| Candidate | `CANDIDATE` | **Implemented** | `/invite`, `/runner`, `/result` (web), `/api/v1/sessions/**` |
| Invigilator | `INVIGILATOR` | Stub (no endpoints yet) | MVP2 |
| Super Admin | `SUPER_ADMIN` | Stub (no endpoints yet) | MVP2 |

Tenancy: every request is scoped to a tenant identified by the `X-Tenant-Subdomain` header (the web
app stores the tenant in `localStorage` under `cb_tenant_subdomain`). The dev seed provisions tenant
`stxaviers` and admin `admin@stxaviers.edu`.

Auth: admin endpoints require a JWT with role `INSTITUTION_ADMIN`; candidate endpoints require a
candidate exam token (role `CANDIDATE`). `/sessions/verify` and `/sessions/start` are public (they are
how a candidate obtains the exam token).

---

## 1. Persona: Institution Admin

### 1.1 What the admin can do

Create and configure exams, author/import questions, manage the candidate roster, publish, control the
live exam (pause/resume/force-close/archive), and read/export reports.

### 1.2 Sign in

1. Open `http://localhost:3000/admin/login`.
2. Enter tenant subdomain (default `stxaviers`), email and password.
3. Dev seed credentials: `admin@stxaviers.edu` / `changeme123` (or `DEV_SEED_ADMIN_PASSWORD`).
4. Forgot password is available at `/admin/forgot-password` (email reset link; captured by Mailpit in
   the local stack at http://localhost:8025).

### 1.3 Create an exam

`Admin → Exams → New` (`/admin/exams/new`). Fill:

| Field | Notes |
| --- | --- |
| Name | Required, non-blank. |
| Type | `MOCK` or `FINAL`. |
| Instructions | Rich text; sanitised server-side. |
| Window start / end | End must be after start. **Publish requires the start to be in the future.** |
| Umbrella duration (s) | Whole-exam timer. Minimum **300**. |
| Default question time (s) | Fallback per-question timer; must be `> 0`. |
| Marks per correct | Must be `> 0`; per-question override can replace it. |
| Show score to candidate | Whether the candidate sees their score. |
| Show correct answers | Whether the candidate result reveals answers. |
| Randomize questions / options | Off makes runs deterministic (recommended for V&V). |
| Allow recovery | Enables admin-approved reconnects. |
| Max recovery attempts | **1–3** (required even when recovery is off). |
| Grace window (s) | Reconnect grace. Minimum **60**. |
| Disconnect timeout (s) | Inactivity before a session is flagged disconnected. |
| Send reminder | 24 h-before reminder email. |

Defaults in the UI: `umbrellaDurationSecs 3600`, `defaultQuestionSecs 60`, `marksPerCorrect 1`,
`showScoreToCandidate true`, `showCorrectAnswers false`, `randomizeQuestions true`,
`randomizeOptions true`, `allowRecovery true`, `maxRecoveryAttempts 1`, `graceWindowSecs 300`,
`disconnectTimeoutSecs 120`, `sendReminder true`.

### 1.4 Author questions (Settings / Questions tabs)

Open the exam workspace `/admin/exams/{examId}`, then the **Questions** tab.

- **Manual**: text, type (`MCQ_SINGLE`, `MCQ_MULTI`, `TRUE_FALSE`), options A–F, mark the correct
  option(s), optional per-question time limit and marks override.
- **Bulk CSV import** (`POST /questions/import`, template at `GET /questions/template`):

  ```csv
  question_text,question_type,option_a,option_b,option_c,option_d,option_e,option_f,correct_answers,time_limit_secs,marks
  "What is 2 + 2?",MCQ_SINGLE,3,4,5,6,,,B,60,1
  "Pick the primes",MCQ_MULTI,2,4,5,9,,,A|C,,
  "The sky is blue",TRUE_FALSE,True,False,,,,,A,,
  ```

  Rules: 2–6 options; correct labels are pipe-separated (`A|C`); `MCQ_SINGLE` needs exactly 1 correct;
  `MCQ_MULTI` needs at least 2 correct; `TRUE_FALSE` needs exactly 2 options with exactly 1 correct.
  Questions can only be edited while the exam is `DRAFT`.

### 1.5 Manage candidates (Candidates tab)

- **Manual**: first name, last name, email (unique per exam), optional roll number, section.
- **Bulk CSV import** (`POST /candidates/upload`, template at `GET /candidates/template`):

  ```csv
  first_name,last_name,email,roll_number,section
  Asha,Rao,asha@example.com,CS-01,A
  Bilal,Khan,bilal@example.com,CS-02,B
  ```

### 1.6 Publish and run the exam

1. **Publish** (`POST /exams/{id}/publish`). Preconditions:
   - exam is `DRAFT`;
   - at least 1 active question (`EXAM_HAS_NO_QUESTIONS`);
   - at least 1 candidate (`EXAM_HAS_NO_CANDIDATES`);
   - window start is in the future (`EXAM_WINDOW_IN_PAST`).
2. On publish, invite tokens are issued and invitation emails are sent (asynchronously).
3. The scheduler advances the state automatically (`PUBLISHED → SCHEDULED → LIVE`); it runs every 30 s
   by default (`chalknboard.scheduler.exam-state-ms`). A candidate can only start when the exam is
   `LIVE`.
4. Live controls:
   - **Pause** (`POST /exams/{id}/pause`) — freezes every candidate's timer.
   - **Resume** (`POST /exams/{id}/resume`) — pushes deadlines forward by the paused duration.
   - **Force-close** (`POST /exams/{id}/force-close`) — submits all in-progress attempts and computes results.
   - **Archive** (`POST /exams/{id}/archive`) — from `COMPLETED`.
5. **Approve recovery** (`POST /sessions/{sessionId}/approve-recovery`) — for candidates with recovery enabled.

Exam lifecycle: `DRAFT → PUBLISHED → SCHEDULED → LIVE ⇄ PAUSED → COMPLETED → ARCHIVED`.

### 1.7 Reports (Reports tab)

`GET /api/v1/exams/{examId}/reports/...`:

| Endpoint | Returns |
| --- | --- |
| `/summary` | totals (registered/started/completed/not-started), avg/highest/lowest score |
| `/ranklist?page=&size=` | ranked rows: rank, name, roll, total, max, percentage, percentile |
| `/questions` | per question: correct/incorrect/unanswered counts, accuracy (= correct / (correct+incorrect)) |
| `POST /export?type=RANK_LIST\|QUESTION_ANALYSIS` | returns `{jobId}` |
| `/export/{jobId}` | `{status, url}`; `url` present when `READY` |

Export CSV columns — rank list: `rank,candidateName,rollNumber,totalScore,maxPossibleScore,percentage,percentile`;
question analysis: `questionId,correctCount,incorrectCount,unansweredCount,accuracy`.

---

## 2. Persona: Candidate

### 2.1 How a candidate gets in

The admin's publish generates a per-candidate **invite token** and emails an invite link:

```
${EXAM_BASE_URL}/invite?token=<inviteToken>&examId=<examId>
```

The candidate must open the link with both parameters and confirm the **email the invite was issued to**
(`EMAIL_MISMATCH` otherwise; `INVALID_INVITE_TOKEN` for a bad token).

### 2.2 Attempt flow

1. `/invite` — enter/confirm email → **Verify** (`POST /sessions/verify`) → **Start**
   (`POST /sessions/start`). Starting is allowed only when the exam is `LIVE` (`EXAM_NOT_LIVE`).
2. `/runner?token=<inviteToken>` — the live runner:
   - **Umbrella timer** = whole-exam deadline (`remainingMs`). When it hits zero the attempt auto-submits.
   - **Per-question timer** = advisory client countdown; when a question's time expires it auto-advances.
   - Submit an answer (`POST /sessions/{id}/answers`); the last question submission finalizes the attempt.
   - If the admin pauses, the candidate sees a frozen timer and the page resumes automatically
     (`GET /sessions/{id}/status` polling).
   - Tab switch / window blur events are recorded (proctoring signals).
   - Refresh-safe: the runner resumes from the stored session via `/sessions/{id}/status`.
3. `/result?token=<inviteToken>` — the result. Results are computed **only after the exam is
   complete** (force-close or window end). Until then the API returns `RESULT_NOT_YET_COMPUTED` and the
   page polls.

### 2.3 What the candidate sees

- Score is shown only if the exam has `showScoreToCandidate`.
- Correct answers are revealed only if `showCorrectAnswers`.
- A candidate can never read another candidate's result (the API hides it as `RESULT_NOT_YET_COMPUTED`).

### 2.4 Recovery (when enabled)

If `allowRecovery` is on and the candidate disconnects within the grace window, an admin can approve
recovery (`RECOVERY_ATTEMPTS_EXHAUSTED`, `GRACE_WINDOW_EXPIRED`, `RECOVERY_ATTEMPTS_EXHAUSTED` are the
guarding codes). Recovery is off in the sample test for determinism.

---

## 3. Persona: Invigilator (MVP2 stub)

Reserved role (`UserRole.INVIGILATOR`). Intended: live attempt monitoring, flagging, and recovery
approval assistance. **No endpoints exist yet** — invigilators cannot sign in to a dedicated surface.
Until then, monitoring/recovery is done by the Institution Admin.

## 4. Persona: Super Admin (MVP2 stub)

Reserved role (`UserRole.SUPER_ADMIN`). Intended: cross-tenant provisioning and platform operations.
**No endpoints exist yet.**

---

## 5. Sample Test — "MVP1 Sample Assessment" (10 questions)

Purpose: a deterministic, self-checking assessment whose expected outputs are known. Load it, run all
three candidates, then compare the platform's outputs with §6.4–§6.7.

### 5.1 Exam configuration (deterministic)

| Setting | Value | Why |
| --- | --- | --- |
| Name | MVP1 Sample Assessment | — |
| Type | `MOCK` | — |
| Umbrella duration | `1800` s | ample for manual testing; ≥ 300 |
| Default question time | `120` s | per-question overrides below |
| Marks per correct | `1` | base mark; overrides on Q5/Q6 |
| Show score to candidate | `true` | so results are visible for V&V |
| Show correct answers | `true` | so results are visible for V&V |
| Randomize questions | `false` | deterministic order |
| Randomize options | `false` | deterministic labels |
| Allow recovery | `false` | deterministic single attempt |
| Max recovery attempts | `1` | required field (1–3) |
| Grace window | `300` s | ≥ 60 |
| Disconnect timeout | `120` s | — |
| Send reminder | `false` | avoid an extra email during V&V |
| Window | start in the future at publish; end after | publish requires a future start |

> Note: because publish requires a future window start and the scheduler promotes to `LIVE` only at
> the window open, set the start ~2 minutes ahead for a quick manual run (the scheduler ticks every 30 s).

### 5.2 Roster

| Candidate | Email | Roll | Section |
| --- | --- | --- | --- |
| Asha Rao | asha@example.com | CS-01 | A |
| Bilal Khan | bilal@example.com | CS-02 | B |
| Chen Wei | chen@example.com | CS-03 | A |

### 5.3 The 10 questions

`MPC` = marks per correct (1 unless overridden). `Max` = per-question maximum.

| # | Type | Options (A/B/C/D) | Correct | MPC | Max | Time (s) |
| --- | --- | --- | --- | --- | --- | --- |
| Q1 | MCQ_SINGLE | 3 / 4 / 5 / 6 | **B** | 1 | 1 | 60 |
| Q2 | MCQ_SINGLE | Paris / Rome / **Berlin** / Madrid | **C** | 1 | 1 | 60 |
| Q3 | TRUE_FALSE | A=True, B=False | **A** | 1 | 1 | 30 |
| Q4 | MCQ_MULTI | A, B, C, D | **A\|C** | 1 | 2 | 90 |
| Q5 | MCQ_SINGLE | A / B / C / **D** | **D** | 2 (override) | 2 | 60 |
| Q6 | MCQ_MULTI | A, B, C, D | **A\|B** | 2 (override) | 4 | 120 |
| Q7 | TRUE_FALSE | A=True, B=False | **B** | 1 | 1 | 30 |
| Q8 | MCQ_SINGLE | **A** / B / C | **A** | 1 | 1 | 45 |
| Q9 | MCQ_MULTI | A, B, C, D | **B\|C\|D** | 1 | 3 | 120 |
| Q10 | MCQ_SINGLE | A / **B** / C / D | **B** | 1 | 1 | 60 |

**Exact question text (for reproducibility):**

| # | Text |
| --- | --- |
| Q1 | What is 2 + 2? (A=3, B=4, C=5, D=6) |
| Q2 | What is the capital of Germany? (A=Paris, B=Rome, C=Berlin, D=Madrid) |
| Q3 | The sky is blue during a clear day. (A=True, B=False) |
| Q4 | Which of the following are even numbers? (A=2, B=3, C=4, D=5) — select all that apply |
| Q5 | Which is a prime number? (A=4, B=6, C=8, D=7) |
| Q6 | Which of the following are programming languages? (A=Java, B=Python, C=HTML, D=HTTP) — select all that apply |
| Q7 | The Earth is the largest planet in the solar system. (A=True, B=False) |
| Q8 | Which is the smallest prime number? (A=2, B=1, C=0) |
| Q9 | Which of the following are prime numbers? (A=4, B=2, C=3, D=5) — select all that apply |
| Q10 | What is 3 × 3? (A=6, B=9, C=12, D=15) |

**Total pairs to verify (Q4,Q6,Q9):** Q4 correct `{A,C}` (max 2), Q6 correct `{A,B}` (max 4 at MPC=2),
Q9 correct `{B,C,D}` (max 3).

### 5.4 Answer key

| # | Correct label set | Type | Effective marks |
| --- | --- | --- | --- |
| Q1 | {B} | single | 1 |
| Q2 | {C} | single | 1 |
| Q3 | {A} | true/false | 1 |
| Q4 | {A,C} | multi | 1 |
| Q5 | {D} | single | 2 |
| Q6 | {A,B} | multi | 2 |
| Q7 | {B} | true/false | 1 |
| Q8 | {A} | single | 1 |
| Q9 | {B,C,D} | multi | 1 |
| Q10 | {B} | single | 1 |

### 5.5 Candidate answer sheets

Unlisted answers are **unanswered** (auto-submitted blank). "Selected" is what the candidate picked.

| # | Asha (perfect) | Bilal (partial) | Chen (weak) |
| --- | --- | --- | --- |
| Q1 | B | B | C |
| Q2 | C | A | C |
| Q3 | A | A | B |
| Q4 | A, C | A | B, D |
| Q5 | D | D | A |
| Q6 | A, B | A, B | C, D |
| Q7 | B | A | B |
| Q8 | A | *(unanswered)* | *(unanswered)* |
| Q9 | B, C, D | B, D | A |
| Q10 | B | C | *(unanswered)* |

### 5.6 Human-readability rules used for scoring (authoritative: `AnswerScoring` / `ExamResult`)

- MCQ_SINGLE / TRUE_FALSE: full marks iff selected set exactly equals the correct set; else 0.
- MCQ_MULTI: `marks × (number of selected options that are correct)`; wrong picks cost nothing.
- Unanswered: 0 marks and counts as `unanswered`.
- Breakdown: `correct` = question earned > 0; `incorrect` = answered but earned 0; `unanswered` = no answer.
- Question accuracy = `correct / (correct + incorrect)` (unanswered excluded), scale 2, HALF_UP.
- Rank = `1 + (number of candidates with a strictly higher total)`; percentile = `lower ÷ cohort × 100`, scale 2.
- Percentage = `total ÷ maxPossible × 100`, scale 2, HALF_UP.

---

## 6. Expected results (the validation oracle)

### 6.1 Per-candidate result

| Metric | Asha | Bilal | Chen |
| --- | --- | --- | --- |
| Total score | **17** | **11** | **2** |
| Max possible | 17 | 17 | 17 |
| Percentage | **100.00** | **64.71** | **11.76** |
| Correct | 10 | 6 | 2 |
| Incorrect | 0 | 3 | 6 |
| Unanswered | 0 | 1 | 2 |
| Rank | 1 | 2 | 3 |
| Percentile | 66.67 | 33.33 | 0.00 |

Worked calculations:

- **Asha**: 1+1+1+2+2+4+1+1+3+1 = **17**; all 10 earned marks → correct 10.
- **Bilal**: Q1 1, Q2 0, Q3 1, Q4 1(=1×1), Q5 2, Q6 4(=2×2), Q7 0, Q8 0 (unans), Q9 2(=1×2), Q10 0
  = **11** → 11/17 = 64.7058 → **64.71**. Earned-mark questions: Q1,Q3,Q4,Q5,Q6,Q9 = 6 correct;
  Q2,Q7,Q10 = 3 incorrect; Q8 = 1 unanswered.
- **Chen**: Q2 1, Q7 1, rest 0 = **2** → 2/17 = 11.7647 → **11.76**. Correct Q2,Q7 = 2; incorrect
  Q1,Q3,Q4,Q5,Q6,Q9 = 6; unanswered Q8,Q10 = 2.

> Note on MCQ_MULTI scoring nuance (important for validation): Bilal's Q4 (`{A}`) and Q9 (`{B,D}`) are
> **partial** selections that earned marks, so they count as `correct`, not `incorrect`. Chen's Q4
> (`{B,D}`) and Q6 (`{C,D}`) contain no correct option, so they earned 0 and count as `incorrect`.

### 6.2 Exam summary (`GET /reports/summary`)

| Field | Expected |
| --- | --- |
| totalRegistered | 3 |
| totalStarted | 3 |
| totalCompleted | 3 |
| totalNotStarted | 0 |
| avgScore | **10.00** (30 ÷ 3) |
| highestScore | 17 |
| lowestScore | 2 |

### 6.3 Rank list (`GET /reports/ranklist`)

| Rank | Candidate | Roll | Total | Max | % | Percentile |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Asha Rao | CS-01 | 17 | 17 | 100.00 | 66.67 |
| 2 | Bilal Khan | CS-02 | 11 | 17 | 64.71 | 33.33 |
| 3 | Chen Wei | CS-03 | 2 | 17 | 11.76 | 0.00 |

### 6.4 Question analysis (`GET /reports/questions`)

Accuracy = correct / (correct + incorrect).

| # | Correct | Incorrect | Unanswered | Accuracy |
| --- | --- | --- | --- | --- |
| Q1 | 2 | 1 | 0 | 66.67 |
| Q2 | 2 | 1 | 0 | 66.67 |
| Q3 | 2 | 1 | 0 | 66.67 |
| Q4 | 2 | 1 | 0 | 66.67 |
| Q5 | 2 | 1 | 0 | 66.67 |
| Q6 | 2 | 1 | 0 | 66.67 |
| Q7 | 2 | 1 | 0 | 66.67 |
| Q8 | 1 | 0 | 2 | **100.00** |
| Q9 | 2 | 1 | 0 | 66.67 |
| Q10 | 1 | 1 | 1 | **50.00** |

Derivation examples: Q8 — only Asha answered (correct), Bilal and Chen blank → 1/1 = 100.00.
Q10 — Asha correct, Bilal incorrect, Chen blank → 1/(1+1) = 50.00.

---

## 7. Verification & validation procedures

### 7.1 Load the sample test

Preferred: use the admin UI (§1.3–§1.5). Faster/scriptable: `docker/oap_sample_test.py` loads *this
exact* sample test through the `/api/v1` flow (login → create → 10 questions → 3 candidates →
publish → wait LIVE → per-candidate attempts → force-close → reports) and asserts every value in §6.
The simpler `docker/oap_smoke.py` exercises the same path with a single candidate. Alternatively
import the CSVs below via the UI (§1.4/§1.5).

Suggested CSV for questions (paste into the import endpoint):

```csv
question_text,question_type,option_a,option_b,option_c,option_d,option_e,option_f,correct_answers,time_limit_secs,marks
"What is 2 + 2?",MCQ_SINGLE,3,4,5,6,,,B,60,1
"What is the capital of Germany?",MCQ_SINGLE,Paris,Rome,Berlin,Madrid,,,C,60,1
"The sky is blue during a clear day.",TRUE_FALSE,True,False,,,,,A,30,1
"Which of the following are even numbers?",MCQ_MULTI,2,3,4,5,,,A|C,90,1
"Which is a prime number?",MCQ_SINGLE,4,6,8,7,,,D,60,2
"Which of the following are programming languages?",MCQ_MULTI,Java,Python,HTML,HTTP,,,A|B,120,2
"The Earth is the largest planet in the solar system.",TRUE_FALSE,True,False,,,,,B,30,1
"Which is the smallest prime number?",MCQ_SINGLE,2,1,0,,,,,A,45,1
"Which of the following are prime numbers?",MCQ_MULTI,4,2,3,5,,,B|C|D,120,1
"What is 3 x 3?",MCQ_SINGLE,6,9,12,15,,,B,60,1
```

Candidate CSV:

```csv
first_name,last_name,email,roll_number,section
Asha,Rao,asha@example.com,CS-01,A
Bilal,Khan,bilal@example.com,CS-02,B
Chen,Wei,chen@example.com,CS-03,A
```

### 7.2 Run the three attempts

For each candidate: open the invite link → verify email → start → answer per §5.5 → submit the last
answer (or let the umbrella timer auto-submit). Then admin **Force-close** the exam to compute results.

### 7.3 Verification checklist

| ID | Check | Expected | Source |
| --- | --- | --- | --- |
| V1 | Publish blocked with no questions | `EXAM_HAS_NO_QUESTIONS` | publish |
| V2 | Publish blocked with no candidates | `EXAM_HAS_NO_CANDIDATES` | publish |
| V3 | Publish blocked with past start | `EXAM_WINDOW_IN_PAST` | publish |
| V4 | Candidate cannot start before LIVE | `EXAM_NOT_LIVE` | `/sessions/start` |
| V5 | Result before completion | `RESULT_NOT_YET_COMPUTED` | `/sessions/{id}/result` |
| V6 | Asha total / % | 17 / 100.00 | §6.1 |
| V7 | Bilal total / % / breakdown | 11 / 64.71 / 6-3-1 | §6.1 |
| V8 | Chen total / % / breakdown | 2 / 11.76 / 2-6-2 | §6.1 |
| V9 | MCQ_MULTI partial counts as correct (Bilal Q4/Q9) | correct | §6.1 note |
| V10 | MCQ_MULTI all-wrong counts as incorrect (Chen Q4/Q6) | incorrect | §6.1 note |
| V11 | Ranks 1/2/3 | Asha/Bilal/Chen | §6.3 |
| V12 | Percentiles 66.67 / 33.33 / 0.00 | as shown | §6.3 |
| V13 | Summary avg/high/low | 10.00 / 17 / 2 | §6.2 |
| V14 | Question analysis Q8 / Q10 | 100.00 / 50.00 | §6.4 |
| V15 | Rank-list CSV columns and order | see §1.7 | export |
| V16 | Pause freezes timer; resume shifts deadline forward | no time lost | live control |
| V17 | Umbrella expiry auto-submits remaining questions | attempt finalized | runner |

### 7.4 Automated sample-test oracle

`docker/oap_sample_test.py` is the executable form of §5–§6: it seeds the 10 questions and 3
candidates, replays each answer sheet (including deliberate blanks for Bilal/Chen), force-closes, and
asserts per-candidate totals/percentages/breakdowns/rank/percentile, the summary, the rank list, and
the per-question analysis. Expected baseline: `RESULT: 26 passed, 0 failed`. It is validated end to end
against the running `oap` stack, so any mismatch is a regression in scoring or reporting.

```bash
python3 docker/oap_sample_test.py
```

`docker/oap_smoke.py` remains the minimal single-candidate wired-in sanity check (`16 passed`).

---

## 8. Validation criteria (definition of "valid")

A run of the sample test is **valid** when all of the following hold:

1. **Scoring correctness** — every total/percentage/breakdown in §6.1 matches.
2. **Multi-select policy** — partial credit is awarded per correct selection; wrong picks carry no
   penalty (validated by V9/V10).
3. **Ranking & percentile** — V11/V12 match, including the tie rule (equal totals share the lower rank).
4. **Aggregation integrity** — summary counts (registered/started/completed/not-started) and
   avg/high/low match V13.
5. **Question analytics** — accuracy excludes unanswered and matches V14.
6. **Publish guards** — V1–V3 fire as specified.
7. **Access control** — a candidate cannot start pre-LIVE (V4) or read results early (V5), and cannot
   read another candidate's result.
8. **Export integrity** — exported CSV headers/rows match §1.7 and the report views.
9. **Timer integrity** — pause loses no candidate time (V16) and umbrella expiry finalizes the attempt (V17).

Any mismatch is a defect. Because question/option randomisation is off and marks are fixed, results are
reproducible run-to-run.

---

## 9. Error-code quick reference

| Code | Meaning |
| --- | --- |
| `EXAM_HAS_NO_QUESTIONS` / `EXAM_HAS_NO_CANDIDATES` | publish preconditions |
| `EXAM_WINDOW_IN_PAST` / `EXAM_WINDOW_INVALID` / `EXAM_SCHEDULE_NOT_SET` | window issues |
| `EXAM_NOT_IN_STATE_DRAFT` / `EXAM_NOT_IN_STATE_LIVE` / `INVALID_EXAM_STATE_TRANSITION` | lifecycle guards |
| `EXAM_NOT_LIVE` / `EXAM_PAUSED` / `EXAM_NOT_PAUSED` | runtime guards |
| `UMBRELLA_TOO_SHORT` (min 300) / `GRACE_WINDOW_TOO_SHORT` (min 60) / `INVALID_QUESTION_TIMER` / `INVALID_MARKS` / `INVALID_RECOVERY_ATTEMPTS` (1–3) | config validation |
| `OPTION_COUNT_INVALID` (2–6) / `MCQ_SINGLE_NEEDS_ONE_CORRECT` / `MCQ_MULTI_NEEDS_TWO_CORRECT` / `TRUE_FALSE_INVALID` / `DUPLICATE_OPTION_LABEL` | question validation |
| `CSV_PARSE_ERROR` / `CSV_MISSING_FIELD` / `CSV_INVALID_QUESTION_TYPE` / `CSV_MISSING_CORRECT_ANSWER` / `CSV_INVALID_NUMBER` | CSV import |
| `DUPLICATE_CANDIDATE_EMAIL` / `INVALID_EMAIL_FORMAT` | candidate validation |
| `INVALID_INVITE_TOKEN` / `EMAIL_MISMATCH` | candidate verify |
| `RESULT_NOT_YET_COMPUTED` | results requested before completion |
| `RECOVERY_ATTEMPTS_EXHAUSTED` / `GRACE_WINDOW_EXPIRED` | recovery |
| `UNAUTHENTICATED` / `INSUFFICIENT_ROLE` | auth/authz |

---

## 10. Running against the local stack

```bash
docker compose --env-file docker/.env -f docker-compose.oap.yml up -d --build
# admin:    http://localhost:3000/admin/login   (stxaviers / admin@stxaviers.edu / changeme123)
# candidate: the invite link in Mailpit at http://localhost:8025
# smoke:    python3 docker/oap_smoke.py
# oracle:   python3 docker/oap_sample_test.py   (validates §5–§6)
```

See `HANDOFF.md` for stack details and `frontend/README.md` for frontend env/scripts.
