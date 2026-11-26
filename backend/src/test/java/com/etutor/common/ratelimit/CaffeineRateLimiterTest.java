package com.etutor.common.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class CaffeineRateLimiterTest {

    @Test
    void allowsUpToLimitAndRejectsAbove() {
        CaffeineRateLimiter limiter = new CaffeineRateLimiter();
        String key = "test:ip:127.0.0.1";

        assertThat(limiter.tryConsume(key, 3, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.tryConsume(key, 3, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.tryConsume(key, 3, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.tryConsume(key, 3, Duration.ofMinutes(1))).isFalse();
    }
}
