package com.chalknboard.result.domain;

import java.util.UUID;

/** Outbound port for writing a generated report and handing back a download URL. */
public interface ReportStorage {

    String store(UUID jobId, String content);
}
