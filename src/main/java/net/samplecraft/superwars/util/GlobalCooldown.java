package net.samplecraft.superwars.util;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Global Cooldown (GCD) system.
 *
 * After ANY ability activation, all other abilities are locked for
 * GCD_TICKS ticks (default: 10 ticks = 0.5 seconds).
 *
 * This prevents animation-cancelling combos and rapid ability cycling.
 * Universal abilities share the same GCD pool as Quirk abilities.
 *
 * GCD is bypassed for:
 *   - Toggle abilities (Hardening, Full Cowling, Invisibility) — these
 *     have their own internal cooldowns.
 *   - Passive ticks (ManaComponent, QuirkComponent.tickActive)
 */
public class GlobalCooldown {

    public static final int GCD_TICKS = 10; // 0.5 seconds

    private static final Map<UUID, Integer> GCD_MAP = new ConcurrentHashMap<>();

    /** Returns true if the player is in a global cooldown and cannot use any ability. */
    public static boolean isOnGcd(UUID playerUuid) {
        return GCD_MAP.getOrDefault(playerUuid, 0) > 0;
    }

    /** Trigger the global cooldown for a player after a successful ability use. */
    public static void trigger(UUID playerUuid) {
        GCD_MAP.put(playerUuid, GCD_TICKS);
    }

    /** Tick down all GCDs. Called from SuperwarsTicker every server tick. */
    public static void tickAll() {
        GCD_MAP.replaceAll((uuid, ticks) -> Math.max(0, ticks - 1));
        GCD_MAP.entrySet().removeIf(e -> e.getValue() <= 0);
    }

    /** Get remaining GCD ticks for HUD display. */
    public static int getRemaining(UUID playerUuid) {
        return GCD_MAP.getOrDefault(playerUuid, 0);
    }

    /** Force-clear GCD for one player (e.g. on death, duel end). */
    public static void clear(UUID playerUuid) { GCD_MAP.remove(playerUuid); }

    /** Clear all GCDs (called on server stop). */
    public static void clearAll() { GCD_MAP.clear(); }
}
