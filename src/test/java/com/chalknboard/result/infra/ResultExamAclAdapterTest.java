package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort.ExamRuntimeConfig;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.Status;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.result.domain.ResultExamConfig;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResultExamAclAdapterTest {

    private static final UUID EXAM = UUID.randomUUID();

    private final FakeExams exams = new FakeExams();
    private final ResultExamAclAdapter adapter = new ResultExamAclAdapter(exams);

    @Test
    void mapsTheScoringRelevantConfig() {
        exams.name = "Midterm";
        exams.config = new ExamRuntimeConfig(600, 45, new BigDecimal("2.5"), true, true, false, false,
                true, 3, 900, 60, true, false, com.chalknboard.shared.domain.TimerMode.QUESTION);

        ResultExamConfig config = adapter.getConfig(EXAM);

        assertThat(config.marksPerCorrect()).isEqualByComparingTo("2.5");
        assertThat(config.showCorrectAnswers()).isTrue();
    }

    @Test
    void mapsTheExamName() {
        exams.name = "Midterm";

        assertThat(adapter.examName(EXAM)).isEqualTo("Midterm");
    }

    static class FakeExams implements ExamQueryPort {

        Status state = Status.COMPLETED;
        String name = "Midterm";
        ExamRuntimeConfig config = new ExamRuntimeConfig(600, 45, BigDecimal.ONE, true, true, false, false,
                true, 3, 900, 60, true, false, com.chalknboard.shared.domain.TimerMode.QUESTION);

        @Override
        public Optional<Status> statusForCurrentTenant(UUID examId) {
            return Optional.ofNullable(state);
        }

        @Override
        public ExamRuntimeView runtimeView(UUID examId) {
            if (state == null) {
                throw new ResourceNotFoundException("Exam", examId);
            }
            return new ExamRuntimeView(examId, name, state, config, null, null);
        }
    }
}
