package com.chalknboard.result.application;

import com.chalknboard.result.domain.ReportJob;

/** Polled status of a report export. {@code url} is present once the job is {@code READY}. */
public record ReportExportStatus(String status, String url) {

    public static ReportExportStatus from(ReportJob job) {
        return new ReportExportStatus(job.getStatus().name(), job.getUrl());
    }
}
