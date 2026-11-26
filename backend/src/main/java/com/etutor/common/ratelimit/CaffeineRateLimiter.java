package com.etutor.common.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class CaffeineRateLimiter implements RateLimiter {

    private static final class WindowCounter {
        private Instant windowStart;
        private final AtomicInteger count = new AtomicInteger(0);

        WindowCounter(Instant windowStart) {
            this.windowStart = windowStart;
        }
    }

    private final Cache<String, WindowCounter> counters = Caffeine.newBuilder()
            .maximumSize(100_000)
            .expireAfterAccess(Duration.ofHours(1))
            .build();

    @Override
    public boolean tryConsume(String key, int maxRequests, Duration window) {
        Instant now = Instant.now();
        WindowCounter counter = counters.get(key, k -> new WindowCounter(now));
        synchronized (counter) {
            if (Duration.between(counter.windowStart, now).compareTo(window) >= 0) {
                counter.windowStart = now;
                counter.count.set(1);
                return true;
            }
            return counter.count.incrementAndGet() <= maxRequests;
        }
    }
}
