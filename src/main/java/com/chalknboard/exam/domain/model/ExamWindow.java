package com.chalknboard.exam.domain.model;

import com.chalknboard.shared.domain.BusinessRuleException;
import java.time.Duration;
import java.time.Instant;

/** The scheduled window in which candidates may take the exam. All time checks take an explicit "now". */
public record ExamWindow(Instant startAt, Instant endAt) {

    public static final Duration REMINDER_LEAD = Duration.ofHours(24);

    public ExamWindow {
        if (startAt == null || endAt == null) {
            throw new BusinessRuleException("EXAM_SCHEDULE_NOT_SET");
        }
        if (!endAt.isAfter(startAt)) {
            throw new BusinessRuleException("EXAM_WINDOW_INVALID");
        }
    }

    public boolean isOpenAt(Instant now) {
        return !now.isBefore(startAt) && !now.isAfter(endAt);
    }

    public boolean hasEndedBy(Instant now) {
        return endAt.isBefore(now);
    }

    /** True once the window opens within the next 24 hours (or has already opened). */
    public boolean opensWithin24hOf(Instant now) {
        return !startAt.isAfter(now.plus(REMINDER_LEAD));
    }

    public boolean startsBefore(Instant now) {
        return startAt.isBefore(now);
    }
}
