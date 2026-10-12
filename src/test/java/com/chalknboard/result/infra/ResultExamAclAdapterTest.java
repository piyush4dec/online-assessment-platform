package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.result.domain.ResultExamConfig;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResultExamAclAdapterTest {

    private static final UUID EXAM = UUID.randomUUID();

    private final FakeExams exams = new FakeExams();
    private final ResultExamAclAdapter adapter = new ResultExamAclAdapter(exams);

    @Test
    void mapsTheScoringRelevantConfig() {
        exams.response = new ExamResponse(EXAM, "Midterm", "MULTIPLE_CHOICE", "COMPLETED", "instructions",
                null, null, new ExamConfig(600, 45, new BigDecimal("2.5"), true, true, false, false,
                        true, 3, 900, 60, true), 10, 5);

        ResultExamConfig config = adapter.getConfig(EXAM);

        assertThat(config.marksPerCorrect()).isEqualByComparingTo("2.5");
        assertThat(config.showCorrectAnswers()).isTrue();
    }

    @Test
    void mapsTheExamName() {
        exams.response = new ExamResponse(EXAM, "Midterm", "MULTIPLE_CHOICE", "COMPLETED", "instructions",
                null, null, new ExamConfig(600, 45, BigDecimal.ONE, true, true, false, false,
                        true, 3, 900, 60, true), 10, 5);

        assertThat(adapter.examName(EXAM)).isEqualTo("Midterm");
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
