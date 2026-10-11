package com.chalknboard.result.application;

import com.chalknboard.result.domain.ReportType;
import java.util.UUID;

/** Requests an async CSV export of an exam report. */
public interface RequestExportUseCase {

    ReportExportResponse request(UUID examId, ReportType type);
}
