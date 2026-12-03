package com.ifpr.backend.security;

import java.util.HashMap;
import java.util.Map;

/** Bounded, per-instance fixed windows. Use a shared store when scaling replicas. */
public class RequestRateLimiter {
    private record Window(long expiresAt, int count) {}
    private final Map<String, Window> windows = new HashMap<>();
    public synchronized boolean allow(String key, int limit, long durationMillis, long now) {
        var window = windows.get(key);
        if (window == null || window.expiresAt() <= now) {
            if (windows.size() >= 10_000) windows.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
            if (window == null && windows.size() >= 10_000) return false;
            windows.put(key, new Window(now + durationMillis, 1));
            return true;
        }
        if (window.count() >= limit) return false;
        windows.put(key, new Window(window.expiresAt(), window.count() + 1));
        return true;
    }
}
