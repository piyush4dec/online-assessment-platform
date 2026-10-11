package com.chalknboard.result.infra;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chalknboard.result.application.ExamSummaryResponse;
import com.chalknboard.result.application.GetReportUseCase;
import com.chalknboard.result.application.PageResult;
import com.chalknboard.result.application.QuestionAnalysisEntry;
import com.chalknboard.result.application.RankListEntry;
import com.chalknboard.result.application.ReportExportResponse;
import com.chalknboard.result.application.ReportExportStatus;
import com.chalknboard.result.application.RequestExportUseCase;
import com.chalknboard.result.domain.ReportType;
import com.chalknboard.shared.infra.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ReportControllerTest {

    private final GetReportUseCase reports = mock(GetReportUseCase.class);
    private final RequestExportUseCase exports = mock(RequestExportUseCase.class);
    private final UUID exam = UUID.randomUUID();

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ReportController(reports, exports))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void summaryReturnsTheRollUp() throws Exception {
        when(reports.summary(exam)).thenReturn(new ExamSummaryResponse(10, 4, 3, 6,
                new BigDecimal("7.50"), new BigDecimal("9.00"), new BigDecimal("5.00"),
                Instant.parse("2026-10-11T10:00:00Z")));

        mvc.perform(get("/api/v1/exams/" + exam + "/reports/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRegistered").value(10))
                .andExpect(jsonPath("$.totalCompleted").value(3));
    }

    @Test
    void rankListForwardsPagingParameters() throws Exception {
        when(reports.rankList(exam, 2, 5)).thenReturn(new PageResult<>(List.of(new RankListEntry(
                6, UUID.randomUUID(), "Asha Rao", "R-1", new BigDecimal("4.00"),
                new BigDecimal("10.00"), new BigDecimal("40.00"), BigDecimal.ZERO)), 2, 5, 14));

        mvc.perform(get("/api/v1/exams/" + exam + "/reports/ranklist").param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.total").value(14))
                .andExpect(jsonPath("$.items[0].candidateName").value("Asha Rao"));

        verify(reports).rankList(exam, 2, 5);
    }

    @Test
    void questionsReturnsTheAnalysis() throws Exception {
        UUID question = UUID.randomUUID();
        when(reports.questionAnalysis(exam)).thenReturn(List.of(
                new QuestionAnalysisEntry(question, 7, 2, 1, new BigDecimal("77.78"))));

        mvc.perform(get("/api/v1/exams/" + exam + "/reports/questions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].questionId").value(question.toString()))
                .andExpect(jsonPath("$[0].correctCount").value(7));
    }

    @Test
    void exportReturnsTheJobId() throws Exception {
        UUID jobId = UUID.randomUUID();
        when(exports.request(eq(exam), eq(ReportType.RANK_LIST))).thenReturn(new ReportExportResponse(jobId));

        mvc.perform(post("/api/v1/exams/" + exam + "/reports/export"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value(jobId.toString()));

        verify(exports).request(exam, ReportType.RANK_LIST);
    }

    @Test
    void exportStatusReturnsTheStatusAndUrl() throws Exception {
        UUID jobId = UUID.randomUUID();
        when(reports.exportStatus(exam, jobId))
                .thenReturn(new ReportExportStatus("READY", "http://reports/1.csv"));

        mvc.perform(get("/api/v1/exams/" + exam + "/reports/export/" + jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.url").value("http://reports/1.csv"));
    }
}
