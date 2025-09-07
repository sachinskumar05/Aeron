package com.example.fix.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Centralized error handling utility for common failure scenarios.
 * Provides retry logic with exponential backoff and specific handling for different error types.
 */
public class ErrorHandler {
    private static final Logger logger = LoggerFactory.getLogger(ErrorHandler.class);
    
    private static final int DEFAULT_MAX_RETRIES = 3;
    private static final Duration DEFAULT_INITIAL_DELAY = Duration.ofMillis(100);
    private static final double DEFAULT_BACKOFF_MULTIPLIER = 2.0;
    private static final Duration DEFAULT_MAX_DELAY = Duration.ofSeconds(30);
    private static final double DEFAULT_JITTER_FACTOR = 0.1;

    /**
     * Executes an operation with retry logic and exponential backoff.
     *
     * @param operation the operation to execute
     * @param config retry configuration
     * @param <T> the return type
     * @return the result of the operation
     * @throws Exception if all retries are exhausted
     */
    public static <T> T executeWithRetry(Supplier<T> operation, RetryConfig config) throws Exception {
        Exception lastException = null;
        
        for (int attempt = 0; attempt <= config.maxRetries; attempt++) {
            try {
                T result = operation.get();
                if (attempt > 0) {
                    logger.info("Operation succeeded after {} retries", attempt);
                }
                return result;
                
            } catch (Exception e) {
                lastException = e;
                
                if (attempt == config.maxRetries) {
                    logger.error("Operation failed after {} retries: {}", config.maxRetries, e.getMessage());
                    break;
                }
                
                if (!isRetryableException(e)) {
                    logger.error("Non-retryable exception encountered: {}", e.getMessage());
                    throw e;
                }
                
                Duration delay = calculateDelay(attempt, config);
                logger.warn("Operation failed (attempt {}/{}), retrying in {}ms: {}", 
                           attempt + 1, config.maxRetries + 1, delay.toMillis(), e.getMessage());
                
                try {
                    Thread.sleep(delay.toMillis());
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted during retry delay", ie);
                }
            }
        }
        
        throw new RetryExhaustedException("Operation failed after " + config.maxRetries + " retries", lastException);
    }

    /**
     * Executes an operation with default retry configuration.
     */
    public static <T> T executeWithRetry(Supplier<T> operation) throws Exception {
        return executeWithRetry(operation, RetryConfig.defaultConfig());
    }

    /**
     * Executes an operation asynchronously with retry logic.
     */
    public static <T> CompletableFuture<T> executeWithRetryAsync(Supplier<T> operation, RetryConfig config) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return executeWithRetry(operation, config);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * Handles Aeron connection failures with specific retry logic.
     */
    public static <T> T handleAeronConnection(Supplier<T> operation) throws Exception {
        RetryConfig config = RetryConfig.builder()
            .maxRetries(5)
            .initialDelay(Duration.ofMillis(200))
            .backoffMultiplier(1.5)
            .maxDelay(Duration.ofSeconds(10))
            .build();
            
        return executeWithRetry(() -> {
            try {
                return operation.get();
            } catch (Exception e) {
                if (isAeronConnectionException(e)) {
                    logger.warn("Aeron connection issue detected: {}", e.getMessage());
                    throw new AeronConnectionException("Aeron connection failed", e);
                }
                throw new RuntimeException(e);
            }
        }, config);
    }

    /**
     * Handles message encoding/decoding failures.
     */
    public static <T> T handleMessageProcessing(Supplier<T> operation) throws Exception {
        RetryConfig config = RetryConfig.builder()
            .maxRetries(2)
            .initialDelay(Duration.ofMillis(50))
            .backoffMultiplier(1.2)
            .build();
            
        return executeWithRetry(operation, config);
    }

    /**
     * Determines if an exception is retryable.
     */
    private static boolean isRetryableException(Exception e) {
        // Network-related exceptions are generally retryable
        if (e instanceof AeronConnectionException) {
            return true;
        }
        
        // Timeout exceptions are retryable
        if (e.getMessage() != null && e.getMessage().toLowerCase().contains("timeout")) {
            return true;
        }
        
        // Connection-related exceptions are retryable
        if (e.getMessage() != null && 
            (e.getMessage().toLowerCase().contains("connection") ||
             e.getMessage().toLowerCase().contains("network") ||
             e.getMessage().toLowerCase().contains("unavailable"))) {
            return true;
        }
        
        // Runtime exceptions might be retryable depending on cause
        if (e instanceof RuntimeException && e.getCause() != null) {
            return isRetryableException((Exception) e.getCause());
        }
        
        return false;
    }

    /**
     * Determines if an exception is related to Aeron connection issues.
     */
    private static boolean isAeronConnectionException(Exception e) {
        String message = e.getMessage();
        if (message == null) {
            return false;
        }
        
        String lowerMessage = message.toLowerCase();
        return lowerMessage.contains("aeron") ||
               lowerMessage.contains("media driver") ||
               lowerMessage.contains("publication") ||
               lowerMessage.contains("subscription") ||
               lowerMessage.contains("channel") ||
               lowerMessage.contains("stream");
    }

    /**
     * Calculates the delay for the next retry attempt using exponential backoff with jitter.
     */
    private static Duration calculateDelay(int attempt, RetryConfig config) {
        double baseDelay = config.initialDelay.toMillis();
        double exponentialDelay = baseDelay * Math.pow(config.backoffMultiplier, attempt);
        
        // Add jitter to prevent thundering herd
        double jitter = exponentialDelay * config.jitterFactor * (ThreadLocalRandom.current().nextDouble() - 0.5);
        long delayMs = Math.round(exponentialDelay + jitter);
        
        // Cap at maximum delay
        delayMs = Math.min(delayMs, config.maxDelay.toMillis());
        
        return Duration.ofMillis(Math.max(delayMs, 0));
    }

    /**
     * Configuration for retry behavior.
     */
    public static class RetryConfig {
        private final int maxRetries;
        private final Duration initialDelay;
        private final double backoffMultiplier;
        private final Duration maxDelay;
        private final double jitterFactor;

        private RetryConfig(Builder builder) {
            this.maxRetries = builder.maxRetries;
            this.initialDelay = builder.initialDelay;
            this.backoffMultiplier = builder.backoffMultiplier;
            this.maxDelay = builder.maxDelay;
            this.jitterFactor = builder.jitterFactor;
        }

        public static RetryConfig defaultConfig() {
            return new Builder().build();
        }

        public static Builder builder() {
            return new Builder();
        }

        public static class Builder {
            private int maxRetries = DEFAULT_MAX_RETRIES;
            private Duration initialDelay = DEFAULT_INITIAL_DELAY;
            private double backoffMultiplier = DEFAULT_BACKOFF_MULTIPLIER;
            private Duration maxDelay = DEFAULT_MAX_DELAY;
            private double jitterFactor = DEFAULT_JITTER_FACTOR;

            public Builder maxRetries(int maxRetries) {
                this.maxRetries = maxRetries;
                return this;
            }

            public Builder initialDelay(Duration initialDelay) {
                this.initialDelay = initialDelay;
                return this;
            }

            public Builder backoffMultiplier(double backoffMultiplier) {
                this.backoffMultiplier = backoffMultiplier;
                return this;
            }

            public Builder maxDelay(Duration maxDelay) {
                this.maxDelay = maxDelay;
                return this;
            }

            public Builder jitterFactor(double jitterFactor) {
                this.jitterFactor = jitterFactor;
                return this;
            }

            public RetryConfig build() {
                return new RetryConfig(this);
            }
        }
    }
}