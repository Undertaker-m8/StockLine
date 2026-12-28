package com.stockline.common.config;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Transaction that changes stock. When another transaction modified the same row first
 * (optimistic locking failure), the whole method runs again in a new transaction, up to 3 times.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Retryable(includes = ConcurrencyFailureException.class, maxRetries = 3, delay = 30, jitter = 20, multiplier = 2)
@Transactional
public @interface StockTransaction {
}
