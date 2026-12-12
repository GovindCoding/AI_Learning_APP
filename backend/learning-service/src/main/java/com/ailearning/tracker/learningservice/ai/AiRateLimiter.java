package com.ailearning.tracker.learningservice.ai;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AiRateLimiter {

    private final ConcurrentHashMap<Long, Deque<Instant>> requestTimestamps = new ConcurrentHashMap<>();

    public boolean allowRequest(Long userId, int maxPerMinute) {
        if (maxPerMinute <= 0) {
            return true;
        }
        Instant cutoff = Instant.now().minusSeconds(60);
        Deque<Instant> queue = requestTimestamps.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst().isBefore(cutoff)) {
                queue.pollFirst();
            }
            if (queue.size() >= maxPerMinute) {
                return false;
            }
            queue.addLast(Instant.now());
            return true;
        }
    }
}
