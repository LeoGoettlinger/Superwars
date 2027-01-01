package net.samplecraft.superwars.party;

/** Pure party MP bonus calculation with overflow-safe configuration bounds. */
final class PartyBonusPolicy {
    private PartyBonusPolicy() {}

    static int bonusPercent(int partySize, int perExtraMemberPercent, int maximumBonusPercent) {
        if (partySize <= 1 || perExtraMemberPercent <= 0 || maximumBonusPercent <= 0) return 0;
        long uncapped = (long) (partySize - 1) * perExtraMemberPercent;
        return (int) Math.min(uncapped, (long) maximumBonusPercent);
    }

    static float multiplier(int partySize, int perExtraMemberPercent, int maximumBonusPercent) {
        return 1f + bonusPercent(partySize, perExtraMemberPercent, maximumBonusPercent) / 100f;
    }
}
