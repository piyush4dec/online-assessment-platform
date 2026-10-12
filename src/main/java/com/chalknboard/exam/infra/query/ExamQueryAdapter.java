package com.chalknboard.exam.infra.query;

import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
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
    public Optional<ExamState> statusForCurrentTenant(UUID examId) {
        UUID tenant = TenantContext.require();
        return exams.findById(examId)
                .filter(exam -> exam.getInstitutionId().equals(tenant))
                .map(Exam::getStatus);
    }

    @Override
    public ExamRuntimeView runtimeView(UUID examId) {
        Exam exam = exams.findById(examId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", examId));
        return new ExamRuntimeView(
                exam.getId(),
                exam.getName(),
                exam.getStatus(),
                exam.getConfig(),
                exam.getWindow() == null ? null : exam.getWindow().startAt(),
                exam.getWindow() == null ? null : exam.getWindow().endAt());
    }
}
