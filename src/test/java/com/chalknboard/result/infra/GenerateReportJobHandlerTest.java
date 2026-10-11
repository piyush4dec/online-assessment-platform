package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.chalknboard.result.application.GenerateReportUseCase;
import com.chalknboard.result.domain.ReportType;
import com.chalknboard.shared.domain.JobQueue.JobType;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GenerateReportJobHandlerTest {

    private final GenerateReportUseCase reports = mock(GenerateReportUseCase.class);
    private final GenerateReportJobHandler handler = new GenerateReportJobHandler(reports);

    @Test
    void parsesThePayloadAndDelegates() {
        UUID exam = UUID.randomUUID();
        UUID job = UUID.randomUUID();

        assertThat(handler.jobType()).isEqualTo(JobType.GENERATE_REPORT_CSV);
        handler.handle(Map.of("examId", exam.toString(), "reportType", "QUESTION_ANALYSIS",
                "jobId", job.toString()));

        verify(reports).generate(exam, ReportType.QUESTION_ANALYSIS, job);
    }
}
