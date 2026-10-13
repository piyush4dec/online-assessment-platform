package com.chalknboard.exam.infra.adapter.out.scheduler;

import com.chalknboard.exam.domain.ports.in.ExamSchedulerUseCase;
import com.chalknboard.shared.infra.BackgroundRoute;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Cron entry points (HLD §8.3). The rules live in {@link ExamSchedulerUseCase}. */
@Component
public class ExamSchedulerAdapter {

    private static final Logger log = LoggerFactory.getLogger(ExamSchedulerAdapter.class);

    private final ExamSchedulerUseCase scheduler;

    public ExamSchedulerAdapter(ExamSchedulerUseCase scheduler) {
        this.scheduler = scheduler;
    }

    @Scheduled(fixedDelayString = "${chalknboard.scheduler.exam-state-ms:30000}")
    void transitionStates() {
        BackgroundRoute.run(() -> {
            int changed = scheduler.activateDueExams();
            if (changed > 0) {
                log.info("Exam state transitions applied: {}", changed);
            }
        });
    }

    @Scheduled(fixedDelayString = "${chalknboard.scheduler.exam-state-ms:30000}")
    void autoCompleteExpired() {
        BackgroundRoute.run(() -> {
            int completed = scheduler.completeExpiredExams();
            if (completed > 0) {
                log.info("Exams auto-completed: {}", completed);
            }
        });
    }

    @Scheduled(fixedDelayString = "${chalknboard.scheduler.reminder-ms:300000}")
    void sendReminders() {
        BackgroundRoute.run(() -> scheduler.enqueueReminders());
    }
}
