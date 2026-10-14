package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.ExamRuntimeConfig;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.Status;
import com.chalknboard.exam.domain.ports.out.ExamRepository;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.TenantContext;
import java.util.Optional;
import java.util.UUID;

/**
 * Exam-owned implementation of the published {@link ExamQueryPort}. It reads the repository directly
 * and depends on nothing that depends back on the exam context, so it is a leaf in the bean graph.
 */
public class ExamQueryAdapter implements ExamQueryPort {

    private final ExamRepository exams;

    public ExamQueryAdapter(ExamRepository exams) {
        this.exams = exams;
    }

    @Override
    public Optional<Status> statusForCurrentTenant(UUID examId) {
        UUID tenant = TenantContext.require();
        return exams.findById(examId)
                .filter(exam -> exam.getInstitutionId().equals(tenant))
                .map(exam -> Status.valueOf(exam.getStatus().name()));
    }

    @Override
    public ExamRuntimeView runtimeView(UUID examId) {
        Exam exam = exams.findById(examId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", examId));
        return new ExamRuntimeView(
                exam.getId(),
                exam.getName(),
                Status.valueOf(exam.getStatus().name()),
                runtimeConfig(exam.getConfig()),
                exam.getWindow() == null ? null : exam.getWindow().startAt(),
                exam.getWindow() == null ? null : exam.getWindow().endAt());
    }

    private static ExamRuntimeConfig runtimeConfig(ExamConfig config) {
        return new ExamRuntimeConfig(
                config.umbrellaDurationSecs(),
                config.defaultQuestionSecs(),
                config.marksPerCorrect(),
                config.showScoreToCandidate(),
                config.showCorrectAnswers(),
                config.randomizeQuestions(),
                config.randomizeOptions(),
                config.allowRecovery(),
                config.maxRecoveryAttempts(),
                config.graceWindowSecs(),
                config.disconnectTimeoutSecs(),
                config.sendReminder(),
                config.showAnswerFeedback(),
                config.timerMode());
    }
}
