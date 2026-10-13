package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.shared.domain.JobQueue.JobType;
import com.chalknboard.shared.domain.MetricsRecorder;
import com.chalknboard.shared.domain.TenantContext;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

class RedisJobQueueTest {

    @SuppressWarnings("unchecked")
    private final StreamOperations<String, Object, Object> streams = mock(StreamOperations.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final RedisJobQueue queue = new RedisJobQueue(redis, new MetricsRecorder() { });

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void enqueuesToTheStreamOwnedByTheJobType() {
        when(redis.opsForStream()).thenReturn((StreamOperations) streams);

        queue.enqueue(JobType.COMPUTE_RESULTS, Map.of("examId", "e-1"));

        MapRecord<String, String, String> record = capturedRecord();
        assertThat(record.getStream()).isEqualTo("chalknboard:jobs:results");
        assertThat(record.getValue())
                .containsEntry("jobType", "COMPUTE_RESULTS")
                .containsEntry("examId", "e-1");
    }

    @Test
    void notificationJobsGoToNotificationStream() {
        when(redis.opsForStream()).thenReturn((StreamOperations) streams);

        queue.enqueue(JobType.SEND_INVITATION_BATCH, Map.of("examId", "e-2"));

        assertThat(capturedRecord().getStream()).isEqualTo("chalknboard:jobs:notifications");
    }

    @Test
    void addsTenantFromContextWhenPresent() {
        when(redis.opsForStream()).thenReturn((StreamOperations) streams);
        UUID tenant = UUID.randomUUID();
        TenantContext.set(tenant);

        queue.enqueue(JobType.SEND_PASSWORD_RESET, Map.of("userId", "u-1"));

        assertThat(capturedRecord().getValue()).containsEntry("institutionId", tenant.toString());
    }

    @Test
    void doesNotOverrideExplicitInstitutionId() {
        when(redis.opsForStream()).thenReturn((StreamOperations) streams);
        TenantContext.set(UUID.randomUUID());

        queue.enqueue(JobType.SEND_PASSWORD_RESET, Map.of("institutionId", "explicit"));

        assertThat(capturedRecord().getValue()).containsEntry("institutionId", "explicit");
    }

    @Test
    void omitsTenantWhenNoContext() {
        when(redis.opsForStream()).thenReturn((StreamOperations) streams);

        queue.enqueue(JobType.COMPUTE_RESULTS, Map.of("examId", "e-3"));

        assertThat(capturedRecord().getValue()).doesNotContainKey("institutionId");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private MapRecord<String, String, String> capturedRecord() {
        ArgumentCaptor<MapRecord> captor = ArgumentCaptor.forClass(MapRecord.class);
        verify(streams).add(captor.capture());
        return (MapRecord<String, String, String>) captor.getValue();
    }
}
