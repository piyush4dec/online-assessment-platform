package com.chalknboard.shared.infra.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/**
 * Background work runs on its own bounded platform-thread pool — never on request threads and
 * never single-threaded. Previously all four pollers (1 s job stream, 2× 30 s exam state,
 * 5 min reminders) shared Spring's default single scheduler thread, so a slow Redis poll
 * delayed exam transitions. Four slots = one per poller; platform (not virtual) threads so
 * the bulkhead actually bounds.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(SchedulingConfig.class);

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(4);
        scheduler.setThreadNamePrefix("oap-jobs-");
        scheduler.setErrorHandler(t -> log.error("Background task failed", t));
        scheduler.initialize();
        registrar.setTaskScheduler(scheduler);
    }
}
