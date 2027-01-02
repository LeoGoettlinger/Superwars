package net.samplecraft.superwars.duel;

/** Pure validation and calculation bounds for configurable duel ELO settings. */
final class DuelEloPolicy {
    static final int DEFAULT_STARTING_ELO = 1_000;
    static final int DEFAULT_K_FACTOR = 32;
    static final int MAX_ELO = 10_000;

    private DuelEloPolicy() {}

    static int minimumElo(int configuredMinimum) {
        return configuredMinimum >= 0 && configuredMinimum <= MAX_ELO ? configuredMinimum : 0;
    }

    static int startingElo(int configuredStarting, int configuredMinimum) {
        int minimum = minimumElo(configuredMinimum);
        int safeStarting = configuredStarting >= 0 && configuredStarting <= MAX_ELO
            ? configuredStarting : DEFAULT_STARTING_ELO;
        return Math.max(minimum, safeStarting);
    }

    static int kFactor(int configuredKFactor) {
        return configuredKFactor >= 0 && configuredKFactor <= 1_000
            ? configuredKFactor : DEFAULT_K_FACTOR;
    }

    static int bound(long elo, int configuredMinimum) {
        int minimum = minimumElo(configuredMinimum);
        return (int) Math.max(minimum, Math.min(MAX_ELO, elo));
    }
}
