package com.stockline.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class ClockConfig {

    /** Injected wherever "now" is needed, so tests can choose the date. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
