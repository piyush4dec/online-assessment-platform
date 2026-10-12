package com.chalknboard.notification.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.notification.domain.ExamDetailsPort.ExamDetails;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExamDetailsAdapterTest {

    private static final UUID EXAM = UUID.randomUUID();

    private final FakeExams exams = new FakeExams();
    private final ExamDetailsAdapter adapter = new ExamDetailsAdapter(exams);

    @Test
    void mapsTheRuntimeExamResponse() {
        exams.response = new ExamResponse(EXAM, "Midterm", "MULTIPLE_CHOICE", "LIVE", "instructions",
                Instant.parse("2026-10-12T09:00:00Z"), Instant.parse("2026-10-12T11:00:00Z"),
                config(), 10, 5);

        ExamDetails details = adapter.details(EXAM);

        assertThat(details.examId()).isEqualTo(EXAM);
        assertThat(details.name()).isEqualTo("Midterm");
        assertThat(details.windowStartAt()).isEqualTo(Instant.parse("2026-10-12T09:00:00Z"));
        assertThat(details.windowEndAt()).isEqualTo(Instant.parse("2026-10-12T11:00:00Z"));
    }

    private static ExamConfig config() {
        return new ExamConfig(600, 45, BigDecimal.ONE, true, false, true, false, true, 3, 900, 60, true);
    }

    static class FakeExams implements GetExamUseCase {

        ExamResponse response;

        @Override
        public ExamResponse get(UUID examId) {
            return response;
        }

        @Override
        public List<ExamResponse> list(ExamState statusFilter) {
            return List.of();
        }

        @Override
        public ExamResponse getForRuntime(UUID examId) {
            return response;
        }
    }
}
