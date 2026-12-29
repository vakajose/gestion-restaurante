package com.restaurant.app.core.security.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class CaffeineRateLimiterAdapterTest {

    @Test
    void shouldEnforceTokenBucketAndRefillDeterministicallyWithClock() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-25T12:00:00Z"));
        CaffeineRateLimiterAdapter limiter = new CaffeineRateLimiterAdapter(clock);

        assertThat(limiter.tryConsume("login-acct:1.2.3.4|demo|cashier", 2, Duration.ofMinutes(1)).allowed()).isTrue();
        assertThat(limiter.tryConsume("login-acct:1.2.3.4|demo|cashier", 2, Duration.ofMinutes(1)).allowed()).isTrue();

        RateLimitDecision blocked = limiter.tryConsume("login-acct:1.2.3.4|demo|cashier", 2, Duration.ofMinutes(1));
        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfterSeconds()).isGreaterThanOrEqualTo(1L);

        // Otra cuenta desde la misma IP (sucursal tras NAT) no debe quedar bloqueada
        assertThat(limiter.tryConsume("login-acct:1.2.3.4|demo|manager", 2, Duration.ofMinutes(1)).allowed()).isTrue();

        // Avanzar 35s recarga > 1 token (2 tokens / 60s = 1 cada 30s)
        clock.advance(Duration.ofSeconds(35));
        assertThat(limiter.tryConsume("login-acct:1.2.3.4|demo|cashier", 2, Duration.ofMinutes(1)).allowed()).isTrue();
    }

    @Test
    void shouldApplyCapacityChangesImmediatelyInHotReload() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-25T12:00:00Z"));
        CaffeineRateLimiterAdapter limiter = new CaffeineRateLimiterAdapter(clock);

        assertThat(limiter.tryConsume("k1", 2, Duration.ofMinutes(1)).allowed()).isTrue();
        assertThat(limiter.tryConsume("k1", 2, Duration.ofMinutes(1)).allowed()).isTrue();
        assertThat(limiter.tryConsume("k1", 2, Duration.ofMinutes(1)).allowed()).isFalse();

        // Ampliar capacidad en caliente de 2 -> 5 debe otorgar capacidad adicional inmediatamente
        assertThat(limiter.tryConsume("k1", 5, Duration.ofMinutes(1)).allowed()).isTrue();
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
