package com.amber.splitsmart.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Fixed-window attempt counter. Kept in memory, so counts are per server instance and reset on restart. */
@Component
public class RateLimiter {
    private static final int CLEANUP_THRESHOLD = 10_000;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    /** Counts the attempt before it runs, so parallel guesses cannot slip past the limit. */
    public void acquire(String key, int maxAttempts, Duration length) {
        Instant now = Instant.now();
        if (windows.size() > CLEANUP_THRESHOLD) windows.values().removeIf(window -> !now.isBefore(window.endsAt));
        Window window = windows.compute(key, (ignored, current) ->
            current == null || !now.isBefore(current.endsAt) ? new Window(1, now.plus(length)) : new Window(current.attempts + 1, current.endsAt));
        if (window.attempts > maxAttempts) throw new TooManyAttemptsException();
    }

    public void reset(String key) { windows.remove(key); }

    private record Window(int attempts, Instant endsAt) { }
}
