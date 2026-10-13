package com.chalknboard.shared.infra;

import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.TenantContext;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Redis Streams implementation of the JobQueue port. Each job becomes one stream entry. */
public class RedisJobQueue implements JobQueue {

    static final String FIELD_JOB_TYPE = "jobType";
    static final String FIELD_INSTITUTION_ID = "institutionId";

    private final StringRedisTemplate redis;

    private static final Logger log = LoggerFactory.getLogger(RedisJobQueue.class);

    public RedisJobQueue(StringRedisTemplate redis) {
        this.redis = Objects.requireNonNull(redis);
    }

    @Override
    public void enqueue(JobType type, Map<String, String> payload) {
        Map<String, String> fields = new LinkedHashMap<>(payload);
        fields.put(FIELD_JOB_TYPE, type.name());
        if (!fields.containsKey(FIELD_INSTITUTION_ID) && TenantContext.get() != null) {
            fields.put(FIELD_INSTITUTION_ID, TenantContext.get().toString());
        }
        try {
            redis.opsForStream().add(MapRecord.create(type.stream().key(), fields));
        } catch (RuntimeException ex) {
            log.warn("Job enqueue failed type={}", type);
            throw ex;
        }
    }
}
