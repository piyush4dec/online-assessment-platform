package com.chalknboard.result.application;

import java.util.UUID;

/** Triggers scoring of every completed session for an exam. Driven by the COMPUTE_RESULTS job. */
public interface ComputeResultsUseCase {

    /** @return number of sessions scored (lets observers count without touching the flow). */
    int compute(UUID examId);
}
