package com.chalknboard.result.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Outbound port for result persistence. */
public interface ResultRepository {

    void saveAll(List<CandidateResult> results);

    void saveSummary(ExamSummary summary);

    Optional<CandidateResult> findBySessionId(UUID sessionId);

    List<CandidateResult> findByExamId(UUID examId);

    Optional<ExamSummary> findSummaryByExamId(UUID examId);
}
