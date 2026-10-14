# Cross-Context Domain Handling

How the bounded contexts (`auth`, `tenant`, `exam`, `question`, `candidate`, `session`,
`result`, `notification`, `proctoring`, `shared`, `observability`) use each other's domains
without corrupting them. Read alongside `HLD_Architecture_MVP1.md` (module map) and
`LLD_Architecture_MVP1.md` (per-context detail).

## The rule

A context may only touch another context through its **published contracts** — never its
orchestrator service, repository, aggregate, or entities. Enforced by:

- **Package layout** — contracts live in exposed packages (`domain/ports`, `application`
  use-case interfaces/views, declared `domain` value types); implementations live in
  `application/internal` and `infra`, invisible to other modules.
- **`ModulithArchitectureTest`** — fails the build on module cycles and on any reference to
  a non-exposed package. Named interfaces (`ports`, `use-cases`, `domain`, `model`) declare
  each exposure point; `shared` is an explicitly OPEN kernel; `bootstrap` is excluded
  (composition root, not a domain module).
- **History:** the exam context once carried orchestration + read duties in one service,
  producing bean cycles papered over with `@Lazy`. The fix was the leaf read contract
  (`ExamQueryPort` over `ExamRepository`), not lazier wiring. If you need `@Lazy` to boot,
  the design is wrong — find the bidirectional edge and invert it.

## Mechanism 1 — Leaf read ports (for reads)

Narrow query interfaces implemented directly over the owning context's repository, depending
on nothing that depends back. Canonical example: `exam/domain/ports/in/ExamQueryPort`
(`statusForCurrentTenant`, `runtimeView`), implemented by `exam/infra/ExamQueryAdapter`
straight over `ExamRepository`.

Consumers: `question` (editability checks), `session` (state/config on the hot path),
`result` (scoring config, name resolution), `notification` (exam details for emails).

## Mechanism 2 — Consumer-owned ACL adapters (anti-corruption layer)

The adapter always lives in the **consuming** context's `infra` and implements the
consumer's **own** port, translating the foreign contract into local types at the boundary:

| Consumer port | Adapter | Foreign contract | Translation |
|---|---|---|---|
| `session`: `ExamStatePort` | `session/infra/ExamStateAclAdapter` | `ExamQueryPort`, `ExamStateCache` | `Status`/`ExamRuntimeConfig` → `ExamRunState`/`SessionExamConfig` |
| `session`: `CandidatePort` | `session/infra/CandidateAclAdapter` | `CandidateVerificationPort`, `CandidateNotificationUseCase` | view → `VerifiedCandidate`/`CandidateContact` |
| `session`: `QuestionPort` | `session/infra/QuestionAclAdapter` | `QuestionQueryUseCase` | → `SessionQuestion` |
| `result`: `ResultExamPort` | `result/infra/ResultExamAclAdapter` | `ExamQueryPort` | → `ResultExamConfig` |
| `notification`: `ExamDetailsPort` | `notification/infra/ExamDetailsAdapter` | `ExamQueryPort` | → `ExamDetails` |
| `exam`: `CandidateCountPort` | `exam/infra/CandidateCountAclAdapter` | `CandidateCountUseCase` | count passthrough |
| `question`: `ExamEditabilityPort` | `question/infra/ExamStatusAclAdapter` | `ExamQueryPort` | status → editable flag |

Direction rule: the **serving** module owns any adapter that exists to serve another
module (e.g. `question/infra/ExamQuestionCountAdapter` implements exam's
`QuestionCountPort`; `session/infra/ExamSessionLifecycleAdapter` implements exam's
`SessionLifecyclePort`). Reads flow down to a leaf, never back up into an orchestrator —
this is what keeps the module graph a DAG.

## Mechanism 3 — Inbound use-case interfaces (for behavior)

Where a cross-context need involves logic, contexts expose **interfaces**, never services:
`CandidateCountUseCase`, `CandidateNotificationUseCase`, `QuestionQueryUseCase`,
`AutoSubmitAllUseCase`, `JwtPort`, `CandidateVerificationPort`. Implementations sit behind
`application/internal`, unreachable across modules. (Callers inside the same module use them
normally; tests construct services directly since test sources mirror the packages.)

## Mechanism 4 — Views cross, aggregates don't

What travels between contexts is always a purpose-built DTO owned by one side:

- `ExamQueryPort.ExamRuntimeView` / `ExamRuntimeConfig` / `Status` (defined in the port —
  consumers never import `exam.domain.model`)
- `CandidateContactView`, `QuestionForCandidate`, `SessionExamConfig`, `ResultExamConfig`,
  `CandidateVerificationPort.VerifiedCandidate`
- Each side keeps its own representation where semantics differ (session has its own
  `VerifiedCandidate` record; the adapter maps field-for-field).

## Channel 5 — Shared kernel (`shared`, OPEN)

Genuinely ubiquitous language, used directly with no translation: `Email`, `UserRole`,
`AuthPrincipal`, `BusinessRuleException` (+ error-code catalogue), `TenantContext`
(`ScopedValue`-bound tenant), `JobQueue`, `AppClock`, `TokenVerifier`. Open by declaration,
not by accident. Counter-example kept out: JWT internals (`RsaJwt`) live in `auth/infra`,
not in shared, because only auth uses them.

## Channel 6 — Async jobs, never direct calls for side effects

Contexts don't invoke each other for effects; they enqueue Redis Streams jobs
(`SEND_INVITATION_BATCH`, `COMPUTE_RESULTS`, …) via the domain `JobQueue` port and move on.
Workers (`JobStreamDispatcher` → `*JobHandler`) run **tenant-free**, resolving everything
through their own ports with payload-carried IDs. The tenant-scoped checks
(`statusForCurrentTenant`) and tenant-free reads (`runtimeView`) exist as separate port
methods precisely for this split.

## Tenancy across the boundary

- Request path: `TenantFilter` binds the tenant as a `ScopedValue` for the chain's extent;
  services call `TenantContext.require()`. Binding ends on scope exit — nothing to clear,
  nothing leaks, child threads never inherit.
- Worker path: no binding by contract. Methods designed for workers (`verifyAndGet`,
  `pendingInvitations`, `markInviteSent`, `registeredCandidates`, result computation) take
  explicit IDs and are unit-tested unbound.

## Reference flow — publish to rank list

Admin publishes → `ExamApplicationService` validates via `QuestionCountPort` /
`CandidateCountPort` → flips state → enqueues `SEND_INVITATION_BATCH` → notification worker
(resolved via `ExamDetailsPort` / `CandidateNotifyPort`) sends mail → candidates verify,
start, submit (session hot path reads exam state via cache, config via port) → force-close
auto-submits → `COMPUTE_RESULTS` job → result worker scores frozen sessions → summary, rank
list, question analysis. Six contexts collaborate; none imports another's aggregate, entity,
repository, or service implementation.

## Known coarse spots (narrow later, don't widen)

- `application/` named interfaces expose DTOs/views alongside use-case contracts.
- `exam/domain/model` view types mirror the domain 1:1 by name — deliberate (anti-corruption
  mapping reads naturally), revisit if the model and the contract ever need to diverge.
