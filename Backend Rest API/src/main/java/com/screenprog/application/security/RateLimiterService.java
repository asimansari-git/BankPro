package com.screenprog.application.security;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class RateLimiterService {

    private record Window(int count, Instant resetAt) {}

    private static final int MAX_KEYS = 10_000;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public void checkLimit(String key, int maxRequests, Duration windowDuration) {
        if (key == null) return;
        if (windows.size() >= MAX_KEYS) {
            Instant now = Instant.now();
            windows.entrySet().removeIf(e -> now.isAfter(e.getValue().resetAt()));
        }
        AtomicBoolean allowed = new AtomicBoolean(true);
        windows.compute(key, (k, existing) -> {
            Instant now = Instant.now();
            if (existing == null || now.isAfter(existing.resetAt())) {
                return new Window(1, now.plus(windowDuration));
            }
            if (existing.count() >= maxRequests) {
                allowed.set(false);
                return existing;
            }
            return new Window(existing.count() + 1, existing.resetAt());
        });
        if (!allowed.get()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again later.");
        }
    }

    public void reset(String key) {
        if (key != null) {
            windows.remove(key);
        }
    }
}
