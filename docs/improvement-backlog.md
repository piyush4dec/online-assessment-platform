# ChalkNBoard — Improvement Backlog

> Items identified during development sessions but deferred for later sprints.
> Each entry has a **context**, **what to do**, and **where to touch** in the codebase.

---

## OPT-001 · Cache question list in Redis to eliminate per-question DB round-trips

**Priority:** Medium  
**Effort:** Small (1–2 days)  
**Area:** `session` bounded context, Redis layer

### Context

Every question fetch during an active exam session hits PostgreSQL:

```
questionPort.getForCandidate(examId, idx, seed, randomizeOptions)  // → DB query every time
```

This happens three times per question transition:
1. **Exam start** — fetch question 0
2. **Answer submit** — fetch next question (line 143, `SessionApplicationService`)
3. **Resume / status poll** — re-fetch current question (line 174, `SessionApplicationService`)

Currently Redis only stores the *session state* (timer, index, status) — the question list itself is never cached.

### Proposed Fix

Cache the ordered question ID list per exam in Redis as a shared List (one entry per exam, not per student):

```
Key:   exam:{examId}:question-ids
Type:  Redis List  [uuid-0, uuid-1, uuid-2, ...]
TTL:   until exam closes (set on first student start, cleared on FORCE_CLOSE / COMPLETED)
```

**Flow:**
- On first student start → load all active question IDs from PG → `RPUSH exam:{examId}:question-ids ...` → set TTL
- On subsequent fetches → `LINDEX exam:{examId}:question-ids {idx}` → fetch full question body from PG by ID (single PK lookup, very fast)
- On exam close / archive → `DEL exam:{examId}:question-ids`

**Benefit:** Eliminates the `ORDER BY` + `OFFSET`/seed shuffle query on every question transition. Under 100 concurrent students each answering 10 questions, this removes ~1000 DB queries per exam window and keeps them as fast PK lookups.

### Files to touch

| File | Change |
|------|--------|
| `session/domain/QuestionPort.java` | Add `getAllActiveIds(examId)` (may already exist) |
| `session/infra/SessionRedisStateAdapter.java` | Add `saveQuestionIds` / `getQuestionIdAt` / `deleteQuestionIds` |
| `session/domain/SessionStateStore.java` | Add question-id cache contract |
| `session/application/SessionApplicationService.java` | On start: populate cache; on fetch: resolve idx → id → question body |
| `question/infra/QuestionJpaAdapter.java` | Add `findById(UUID)` fast-path if not already present |

### Caveats / edge cases
- If admin **edits or deletes a question** while an exam is live, the cache must be invalidated (`DEL exam:{examId}:question-ids`). Add invalidation in the question update/delete use case.
- Question **randomization seed** is per-student (`session.getQuestionSeed()`). The Redis List stores the canonical order; shuffle is applied at the index-mapping layer, not in the list itself.

---

## FEAT-001 · Question navigator grid with server-authoritative answered/skipped state

**Priority:** High  
**Effort:** Medium (3–4 days)  
**Area:** `session` bounded context (backend) + `runner/page.tsx` (frontend)

### Goal
A candidate must be able to see, at any point during the exam, the state of every question (unanswered / answered / skipped) as a grid of numbered bubbles. The state must be accurate after page reload and resume — it cannot rely solely on React in-memory state, which resets on reload and can be tampered with via DevTools.

### Why React-only state is not acceptable
- A page reload resets React state → grid shows all questions as unanswered even if 8 have been submitted
- DevTools manipulation of React state can confuse the grid display
- On reconnect/recovery, the frontend currently has no knowledge of which questions were already answered

### Two-part implementation

#### Part A — Server-side question state tracking (backend)

**Current gap:** `SessionRedisState` stores only `currentQuestionIdx` — it does not track which specific question IDs have been answered. `SessionStatusResponse` returns no answered-question information.

**Goal:** On every session status poll and on session start/resume, the backend returns the complete list of answered question IDs for that session so the frontend can reconstruct the grid accurately.

**Implementation:**
1. Add `answeredQuestionIds: List<UUID>` to `SessionStatusResponse` — populated by querying `answerRepository.findAnsweredQuestionIds(sessionId)` (method already exists, line 269 `SessionApplicationService`).
2. Add `answeredQuestionIds: Set<String>` field to `SessionRedisState` (comma-separated UUIDs, or a separate Redis Set key `session:{candidateId}:{examId}:answered`). On each answer submit, append the answered question ID to this Redis structure so the status poll can return it without a PG query.
3. On session resume/reconnect, seed the Redis answered-set from PG (`findAnsweredQuestionIds`) if the key is missing (cache miss path).

**Data flow:**
```
submit answer
  → answerRepository.saveAll()          (PG — durable)
  → redis SADD session:...:answered {questionId}   (fast, for status poll)

status poll
  → Redis: SMEMBERS session:...:answered  → return as answeredQuestionIds[]
  → (cache miss fallback) PG: findAnsweredQuestionIds(sessionId)
```

#### Part B — Question navigator grid UI (frontend)

**Current gap:** `runner/page.tsx` has no palette, sidebar, or bubble navigator. There are no visual indicators of question state.

**Goal:** Show a fixed sidebar (or collapsible panel on mobile) with N numbered bubbles — one per question — coloured by state. State is derived from server on load/resume and updated locally on each submit.

**Bubble states:**
- ⬜ **Unanswered** — not yet reached or reached but no option selected
- 🟢 **Answered** — option selected and submitted
- 🟡 **Skipped** — question timer expired and auto-submitted with no selection

**Implementation:**
1. On session start/resume, call status API → seed local `answeredIds: Set<string>` and `skippedIds: Set<string>` from `answeredQuestionIds` in response (cross-reference with empty `selectedOptions` in answer records — requires backend to distinguish skipped from answered, see below).
2. After each submit, add question ID to local `answeredIds` or `skippedIds` depending on whether `selectedOptions` was empty.
3. Render bubble grid above or beside the question card. Clicking a bubble does **not** navigate (questions are sequential — clicking is informational only in MVP).
4. Backend must distinguish skipped (auto-submitted with empty options) from answered in `answeredQuestionIds` response — add `skippedQuestionIds: List<UUID>` alongside `answeredQuestionIds`.

**Files to touch:**

| Layer | File | Change |
|-------|------|--------|
| Domain | `session/domain/SessionRedisState.java` | Add `answeredIds`, `skippedIds` fields |
| Infra | `session/infra/SessionRedisStateAdapter.java` | Add `SADD`/`SMEMBERS` for answered + skipped sets |
| Application | `session/application/SessionApplicationService.java` | Populate answered/skipped in status response; update Redis on submit |
| API | `session/infra/dto/SessionStatusResponse.java` | Add `answeredQuestionIds`, `skippedQuestionIds` fields |
| Frontend | `runner/page.tsx` | Add `answeredIds`/`skippedIds` state, seed from status, update on submit |
| Frontend | `components/exam/QuestionNavigator.tsx` (new) | Bubble grid component |

---

## FEAT-004 · Remaining product features — implementation backlog

**Area:** Multiple  
**Status:** Not started

| # | Feature | Unambiguous Goal |
|---|---------|-----------------|
| F-02 | Auto-save on option click | When candidate clicks an option (before Submit), silently `POST` the selection to a new `PATCH /api/v1/sessions/{id}/draft` endpoint. Draft is overwritten on each click, never scored. On submit, the real answer supersedes the draft. Prevents total loss if browser crashes before submit. |
| F-03 | Low-time warning toast | When `umbrellaMs` crosses below 5 min (300,000 ms) for the first time, show a dismissible toast: _"5 minutes remaining"_. When it crosses 60 s, show a second toast: _"1 minute remaining — finish and submit"_. Use a `useRef` flag to fire each toast only once per session. |
| F-04 | Admin left navigation sidebar | Replace the top-header-only layout in `admin/(console)/layout.tsx` with a two-column layout: fixed left nav (Exams, Settings) + scrollable right content. Nav must be responsive (collapses to hamburger on mobile). |
| F-05 | HTML email templates | Replace `SmtpEmailAdapter.render()` plain-text body with Thymeleaf HTML templates. One template file per `EmailType` (INVITATION, REMINDER, RECOVERY, PASSWORD_RESET, FORCE_CLOSE). Templates live in `src/main/resources/templates/email/`. |
| F-06 | Platform admin quotas | Add `maxExams INT` and `maxCandidatesPerExam INT` columns to the `institution` table. Enforce in `ExamApplicationService.create()` and `CandidateApplicationService.import()`. Expose quota status in a `GET /api/v1/admin/quota` endpoint for the settings page. |
| F-07 | Admin: reopen completed exam | Add `REOPEN` action to the exam state machine (`COMPLETED → LIVE`). Requires admin to set a new `windowEndAt`. Does **not** clear existing answers — candidates who already completed are locked out; only candidates who did not start get a new window. |
| F-08 | Candidate chat during exam | New `chat` bounded context. WebSocket channel per session (`/ws/sessions/{sessionId}/chat`). Messages stored in `chat_message` table. Admin can read all messages in the exam detail page. Candidate sees a collapsible chat panel during the exam. Scope: text only, no file attachments. |
| F-09 | Exam portal login mode toggle | Admin sets per-exam: `loginMode = EMAIL_VERIFY` (current default) or `USERNAME_PASSWORD`. For `USERNAME_PASSWORD`, candidates receive a username + temporary password in their invite email and authenticate via `POST /api/v1/sessions/login` instead of `POST /api/v1/sessions/verify`. |

---

## FEAT-002 · Admin-configurable UI branding / theme per tenant

**Priority:** Medium  
**Effort:** Medium (3–5 days)  
**Area:** `tenant` bounded context, frontend theme system

### Context

Currently the UI is hardcoded to a single design (slate/indigo Tailwind palette). Different institutions (tenants) may want their own brand colours, logo, and font — especially for the candidate-facing exam portal.

### Proposed Approach

1. **Backend** — Add `BrandingConfig` to the `Tenant` aggregate:
   ```
   primary_color   VARCHAR   e.g. #1d4ed8
   logo_url        VARCHAR   public URL or base64 data-URI
   institution_name VARCHAR  shown in exam header
   ```
   Expose via `GET /api/v1/tenant/branding` (public, tenant-resolved by subdomain).

2. **Frontend** — Fetch branding on app load in a `BrandingProvider`, inject as CSS variables:
   ```css
   --color-primary: {primary_color};
   --color-primary-hover: {darkened 10%};
   ```
   Replace hardcoded `bg-slate-900` / `text-slate-900` on key elements (header, CTA buttons, badge) with `bg-[var(--color-primary)]`.

3. **Admin settings page** — Add a "Branding" tab under Settings with colour picker + logo upload. Changes take effect immediately for all users of that tenant.

### Files to touch

| Layer | File |
|-------|------|
| Domain | `tenant/domain/Tenant.java` — add `BrandingConfig` value object |
| API | `tenant/infra/TenantController.java` — add `GET /branding`, `PUT /branding` |
| Frontend | `src/lib/branding.tsx` — new `BrandingProvider` + `useBranding()` hook |
| Frontend | `src/app/layout.tsx` — wrap with `BrandingProvider`, inject CSS vars |
| Frontend | `src/app/admin/(console)/settings/page.tsx` — branding form (new page) |

### Scope boundary
- **MVP**: primary colour + institution name (logo can be a URL link, not file upload)
- **Later**: custom font, favicon, exam portal background image

---

## FEAT-003 · Admin-controlled post-submit answer feedback per exam

**Priority:** Medium  
**Effort:** Small–Medium (2–3 days)  
**Area:** `exam` config, `session` submit flow, frontend runner

### Context

Currently after a candidate submits an answer the next question loads immediately — there is no feedback on whether the answer was correct. Some exam types (practice tests, quizzes) benefit from immediate feedback; formal assessments should not reveal answers.

Admin should control this per exam via a toggle.

### Proposed Approach

1. **Exam config** — Add `showAnswerFeedback BOOLEAN DEFAULT false` to the exam settings table and `ExamConfig` domain object. Expose in the admin exam form as a checkbox: _"Show candidates whether each answer is correct immediately after submission"_.

2. **Submit response** — When `showAnswerFeedback = true`, include `correct: Boolean` and `correctOptions: List<String>` in `SubmitAnswerResponse`. When false (default), omit these fields entirely (null) — no information leakage.

3. **Frontend runner** — After a successful submit, if `correct != null`:
   - Show a brief (1.5 s) inline feedback panel: ✅ Correct / ❌ Incorrect + the correct options highlighted in green
   - Disable all option buttons immediately on submit (already enforced by index advance server-side)
   - Auto-advance to next question after the feedback delay

### Rules
- Feedback is **read-only** — the answer has already been recorded; no re-submission path exists
- `correctOptions` only sent when `showAnswerFeedback = true` to prevent client-side answer extraction
- Per-question timer keeps running during the feedback panel (timer is server-authoritative)

### Files to touch

| Layer | File |
|-------|------|
| Domain | `exam/domain/ExamConfig.java` — add `showAnswerFeedback` field |
| DB | new migration: `ALTER TABLE exam_config ADD COLUMN show_answer_feedback BOOLEAN NOT NULL DEFAULT false` |
| API | `session/infra/SessionController.java` — conditionally include `correct` + `correctOptions` in submit response |
| Application | `session/application/SessionApplicationService.java` — evaluate correctness on submit when flag is set |
| Frontend | `runner/page.tsx` — add feedback state + 1.5 s delay before advancing |
| Frontend | `admin/exam-form.tsx` — add checkbox for the flag |

---

*Last updated: October 2026*
