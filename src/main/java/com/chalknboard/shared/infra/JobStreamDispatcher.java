package com.chalknboard.shared.infra;

import com.chalknboard.shared.application.JobHandler;
import com.chalknboard.shared.domain.JobQueue.JobType;
import com.chalknboard.shared.domain.JobQueue.Stream;
import java.time.Duration;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Consumes every job stream through its consumer group and routes each entry to the registered
 * JobHandler. An entry is ACKed only after its handler returns normally (at-least-once delivery);
 * failed entries stay pending for redelivery.
 */
public class JobStreamDispatcher {

    private static final Logger log = LoggerFactory.getLogger(JobStreamDispatcher.class);
    private static final int BATCH_SIZE = 20;
    private static final Map<Stream, String> GROUPS = Map.of(
            Stream.NOTIFICATIONS, "cnb-notification-consumers",
            Stream.RESULTS, "cnb-result-consumers",
            Stream.REPORTS, "cnb-report-consumers");

    /** One stream entry with its fields converted to strings. */
    record Entry(RecordId id, Map<String, String> fields) {
    }

    private final StringRedisTemplate redis;
    private final Map<JobType, JobHandler> handlers = new EnumMap<>(JobType.class);
    private final String consumerName = "api-" + UUID.randomUUID();

    public JobStreamDispatcher(StringRedisTemplate redis, List<JobHandler> handlers) {
        this.redis = redis;
        for (JobHandler handler : handlers) {
            this.handlers.put(handler.jobType(), handler);
        }
    }

    @Scheduled(fixedDelayString = "${chalknboard.jobs.poll-interval-ms:1000}")
    public void poll() {
        for (Stream stream : Stream.values()) {
            try {
                drain(stream);
            } catch (RuntimeException ex) {
                log.warn("Job polling failed for {}: {}", stream, ex.getMessage());
            }
        }
    }

    /** Reads one batch from the stream and processes it. Returns the number of entries seen. */
    int drain(Stream stream) {
        String group = java.util.Objects.requireNonNull(GROUPS.get(stream), "No consumer group configured for stream: " + stream);
        ensureGroup(stream, group);

        List<Entry> entries = read(stream, group);
        for (Entry entry : entries) {
            process(stream, group, entry);
        }
        return entries.size();
    }

    private List<Entry> read(Stream stream, String group) {
        List<MapRecord<String, Object, Object>> records = redis.opsForStream().read(
                Consumer.from(group, consumerName),
                StreamReadOptions.empty().count(BATCH_SIZE).block(Duration.ofMillis(200)),
                StreamOffset.create(stream.key(), ReadOffset.lastConsumed()));
        if (records == null) {
            return List.of();
        }
        return records.stream().map(JobStreamDispatcher::toEntry).toList();
    }

    private static Entry toEntry(MapRecord<String, Object, Object> record) {
        Map<String, String> fields = new LinkedHashMap<>();
        record.getValue().forEach((k, v) -> fields.put(String.valueOf(k), String.valueOf(v)));
        return new Entry(record.getId(), fields);
    }

    private void process(Stream stream, String group, Entry entry) {
        String rawType = entry.fields().get(RedisJobQueue.FIELD_JOB_TYPE);
        JobType type;
        try {
            if (rawType == null) throw new NullPointerException("null job type");
            type = JobType.valueOf(rawType);
        } catch (IllegalArgumentException | NullPointerException ex) {
            log.error("Dropping job with unknown type '{}' (entry {})", rawType, entry.id());
            ack(stream, group, entry);
            return;
        }
        JobHandler handler = handlers.get(type);
        if (handler == null) {
            log.error("No handler registered for {} (entry {}) — acknowledged and dropped", type, entry.id());
            ack(stream, group, entry);
            return;
        }
        try {
            BackgroundRoute.run(() -> handler.handle(entry.fields()));
            ack(stream, group, entry);
        } catch (RuntimeException ex) {
            log.error("Job {} (entry {}) failed; left pending for redelivery: {}",
                    type, entry.id(), ex.getMessage(), ex);
        }
    }

    private void ack(Stream stream, String group, Entry entry) {
        redis.opsForStream().acknowledge(stream.key(), group, entry.id());
    }

    private void ensureGroup(Stream stream, String group) {
        try {
            redis.opsForStream().createGroup(stream.key(), ReadOffset.from("0-0"), group);
        } catch (RuntimeException ex) {
            // BUSYGROUP (already exists) or stream not created yet — both are fine here.
            log.trace("Consumer group {} not created on {}: {}", group, stream.key(), ex.getMessage());
        }
    }
}
