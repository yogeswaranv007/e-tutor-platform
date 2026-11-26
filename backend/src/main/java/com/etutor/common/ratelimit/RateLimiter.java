package com.etutor.common.ratelimit;

import java.time.Duration;

/**
 * Rate limiter abstraction so an in-memory Caffeine implementation can be swapped
 * for a distributed Redis implementation in Phase 11 without changing callers.
 */
public interface RateLimiter {

    boolean tryConsume(String key, int maxRequests, Duration window);
}
