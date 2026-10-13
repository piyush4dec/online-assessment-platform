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

## FEAT-001 · Pending features from product backlog (session audit — Oct 2026)

**Area:** Multiple  
**Status:** Not started unless noted

| # | Feature | Notes |
|---|---------|-------|
| F-01 | Question answered/skipped grid/palette on exam | No palette UI exists in `runner/page.tsx`. Add a sidebar showing bubbles per question coloured by state (unanswered / answered / skipped). |
| F-02 | Auto-save answer on option click (before explicit submit) | Currently answer is only sent on Submit button click. Add a debounced `PATCH /sessions/{id}/draft` or reuse submit with a `draft=true` flag. |
| F-03 | Toast/modal alert when umbrella time ≤ 5 min | `lowUmbrella` flag exists at ≤ 60 s and turns timer badge red — but no popup. Add a one-shot `toast()` when `umbrellaMs` crosses 5 min and again at 1 min. |
| F-04 | Admin left navigation sidebar | `layout.tsx` has only a top header. Add a left nav with links: Exams, Candidates, Reports, Settings. |
| F-05 | HTML email templates | `SmtpEmailAdapter.render()` is plain key-value text. Integrate Thymeleaf or Mustache for branded HTML emails (invitation, reminder, result). |
| F-06 | Platform admin: max exams / max candidates per tenant | `SUPER_ADMIN` role is a stub in `UserRole`. Add tenant-level quota fields and enforcement in exam creation / candidate import. |
| F-07 | Admin: restart / reopen a completed exam | No path back from `COMPLETED` state. Add a `REOPEN` transition with a new window, clearing answers for affected candidates. |
| F-08 | Candidate chat messaging during exam | Not implemented anywhere. Requires a new `chat` bounded context or a lightweight WebSocket channel. |
| F-09 | Login mode toggle (email vs username/password) for exam portal | Exam invite flow only supports email-based verification. Add username/password as an alternative credential mode. |
| F-10 | Email vs username/password login (TBD by product) | Linked to F-09; product decision needed before implementation. |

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
