# ChalkNBoard — Low-Level Design (LLD)
**For:** MVP1 (Wave 1 Release)  
**Version:** 3.0 — Clean Architecture · DDD · Rich Domain Models · No Domain Events  
**Author:** Lead Engineer  
**Date:** 11 October 2026  
**Derived from:** HLD_Architecture_MVP1.md · PRD_MVP1.md  
**Tech Stack:** Java 25 · Spring Boot 4.x · Next.js 15+ · PostgreSQL 16 · Redis 7  

---

## Table of Contents

1. [Architecture Layers — Rules & Responsibilities](#1-architecture-layers--rules--responsibilities)
2. [Project Package Layout](#2-project-package-layout)
3. [Shared Kernel](#3-shared-kernel)
4. [Security & Filter Chain](#4-security--filter-chain)
5. [Bounded Context: `auth`](#5-bounded-context-auth)
6. [Bounded Context: `tenant`](#6-bounded-context-tenant)
7. [Bounded Context: `exam`](#7-bounded-context-exam)
8. [Bounded Context: `question`](#8-bounded-context-question)
9. [Bounded Context: `candidate`](#9-bounded-context-candidate)
10. [Bounded Context: `session`](#10-bounded-context-session)
11. [Bounded Context: `proctoring`](#11-bounded-context-proctoring)
12. [Bounded Context: `result`](#12-bounded-context-result)
13. [Bounded Context: `notification`](#13-bounded-context-notification)
14. [Async Job Queue Design](#14-async-job-queue-design)
15. [Frontend — Component & State Architecture](#15-frontend--component--state-architecture)
16. [API Contract Catalogue](#16-api-contract-catalogue)
17. [Error Code Catalogue](#17-error-code-catalogue)
18. [Decision Points — PRD & Architecture Mapping](#18-decision-points--prd--architecture-mapping)

---

## 1. Architecture Layers — Rules & Responsibilities

### 1.1 The Three Layers

```
┌────────────────────────────────────────────────────────────────────┐
│  INFRASTRUCTURE LAYER                                              │
│  ─ REST Controllers (Spring MVC)                                   │
│  ─ JPA Adapters (implements outbound repository ports)             │
│  ─ Redis Adapters (implements outbound store ports)                │
│  ─ Email / S3 / Job Queue Adapters                                 │
│  ─ Scheduled Job Adapters (@Scheduled)                             │
│  ─ Spring Security Config, Redis Config, JPA Config, CORS Config   │
│  ─ @Configuration / @Bean wiring (composition root)               │
│                                                                    │
│  ┌──────────────────────────────────────────────────────────────┐  │
│  │  APPLICATION LAYER                                           │  │
│  │  ─ Use Case interfaces (inbound ports, defined here)         │  │
│  │  ─ Command / Response DTOs (input/output of use cases)       │  │
│  │  ─ Application Services (implement use cases;                │  │
│  │    orchestrate domain aggregates; call outbound ports)       │  │
│  │  ─ @Service, @Transactional allowed here                     │  │
│  │                                                              │  │
│  │  ┌────────────────────────────────────────────────────────┐  │  │
│  │  │  DOMAIN LAYER                                          │  │  │
│  │  │  ─ Aggregate Roots (rich behavior, no Spring imports)  │  │  │
│  │  │  ─ Entities (within aggregates)                        │  │  │
│  │  │  ─ Value Objects (immutable, validate on construction)  │  │  │
│  │  │  ─ Enums / Domain constants                            │  │  │
│  │  │  ─ Domain Services (stateless, multi-aggregate logic)  │  │  │
│  │  │  ─ Outbound Port interfaces (e.g. Repository, Store)   │  │  │
│  │  └────────────────────────────────────────────────────────┘  │  │
│  └──────────────────────────────────────────────────────────────┘  │
└────────────────────────────────────────────────────────────────────┘
```

### 1.2 Dependency Rule (Strict)

```
Infrastructure  →  Application  →  Domain
     ↑ can depend on               ↑ depends on NOTHING
```

- **Domain** imports: zero Spring, zero JPA, zero Redis. Plain Java only.  
  Allowed exceptions: `@Entity`, `@Table`, `@Embedded` (JPA spec annotations — not Spring).  
  `@Transient` for non-persistent fields on aggregates.
- **Application** imports: may use `@Service`, `@Transactional`. No `@Controller`, no `@Bean`.
- **Infrastructure** imports: everything. This is where Spring does its work.

### 1.3 Config Lives in Infrastructure — Why

```
Config classes declare beans.
Beans wire port interfaces (Domain) to adapter implementations (Infrastructure).
That wiring IS an infrastructure concern — the Domain does not know which
adapter implements its port, and should not.

ExamRepository (domain port interface)
    ↑ implemented by
ExamJpaAdapter (infrastructure adapter)
    ↑ declared as @Bean in
ExamConfig (infrastructure @Configuration)

The Domain defines the contract.
The Infrastructure fulfils it.
The Config class is the assembly step — it belongs at the outermost layer.
```

### 1.4 No Domain Events in MVP1 — Why

Domain events are valuable when multiple **independent** bounded contexts react to the same trigger and you want the source to be unaware of all listeners. In a microservice world, this is essential.

In MVP1 — a modular monolith, 10-day build — they add an implicit call graph that is difficult to trace and debug:

```java
// With events — implicit, hard to follow:
exam.complete();  // raises ExamCompletedEvent somewhere...
// → @EventListener in SessionApplicationService  (which file handles this?)
// → @EventListener in ResultApplicationService   (and this?)
// → jobQueue.enqueue(...)                        (and this comes from where?)

// Without events — explicit and obvious:
public void forceClose(UUID examId, UUID adminId) {
    exam.complete();
    examRepository.save(exam);
    sessionUseCase.autoSubmitAll(examId);          // explicit: I call sessions
    jobQueue.enqueue(COMPUTE_RESULTS, ...);        // explicit: I kick off results
    jobQueue.enqueue(SEND_FORCE_CLOSE_EMAIL, ...); // explicit: I send email
}
```

The async concern is already handled by the job queue (Redis Streams). Cross-domain synchronous coordination uses **explicit application-service-to-use-case calls through ports**. No `@EventListener`, no implicit dispatch.

**Add domain events in MVP2** if bounded contexts are extracted into separate services.

### 1.5 Cross-Domain Call Rule

Application services **may call other bounded contexts' use case ports** through declared port interfaces. They must **never** access another bounded context's repository or aggregate directly.

```
SessionApplicationService
    calls → CandidatePort       (outbound port in session/domain)
    backed by → CandidateAclAdapter  (infra: calls CandidateApplicationService)
    NOT by → CandidateRepository (that belongs to candidate bounded context only)
```

---

## 2. Project Package Layout

### 2.1 Three Sub-Packages Per Bounded Context

Each bounded context has exactly three sub-packages. Maximum depth: `{context}/{layer}/{Class.java}`.

```
com.chalknboard.{context}/
├── domain/          ← pure Java; no Spring
├── application/     ← use cases, commands, responses, app services
└── infra/           ← REST, JPA, Redis adapters, @Configuration
```

### 2.2 Full Package Tree

```
com.chalknboard/
│
├── ChalknBoardApplication.java
│
├── shared/
│   ├── domain/
│   │   ├── TenantContext.java          ← ScopedValue tenant ID holder
│   │   ├── AppClock.java               ← Injectable clock (testable)
│   │   ├── JobQueue.java               ← Outbound port (async job enqueue)
│   │   ├── BusinessRuleException.java
│   │   └── ResourceNotFoundException.java
│   ├── application/
│   │   └── ApiError.java               ← Error response record
│   └── infra/
│       ├── RedisJobQueue.java           ← Implements JobQueue (Redis Streams)
│       ├── TenantFilter.java            ← Servlet filter
│       ├── JwtAuthenticationFilter.java ← Servlet filter
│       ├── RateLimitFilter.java         ← Servlet filter
│       ├── GlobalExceptionHandler.java  ← @RestControllerAdvice
│       ├── RequiresRole.java            ← @interface annotation
│       ├── RoleGuard.java               ← AOP aspect
│       └── config/
│           ├── SecurityConfig.java      ← Spring Security, CORS, CSP
│           ├── RedisConfig.java         ← RedisTemplate, Lettuce pool
│           ├── JpaConfig.java           ← DataSource, PlatformTransactionManager
│           ├── SchedulingConfig.java    ← @EnableScheduling
│           └── WebMvcConfig.java        ← Jackson, content negotiation
│
├── auth/
│   ├── domain/
│   │   ├── User.java                   ← Aggregate root (RICH)
│   │   ├── PasswordResetToken.java     ← Value object
│   │   ├── Email.java                  ← Value object
│   │   ├── HashedPassword.java         ← Value object
│   │   ├── UserRole.java               ← Enum
│   │   ├── UserStatus.java             ← Enum
│   │   ├── UserRepository.java         ← Outbound port
│   │   ├── PasswordResetRepository.java← Outbound port
│   │   ├── JwtPort.java                ← Outbound port
│   │   └── TokenStore.java             ← Outbound port (refresh token Redis)
│   ├── application/
│   │   ├── LoginUseCase.java           ← Inbound port
│   │   ├── RefreshTokenUseCase.java    ← Inbound port
│   │   ├── LogoutUseCase.java          ← Inbound port
│   │   ├── RequestPasswordResetUseCase.java
│   │   ├── ConfirmPasswordResetUseCase.java
│   │   ├── LoginCommand.java
│   │   ├── PasswordResetCommand.java
│   │   ├── PasswordResetConfirmCommand.java
│   │   ├── TokenPair.java              ← Response value object
│   │   ├── AuthPrincipal.java          ← SecurityContext payload
│   │   └── AuthApplicationService.java ← Implements all auth use cases
│   └── infra/
│       ├── AuthController.java         ← REST adapter
│       ├── UserJpaAdapter.java         ← Implements UserRepository
│       ├── PasswordResetJpaAdapter.java← Implements PasswordResetRepository
│       ├── RedisTokenStore.java        ← Implements TokenStore
│       ├── JJwtAdapter.java            ← Implements JwtPort (jjwt library)
│       └── AuthConfig.java             ← @Configuration: beans for auth domain
│
├── tenant/
│   ├── domain/
│   │   ├── Institution.java            ← Aggregate root
│   │   ├── Subdomain.java              ← Value object
│   │   ├── InstitutionStatus.java      ← Enum
│   │   └── InstitutionRepository.java  ← Outbound port
│   ├── application/
│   │   ├── CreateInstitutionUseCase.java
│   │   ├── CreateInstitutionCommand.java
│   │   └── TenantApplicationService.java
│   └── infra/
│       ├── TenantController.java       ← Internal / dev-seed endpoint
│       ├── InstitutionJpaAdapter.java  ← Implements InstitutionRepository
│       ├── RedisTenantCache.java       ← Caches subdomain→id (5 min TTL)
│       └── TenantConfig.java
│
├── exam/
│   ├── domain/
│   │   ├── Exam.java                   ← Aggregate root (RICH — state machine inside)
│   │   ├── ExamConfig.java             ← Value object
│   │   ├── ExamWindow.java             ← Value object
│   │   ├── ExamState.java              ← Enum
│   │   ├── ExamType.java               ← Enum
│   │   ├── ExamRepository.java         ← Outbound port
│   │   └── ExamStateCache.java         ← Outbound port (Redis exam:state:{id})
│   ├── application/
│   │   ├── CreateExamUseCase.java
│   │   ├── UpdateExamUseCase.java
│   │   ├── PublishExamUseCase.java
│   │   ├── PauseExamUseCase.java
│   │   ├── ResumeExamUseCase.java
│   │   ├── ForceCloseExamUseCase.java
│   │   ├── GetExamUseCase.java
│   │   ├── CreateExamCommand.java
│   │   ├── UpdateExamCommand.java
│   │   ├── ExamResponse.java
│   │   └── ExamApplicationService.java
│   └── infra/
│       ├── ExamController.java         ← REST adapter
│       ├── ExamJpaAdapter.java         ← Implements ExamRepository
│       ├── ExamRedisAdapter.java       ← Implements ExamStateCache
│       ├── ExamSchedulerAdapter.java   ← @Scheduled cron jobs
│       └── ExamConfig.java             ← @Configuration
│
├── question/
│   ├── domain/
│   │   ├── Question.java               ← Aggregate root (RICH — scoring inside)
│   │   ├── QuestionOption.java         ← Entity within aggregate
│   │   ├── QuestionType.java           ← Enum
│   │   ├── QuestionStatus.java         ← Enum
│   │   ├── QuestionRepository.java     ← Outbound port
│   │   └── QuestionReadPort.java       ← Outbound port (ACL used by session domain)
│   ├── application/
│   │   ├── AddQuestionUseCase.java
│   │   ├── UpdateQuestionUseCase.java
│   │   ├── RemoveQuestionUseCase.java
│   │   ├── ImportQuestionsUseCase.java
│   │   ├── CreateQuestionCommand.java
│   │   ├── UpdateQuestionCommand.java
│   │   ├── QuestionResponse.java
│   │   ├── QuestionForCandidate.java   ← Output VO (NO isCorrect field)
│   │   ├── CsvImportResult.java
│   │   └── QuestionApplicationService.java
│   └── infra/
│       ├── QuestionController.java
│       ├── QuestionJpaAdapter.java     ← Implements QuestionRepository
│       ├── QuestionReadAdapter.java    ← Implements QuestionReadPort
│       ├── CsvQuestionImportAdapter.java ← CSV parsing (file I/O)
│       └── QuestionConfig.java
│
├── candidate/
│   ├── domain/
│   │   ├── ExamCandidate.java          ← Aggregate root (RICH)
│   │   ├── InviteToken.java            ← Value object
│   │   ├── CandidateStatus.java        ← Enum
│   │   ├── CandidateRepository.java    ← Outbound port
│   │   └── CandidateVerificationPort.java ← Outbound port (ACL used by session domain)
│   ├── application/
│   │   ├── RegisterCandidateUseCase.java
│   │   ├── UploadCandidatesUseCase.java
│   │   ├── RemoveCandidateUseCase.java
│   │   ├── AddCandidateCommand.java
│   │   ├── CandidateResponse.java
│   │   ├── CsvUploadResult.java
│   │   └── CandidateApplicationService.java
│   └── infra/
│       ├── CandidateController.java
│       ├── CandidateJpaAdapter.java    ← Implements CandidateRepository
│       ├── CandidateVerificationAdapter.java ← Implements CandidateVerificationPort
│       ├── CsvCandidateImportAdapter.java
│       └── CandidateConfig.java
│
├── session/
│   ├── domain/
│   │   ├── ExamSession.java            ← Aggregate root (RICH — hot path)
│   │   ├── CandidateAnswer.java        ← Entity within aggregate
│   │   ├── RecoveryRequest.java        ← Entity within aggregate
│   │   ├── SessionTimer.java           ← Value object
│   │   ├── AnswerRecord.java           ← Value object (result of submitAnswer)
│   │   ├── SessionStatus.java          ← Enum
│   │   ├── SubmitReason.java           ← Enum
│   │   ├── SessionRepository.java      ← Outbound port
│   │   ├── AnswerRepository.java       ← Outbound port (INSERT only)
│   │   ├── RecoveryRequestRepository.java ← Outbound port
│   │   ├── SessionStateStore.java      ← Outbound port (Redis hot state)
│   │   ├── ExamStatePort.java          ← Outbound port (ACL → exam)
│   │   ├── CandidatePort.java          ← Outbound port (ACL → candidate)
│   │   └── QuestionPort.java           ← Outbound port (ACL → question)
│   ├── application/
│   │   ├── StartExamUseCase.java
│   │   ├── SubmitAnswerUseCase.java
│   │   ├── AutoSubmitUseCase.java
│   │   ├── ReconnectUseCase.java
│   │   ├── ApproveRecoveryUseCase.java
│   │   ├── GetSessionStatusUseCase.java
│   │   ├── AutoSubmitAllUseCase.java   ← Called by exam domain on force-close
│   │   ├── StartExamCommand.java
│   │   ├── SubmitAnswerCommand.java
│   │   ├── StartSessionResponse.java
│   │   ├── SubmitAnswerResponse.java
│   │   ├── SessionStatusResponse.java
│   │   └── SessionApplicationService.java
│   └── infra/
│       ├── SessionController.java
│       ├── SessionJpaAdapter.java      ← Implements SessionRepository
│       ├── AnswerJpaAdapter.java       ← Implements AnswerRepository
│       ├── RecoveryRequestJpaAdapter.java
│       ├── SessionRedisAdapter.java    ← Implements SessionStateStore
│       ├── ExamStateAclAdapter.java    ← Implements ExamStatePort (calls ExamApplicationService)
│       ├── CandidateAclAdapter.java    ← Implements CandidatePort
│       ├── QuestionAclAdapter.java     ← Implements QuestionPort
│       └── SessionConfig.java
│
├── proctoring/
│   ├── domain/
│   │   ├── ActivityEvent.java          ← Entity (immutable, INSERT-only)
│   │   ├── EventType.java              ← Enum
│   │   ├── ActorType.java              ← Enum
│   │   └── ActivityLogRepository.java  ← Outbound port (append-only interface)
│   ├── application/
│   │   ├── LogProctoringEventUseCase.java
│   │   ├── LogEventCommand.java
│   │   └── ProctoringApplicationService.java
│   └── infra/
│       ├── ProctoringController.java
│       ├── ActivityLogJpaAdapter.java  ← Implements ActivityLogRepository (no delete/update)
│       └── ProctoringConfig.java
│
├── result/
│   ├── domain/
│   │   ├── ExamResult.java             ← Aggregate root (RICH — scoring here)
│   │   ├── CandidateResult.java        ← Entity within aggregate
│   │   ├── ExamSummary.java            ← Value object
│   │   ├── Score.java                  ← Value object
│   │   ├── ScoreBreakdown.java         ← Value object
│   │   ├── ResultRepository.java       ← Outbound port
│   │   ├── SessionAnswerPort.java      ← Outbound port (ACL → session)
│   │   └── ReportStorage.java          ← Outbound port (S3)
│   ├── application/
│   │   ├── ComputeResultsUseCase.java
│   │   ├── GetCandidateResultUseCase.java
│   │   ├── GetReportUseCase.java
│   │   ├── RequestExportUseCase.java
│   │   ├── CandidateResultResponse.java
│   │   ├── ExamSummaryResponse.java
│   │   ├── RankListEntry.java
│   │   ├── QuestionAnalysisEntry.java
│   │   └── ResultApplicationService.java
│   └── infra/
│       ├── ResultController.java
│       ├── ResultJpaAdapter.java
│       ├── SessionAnswerAclAdapter.java ← Implements SessionAnswerPort
│       ├── ITextPdfReportAdapter.java
│       ├── CsvReportAdapter.java
│       ├── S3ReportStorageAdapter.java
│       └── ResultConfig.java
│
└── notification/
    ├── domain/
    │   ├── EmailJob.java               ← Value object
    │   ├── EmailType.java              ← Enum
    │   └── EmailGateway.java           ← Outbound port
    ├── application/
    │   ├── SendEmailUseCase.java
    │   └── NotificationApplicationService.java
    └── infra/
        ├── NotificationWorker.java     ← Redis Streams consumer
        ├── SmtpEmailAdapter.java       ← Implements EmailGateway
        └── NotificationConfig.java
```

### 2.3 File Count Per Bounded Context

| Context | domain/ | application/ | infra/ | Total |
|---|---|---|---|---|
| shared | 5 | 1 | 9+5 config | ~20 |
| auth | 10 | 11 | 6 | 27 |
| tenant | 4 | 3 | 4 | 11 |
| exam | 7 | 11 | 5 | 23 |
| question | 6 | 9 | 5 | 20 |
| candidate | 5 | 7 | 5 | 17 |
| session | 14 | 13 | 9 | **36** |
| proctoring | 4 | 3 | 3 | 10 |
| result | 8 | 9 | 6 | 23 |
| notification | 3 | 2 | 3 | 8 |

`session` is the largest bounded context — expected, it is the hot-path domain.

---

## 3. Shared Kernel

### 3.1 `TenantContext.java` — `shared/domain/`

**Maps to:** PRD §3.1 — data isolation enforced at every layer.

```java
// Pure Java — no Spring annotations
public final class TenantContext {
    private static final ScopedValue<UUID> CURRENT = ScopedValue.newInstance();

    public static void  runAs(UUID id, ScopedAction action) { ... }  // binds for the extent of action
    public static <T> T callAs(UUID id, Callable<T> action) { ... }  // variant with a return value
    public static UUID  get()         { return CURRENT.isBound() ? CURRENT.get() : null; }
    public static UUID  require() {
        if (!CURRENT.isBound()) throw new IllegalStateException("TenantContext not set for this scope");
        return CURRENT.get();
    }
}
```

`ScopedValue` is built for Java 25 Virtual Threads — one vthread per request. `TenantFilter` (infra) binds it around the rest of the chain; the binding ends when the scope exits, so there is no `set`/`clear` to forget and nothing leaks into the next request. MDC (`tenantId`) stays ThreadLocal-based and is managed alongside the binding.

### 3.2 `AppClock.java` — `shared/domain/`

```java
// No @Component — annotated in infra config only; domain imports via constructor injection
public class AppClock {
    public Instant   now()        { return Instant.now(); }
    public long      nowEpochMs() { return now().toEpochMilli(); }
}
```

`AppClock` is declared as a `@Bean` in `shared/infra/config/WebMvcConfig.java`. The domain classes receive it via constructor injection without knowing it's a Spring bean.

### 3.3 `JobQueue.java` — `shared/domain/`

```java
// Outbound port — no Spring
public interface JobQueue {
    void enqueue(JobType type, Map<String, String> payload);

    enum JobType {
        SEND_INVITATION_BATCH, SEND_REMINDER_BATCH,
        SEND_RECOVERY_EMAIL,   SEND_PASSWORD_RESET,
        COMPUTE_RESULTS,
        GENERATE_REPORT_CSV,   GENERATE_REPORT_PDF,  UPLOAD_REPORT_TO_S3
    }
}
```

Implemented by `shared/infra/RedisJobQueue.java` (uses Redis Streams). Declared as a `@Bean` in `shared/infra/config/RedisConfig.java`.

### 3.4 `shared/infra/config/` — Composition Root

```java
// SecurityConfig.java — Spring Security filter chain, CORS, CSP headers
@Configuration @EnableWebSecurity
public class SecurityConfig { ... }

// RedisConfig.java — RedisTemplate, Lettuce connection factory, job queue bean
@Configuration
public class RedisConfig {
    @Bean public StringRedisTemplate redisTemplate(...) { ... }
    @Bean public JobQueue jobQueue(StringRedisTemplate t) { return new RedisJobQueue(t); }
}

// JpaConfig.java — DataSource, HikariCP pool, Flyway
@Configuration @EnableTransactionManagement
public class JpaConfig { ... }

// SchedulingConfig.java
@Configuration @EnableScheduling
public class SchedulingConfig { }

// WebMvcConfig.java — Jackson ObjectMapper, AppClock bean
@Configuration
public class WebMvcConfig {
    @Bean public AppClock appClock() { return new AppClock(); }
    @Bean public ObjectMapper objectMapper() { ... }
}
```

---

## 4. Security & Filter Chain

### 4.1 Filter Execution Order

```
Request
  │
  ▼ Order 1 — TenantFilter (shared/infra)
  Reads Host header → extracts subdomain
  Calls TenantLookupService (RedisTenantCache → InstitutionJpaAdapter fallback)
  Binds the tenant for the rest of the chain (TenantContext.runAs — scope ends on exit)
  MDC.put("tenantId", ...)
  → 404 immediately if subdomain unknown
  │
  ▼ Order 2 — JwtAuthenticationFilter (shared/infra)
  Skips: /api/v1/auth/login, /api/v1/auth/refresh,
          /api/v1/sessions/verify, /api/v1/sessions/start,
          /api/v1/health/**
  Extracts Bearer from Authorization header
  JwtPort.verify(token)             → throws on invalid/expired
  TokenStore.isRevoked(jti)         → 401 if found in Redis rjwt:{jti}
  Validates claims.tid == TenantContext.require()
  Builds AuthPrincipal → SecurityContextHolder.set(...)
  │
  ▼ Order 3 — RateLimitFilter (shared/infra)
  rate:login:{ip}              → 10 req/60s  (INCR + EXPIRE sliding window)
  rate:submit:{candidateId}    → 60 req/60s
  rate:api:{ip}                → 300 req/60s
  → 429 + Retry-After on exceed
  │
  ▼ CORS + CSP (SecurityConfig)
  │
  ▼ Controller → @RequiresRole → RoleGuard AOP
```

### 4.2 `UserRole.java` — `auth/domain/`

```java
// Plain enum — no Spring annotations
public enum UserRole {
    INSTITUTION_ADMIN,   // MVP1
    CANDIDATE,           // MVP1
    INVIGILATOR,         // MVP2 stub — constant exists; no endpoint yet
    SUPER_ADMIN          // MVP2 stub
}
```

**Maps to:** PRD §B2 — "Adding INVIGILATOR, SUPER_ADMIN must not require architectural changes."

### 4.3 `AuthPrincipal.java` — `auth/application/`

```java
// In application/ — this is a boundary concept, not pure domain
public record AuthPrincipal(
    UUID     subjectId,       // userId (admin) or candidateId (candidate)
    UserRole role,
    UUID     institutionId,
    String   jti,
    UUID     examId,          // null for admins
    UUID     sessionId        // null for admins
) implements java.security.Principal {
    public boolean isAdmin()     { return role == UserRole.INSTITUTION_ADMIN; }
    public boolean isCandidate() { return role == UserRole.CANDIDATE; }
}
```

---

## 5. Bounded Context: `auth`

**Maps to:** PRD §3.4

### 5.1 `User.java` — `auth/domain/` — Aggregate Root (Rich)

```java
// Zero Spring imports
@Entity @Table(name = "users")
public class User {

    @EmbeddedId         private UserId         id;
    @Embedded           private Email          email;
    @Embedded           private HashedPassword password;
    @Column             private UUID           institutionId;
    @Enumerated(STRING) private UserRole       role;
    @Enumerated(STRING) private UserStatus     status;
                        private Instant        createdAt;

    // ── Factory ──────────────────────────────────────────────────
    public static User register(UUID institutionId, String rawEmail,
                                 String rawPassword, UserRole role) {
        var u = new User();
        u.id            = UserId.generate();
        u.institutionId = institutionId;
        u.email         = Email.of(rawEmail);          // validates format
        u.password      = HashedPassword.hash(rawPassword); // bcrypt cost 12
        u.role          = role;
        u.status        = UserStatus.ACTIVE;
        u.createdAt     = Instant.now();
        return u;
    }

    // ── Behavior ─────────────────────────────────────────────────
    public boolean  verifyPassword(String raw)         { return password.matches(raw); }
    public void     resetPasswordWith(HashedPassword p) { this.password = p; }

    // Accessors — no public setters
    public UserId   getId()            { return id; }
    public Email    getEmail()         { return email; }
    public UserRole getRole()          { return role; }
    public UUID     getInstitutionId() { return institutionId; }
}
```

### 5.2 Value Objects — `auth/domain/`

```java
@Embeddable
public record Email(String value) {
    public Email {
        if (value == null || !value.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            throw new BusinessRuleException("INVALID_EMAIL_FORMAT");
        value = value.toLowerCase().trim();
    }
    public static Email of(String raw) { return new Email(raw); }
}

@Embeddable
public record HashedPassword(String hash) {
    public static HashedPassword hash(String raw) {
        if (raw == null || raw.length() < 8)
            throw new BusinessRuleException("PASSWORD_TOO_SHORT");
        return new HashedPassword(BCrypt.hashpw(raw, BCrypt.gensalt(12)));
    }
    public boolean matches(String raw) { return BCrypt.checkpw(raw, hash); }
}

// Stored in password_reset_tokens table (managed by its own adapter)
public record PasswordResetToken(String hash, UUID userId, Instant expiresAt, Instant usedAt) {
    public static PasswordResetToken create(UUID userId) {
        return new PasswordResetToken(sha256(UUID.randomUUID().toString()),
                                       userId, Instant.now().plusSeconds(3600), null);
    }
    public boolean isValid()   { return usedAt == null && !Instant.now().isAfter(expiresAt); }
    public PasswordResetToken markUsed() {
        return new PasswordResetToken(hash, userId, expiresAt, Instant.now());
    }
}
```

### 5.3 Outbound Ports — `auth/domain/`

```java
public interface UserRepository {
    Optional<User> findByEmailAndInstitution(Email email, UUID institutionId);
    Optional<User> findById(UserId id);
    void           save(User user);
}

public interface PasswordResetRepository {
    void                         save(PasswordResetToken token);
    Optional<PasswordResetToken> findByHash(String hash);
    void                         markUsed(String hash);
}

public interface JwtPort {
    String  generateAdminToken(UUID userId, UUID institutionId, UserRole role);
    String  generateCandidateToken(UUID candidateId, UUID examId,
                                    UUID sessionId, UUID institutionId);
    String  generateInviteToken(UUID candidateId, UUID examId, UUID institutionId);
    Claims  verify(String token);        // throws on invalid/expired
    void    revoke(String jti, Duration ttl);
    boolean isRevoked(String jti);
}

public interface TokenStore {
    void                         storeRefresh(String tokenId, UUID userId,
                                              UserRole role, UUID institutionId);
    Optional<RefreshTokenPayload> findRefresh(String tokenId);
    void                         deleteRefresh(String tokenId);
}
```

### 5.4 Use Cases & Application Service — `auth/application/`

```java
public interface LoginUseCase               { TokenPair login(LoginCommand cmd); }
public interface RefreshTokenUseCase        { TokenPair refresh(String refreshTokenId); }
public interface LogoutUseCase              { void logout(String jti, String refreshTokenId); }
public interface RequestPasswordResetUseCase{ void request(PasswordResetCommand cmd); }
public interface ConfirmPasswordResetUseCase{ void confirm(PasswordResetConfirmCommand cmd); }

@Service @Transactional
public class AuthApplicationService
        implements LoginUseCase, RefreshTokenUseCase, LogoutUseCase,
                   RequestPasswordResetUseCase, ConfirmPasswordResetUseCase {

    // All fields injected via constructor — no field injection
    private final UserRepository            userRepository;
    private final PasswordResetRepository   resetRepository;
    private final JwtPort                   jwtPort;
    private final TokenStore                tokenStore;
    private final JobQueue                  jobQueue;

    public TokenPair login(LoginCommand cmd) {
        var user = userRepository
            .findByEmailAndInstitution(Email.of(cmd.email()), TenantContext.require())
            .orElseThrow(() -> new BusinessRuleException("INVALID_CREDENTIALS"));

        if (!user.verifyPassword(cmd.password()))
            throw new BusinessRuleException("INVALID_CREDENTIALS"); // same code, prevents enumeration

        String access  = jwtPort.generateAdminToken(user.getId().value(),
                                                     user.getInstitutionId(), user.getRole());
        String refresh = UUID.randomUUID().toString();
        tokenStore.storeRefresh(refresh, user.getId().value(), user.getRole(),
                                 user.getInstitutionId());
        return new TokenPair(access, refresh);
    }

    public TokenPair refresh(String tokenId) {
        var payload = tokenStore.findRefresh(tokenId)
            .orElseThrow(() -> new BusinessRuleException("REFRESH_TOKEN_INVALID"));
        tokenStore.deleteRefresh(tokenId);                         // rotate
        String newRefresh = UUID.randomUUID().toString();
        tokenStore.storeRefresh(newRefresh, payload.userId(), payload.role(),
                                 payload.institutionId());
        String newAccess = jwtPort.generateAdminToken(payload.userId(),
                                                       payload.institutionId(), payload.role());
        return new TokenPair(newAccess, newRefresh);
    }

    public void logout(String jti, String refreshTokenId) {
        jwtPort.revoke(jti, Duration.ofMinutes(15));
        tokenStore.deleteRefresh(refreshTokenId);
    }

    public void request(PasswordResetCommand cmd) {
        // Silently no-op if user not found — prevents email enumeration
        userRepository.findByEmailAndInstitution(Email.of(cmd.email()), TenantContext.require())
            .ifPresent(user -> {
                var token = PasswordResetToken.create(user.getId().value());
                resetRepository.save(token);
                jobQueue.enqueue(JobQueue.JobType.SEND_PASSWORD_RESET, Map.of(
                    "userId",   user.getId().value().toString(),
                    "rawToken", rawTokenFor(token.hash())   // raw sent in email, hash stored
                ));
            });
    }

    public void confirm(PasswordResetConfirmCommand cmd) {
        String hash  = sha256(cmd.token());
        var    token = resetRepository.findByHash(hash)
            .filter(PasswordResetToken::isValid)
            .orElseThrow(() -> new BusinessRuleException("RESET_TOKEN_INVALID"));

        var user = userRepository.findById(new UserId(token.userId()))
            .orElseThrow(() -> new ResourceNotFoundException("User", token.userId()));

        user.resetPasswordWith(HashedPassword.hash(cmd.newPassword()));
        userRepository.save(user);
        resetRepository.markUsed(hash);
    }
}
```

### 5.5 Infra — `auth/infra/`

```java
// REST adapter
@RestController @RequestMapping("/api/v1/auth")
public class AuthController {
    @PostMapping("/login")               // LoginCommand → LoginResponse + Set-Cookie
    @PostMapping("/refresh")             // reads httpOnly cookie → RefreshResponse
    @PostMapping("/logout")              // 204
    @PostMapping("/request-password-reset") // PasswordResetCommand → 202
    @PostMapping("/reset-password")      // PasswordResetConfirmCommand → 200
}

// @Configuration: wires auth domain's ports to their adapters
@Configuration
public class AuthConfig {
    @Bean public UserRepository userRepository(UserJpaRepository jpa) {
        return new UserJpaAdapter(jpa);
    }
    @Bean public JwtPort jwtPort(@Value("${jwt.private-key}") RSAPrivateKey pk,
                                  @Value("${jwt.public-key}")  RSAPublicKey  pub) {
        return new JJwtAdapter(pk, pub);
    }
    @Bean public TokenStore tokenStore(StringRedisTemplate redis) {
        return new RedisTokenStore(redis);
    }
    // ... PasswordResetRepository bean etc.
}
```

---

## 6. Bounded Context: `tenant`

**Maps to:** PRD §3.1

### 6.1 `Institution.java` — `tenant/domain/` — Aggregate Root

```java
@Entity @Table(name = "institutions")
public class Institution {
    @EmbeddedId          private InstitutionId     id;
    @Embedded            private Subdomain         subdomain;
                         private String            name;
                         private String            contactEmail;
    @Enumerated(STRING)  private InstitutionStatus status;
                         private Instant           createdAt;

    public static Institution provision(String name, String rawSubdomain, String contactEmail) {
        var i = new Institution();
        i.id           = InstitutionId.generate();
        i.subdomain    = Subdomain.of(rawSubdomain);
        i.name         = Objects.requireNonNull(name);
        i.contactEmail = contactEmail;
        i.status       = InstitutionStatus.ACTIVE;
        i.createdAt    = Instant.now();
        return i;
    }

    public boolean isActive() { return status == InstitutionStatus.ACTIVE; }
}

@Embeddable
public record Subdomain(String value) {
    public Subdomain {
        if (!value.matches("^[a-z0-9-]{2,63}$"))
            throw new BusinessRuleException("INVALID_SUBDOMAIN");
    }
    public static Subdomain of(String raw) { return new Subdomain(raw.toLowerCase().trim()); }
}
```

### 6.2 `InstitutionRepository.java` — `tenant/domain/` — Outbound Port

```java
public interface InstitutionRepository {
    Optional<Institution> findBySubdomain(Subdomain subdomain);
    Optional<Institution> findById(InstitutionId id);
    Institution           save(Institution i);
}
```

### 6.3 `TenantApplicationService.java` — `tenant/application/`

```java
@Service @Transactional
public class TenantApplicationService implements CreateInstitutionUseCase {

    // Used by TenantFilter in shared/infra — goes through application service, not direct repo
    public Optional<UUID> resolveInstitutionId(String rawSubdomain) {
        return institutionRepository.findBySubdomain(Subdomain.of(rawSubdomain))
            .filter(Institution::isActive)
            .map(i -> i.getId().value());
    }

    public Institution create(CreateInstitutionCommand cmd) {
        return institutionRepository.save(
            Institution.provision(cmd.name(), cmd.subdomain(), cmd.contactEmail()));
    }
}
```

---

## 7. Bounded Context: `exam`

**Maps to:** PRD §3.5

### 7.1 `ExamConfig.java` — `exam/domain/` — Value Object

```java
@Embeddable
public record ExamConfig(
    int        umbrellaDurationSecs,
    int        defaultQuestionSecs,
    BigDecimal marksPerCorrect,
    boolean    showScoreToCandidate,
    boolean    showCorrectAnswers,
    boolean    randomizeQuestions,
    boolean    randomizeOptions,
    boolean    allowRecovery,
    int        maxRecoveryAttempts,
    int        graceWindowSecs,
    int        disconnectTimeoutSecs,
    boolean    sendReminder
) {
    public ExamConfig {
        if (umbrellaDurationSecs < 300)   throw new BusinessRuleException("UMBRELLA_TOO_SHORT");
        if (maxRecoveryAttempts < 1 || maxRecoveryAttempts > 3)
            throw new BusinessRuleException("INVALID_RECOVERY_ATTEMPTS");
        if (graceWindowSecs < 60)         throw new BusinessRuleException("GRACE_WINDOW_TOO_SHORT");
    }
}
```

### 7.2 `ExamWindow.java` — `exam/domain/` — Value Object

```java
@Embeddable
public record ExamWindow(Instant startAt, Instant endAt) {
    public ExamWindow {
        if (endAt == null || startAt == null) throw new BusinessRuleException("EXAM_SCHEDULE_NOT_SET");
        if (!endAt.isAfter(startAt))          throw new BusinessRuleException("EXAM_WINDOW_INVALID");
    }
    public boolean isOpenAt(Instant t) { return !t.isBefore(startAt) && !t.isAfter(endAt); }
    public boolean hasPassed()         { return endAt.isBefore(Instant.now()); }
    public boolean isWithin24h()       { return Duration.between(Instant.now(), startAt).toHours() <= 24; }
}
```

### 7.3 `Exam.java` — `exam/domain/` — Aggregate Root (Rich, State Machine Inside)

```java
@Entity @Table(name = "exams")
public class Exam {

    @Id                   private UUID       id;
                          private UUID       institutionId;
                          private String     name;
    @Enumerated(STRING)   private ExamType   examType;
    @Column(columnDefinition="TEXT")
                          private String     instructions;
    @Enumerated(STRING)   private ExamState  status;
    @Embedded             private ExamWindow window;
    @Embedded             private ExamConfig config;
                          private UUID       createdBy;
                          private Instant    createdAt;
                          private Instant    updatedAt;

    private static final Map<ExamState, Set<ExamState>> TRANSITIONS = Map.of(
        ExamState.DRAFT,     Set.of(ExamState.PUBLISHED),
        ExamState.PUBLISHED, Set.of(ExamState.SCHEDULED, ExamState.ARCHIVED),
        ExamState.SCHEDULED, Set.of(ExamState.LIVE, ExamState.ARCHIVED),
        ExamState.LIVE,      Set.of(ExamState.PAUSED, ExamState.COMPLETED),
        ExamState.PAUSED,    Set.of(ExamState.LIVE, ExamState.COMPLETED),
        ExamState.COMPLETED, Set.of(ExamState.ARCHIVED),
        ExamState.ARCHIVED,  Set.of()
    );

    // ── Factory ──────────────────────────────────────────────────
    public static Exam create(UUID institutionId, String name, ExamType type,
                               String instructions, ExamConfig config, UUID createdBy) {
        var e = new Exam();
        e.id            = UUID.randomUUID();
        e.institutionId = institutionId;
        e.name          = Objects.requireNonNull(name);
        e.examType      = type;
        e.instructions  = Jsoup.clean(instructions, Safelist.relaxed());
        e.config        = config;
        e.status        = ExamState.DRAFT;
        e.createdBy     = createdBy;
        e.createdAt     = Instant.now();
        e.updatedAt     = e.createdAt;
        return e;
    }

    // ── Behavior ─────────────────────────────────────────────────
    public void schedule(ExamWindow window) {
        requireDraft("schedule");
        this.window    = window;
        this.updatedAt = Instant.now();
    }

    // Validation of question count and candidate count is done in the application
    // service before calling publish() — it cannot be done inside the aggregate
    // because the aggregate does not know about other aggregates.
    public void publish() {
        requireDraft("publish");
        if (window == null)          throw new BusinessRuleException("EXAM_SCHEDULE_NOT_SET");
        if (window.hasPassed())      throw new BusinessRuleException("EXAM_WINDOW_IN_PAST");
        transitionTo(ExamState.PUBLISHED);
    }

    public void activateIfWindowOpen() {
        if (status == ExamState.PUBLISHED && window != null && window.isWithin24h())
            transitionTo(ExamState.SCHEDULED);
        if (status == ExamState.SCHEDULED && window != null && window.isOpenAt(Instant.now()))
            transitionTo(ExamState.LIVE);
    }

    public void pause(UUID adminId)   { assertStatus(ExamState.LIVE, "pause"); transitionTo(ExamState.PAUSED); }
    public void resume(UUID adminId)  { assertStatus(ExamState.PAUSED, "resume"); transitionTo(ExamState.LIVE); }
    public void complete()            { if (status != ExamState.LIVE && status != ExamState.PAUSED)
                                            assertStatus(ExamState.LIVE, "complete");
                                        transitionTo(ExamState.COMPLETED); }
    public void archive()             { assertStatus(ExamState.COMPLETED, "archive"); transitionTo(ExamState.ARCHIVED); }

    public boolean isLive()     { return status == ExamState.LIVE; }
    public boolean isEditable() { return status == ExamState.DRAFT; }

    // Accessors
    public UUID       getId()            { return id; }
    public ExamState  getStatus()        { return status; }
    public ExamConfig getConfig()        { return config; }
    public ExamWindow getWindow()        { return window; }
    public UUID       getInstitutionId() { return institutionId; }

    // ── Private: state machine invariant ─────────────────────────
    private void transitionTo(ExamState to) {
        if (!TRANSITIONS.get(status).contains(to))
            throw new BusinessRuleException("INVALID_EXAM_STATE_TRANSITION",
                status + " → " + to + " is not a valid transition");
        status    = to;
        updatedAt = Instant.now();
    }
    private void requireDraft(String op)  { assertStatus(ExamState.DRAFT, op); }
    private void assertStatus(ExamState expected, String op) {
        if (status != expected)
            throw new BusinessRuleException("EXAM_NOT_IN_STATE_" + expected.name());
    }
}
```

### 7.4 Outbound Ports — `exam/domain/`

```java
public interface ExamRepository {
    Exam           save(Exam exam);
    Optional<Exam> findById(UUID id);
    List<Exam>     findByInstitution(UUID institutionId, ExamState statusFilter);
    List<Exam>     findByStatus(ExamState status);   // for scheduler
}

public interface ExamStateCache {
    void            putState(UUID examId, ExamState state);
    void            putPausedAt(UUID examId, long epochMs);
    Optional<ExamState> getState(UUID examId);
    Optional<Long>  getPausedAt(UUID examId);
    void            clearPausedAt(UUID examId);
}
```

### 7.5 `ExamApplicationService.java` — `exam/application/`

```java
@Service @Transactional
public class ExamApplicationService
        implements CreateExamUseCase, PublishExamUseCase, PauseExamUseCase,
                   ResumeExamUseCase, ForceCloseExamUseCase, UpdateExamUseCase {

    private final ExamRepository      examRepository;
    private final ExamStateCache      examStateCache;
    private final JobQueue            jobQueue;
    private final AppClock            clock;
    // ACL: use case ports of other bounded contexts (NOT their repositories)
    private final AutoSubmitAllUseCase   sessionAutoSubmitAll; // from session domain
    private final GenerateInvitesPort    candidateInvites;     // from candidate domain

    public ExamResponse publish(UUID examId) {
        var exam = requireByTenant(examId);

        // Pre-conditions that require cross-domain queries — done in app service, not aggregate
        int qCount = questionCountPort.count(examId);
        int cCount = candidateCountPort.count(examId);
        if (qCount == 0) throw new BusinessRuleException("EXAM_HAS_NO_QUESTIONS");
        if (cCount == 0) throw new BusinessRuleException("EXAM_HAS_NO_CANDIDATES");

        exam.publish();   // aggregate validates its own invariants, transitions state
        examRepository.save(exam);
        examStateCache.putState(examId, ExamState.PUBLISHED);

        // No domain event — explicit job enqueue
        jobQueue.enqueue(JobQueue.JobType.SEND_INVITATION_BATCH,
            Map.of("examId", examId.toString()));

        return ExamResponse.from(exam, qCount, cCount);
    }

    public void pause(UUID examId, UUID adminId) {
        var exam = requireByTenant(examId);
        exam.pause(adminId);
        examRepository.save(exam);
        examStateCache.putState(examId, ExamState.PAUSED);
        examStateCache.putPausedAt(examId, clock.nowEpochMs());
        // Activity log via async job
        jobQueue.enqueue(JobQueue.JobType.SEND_INVITATION_BATCH, /* reuse stream */ Map.of(
            "jobType", "LOG_ACTIVITY_EVENT", "eventType", "EXAM_PAUSED_BY_ADMIN",
            "examId", examId.toString(), "adminId", adminId.toString()
        ));
    }

    public void resume(UUID examId, UUID adminId) {
        var exam       = requireByTenant(examId);
        long pausedAt  = examStateCache.getPausedAt(examId)
            .orElseThrow(() -> new BusinessRuleException("EXAM_NOT_PAUSED"));
        long elapsed   = clock.nowEpochMs() - pausedAt;

        exam.resume(adminId);
        examRepository.save(exam);
        examStateCache.clearPausedAt(examId);
        examStateCache.putState(examId, ExamState.LIVE);

        // Explicit cross-domain call through use-case port
        sessionAutoSubmitAll.shiftTimers(examId, elapsed);
    }

    public void forceClose(UUID examId, UUID adminId) {
        var exam = requireByTenant(examId);
        exam.complete();
        examRepository.save(exam);
        examStateCache.putState(examId, ExamState.COMPLETED);

        // Explicit cross-domain calls — easy to trace, easy to test
        sessionAutoSubmitAll.autoSubmitAll(examId);
        jobQueue.enqueue(JobQueue.JobType.COMPUTE_RESULTS,
            Map.of("examId", examId.toString()));
    }

    private Exam requireByTenant(UUID examId) {
        return examRepository.findById(examId)
            .filter(e -> e.getInstitutionId().equals(TenantContext.require()))
            .orElseThrow(() -> new ResourceNotFoundException("Exam", examId));
    }
}
```

### 7.6 `ExamSchedulerAdapter.java` — `exam/infra/`

```java
@Component
public class ExamSchedulerAdapter {

    @Scheduled(fixedDelay = 30_000)
    public void transitionStates() {
        Stream.of(ExamState.PUBLISHED, ExamState.SCHEDULED)
            .flatMap(s -> examRepository.findByStatus(s).stream())
            .forEach(exam -> {
                ExamState before = exam.getStatus();
                exam.activateIfWindowOpen();
                if (exam.getStatus() != before) {
                    examRepository.save(exam);
                    examStateCache.putState(exam.getId(), exam.getStatus());
                }
            });
    }

    @Scheduled(fixedDelay = 30_000)
    public void autoCompleteExpired() {
        examRepository.findByStatus(ExamState.LIVE).stream()
            .filter(e -> e.getWindow().hasPassed())
            .forEach(exam -> {
                exam.complete();
                examRepository.save(exam);
                examStateCache.putState(exam.getId(), ExamState.COMPLETED);
                sessionAutoSubmitAll.autoSubmitAll(exam.getId());
                jobQueue.enqueue(JobQueue.JobType.COMPUTE_RESULTS,
                    Map.of("examId", exam.getId().toString()));
            });
    }

    @Scheduled(fixedDelay = 300_000)
    public void sendReminders() { /* find exams starting in 24h ± 5min → enqueue SEND_REMINDER_BATCH */ }

    @Scheduled(fixedDelay = 60_000)
    public void lockExpiredSessions() { /* DISCONNECTED past grace window → lock via sessionUseCase */ }

    @Scheduled(cron = "0 0 2 * * UTC")
    public void cleanupTokens() { /* purge expired password reset tokens */ }
}
```

---

## 8. Bounded Context: `question`

**Maps to:** PRD §3.6

### 8.1 `Question.java` — `question/domain/` — Aggregate Root (Scoring Inside)

```java
@Entity @Table(name = "questions")
public class Question {

    @Id                  private UUID            id;
                         private UUID            institutionId;
                         private UUID            examId;         // nullable → MVP2 shared bank
    @Column(columnDefinition="TEXT")
                         private String          questionText;
    @Enumerated(STRING)  private QuestionType    questionType;
                         private Integer         displayOrder;
                         private Integer         timeLimitSecs;   // null = use exam default
                         private BigDecimal      marksOverride;   // null = use exam default
    @Enumerated(STRING)  private QuestionStatus  status;
    @OneToMany(cascade=ALL, orphanRemoval=true, fetch=EAGER)
    @OrderBy("displayOrder ASC")
                         private List<QuestionOption> options = new ArrayList<>();

    public static Question create(UUID institutionId, UUID examId, String text,
                                   QuestionType type, List<OptionSpec> specs,
                                   Integer timeLimitSecs, BigDecimal marksOverride) {
        var q = new Question();
        q.id            = UUID.randomUUID();
        q.institutionId = institutionId;
        q.examId        = examId;
        q.questionText  = Jsoup.clean(text, Safelist.relaxed());
        q.questionType  = type;
        q.timeLimitSecs = timeLimitSecs;
        q.marksOverride = marksOverride;
        q.status        = QuestionStatus.ACTIVE;
        q.setOptions(specs);   // validates and assigns
        return q;
    }

    // ── Scoring — lives here, not in a separate service ──────────
    // PRD PM Note F3: MCQ_MULTI = 1 mark per correctly selected option
    public BigDecimal scoreAnswer(List<String> selected, BigDecimal examMarksPerCorrect) {
        if (selected == null || selected.isEmpty()) return BigDecimal.ZERO;
        BigDecimal marks   = effectiveMarks(examMarksPerCorrect);
        Set<String> sel    = new HashSet<>(selected);
        Set<String> correct = correctLabels();

        return switch (questionType) {
            case MCQ_SINGLE, TRUE_FALSE ->
                sel.equals(correct) ? marks : BigDecimal.ZERO;
            case MCQ_MULTI -> {
                long hit = sel.stream().filter(correct::contains).count();
                yield marks.multiply(BigDecimal.valueOf(hit));
            }
        };
    }

    public BigDecimal maxScore(BigDecimal examMarksPerCorrect) {
        BigDecimal m = effectiveMarks(examMarksPerCorrect);
        return switch (questionType) {
            case MCQ_SINGLE, TRUE_FALSE -> m;
            case MCQ_MULTI -> m.multiply(BigDecimal.valueOf(correctLabels().size()));
        };
    }

    // Returns options shuffled reproducibly from seed — does NOT include isCorrect
    public List<QuestionOption> shuffledOptions(long seed) {
        var copy = new ArrayList<>(options);
        Collections.shuffle(copy, new Random(seed));
        return Collections.unmodifiableList(copy);
    }

    public void softDelete() { this.status = QuestionStatus.DELETED; }

    // ── Private ──────────────────────────────────────────────────
    private void setOptions(List<OptionSpec> specs) {
        long correctCount = specs.stream().filter(OptionSpec::isCorrect).count();
        switch (questionType) {
            case MCQ_SINGLE -> { if (correctCount != 1) throw new BusinessRuleException("MCQ_SINGLE_NEEDS_ONE_CORRECT"); }
            case TRUE_FALSE -> { if (specs.size() != 2 || correctCount != 1) throw new BusinessRuleException("TRUE_FALSE_INVALID"); }
            case MCQ_MULTI  -> { if (correctCount < 2)  throw new BusinessRuleException("MCQ_MULTI_NEEDS_TWO_CORRECT"); }
        }
        this.options = IntStream.range(0, specs.size()).mapToObj(i -> {
            var s = specs.get(i);
            var o = new QuestionOption();
            o.id = UUID.randomUUID(); o.questionId = id;
            o.optionLabel = s.label(); o.optionText = s.text();
            o.isCorrect = s.isCorrect(); o.displayOrder = i;
            return o;
        }).toList();
    }
    private BigDecimal effectiveMarks(BigDecimal examDefault) {
        return marksOverride != null ? marksOverride : examDefault;
    }
    private Set<String> correctLabels() {
        return options.stream().filter(QuestionOption::isCorrect)
               .map(QuestionOption::getOptionLabel).collect(Collectors.toSet());
    }
    public UUID getId()           { return id; }
    public UUID getExamId()       { return examId; }
    public UUID getInstitutionId(){ return institutionId; }
    public QuestionType getType() { return questionType; }
    public QuestionStatus getStatus() { return status; }
}
```

### 8.2 Outbound Ports — `question/domain/`

```java
public interface QuestionRepository {
    Question           save(Question q);
    Optional<Question> findById(UUID id);
    List<Question>     findActiveByExamId(UUID examId);
    int                countActiveByExamId(UUID examId);
}

// ACL port — consumed by session/domain as a dependency, not question's own repository
public interface QuestionReadPort {
    QuestionForCandidate getForCandidate(UUID examId, int idx, Long seed, boolean shuffleOptions);
    List<Question>       getAllActive(UUID examId);
    List<UUID>           getAllActiveIds(UUID examId);
    int                  countActive(UUID examId);
}
```

---

## 9. Bounded Context: `candidate`

**Maps to:** PRD §3.3

### 9.1 `ExamCandidate.java` — `candidate/domain/` — Aggregate Root (Rich)

```java
@Entity @Table(name = "exam_candidates")
public class ExamCandidate {

    @Id                  private UUID            id;
                         private UUID            institutionId;
                         private UUID            examId;
                         private String          firstName;
                         private String          lastName;
    @Embedded            private Email           email;
                         private String          rollNumber;
                         private String          section;
    @Enumerated(STRING)  private CandidateStatus status;
                         private String          inviteToken;    // JWT value
                         private Instant         inviteSentAt;
                         private Instant         createdAt;

    public static ExamCandidate register(UUID institutionId, UUID examId, String firstName,
                                          String lastName, String email,
                                          String rollNumber, String section) {
        var c = new ExamCandidate();
        c.id            = UUID.randomUUID();
        c.institutionId = institutionId;
        c.examId        = examId;
        c.firstName     = Objects.requireNonNull(firstName).trim();
        c.lastName      = Objects.requireNonNull(lastName).trim();
        c.email         = Email.of(email);
        c.rollNumber    = rollNumber;
        c.section       = section;
        c.status        = CandidateStatus.REGISTERED;
        c.createdAt     = Instant.now();
        return c;
    }

    public void assignToken(String tokenValue)    { this.inviteToken = tokenValue; }
    public void markInviteSent()                  { this.inviteSentAt = Instant.now(); }
    public void remove() {
        if (status == CandidateStatus.REMOVED)
            throw new BusinessRuleException("CANDIDATE_ALREADY_REMOVED");
        status = CandidateStatus.REMOVED;
    }

    // Called at session start — throws if identity doesn't match
    public void assertIdentity(String inputEmail) {
        if (!email.value().equalsIgnoreCase(inputEmail.trim()))
            throw new BusinessRuleException("EMAIL_MISMATCH");
        if (status == CandidateStatus.REMOVED)
            throw new BusinessRuleException("CANDIDATE_REMOVED");
    }

    public UUID   getId()            { return id; }
    public UUID   getExamId()        { return examId; }
    public UUID   getInstitutionId() { return institutionId; }
    public Email  getEmail()         { return email; }
    public String getInviteToken()   { return inviteToken; }
    public String fullName()         { return firstName + " " + lastName; }
}
```

### 9.2 Outbound Ports — `candidate/domain/`

```java
public interface CandidateRepository {
    ExamCandidate          save(ExamCandidate c);
    Optional<ExamCandidate> findByTokenAndExam(String token, UUID examId);
    Optional<ExamCandidate> findByEmailAndExam(Email email, UUID examId);
    List<ExamCandidate>    findByExamId(UUID examId);
    int                    countByExamId(UUID examId);
    boolean                existsByEmailAndExam(Email email, UUID examId);
}

// ACL port — used by session/domain, backed by CandidateVerificationAdapter in candidate/infra
public interface CandidateVerificationPort {
    ExamCandidate verifyAndGet(String inviteToken, String inputEmail, UUID examId);
}
```

---

## 10. Bounded Context: `session`

**Maps to:** PRD §3.7, §3.9

### 10.1 `SessionTimer.java` — `session/domain/` — Value Object (Pure Computation)

```java
// Immutable record — all timer logic is a pure function of its inputs
// No state mutation; returns new instances when values change
@Embeddable
public record SessionTimer(long umbrellaRemainingMs, long startedAtMs) {

    public long computeRemaining(long serverNowMs) {
        return Math.max(0, umbrellaRemainingMs - (serverNowMs - startedAtMs));
    }

    public boolean isExpired(long serverNowMs) {
        return computeRemaining(serverNowMs) <= 0;
    }

    // Called when a paused exam resumes: shift startedAt forward by pause duration
    // so that computeRemaining() continues to work correctly without any change
    public SessionTimer shiftForResume(long pauseElapsedMs) {
        return new SessionTimer(umbrellaRemainingMs, startedAtMs + pauseElapsedMs);
    }

    // Snapshot remaining time (called at disconnect to persist current value)
    public SessionTimer snapshotAt(long serverNowMs) {
        return new SessionTimer(computeRemaining(serverNowMs), serverNowMs);
    }
}
```

### 10.2 `AnswerRecord.java` — `session/domain/` — Value Object

```java
// Return value from ExamSession.submitAnswer() — carries what happened
public record AnswerRecord(
    CandidateAnswer answer,
    long            remainingMs,
    int             nextQuestionIdx
) {}
```

### 10.3 `CandidateAnswer.java` — `session/domain/` — Entity Within Aggregate

```java
@Entity @Table(name = "candidate_answers")
public class CandidateAnswer {
    @Id                  UUID     id;
                         UUID     sessionId;
                         UUID     questionId;
    @Type(PostgreSQLArrayType.class)
                         String[] selectedOptions;
                         boolean  isUnanswered;
                         Instant  submittedAt;
                         Integer  timeTakenMs;

    // Package-private factories — only ExamSession creates these
    static CandidateAnswer answered(UUID sessionId, UUID questionId,
                                     List<String> options, int timeTakenMs) {
        var a = new CandidateAnswer();
        a.id = UUID.randomUUID(); a.sessionId = sessionId; a.questionId = questionId;
        a.selectedOptions = options.toArray(new String[0]);
        a.isUnanswered = false; a.submittedAt = Instant.now(); a.timeTakenMs = timeTakenMs;
        return a;
    }

    static CandidateAnswer unanswered(UUID sessionId, UUID questionId) {
        var a = new CandidateAnswer();
        a.id = UUID.randomUUID(); a.sessionId = sessionId; a.questionId = questionId;
        a.selectedOptions = new String[0]; a.isUnanswered = true; a.submittedAt = Instant.now();
        return a;
    }

    public UUID     getQuestionId()       { return questionId; }
    public String[] getSelectedOptions()  { return selectedOptions; }
    public boolean  isUnanswered()        { return isUnanswered; }
}
```

### 10.4 `ExamSession.java` — `session/domain/` — Aggregate Root (Rich)

```java
@Entity @Table(name = "exam_sessions")
public class ExamSession {

    @Id                  private UUID          id;
                         private UUID          institutionId;
                         private UUID          examId;
                         private UUID          candidateId;
    @Enumerated(STRING)  private SessionStatus status;
                         private Long          questionSeed;
                         private int           currentQuestionIdx;
    @Embedded            private SessionTimer  timer;
                         private int           recoveryAttemptsUsed;
    @Enumerated(STRING)  private SubmitReason  submitReason;
                         private Instant       startedAt;
                         private Instant       completedAt;
                         private Instant       disconnectedAt;
                         private String        ipAddress;
                         private String        userAgent;
                         private Instant       createdAt;
                         private Instant       updatedAt;

    // Pending answers collected during this request — drained by application service
    @Transient private final List<CandidateAnswer> pendingAnswers = new ArrayList<>();

    // ── Factory ──────────────────────────────────────────────────
    public static ExamSession begin(UUID institutionId, UUID examId, UUID candidateId,
                                     long umbrellaDurationMs, boolean randomize,
                                     String ip, String ua, long nowMs) {
        var s = new ExamSession();
        s.id                  = UUID.randomUUID();
        s.institutionId       = institutionId;
        s.examId              = examId;
        s.candidateId         = candidateId;
        s.status              = SessionStatus.IN_PROGRESS;
        s.questionSeed        = randomize ? ThreadLocalRandom.current().nextLong() : null;
        s.currentQuestionIdx  = 0;
        s.timer               = new SessionTimer(umbrellaDurationMs, nowMs);
        s.recoveryAttemptsUsed = 0;
        s.startedAt           = Instant.ofEpochMilli(nowMs);
        s.ipAddress           = ip;
        s.userAgent           = ua;
        s.createdAt           = s.startedAt;
        s.updatedAt           = s.startedAt;
        return s;
    }

    // ── Submit Answer (HOT PATH) ──────────────────────────────────
    public AnswerRecord submitAnswer(UUID questionId, List<String> options,
                                      int timeTakenMs, long nowMs, boolean examIsPaused) {
        assertInProgress("submitAnswer");
        if (examIsPaused)             throw new BusinessRuleException("EXAM_PAUSED");
        if (timer.isExpired(nowMs))   throw new BusinessRuleException("UMBRELLA_TIMER_EXPIRED");

        long remaining = timer.computeRemaining(nowMs);
        var  answer    = CandidateAnswer.answered(id, questionId, options, timeTakenMs);
        pendingAnswers.add(answer);

        // Snapshot remaining into timer so reconnect always has accurate value
        timer = timer.snapshotAt(nowMs);
        currentQuestionIdx++;
        updatedAt = Instant.ofEpochMilli(nowMs);

        return new AnswerRecord(answer, remaining, currentQuestionIdx);
    }

    // ── Auto-submit (timer expired / force-close / last question) ─
    public void autoSubmit(List<UUID> allQuestionIds, SubmitReason reason, long nowMs) {
        if (status == SessionStatus.COMPLETED) return; // idempotent

        Set<UUID> answered = pendingAnswers.stream()
            .map(a -> a.questionId).collect(Collectors.toSet());
        allQuestionIds.stream()
            .filter(qid -> !answered.contains(qid))
            .map(qid -> CandidateAnswer.unanswered(id, qid))
            .forEach(pendingAnswers::add);

        status        = SessionStatus.COMPLETED;
        completedAt   = Instant.ofEpochMilli(nowMs);
        submitReason  = reason;
        updatedAt     = completedAt;
    }

    // ── Disconnect ────────────────────────────────────────────────
    public void disconnect(long nowMs) {
        assertInProgress("disconnect");
        timer          = timer.snapshotAt(nowMs);  // persist remaining time
        status         = SessionStatus.DISCONNECTED;
        disconnectedAt = Instant.ofEpochMilli(nowMs);
        updatedAt      = disconnectedAt;
    }

    // ── Self-Reconnect (within grace window) ─────────────────────
    public long reconnect(long nowMs) {
        if (status != SessionStatus.DISCONNECTED)
            throw new BusinessRuleException("SESSION_NOT_DISCONNECTED");

        long elapsedSinceDisconnect = nowMs - disconnectedAt.toEpochMilli();
        long newRemaining = timer.umbrellaRemainingMs() - elapsedSinceDisconnect;
        if (newRemaining <= 0) throw new BusinessRuleException("UMBRELLA_TIMER_EXPIRED");

        // Build a new timer: snapshot the new remaining, set startedAt = now
        timer          = new SessionTimer(newRemaining, nowMs);
        status         = SessionStatus.IN_PROGRESS;
        disconnectedAt = null;
        updatedAt      = Instant.ofEpochMilli(nowMs);
        return newRemaining;
    }

    // ── Pause timer shift (called when exam resumes) ──────────────
    public void applyPauseShift(long pauseElapsedMs) {
        timer     = timer.shiftForResume(pauseElapsedMs);
        updatedAt = Instant.now();
    }

    // ── Admin-approved recovery ───────────────────────────────────
    public void approveRecovery(UUID adminId, int maxAttempts) {
        if (status != SessionStatus.LOCKED)
            throw new BusinessRuleException("SESSION_NOT_LOCKED");
        if (recoveryAttemptsUsed >= maxAttempts)
            throw new BusinessRuleException("RECOVERY_ATTEMPTS_EXHAUSTED");
        recoveryAttemptsUsed++;
    }

    // ── Accessors ────────────────────────────────────────────────
    public UUID          getId()                  { return id; }
    public UUID          getExamId()              { return examId; }
    public UUID          getCandidateId()         { return candidateId; }
    public UUID          getInstitutionId()       { return institutionId; }
    public SessionStatus getStatus()              { return status; }
    public int           getCurrentQuestionIdx()  { return currentQuestionIdx; }
    public SessionTimer  getTimer()               { return timer; }
    public Long          getQuestionSeed()        { return questionSeed; }
    public int           getRecoveryAttemptsUsed(){ return recoveryAttemptsUsed; }
    public Instant       getDisconnectedAt()      { return disconnectedAt; }
    public Instant       getStartedAt()           { return startedAt; }
    public Instant       getCompletedAt()         { return completedAt; }
    public List<CandidateAnswer> drainPendingAnswers() {
        var copy = List.copyOf(pendingAnswers); pendingAnswers.clear(); return copy;
    }

    private void assertInProgress(String op) {
        if (status != SessionStatus.IN_PROGRESS)
            throw new BusinessRuleException("SESSION_NOT_ACTIVE",
                "Operation '" + op + "' requires IN_PROGRESS, was " + status);
    }
}
```

### 10.5 Outbound Ports — `session/domain/`

```java
public interface SessionRepository {
    ExamSession           save(ExamSession s);
    Optional<ExamSession> findById(UUID id);
    List<ExamSession>     findActiveByExamId(UUID examId); // IN_PROGRESS + DISCONNECTED
    List<ExamSession>     findByExamIdAndStatus(UUID examId, SessionStatus status);
}

public interface AnswerRepository {
    void       saveAll(List<CandidateAnswer> answers);   // bulk INSERT; never UPDATE
    List<UUID> findAnsweredQuestionIds(UUID sessionId);
    List<CandidateAnswer> findBySessionId(UUID sessionId);
}

public interface RecoveryRequestRepository {
    RecoveryRequest           save(RecoveryRequest r);
    Optional<RecoveryRequest> findByTokenHash(String hash);
    List<RecoveryRequest>     findPendingByExamId(UUID examId);
}

// Redis hot state — not the DB source of truth
public interface SessionStateStore {
    void                    save(UUID candidateId, UUID examId, SessionRedisState state, long ttlSecs);
    Optional<SessionRedisState> find(UUID candidateId, UUID examId);
    void                    updateIndex(UUID candidateId, UUID examId, int index);
    void                    updateTimer(UUID candidateId, UUID examId, long remainingMs);
    void                    shiftStartedAt(UUID candidateId, UUID examId, long elapsedMs);
    void                    setTtl(UUID candidateId, UUID examId, long seconds);
    void                    delete(UUID candidateId, UUID examId);
    boolean                 exists(UUID candidateId, UUID examId);
}

// ACL — session domain never calls exam/candidate/question repositories directly
public interface ExamStatePort {
    ExamState     getCurrentState(UUID examId);
    ExamConfig    getConfig(UUID examId);
    void          requireLive(UUID examId);
    Optional<Long> getPausedAt(UUID examId);
}

public interface CandidatePort {
    ExamCandidate verifyAndGet(String inviteToken, String email, UUID examId);
}

public interface QuestionPort {
    QuestionForCandidate getForCandidate(UUID examId, int idx, Long seed, boolean shuffle);
    List<UUID>           getAllActiveIds(UUID examId);
    int                  countActive(UUID examId);
}
```

### 10.6 `SessionApplicationService.java` — `session/application/`

```java
@Service @Transactional
public class SessionApplicationService
        implements StartExamUseCase, SubmitAnswerUseCase, ReconnectUseCase,
                   ApproveRecoveryUseCase, AutoSubmitAllUseCase {

    // All injected through constructor; all are port interfaces, never concrete adapters
    private final SessionRepository         sessionRepository;
    private final AnswerRepository          answerRepository;
    private final RecoveryRequestRepository recoveryRequestRepository;
    private final SessionStateStore         sessionStateStore;
    private final ExamStatePort             examStatePort;
    private final CandidatePort             candidatePort;
    private final QuestionPort              questionPort;
    private final JwtPort                   jwtPort;
    private final JobQueue                  jobQueue;
    private final AppClock                  clock;

    // ── START EXAM ────────────────────────────────────────────────
    public StartSessionResponse start(StartExamCommand cmd) {
        // ACL calls — through ports, not direct repository access
        ExamCandidate candidate = candidatePort.verifyAndGet(
            cmd.inviteToken(), cmd.email(), cmd.examId());
        examStatePort.requireLive(candidate.getExamId());
        ExamConfig config = examStatePort.getConfig(candidate.getExamId());

        // Invalidate any stale Redis session (one-session enforcement)
        sessionStateStore.delete(candidate.getId(), candidate.getExamId());

        long nowMs  = clock.nowEpochMs();
        var session = ExamSession.begin(
            candidate.getInstitutionId(), candidate.getExamId(), candidate.getId(),
            (long) config.umbrellaDurationSecs() * 1000,
            config.randomizeQuestions(), cmd.ipAddress(), cmd.userAgent(), nowMs);

        // Persist to DB (source of truth)
        sessionRepository.save(session);
        // Mirror to Redis (hot-path cache)
        sessionStateStore.save(candidate.getId(), candidate.getExamId(),
            SessionRedisState.from(session), config.umbrellaDurationSecs());

        // Async activity log — never blocks response
        jobQueue.enqueue(JobQueue.JobType.COMPUTE_RESULTS, /* reuse stream */ Map.of(
            "jobType", "LOG_ACTIVITY_EVENT", "eventType", "EXAM_STARTED",
            "sessionId", session.getId().toString()
        ));

        var firstQ = questionPort.getForCandidate(
            session.getExamId(), 0, session.getQuestionSeed(), config.randomizeOptions());
        String token = jwtPort.generateCandidateToken(
            candidate.getId(), session.getExamId(), session.getId(),
            candidate.getInstitutionId());

        return new StartSessionResponse(session.getId(), token, firstQ,
            session.getTimer().umbrellaRemainingMs(), config.defaultQuestionSecs());
    }

    // ── SUBMIT ANSWER (HOT PATH) ──────────────────────────────────
    public SubmitAnswerResponse submit(UUID sessionId, SubmitAnswerCommand cmd,
                                        AuthPrincipal principal) {
        UUID candidateId = principal.subjectId();
        UUID examId      = principal.examId();

        // Read Redis + exam state in parallel — Java 25 Structured Concurrency
        SessionRedisState redisState;
        ExamState         examState;
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            var rt = scope.fork(() -> sessionStateStore.find(candidateId, examId)
                .orElseThrow(() -> new BusinessRuleException("SESSION_NOT_FOUND")));
            var et = scope.fork(() -> examStatePort.getCurrentState(examId));
            scope.join().throwIfFailed();
            redisState = rt.get();
            examState  = et.get();
        }

        // Load DB aggregate — needed to call behavior and for answer persistence
        var session = sessionRepository.findById(sessionId)
            .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));

        // All validation + state mutation happens inside the aggregate
        var record = session.submitAnswer(cmd.questionId(), cmd.selectedOptions(),
            cmd.timeTakenMs(), clock.nowEpochMs(), examState == ExamState.PAUSED);

        // Durable persist (synchronous — zero data loss, PRD §4.4)
        sessionRepository.save(session);
        answerRepository.saveAll(session.drainPendingAnswers()); // INSERT ... ON CONFLICT DO NOTHING

        // Update Redis fast state
        sessionStateStore.updateIndex(candidateId, examId, session.getCurrentQuestionIdx());
        sessionStateStore.updateTimer(candidateId, examId, record.remainingMs());

        // Async log (fire-and-forget — never blocks)
        jobQueue.enqueue(JobQueue.JobType.COMPUTE_RESULTS, Map.of(
            "jobType", "LOG_ACTIVITY_EVENT", "eventType", "ANSWER_SUBMITTED",
            "sessionId", sessionId.toString(), "questionId", cmd.questionId().toString()
        ));

        // Last question?
        int total = questionPort.countActive(examId);
        if (record.nextQuestionIdx() >= total) {
            triggerAutoSubmit(session, examId, SubmitReason.CANDIDATE);
            return new SubmitAnswerResponse(null, record.remainingMs(), true);
        }
        ExamConfig config = examStatePort.getConfig(examId);
        var nextQ = questionPort.getForCandidate(examId, record.nextQuestionIdx(),
            session.getQuestionSeed(), config.randomizeOptions());
        return new SubmitAnswerResponse(nextQ, record.remainingMs(), false);
    }

    // ── RECONNECT ────────────────────────────────────────────────
    public StartSessionResponse reconnect(UUID sessionId, AuthPrincipal principal) {
        var session = sessionRepository.findById(sessionId)
            .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));

        // Grace window: Redis key must still exist
        if (!sessionStateStore.exists(session.getCandidateId(), session.getExamId()))
            throw new BusinessRuleException("GRACE_WINDOW_EXPIRED");

        long remaining = session.reconnect(clock.nowEpochMs()); // aggregate validates
        sessionRepository.save(session);

        ExamConfig config = examStatePort.getConfig(session.getExamId());
        sessionStateStore.save(session.getCandidateId(), session.getExamId(),
            SessionRedisState.from(session), config.umbrellaDurationSecs());

        String token = jwtPort.generateCandidateToken(session.getCandidateId(),
            session.getExamId(), session.getId(), session.getInstitutionId());
        var currentQ = questionPort.getForCandidate(session.getExamId(),
            session.getCurrentQuestionIdx(), session.getQuestionSeed(),
            config.randomizeOptions());

        return new StartSessionResponse(session.getId(), token, currentQ,
            remaining, config.defaultQuestionSecs());
    }

    // ── APPROVE RECOVERY ─────────────────────────────────────────
    public void approve(UUID sessionId, UUID adminId) {
        var session = sessionRepository.findById(sessionId)
            .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));
        ExamConfig config = examStatePort.getConfig(session.getExamId());

        String rawToken = UUID.randomUUID().toString();
        session.approveRecovery(adminId, config.maxRecoveryAttempts()); // validates in aggregate

        var recovery = RecoveryRequest.approve(sessionId, adminId, rawToken,
                                                session.getRecoveryAttemptsUsed());
        sessionRepository.save(session);
        recoveryRequestRepository.save(recovery);

        // Explicit job enqueue — no domain event needed
        jobQueue.enqueue(JobQueue.JobType.SEND_RECOVERY_EMAIL, Map.of(
            "sessionId", sessionId.toString(), "rawToken", rawToken,
            "examId", session.getExamId().toString()
        ));
    }

    // ── SHIFT TIMERS (called by ExamApplicationService on exam resume) ──
    // Implements AutoSubmitAllUseCase.shiftTimers()
    public void shiftTimers(UUID examId, long pauseElapsedMs) {
        sessionRepository.findActiveByExamId(examId).forEach(s -> {
            s.applyPauseShift(pauseElapsedMs);
            sessionRepository.save(s);
            sessionStateStore.shiftStartedAt(s.getCandidateId(), s.getExamId(), pauseElapsedMs);
        });
    }

    // ── AUTO-SUBMIT ALL (called by ExamApplicationService on force-close) ──
    public void autoSubmitAll(UUID examId) {
        List<UUID> allIds = questionPort.getAllActiveIds(examId);
        sessionRepository.findActiveByExamId(examId)
            .forEach(s -> triggerAutoSubmit(s, examId, SubmitReason.FORCE_CLOSE));
    }

    private void triggerAutoSubmit(ExamSession session, UUID examId, SubmitReason reason) {
        List<UUID> allIds = questionPort.getAllActiveIds(examId);
        session.autoSubmit(allIds, reason, clock.nowEpochMs());
        sessionRepository.save(session);
        answerRepository.saveAll(session.drainPendingAnswers());
        sessionStateStore.delete(session.getCandidateId(), session.getExamId());
    }
}
```

### 10.7 Infra — `session/infra/`

```java
// REST adapter
@RestController @RequestMapping("/api/v1/sessions")
public class SessionController {
    @PostMapping("/verify")           // token + email verify (no auth)
    @PostMapping("/start")            // start exam (no auth)
    @PostMapping("/{id}/answers")     // HOT PATH — @RequiresRole(CANDIDATE)
    @PostMapping("/{id}/auto-submit") // @RequiresRole(CANDIDATE)
    @GetMapping("/{id}/status")       // @RequiresRole(CANDIDATE)
    @PostMapping("/{id}/reconnect")   // @RequiresRole(CANDIDATE)
}

// ACL adapters — wiring session domain ports to other bounded contexts
@Component
public class ExamStateAclAdapter implements ExamStatePort {
    private final GetExamUseCase  getExamUseCase;
    private final ExamStateCache  examStateCache;
    // Delegates to exam's application service and Redis cache
}

@Component
public class CandidateAclAdapter implements CandidatePort {
    private final CandidateApplicationService candidateAppService;
    // Calls candidateAppService.verifyAndGet(token, email, examId)
}

@Component
public class QuestionAclAdapter implements QuestionPort {
    private final QuestionApplicationService questionAppService;
    // Calls questionAppService for candidate-safe question reads
}

// @Configuration: wires all session ports
@Configuration
public class SessionConfig {
    @Bean public SessionRepository sessionRepository(SessionJpaRepository jpa) { ... }
    @Bean public AnswerRepository answerRepository(AnswerJpaRepository jpa) { ... }
    @Bean public SessionStateStore sessionStateStore(StringRedisTemplate redis) { ... }
    @Bean public ExamStatePort examStatePort(GetExamUseCase exam, ExamStateCache cache) { ... }
    @Bean public CandidatePort candidatePort(CandidateApplicationService cs) { ... }
    @Bean public QuestionPort questionPort(QuestionApplicationService qs) { ... }
}
```

---

## 11. Bounded Context: `proctoring`

**Maps to:** PRD §3.8

### 11.1 `ActivityEvent.java` — `proctoring/domain/` — Entity (Immutable)

```java
@Entity @Table(name = "exam_activity_log")
public class ActivityEvent {
    @Id @GeneratedValue(strategy = SEQUENCE, generator = "activity_seq")
    Long    id;              // BIGSERIAL — not UUID; sequential for high-volume inserts
    UUID    institutionId;
    UUID    examId;
    UUID    sessionId;
    UUID    actorId;
    @Enumerated(STRING) ActorType  actorType;
    @Enumerated(STRING) EventType  eventType;
    @Column(columnDefinition = "jsonb")
    @Type(JsonType.class)
    Map<String, Object> eventData;
    Instant occurredAt;

    public static ActivityEvent of(UUID institutionId, UUID examId, UUID sessionId,
                                    UUID actorId, ActorType actorType,
                                    EventType eventType, Map<String, Object> data) {
        var e         = new ActivityEvent();
        e.institutionId = institutionId; e.examId = examId; e.sessionId = sessionId;
        e.actorId       = actorId;       e.actorType = actorType; e.eventType = eventType;
        e.eventData     = Map.copyOf(data); e.occurredAt = Instant.now();
        return e;
    }
    // No setters — immutable after construction
}
```

### 11.2 `ActivityLogRepository.java` — `proctoring/domain/` — Outbound Port (Append-Only)

```java
// The interface itself enforces immutability: only append() is declared.
// The JPA adapter has no delete or update methods.
public interface ActivityLogRepository {
    void append(ActivityEvent event);
    // No save(), no deleteById(), no update*() — intentionally absent
}
```

### 11.3 `ProctoringApplicationService.java` — `proctoring/application/`

```java
@Service
public class ProctoringApplicationService implements LogProctoringEventUseCase {

    // Candidate-sent events (fullscreen, tab switch, devtools) → async via job queue
    // Never blocks the hot path
    public void log(LogEventCommand cmd, AuthPrincipal principal) {
        jobQueue.enqueue(JobQueue.JobType.COMPUTE_RESULTS, Map.of(  // uses result stream
            "jobType", "LOG_ACTIVITY_EVENT",
            "eventType", cmd.eventType().name(),
            "sessionId", principal.sessionId().toString(),
            "eventData", objectMapper.writeValueAsString(cmd.eventData())
        ));
    }

    // Synchronous append — for critical events (exam start, auto-submit)
    // Called explicitly by SessionApplicationService when durability matters
    public void appendSync(UUID institutionId, UUID examId, UUID sessionId,
                            UUID actorId, ActorType actorType, EventType type,
                            Map<String, Object> data) {
        activityLogRepository.append(
            ActivityEvent.of(institutionId, examId, sessionId, actorId, actorType, type, data));
    }
}
```

---

## 12. Bounded Context: `result`

**Maps to:** PRD §3.10

### 12.1 `Score.java` — `result/domain/` — Value Object

```java
@Embeddable
public record Score(BigDecimal total, BigDecimal maxPossible, BigDecimal percentage) {
    public static Score compute(BigDecimal total, BigDecimal max) {
        BigDecimal pct = max.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
            : total.divide(max, 2, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100));
        return new Score(total, max, pct);
    }
}
```

### 12.2 `ExamResult.java` — `result/domain/` — Aggregate Root (Scoring Inside)

```java
// Computation root — not a JPA entity; produces CandidateResult entities
public class ExamResult {

    private final UUID           examId;
    private final UUID           institutionId;
    private final ExamConfig     config;
    private final List<Question> questions;

    public static ExamResult forExam(UUID examId, UUID institutionId,
                                      ExamConfig config, List<Question> questions) {
        return new ExamResult(examId, institutionId, config, questions);
    }

    // Score a single candidate session — all MCQ_MULTI / single / true-false logic here
    public CandidateResult score(ExamSession session, List<CandidateAnswer> answers) {
        BigDecimal maxScore  = questions.stream()
            .map(q -> q.maxScore(config.marksPerCorrect()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal total = BigDecimal.ZERO;
        int correct = 0, incorrect = 0, unanswered = 0;

        for (Question q : questions) {
            CandidateAnswer ans = answers.stream()
                .filter(a -> a.getQuestionId().equals(q.getId())).findFirst()
                .orElse(CandidateAnswer.unanswered(session.getId(), q.getId()));

            BigDecimal pts = q.scoreAnswer(
                Arrays.asList(ans.getSelectedOptions()), config.marksPerCorrect());
            total = total.add(pts);

            if      (ans.isUnanswered())         unanswered++;
            else if (pts.compareTo(BigDecimal.ZERO) > 0) correct++;
            else                                 incorrect++;
        }

        long secs = (session.getStartedAt() != null && session.getCompletedAt() != null)
            ? Duration.between(session.getStartedAt(), session.getCompletedAt()).toSeconds() : 0;

        var r = new CandidateResult();
        r.id = UUID.randomUUID(); r.institutionId = institutionId;
        r.examId = examId; r.sessionId = session.getId();
        r.candidateId = session.getCandidateId();
        r.score       = Score.compute(total, maxScore);
        r.breakdown   = new ScoreBreakdown(correct, incorrect, unanswered);
        r.timeTakenSecs = (int) secs; r.computedAt = Instant.now();
        return r;
    }

    public ExamSummary summarise(List<CandidateResult> results, int totalRegistered) {
        return ExamSummary.compute(examId, results, totalRegistered);
    }
}
```

### 12.3 Outbound Ports — `result/domain/`

```java
public interface ResultRepository {
    void                    saveAll(List<CandidateResult> results);
    void                    saveSummary(ExamSummary summary);
    Optional<CandidateResult> findBySessionId(UUID sessionId);
    List<CandidateResult>   findByExamId(UUID examId);
}

// ACL: result domain reads session data without touching session's repository directly
public interface SessionAnswerPort {
    List<ExamSession>     getCompletedSessions(UUID examId);
    List<CandidateAnswer> getAnswers(UUID sessionId);
    int                   getRegisteredCandidateCount(UUID examId);
}

public interface ReportStorage {
    String store(byte[] content, String filename, String contentType);  // returns S3 key
    String presignedUrl(String key, Duration expiry);
}
```

### 12.4 `ResultApplicationService.java` — `result/application/`

```java
@Service @Transactional
public class ResultApplicationService
        implements ComputeResultsUseCase, GetCandidateResultUseCase, GetReportUseCase {

    // Triggered by Redis Streams job worker after exam completes
    public void compute(UUID examId) {
        // Load questions via QuestionPort (ACL)
        List<Question> questions = questionPort.getAllActive(examId);
        ExamConfig     config    = examStatePort.getConfig(examId);
        var            examResult = ExamResult.forExam(examId, TenantContext.require(),
                                                        config, questions);

        List<ExamSession>    sessions  = sessionAnswerPort.getCompletedSessions(examId);
        List<CandidateResult> results  = new ArrayList<>();

        for (ExamSession session : sessions) {
            List<CandidateAnswer> answers = sessionAnswerPort.getAnswers(session.getId());
            results.add(examResult.score(session, answers));
        }

        resultRepository.saveAll(results);

        int totalRegistered = sessionAnswerPort.getRegisteredCandidateCount(examId);
        resultRepository.saveSummary(examResult.summarise(results, totalRegistered));
    }

    public CandidateResultResponse getForSession(UUID sessionId) {
        var result = resultRepository.findBySessionId(sessionId)
            .orElseThrow(() -> new BusinessRuleException("RESULT_NOT_YET_COMPUTED"));
        // If showCorrectAnswers enabled: fetch answers + correct options for review
        return CandidateResultResponse.from(result);
    }
}
```

---

## 13. Bounded Context: `notification`

**Maps to:** PRD §3.3.2, §3.3.3, §3.4.1, §3.9.4

### 13.1 `EmailGateway.java` — `notification/domain/` — Outbound Port

```java
public interface EmailGateway {
    void send(EmailJob job);
}

public record EmailJob(
    String              to,
    String              subject,
    EmailType           type,
    Map<String, Object> variables  // Thymeleaf template variables
) {}
```

### 13.2 `NotificationWorker.java` — `notification/infra/` — Redis Streams Consumer

```java
@Component
public class NotificationWorker {

    @RedisStreamListener(stream = "chalknboard:jobs:notifications",
                          group  = "cnb-notification-consumers")
    public void process(MapRecord<String, String, String> msg) {
        switch (JobQueue.JobType.valueOf(msg.getValue().get("jobType"))) {
            case SEND_INVITATION_BATCH -> sendInvitationBatch(msg.getValue().get("examId"));
            case SEND_REMINDER_BATCH   -> sendReminderBatch(msg.getValue().get("examId"));
            case SEND_RECOVERY_EMAIL   -> sendRecoveryEmail(msg.getValue());
            case SEND_PASSWORD_RESET   -> sendPasswordReset(msg.getValue());
        }
        // ACK on success — at-least-once delivery
        redisTemplate.opsForStream().acknowledge(
            "chalknboard:jobs:notifications", "cnb-notification-consumers", msg.getId());
    }

    private void sendInvitationBatch(String examId) {
        // Load candidates without inviteSentAt via CandidatePort
        // Generate invite tokens (if not yet assigned) → EmailGateway.send(invitation)
        // Per-candidate idempotency: skip if candidate.inviteSentAt IS NOT NULL
    }
}
```

---

## 14. Async Job Queue Design

### 14.1 Stream Key → Worker Mapping

| Stream Key | Consumer Group | Worker | Handles |
|---|---|---|---|
| `chalknboard:jobs:notifications` | `cnb-notification-consumers` | `NotificationWorker` | SEND_INVITATION_BATCH, SEND_REMINDER_BATCH, SEND_RECOVERY_EMAIL, SEND_PASSWORD_RESET |
| `chalknboard:jobs:results` | `cnb-result-consumers` | `ResultWorker` | COMPUTE_RESULTS, LOG_ACTIVITY_EVENT |
| `chalknboard:jobs:reports` | `cnb-report-consumers` | `ReportWorker` | GENERATE_REPORT_CSV, GENERATE_REPORT_PDF, UPLOAD_REPORT_TO_S3 |

### 14.2 Job Payload Schemas

```json
{ "jobType": "SEND_INVITATION_BATCH", "examId": "uuid" }
{ "jobType": "SEND_RECOVERY_EMAIL", "sessionId": "uuid", "rawToken": "...", "examId": "uuid" }
{ "jobType": "SEND_PASSWORD_RESET", "userId": "uuid", "rawToken": "..." }
{ "jobType": "LOG_ACTIVITY_EVENT", "sessionId": "uuid", "eventType": "ANSWER_SUBMITTED",
  "eventData": "{}", "occurredAt": "1728632400000" }
{ "jobType": "COMPUTE_RESULTS", "examId": "uuid" }
{ "jobType": "GENERATE_REPORT_CSV", "examId": "uuid", "reportType": "RANK_LIST", "jobId": "uuid" }
```

### 14.3 Idempotency

| Job | Key | Strategy |
|---|---|---|
| COMPUTE_RESULTS | `result:lock:{examId}` | Redis SETNX before processing |
| SEND_INVITATION_BATCH | per candidate: `invite_sent_at IS NOT NULL` | DB check per candidate |
| GENERATE_REPORT_* | `report:lock:{jobId}` | Redis SETNX |
| LOG_ACTIVITY_EVENT | none | Immutable append; duplicates harmless |

---

## 15. Frontend — Component & State Architecture

### 15.1 Route Group: `(admin)` — SSR

```
app/(admin)/
├── layout.tsx               ← AdminAuthGuard + TenantProvider
├── login/page.tsx           ← LoginForm (POST /api/v1/auth/login)
├── dashboard/page.tsx       ← Server Component; exam list
└── exams/
    ├── new/page.tsx         ← ExamCreateWizard (multi-step Client Component)
    │   ├── Step 1: BasicDetails.tsx
    │   ├── Step 2: ScheduleTimer.tsx
    │   ├── Step 3: ScoringSettings.tsx
    │   ├── Step 4: ExamOptions.tsx
    │   └── Step 5: ReviewPublish.tsx
    └── [examId]/
        ├── page.tsx         ← ExamControlPanel (Publish/Pause/Resume/Force-Close)
        ├── questions/       ← QuestionManager + CsvImportButton
        ├── candidates/      ← CandidateManager + CsvUploadCard
        ├── recovery/        ← RecoveryQueue (polls /recovery-requests every 30s)
        └── reports/
            ├── summary/     ← ExamSummaryReport + ExportButtons
            ├── ranklist/    ← RankListReport (paginated, sortable)
            └── questions/   ← QuestionAnalysisReport
```

### 15.2 Route Group: `(exam)` — CSR Heavy

```
app/(exam)/
├── layout.tsx                ← MobileBlockGuard
├── login/page.tsx            ← ExamLoginForm (reads ?token= from URL)
├── instructions/page.tsx     ← BrowserCompatibilityCheck + AcknowledgeCheckbox
├── active/page.tsx           ← ExamInterface (CSR only)
│   ├── ExamHeader.tsx        ← UmbrellaTimer (useExamTimer) + QuestionProgress
│   ├── QuestionCard.tsx      ← DOMPurify + MCQSingle/Multi/TrueFalse options
│   ├── QuestionTimer.tsx     ← client-only per-question countdown
│   ├── SubmitNextButton.tsx  ← POST /api/v1/sessions/{id}/answers
│   ├── FullscreenEnforcer.tsx← fullscreenchange → BlockingOverlay + POST /events
│   ├── ProctoringEventEmitter.tsx ← visibilitychange, contextmenu, copy/paste, devtools
│   └── ExamPauseOverlay.tsx  ← shown on EXAM_PAUSED error
└── results/page.tsx          ← ScoreSummaryCard + QuestionReview
```

### 15.3 Custom Hooks

```typescript
// hooks/useExamTimer.ts — server-authoritative
function useExamTimer(initialRemainingMs: number) {
  const [remaining, setRemaining] = useState(initialRemainingMs);
  useEffect(() => {
    const id = setInterval(() => setRemaining(r => Math.max(0, r - 1000)), 1000);
    return () => clearInterval(id);
  }, []);
  const syncFromServer = useCallback((ms: number) => setRemaining(ms), []);
  return { remaining, syncFromServer };
}

// hooks/useSubmitAnswer.ts
// On success: syncFromServer(umbrellaTimerRemainingMs)
// On UMBRELLA_TIMER_EXPIRED: redirect to /exam/results
// On EXAM_PAUSED: show PauseOverlay

// hooks/useFullscreenEnforcer.ts
// fullscreenchange → POST /events (FULLSCREEN_EXITED with count)
// BlockingOverlay until fullscreen restored

// hooks/useProctoringEvents.ts
// visibilitychange, contextmenu suppress, copy/cut/paste suppress, devtools detect
// All fire POST /api/v1/sessions/{id}/events (fire-and-forget; errors ignored)
```

### 15.4 BFF Token Refresh (`app/api/auth/refresh/route.ts`)

```typescript
// ONLY Next.js API route — keeps refresh token in HTTP-only cookie, never in browser JS
export async function POST(request: NextRequest) {
  const refresh = cookies().get('refresh_token')?.value;
  if (!refresh) return NextResponse.json({ error: 'NO_REFRESH_TOKEN' }, { status: 401 });

  const res = await fetch(`${process.env.API_BASE_URL}/api/v1/auth/refresh`, {
    method: 'POST', headers: { Authorization: `Bearer ${refresh}` }
  });
  if (!res.ok) {
    const r = NextResponse.json({ error: 'REFRESH_FAILED' }, { status: 401 });
    r.cookies.delete('refresh_token');
    return r;
  }
  const data = await res.json();
  const r = NextResponse.json({ accessToken: data.accessToken });
  r.cookies.set('refresh_token', data.refreshToken,
    { httpOnly: true, secure: true, sameSite: 'strict', maxAge: 604800 });
  return r;
}
```

---

## 16. API Contract Catalogue

### Auth

| Method | Path | Auth | Response |
|---|---|---|---|
| POST | `/api/v1/auth/login` | None | `LoginResponse` + Set-Cookie |
| POST | `/api/v1/auth/refresh` | Cookie | `LoginResponse` + rotated cookie |
| POST | `/api/v1/auth/logout` | Bearer | 204 |
| POST | `/api/v1/auth/request-password-reset` | None | 202 |
| POST | `/api/v1/auth/reset-password` | None | 200 |

### Exams (Admin)

| Method | Path | Auth | Response |
|---|---|---|---|
| GET | `/api/v1/exams` | Admin | `Page<ExamResponse>` |
| POST | `/api/v1/exams` | Admin | `ExamResponse` 201 |
| GET | `/api/v1/exams/{id}` | Admin | `ExamResponse` |
| PUT | `/api/v1/exams/{id}` | Admin | `ExamResponse` |
| POST | `/api/v1/exams/{id}/publish` | Admin | `ExamResponse` |
| POST | `/api/v1/exams/{id}/pause` | Admin | 200 |
| POST | `/api/v1/exams/{id}/resume` | Admin | 200 |
| POST | `/api/v1/exams/{id}/force-close` | Admin | 200 |
| POST | `/api/v1/exams/{id}/archive` | Admin | 200 |

### Questions (Admin)

| Method | Path | Auth | Response |
|---|---|---|---|
| GET | `/api/v1/exams/{examId}/questions` | Admin | `List<QuestionResponse>` |
| POST | `/api/v1/exams/{examId}/questions` | Admin | 201 |
| PUT | `/api/v1/exams/{examId}/questions/{id}` | Admin | 200 |
| DELETE | `/api/v1/exams/{examId}/questions/{id}` | Admin | 204 |
| POST | `/api/v1/exams/{examId}/questions/import` | Admin | `CsvImportResult` |
| GET | `/api/v1/exams/{examId}/questions/template` | Admin | CSV file |

### Candidates (Admin)

| Method | Path | Auth | Response |
|---|---|---|---|
| GET | `/api/v1/exams/{examId}/candidates` | Admin | `Page<CandidateResponse>` |
| POST | `/api/v1/exams/{examId}/candidates` | Admin | 201 |
| DELETE | `/api/v1/exams/{examId}/candidates/{id}` | Admin | 204 |
| POST | `/api/v1/exams/{examId}/candidates/upload` | Admin | `CsvUploadResult` |

### Sessions (Candidate)

| Method | Path | Auth | Response |
|---|---|---|---|
| POST | `/api/v1/sessions/verify` | None | `VerifySessionResponse` |
| POST | `/api/v1/sessions/start` | None | `StartSessionResponse` |
| POST | `/api/v1/sessions/{id}/answers` | Candidate | `SubmitAnswerResponse` |
| POST | `/api/v1/sessions/{id}/auto-submit` | Candidate | 200 |
| GET | `/api/v1/sessions/{id}/status` | Candidate | `SessionStatusResponse` |
| POST | `/api/v1/sessions/{id}/reconnect` | Candidate | `StartSessionResponse` |

### Recovery (Admin)

| Method | Path | Auth | Response |
|---|---|---|---|
| GET | `/api/v1/exams/{examId}/recovery-requests` | Admin | `List<RecoveryRequestResponse>` |
| POST | `/api/v1/sessions/{id}/approve-recovery` | Admin | 200 |

### Proctoring (Candidate)

| Method | Path | Auth | Response |
|---|---|---|---|
| POST | `/api/v1/sessions/{id}/events` | Candidate | 202 |

### Results & Reports

| Method | Path | Auth | Response |
|---|---|---|---|
| GET | `/api/v1/sessions/{sessionId}/result` | Candidate | `CandidateResultResponse` |
| GET | `/api/v1/exams/{examId}/reports/summary` | Admin | `ExamSummaryResponse` |
| GET | `/api/v1/exams/{examId}/reports/ranklist` | Admin | `Page<RankListEntry>` |
| GET | `/api/v1/exams/{examId}/reports/questions` | Admin | `List<QuestionAnalysisEntry>` |
| POST | `/api/v1/exams/{examId}/reports/export` | Admin | `{ jobId }` |
| GET | `/api/v1/exams/{examId}/reports/export/{jobId}` | Admin | `{ status, url }` |

### Health

| Method | Path | Response |
|---|---|---|
| GET | `/api/v1/health` | `{ status: "UP" }` — liveness |
| GET | `/api/v1/health/ready` | `{ status, db, redis }` — readiness |

---

## 17. Error Code Catalogue

| HTTP | Code | Trigger |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Bean validation failure |
| 400 | `CSV_PARSE_ERROR` | Malformed CSV |
| 401 | `INVALID_CREDENTIALS` | Wrong email/password |
| 401 | `TOKEN_EXPIRED` | Access token expired |
| 401 | `TOKEN_REVOKED` | jti in Redis revocation list |
| 401 | `INVALID_INVITE_TOKEN` | Invite token invalid/expired |
| 401 | `EMAIL_MISMATCH` | Candidate entered wrong email |
| 403 | `INSUFFICIENT_ROLE` | Role doesn't meet @RequiresRole |
| 403 | `CROSS_TENANT_ACCESS` | Token tid ≠ TenantContext |
| 404 | `TENANT_NOT_FOUND` | Unknown subdomain |
| 404 | `RESOURCE_NOT_FOUND` | Entity absent or wrong tenant |
| 409 | `DUPLICATE_CANDIDATE_EMAIL` | Email already registered for exam |
| 422 | `EXAM_NOT_IN_STATE_DRAFT` | Edit on non-DRAFT exam |
| 422 | `EXAM_HAS_NO_QUESTIONS` | Publish with zero questions |
| 422 | `EXAM_HAS_NO_CANDIDATES` | Publish with zero candidates |
| 422 | `EXAM_SCHEDULE_NOT_SET` | Publish without window dates |
| 422 | `EXAM_WINDOW_INVALID` | endAt ≤ startAt |
| 422 | `EXAM_WINDOW_IN_PAST` | windowStartAt is in the past |
| 422 | `INVALID_EXAM_STATE_TRANSITION` | Illegal state machine transition |
| 422 | `EXAM_NOT_IN_STATE_LIVE` | Candidate starts non-LIVE exam |
| 422 | `SESSION_NOT_FOUND` | Redis key expired or never started |
| 422 | `SESSION_NOT_ACTIVE` | Answer to non-IN_PROGRESS session |
| 422 | `EXAM_PAUSED` | Answer while exam is PAUSED |
| 422 | `UMBRELLA_TIMER_EXPIRED` | Timer ran out |
| 422 | `SESSION_NOT_DISCONNECTED` | Reconnect on non-DISCONNECTED session |
| 422 | `GRACE_WINDOW_EXPIRED` | Self-reconnect after grace window |
| 422 | `SESSION_NOT_LOCKED` | Recovery approval on non-LOCKED session |
| 422 | `RECOVERY_ATTEMPTS_EXHAUSTED` | No attempts remaining |
| 422 | `RECOVERY_TOKEN_INVALID` | Bad or already-used recovery token |
| 422 | `EXAM_WINDOW_CLOSED` | Recovery after window ended |
| 422 | `RESULT_NOT_YET_COMPUTED` | Candidate polls result before job finishes |
| 422 | `MCQ_SINGLE_NEEDS_ONE_CORRECT` | Question creation invariant |
| 422 | `MCQ_MULTI_NEEDS_TWO_CORRECT` | Question creation invariant |
| 422 | `TRUE_FALSE_INVALID` | Question creation invariant |
| 422 | `PASSWORD_TOO_SHORT` | Password < 8 chars |
| 422 | `CANDIDATE_ALREADY_REMOVED` | Remove already-removed candidate |
| 422 | `UMBRELLA_TOO_SHORT` | ExamConfig validation |
| 429 | `RATE_LIMIT_EXCEEDED` | Sliding window exceeded |
| 500 | `INTERNAL_ERROR` | Unhandled exception |

---

## 18. Decision Points — PRD & Architecture Mapping

### DP-A: Layer Placement of Config (`@Configuration` classes)

| | |
|---|---|
| **Rule** | All `@Configuration` and `@Bean` declarations live in `{context}/infra/` |
| **Why** | Config classes are the composition root — they wire port interfaces (domain) to adapter implementations (infra). That is an infrastructure concern. The domain declares the contract; the infrastructure fulfils it; the config is the assembly step. |
| **Pattern** | Each bounded context has its own `{Context}Config.java` in its `infra/` package. Shared infra (Redis, JPA, Security, CORS) lives in `shared/infra/config/`. |
| **Consequence** | Domain and application layers have zero `@Configuration`, zero `@Bean`. They are fully Spring-agnostic and unit-testable with plain Java `new`. |

---

### DP-B: No Domain Events in MVP1

| | |
|---|---|
| **Decision** | Cross-domain coordination via explicit use-case port calls and direct job queue enqueues. No `@EventListener` / `ApplicationEventPublisher` wiring between bounded contexts. |
| **Why** | Events create implicit call graphs. When `ExamApplicationService.forceClose()` calls `sessionAutoSubmitAll.autoSubmitAll(examId)` and then `jobQueue.enqueue(COMPUTE_RESULTS)`, a developer reading the code can trace the full flow in one method. With events, they must grep for every `@EventListener` on `ExamCompletedEvent` across the whole codebase. |
| **Trade-off** | `ExamApplicationService` now has a dependency on `AutoSubmitAllUseCase` (a session domain port). This is acceptable: it is an explicit, named dependency, not an implicit event subscription. |
| **MVP2 trigger** | Add domain events only if bounded contexts are split into separate deployable services, where in-process calls are no longer possible. |

---

### DP-C: Three Sub-Packages Per Bounded Context

| | |
|---|---|
| **Structure** | `{context}/domain/` · `{context}/application/` · `{context}/infra/` |
| **Max depth** | 3 levels: `session/domain/ExamSession.java` |
| **What this avoids** | `session/domain/model/`, `session/infrastructure/persistence/adapters/`, `session/adapter/in/web/` — unnecessary nesting that adds no information beyond naming conventions |
| **What naming conveys** | `*ApplicationService` = app layer. `*Controller`, `*JpaAdapter`, `*RedisAdapter`, `*Config` = infra layer. `*Repository`, `*Port` = domain (outbound port). `*UseCase` = application (inbound port). |

---

### DP-D: Rich Aggregates — Business Logic in Domain, Not Services

| | |
|---|---|
| **What moved into aggregates** | State machine: `Exam.transitionTo()`. Scoring: `Question.scoreAnswer()`, `Question.maxScore()`. Timer logic: `SessionTimer.computeRemaining()`, `.shiftForResume()`, `.snapshotAt()`. Session validation: `ExamSession.submitAnswer()`, `.disconnect()`, `.reconnect()`, `.approveRecovery()`. Password: `User.verifyPassword()`, `.resetPasswordWith()`. Candidate identity: `ExamCandidate.assertIdentity()`. |
| **What application services do** | Load aggregate from repository port → call behavior on aggregate → drain pending answers → persist → enqueue async jobs. Application services are thin orchestrators, not business logic containers. |
| **Test impact** | Every aggregate can be unit-tested as a plain Java object. `ExamSession.submitAnswer(...)` test needs zero Spring context, zero DB, zero Redis. |

---

### DP-E: ACL Ports for Cross-Domain Calls

| | |
|---|---|
| **Pattern** | Session domain defines `ExamStatePort`, `CandidatePort`, `QuestionPort` as outbound ports in `session/domain/`. ACL adapters in `session/infra/` implement these by calling the target bounded context's application service. |
| **Rule enforced** | `session` never imports from `exam/domain/`, `candidate/domain/`, or `question/domain/` directly. The port interface is the contract. The adapter in infra is the bridge. |
| **Future benefit** | If `question` is extracted to a separate service, only `QuestionAclAdapter` changes — it makes an HTTP call instead of an in-process call. `session/domain/` and `session/application/` are untouched. |

---

### DP-F through DP-R: (Unchanged)

All remaining decisions from v2.0 (RS256 JWT, opaque refresh token, synchronous answer persist, server-authoritative timer as value object, question served one at a time, `isCorrect` never sent to candidate, randomisation seed stored, grace window via Redis TTL, activity log append-only interface, `ON CONFLICT DO NOTHING` idempotency, one-session Redis lock, shared schema row-level tenancy, Redis Streams over Kafka, Next.js BFF for token refresh, `UserRole` extensible enum, `questions.exam_id` nullable from day 1, `BIGSERIAL` for activity log PK) remain valid. See v2.0 §18 DP-3 through DP-22 for their full rationale.

---

*End of LLD v3.0 — ChalkNBoard Online Assessment Platform*  
*Version 3.0 — 11 October 2026 — Clean Architecture Layers · No Domain Events · Config in Infra*  
*Author: Lead Engineer*  
*Built from: HLD_Architecture_MVP1.md, PRD_MVP1.md, LLD v1.0, LLD v2.0*  
*Next handoff: Sprint tickets — one ticket per bounded context, referencing DP letters + numbers*
