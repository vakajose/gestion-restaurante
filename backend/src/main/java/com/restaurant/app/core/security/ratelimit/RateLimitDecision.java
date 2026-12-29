package com.restaurant.app.core.security.ratelimit;

/**
 * Resultado de evaluación de consumo sobre una cubeta de Rate Limiting.
 */
public record RateLimitDecision(
    boolean allowed,
    long remainingTokens,
    long retryAfterSeconds
) {
}
