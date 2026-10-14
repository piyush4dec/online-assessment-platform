package com.chalknboard.notification.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort.ExamRuntimeConfig;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.Status;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.notification.domain.ExamDetailsPort.ExamDetails;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExamDetailsAdapterTest {

    private static final UUID EXAM = UUID.randomUUID();

    private final FakeExams exams = new FakeExams();
    private final ExamDetailsAdapter adapter = new ExamDetailsAdapter(exams);

    @Test
    void mapsTheRuntimeExamView() {
        exams.name = "Midterm";
        exams.startAt = Instant.parse("2026-10-12T09:00:00Z");
        exams.endAt = Instant.parse("2026-10-12T11:00:00Z");

        ExamDetails details = adapter.details(EXAM);

        assertThat(details.examId()).isEqualTo(EXAM);
        assertThat(details.name()).isEqualTo("Midterm");
        assertThat(details.windowStartAt()).isEqualTo(Instant.parse("2026-10-12T09:00:00Z"));
        assertThat(details.windowEndAt()).isEqualTo(Instant.parse("2026-10-12T11:00:00Z"));
    }

    private static ExamRuntimeConfig config() {
        return new ExamRuntimeConfig(600, 45, BigDecimal.ONE, true, false, true, false, true, 3, 900, 60, true, false, com.chalknboard.shared.domain.TimerMode.QUESTION);
    }

    static class FakeExams implements ExamQueryPort {

        Status state = Status.LIVE;
        String name = "Midterm";
        Instant startAt;
        Instant endAt;

        @Override
        public Optional<Status> statusForCurrentTenant(UUID examId) {
            return Optional.ofNullable(state);
        }

        @Override
        public ExamRuntimeView runtimeView(UUID examId) {
            if (state == null) {
                throw new ResourceNotFoundException("Exam", examId);
            }
            return new ExamRuntimeView(examId, name, state, config(), startAt, endAt);
        }
    }
}
