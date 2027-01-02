package net.samplecraft.superwars.duel;

/** Runtime-safe bounds for duel settings that directly control timing and wagers. */
final class DuelConfigPolicy {
    private DuelConfigPolicy() {}

    static int challengeLifetimeTicks(int seconds) {
        int safeSeconds = seconds >= 1 && seconds <= 3_600 ? seconds : 30;
        return safeSeconds * 20;
    }

    static int warmupTicks(int ticks) {
        return ticks >= 0 && ticks <= 1_200 ? ticks : 80;
    }

    static int warmupEffectTicks(int ticks) {
        return Math.max(1, warmupTicks(ticks));
    }

    static boolean hasConfiguredArena(net.samplecraft.superwars.config.DuelsConfig config) {
        return config != null && DuelArenaPolicy.hasCompleteArena(
            config.arenaPos1X, config.arenaPos1Y, config.arenaPos1Z,
            config.arenaPos2X, config.arenaPos2Y, config.arenaPos2Z);
    }

    static boolean canStartInPlace(boolean sameDimension,
            net.samplecraft.superwars.config.DuelsConfig config) {
        return sameDimension || hasConfiguredArena(config);
    }

    static int maxDurationTicks(int seconds) {
        int safeSeconds = seconds >= 1 && seconds <= 3_600 ? seconds : 120;
        return safeSeconds * 20;
    }

    static int maximumBet(int configuredMaximum) {
        return configuredMaximum >= 0 ? configuredMaximum : 500;
    }

    static boolean betWithinLimit(int bet, int configuredMaximum) {
        int maximum = maximumBet(configuredMaximum);
        return bet > 0 && (maximum == 0 || bet <= maximum);
    }

    static float defeatHealthThreshold(float configuredThreshold) {
        return Float.isFinite(configuredThreshold)
                && configuredThreshold >= 0f && configuredThreshold <= 1_000f
            ? configuredThreshold : 4f;
    }

    static boolean isolateDamage(net.samplecraft.superwars.config.DuelsConfig config) {
        return config == null || config.isolateDuelDamage;
    }

    static boolean broadcastResults(net.samplecraft.superwars.config.DuelsConfig config) {
        return config == null || config.broadcastResults;
    }

    static boolean broadcastEloChanges(net.samplecraft.superwars.config.DuelsConfig config) {
        return config == null || config.broadcastEloChanges;
    }

    static int drawReward(int configuredReward) {
        return configuredReward >= 0 && configuredReward <= 1_000_000 ? configuredReward : 15;
    }
}
