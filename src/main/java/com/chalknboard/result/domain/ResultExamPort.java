package com.chalknboard.result.domain;

import java.util.UUID;

/** ACL port over the exam context: the settings scoring depends on, plus its display name. */
public interface ResultExamPort {

    ResultExamConfig getConfig(UUID examId);

    String examName(UUID examId);

    /** Asserts the caller's tenant owns the exam, for admin report reads. */
    void assertVisible(UUID examId);
}
