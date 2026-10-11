package com.chalknboard.result.infra;

import com.chalknboard.result.application.ExamSummaryResponse;
import com.chalknboard.result.application.GetReportUseCase;
import com.chalknboard.result.application.PageResult;
import com.chalknboard.result.application.QuestionAnalysisEntry;
import com.chalknboard.result.application.RankListEntry;
import com.chalknboard.result.application.ReportExportResponse;
import com.chalknboard.result.application.ReportExportStatus;
import com.chalknboard.result.application.RequestExportUseCase;
import com.chalknboard.result.domain.ReportType;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.RequiresRole;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin Results & Reports API. */
@RestController
@RequestMapping("/api/v1/exams/{examId}/reports")
@RequiresRole(UserRole.INSTITUTION_ADMIN)
class ReportController {

    private static final int DEFAULT_PAGE_SIZE = 20;

    private final GetReportUseCase reports;
    private final RequestExportUseCase exports;

    ReportController(GetReportUseCase reports, RequestExportUseCase exports) {
        this.reports = reports;
        this.exports = exports;
    }

    @GetMapping("/summary")
    ExamSummaryResponse summary(@PathVariable UUID examId) {
        return reports.summary(examId);
    }

    @GetMapping("/ranklist")
    PageResult<RankListEntry> rankList(@PathVariable UUID examId,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) int size) {
        return reports.rankList(examId, page, size);
    }

    @GetMapping("/questions")
    List<QuestionAnalysisEntry> questions(@PathVariable UUID examId) {
        return reports.questionAnalysis(examId);
    }

    @PostMapping("/export")
    ReportExportResponse export(@PathVariable UUID examId,
                                @RequestParam(defaultValue = "RANK_LIST") ReportType type) {
        return exports.request(examId, type);
    }

    @GetMapping("/export/{jobId}")
    ReportExportStatus exportStatus(@PathVariable UUID examId, @PathVariable UUID jobId) {
        return reports.exportStatus(examId, jobId);
    }
}
