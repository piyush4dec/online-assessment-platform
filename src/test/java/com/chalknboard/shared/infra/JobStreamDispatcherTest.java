package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.shared.application.JobHandler;
import com.chalknboard.shared.domain.JobQueue.JobType;
import com.chalknboard.shared.domain.JobQueue.Stream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

class JobStreamDispatcherTest {

    private static final String NOTIFICATIONS = "chalknboard:jobs:notifications";
    private static final String GROUP = "cnb-notification-consumers";

    @SuppressWarnings("unchecked")
    private final StreamOperations<String, Object, Object> streams = mock(StreamOperations.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final JobHandler handler = mock(JobHandler.class);
    private JobStreamDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        when(handler.jobType()).thenReturn(JobType.SEND_INVITATION_BATCH);
        when(redis.opsForStream()).thenReturn((StreamOperations) streams);
        dispatcher = new JobStreamDispatcher(redis, List.of(handler));
    }

    @Test
    void successfulJobIsHandledThenAcknowledged() {
        var record = entry("1-0", Map.of("jobType", "SEND_INVITATION_BATCH", "examId", "e-1"));
        whenReadReturns(record);

        int processed = dispatcher.drain(Stream.NOTIFICATIONS);

        assertThat(processed).isEqualTo(1);
        verify(handler).handle(Map.of("jobType", "SEND_INVITATION_BATCH", "examId", "e-1"));
        verify(streams).acknowledge(eq(NOTIFICATIONS), eq(GROUP), any(RecordId.class));
    }

    @Test
    void failingHandlerLeavesEntryUnacknowledged() {
        var record = entry("2-0", Map.of("jobType", "SEND_INVITATION_BATCH", "examId", "e-2"));
        whenReadReturns(record);
        doThrow(new IllegalStateException("smtp down")).when(handler).handle(any());

        dispatcher.drain(Stream.NOTIFICATIONS);

        verify(streams, never()).acknowledge(anyString(), anyString(), any(RecordId.class));
    }

    @Test
    void unknownJobTypeIsAcknowledgedAndDropped() {
        var record = entry("3-0", Map.of("jobType", "NOT_A_REAL_JOB"));
        whenReadReturns(record);

        dispatcher.drain(Stream.NOTIFICATIONS);

        verify(handler, never()).handle(any());
        verify(streams).acknowledge(eq(NOTIFICATIONS), eq(GROUP), any(RecordId.class));
    }

    @Test
    void jobWithoutRegisteredHandlerIsAcknowledgedAndDropped() {
        var record = entry("4-0", Map.of("jobType", "SEND_REMINDER_BATCH"));
        whenReadReturns(record);

        dispatcher.drain(Stream.NOTIFICATIONS);

        verify(handler, never()).handle(any());
        verify(streams).acknowledge(eq(NOTIFICATIONS), eq(GROUP), any(RecordId.class));
    }

    @Test
    void emptyReadIsNoOp() {
        whenReadReturns((List<MapRecord<String, String, String>>) null);

        assertThat(dispatcher.drain(Stream.NOTIFICATIONS)).isZero();
        verify(streams, never()).acknowledge(anyString(), anyString(), any(RecordId.class));
    }

    @Test
    void groupCreationFailureDoesNotStopConsumption() {
        doThrow(new IllegalStateException("BUSYGROUP")).when(streams)
                .createGroup(anyString(), any(ReadOffset.class), anyString());
        whenReadReturns(List.of(entry("5-0", Map.of("jobType", "SEND_INVITATION_BATCH"))));

        assertThat(dispatcher.drain(Stream.NOTIFICATIONS)).isEqualTo(1);
    }

    @Test
    void handlerReceivesFieldsOfTheEntry() {
        AtomicReference<Map<String, String>> seen = new AtomicReference<>();
        dispatcher = new JobStreamDispatcher(redis, List.of(new JobHandler() {
            @Override
            public JobType jobType() {
                return JobType.SEND_INVITATION_BATCH;
            }

            @Override
            public void handle(Map<String, String> payload) {
                seen.set(payload);
            }
        }));
        whenReadReturns(entry("6-0", Map.of("jobType", "SEND_INVITATION_BATCH", "examId", "e-9")));

        dispatcher.drain(Stream.NOTIFICATIONS);

        assertThat(seen.get()).containsEntry("examId", "e-9");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void whenReadReturns(List<? extends MapRecord<String, String, String>> records) {
        when(streams.read(any(Consumer.class), any(StreamReadOptions.class), any(StreamOffset.class)))
                .thenReturn((List) records);
    }

    private void whenReadReturns(MapRecord<String, String, String> record) {
        whenReadReturns(List.of(record));
    }

    private static MapRecord<String, String, String> entry(String id, Map<String, String> fields) {
        return StreamRecords.newRecord()
                .in(NOTIFICATIONS)
                .withId(RecordId.of(id))
                .ofMap(fields);
    }
}
