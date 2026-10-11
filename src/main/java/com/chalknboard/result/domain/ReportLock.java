package com.chalknboard.result.domain;

/**
 * Outbound port for the SETNX-style idempotency lock guarding report generation
 * ({@code report:lock:{jobId}}). At-least-once delivery means a job may be redelivered; only the
 * first delivery for a key should do the work.
 */
public interface ReportLock {

    boolean tryAcquire(String key);
}
