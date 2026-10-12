package com.chalknboard.exam.domain.ports.in;

public interface ExamSchedulerUseCase {

    /** Moves PUBLISHED/SCHEDULED exams along as their windows open. Returns the number changed. */
    int activateDueExams();

    /** Completes LIVE/PAUSED exams whose window has closed. Returns the number completed. */
    int completeExpiredExams();

    /** Enqueues reminder emails for exams opening in roughly 24 hours. Returns the number enqueued. */
    int enqueueReminders();
}
