package com.chalknboard.question.domain;

import java.util.Optional;
import java.util.UUID;

/**
 * ACL port (DP-E): the question context reads an exam's status without touching the exam context.
 * Implemented in question/infra by calling the exam context's inbound use case, which enforces
 * tenant ownership: an exam belonging to another institution yields empty.
 */
public interface ExamEditabilityPort {

    /** Status name of an exam owned by the current tenant, or empty when it does not exist for this tenant. */
    Optional<String> statusOf(UUID examId);
}
