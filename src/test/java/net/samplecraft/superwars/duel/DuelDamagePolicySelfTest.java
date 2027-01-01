package net.samplecraft.superwars.duel;

/** Regression matrix for player-vs-player damage isolation during duels. */
public final class DuelDamagePolicySelfTest {
    private DuelDamagePolicySelfTest() {}

    public static void main(String[] args) {
        expect(false, false, false, false, false, true, Float.NaN,
            "Ordinary non-duel combat must not be restricted by duel-only validation");
        expect(false, true, false, false, false, false, 4f,
            "An outsider must not damage a duelist");
        expect(true, false, false, false, false, false, 4f,
            "A duelist must not damage an outsider");
        expect(true, true, true, false, false, false, 4f,
            "Participants must not deal damage during warmup");
        expect(true, true, false, true, false, false, 4f,
            "Players in different duels must not damage each other");
        expect(true, true, true, true, true, false, 4f,
            "A player must not damage themselves as a duel opponent");
        expect(true, true, true, true, false, true, 4f,
            "Distinct opponents in the same active duel may deal damage");

        expect(true, true, true, true, false, false, 0f,
            "Zero damage must not be treated as a duel hit");
        expect(true, true, true, true, false, false, -1f,
            "Negative damage must not be treated as a duel hit");
        expect(true, true, true, true, false, false, Float.NaN,
            "NaN damage must not be treated as a duel hit");
        expect(true, true, true, true, false, false, Float.POSITIVE_INFINITY,
            "Infinite damage must not be treated as a duel hit");

        System.out.println("PASS: duel damage policy permits only valid active-opponent hits");
    }

    private static void expect(boolean attackerInDuel, boolean victimInDuel,
                               boolean sameDuel, boolean activeDuel, boolean samePlayer,
                               boolean expected, float amount, String message) {
        boolean actual = DuelDamagePolicy.shouldAllow(attackerInDuel, victimInDuel,
            sameDuel, activeDuel, samePlayer, amount);
        if (actual != expected) {
            throw new AssertionError(message + " (expected " + expected + ", got " + actual + ")");
        }
    }
}
