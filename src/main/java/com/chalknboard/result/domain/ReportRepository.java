package com.chalknboard.result.domain;

import java.util.Optional;
import java.util.UUID;

/** Outbound port for report-job persistence. */
public interface ReportRepository {

    ReportJob save(ReportJob job);

    Optional<ReportJob> findById(UUID jobId);
}
