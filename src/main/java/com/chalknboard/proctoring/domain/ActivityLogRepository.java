package com.chalknboard.proctoring.domain;

/**
 * Outbound port for the activity log. The interface is intentionally append-only: there is no
 * update or delete, which mirrors the immutability enforced at the database level.
 */
public interface ActivityLogRepository {

    void append(ActivityEvent event);
}
