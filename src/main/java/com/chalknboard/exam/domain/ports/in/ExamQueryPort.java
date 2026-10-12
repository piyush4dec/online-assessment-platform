package com.chalknboard.exam.domain.ports.in;

import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamState;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only contract the exam context publishes to the other contexts.
 *
 * <p>It is deliberately separate from {@link GetExamUseCase}. That interface is served by the exam
 * write/orchestration service ({@code ExamApplicationService}), which itself depends on the question
 * and session contexts (to validate publish and to drive session lifecycle). If other contexts read
 * exam facts through the orchestrator, the bean graph becomes bidirectional and therefore cyclic:
 *
 * <pre>
 *   exam (counts)   → question → exam (status read)
 *   exam (lifecycle)→ session  → exam (config/state read)
 * </pre>
 *
 * <p>Consumers depend on this leaf contract instead. Its only outbound dependency is
 * {@link com.chalknboard.exam.domain.ports.out.ExamRepository}, so the exam context can keep its own
 * outbound ports (question counts, session lifecycle) without creating a cycle. This is the Acyclic
 * Dependencies Principle applied at context level: reads flow down to a leaf, never back up into the
 * orchestrator.
 */
public interface ExamQueryPort {

    /**
     * Status of an exam owned by the current tenant, or empty when the exam does not exist for that
     * tenant. Used for tenant-scoped checks such as question editability.
     */
    Optional<ExamState> statusForCurrentTenant(UUID examId);

    /**
     * Tenant-free runtime facts for an exam. Callers must already have proven access to the exam (a
     * candidate invite token or an authoritative job payload). Throws
     * {@link com.chalknboard.shared.domain.ResourceNotFoundException} when the exam is absent.
     */
    ExamRuntimeView runtimeView(UUID examId);

    /** Immutable projection of the exam facts other contexts read; never exposes the aggregate. */
    record ExamRuntimeView(
            UUID id,
            String name,
            ExamState status,
            ExamConfig config,
            Instant windowStartAt,
            Instant windowEndAt) {
    }
}
