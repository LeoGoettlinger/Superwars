package net.samplecraft.superwars.network;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/** Tracks server-observed key-down intervals; client-provided durations are never trusted. */
public final class AbilityChargeTracker {
    private static final Set<String> ABILITY_TYPES = Set.of(
        "primary", "sub0", "sub1", "sub2", "sub3", "ua0", "ua1", "ua2", "ua3", "ua4");
    private static final int MAX_TRACKED_HOLD_TICKS = 1_200;
    private static final Map<UUID, Map<String, Integer>> START_TICKS = new HashMap<>();

    private AbilityChargeTracker() {}

    /** Records a key-down edge. Duplicate starts do not reset the elapsed time. */
    public static boolean start(UUID playerId, String abilityType, int serverTick) {
        if (playerId == null || !ABILITY_TYPES.contains(abilityType)) return false;
        Map<String, Integer> playerStarts = START_TICKS.computeIfAbsent(playerId, ignored -> new HashMap<>());
        if (playerStarts.containsKey(abilityType)) return false;
        playerStarts.put(abilityType, serverTick);
        return true;
    }

    /**
     * Ends a server-observed interval. Missing starts and invalid/wrapped tick
     * intervals are rejected; very long holds are capped to keep downstream
     * ability implementations within a bounded input range.
     */
    public static OptionalInt finish(UUID playerId, String abilityType, int serverTick) {
        if (playerId == null || !ABILITY_TYPES.contains(abilityType)) return OptionalInt.empty();
        Map<String, Integer> playerStarts = START_TICKS.get(playerId);
        if (playerStarts == null) return OptionalInt.empty();
        Integer startedAt = playerStarts.remove(abilityType);
        if (playerStarts.isEmpty()) START_TICKS.remove(playerId);
        if (startedAt == null) return OptionalInt.empty();

        int elapsed = serverTick - startedAt;
        if (elapsed < 0) return OptionalInt.empty();
        return OptionalInt.of(Math.min(elapsed, MAX_TRACKED_HOLD_TICKS));
    }

    /** Clears any unfinished holds when the player disconnects. */
    public static void clear(UUID playerId) {
        if (playerId != null) START_TICKS.remove(playerId);
    }
}
