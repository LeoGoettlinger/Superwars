package net.samplecraft.superwars.duel;

/** Pure rules for isolating player damage around active duels. */
final class DuelDamagePolicy {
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
}
