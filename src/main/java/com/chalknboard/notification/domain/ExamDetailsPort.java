package com.chalknboard.notification.domain;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** ACL port over the exam context: the display details a notification email needs. */
public interface ExamDetailsPort {

    ExamDetails details(UUID examId);

    record ExamDetails(UUID examId, String name, @Nullable Instant windowStartAt, @Nullable Instant windowEndAt) {
    }
}
