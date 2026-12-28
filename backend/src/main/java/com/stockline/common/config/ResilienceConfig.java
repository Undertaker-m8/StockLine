package com.stockline.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/** Enables {@code @Retryable}, built into Spring Framework 7 (replaces the Spring Retry library). */
@Configuration
@EnableResilientMethods
class ResilienceConfig {
}
