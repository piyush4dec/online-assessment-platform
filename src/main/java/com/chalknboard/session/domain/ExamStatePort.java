package com.chalknboard.session.domain;

import java.util.Optional;
import java.util.UUID;

/** ACL port: session reads exam lifecycle state and config without touching the exam context. */
public interface ExamStatePort {

    ExamRunState getCurrentState(UUID examId);

    SessionExamConfig getConfig(UUID examId);

    /** Throws unless the exam is currently open for candidates. */
    void requireLive(UUID examId);

    Optional<Long> getPausedAt(UUID examId);
}
