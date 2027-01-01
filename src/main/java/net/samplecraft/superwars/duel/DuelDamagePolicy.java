package net.samplecraft.superwars.duel;

/** Pure rules for isolating player damage around active duels. */
final class DuelDamagePolicy {
    record DamageTotals(float peakHearts, float totalHearts) {}

    private DuelDamagePolicy() {}

    static boolean shouldAllow(boolean attackerInDuel, boolean victimInDuel,
                               boolean sameDuel, boolean activeDuel,
                               boolean samePlayer, float amount) {
        // Preserve ordinary combat when neither player is participating in a duel.
        if (!attackerInDuel && !victimInDuel) return true;
        // A duelist cannot attack outsiders, and outsiders cannot interfere with a duel.
        if (attackerInDuel != victimInDuel) return false;
        // Only a positive finite hit between distinct opponents in the same active duel is valid.
        return sameDuel && activeDuel && !samePlayer && Float.isFinite(amount) && amount > 0f;
    }

    static DamageTotals afterAppliedHit(float currentPeakHearts, float currentTotalHearts,
                                        float appliedDamage) {
        float peak = Float.isFinite(currentPeakHearts) ? Math.max(0f, currentPeakHearts) : 0f;
        float total = Float.isFinite(currentTotalHearts) ? Math.max(0f, currentTotalHearts) : 0f;
        if (!Float.isFinite(appliedDamage) || appliedDamage <= 0f) {
            return new DamageTotals(peak, total);
        }

        float hearts = appliedDamage / 2f;
        return new DamageTotals(Math.max(peak, hearts), safeDamageSum(total, hearts));
    }

    private static float safeDamageSum(float current, float increment) {
        double sum = (double) current + increment;
        return (float) Math.min(Float.MAX_VALUE, sum);
    }
}
