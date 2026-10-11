package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.chalknboard.result.application.ComputeResultsUseCase;
import com.chalknboard.shared.domain.JobQueue.JobType;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ComputeResultsJobHandlerTest {

    private final ComputeResultsUseCase results = mock(ComputeResultsUseCase.class);
    private final ComputeResultsJobHandler handler = new ComputeResultsJobHandler(results);

    @Test
    void handlesComputeResultsByDelegatingTheExamId() {
        UUID exam = UUID.randomUUID();

        assertThat(handler.jobType()).isEqualTo(JobType.COMPUTE_RESULTS);
        handler.handle(Map.of("examId", exam.toString()));

        verify(results).compute(exam);
    }
}
