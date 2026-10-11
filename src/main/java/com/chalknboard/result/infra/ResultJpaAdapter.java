package com.chalknboard.result.infra;

import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.ExamSummary;
import com.chalknboard.result.domain.ResultRepository;import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the result repository port. Writes are upserts keyed on the natural unique
 * columns ({@code session_id} for results, {@code exam_id} for the summary), so an at-least-once
 * COMPUTE_RESULTS replay updates rows instead of colliding.
 */
class ResultJpaAdapter implements ResultRepository {

    private final CandidateResultJpaRepository results;
    private final ExamSummaryJpaRepository summaries;

    ResultJpaAdapter(CandidateResultJpaRepository results, ExamSummaryJpaRepository summaries) {
        this.results = results;
        this.summaries = summaries;
    }

    @Override
    public void saveAll(List<CandidateResult> candidates) {
        for (CandidateResult result : candidates) {
            UUID id = results.findBySessionId(result.getSessionId())
                    .map(CandidateResultEntity::getId)
                    .orElse(result.getId());
            results.save(CandidateResultMapper.toEntity(result, id));
        }
    }

    @Override
    public void saveSummary(ExamSummary summary) {
        UUID id = summaries.findByExamId(summary.examId())
                .map(ExamSummaryEntity::getId)
                .orElse(summary.id());
        summaries.save(ExamSummaryMapper.toEntity(summary, id));
    }

    @Override
    public Optional<CandidateResult> findBySessionId(UUID sessionId) {
        return results.findBySessionId(sessionId).map(CandidateResultMapper::toDomain);
    }

    @Override
    public List<CandidateResult> findByExamId(UUID examId) {
        return results.findByExamId(examId).stream().map(CandidateResultMapper::toDomain).toList();
    }

    @Override
    public Optional<ExamSummary> findSummaryByExamId(UUID examId) {
        return summaries.findByExamId(examId).map(ExamSummaryMapper::toDomain);
    }
}
