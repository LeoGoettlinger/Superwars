package net.samplecraft.superwars.duel;

/** Pure normalization for configurable post-duel restoration behavior. */
final class DuelArenaPolicy {
    private static final float DEFAULT_MINIMUM_HEALTH = 8f;

    private DuelArenaPolicy() {}

    static boolean hasCompleteArena(double x1, double y1, double z1,
                                    double x2, double y2, double z2) {
        return y1 != 0d && y2 != 0d
            && Double.isFinite(x1) && Double.isFinite(y1) && Double.isFinite(z1)
            && Double.isFinite(x2) && Double.isFinite(y2) && Double.isFinite(z2);
    }

    static float restoredHealth(float savedHealth, float maximumHealth, float configuredMinimum) {
        float safeMaximum = Float.isFinite(maximumHealth) && maximumHealth >= 0f ? maximumHealth : 20f;
        float minimum = Float.isFinite(configuredMinimum)
            ? Math.max(0f, Math.min(configuredMinimum, safeMaximum))
            : Math.min(DEFAULT_MINIMUM_HEALTH, safeMaximum);
        float safeSaved = Float.isFinite(savedHealth)
            ? Math.max(0f, Math.min(savedHealth, safeMaximum)) : 0f;
        return Math.max(minimum, safeSaved);
    }
}
