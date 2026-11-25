package com.restaurant.app.core.security.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;

/**
 * Adaptador de Rate Limiting sobre Caffeine nativo (Token Bucket atómico acotado a 50.000 claves).
 * Aplica cambios de capacidad/ventana en caliente inmediatamente sin reconstruir el almacén.
 */
@Service
public class CaffeineRateLimiterAdapter implements RateLimiterPort {

    private static final int MAX_BUCKETS = 50_000;

    private final Clock clock;
    private final Cache<String, TokenBucketState> buckets;

    @Autowired
    public CaffeineRateLimiterAdapter() {
        this(Clock.systemUTC());
    }

    CaffeineRateLimiterAdapter(Clock clock) {
        this.clock = clock != null ? clock : Clock.systemUTC();
        this.buckets = Caffeine.newBuilder()
            .maximumSize(MAX_BUCKETS)
            .expireAfterAccess(Duration.ofHours(2))
            .recordStats()
            .build();
    }

    @Override
    public RateLimitDecision tryConsume(String bucketKey, int capacity, Duration refillWindow) {
        if (bucketKey == null || bucketKey.isBlank() || capacity <= 0 || refillWindow == null || refillWindow.isZero() || refillWindow.isNegative()) {
            return new RateLimitDecision(true, Math.max(0, capacity), 0L);
        }

        long nowNanos = clock.millis() * 1_000_000L;
        long windowNanos = Math.max(1_000_000_000L, refillWindow.toNanos());
        TokenBucketState state = buckets.get(bucketKey, k -> new TokenBucketState(capacity, nowNanos));
        return state.tryConsume(capacity, windowNanos, nowNanos);
    }

    void clear() {
        buckets.invalidateAll();
    }

    private static final class TokenBucketState {
        private double tokens;
        private int lastCapacity;
        private long lastRefillNanos;

        TokenBucketState(int initialCapacity, long nowNanos) {
            this.tokens = initialCapacity;
            this.lastCapacity = initialCapacity;
            this.lastRefillNanos = nowNanos;
        }

        synchronized RateLimitDecision tryConsume(int capacity, long windowNanos, long nowNanos) {
            if (capacity != lastCapacity) {
                if (capacity > lastCapacity) {
                    tokens = Math.min(capacity, tokens + (capacity - lastCapacity));
                } else {
                    tokens = Math.min(tokens, capacity);
                }
                lastCapacity = capacity;
            }

            long elapsedNanos = Math.max(0L, nowNanos - lastRefillNanos);
            double refillRatePerNano = (double) capacity / (double) windowNanos;
            if (elapsedNanos > 0L) {
                tokens = Math.min(capacity, tokens + (elapsedNanos * refillRatePerNano));
                lastRefillNanos = nowNanos;
            }

            if (tokens >= 1.0d) {
                tokens -= 1.0d;
                return new RateLimitDecision(true, (long) Math.floor(tokens), 0L);
            }

            double missing = 1.0d - tokens;
            long waitNanos = (long) Math.ceil(missing / refillRatePerNano);
            long retryAfterSeconds = Math.max(1L, (waitNanos + 999_999_999L) / 1_000_000_000L);
            return new RateLimitDecision(false, 0L, retryAfterSeconds);
        }
    }
}
