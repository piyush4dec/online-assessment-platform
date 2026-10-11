package com.chalknboard.shared.application;

import com.chalknboard.shared.domain.JobQueue.JobType;
import java.util.Map;

/**
 * Consumer-side contract for one job type. Implementations live in their bounded context's
 * application layer (or infra worker adapter) and are discovered by the stream dispatcher.
 * Handlers must be idempotent: delivery is at-least-once.
 */
public interface JobHandler {

    JobType jobType();

    void handle(Map<String, String> payload);
}
