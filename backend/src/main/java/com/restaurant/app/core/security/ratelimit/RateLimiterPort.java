package com.restaurant.app.core.security.ratelimit;

import java.time.Duration;

/**
 * Puerto interno de Rate Limiting desacoplado de la implementación concreta (actualmente Caffeine nativo).
 */
public interface RateLimiterPort {

    RateLimitDecision tryConsume(String bucketKey, int capacity, Duration refillWindow);
}
