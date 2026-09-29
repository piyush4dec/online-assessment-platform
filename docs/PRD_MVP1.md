# ChalkNBoard — Product Requirements Document
# MVP1 (Wave 1 Release)

**Version:** 1.0  
**Status:** Draft — Approved for Development  
**Author:** Product Manager, ChalkNBoard  
**Date:** 29 September 2026  
**Build Target:** 10-day sprint (Days 1–7 build, Days 8–10 test & deploy)  
**Scale Target:** 5,000 concurrent users (scalable architecture, not 20k load-tested)  

---

## Table of Contents
1. [MVP1 Scope Summary](#1-mvp1-scope-summary)
2. [PM Clarification Notes](#2-pm-clarification-notes)
3. [Functional Requirements — MVP1](#3-functional-requirements--mvp1)
   - 3.1 Multi-Tenancy (Foundational)
   - 3.2 User Roles & Access Control
   - 3.3 Candidate Onboarding
   - 3.4 Authentication & Login
   - 3.5 Exam Management
   - 3.6 Question Management
   - 3.7 Candidate Exam Experience
   - 3.8 Proctoring & Integrity
   - 3.9 Session Recovery
   - 3.10 Results & Reporting
4. [Non-Functional Requirements — MVP1](#4-non-functional-requirements--mvp1)
5. [What Is NOT in MVP1](#5-what-is-not-in-mvp1)

---

## 1. MVP1 Scope Summary

| Feature Area | MVP1 Decision | Key Constraint / Note |
|---|---|---|
| Multi-tenancy | ✅ In — foundational | Data model + middleware scoping; **no Super Admin UI** |
| Super Admin dashboard | ❌ Out → MVP2 | Developer configures institutions directly |
| Institution Admin role | ✅ In | Covers invigilator duties as well in MVP1 |
| Invigilator role | ❌ Out → MVP2 | Institution Admin monitors and manages |
| RBAC | ✅ In — 2 roles only | Admin vs. Candidate; RBAC-extensible by design |
| Bulk CSV candidate upload | ✅ In | 300+ student cohorts require it |
| Automated invitation emails | ✅ In | Tokenised link per candidate |
| Reminder emails (24h) | ✅ In | Configurable by admin |
| Token-based auth (admin) | ✅ In | Access + refresh token pattern |
| Failed login lockout | ❌ Out → MVP2 | Acceptable risk for prototype scale |
| Admin password reset | ✅ In | Email-link based |
| All 7 exam states | ✅ In | DRAFT → PUBLISHED → SCHEDULED → LIVE → PAUSED → COMPLETED → ARCHIVED |
| Exam pause / resume | ✅ In | Emergency safety control |
| Exam extend duration | ❌ Out → MVP2 | — |
| Force-close exam | ✅ In | Emergency termination |
| Exam cloning | ❌ Out → MVP2 | — |
| Candidate start deadline | ❌ Out → MVP2 | All candidates can start anytime within window |
| Negative marking | ❌ Out → MVP2 | Simple positive-only scoring |
| Randomization (Q + options) | ✅ In | Both question order and option order |
| Shared question bank | ❌ Out → MVP2 | Questions are exam-specific in MVP1 |
| Bulk question import (CSV) | ✅ In | With provided CSV template |
| All 3 question types | ✅ In | MCQ_SINGLE, MCQ_MULTI, TRUE_FALSE |
| Difficulty levels + tags | ❌ Out → MVP2 | — |
| Answer explanations | ❌ Out → MVP2 | — |
| System compatibility check | ✅ In | Browser + resolution check on instructions screen |
| Per-question feedback | ❌ Out → MVP2 | Score shown on post-exam screen only |
| Rank + percentile display | ❌ Out → MVP2 | Score + percentage sufficient for MVP1 |
| Proctoring — fullscreen | ✅ In | Blocking enforcement |
| Proctoring — tab detection | ✅ In | Logged to activity log |
| Proctoring — right-click off | ✅ In | — |
| Proctoring — copy-paste off | ✅ In | — |
| Proctoring — devtools detect | ✅ In | Logged |
| Proctoring Risk Score | ❌ Out → MVP2 | — |
| Admin disqualify candidate | ❌ Out → MVP2 | — |
| Exam activity log (audit) | ✅ In | Immutable, server-side |
| Session recovery (full) | ✅ In | Grace window + admin-approved + counter + email |
| Immediate score + % | ✅ In | On post-exam screen |
| Exam Summary Report | ✅ In | — |
| Candidate / Rank List Report | ✅ In | Score-based sort; no percentile computation |
| Question Analysis Report | ✅ In | — |
| Proctoring / Integrity Report | ❌ Out → MVP2 | — |
| Report export (CSV + PDF) | ✅ In | Both formats |
| PDF certificates | ❌ Out → MVP2 | Not needed for mock exams |
| Live monitoring dashboard | ❌ Out → MVP2 | Post-exam reports sufficient |
| Scale: 5k concurrent | ✅ In | Code must be horizontally scalable by design |
| HTTPS + hashing + rate limit | ✅ In | Non-negotiable security baseline |
| WCAG accessibility | ❌ Out → MVP2 | — |

---

## 2. PM Clarification Notes

### Note on B2 — RBAC Design Approach
**Decision:** MVP1 enforces 2 roles only: `INSTITUTION_ADMIN` and `CANDIDATE`.  
**Recommendation:** The auth middleware must be designed with an extensible `role` field in the session token from day 1. Enforcement logic is role-aware even if only 2 roles exist. This means adding `INVIGILATOR`, `SUPER_ADMIN` in MVP2 requires adding a new role constant and permission rules — not rearchitecting the auth system.  
**Risk of doing it wrong:** Hardcoding admin/candidate as a boolean flag means a full auth refactor in MVP2.

### Note on D2 — No Login Lockout in MVP1
**Decision deferred to MVP2.**  
**Risk explained:** Without login lockout, an attacker can attempt unlimited passwords against admin accounts (brute force). For a prototype with a known, small set of admins and no public-facing marketing, the risk is low. Rate limiting on the login endpoint (L2: ✅ in MVP1) provides partial mitigation.  
**MVP2 must include:** 5 consecutive failures → 15-minute account lock + admin notification email.

### Note on F3 — MCQ_MULTI Marking (Simplified)
**Decision:** Simple per-option marking. Each correctly selected option awards 1 mark.  
**Rule:** Total marks for a MCQ_MULTI question = number of correct options in the question.  
A candidate who selects 2 out of 3 correct options gets 2 marks (not 0 and not penalised).  
Selecting an incorrect option deducts nothing (no negative marking in MVP1).  
**Example:** Question has 3 correct options (A, B, D) → max 3 marks.  
If candidate selects A and B → awarded 2 marks.  
If candidate selects A, B, and C (wrong) → awarded 2 marks (wrong option ignored in MVP1; negative marking is MVP2).

---

## 3. Functional Requirements — MVP1

---

### 3.1 Multi-Tenancy (Foundational)

- The platform supports **multiple institutions** from day 1 at the data and middleware layer.
- Every entity (exam, question, candidate, session, result) is tagged with a `tenant_id`.
- All API requests from admin users are scoped to their institution; cross-tenant access is blocked at middleware level.
- Institution provisioning in MVP1 is done **directly by the developer** (database seed / config script). There is no Super Admin UI.
- Each institution has a unique identifier / subdomain (e.g., `stxaviers.chalknboard.com`).
- Data isolation is absolute — Institution A can never access Institution B's data.

---

### 3.2 User Roles & Access Control

#### Roles in MVP1
Two roles exist in MVP1:

| Role | Scope | Capabilities |
|---|---|---|
| `INSTITUTION_ADMIN` | Per institution | Full exam lifecycle management, candidate management, monitoring, reports |
| `CANDIDATE` | Per exam session | Attempt exam, view own result |

#### Design Requirement
- Role is encoded in the session/auth token.
- Middleware enforces role on every protected endpoint.
- The role system must be **extensible** — adding `INVIGILATOR` or `SUPER_ADMIN` in MVP2 must not require architectural changes.

#### Institution Admin Capabilities (MVP1)
- Create, configure, publish, pause, resume, and force-close exams.
- Upload candidates via CSV.
- View candidate statuses (post-exam summary, not real-time dashboard).
- Approve session recoveries.
- View and download reports.

---

### 3.3 Candidate Onboarding

#### 3.3.1 Bulk CSV Upload
- Institution Admin uploads a CSV to register candidates for an exam.
- **Required CSV columns:**
  - `first_name` (required)
  - `last_name` (required)
  - `email` (required, unique per exam)
  - `roll_number` (optional)
  - `section` / `group` (optional)
- **Validation on upload:**
  - Duplicate emails within the file → skipped, flagged.
  - Already-registered emails for the same exam → skipped, flagged.
  - Invalid email formats → failed, flagged.
  - Upload summary shown: "X registered, Y skipped, Z failed."
- Admin can re-upload; new rows are added, existing rows ignored.
- Admin can manually add a single candidate outside the CSV flow.
- Admin can remove a candidate before the exam starts.

#### 3.3.2 Exam Invitation Email
- On successful CSV upload, the system automatically emails every valid candidate:
  - Exam name and scheduled date/time.
  - Unique tokenised access link (per candidate).
  - Brief instructions summary.
  - Support contact.
- OTP-on-email hook must exist in the email flow (not active; ready for MVP2 activation).

#### 3.3.3 Reminder Email
- A reminder email is sent to all registered candidates **24 hours before the exam start time**.
- The reminder is triggered automatically by the system (scheduled job).
- Admin can configure whether reminder emails are enabled or disabled per exam.

---

### 3.4 Authentication & Login

#### 3.4.1 Institution Admin Login
- Email + password login.
- Passwords stored as secure hashes (never plain text).
- **Token pattern:** Short-lived access token (15-minute expiry) + long-lived refresh token (7-day expiry).
- Secure, HTTP-only token storage (no tokens in URL parameters or localStorage).
- **Password reset:** Admin can request a reset link via email. Link expires in 1 hour.
- ⚠️ Failed login lockout (brute force protection) is **not in MVP1**. Rate limiting on the login endpoint provides partial mitigation.

#### 3.4.2 Candidate Login
- Candidates have no password.
- **Login flow:**
  1. Candidate clicks their unique exam link from the invitation email.
  2. System validates the token (candidate identity + exam association).
  3. Candidate enters their registered email to confirm identity.
  4. On success, candidate receives a time-scoped exam session.
- The exam session is valid only within the exam window.
- **One active session per candidate per exam.** Opening a second session invalidates the first (server-enforced).

---

### 3.5 Exam Management

#### 3.5.1 Exam Creation
Institution Admin configures an exam with the following fields:

**Basic Details**
- Exam Name (required)
- Exam Type: Mock | Final
- Candidate instructions (rich text; shown on the pre-exam screen)
- Tags (internal; not displayed to candidates — _Note: tag filtering deferred to MVP2_)

**Scheduling**
- Start Date & Time
- End Date & Time (the window in which candidates can start)

**Exam Timer**
- Total exam duration in minutes (umbrella timer).
- Starts when candidate clicks "Start Exam."
- On expiry: all unanswered questions marked Unanswered; exam auto-submitted.

**Question Timer**
- Default per-question time limit in seconds.
- On expiry: question auto-marked Unanswered (0 marks); system advances to next question.
- Runs independently alongside the umbrella timer.

**Scoring (MVP1 — Simplified)**
- Marks per correct answer option: **1 mark** (flat, uniform).
- MCQ_MULTI: 1 mark per correctly selected option (see PM Note F3).
- Negative marking: ❌ Not in MVP1.
- Unanswered: always 0.

**Post-Exam Display**
- Show score + percentage to candidate: Yes / No (default: Yes).
- Show correct answers: Yes / No (configurable per exam).
- Answer explanations: ❌ Not in MVP1 (field not displayed even if present).

**Randomization**
- Randomize question order per candidate: Yes / No.
- Randomize answer option order per candidate: Yes / No.
- Randomized order is seeded per candidate at session start and stored (consistent on reconnect).

**Recovery Settings**
- Allow session recovery: Yes / No (default: Yes).
- Maximum recovery attempts per candidate: 1–3 (default: 3).
- Grace window: configurable in minutes (default: 15).

#### 3.5.2 Exam States

```
DRAFT → PUBLISHED → SCHEDULED → LIVE → PAUSED → COMPLETED → ARCHIVED
```

| State | Description |
|---|---|
| DRAFT | Being configured. Not visible to candidates. |
| PUBLISHED | Configuration locked. Invitation emails sent. |
| SCHEDULED | Within 24h of start. System readiness mode. |
| LIVE | Exam window open. Candidates can start. |
| PAUSED | All sessions frozen. Timers stopped. |
| COMPLETED | Window closed. No new starts. Results finalized. |
| ARCHIVED | Read-only historical record. |

#### 3.5.3 Admin Exam Controls (MVP1)

| Action | Available in MVP1 |
|---|---|
| Publish | ✅ |
| Pause (freeze all sessions) | ✅ |
| Resume | ✅ |
| Force-Close (auto-submit all sessions) | ✅ |
| Extend duration | ❌ MVP2 |
| Clone exam | ❌ MVP2 |

- Once LIVE, question content and correct answers cannot be modified.

---

### 3.6 Question Management

#### 3.6.1 Questions are Exam-Specific in MVP1
- Questions belong to a single exam; no shared question bank in MVP1.
- Questions cannot be reused across exams in MVP1 (reuse requires recreating or bulk importing).
- Shared question bank is MVP2.

#### 3.6.2 Question Types

| Type | Code | Behaviour |
|---|---|---|
| Single Correct MCQ | `MCQ_SINGLE` | 4 options, one correct. 1 mark for correct selection. |
| Multiple Correct MCQ | `MCQ_MULTI` | 4+ options, multiple correct. 1 mark per correctly selected option. |
| True / False | `TRUE_FALSE` | 2 options. 1 mark for correct selection. |

#### 3.6.3 Question Fields (MVP1)

| Field | Required | Notes |
|---|---|---|
| Question text | ✅ | Rich text (bold, italic, inline code, image via URL) |
| Question type | ✅ | MCQ_SINGLE / MCQ_MULTI / TRUE_FALSE |
| Options (with correct flags) | ✅ | Min 2, max 6 options |
| Per-question time limit | Optional | Overrides exam default if set |
| Marks override | Optional | Overrides exam default if set |
| Explanation | ❌ | Not in MVP1 |
| Difficulty level | ❌ | Not in MVP1 |
| Tags | ❌ | Not in MVP1 |

#### 3.6.4 Question Creation Methods
- **Manual entry** — one question at a time via admin form.
- **Bulk CSV import** — upload a CSV using the provided template.

**CSV Template Columns:**

| Column | Required | Example |
|---|---|---|
| `question_text` | ✅ | "What is the capital of France?" |
| `question_type` | ✅ | MCQ_SINGLE / MCQ_MULTI / TRUE_FALSE |
| `option_a` | ✅ | "Paris" |
| `option_b` | ✅ | "Berlin" |
| `option_c` | Optional | "London" |
| `option_d` | Optional | "Rome" |
| `correct_options` | ✅ | "A" or "A,C" for multi |
| `time_limit_seconds` | Optional | 60 |
| `marks_override` | Optional | 2 |

- System validates format, flags errors, and shows import summary before confirming.
- A downloadable blank template is available in the admin portal.

#### 3.6.5 Assigning Questions to an Exam
- Admin adds questions to an exam (from the exam's own question pool).
- Can set display order or enable randomization.
- Admin can override per-question time limit at the exam level.
- Real-time display of: total question count + estimated exam duration.

---

### 3.7 Candidate Exam Experience

#### 3.7.1 Pre-Exam Flow
1. Candidate clicks unique link from invitation email → **Exam Login Page**.
2. Enters registered email → identity verified.
3. **System Compatibility Check** (automated):
   - Browser: Chrome 110+, Firefox 110+, Edge 110+, Safari 16+.
   - Screen resolution: minimum 1024×768.
   - If check fails: candidate is shown a clear message with required specs. Cannot proceed.
4. **Instructions Screen** displays:
   - Exam name, total duration, total questions.
   - Rules: one question at a time, no going back, timer behaviour, integrity rules.
   - Mandatory: "I have read and understood the instructions" checkbox.
5. Candidate clicks **"Start Exam"**:
   - Umbrella timer starts (server-side).
   - Browser enters fullscreen (required to proceed).
   - Exam start timestamp recorded.
6. "Start Exam" is only available within the exam window.

#### 3.7.2 Exam Interface
- One question visible at a time. No navigation palette.
- **Top bar:** Exam name | Umbrella timer (counting down) | "Question X of N"
- **Question area:** Rich text, images rendered.
- **Options area:** Radio buttons (MCQ_SINGLE / TRUE_FALSE) or Checkboxes (MCQ_MULTI).
- **Per-question timer:** Countdown displayed prominently below the question.
- **"Submit & Next" button:** Enabled once at least one option is selected.

#### 3.7.3 Question Flow
1. Question displayed; per-question timer starts.
2. Candidate selects option(s) and clicks **"Submit & Next"**.
3. Answer persisted to server immediately (before showing next question).
4. System advances to next question automatically (no per-question feedback in MVP1).
5. If per-question timer expires before submission:
   - Question auto-marked **Unanswered** (0 marks).
   - System moves to next question automatically.
   - Candidate cannot return to the skipped question.
6. Once submitted, an answer is **final and unchangeable**.
7. After the last question: exam auto-submits → candidate redirected to Results screen.

#### 3.7.4 Umbrella Timer
- Runs from exam start; independent of question timers.
- Server-authoritative: client displays it, cannot manipulate it.
- On expiry: remaining unanswered questions marked Unanswered; exam auto-submitted.

#### 3.7.5 Post-Exam Results Screen
Candidate sees immediately after submission:
- Total score
- Maximum possible score
- Percentage
- Correct / Incorrect / Unanswered counts
- Time taken

Not shown in MVP1: Rank, Percentile, per-question feedback, explanations.

If admin has enabled "Show correct answers": candidate can review questions with their selected answer highlighted (green/red) and the correct answer shown.

---

### 3.8 Proctoring & Integrity

#### 3.8.1 Client-Side Controls (MVP1)

| Control | Implementation |
|---|---|
| Fullscreen enforcement | Browser Fullscreen API; candidate cannot start without granting fullscreen |
| Fullscreen exit warning | Blocking overlay: "Return to fullscreen." Content hidden until resolved. |
| Fullscreen exit logging | Every exit logged to activity log with timestamp + count |
| Tab / window switch detection | Page Visibility API; each switch logged |
| Right-click disabled | `contextmenu` event suppressed on exam interface |
| Copy-paste disabled | `copy`, `cut`, `paste` key events suppressed |
| DevTools detection | Detected via known techniques; logged to activity log |
| One question at a time | No pre-fetching of future questions |
| Server-authoritative timer | Client cannot manipulate timer values |

#### 3.8.2 Fullscreen Escalation Behaviour
- **Exit 1:** Blocking overlay warning shown. Logged.
- **Exit 2:** Second warning shown. Logged.
- **Exit 3:** Third warning shown. Candidate is noted for admin review in post-exam log. NOT auto-disqualified (admin action in MVP2).
- **4th+ exits:** Continue to be logged. Admin sees event count in post-exam activity log.

#### 3.8.3 Exam Activity Log (Immutable)
Every significant candidate event is recorded server-side in an immutable audit log:

| Event | Logged Data |
|---|---|
| Exam started | Timestamp, IP, browser/device info |
| Question displayed | Question ID, timestamp |
| Answer submitted | Question ID, selected options, timestamp, time taken |
| Question timed out | Question ID, timestamp |
| Exam auto-submitted | Timestamp, reason |
| Session disconnected | Timestamp, last confirmed question |
| Session resumed | Timestamp, question resumed at |
| Fullscreen exited | Timestamp, cumulative exit count |
| Tab switch detected | Timestamp, cumulative count |
| DevTools detected | Timestamp |
| Admin paused exam | Timestamp, admin ID |
| Admin resumed exam | Timestamp, admin ID |
| Recovery approved | Timestamp, admin ID, attempt number |

- Entries are **write-only**; no delete or update operation exists on this log.
- Accessible to Institution Admin post-exam for review and dispute resolution.

Not in MVP1: Proctoring Risk Score (🟢🟡🔴), admin disqualify action.

---

### 3.9 Session Recovery

#### 3.9.1 What Triggers a Disconnection
- Browser closed or crashed.
- Device restarted or lost power.
- Internet drops for more than 60 seconds (configurable per exam).
- Candidate navigated away from the exam URL.

#### 3.9.2 State Preservation
- Every answer submission durably persists: the answer, current question index, remaining umbrella timer value, and proctoring events.
- **Confirmed answers are never lost** regardless of disconnection.
- Umbrella timer continues counting down server-side during disconnection.

#### 3.9.3 Grace Window (Self-Reconnect)
- On disconnection: session enters `DISCONNECTED` state; grace period starts (default 15 min).
- Umbrella timer continues server-side.
- If candidate reconnects within the grace window:
  - System shows: *"You were disconnected. You have [X] minutes remaining. Resume?"*
  - Candidate confirms → exam resumes from next unanswered question with correct remaining time.
  - **Does not consume a recovery attempt.**

#### 3.9.4 Admin-Approved Recovery (After Grace Window)
- After grace window expires: session locked; admin sees candidate as "Requires Recovery."
- Admin reviews the candidate's event log.
- Admin approves → system emails a recovery link to the candidate.
- Candidate uses recovery link → resumes from next unanswered question.
- Timer: server-computed remaining time (timer ran during outage).
- Each approval **consumes one recovery attempt** (max 3 per candidate, configurable).
- If all attempts exhausted: no further recovery. Admin is notified.

#### 3.9.5 Recovery Eligibility
- Only available while the exam window is open.
- Not available after COMPLETED or FORCE-CLOSED.
- Not available for candidates who have answered all questions.

---

### 3.10 Results & Reporting

#### 3.10.1 Scoring Logic (MVP1)
- **MCQ_SINGLE / TRUE_FALSE:** 1 mark for correct; 0 for wrong; 0 for unanswered.
- **MCQ_MULTI:** 1 mark per correctly selected option; 0 for each incorrectly selected option (no deduction in MVP1); 0 for unselected correct options.
- Total score = sum of marks across all questions.

#### 3.10.2 Candidate Result Screen
Displayed immediately after exam submission:
- Total score
- Maximum possible score
- Percentage (total score / max score × 100)
- Correct / Incorrect / Unanswered counts
- Time taken
- Question review (if "Show correct answers" enabled by admin)

#### 3.10.3 Institution Reports

**Report 1 — Exam Summary**
- Total registered candidates
- Started / Completed / Not Started counts
- Average score, highest score, lowest score
- Score distribution histogram
- Pass / fail counts (if pass threshold configured)

**Report 2 — Candidate-Level Report (Rank List)**
- Candidate name, roll number, email
- Total score, max score, percentage
- Correct / Incorrect / Unanswered counts
- Time taken
- Status (Completed / Not Started)
- Sorted by score descending (rank number = row number)
- Filterable and sortable

**Report 3 — Question-Level Analysis Report**
- Per question: attempt rate, correct rate, incorrect rate, skip rate
- Average time spent per question

Not in MVP1: Rank/percentile computation (async background job), Proctoring/Integrity Report.

#### 3.10.4 Report Export
- All three reports exportable as **CSV** and **PDF**.
- PDF export uses server-side rendering (styled, printable layout).
- Admin downloads from the admin portal.

---

## 4. Non-Functional Requirements — MVP1

### 4.1 Performance Targets

| Metric | Target |
|---|---|
| Exam page load (candidate) | < 2 seconds (p95) |
| Answer submission response | < 500ms (p95) |
| Result computation post-exam | < 60 seconds |
| Report generation | < 5 minutes for 1,000 candidates |

### 4.2 Scale

| Metric | Target |
|---|---|
| Concurrent candidates | **5,000** (MVP1) |
| Architecture | Horizontally scalable by design; no single points of failure |
| Stateless API servers | Required — enables horizontal scaling |
| Session state | Must be externalised (not in-memory per server) |

> The code architecture must support scaling to 20,000 concurrent users in MVP2 **without** a rewrite. Design for scale from day 1; load-test for 5k in MVP1.

### 4.3 Security (Non-Negotiable for MVP1)

- All traffic over HTTPS (TLS 1.2+). No plain HTTP in production.
- All passwords hashed with a strong, slow algorithm.
- Rate limiting on login endpoint: max 10 attempts/min/IP.
- Rate limiting on answer submission: max 60 req/min/candidate.
- SQL injection prevention: parameterised queries / ORM only.
- XSS prevention: output encoding + Content Security Policy headers.
- CSRF protection: SameSite cookies + anti-CSRF tokens.
- No sensitive data in URL query parameters.
- Session tokens signed with asymmetric keys.

### 4.4 Reliability

- Uptime target: **99.9%** during active exam windows.
- Zero data loss: confirmed answers must be durably written before the API returns success to the client.
- Automated daily backups with restore capability.

### 4.5 Browser Support

| Browser | Min Version |
|---|---|
| Chrome | 110+ |
| Firefox | 110+ |
| Edge | 110+ |
| Safari | 16+ |

- Mobile browsers: blocked with a "Desktop browser required" message.
- Internet Explorer: not supported.

---

## 5. What Is NOT in MVP1

These features are deferred to MVP2. Their absence does not break the core exam workflow.

| Feature | Why Deferred |
|---|---|
| Super Admin UI dashboard | Developer can seed institutions directly; low urgency |
| Invigilator role | Institution Admin covers monitoring in MVP1 |
| Full RBAC (4 roles) | 2-role split (admin/candidate) sufficient; RBAC-extensible design ensures easy MVP2 upgrade |
| Failed login lockout | Rate limiting provides partial protection; low risk at prototype scale |
| Exam extend duration | Pause/resume + force-close covers emergency scenarios |
| Exam cloning | Admin creates from scratch; acceptable overhead for MVP1 |
| Candidate start deadline | Timed exam makes this low-priority |
| Negative marking | Simple scoring keeps grading logic clean for MVP1 |
| Shared question bank | Per-exam questions are sufficient; no reuse needed for initial exams |
| Difficulty levels + tags | No filtering or analytics use case in MVP1 |
| Answer explanations | Score + correct answer display is sufficient |
| Per-question immediate feedback | Post-exam review screen covers this need |
| Rank + percentile computation | Score + percentage are sufficient for MVP1 reporting |
| Proctoring Risk Score (🟢🟡🔴) | Event log provides all raw data; scoring UI is MVP2 |
| Admin disqualify candidate | Activity log + manual process for MVP1 |
| Proctoring / Integrity Report | Raw activity log accessible in MVP1; formatted report in MVP2 |
| Live monitoring dashboard | Post-exam reports cover the MVP1 need |
| PDF certificates | Not needed for mock exams |
| Scale to 20,000 concurrent | Architecture ready; load-testing and infra provisioning in MVP2 |
| WCAG accessibility | Not in MVP1 timeline |

---

*End of MVP1 PRD — ChalkNBoard*  
*Next Handoff: Technical Architecture Document → Lead Architect*  
*MVP2 requirements: see PRD_MVP2.md*
