package com.chalknboard.result.infra;

import com.chalknboard.result.application.GenerateReportUseCase;
import com.chalknboard.result.domain.ReportType;
import com.chalknboard.shared.application.JobHandler;
import com.chalknboard.shared.domain.JobQueue.JobType;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes {@code GENERATE_REPORT_CSV} jobs. The {@code generate} use case takes the
 * {@code report:lock:{jobId}} SETNX lock, so at-least-once redelivery cannot double-generate.
 */
@Component
class GenerateReportJobHandler implements JobHandler {

    private final GenerateReportUseCase reports;

    GenerateReportJobHandler(GenerateReportUseCase reports) {
        this.reports = reports;
    }

    @Override
    public JobType jobType() {
        return JobType.GENERATE_REPORT_CSV;
    }

    @Override
    @Transactional
    public void handle(Map<String, String> payload) {
        reports.generate(
                UUID.fromString(payload.get("examId")),
                ReportType.valueOf(java.util.Objects.requireNonNull(payload.get("reportType"), "missing field: reportType")),
                UUID.fromString(payload.get("jobId")));
    }
}
