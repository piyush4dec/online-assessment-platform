# ChalkNBoard — Product Requirements Document (PRD)
**Version:** 1.1  
**Status:** Draft  
**Author:** Product Manager, ChalkNBoard  
**Date:** 29 September 2026  
**Horizon:** MVP — 10-day full-stack build  

---

## Table of Contents
1. [Executive Summary](#1-executive-summary)
2. [Problem Statement](#2-problem-statement)
3. [Goals & Success Metrics](#3-goals--success-metrics)
4. [User Personas](#4-user-personas)
5. [Functional Requirements](#5-functional-requirements)
   - 5.1 Multi-Tenancy & Institution Management
   - 5.2 User Roles & Access Control
   - 5.3 Candidate Onboarding
   - 5.4 Authentication & Login
   - 5.5 Exam Management
   - 5.6 Question Management
   - 5.7 Candidate Exam Experience
   - 5.8 Proctoring & Integrity
   - 5.9 Session Recovery
   - 5.10 Results & Reporting
   - 5.11 Admin Live Monitoring
6. [Non-Functional Requirements](#6-non-functional-requirements)
7. [Out of Scope (MVP)](#7-out-of-scope-mvp)
8. [Future Scope](#8-future-scope)
9. [Open Assumptions](#9-open-assumptions)
10. [Glossary](#10-glossary)

---

## 1. Executive Summary

**ChalkNBoard** is a scalable, multi-tenant online assessment platform built for schools, colleges, and professional institutes. It enables institutions to conduct secure, timed, automated online examinations at scale — supporting up to **20,000 concurrent candidates** — while maintaining exam integrity, fairness, and a seamless candidate experience.

The platform covers the full assessment lifecycle:
- Institution and candidate onboarding
- Exam creation and scheduling
- Timed candidate examination with integrity controls
- Real-time admin monitoring
- Automated result generation
- Rich reporting and analytics

This PRD defines the requirements for the **MVP** to be built and delivered within **10 days**.

---

## 2. Problem Statement

Traditional online assessments face recurring problems:

| Problem | Impact |
|---|---|
| Poor internet resilience — a dropped connection = lost attempt | Unfair to candidates, creates disputes |
| No real-time admin visibility during live exams | Institutions cannot react to issues mid-exam |
| Lack of integrity controls | Cheating, unfair advantage |
| Manual result processing | Slow, error-prone |
| Non-scalable architecture | Platform crashes under load, unreliable at scale |
| No structured audit trail | No evidence for dispute resolution |

ChalkNBoard solves these problems by delivering a **reliable, integrity-first, scalable** assessment platform purpose-built for institutional use.

---

## 3. Goals & Success Metrics

### 3.1 Product Goals
- **G1:** Enable institutions to go from exam creation to live assessment in under 30 minutes.
- **G2:** Support 20,000 concurrent candidates without degradation.
- **G3:** Ensure zero data loss on network/device interruptions.
- **G4:** Provide administrators with real-time exam visibility and control.
- **G5:** Deliver automated, accurate results immediately post-exam.

### 3.2 Success Metrics (KPIs)

| Metric | Target |
|---|---|
| Exam creation time (admin) | < 30 minutes end-to-end |
| Page load time for candidate exam view | < 2 seconds (p95) |
| Answer submission response time | < 500ms (p95) |
| System uptime during exam window | 99.9% |
| Session recovery success rate | > 95% of eligible recoveries |
| Result generation time post-exam | < 60 seconds |
| Concurrent users supported | 20,000 |
| Data loss on disconnection | 0% for confirmed answers |

---

## 4. User Personas

### 4.1 Super Admin (ChalkNBoard Internal)
- **Who:** ChalkNBoard platform operator / system administrator.
- **Goals:** Onboard new institutions, manage platform health, view cross-institution analytics.
- **Pain Points:** Manual onboarding friction, no visibility into institution-level health.
- **Access:** Full platform access across all tenants.

### 4.2 Institution Admin
- **Who:** A staff member at a school or professional institute (e.g., exam coordinator, HOD).
- **Goals:** Create and schedule exams, upload candidates, monitor live exams, download reports.
- **Pain Points:** Managing large candidate cohorts manually, no real-time visibility, post-exam disputes.
- **Access:** Full access within their institution's tenant.
- **Tech Comfort:** Moderate — comfortable with Excel/CSV, basic web apps.

### 4.3 Invigilator
- **Who:** A junior staff member or teacher assigned to monitor a specific live exam.
- **Goals:** Watch candidate statuses in real-time, approve session recoveries, flag anomalies.
- **Pain Points:** No tools to monitor remotely, no authority to act in emergencies.
- **Access:** Read-only monitoring + session recovery approval for assigned exams only.

### 4.4 Candidate
- **Who:** A student or professional taking the assessment.
- **Goals:** Complete the exam fairly, get immediate results.
- **Pain Points:** Fear of losing progress on disconnection, unclear exam instructions, confusing UI.
- **Access:** Exam-only interface via unique link + email verification.
- **Device:** Desktop browser only.

---

## 5. Functional Requirements

---

### 5.1 Multi-Tenancy & Institution Management

#### 5.1.1 Tenant Onboarding (Super Admin)
- Super Admin can create a new Institution (Tenant) with:
  - Institution Name
  - Unique identifier / subdomain (e.g., `stxaviers.chalknboard.com`)
  - Primary contact name and email
  - Plan/tier (future use; ignored for MVP)
- Each institution is fully isolated — admins of Institution A cannot see data of Institution B.
- Super Admin can activate or deactivate an institution.
- Super Admin can view a dashboard of all institutions with exam counts, candidate counts, and active exam status.

#### 5.1.2 Data Isolation
- All platform records are strictly scoped per institution.
- No cross-institution data leakage is permissible under any circumstances.

---

### 5.2 User Roles & Access Control

#### 5.2.1 Role Hierarchy

```
Super Admin (ChalkNBoard)
    └── Institution Admin (per tenant)
            └── Invigilator (per exam)
                        └── Candidate (exam-scoped)
```

#### 5.2.2 Role Capabilities Matrix

| Capability | Super Admin | Institution Admin | Invigilator | Candidate |
|---|:---:|:---:|:---:|:---:|
| Manage institutions | ✅ | ❌ | ❌ | ❌ |
| Create / edit exams | ✅ | ✅ | ❌ | ❌ |
| Create / edit questions | ✅ | ✅ | ❌ | ❌ |
| Upload candidates (CSV) | ✅ | ✅ | ❌ | ❌ |
| Publish / schedule exam | ✅ | ✅ | ❌ | ❌ |
| Pause / extend live exam | ✅ | ✅ | ❌ | ❌ |
| Monitor live exam | ✅ | ✅ | ✅ | ❌ |
| Approve session recovery | ✅ | ✅ | ✅ | ❌ |
| View reports & analytics | ✅ | ✅ | ❌ | ❌ |
| Download reports | ✅ | ✅ | ❌ | ❌ |
| Attempt exam | ❌ | ❌ | ❌ | ✅ |
| View own results | ❌ | ❌ | ❌ | ✅ |

#### 5.2.3 Invigilator Management
- Institution Admin creates Invigilator accounts within their tenant.
- An Invigilator is assigned to specific exams (not the institution globally).
- Invigilator cannot create, edit, or delete any exam or question.
- Invigilator can only see candidates and statuses for exams assigned to them.

---

### 5.3 Candidate Onboarding

#### 5.3.1 Bulk CSV Upload
- Institution Admin uploads a CSV file to register candidates for an exam.
- Required CSV columns:
  - `first_name` (required)
  - `last_name` (required)
  - `email` (required, must be valid and unique within the exam)
  - `roll_number` / `candidate_id` (optional, institution-defined)
  - `section` / `group` (optional, for grouping in reports)
- System validates the CSV on upload:
  - Detects duplicate emails within the file.
  - Detects already-registered emails for the same exam.
  - Flags invalid email formats.
  - Reports a summary: "X candidates registered, Y skipped (duplicates), Z failed (invalid)".
- On successful upload, system triggers exam invitation emails to all valid candidates.
- Admin can re-upload an updated CSV; new rows are added, existing rows are ignored (no overwrite without an explicit override flag).
- Admin can manually add a single candidate outside the CSV flow.
- Admin can deactivate / remove a candidate before the exam starts.

#### 5.3.2 Exam Invitation Email
- System sends an automated email to each registered candidate containing:
  - Exam name and scheduled date/time.
  - Unique exam access link (tokenized per candidate).
  - Instructions summary.
  - Support contact.
- OTP-on-email verification is provisioned as a future integration hook — not active in MVP, but the email flow must be designed to support it.
- A reminder email is sent 24 hours before the exam start time (configurable by admin).

---

### 5.4 Authentication & Login

#### 5.4.1 Admin & Invigilator Login
- Email + password-based login.
- Passwords must be securely hashed at rest.
- Sessions are managed via secure tokens (access + refresh token pattern).
- Access token expiry: 15 minutes.
- Refresh token expiry: 7 days.
- Failed login lockout: 5 consecutive failures → account locked for 15 minutes.
- Password reset via email link (token valid for 1 hour).

#### 5.4.2 Candidate Login
- Candidates do not set a password.
- Login flow:
  1. Candidate clicks unique exam link from their invitation email.
  2. System verifies the token in the link (candidate identity + exam association).
  3. Candidate is prompted to enter their registered email address for confirmation.
  4. [Future: OTP sent to email for verification — integration hook must exist in the auth flow].
  5. On successful verification, candidate is granted a time-scoped exam session.
- The exam session is valid only during the exam window.
- Only **one active session** is permitted per candidate per exam. Opening a second session invalidates the first.

---

### 5.5 Exam Management

#### 5.5.1 Exam Creation
Institution Admin creates an exam with the following configuration:

**Basic Details**
- Exam Name (required)
- Exam Type: Mock | Final (affects configurable post-exam behavior)
- Description / Instructions for candidates (rich text, shown on the pre-exam instructions screen)
- Tags (optional, for internal categorization)

**Scheduling**
- Start Date & Time (timezone-aware)
- End Date & Time (defines the window within which candidates can start)
- Candidate start deadline: A candidate must initiate the exam within X minutes of the window opening (configurable). If they haven't started by the deadline, they are locked out.

**Exam Timer**
- Total exam duration (umbrella timer) in minutes (e.g., 60 minutes).
- The umbrella timer starts when the candidate clicks "Start Exam" and counts down continuously, irrespective of individual question timers.
- If the umbrella timer expires, the entire exam is auto-submitted with all unanswered questions marked as Unanswered.

**Question Timer**
- Per-question time limit in seconds (e.g., 90 seconds per question).
- When a question timer expires: the question is automatically marked as **Unanswered (0 marks)** and the system moves to the next question. The candidate cannot return.
- The question timer runs independently alongside the umbrella timer.

**Scoring**
- Marks per correct answer (e.g., +4).
- Negative marking: Yes / No. If Yes, specify marks deducted per wrong answer (e.g., -1).
- Unanswered questions: always 0 marks (no negative penalty).

**Post-Exam Configuration**
- Show score to candidate immediately: Yes / No.
- Show correct answers to candidate after exam: Yes / No (configurable per exam — default: No for Final, Yes for Mock — admin can override).
- Show answer explanations (if any): Yes / No (tied to the above toggle; explanation field supported per question).

**Randomization**
- Randomize question order per candidate: Yes / No.
- Randomize answer option order per candidate: Yes / No.

**Recovery Settings**
- Allow session recovery: Yes / No.
- Maximum recovery attempts per candidate: 1–3 (default: 3).
- Recovery authorization: Admin-approved (always; no self-serve recovery).
- Grace window (time before a dropped session is considered abandoned): configurable, default **15 minutes**.

#### 5.5.2 Exam States
An exam progresses through the following states:

```
DRAFT → PUBLISHED → SCHEDULED → LIVE → PAUSED → COMPLETED → ARCHIVED
```

| State | Description |
|---|---|
| DRAFT | Exam is being configured. Not visible to candidates. |
| PUBLISHED | Configuration finalized. Invitation emails can be sent. |
| SCHEDULED | Within 24 hours of start time. System is in readiness mode. |
| LIVE | Exam window is open. Candidates can start. |
| PAUSED | Admin has paused the exam. All candidate timers are frozen. |
| COMPLETED | Exam window closed. No new starts allowed. Results finalized. |
| ARCHIVED | Historical record. Read-only. |

#### 5.5.3 Exam Lifecycle Controls (Admin)
- **Publish:** Moves exam from DRAFT → PUBLISHED. Triggers invitation emails.
- **Pause (Emergency):** Admin can pause a LIVE exam. All active candidate sessions are frozen — timers stop, no new answers can be submitted. Candidates see an "Exam is temporarily paused" screen.
- **Resume:** Admin resumes a paused exam. All frozen sessions resume from where they left off; timers restart.
- **Extend:** Admin can extend the exam duration by X additional minutes (adds to the umbrella timer for all active and not-yet-started candidates).
- **Force-Close:** Admin can force-close an exam before the scheduled end. All in-progress sessions are auto-submitted immediately.
- Once an exam is LIVE, question content and correct answers cannot be modified.

#### 5.5.4 Exam Cloning
- Admin can clone an existing exam to create a new one.
- Cloning copies all settings and questions; scheduling and candidate lists are reset.

---

### 5.6 Question Management

#### 5.6.1 Question Bank
- Each institution has its own question bank, scoped to their tenant.
- Questions in the bank can be reused across multiple exams.
- Questions have a lifecycle status: Active | Archived.

#### 5.6.2 Supported Question Types (MVP)

| Type | Code | Description |
|---|---|---|
| Single Correct MCQ | `MCQ_SINGLE` | 4 options, exactly one correct answer. Auto-graded. |
| Multiple Correct MCQ | `MCQ_MULTI` | 4+ options, one or more correct answers. Full marks only if all correct options are selected and no incorrect options are selected. Admin can configure partial marking. |
| True / False | `TRUE_FALSE` | 2 options (True, False). Auto-graded. |

**Future Types (Out of Scope for MVP):**
- Descriptive / Short Answer (manual evaluation)
- Numerical Input (typed number, auto-graded)

#### 5.6.3 Question Fields
Each question contains:
- Question text (rich text — supports bold, italic, inline code, images via URL)
- Question type: MCQ_SINGLE | MCQ_MULTI | TRUE_FALSE
- Options — each option has: option text (rich text) + correct/incorrect flag
- Explanation (optional, shown post-exam if the exam is configured to display it)
- Difficulty level: Easy | Medium | Hard (used for filtering and analytics)
- Tags (for categorization and filtering, e.g., "Algebra", "Chapter 3")
- Per-question time limit (can be set at the question level or inherited from the exam default)
- Marks for correct answer (can override exam-level default)
- Negative marks for wrong answer (can override exam-level default)

#### 5.6.4 Question Creation Methods
- **Manual creation** via form in admin portal (one question at a time).
- **Bulk import** via CSV/Excel upload.
  - Required columns: question text, options (A/B/C/D), correct option(s), explanation, difficulty, tags, time limit.
  - System validates format and flags errors before completing the import.

#### 5.6.5 Assigning Questions to an Exam
- Admin selects questions from the question bank to assign to an exam.
- Admin can filter by tags, difficulty level, and question type.
- Admin can set display order (or enable randomization).
- Admin can override per-question time limits at the exam level.
- Total question count and estimated exam duration are displayed in real time as questions are added.

---

### 5.7 Candidate Exam Experience

#### 5.7.1 Pre-Exam Flow
1. Candidate receives exam invitation email with a unique access link.
2. Candidate clicks the link → lands on the **Exam Login Page**.
3. Candidate enters their registered email to verify identity.
4. On successful verification, candidate is shown the **Instructions Screen**:
   - Exam name, total duration, total number of questions.
   - Rules: no going back, one question at a time, timer behavior, integrity rules.
   - System compatibility check (browser, screen resolution).
   - Mandatory: candidate must check an "I have read and understood the instructions" checkbox before proceeding.
5. Candidate clicks **"Start Exam"** — this action:
   - Starts the umbrella timer (server-side).
   - Forces the browser into fullscreen mode.
   - Records the exam start timestamp.
   - Locks the candidate into the exam interface.
6. The "Start Exam" button is available only within the defined exam window and before the start deadline.

#### 5.7.2 During the Exam — Question Interface
- Candidate sees **one question at a time**. No question palette or backward/forward navigation.
- UI Layout (desktop):
  - **Top bar:** Exam name | Umbrella timer (counting down) | Question number (e.g., "Question 5 of 40")
  - **Question area:** Question text (rich text, images supported)
  - **Options area:** Radio buttons (MCQ_SINGLE / TRUE_FALSE) or Checkboxes (MCQ_MULTI)
  - **Per-question timer:** Prominent countdown timer displayed below the question
  - **Submit button:** Enabled once an option is selected. Label: "Submit & Next"

#### 5.7.3 Question Flow
1. Question is displayed and the per-question countdown begins.
2. Candidate selects their option(s).
3. Candidate clicks **"Submit & Next"**.
4. Answer is persisted to the server immediately.
5. System shows immediate feedback (if configured for the exam): ✅ Correct / ❌ Incorrect + correct answer.
6. After a brief pause (or on "Continue" click), system auto-advances to the next question.
7. If the per-question timer expires before submission:
   - Question is auto-marked as **Unanswered** (0 marks).
   - System moves to the next question automatically.
   - Candidate cannot return to the skipped question.
8. Once an answer is submitted, it is **final and cannot be changed**.
9. After the last question, the exam auto-submits and the candidate is taken to the Results screen.

#### 5.7.4 Umbrella Timer Behavior
- The umbrella timer runs continuously from the moment the exam starts.
- It is not paused or affected by individual question timers.
- When the umbrella timer reaches 0:
  - All remaining unanswered questions are marked as Unanswered.
  - The exam is auto-submitted.
  - Candidate is redirected to the Results screen.
- The umbrella timer is **server-authoritative** — the client displays it but cannot manipulate it.

#### 5.7.5 Post-Exam Screen
- Candidate is shown an **"Exam Completed"** screen with:
  - Total score
  - Total correct / incorrect / unanswered counts
  - Percentage
  - Rank and Percentile (shown once computed — may appear a few seconds after exam submission)
  - "View Detailed Results" button (visible only if admin has enabled answer review)
- If "Show correct answers" is enabled: candidate can review each question with their selected answer highlighted (green for correct, red for incorrect), the correct answer, and the explanation (if provided).

#### 5.7.6 Integrity Enforcement on the Client
- Exam interface runs in fullscreen (enforced via browser Fullscreen API).
- A fullscreen exit attempt triggers a **warning overlay**: "Return to fullscreen immediately. Repeated violations will be flagged." The overlay blocks exam content until the candidate returns to fullscreen.
- Each fullscreen exit is recorded as a **proctoring event**.
- After **3 fullscreen exits**, the candidate is flagged in the admin monitoring view (not auto-disqualified — admin decides the action).
- Tab switching / window switching is detected and logged.
- Right-click is disabled within the exam interface.
- Copy-paste keyboard shortcuts are disabled.
- Browser developer tools opening is detected and logged.
- All proctoring events are sent to the server and stored in the **Exam Activity Log**.

#### 5.7.7 Exam Activity Log
Every significant candidate action is recorded in an immutable **Exam Activity Log**:

| Event | Logged Data |
|---|---|
| Exam started | timestamp, IP address, browser/device info |
| Question displayed | question ID, timestamp |
| Answer submitted | question ID, selected option(s), timestamp, time taken |
| Question timed out | question ID, timestamp |
| Exam auto-submitted | timestamp, reason (timer expired / last question answered) |
| Session disconnected | timestamp, last confirmed question |
| Session resumed | timestamp, question resumed at |
| Fullscreen exited | timestamp, cumulative count |
| Tab switch detected | timestamp, cumulative count |
| Developer tools detected | timestamp |
| Admin paused exam | timestamp, admin identity |
| Admin resumed exam | timestamp, admin identity |

This log is the authoritative audit trail for dispute resolution. It is **immutable** — no one can edit or delete entries.

---

### 5.8 Proctoring & Integrity

#### 5.8.1 Integrity Controls Summary

| Control | Behaviour |
|---|---|
| One active session per candidate | Opening a second session invalidates the first |
| No backward navigation | No "Previous" button; already-completed questions cannot be revisited |
| Immutable submitted answers | Once submitted, an answer cannot be changed |
| Server-authoritative timer | Client displays the timer but cannot influence it; server governs timing |
| Fullscreen enforcement | Enforced on exam start; violations are warned and logged |
| Tab / window switch detection | Detected via browser visibility events; violations logged |
| Right-click + copy-paste disabled | Blocked within the exam interface |
| No pre-loading of future questions | System delivers one question at a time; candidates cannot access upcoming questions |
| Randomized question + option order | Per-candidate randomization, seeded at session start for consistency on reconnect |
| Immutable audit log | Complete, tamper-proof record of all candidate activity |

#### 5.8.2 Proctoring Flags
- Each candidate in a live exam has a **Proctoring Risk Score** visible to the Invigilator/Admin:
  - 🟢 **Clean** — no violations
  - 🟡 **Flagged** — 1–2 integrity events
  - 🔴 **High Risk** — 3+ integrity events
- Admin/Invigilator can view the detailed event log for any flagged candidate.
- Admin can manually **disqualify** a candidate (status moves to DISQUALIFIED; their results are voided).

#### 5.8.3 Fullscreen & Kiosk Enforcement
- On exam start, the system requests fullscreen from the browser.
- If the candidate **denies** fullscreen permission, they cannot proceed — a blocking prompt is shown until they grant it.
- During the exam, any fullscreen exit immediately shows a blocking warning overlay.
- The candidate must click "Return to Fullscreen" to continue.
- Keyboard shortcuts for exiting fullscreen (e.g., Esc, F11) are intercepted and warned against.

---

### 5.9 Session Recovery

#### 5.9.1 What Counts as a Disconnection
A candidate session is considered **disconnected** when:
- The browser is closed or crashes.
- The device restarts or loses power.
- Internet connectivity drops for more than 60 seconds (configurable per exam).
- The candidate navigates away from the exam URL.

#### 5.9.2 Session State Preservation
- On every answer submission, the server durably persists:
  - The submitted answer (immutable).
  - The current question index.
  - The remaining umbrella timer value (server-computed).
  - All proctoring events to date.
- Answers already submitted are **never lost**, regardless of the nature of the disconnection.
- The umbrella timer continues counting down server-side even when the client is disconnected.

#### 5.9.3 Grace Window
- When a disconnection is detected, the system enters a **Grace Period** (default: 15 minutes, configurable per exam).
- During the grace period:
  - The session enters a `DISCONNECTED` state.
  - The umbrella timer continues server-side.
  - The admin monitoring view shows the candidate as "Disconnected."
- If the candidate reconnects within the grace window → self-reconnect is offered (see 5.9.4).
- If the grace window expires without reconnection → the session is locked; admin must approve recovery to reopen it.

#### 5.9.4 Self-Reconnect (Within Grace Window)
- Candidate reopens the exam link while still within the grace window.
- System detects an existing disconnected session.
- Candidate is shown: *"You were disconnected. You have [X minutes] remaining on your exam. Resume now?"*
- Candidate confirms → exam resumes from the next unanswered question with the correct remaining time.
- A grace-window self-reconnect does **not** consume a recovery attempt.

#### 5.9.5 Admin-Approved Recovery (After Grace Window / Special Cases)
- After the grace window expires, the session is locked.
- Admin or Invigilator sees the candidate listed as "Requires Recovery" in the monitoring dashboard.
- Admin reviews the candidate's event log to assess legitimacy of the claim.
- Admin approves recovery → system sends a recovery link to the candidate's registered email.
- Candidate uses the recovery link to resume from the next unanswered question.
- Remaining time: server-computed (umbrella timer continued counting during the outage period).
- Each approval consumes one recovery attempt. Maximum **3 recovery attempts** per candidate per exam (configurable).
- Once all attempts are exhausted, no further recovery is possible. Admin is notified.

#### 5.9.6 Recovery Eligibility Rules
- Recovery is available only while the exam window is still open.
- Recovery is not available after the exam reaches COMPLETED or FORCE-CLOSED status.
- Candidates who have answered all questions are not eligible for recovery.
- Candidates who have been manually DISQUALIFIED are not eligible for recovery.

---

### 5.10 Results & Reporting

#### 5.10.1 Result Computation
- Results are computed automatically upon exam completion (via auto-submit or admin force-close).
- Computation logic:
  - For each answered question: submitted answer(s) are compared against correct answer(s).
  - **MCQ_SINGLE / TRUE_FALSE:** +marks if correct; -negative_marks if wrong (if negative marking is enabled); 0 if unanswered.
  - **MCQ_MULTI:** Full marks are awarded only if all correct options are selected and no incorrect options are selected. Partial marking logic applies if configured by admin.
  - **Unanswered:** always 0 marks.
- Total score, percentage, correct count, incorrect count, and unanswered count are computed and stored.

#### 5.10.2 Candidate Result View
- Candidate is redirected to the Result Screen immediately after exam submission.
- Result Screen displays:
  - Total Score (e.g., 84 / 120)
  - Percentage
  - Correct / Incorrect / Unanswered counts
  - Time taken
  - Rank and Percentile (displayed once computed — may appear a few seconds after submission)
- If "Show Correct Answers" is enabled by admin: candidate can review each question showing their selected answer (highlighted green/red), the correct answer, and the explanation (if provided).

#### 5.10.3 Institution Reports
Institution Admin can access the following reports from the admin portal:

**1. Exam Summary Report**
- Total registered candidates
- Total started / completed / not started / disqualified
- Average score, highest score, lowest score
- Score distribution histogram
- Pass / fail counts (if a pass threshold is configured)

**2. Candidate-Level Report (Rank List)**
- Candidate name, roll number, email
- Score, percentage, rank, percentile
- Correct / Incorrect / Unanswered counts
- Time taken
- Status (Completed / Disqualified / Not Started)
- Sortable and filterable by all columns

**3. Question-Level Analysis Report**
- Per question: attempt rate, correct rate, incorrect rate, skip rate
- Average time spent per question
- Difficulty calibration (actual performance vs. configured difficulty level)

**4. Proctoring / Integrity Report**
- Candidates flagged with integrity events
- Event counts per candidate (tab switches, fullscreen exits, developer tools detections)
- Full event log downloadable per candidate

**5. Downloadable Formats**
- All reports exportable as **CSV** and **PDF**.
- PDF certificates of completion / participation — generated per candidate; downloadable by admin as a bulk ZIP or sent to candidate email.
- Certificate content is configurable: institution name, exam name, candidate name, score, date.

#### 5.10.4 Rank & Percentile Computation
- Rank is computed after all candidates have submitted (or the exam window closes).
- **Rank** = position in the list when all candidates are sorted by total score descending. Ties share the same rank.
- **Percentile** = (number of candidates scoring less than this candidate ÷ total candidates) × 100.
- Rank and percentile are computed as a background job after the exam closes and populated once ready.

---

### 5.11 Admin Live Monitoring

#### 5.11.1 Live Monitoring Dashboard
During a LIVE exam, Institution Admin and Invigilator have access to a real-time monitoring view:

**Aggregate Stats Panel**
- Total registered | Started | Completed | Not Started | Disconnected | Flagged
- Counts refresh in near real-time (live push or short polling interval).

**Candidate Status Table**
- Each row: Candidate Name, Roll No., Status, Current Question No., Time Remaining, Proctoring Risk Level.
- Status values: Not Started | In Progress | Disconnected | Completed | Disqualified | Requires Recovery
- Sortable by any column.
- Filterable by status and risk level.

**Per-Candidate Actions**
- View detailed activity / event log.
- Approve session recovery.
- Disqualify candidate.
- Send a manual reminder email (to candidates who have not started).

#### 5.11.2 Exam Control Panel (Admin)
- **Pause Exam:** Freezes all active sessions. Candidates see a pause screen. Timers stop.
- **Resume Exam:** Resumes all frozen sessions. Timers restart from where they stopped.
- **Extend Duration:** Adds N minutes to the umbrella timer for all active and not-yet-started candidates.
- **Force Close:** Immediately submits all in-progress sessions.

---

## 6. Non-Functional Requirements

### 6.1 Performance

| Requirement | Target |
|---|---|
| Exam page load time (candidate) | < 2 seconds (p95) |
| Answer submission response time | < 500ms (p95) |
| Result computation time | < 60 seconds post-exam close |
| Report generation (large cohort ~1,000) | < 5 minutes |
| Admin monitoring view refresh | Near real-time (< 10 seconds) |

### 6.2 Scalability

| Requirement | Target |
|---|---|
| Concurrent candidates (Phase 1) | 20,000 |
| Concurrent exams (across all tenants) | 100+ |
| Architecture | Must support horizontal scaling — no single points of failure |
| Answer submission throughput | Must sustain peak load of ~5,000 submissions/second |

### 6.3 Reliability & Availability
- **Uptime SLA:** 99.9% during active exam windows.
- **Zero data loss:** All confirmed answer submissions must be durably persisted before a success response is returned to the candidate.
- **Graceful degradation:** Real-time monitoring must gracefully fall back to a polling model if the live connection drops.
- **Automated backups:** Daily automated backups with point-in-time recovery capability.

### 6.4 Security
- All data in transit must be encrypted (HTTPS/TLS only — no plain HTTP).
- All data at rest must be encrypted at the storage layer.
- Passwords must be stored using a strong, slow hashing algorithm (never plain text or reversible encryption).
- Session tokens must use secure, tamper-proof signing. No sensitive data in URL query parameters.
- Rate limiting must be applied on all public-facing endpoints, including login and answer submission.
- Protection against common web vulnerabilities: SQL injection, XSS, CSRF.
- Dependency and code security scanning must be part of the CI pipeline.

### 6.5 Multi-Tenancy
- Strict data isolation per institution — one institution can never access another's data.
- Tenant isolation enforced at the platform/middleware level, not left to individual feature implementations.
- Institution-specific configurations (branding, settings) supported per tenant.
- Tenant data can be exported or purged independently (GDPR-readiness).

### 6.6 Browser Compatibility (Desktop Only)

| Browser | Minimum Version |
|---|---|
| Google Chrome | 110+ |
| Mozilla Firefox | 110+ |
| Microsoft Edge | 110+ |
| Safari | 16+ |

- Mobile browsers: **Not supported.** The exam portal must detect mobile user-agents and display a clear "Desktop browser required" message.
- Internet Explorer: **Not supported.**

### 6.7 Accessibility
- Admin portal: WCAG 2.1 Level A compliance minimum.
- Candidate exam interface: high contrast support, minimum font size 16px, keyboard navigable.

### 6.8 Observability
- All platform services must emit structured logs.
- Key metrics to be tracked: error rates, response latency, active session count, queue depth.
- Alerts must be configured for: high error rate spikes, session failure anomalies, and service health degradation.
- A real-time operational health dashboard must be available to the Super Admin.

---

## 7. Out of Scope (MVP)

The following are explicitly **not included** in the 10-day MVP build:

| Feature | Rationale |
|---|---|
| Mobile support | Desktop-only for MVP |
| Webcam / video proctoring | Not required |
| Screen recording | Future scope |
| Descriptive / essay questions | Future scope |
| Numerical answer type | Future scope |
| Self-serve institution signup portal | Sales-led onboarding model |
| Payment gateway integration | Pricing model deferred |
| Multi-language / localization support | Not requested |
| AI-generated questions | Future scope |
| Offline exam mode | Out of scope |
| Parent / guardian portal | Out of scope |
| LMS integrations (Moodle, Canvas, etc.) | Future scope |
| Advanced question media (audio / video embeds) | Future scope |
| Sectioned exams with separate per-section timers | Future scope |

---

## 8. Future Scope

| Feature | Priority | Notes |
|---|---|---|
| OTP-on-email login for candidates | High | Integration hook provisioned in MVP auth flow |
| Mobile support | High | Responsive design + PWA |
| Screen recording proctoring | Medium | Client-side capture or third-party integration |
| Descriptive questions + manual evaluation | Medium | Requires evaluator workflow and UI |
| Numerical input question type | Medium | Auto-graded by exact match or range |
| Section-wise exams with separate timers | Medium | Common requirement for competitive exam formats |
| Question media (images, audio, video embeds) | Medium | Enhanced rich text editor |
| AI-powered question generation | Low | LLM integration (OpenAI / Gemini) |
| LMS integrations | Low | API-first design supports this |
| Analytics dashboard for Super Admin | Medium | Cross-tenant aggregated insights |
| White-labeling per institution | Low | Custom domain, logo, color theme |
| Certificate designer (drag & drop) | Low | Visual template builder |

---

## 9. Open Assumptions

The following assumptions were made during PRD creation and should be validated with stakeholders before development begins:

| # | Assumption | If Wrong — Impact |
|---|---|---|
| A1 | MCQ_MULTI: full marks require ALL correct options selected with NO incorrect options selected (no partial marking by default) | Scoring logic change required |
| A2 | Grace window default is 15 minutes; self-reconnect within this window does not consume a recovery attempt | Recovery flow redesign |
| A3 | Rank and percentile are computed asynchronously after exam close — candidates may see them a few seconds after the result screen loads | UX change needed |
| A4 | Certificate template is fixed for MVP (not a drag-and-drop designer); admin provides institution name and logo URL | Scope increase if customization is required |
| A5 | Invigilator cannot create exams but CAN approve session recovery for their assigned exams | Role permissions redesign |
| A6 | Randomized question order is seeded per-candidate at session start and stored — ensuring the same order is restored on reconnect | Architecture change |
| A7 | Candidate email is the unique identifier per exam (no two candidates can share an email address within the same exam) | Data model change |
| A8 | All timestamps are stored in UTC; the UI displays them in the user's local timezone | Localization scope increase |
| A9 | The platform sends email notifications only — no SMS or push notification support in MVP | Integration scope change |
| A10 | PDF certificate generation is handled server-side; no client-side rendering | Technical approach change |

---

## 10. Glossary

| Term | Definition |
|---|---|
| Tenant | An institution (school, college, institute) registered on the ChalkNBoard platform |
| Exam Window | The time period during which candidates are permitted to start an exam |
| Umbrella Timer | The total exam duration countdown that begins when a candidate starts the exam |
| Question Timer | A per-question countdown timer that runs independently alongside the umbrella timer |
| Grace Window | The period after a disconnection during which a candidate can self-reconnect without admin approval |
| Session Recovery | The admin-approved process of reopening a locked or abandoned exam session |
| Proctoring Event | Any integrity-related candidate action logged during an exam (e.g., tab switch, fullscreen exit) |
| Proctoring Risk Score | A traffic-light indicator (🟢 / 🟡 / 🔴) of the level of integrity violations during a session |
| MCQ_SINGLE | Single-correct multiple choice question |
| MCQ_MULTI | Multiple-correct multiple choice question |
| TRUE_FALSE | Binary choice question (True or False) |
| Rank | A candidate's position when all scores for an exam are sorted in descending order |
| Percentile | The percentage of candidates in the exam who scored lower than a given candidate |
| Audit Log | The immutable, server-side record of all candidate actions during an exam session |
| Multi-tenant | A platform architecture where one instance serves multiple institutions with complete data isolation |

---

*End of PRD — ChalkNBoard Online Assessment Platform v1.1*  
*Authored by: Product Manager, ChalkNBoard*  
*Next Handoff: Technical Architecture Document (TAD) — Lead Architect*
