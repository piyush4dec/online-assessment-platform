package com.chalknboard.result.application;

import com.chalknboard.result.domain.ReportType;
import java.util.UUID;

/** Produces a report's content and stores it. Driven by the GENERATE_REPORT_CSV job handler. */
public interface GenerateReportUseCase {

    void generate(UUID examId, ReportType type, UUID jobId);
}
