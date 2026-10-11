package com.chalknboard.shared.infra.config;

import com.chalknboard.shared.domain.AppClock;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WebMvcConfig {

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    AppClock appClock(Clock clock) {
        return new AppClock(clock);
    }
}
