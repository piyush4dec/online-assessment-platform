package com.chalknboard.result.application;

import java.util.List;
import java.util.UUID;

/** Admin report reads for one exam. */
public interface GetReportUseCase {

    ExamSummaryResponse summary(UUID examId);

    PageResult<RankListEntry> rankList(UUID examId, int page, int size);

    List<QuestionAnalysisEntry> questionAnalysis(UUID examId);

    /** The status of a previously requested export, scoped to the exam. */
    ReportExportStatus exportStatus(UUID examId, UUID jobId);
}
