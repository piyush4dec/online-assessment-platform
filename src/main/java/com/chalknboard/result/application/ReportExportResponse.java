package com.chalknboard.result.application;

import java.util.UUID;

/** Response to a report-export request: the id to poll. */
public record ReportExportResponse(UUID jobId) {
}
