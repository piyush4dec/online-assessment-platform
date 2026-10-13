package com.chalknboard.shared.infra.config;

import com.chalknboard.shared.domain.MetricsRecorder;
import com.chalknboard.shared.infra.MicrometerMetricsRecorder;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Exposes the business-metrics port backed by Micrometer. */
@Configuration
public class MetricsConfig {

    @Bean
    MetricsRecorder metricsRecorder(MeterRegistry registry) {
        return new MicrometerMetricsRecorder(registry);
    }
}
