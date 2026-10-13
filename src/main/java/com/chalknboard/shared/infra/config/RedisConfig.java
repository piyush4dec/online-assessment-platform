package com.chalknboard.shared.infra.config;

import com.chalknboard.shared.application.JobHandler;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.MetricsRecorder;
import com.chalknboard.shared.infra.JobStreamDispatcher;
import com.chalknboard.shared.infra.RedisJobQueue;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Wires the Redis Streams job queue (producer) and its dispatcher (consumer). */
@Configuration
public class RedisConfig {

    @Bean
    JobQueue jobQueue(StringRedisTemplate redis, MetricsRecorder metrics) {
        return new RedisJobQueue(redis, metrics);
    }

    @Bean
    JobStreamDispatcher jobStreamDispatcher(StringRedisTemplate redis, List<JobHandler> handlers) {
        return new JobStreamDispatcher(redis, handlers);
    }
}
