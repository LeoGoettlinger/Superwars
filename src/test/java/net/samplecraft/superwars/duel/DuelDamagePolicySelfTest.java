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

        DuelDamagePolicy.DamageTotals totals = DuelDamagePolicy.afterAppliedHit(0f, 0f, 10f);
        require(totals.peakHearts() == 5f && totals.totalHearts() == 5f,
            "Applied damage should be converted from health points to hearts");
        totals = DuelDamagePolicy.afterAppliedHit(totals.peakHearts(), totals.totalHearts(), 4f);
        require(totals.peakHearts() == 5f && totals.totalHearts() == 7f,
            "Peak damage should retain the largest hit while total damage accumulates");
        for (float invalid : new float[]{0f, -1f, Float.NaN, Float.POSITIVE_INFINITY}) {
            DuelDamagePolicy.DamageTotals unchanged = DuelDamagePolicy.afterAppliedHit(
                totals.peakHearts(), totals.totalHearts(), invalid);
            require(unchanged.equals(totals), "Invalid applied hits must not change duel damage totals");
        }

        DuelDamagePolicy.DamageTotals huge = DuelDamagePolicy.afterAppliedHit(0f, 0f, Float.MAX_VALUE);
        huge = DuelDamagePolicy.afterAppliedHit(huge.peakHearts(), huge.totalHearts(), Float.MAX_VALUE);
        huge = DuelDamagePolicy.afterAppliedHit(huge.peakHearts(), huge.totalHearts(), Float.MAX_VALUE);
        require(Float.isFinite(huge.totalHearts()) && huge.totalHearts() == Float.MAX_VALUE,
            "Repeated extreme applied hits must saturate the total instead of overflowing");
        DuelDamagePolicy.DamageTotals sanitized = DuelDamagePolicy.afterAppliedHit(
            Float.NaN, -2f, Float.NaN);
        require(sanitized.peakHearts() == 0f && sanitized.totalHearts() == 0f,
            "Invalid existing damage totals must be normalized");

        System.out.println("PASS: duel damage policy and applied-hit accounting reject invalid damage and saturate totals");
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

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
