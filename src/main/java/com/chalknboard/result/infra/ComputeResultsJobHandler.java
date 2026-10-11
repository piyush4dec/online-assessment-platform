package com.chalknboard.result.infra;

import com.chalknboard.result.application.ComputeResultsUseCase;
import com.chalknboard.shared.application.JobHandler;
import com.chalknboard.shared.domain.JobQueue.JobType;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes {@code COMPUTE_RESULTS} jobs. Recomputing is idempotent (results upsert on session id),
 * so at-least-once redelivery only refreshes scores and ranks.
 */
@Component
class ComputeResultsJobHandler implements JobHandler {

    private final ComputeResultsUseCase results;

    ComputeResultsJobHandler(ComputeResultsUseCase results) {
        this.results = results;
    }

    @Override
    public JobType jobType() {
        return JobType.COMPUTE_RESULTS;
    }

    @Override
    @Transactional
    public void handle(Map<String, String> payload) {
        results.compute(UUID.fromString(payload.get("examId")));
    }
}
