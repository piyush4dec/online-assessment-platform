# ChalkNBoard — High-Level Architecture Design (HLD)
**For:** MVP1 (Wave 1 Release)  
**Version:** 1.1 — synced with LLD v3.0 (Clean Architecture · rich domain · no domain events)  
**Author:** Lead Architect  
**Date:** 11 October 2026  
**Tech Stack:** Java 25 (LTS) · Spring Boot 4.x · Next.js 15+ · PostgreSQL 16 · Redis 7  
**Scale Target (MVP1):** 5,000 concurrent candidates  
**Scale Ready (MVP2):** 20,000 concurrent candidates without rearchitecting  

---

## Table of Contents
1. [Architecture Philosophy](#1-architecture-philosophy)
2. [System Context (C4 Level 1)](#2-system-context-c4-level-1)
3. [Component Architecture (C4 Level 2)](#3-component-architecture-c4-level-2)
4. [Domain Decomposition — Modular Monolith](#4-domain-decomposition--modular-monolith)
5. [Key Data Flows](#5-key-data-flows)
   - 5.1 Admin: Exam Creation & Publishing
   - 5.2 Candidate: Login & Exam Start
   - 5.3 Candidate: Answer Submission (Hot Path)
   - 5.4 Session Recovery Flow
   - 5.5 Result Computation (Post-Exam)
6. [Database Design](#6-database-design)
7. [Caching Strategy (Redis)](#7-caching-strategy-redis)
8. [Async Processing & Job Queue](#8-async-processing--job-queue)
9. [Authentication & Security Architecture](#9-authentication--security-architecture)
10. [Multi-Tenancy Enforcement](#10-multi-tenancy-enforcement)
11. [Frontend Architecture](#11-frontend-architecture)
12. [API Design Principles](#12-api-design-principles)
13. [Deployment Architecture](#13-deployment-architecture)
14. [Observability Plan](#14-observability-plan)
15. [Extensibility Roadmap (MVP2 Hooks)](#15-extensibility-roadmap-mvp2-hooks)

---

## 1. Architecture Philosophy

### 1.1 Core Principles

| Principle | Decision | Rationale |
|---|---|---|
| **Modular Monolith, not Microservices** | Single deployable Spring Boot JAR with strict package boundaries | MVP1 is a 10-day build. Operational complexity of microservices (service mesh, distributed tracing, service discovery) has zero payoff at this scale. The domain boundaries defined here are the future microservice cut lines. |
| **Stateless API Servers** | All session state externalised to Redis + PostgreSQL | Enables horizontal scaling by adding more instances behind the load balancer — a hard requirement from the PRD. |
| **Event-Driven Async** | Background jobs via an embedded queue (Redis Streams) | Email sending, report generation, and result computation must not block the hot API path. *Note: "event-driven" here means the Redis Streams **job queue** — not in-process DDD domain events. In-process cross-context coordination uses explicit use-case port calls (see AD-12).* |
| **Server-Authoritative for Timers** | Timer state lives in Redis; client only displays | Prevents candidates from manipulating countdown timers. |
| **Zero Data Loss on Hot Path** | Answers written to PostgreSQL synchronously before HTTP 200 is returned | PRD §6.3: "Confirmed answers must be durably persisted before a success response is returned." |
| **RBAC-Extensible from Day 1** | `Role` as an enum in JWT and middleware; 2 roles in MVP1, 4 in MVP2 | Adding `INVIGILATOR` and `SUPER_ADMIN` in MVP2 is a config/code change, not an architectural change. |
| **API-First** | All business logic exposed via versioned REST API | Decouples frontend from backend; future mobile/LMS integrations (PRD §8) plug in without backend changes. |

### 1.2 What This Architecture Enables
- **MVP1 → MVP2 without a rewrite:** Shared question bank, live monitoring (WebSocket), 4-role RBAC, and Invigilator role are additive.
- **Horizontal scale:** Adding 3× API server instances handles 3× load with zero code changes.
- **Future microservice extraction:** Domain packages → individual Spring Boot services if needed post-MVP2.

---

## 2. System Context (C4 Level 1)

```
┌─────────────────────────────────────────────────────────────────────────┐
│                        External Actors                                  │
│                                                                         │
│  ┌──────────────────┐        ┌─────────────────────────────────────┐   │
│  │  Institution     │        │           Candidate                 │   │
│  │  Admin           │        │  (student / professional)           │   │
│  │  (browser)       │        │  (desktop browser only)             │   │
│  └────────┬─────────┘        └──────────────┬──────────────────────┘   │
│           │                                 │                           │
└───────────┼─────────────────────────────────┼───────────────────────────┘
            │  HTTPS                          │  HTTPS
            ▼                                 ▼
┌───────────────────────────────────────────────────────────────────────────┐
│                    ChalkNBoard Platform                                   │
│                                                                           │
│  ┌────────────────────────────────────────────────────────────────────┐  │
│  │                    Load Balancer (NGINX / ALB)                     │  │
│  └────────────────────────────────────────────────────────────────────┘  │
│          │                                       │                        │
│          ▼                                       ▼                        │
│  ┌───────────────────┐                 ┌──────────────────────┐          │
│  │  Admin Portal     │                 │  Candidate Exam      │          │
│  │  (Next.js SSR)    │                 │  Interface           │          │
│  │  /admin/*         │                 │  (Next.js CSR)       │          │
│  └─────────┬─────────┘                 │  /exam/*             │          │
│            │                           └──────────┬───────────┘          │
│            │  REST/JSON                           │  REST/JSON            │
│            ▼                                      ▼                       │
│  ┌────────────────────────────────────────────────────────────────────┐  │
│  │              ChalkNBoard API (Spring Boot 4.x, Java 25)            │  │
│  │                  Modular Monolith — /api/v1/*                      │  │
│  └────────────────────────────────────────────────────────────────────┘  │
│          │               │                    │                           │
│          ▼               ▼                    ▼                           │
│  ┌──────────────┐ ┌──────────────┐  ┌──────────────────────┐            │
│  │  PostgreSQL  │ │  Redis 7     │  │  Object Storage      │            │
│  │  (Primary    │ │  (Cache +    │  │  (S3-compatible)     │            │
│  │  + Replica)  │ │  Job Queue)  │  │  PDFs, CSVs          │            │
│  └──────────────┘ └──────────────┘  └──────────────────────┘            │
│                                                                           │
└───────────────────────────────────────────────────────────────────────────┘
            │
            ▼  SMTP / API
┌───────────────────────┐
│  Email Service        │
│  (SMTP or SendGrid /  │
│  AWS SES)             │
└───────────────────────┘
```

---

## 3. Component Architecture (C4 Level 2)

### 3.1 Backend — Modular Monolith Domains

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                  ChalkNBoard API  (Spring Boot 4.x, Java 25)                        │
│                                                                                     │
│  ┌──────────────────┐  ┌──────────────────────────────────────────────────────────┐ │
│  │  API Layer       │  │                 Domain Modules                           │ │
│  │                  │  │                                                          │ │
│  │  GlobalFilter    │  │  ┌─────────────┐  ┌─────────────┐  ┌─────────────────┐  │ │
│  │  (Auth +         │  │  │   auth      │  │   tenant    │  │     exam        │  │ │
│  │   Tenant         │  │  │             │  │             │  │                 │  │ │
│  │   Resolution)    │  │  │ JWT issue   │  │ Institution │  │ CRUD, State     │  │ │
│  │                  │  │  │ JWT verify  │  │ CRUD        │  │ Machine, Config │  │ │
│  │  Rate Limiter    │  │  │ Refresh     │  │ Dev-seed    │  │                 │  │ │
│  │  (Redis-based)   │  │  │ PwdReset    │  │ only MVP1   │  │                 │  │ │
│  │                  │  │  └─────────────┘  └─────────────┘  └─────────────────┘  │ │
│  │  CORS + CSP      │  │                                                          │ │
│  │  Headers         │  │  ┌─────────────┐  ┌─────────────┐  ┌─────────────────┐  │ │
│  │                  │  │  │  question   │  │  candidate  │  │    session      │  │ │
│  │  Error Handler   │  │  │             │  │             │  │                 │  │ │
│  │                  │  │  │ Q bank      │  │ CSV upload  │  │ Session create  │  │ │
│  └──────────────────┘  │  │ (exam-      │  │ Bulk invite │  │ Timer mgmt      │  │ │
│                        │  │  scoped     │  │ Manual add  │  │ One-session     │  │ │
│                        │  │  MVP1)      │  │ Removal     │  │  enforcement    │  │ │
│                        │  └─────────────┘  └─────────────┘  │ Reconnect       │  │ │
│                        │                                     └─────────────────┘  │ │
│                        │  ┌─────────────┐  ┌─────────────┐  ┌─────────────────┐  │ │
│                        │  │  proctoring │  │   result    │  │  notification   │  │ │
│                        │  │             │  │             │  │                 │  │ │
│                        │  │ Activity    │  │ Score calc  │  │ Email templating│  │ │
│                        │  │ Log (imm.)  │  │ Report gen  │  │ Invitation      │  │ │
│                        │  │ Event write │  │ CSV export  │  │ Reminder        │  │ │
│                        │  │ only        │  │ PDF export  │  │ Recovery link   │  │ │
│                        │  └─────────────┘  └─────────────┘  └─────────────────┘  │ │
│                        └──────────────────────────────────────────────────────────┘ │
│                                                                                     │
│  ┌──────────────────────────────────────────────────────────────────────────────┐   │
│  │                     Shared Infrastructure Layer                              │   │
│  │  PostgreSQL Repositories · Redis Client · Job Queue (Redis Streams) ·       │   │
│  │  S3 Client · Email Gateway · Tenant Context Holder · Clock (server time)    │   │
│  └──────────────────────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

### 3.2 Frontend — Next.js App (Single Repo, Two Route Groups)

```
┌─────────────────────────────────────────────────────────────────────┐
│              Next.js 14+ App (App Router)                           │
│                                                                     │
│  ┌──────────────────────────────────┐  ┌────────────────────────┐  │
│  │  /admin — Institution Admin UI   │  │  /exam — Candidate UI  │  │
│  │  (SSR for initial load, CSR for  │  │  (CSR — exam in full-  │  │
│  │   data-heavy tables)             │  │   screen, no SSR for   │  │
│  │                                  │  │   active exam page)    │  │
│  │  Pages:                          │  │                        │  │
│  │  · Login                         │  │  Pages:                │  │
│  │  · Dashboard (exam list)         │  │  · Exam Login          │  │
│  │  · Exam Create/Edit              │  │  · Instructions Screen │  │
│  │  · Question Manager              │  │  · Active Exam         │  │
│  │  · Candidate Upload (CSV)        │  │    (fullscreen lock)   │  │
│  │  · Exam Controls                 │  │  · Results Screen      │  │
│  │    (Publish/Pause/Resume/Close)  │  │                        │  │
│  │  · Session Recovery Approval     │  │                        │  │
│  │  · Reports (Summary, Rank,       │  │                        │  │
│  │    Question Analysis)            │  │                        │  │
│  └──────────────────────────────────┘  └────────────────────────┘  │
│                                                                     │
│  Shared:                                                            │
│  · API Client (axios/fetch wrapper with JWT refresh logic)          │
│  · Tenant Context (reads subdomain → sets X-Tenant-ID header)      │
│  · Auth Context (access token management, secure httpOnly cookie)   │
│  · Timer Hook (useExamTimer — display only, syncs with server)      │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 4. Domain Decomposition — Modular Monolith (Clean Architecture)

The monolith is partitioned into **bounded contexts**. Each bounded context is organised using **Clean / Hexagonal architecture** with three sub-layers — not a flat Controller/Service/Repository split:

- **`domain/`** — pure Java (no Spring). Rich **aggregate roots** carry business behavior (state machines, scoring, timer logic), plus value objects, enums, and **outbound port** interfaces (`*Repository`, `*Store`, `*Port`).
- **`application/`** — **inbound port** interfaces (`*UseCase`), command/response DTOs, and thin **application services** that orchestrate aggregates and call outbound ports (`@Service`, `@Transactional` allowed here).
- **`infra/`** — all Spring-coupled code: REST controllers, JPA/Redis/Email adapters that implement the ports, scheduler adapters, and **`@Configuration` bean wiring** (the composition root).

> **Dependency rule:** `infra → application → domain`. The domain depends on nothing. See LLD §1 for the full layer contract and dependency diagram.

Each bounded context exposes behavior through **inbound ports (use cases)** and depends on infrastructure through **outbound ports**. Class-level detail (every aggregate, port, adapter, and method signature) lives in the **LLD** — this section lists only the bounded contexts and their responsibilities.

```
com.chalknboard/
│  Layout per bounded context: {context}/domain · {context}/application · {context}/infra
│
├── auth/            Admin login, JWT (RS256) issue/verify/revoke, refresh rotation, password reset
│                    Aggregate: User (password hashing + verification behavior)
│
├── tenant/          Institution provisioning (dev-seed only — no UI in MVP1), subdomain resolution
│                    Aggregate: Institution
│
├── exam/            Exam CRUD + lifecycle; the state machine
│                    (DRAFT→PUBLISHED→SCHEDULED→LIVE→PAUSED→COMPLETED→ARCHIVED)
│                    lives INSIDE the Exam aggregate (not a separate ExamStateMachine class)
│
├── question/        Question bank (exam-scoped in MVP1), CSV import
│                    Aggregate: Question — owns scoring (scoreAnswer/maxScore) and option shuffling
│
├── candidate/       CSV bulk upload, manual add/remove, invite-token identity verification
│                    Aggregate: ExamCandidate
│
├── session/         Hot path. One-session enforcement, server timer, reconnect, recovery.
│                    Aggregate: ExamSession — owns answer submission, timer (SessionTimer VO),
│                    disconnect/reconnect, and recovery-approval behavior
│
├── proctoring/      Write-only immutable activity log (INSERT only — append-only port interface)
│                    Entity: ActivityEvent
│
├── result/          Score computation + Exam Summary / Rank List / Question Analysis reports,
│                    CSV + PDF export. Aggregate: ExamResult (delegates per-question scoring to Question)
│
├── notification/    Template-based email dispatch (invitation, reminder, recovery, password reset)
│                    consumed asynchronously from the Redis Streams job queue
│
└── shared/          Cross-cutting kernel:
    ├── domain/      TenantContext, AppClock, JobQueue (port), domain exceptions
    ├── application/ ApiError
    └── infra/       Servlet filters (Tenant, JWT, RateLimit), GlobalExceptionHandler,
                     RoleGuard (@RequiresRole), RedisJobQueue, and config/ (Security, Redis,
                     JPA, Scheduling, WebMvc — the shared composition root)
```

**Inter-domain rules:**
- Cross-context calls go through **inbound use-case ports**, bridged by **Anti-Corruption-Layer (ACL) adapters** in the caller's `infra/` package — never by importing another context's domain or repository.
- `session` depends on `exam`, `candidate`, and `question` only via its own outbound ACL ports: `ExamStatePort`, `CandidatePort`, `QuestionPort`.
- `result` reads session data via `SessionAnswerPort` (ACL), never the session repository directly.
- `exam` triggers session auto-submit/timer-shift via the `AutoSubmitAllUseCase` port (explicit call — **no domain events**; see AD-12).
- `notification` is invoked asynchronously via the Redis Streams `JobQueue` by `exam`, `session`, and `auth`.
- No bounded context calls another's `Repository` directly.

---

## 5. Key Data Flows

### 5.1 Admin: Exam Creation & Publishing

```
Admin Browser
     │
     │  POST /api/v1/exams  {name, config, schedule}
     ▼
[Auth Filter] → validate JWT → extract tenantId, role=INSTITUTION_ADMIN
     │
     ▼
ExamController → ExamService.createExam(tenantId, dto)
     │
     ├─► ExamRepository.save()       [PostgreSQL] → exam row with status=DRAFT
     │
     │  [Later: Admin adds questions, sets up candidates]
     │
     │  POST /api/v1/exams/{id}/publish
     ▼
ExamService.publish()
     ├─► Validates: questions > 0, schedule set, candidates uploaded
     ├─► ExamStateMachine.transition(DRAFT → PUBLISHED)
     ├─► ExamRepository.updateStatus(PUBLISHED)
     └─► JobQueue.enqueue(SEND_INVITATIONS, {examId})
              │
              ▼ (async worker)
         NotificationWorker
              ├─► Load all candidates for exam
              └─► EmailService.sendInvitation(candidate, tokenizedLink)
                       │
                       ▼ [SMTP / SendGrid]
                  Candidate Inbox ← [Unique link: /exam/login?token=<JWT>]
```

### 5.2 Candidate: Login & Exam Start

```
Candidate Browser
     │
     │  1. Clicks link: GET /exam/login?token=<invite_token>
     ▼
[Next.js page] → Validates invite token format client-side
     │
     │  2. Enters email → POST /api/v1/sessions/verify
     │     Body: { inviteToken, email }
     ▼
SessionController.verifyAndCreateSession()
     ├─► CandidateService.verifyIdentity(token, email)
     │        └─► Validate: token valid, email matches, not expired
     ├─► ExamService.getExam(examId) → check state = LIVE, within window
     ├─► SessionService.checkExistingSession(candidateId, examId)
     │        └─► Redis: EXISTS session:{candidateId}:{examId}
     │                If exists AND active → invalidate old session
     │
     │  3. POST /api/v1/sessions/start  (after instructions ack)
     ▼
SessionService.startSession()
     ├─► ExamSession.create() → PostgreSQL (status=IN_PROGRESS)
     ├─► Generate question order seed (if randomize=true)
     │        └─► Store seed → PostgreSQL (consistent on reconnect)
     ├─► Redis.SET session:{candidateId}:{examId} {
     │        sessionId, currentQuestionIndex: 0,
     │        umbrellaTimerRemainingMs: examDurationMs,
     │        startedAt: serverNow(), status: ACTIVE
     │   } EX examDurationSeconds
     ├─► ActivityLog.write(EXAM_STARTED, {ip, browser})
     └─► Return: { sessionToken, firstQuestion, umbrellaTimerRemainingMs }
              │
              ▼
     Browser → enters fullscreen → renders exam interface
```

### 5.3 Candidate: Answer Submission (Hot Path)

> **This is the most performance-critical path. Target: < 500ms p95.**

```
Candidate Browser
     │
     │  POST /api/v1/sessions/{sessionId}/answers
     │  Headers: Authorization: Bearer <sessionToken>
     │  Body: { questionId, selectedOptions: ["A","C"], clientTimestamp }
     ▼
[Rate Limiter] → max 60 req/min/candidate (Redis sliding window)
     │
[Auth + Tenant Filter] → validate session token
     │
     ▼
SessionController.submitAnswer()
     │
     ├─ Step 1: Validate (fast, in-memory from Redis)
     │    ├─► Redis.GET session:{candidateId}:{examId}
     │    ├─► Check: session exists, status=ACTIVE, exam not PAUSED
     │    ├─► Compute server-side remaining time
     │    │       serverNow() - startedAt vs. umbrellaTimerRemainingMs
     │    └─► If umbrella expired → trigger auto-submit instead
     │
     ├─ Step 2: Persist answer (durable before returning success)
     │    └─► PostgreSQL INSERT INTO candidate_answers
     │              (session_id, question_id, selected_options,
     │               submitted_at, time_taken_ms)
     │         ON CONFLICT DO NOTHING  ← idempotency guard
     │
     ├─ Step 3: Update session state (fast, async-friendly)
     │    ├─► Redis.HSET session:{...} currentQuestionIndex: N+1
     │    └─► Redis.HSET session:{...} lastActivityAt: serverNow()
     │
     ├─ Step 4: Log to activity log (async via queue)
     │    └─► JobQueue.enqueue(LOG_ANSWER_SUBMITTED, {sessionId, qId})
     │
     └─ Step 5: Return next question
          └─► QuestionService.getQuestion(examId, index+1, seed)
                    └─► Fetch from PostgreSQL → return question + options
                         (No future questions pre-fetched — one at a time)
     │
     ▼
HTTP 200 { nextQuestion, umbrellaTimerRemainingMs }

[If last question answered]
     └─► SessionService.autoSubmit() → triggers result computation job
```

**Key design decisions on hot path:**
- Redis check first (sub-millisecond) before touching PostgreSQL.
- Answer insert is synchronous (guarantees durability).
- Session state update in Redis is the only mutable fast-path write.
- Activity logging is enqueued asynchronously — never blocks the response.
- **Java 25 Structured Concurrency** used to fan out session + exam state reads in parallel:

```java
// SessionService.java — Java 25 StructuredTaskScope
try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
    Subtask<SessionState> sessionTask = scope.fork(() -> redisSessionStore.get(sessionId));
    Subtask<ExamState>    examTask    = scope.fork(() -> examStateCache.get(examId));

    scope.join().throwIfFailed();  // either failure cancels both + propagates

    validateAndPersistAnswer(sessionTask.get(), examTask.get(), dto);
}
// Virtual Thread per request — no reactive stack, no callback hell
```

### 5.4 Session Recovery Flow

```
                    Disconnection Detected
                           │
                           │  (WebSocket heartbeat miss > 60s OR
                           │   client sends disconnect event)
                           ▼
                   SessionService.handleDisconnect()
                    ├─► Redis.HSET session:{...} status: DISCONNECTED
                    ├─► Redis.HSET session:{...} disconnectedAt: serverNow()
                    ├─► PostgreSQL UPDATE exam_sessions SET status=DISCONNECTED
                    └─► ActivityLog.write(SESSION_DISCONNECTED)

                   [Grace Period begins — 15 min default]
                    └─► Redis.EXPIRE session:{...} graceWindowSeconds
                         (timer continues counting down on server)

                           │
              ┌────────────┴──────────────────┐
              │                               │
         [Within grace window]         [Grace window expired]
              │                               │
              ▼                               ▼
   Candidate re-opens exam link       Session state = LOCKED
              │                       Admin sees "Requires Recovery"
              ▼                               │
   GET /api/v1/sessions/check                 │
      { status: DISCONNECTED,          Admin clicks "Approve Recovery"
        remainingMs, resumeAt: Q#N }          │
              │                               ▼
   Candidate confirms "Resume"     POST /api/v1/sessions/{id}/recover
              │                    ├─► Validate: attempts < max, window open
              ▼                    ├─► recovery_requests.INSERT
   SessionService.selfReconnect()  ├─► recovery_attempts++ in exam_sessions
    ├─► Redis restore session       ├─► ActivityLog.write(RECOVERY_APPROVED)
    ├─► Resume from Q#N            └─► JobQueue.enqueue(SEND_RECOVERY_EMAIL)
    ├─► Server timer continues              │
    └─► ActivityLog.write(RESUMED)         ▼
              │                    NotificationWorker
              ▼                    └─► EmailService.sendRecoveryLink()
   Exam continues                          │
                                           ▼
                                  Candidate uses link → same flow
                                  as self-reconnect (timer computed live)
```

### 5.5 Result Computation (Post-Exam)

```
Exam closes (auto-submit or force-close)
     │
     ▼
ExamService.closeExam(examId)
     ├─► ExamStateMachine.transition(LIVE → COMPLETED)
     ├─► For all IN_PROGRESS sessions → SessionService.autoSubmitAll()
     │        ├─► Mark unanswered questions (Unanswered, 0 marks)
     │        └─► session.status = COMPLETED
     └─► JobQueue.enqueue(COMPUTE_RESULTS, {examId})

                 [Async — Result Worker]
                          │
                          ▼
           ResultService.computeResults(examId)
            ├─► Load all sessions + answers from PostgreSQL
            ├─► For each candidate session:
            │    ├─► Score MCQ_SINGLE/TRUE_FALSE: correct → +1, wrong → 0
            │    └─► Score MCQ_MULTI: +1 per correctly selected option
            ├─► Compute: total score, percentage, correct/wrong/unanswered
            ├─► candidate_results.INSERT for each candidate
            ├─► Compute exam_summary (avg, max, min, distribution)
            └─► exam_summary.INSERT

           [Result available — candidate polls GET /results/{sessionId}]
           [Admin can generate reports immediately after]
```

---

## 6. Database Design

### 6.1 Entity Relationship Overview

```
institutions ──< users (admins)
institutions ──< exams
exams ──< questions ──< question_options
exams ──< exam_candidates
exam_candidates ──< exam_sessions
exam_sessions ──< candidate_answers
exam_sessions ──< exam_activity_log
exam_sessions ──< recovery_requests
exam_sessions ──> candidate_results
exams ──> exam_summary
```

### 6.2 Key Table Definitions

```sql
-- ──────────────────────────────────────────────
-- TENANT
-- ──────────────────────────────────────────────
CREATE TABLE institutions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        TEXT NOT NULL,
    subdomain   TEXT NOT NULL UNIQUE,        -- e.g. 'stxaviers'
    contact_name  TEXT,
    contact_email TEXT,
    status      TEXT NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE | INACTIVE
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ──────────────────────────────────────────────
-- USERS (Admins only — Candidates are exam_candidates)
-- ──────────────────────────────────────────────
CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id  UUID NOT NULL REFERENCES institutions(id),
    email           TEXT NOT NULL,
    password_hash   TEXT NOT NULL,          -- bcrypt (cost 12)
    role            TEXT NOT NULL,          -- INSTITUTION_ADMIN | (MVP2: INVIGILATOR | SUPER_ADMIN)
    status          TEXT NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (institution_id, email)
);

CREATE INDEX idx_users_institution ON users(institution_id);

-- ──────────────────────────────────────────────
-- EXAMS
-- ──────────────────────────────────────────────
CREATE TABLE exams (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id          UUID NOT NULL REFERENCES institutions(id),
    name                    TEXT NOT NULL,
    exam_type               TEXT NOT NULL,          -- MOCK | FINAL
    instructions            TEXT,                   -- rich text HTML
    status                  TEXT NOT NULL DEFAULT 'DRAFT',
    -- Scheduling
    window_start_at         TIMESTAMPTZ,
    window_end_at           TIMESTAMPTZ,
    -- Timers
    umbrella_duration_secs  INT NOT NULL,
    default_question_secs   INT NOT NULL,
    -- Scoring
    marks_per_correct       NUMERIC(5,2) NOT NULL DEFAULT 1,
    -- Post-exam display
    show_score_to_candidate BOOLEAN NOT NULL DEFAULT TRUE,
    show_correct_answers    BOOLEAN NOT NULL DEFAULT FALSE,
    -- Randomization
    randomize_questions     BOOLEAN NOT NULL DEFAULT FALSE,
    randomize_options       BOOLEAN NOT NULL DEFAULT FALSE,
    -- Recovery
    allow_recovery          BOOLEAN NOT NULL DEFAULT TRUE,
    max_recovery_attempts   INT NOT NULL DEFAULT 3,
    grace_window_secs       INT NOT NULL DEFAULT 900,  -- 15 min
    disconnect_timeout_secs INT NOT NULL DEFAULT 60,
    -- Reminder
    send_reminder           BOOLEAN NOT NULL DEFAULT TRUE,
    created_by              UUID REFERENCES users(id),
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_exams_institution ON exams(institution_id);
CREATE INDEX idx_exams_status ON exams(institution_id, status);

-- ──────────────────────────────────────────────
-- QUESTIONS (exam-scoped in MVP1; institution-scoped in MVP2)
-- ──────────────────────────────────────────────
CREATE TABLE questions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id  UUID NOT NULL REFERENCES institutions(id),
    exam_id         UUID NOT NULL REFERENCES exams(id),  -- MVP2: nullable (shared bank)
    question_text   TEXT NOT NULL,
    question_type   TEXT NOT NULL,              -- MCQ_SINGLE | MCQ_MULTI | TRUE_FALSE
    display_order   INT,
    time_limit_secs INT,                        -- overrides exam default if set
    marks_override  NUMERIC(5,2),               -- overrides exam default if set
    -- MVP2 fields (present in schema from day 1, nullable)
    difficulty      TEXT,                       -- EASY | MEDIUM | HARD
    tags            TEXT[],                     -- PostgreSQL array
    explanation     TEXT,
    status          TEXT NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_questions_exam ON questions(exam_id);

CREATE TABLE question_options (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id     UUID NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    option_label    TEXT NOT NULL,              -- 'A', 'B', 'C', 'D'
    option_text     TEXT NOT NULL,
    is_correct      BOOLEAN NOT NULL DEFAULT FALSE,
    display_order   INT
);

-- ──────────────────────────────────────────────
-- CANDIDATES
-- ──────────────────────────────────────────────
CREATE TABLE exam_candidates (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id  UUID NOT NULL REFERENCES institutions(id),
    exam_id         UUID NOT NULL REFERENCES exams(id),
    first_name      TEXT NOT NULL,
    last_name       TEXT NOT NULL,
    email           TEXT NOT NULL,
    roll_number     TEXT,
    section         TEXT,
    status          TEXT NOT NULL DEFAULT 'REGISTERED',  -- REGISTERED | REMOVED
    invite_token    TEXT UNIQUE,                 -- JWT for exam access link
    invite_sent_at  TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (exam_id, email)
);

CREATE INDEX idx_candidates_exam ON exam_candidates(exam_id);
CREATE INDEX idx_candidates_token ON exam_candidates(invite_token);

-- ──────────────────────────────────────────────
-- EXAM SESSIONS
-- ──────────────────────────────────────────────
CREATE TABLE exam_sessions (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id          UUID NOT NULL REFERENCES institutions(id),
    exam_id                 UUID NOT NULL REFERENCES exams(id),
    candidate_id            UUID NOT NULL REFERENCES exam_candidates(id),
    status                  TEXT NOT NULL DEFAULT 'NOT_STARTED',
    -- Statuses: NOT_STARTED | IN_PROGRESS | DISCONNECTED | COMPLETED | DISQUALIFIED (MVP2)
    question_seed           BIGINT,             -- randomization seed (stored for reconnect)
    current_question_idx    INT NOT NULL DEFAULT 0,
    umbrella_remaining_ms   BIGINT,             -- updated on each answer submit / pause
    started_at              TIMESTAMPTZ,
    completed_at            TIMESTAMPTZ,
    disconnected_at         TIMESTAMPTZ,
    recovery_attempts_used  INT NOT NULL DEFAULT 0,
    submit_reason           TEXT,               -- CANDIDATE | TIMER_EXPIRED | FORCE_CLOSE | AUTO_SUBMIT
    ip_address              INET,
    user_agent              TEXT,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (exam_id, candidate_id)              -- one session per candidate per exam
);

CREATE INDEX idx_sessions_exam ON exam_sessions(exam_id, status);

-- ──────────────────────────────────────────────
-- ANSWERS (immutable — INSERT only)
-- ──────────────────────────────────────────────
CREATE TABLE candidate_answers (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id          UUID NOT NULL REFERENCES exam_sessions(id),
    question_id         UUID NOT NULL REFERENCES questions(id),
    selected_options    TEXT[],                 -- ['A','C'] or [] for unanswered
    is_unanswered       BOOLEAN NOT NULL DEFAULT FALSE,
    submitted_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    time_taken_ms       INT,
    UNIQUE (session_id, question_id)            -- idempotency: one answer per question per session
);

CREATE INDEX idx_answers_session ON candidate_answers(session_id);

-- ──────────────────────────────────────────────
-- ACTIVITY LOG (write-only, immutable audit trail)
-- ──────────────────────────────────────────────
CREATE TABLE exam_activity_log (
    id              BIGSERIAL PRIMARY KEY,
    institution_id  UUID NOT NULL,
    exam_id         UUID NOT NULL,
    session_id      UUID,
    actor_id        UUID,                       -- candidate_id or user_id
    actor_type      TEXT NOT NULL,              -- CANDIDATE | ADMIN
    event_type      TEXT NOT NULL,              -- EXAM_STARTED | ANSWER_SUBMITTED | etc.
    event_data      JSONB,                      -- flexible payload per event type
    occurred_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
    -- NO updated_at, NO soft-delete column
    -- App-level: INSERT only; no UPDATE/DELETE granted to app DB user
);

CREATE INDEX idx_activity_exam ON exam_activity_log(exam_id, occurred_at);
CREATE INDEX idx_activity_session ON exam_activity_log(session_id);

-- ──────────────────────────────────────────────
-- RECOVERY REQUESTS
-- ──────────────────────────────────────────────
CREATE TABLE recovery_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id      UUID NOT NULL REFERENCES exam_sessions(id),
    requested_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    approved_at     TIMESTAMPTZ,
    approved_by     UUID REFERENCES users(id),
    recovery_token  TEXT UNIQUE,
    token_used_at   TIMESTAMPTZ,
    attempt_number  INT NOT NULL
);

-- ──────────────────────────────────────────────
-- RESULTS
-- ──────────────────────────────────────────────
CREATE TABLE candidate_results (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id      UUID NOT NULL,
    exam_id             UUID NOT NULL,
    session_id          UUID NOT NULL REFERENCES exam_sessions(id),
    candidate_id        UUID NOT NULL,
    total_score         NUMERIC(8,2) NOT NULL,
    max_possible_score  NUMERIC(8,2) NOT NULL,
    percentage          NUMERIC(5,2) NOT NULL,
    correct_count       INT NOT NULL,
    incorrect_count     INT NOT NULL,
    unanswered_count    INT NOT NULL,
    time_taken_secs     INT,
    rank                INT,                    -- MVP2: computed async
    percentile          NUMERIC(5,2),           -- MVP2: computed async
    computed_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (session_id)
);

CREATE TABLE exam_summary (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    exam_id             UUID NOT NULL UNIQUE REFERENCES exams(id),
    total_registered    INT,
    total_started       INT,
    total_completed     INT,
    total_not_started   INT,
    avg_score           NUMERIC(8,2),
    highest_score       NUMERIC(8,2),
    lowest_score        NUMERIC(8,2),
    computed_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ──────────────────────────────────────────────
-- PASSWORD RESET TOKENS
-- ──────────────────────────────────────────────
CREATE TABLE password_reset_tokens (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id),
    token_hash  TEXT NOT NULL UNIQUE,           -- SHA-256 of the token sent by email
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

### 6.3 Database Design Decisions

| Decision | Rationale |
|---|---|
| `institution_id` on every entity | Enables row-level multi-tenancy; middleware adds it to every query. |
| `candidate_answers`: UNIQUE (session_id, question_id) | Idempotency — duplicate submissions (network retry) are silently ignored. |
| `exam_activity_log`: BIGSERIAL, no UPDATE | True immutability enforced at DB level. App DB user has INSERT + SELECT only on this table. |
| `questions.difficulty`, `tags`, `explanation` — nullable but present | MVP2 fields provisioned in the schema from day 1 to avoid ALTER TABLE migrations under load. |
| `exam_sessions.question_seed` | Stored at session start so the same randomized question order is reproduced on reconnect. |
| `candidate_results.rank`, `percentile` — nullable | Populated by async background job post-exam; NULL means "computing." |

---

## 7. Caching Strategy (Redis)

### 7.1 Key Namespaces and TTL

| Key Pattern | Type | TTL | Contents | Reason |
|---|---|---|---|---|
| `session:{candidateId}:{examId}` | Hash | umbrellaTimerSecs | currentQuestionIdx, umbrellaRemainingMs, startedAt, status, seed | Hot path — avoid DB read on every answer submit |
| `exam:state:{examId}` | String | 60s | LIVE / PAUSED / COMPLETED | Fast state check for all sessions on an exam |
| `exam:pause:{examId}` | String | — | pausedAt timestamp | Used to freeze timer computation |
| `rate:login:{ip}` | Counter | 60s | Request count | Login rate limiting (10 req/min/IP) |
| `rate:submit:{candidateId}` | Counter | 60s | Request count | Answer submission rate limiting (60/min) |
| `lock:session:{candidateId}:{examId}` | String | 30s | Current session ID | Distributed lock to enforce one-active-session |
| `refresh:{tokenId}` | String | 7d | userId, role, tenantId | Refresh token store (rotated on each use) |
| `rjwt:{tokenId}` | String | 15m | "revoked" | JWT revocation list for force-invalidated sessions |
| `job:queue:notifications` | Stream | — | Email job payloads | Async email dispatch |
| `job:queue:results` | Stream | — | Result compute jobs | Async result computation |

### 7.2 Timer Architecture (Server-Authoritative)

```
At Session Start:
  Redis HSET session:{candidateId}:{examId}
    startedAt       = serverNow (Unix epoch ms)
    umbrellaMs      = examDurationMs
    pausedAt        = null
    status          = ACTIVE

On Every Answer Submit:
  remainingMs = umbrellaMs - (serverNow - startedAt)
  [If exam is PAUSED: remainingMs = umbrellaMs - (pausedAt - startedAt)]
  → Returned to client as umbrellaTimerRemainingMs

On Exam Pause:
  Redis HSET session:{...} pausedAt = serverNow
  Redis SET exam:state:{examId} = "PAUSED"

On Exam Resume:
  elapsed = serverNow - pausedAt
  Redis HSET session:{...} startedAt += elapsed  [shift start forward]
  Redis DEL exam:pause:{examId}
  Redis SET exam:state:{examId} = "LIVE"

Client:
  Receives umbrellaTimerRemainingMs on each API response
  Uses it to render countdown — client drift corrected on each submission
```

---

## 8. Async Processing & Job Queue

### 8.1 Job Queue Design — Redis Streams

Redis Streams are used as a lightweight, durable job queue. In MVP2 or at >20K scale, this can be swapped for Kafka with zero changes to the job producer/consumer interfaces.

```
┌─────────────────────────────────────────────────────────────────────┐
│                   Job Queue (Redis Streams)                         │
│                                                                     │
│  Stream: chalknboard:jobs:notifications                             │
│  Stream: chalknboard:jobs:results                                   │
│  Stream: chalknboard:jobs:reports                                   │
│                                                                     │
│  Consumer Groups (one per stream):                                  │
│  · All API server instances are consumers in the same group         │
│  · Redis Streams guarantees at-least-once delivery                  │
│  · Idempotency keys (examId + jobType) prevent double execution     │
└─────────────────────────────────────────────────────────────────────┘
```

### 8.2 Job Types

| Job Type | Trigger | Worker | SLA |
|---|---|---|---|
| `SEND_INVITATION_BATCH` | Exam published | NotificationWorker | Best effort — emails out within 5 min |
| `SEND_REMINDER_BATCH` | Scheduled 24h before exam | NotificationWorker (cron) | Fires at exactly 24h prior |
| `SEND_RECOVERY_EMAIL` | Admin approves recovery | NotificationWorker | Best effort — within 2 min |
| `SEND_PASSWORD_RESET` | Admin requests reset | NotificationWorker | Within 1 min |
| `LOG_ACTIVITY_EVENT` | Any proctoring event | ActivityLogWorker | Best effort — write within 5s |
| `COMPUTE_RESULTS` | Exam closes | ResultWorker | < 60 seconds (PRD SLA) |
| `GENERATE_REPORT_CSV` | Admin requests report | ReportWorker | < 5 min for 1,000 candidates |
| `GENERATE_REPORT_PDF` | Admin requests report | ReportWorker | < 5 min |
| `UPLOAD_REPORT_TO_S3` | Report generated | StorageWorker | Store + generate signed URL |

### 8.3 Scheduled Jobs (Cron within Spring Scheduler)

| Job | Schedule | Description |
|---|---|---|
| `ExamStateTransitionJob` | Every 30s | Check exams in PUBLISHED state → transition to SCHEDULED or LIVE based on window time |
| `ExamAutoCompleteJob` | Every 30s | Check LIVE exams past window_end_at → transition to COMPLETED, trigger result computation |
| `ReminderEmailJob` | Every 5 min | Find candidates with exam starting in 24h (±5 min) → enqueue SEND_REMINDER_BATCH |
| `ExpiredSessionJob` | Every 60s | Find DISCONNECTED sessions past grace window → mark as LOCKED |
| `ExpiredTokenCleanupJob` | Daily at 2 AM | Purge expired password reset tokens, expired refresh tokens |

---

## 9. Authentication & Security Architecture

### 9.1 Token Architecture

```
┌───────────────────────────────────────────────────────────────────┐
│                        JWT Structure                              │
│                                                                   │
│  Access Token (RS256, 15-min expiry):                            │
│  {                                                                │
│    "sub": "userId",                                               │
│    "role": "INSTITUTION_ADMIN",          ← extensible enum       │
│    "tid": "institutionId",               ← tenant claim          │
│    "jti": "unique-token-id",             ← for revocation        │
│    "exp": <timestamp>,                                            │
│    "iss": "chalknboard"                                           │
│  }                                                                │
│                                                                   │
│  Refresh Token (opaque UUID, 7-day expiry):                      │
│  → Stored in Redis: refresh:{tokenId} → userId + role + tid      │
│  → HTTP-only, Secure, SameSite=Strict cookie                     │
│  → Rotated on every use (refresh token rotation)                 │
│                                                                   │
│  Exam Session Token (for candidates, 15-min expiry):             │
│  {                                                                │
│    "sub": "candidateId",                                          │
│    "eid": "examId",                                               │
│    "sid": "sessionId",                                            │
│    "role": "CANDIDATE",                                           │
│    "tid": "institutionId",                                        │
│    "exp": <timestamp>                                             │
│  }                                                                │
└───────────────────────────────────────────────────────────────────┘
```

### 9.2 Request Processing Pipeline

```
Incoming Request
     │
     ▼
[TenantResolutionFilter]
  → Extract subdomain from Host header (stxaviers.chalknboard.com → stxaviers)
  → Load institution from PostgreSQL (cached in Redis 5 min)
  → Set TenantContext.currentTenantId (ThreadLocal)
  → 404 if subdomain unknown
     │
     ▼
[JwtAuthenticationFilter]
  → Extract Bearer token from Authorization header
  → Verify RS256 signature
  → Check Redis rjwt:{jti} for revocation
  → Parse role, userId/candidateId, tenantId from claims
  → Validate claims.tid == TenantContext.currentTenantId
  → Set SecurityContext
     │
     ▼
[RateLimitFilter]
  → Apply sliding window limits per endpoint category
  → Login: 10/min/IP · Submit: 60/min/candidateId
     │
     ▼
[Controller → @RequiresRole(INSTITUTION_ADMIN)]
  → Method-level role enforcement
  → Tenant-scoped repository calls only
```

### 9.3 Security Controls Summary

| Control | Implementation |
|---|---|
| Password hashing | BCrypt cost factor 12 |
| Tokens in transit | HTTP-only + Secure + SameSite=Strict cookies for refresh; Bearer in Authorization header for access |
| SQL injection | Spring Data JPA / parameterized queries only; no native SQL string interpolation |
| XSS | DOMPurify on frontend for rich text rendering; CSP headers via Spring Security |
| CSRF | SameSite=Strict cookie + custom request header verification |
| Rate limiting | Redis sliding window counter per IP + per candidateId |
| Sensitive data in URL | No tokens in query params; all via headers or body |
| DB user privileges | App DB user: no DROP, no DELETE on `exam_activity_log` or `candidate_answers` |
| Transport | TLS 1.2+ enforced; HSTS header set |

---

## 10. Multi-Tenancy Enforcement

### 10.1 Tenant Isolation Strategy — Shared Schema, Row-Level Scoping

```
Every table that contains institution data has an institution_id column.

Middleware enforces:
  TenantContext.requireCurrentTenantId()  ← throws if not set

Repository base class enforces:
  @Query("... WHERE institution_id = :#{tenantContext.currentTenantId} ...")

No ad-hoc queries bypass tenant scoping.
```

**Why shared schema (not schema-per-tenant)?**
- MVP1 targets are 5,000 concurrent candidates across a small number of institutions.
- Schema-per-tenant adds operational complexity (migrations × N schemas) that is unjustified at this scale.
- Shared schema with row-level isolation + middleware enforcement is the industry standard for this scale.
- Tenant data can still be exported/purged independently (GDPR) via `DELETE WHERE institution_id = X`.

### 10.2 Subdomain Routing

```
Nginx config:
  server_name *.chalknboard.com;
  → All subdomains hit the same Next.js frontend + same API
  → Frontend reads window.location.hostname → passes X-Tenant-ID header to API
  → API TenantFilter reads Host header directly for server-to-server trust

Future: Custom domains (pro tier) → DNS CNAME pointing to platform,
  institution stored with custom_domain field → lookup by Host header
```

---

## 11. Frontend Architecture

### 11.1 Next.js — No Express / No Sail.js

Next.js ships its own Node.js server. **No Express or Sail.js is needed or used.**

The only `app/api/` route in this architecture is a single BFF auth proxy — its sole purpose is to call the Spring Boot `/auth/refresh` endpoint from the server side, so the refresh token never touches browser JavaScript. All business logic lives in Spring Boot.

```
Browser
  │
  ├─► Next.js pages (rendering)
  │     └─► fetches data from Spring Boot API directly (server components use fetch())
  │
  └─► /api/auth/refresh   ← ONLY Next.js API route
        └─► proxies to Spring Boot → reads/sets HTTP-only cookie
              (token never exposed to window.*)

Everything else (exams, questions, candidates, sessions, results)
  → calls Spring Boot /api/v1/* directly from the browser or from Next.js Server Components
```

### 11.2 Next.js Route Structure

```
app/
├── (admin)/                          ← Admin route group (SSR)
│   ├── layout.tsx                    ← Auth guard, tenant detection
│   ├── login/page.tsx
│   ├── dashboard/page.tsx            ← Exam list
│   ├── exams/
│   │   ├── new/page.tsx              ← Create exam (multi-step form)
│   │   ├── [examId]/
│   │   │   ├── page.tsx              ← Exam detail / controls
│   │   │   ├── questions/page.tsx    ← Question manager
│   │   │   ├── candidates/page.tsx   ← CSV upload + candidate list
│   │   │   ├── recovery/page.tsx     ← Session recovery approvals
│   │   │   └── reports/
│   │   │       ├── summary/page.tsx
│   │   │       ├── ranklist/page.tsx
│   │   │       └── questions/page.tsx
│   └── settings/page.tsx
│
├── (exam)/                           ← Candidate route group (CSR-heavy)
│   ├── layout.tsx                    ← Mobile block, no-SSR wrapper
│   ├── login/page.tsx                ← Token validation + email confirm
│   ├── instructions/page.tsx         ← Browser check + instructions
│   ├── active/page.tsx               ← Live exam (fullscreen, no server renders)
│   └── results/page.tsx              ← Post-exam score screen
│
└── api/
    └── auth/refresh/route.ts         ← ONLY API route: BFF token refresh proxy
```

### 11.2 State Management

| State Type | Approach |
|---|---|
| Server data (exams, questions, reports) | React Query (TanStack Query) — caching, background refetch |
| Auth state | React Context + HTTP-only cookie (no token in localStorage) |
| Active exam state | Local component state + `useExamTimer` hook (syncs with server on each submission) |
| Form state | React Hook Form + Zod validation |

### 11.3 Exam Interface Key Implementation Notes

```typescript
// useExamTimer.ts — display-only timer, server corrects on each submit
function useExamTimer(initialRemainingMs: number) {
  const [remaining, setRemaining] = useState(initialRemainingMs);
  // Tick locally for smooth display
  useEffect(() => {
    const interval = setInterval(() => {
      setRemaining(r => Math.max(0, r - 1000));
    }, 1000);
    return () => clearInterval(interval);
  }, []);
  // On each server response, correct with server value
  const syncWithServer = (serverRemainingMs: number) => {
    setRemaining(serverRemainingMs);
  };
  return { remaining, syncWithServer };
}

// Fullscreen enforcement
function enforceFullscreen() {
  document.addEventListener('fullscreenchange', () => {
    if (!document.fullscreenElement) {
      showBlockingOverlay(); // hides exam content
      logProctoringEvent('FULLSCREEN_EXITED');
    }
  });
}

// Tab visibility detection
document.addEventListener('visibilitychange', () => {
  if (document.hidden) logProctoringEvent('TAB_SWITCH_DETECTED');
});
```

---

## 12. API Design Principles

### 12.1 URL Structure

```
Base:    https://{subdomain}.chalknboard.com/api/v1/

Auth:
  POST   /api/v1/auth/login
  POST   /api/v1/auth/refresh
  POST   /api/v1/auth/logout
  POST   /api/v1/auth/request-password-reset
  POST   /api/v1/auth/reset-password

Exams (Admin):
  GET    /api/v1/exams                      (list, tenant-scoped)
  POST   /api/v1/exams                      (create)
  GET    /api/v1/exams/{id}
  PUT    /api/v1/exams/{id}
  POST   /api/v1/exams/{id}/publish
  POST   /api/v1/exams/{id}/pause
  POST   /api/v1/exams/{id}/resume
  POST   /api/v1/exams/{id}/force-close

Questions (Admin):
  GET    /api/v1/exams/{examId}/questions
  POST   /api/v1/exams/{examId}/questions
  POST   /api/v1/exams/{examId}/questions/import   (CSV upload)
  PUT    /api/v1/exams/{examId}/questions/{id}
  DELETE /api/v1/exams/{examId}/questions/{id}

Candidates (Admin):
  GET    /api/v1/exams/{examId}/candidates
  POST   /api/v1/exams/{examId}/candidates/upload   (CSV)
  POST   /api/v1/exams/{examId}/candidates          (single add)
  DELETE /api/v1/exams/{examId}/candidates/{id}

Sessions (Candidate-facing):
  POST   /api/v1/sessions/verify             (token + email verify)
  POST   /api/v1/sessions/start              (start exam)
  GET    /api/v1/sessions/{id}/status        (reconnect check)
  POST   /api/v1/sessions/{id}/answers       (submit answer — HOT PATH)
  POST   /api/v1/sessions/{id}/reconnect     (self-reconnect in grace window)

Recovery (Admin):
  GET    /api/v1/exams/{examId}/recovery-requests
  POST   /api/v1/sessions/{id}/approve-recovery

Proctoring (Candidate-facing):
  POST   /api/v1/sessions/{id}/events        (log proctoring event)

Results:
  GET    /api/v1/sessions/{sessionId}/result    (candidate)
  GET    /api/v1/exams/{examId}/reports/summary (admin)
  GET    /api/v1/exams/{examId}/reports/ranklist
  GET    /api/v1/exams/{examId}/reports/questions
  GET    /api/v1/exams/{examId}/reports/export?type=csv|pdf&report=summary|ranklist|questions
```

### 12.2 Error Response Standard

```json
{
  "error": {
    "code": "EXAM_NOT_LIVE",
    "message": "The exam is not currently active.",
    "timestamp": "2026-10-11T09:30:00Z",
    "traceId": "abc123xyz"
  }
}
```

---

## 13. Deployment Architecture

### 13.1 MVP1 Infrastructure (5,000 concurrent)

```
Internet
   │
   ▼
┌──────────────────────────────────────────────────────────────────────┐
│                    CDN (Cloudflare / CloudFront)                     │
│   → Static assets: Next.js chunks, images, fonts                    │
│   → Edge caching for public pages                                   │
│   → DDoS protection at edge                                         │
└──────────────────────────────────────────────┬───────────────────────┘
                                               │
                                               ▼
┌──────────────────────────────────────────────────────────────────────┐
│                   Load Balancer (NGINX / AWS ALB)                   │
│   → SSL termination (TLS 1.2+)                                      │
│   → Sticky sessions: NONE (stateless API — no affinity needed)      │
│   → Health checks: GET /api/v1/health                               │
└──────────────────────────────────────────────┬───────────────────────┘
                                               │
                    ┌──────────────────────────┼──────────────────────────┐
                    ▼                          ▼                          ▼
          ┌─────────────────┐       ┌─────────────────┐       ┌─────────────────┐
          │  API Instance 1 │       │  API Instance 2 │       │  API Instance 3 │
          │  Spring Boot    │       │  Spring Boot    │       │  Spring Boot    │
          │  Java 25        │       │  Java 25        │       │  Java 25        │
          │  (4 vCPU, 8GB)  │       │  (4 vCPU, 8GB)  │       │  (4 vCPU, 8GB)  │
          └────────┬────────┘       └────────┬────────┘       └────────┬────────┘
                   │                         │                         │
                   └─────────────────────────┼─────────────────────────┘
                                             │
                       ┌─────────────────────┼─────────────────────┐
                       │                     │                     │
                       ▼                     ▼                     ▼
            ┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐
            │  PostgreSQL 16   │  │  Redis 7 Cluster │  │  Object Storage  │
            │                  │  │                  │  │  (S3)            │
            │  Primary (write) │  │  · Session cache │  │  · PDF reports   │
            │  Replica (read)  │  │  · Rate limiter  │  │  · CSV exports   │
            │  (8 vCPU, 32 GB) │  │  · Job queue     │  │  · CSV templates │
            │  100 GB SSD      │  │  · Token store   │  └──────────────────┘
            └──────────────────┘  └──────────────────┘

            ┌──────────────────────────────────────────┐
            │  Next.js Frontend                        │
            │  (Deployed on Vercel / as Docker on K8s) │
            │  Static: served via CDN                  │
            │  SSR: 2× Node.js instances               │
            └──────────────────────────────────────────┘
```

### 13.2 Horizontal Scaling Path (MVP1 → MVP2)

| Component | MVP1 (5K concurrent) | MVP2 (20K concurrent) |
|---|---|---|
| API instances | 3× (4 vCPU each) | 10-12× (same size) |
| PostgreSQL | Single primary + 1 replica | Primary + 2 read replicas + PgBouncer connection pool |
| Redis | Single node (10 GB) | 3-node cluster (6 primary shards) |
| Next.js | 2× SSR instances | 4× SSR + CDN edge caching expanded |
| Job workers | Co-located in API instances | Separate worker pods (extract job consumers) |
| Load balancer | NGINX | AWS ALB (or equivalent managed LB) |

**No code changes required** to scale horizontally — all session state is external, all API instances are identical.

### 13.3 Environments

| Environment | Purpose | Scale |
|---|---|---|
| `dev` | Local development (Docker Compose) | Single instance everything |
| `staging` | Pre-production testing, UAT | 1 API + 1 PG + 1 Redis |
| `production` | Live platform | As per §13.2 MVP1 spec |

**Docker Compose (dev):**
```yaml
services:
  api:        java21 spring boot
  frontend:   next.js (next dev)
  postgres:   postgres:16
  redis:      redis:7
  mailhog:    mailhog (local email capture)
  minio:      minio (local S3)
```

---

## 14. Observability Plan

### 14.1 Structured Logging (MVP1)

All API logs emit structured JSON to stdout (collected by platform log aggregator — CloudWatch / ELK):

```json
{
  "timestamp": "2026-10-11T09:30:00.123Z",
  "level": "INFO",
  "service": "online-assessment-platform",
  "traceId": "abc123xyz",
  "tenantId": "inst-uuid",
  "userId": "user-uuid",
  "method": "POST",
  "path": "/api/v1/sessions/sess-uuid/answers",
  "statusCode": 200,
  "durationMs": 87,
  "message": "Answer submitted"
}
```

### 14.2 Key Metrics (Micrometer → Prometheus → Grafana)

| Metric | Alert Threshold |
|---|---|
| `http.server.requests` p95 latency | > 500ms for /answers → PagerDuty |
| `active.exam.sessions` | Dashboard gauge — no alert |
| `job.queue.lag` (Redis Streams pending) | > 1,000 pending → alert |
| `db.connection.pool.usage` | > 80% → alert |
| `redis.memory.usage` | > 70% → alert |
| `answer.submission.errors` (5xx rate) | > 0.1% → alert |

### 14.3 Health Endpoints

```
GET /api/v1/health          → 200 OK (liveness probe)
GET /api/v1/health/ready    → 200 / 503 (readiness: checks DB + Redis)
```

---

## 15. Extensibility Roadmap (MVP2 Hooks)

Every MVP2 feature is accommodated by a deliberate hook in the MVP1 architecture. **No rearchitecting required.**

| MVP2 Feature | MVP1 Hook Already Provisioned |
|---|---|
| **Super Admin role** | `role` enum in JWT; `SUPER_ADMIN` is a new enum constant; middleware permission check adds the role |
| **Invigilator role** | Same as above — `INVIGILATOR` enum constant + exam-scoped permission rules |
| **Full RBAC (4 roles)** | Auth middleware designed as role-map → permission set; no boolean admin/candidate flag anywhere |
| **Failed login lockout** | Rate limiting infrastructure (Redis) already in place; lockout is a counter + TTL-based lock |
| **Exam extend duration** | `umbrella_remaining_ms` in Redis is mutable; extend = increment + update DB |
| **Exam cloning** | `ExamService.clone(examId)` = read exam + questions → write new rows; no new infra |
| **Shared question bank** | `questions.exam_id` is nullable from day 1; shared bank = set exam_id = NULL; filter by institution_id |
| **Difficulty + tags on questions** | Columns present in schema (nullable); feature = populate them + add filter to query |
| **Live monitoring dashboard** | Admin polling endpoint for session statuses works today; MVP2 upgrades push via WebSocket using Spring WebSocket (Stomp); no DB model changes |
| **WebSocket / real-time push** | Stateless API servers + Redis Pub/Sub = natural WebSocket fan-out; Spring WebSocket added as a new module |
| **Rank + percentile** | `candidate_results.rank` and `.percentile` columns exist (nullable); async job populates them |
| **Proctoring Risk Score** | Raw data is in `exam_activity_log` today; risk score = aggregate query + enum; no new storage |
| **Admin disqualify** | `exam_sessions.status` already has `DISQUALIFIED` in the domain model; UI action calls `PUT /sessions/{id}/disqualify` |
| **PDF certificates** | PDF generation pipeline (iText/JasperReports) already used for reports; certificate is a new template |
| **OTP email hook** | Email service + candidate auth flow has a stub `verifyOtp(token, otp)` method that returns `true` in MVP1; wired to real OTP in MVP2 |
| **Scale to 20K** | Code is stateless + horizontally scalable; MVP2 = add instances + provision larger Redis cluster |
| **WCAG compliance** | Frontend component library uses semantic HTML from day 1; WCAG audit = remediation sprint, not a rewrite |
| **Microservice extraction** | Each domain package has a clean interface boundary; extraction = move package → new Spring Boot app + introduce API contract |

---

## Architecture Decision Summary

| # | Decision | Alternative Considered | Reason for Choice |
|---|---|---|---|
| AD-1 | **Modular Monolith** over Microservices | Microservices | 10-day build, 1 team. Microservices overhead (service mesh, distributed tracing, deployment complexity) is waste at MVP scale. Domain boundaries defined for future extraction. |
| AD-2 | **PostgreSQL** as primary store | MySQL, MongoDB | ACID transactions for answer durability. JSON columns for flexible event payloads. Strong support for row-level tenant scoping. |
| AD-3 | **Redis** for session + timer state | In-process memory, Hazelcast | Stateless API servers require external session store. Redis is the industry standard. Sub-millisecond reads for hot path. |
| AD-4 | **Redis Streams** as job queue | RabbitMQ, Kafka, SQS | No new infrastructure for MVP1. Kafka in MVP2 if throughput demands it (interface abstraction makes swap easy). |
| AD-5 | **RS256 JWT** (asymmetric) | HS256 (shared secret) | Private key signs, public key verifies. Future microservices can verify tokens without sharing a secret. |
| AD-6 | **Shared schema, row-level tenancy** | Schema-per-tenant | Operational simplicity for 5–50 institutions. Schema-per-tenant is appropriate at 500+ institutions with different compliance needs. |
| AD-7 | **Server-authoritative timer** | Client-side countdown | Prevents manipulation. Timer state in Redis, client only renders the display value, corrected on each API response. |
| AD-8 | **Synchronous answer persist** | Async / fire-and-forget | PRD explicit requirement: zero data loss. HTTP 200 is only returned after PostgreSQL commit. |
| AD-9 | **Next.js App Router** | CRA, Vite SPA | SSR for admin portal (SEO irrelevant but fast initial load for large tables). CSR for exam interface (fullscreen, dynamic, no server round-trip during exam). |
| AD-10 | **Java 25 (LTS) + Spring Boot 4.x** | Java 21 + SB 3.x, Kotlin, Go | Java 25 is the current LTS (Sep 2025). Spring Boot 4.x (Spring Framework 7.x, Jakarta EE 11) is the current major — natively aligned with Java 25, Virtual Threads wired into the container, Structured Concurrency (GA in Java 25) for clean parallel fan-out on the hot path. No reactive stack needed. |
| AD-11 | **Clean / Hexagonal layering** (`domain` · `application` · `infra`) with rich aggregates | Flat Controller/Service/Repository (anemic) | Business logic (state machine, scoring, timer) lives inside aggregates and is unit-testable with zero Spring context. `@Configuration`/`@Bean` wiring sits in `infra/` (composition root), keeping the domain framework-free. Each bounded context stays a clean future-microservice cut line. |
| AD-12 | **No in-process domain events in MVP1** — explicit use-case port calls | Spring `ApplicationEventPublisher` / `@EventListener` | In a modular monolith, explicit calls (e.g. `exam` → `AutoSubmitAllUseCase`) keep the cross-context call graph traceable in one place. The async concern is already covered by the Redis Streams job queue. Domain events are added in MVP2 only if contexts are split into separate deployables. |
| AD-13 | **Anti-Corruption-Layer (ACL) ports between contexts** | Direct service/repository calls across contexts | Each context declares its own outbound ports (`ExamStatePort`, `CandidatePort`, `QuestionPort`, `SessionAnswerPort`); ACL adapters in `infra/` bridge them. If a context is extracted into its own service later, only the ACL adapter changes — domain and application layers are untouched. |

---

*End of HLD — ChalkNBoard Online Assessment Platform*  
*Authored by: Lead Architect*  
*Next Handoff: Technical Architecture Document (TAD) with detailed API contracts, DB migration scripts, and deployment runbooks*  
*Reference: PRD_MVP1.md, PRD_MVP2.md, PRD_ChalkNBoard.md*
