# ChalkNBoard — Product Requirements Document
# MVP2 (Wave 2 Release)

**Version:** 1.0  
**Status:** Draft — Pending MVP1 Completion  
**Author:** Product Manager, ChalkNBoard  
**Date:** 29 September 2026  
**Dependency:** MVP2 builds on top of a live, stable MVP1. All MVP1 features are assumed to be in production.  
**Scale Target:** 20,000 concurrent users  

---

## Table of Contents
1. [MVP2 Scope Summary](#1-mvp2-scope-summary)
2. [Incremental Functional Requirements — MVP2](#2-incremental-functional-requirements--mvp2)
   - 2.1 Super Admin Dashboard
   - 2.2 Invigilator Role & Full RBAC
   - 2.3 Authentication Hardening
   - 2.4 Exam Management Additions
   - 2.5 Question Bank & Enrichment
   - 2.6 Candidate Exam Experience Enhancements
   - 2.7 Proctoring Enhancements
   - 2.8 Results & Reporting Enhancements
   - 2.9 Admin Live Monitoring Dashboard
3. [Non-Functional Upgrades — MVP2](#3-non-functional-upgrades--mvp2)
4. [Dependencies on MVP1](#4-dependencies-on-mvp1)

---

## 1. MVP2 Scope Summary

MVP2 is an **additive release**. All MVP1 functionality remains unchanged. The following features are introduced on top of the stable MVP1 base.

| Feature | MVP2 Addition | Notes |
|---|---|---|
| Super Admin dashboard | ✅ New | UI for institution management and platform health |
| Invigilator role | ✅ New | Distinct role with exam-scoped read + recovery access |
| Full RBAC (4 roles) | ✅ New | Extends MVP1's 2-role extensible framework |
| Failed login lockout | ✅ New | 5 attempts → 15-min lock + admin notification |
| Exam extend duration | ✅ New | Add minutes to umbrella timer mid-exam |
| Exam cloning | ✅ New | Copy exam settings + questions; reset schedule/candidates |
| Candidate start deadline | ✅ New | Lock out candidates who miss the start window |
| Negative marking | ✅ New | Configurable deduction per wrong answer |
| Shared question bank | ✅ New | Questions reusable across multiple exams |
| Difficulty levels + tags | ✅ New | Per question; enables filtering and analytics |
| Answer explanations | ✅ New | Shown post-exam if exam is configured to display them |
| Per-question immediate feedback | ✅ New | ✅ Correct / ❌ Incorrect shown after each submission |
| Rank + percentile computation | ✅ New | Async computation; displayed on candidate result screen |
| Proctoring Risk Score | ✅ New | 🟢🟡🔴 visible to admin per candidate |
| Admin disqualify candidate | ✅ New | Voids candidate result; status set to DISQUALIFIED |
| Proctoring / Integrity Report | ✅ New | Per-candidate event counts + downloadable event log |
| Admin Live Monitoring Dashboard | ✅ New | Real-time candidate status table + aggregate stats |
| PDF certificates of completion | ✅ New | Per-candidate; bulk ZIP download or email delivery |
| Scale to 20,000 concurrent | ✅ New | Full infra provisioning + load testing |
| WCAG 2.1 Level A accessibility | ✅ New | Admin portal + candidate exam interface |

---

## 2. Incremental Functional Requirements — MVP2

---

### 2.1 Super Admin Dashboard

#### 2.1.1 Institution Management UI
- Super Admin can log into a dedicated admin portal.
- **Create Institution:** Form with Institution Name, subdomain, primary contact name and email.
- **List Institutions:** Table view with exam count, candidate count, last active exam, status (Active / Inactive).
- **Activate / Deactivate:** Toggle institution status. Deactivated institutions cannot start new exams.
- **View Institution Detail:** Drill into an institution's exam list, candidate counts, and platform health.

#### 2.1.2 Platform Health Overview
- Cross-institution metrics: total active exams, total candidates currently in-session, error rate indicators.
- Alert panel for anomalies (e.g., high session failure rate at a specific institution).

#### 2.1.3 Super Admin Authentication
- Super Admin login is a separate, protected endpoint.
- Super Admin accounts are provisioned via a secure bootstrap process (not self-registration).

---

### 2.2 Invigilator Role & Full RBAC

#### 2.2.1 Invigilator Role Definition

| Capability | Invigilator |
|---|---|
| Create / edit exams | ❌ |
| Create / edit questions | ❌ |
| Upload candidates | ❌ |
| Publish / schedule exam | ❌ |
| Pause / extend live exam | ❌ |
| Monitor live exam (read-only) | ✅ |
| Approve session recovery | ✅ |
| View candidate activity log | ✅ |
| Disqualify candidate | ❌ |
| View reports | ❌ |
| Download reports | ❌ |

#### 2.2.2 Invigilator Management
- Institution Admin creates Invigilator accounts (email + temporary password).
- An Invigilator is assigned to specific exams — not the whole institution.
- Invigilator can only see candidates and data for their assigned exams.

#### 2.2.3 RBAC Upgrade
- Extend MVP1's 2-role middleware to support all 4 roles: `SUPER_ADMIN`, `INSTITUTION_ADMIN`, `INVIGILATOR`, `CANDIDATE`.
- No architectural change required (MVP1 was designed as RBAC-extensible).
- Each endpoint's permission rule is updated to include the Invigilator and Super Admin permissions as per the capabilities matrix.

---

### 2.3 Authentication Hardening

#### 2.3.1 Failed Login Lockout
- After **5 consecutive failed login attempts**, the account is locked for **15 minutes**.
- Lockout applies per account (not per IP, to avoid locking legitimate users sharing an IP).
- IP-level rate limiting (already in MVP1) continues as an additional layer.
- On lockout: admin account owner receives an email notification.
- Super Admin can manually unlock a locked account.

---

### 2.4 Exam Management Additions

#### 2.4.1 Extend Exam Duration (Mid-Exam)
- Institution Admin can add N minutes to the umbrella timer for all active and not-yet-started candidates while an exam is LIVE.
- Freeze is not required — extension takes effect immediately for active sessions.
- Extension is logged to the exam activity log.
- Admin cannot reduce exam duration (only extend).

#### 2.4.2 Exam Cloning
- Admin selects an existing exam and chooses "Clone."
- Cloning copies: all exam settings (timers, scoring, toggles) and all associated questions.
- Cloning resets: schedule (dates blank), candidate list (empty), status (DRAFT).
- Admin gives the cloned exam a new name and schedules it.

#### 2.4.3 Candidate Start Deadline
- Admin configures a start deadline: a candidate must initiate the exam within X minutes of the exam window opening.
- If a candidate has not started by the deadline: their status is set to `LOCKED_OUT`; they cannot attempt the exam.
- Locked-out candidates are visible to admin in the monitoring view.
- Admin can manually override and unlock a candidate if needed.

#### 2.4.4 Negative Marking
- Admin configures negative marking at exam creation: Yes / No.
- If Yes: admin specifies marks deducted per wrong answer (e.g., -0.25, -1).
- Scoring update:
  - **MCQ_SINGLE / TRUE_FALSE:** +marks if correct; -negative_marks if wrong; 0 if unanswered.
  - **MCQ_MULTI:** Negative marking per incorrectly selected option (configurable); correctly selected options still award 1 mark each.
- Unanswered questions always 0 (never penalised for not answering).
- Negative marking setting is displayed on the candidate instructions screen.

---

### 2.5 Question Bank & Enrichment

#### 2.5.1 Shared Question Bank
- Questions are moved to an institution-level question bank (not exam-specific).
- Questions can be reused across multiple exams.
- Questions have a lifecycle: Active | Archived.
- Archived questions are not available for new exam assignments but remain in historical records.

#### 2.5.2 Question Enrichment Fields (Added to Question Model)
- **Difficulty level:** Easy | Medium | Hard.
- **Tags:** Multiple tags per question (e.g., "Algebra", "Chapter 3", "Critical Thinking").
- **Answer explanation:** Optional text/rich text shown post-exam if the exam is configured to display it.

#### 2.5.3 Question Filtering in Exam Builder
- Admin can filter the question bank by: question type, difficulty level, and tags.
- Admin can search by keyword in question text.
- Filter panel enables building targeted exam question sets quickly.

---

### 2.6 Candidate Exam Experience Enhancements

#### 2.6.1 Per-Question Immediate Feedback
- Configured per exam (Yes / No).
- When enabled: after the candidate submits an answer, the system shows for ~2 seconds:
  - ✅ **Correct** — highlighted in green.
  - ❌ **Incorrect** — highlighted in red; correct answer revealed.
- Candidate then proceeds to the next question automatically.
- If answer explanations are also enabled: explanation is shown below the feedback for the same 2-second window (or until "Continue" is clicked).

#### 2.6.2 Rank & Percentile on Result Screen
- After all candidates have submitted (or exam window closes), rank and percentile are computed:
  - **Rank:** Position when all candidates sorted by total score descending. Ties share the same rank.
  - **Percentile:** (Candidates scoring less than this candidate ÷ total candidates) × 100.
- These are computed as a background job and pushed to the candidate result screen once ready (may take a few seconds to appear after the result screen loads).
- Displayed on the candidate result screen alongside score and percentage.

---

### 2.7 Proctoring Enhancements

#### 2.7.1 Proctoring Risk Score
- Each candidate in a live exam displays a risk level to admin/invigilator:
  - 🟢 **Clean** — 0 integrity events.
  - 🟡 **Flagged** — 1–2 integrity events.
  - 🔴 **High Risk** — 3+ integrity events.
- Risk score is derived from the exam activity log (already collected in MVP1).
- Visible in the Live Monitoring Dashboard candidate table (see 2.9).
- Also visible in the post-exam Proctoring/Integrity Report.

#### 2.7.2 Admin Ability to Disqualify Candidate
- Institution Admin can manually disqualify a candidate from the Live Monitoring Dashboard or post-exam view.
- On disqualification:
  - Candidate status set to `DISQUALIFIED`.
  - Active session (if any) is terminated.
  - Result is voided (score not included in aggregate reports).
  - Candidate's result screen shows "Result voided" message.
- Disqualification is logged as an exam event (admin ID, timestamp, reason).
- Cannot be reversed without Super Admin action.

#### 2.7.3 Proctoring / Integrity Report
- New report available post-exam to Institution Admin.
- Shows per candidate:
  - Fullscreen exit count
  - Tab switch count
  - Developer tools detection count
  - Proctoring risk level
  - Timestamps of each flagged event
- Full event log for any candidate downloadable as PDF or CSV.
- Filterable by risk level (show only High Risk candidates).

---

### 2.8 Results & Reporting Enhancements

#### 2.8.1 Rank & Percentile in Institution Reports
- Candidate-Level Report (Rank List) is updated to include:
  - Computed rank (numeric)
  - Percentile
- Computed asynchronously post-exam; report reflects final values once computation is complete.

#### 2.8.2 PDF Certificates of Completion
- Generated per candidate upon exam completion.
- Certificate content (configurable by admin per exam):
  - Institution name + logo
  - Candidate name
  - Exam name and date
  - Score and percentage
  - "Certificate of Completion" / "Certificate of Participation" (admin selects)
- Admin can bulk-download all certificates as a ZIP file.
- Admin can email certificates directly to each candidate (triggered from admin portal).
- Certificate layout is a fixed template in MVP2 (drag-and-drop designer is future scope).

---

### 2.9 Admin Live Monitoring Dashboard

#### 2.9.1 Access
- Available to Institution Admin and Invigilator during a LIVE exam.
- Accessible via a "Monitor" button on the exam detail page while the exam is in LIVE or PAUSED state.

#### 2.9.2 Aggregate Stats Panel
Displayed at the top, refreshed in near real-time:
- Total registered | Started | Completed | Not Started | Disconnected | Flagged (🟡 + 🔴)

#### 2.9.3 Candidate Status Table
Each row shows:
- Candidate Name
- Roll Number
- Status: Not Started | In Progress | Disconnected | Completed | Disqualified | Requires Recovery | Locked Out
- Current Question Number (if In Progress)
- Time Remaining (umbrella timer)
- Proctoring Risk Level (🟢 / 🟡 / 🔴)

Table features:
- Sortable by any column.
- Filterable by status and risk level.
- Searchable by candidate name or roll number.

#### 2.9.4 Per-Candidate Actions (from Dashboard)
- **View Activity Log:** Opens immutable event log for the candidate.
- **Approve Session Recovery:** For candidates in "Requires Recovery" state.
- **Disqualify:** Removes candidate from the active exam (admin only, not invigilator).
- **Send Reminder:** Sends a manual reminder email to candidates in "Not Started" state.

#### 2.9.5 Exam Control Panel (on Monitoring Dashboard)
- **Pause Exam:** Freezes all active sessions. Timer stops. Candidates see pause screen.
- **Resume Exam:** Resumes all frozen sessions. Timers restart.
- **Extend Duration:** Adds N minutes to the umbrella timer.
- **Force Close:** Immediately auto-submits all in-progress sessions.

---

## 3. Non-Functional Upgrades — MVP2

### 3.1 Scale: 20,000 Concurrent Users
- Infrastructure provisioned and load-tested to support 20,000 concurrent exam sessions.
- Performance targets remain the same as MVP1 (< 2s page load, < 500ms answer submission).
- Load testing suite must be developed and executed before MVP2 goes live.

### 3.2 Accessibility — WCAG 2.1 Level A
- Admin portal: full WCAG 2.1 Level A compliance audit and remediation.
- Candidate exam interface: high contrast mode, keyboard navigation, screen reader compatibility.

### 3.3 Observability Upgrade
- Structured logging already in MVP1.
- MVP2 adds:
  - Distributed tracing across all services.
  - A real-time operational metrics dashboard (error rates, active sessions, queue depth).
  - PagerDuty or equivalent alerting for high-severity incidents.

---

## 4. Dependencies on MVP1

MVP2 cannot be started until the following MVP1 foundations are stable and in production:

| MVP1 Foundation | Why MVP2 Depends on It |
|---|---|
| Multi-tenant data model | Super Admin UI reads from this; Invigilator scoping requires it |
| RBAC-extensible auth middleware | Adding 2 new roles (Super Admin, Invigilator) without refactoring auth |
| Exam activity log (immutable) | Proctoring Risk Score is derived from this data |
| Session recovery flow | Invigilator's ability to approve recovery assumes the recovery backend exists |
| Report generation (CSV + PDF) | Proctoring report and certificate generation build on the same pipeline |
| Email service abstraction | OTP and certificate emails use the same integration hook |

---

*End of MVP2 PRD — ChalkNBoard*  
*Author: Product Manager, ChalkNBoard*  
*Baseline: PRD_MVP1.md must be fully implemented and stable before MVP2 sprint begins.*
