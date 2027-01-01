package net.samplecraft.superwars.duel;

/** Dependency-free checks for configured post-duel health restoration. */
public final class DuelArenaPolicySelfTest {
    private DuelArenaPolicySelfTest() {}

    public static void main(String[] args) {
        require(DuelArenaPolicy.hasCompleteArena(0d, 64d, 0d, 10d, 64d, 0d),
            "A complete arena must permit legitimate zero X/Z coordinates");
        require(!DuelArenaPolicy.hasCompleteArena(0d, 64d, 0d, 10d, 0d, 0d)
                && !DuelArenaPolicy.hasCompleteArena(0d, 64d, Double.NaN, 10d, 64d, 0d),
            "An incomplete or non-finite arena must fall back to in-place dueling");
        require(DuelArenaPolicy.restoredHealth(2f, 20f, 6f) == 6f,
            "The configured post-duel minimum must replace lower saved health");
        require(DuelArenaPolicy.restoredHealth(12f, 20f, 6f) == 12f,
            "A saved health value above the configured minimum must be preserved");
        require(DuelArenaPolicy.restoredHealth(2f, 4f, 8f) == 4f,
            "The configured minimum must not exceed maximum health");
        require(DuelArenaPolicy.restoredHealth(Float.NaN, 20f, Float.NaN) == 8f,
            "Non-finite saved health and config values must fall back to a safe default");
        require(DuelArenaPolicy.restoredHealth(-2f, 20f, -1f) == 0f,
            "Negative health values must not be restored");
        System.out.println("PASS: duel arena restoration policy respects health bounds");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
