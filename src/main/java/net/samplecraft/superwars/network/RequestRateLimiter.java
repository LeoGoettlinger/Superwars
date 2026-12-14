package net.samplecraft.superwars.network;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Small synchronized per-player cooldown for requests that perform database reads. */
public final class RequestRateLimiter {
    private final long intervalNanos;
    private final Map<UUID, Long> lastAcceptedNanos = new HashMap<>();

    public RequestRateLimiter(long intervalNanos) {
        if (intervalNanos <= 0) throw new IllegalArgumentException("intervalNanos must be positive");
        this.intervalNanos = intervalNanos;
    }

    public synchronized boolean tryAcquire(UUID playerId, long nowNanos) {
        if (playerId == null) return false;
        Long previous = lastAcceptedNanos.get(playerId);
        if (previous != null) {
            long elapsed = nowNanos - previous;
            if (elapsed >= 0 && elapsed < intervalNanos) return false;
        }
        lastAcceptedNanos.put(playerId, nowNanos);
        return true;
    }

    public synchronized void clear(UUID playerId) {
        if (playerId != null) lastAcceptedNanos.remove(playerId);
    }
}
