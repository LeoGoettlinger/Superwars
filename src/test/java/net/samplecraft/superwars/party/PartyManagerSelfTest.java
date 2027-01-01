package net.samplecraft.superwars.party;

import java.util.UUID;

/** Dependency-free checks for party bonuses and offline member cleanup state. */
public final class PartyManagerSelfTest {
    private PartyManagerSelfTest() {}

    public static void main(String[] args) {
        require(PartyBonusPolicy.bonusPercent(1, 15, 75) == 0,
            "A solo party must not receive an extra-member bonus");
        require(PartyBonusPolicy.bonusPercent(2, 15, 75) == 15
                && PartyBonusPolicy.bonusPercent(4, 15, 75) == 45,
            "Party MP bonus must scale by members beyond the first");
        require(PartyBonusPolicy.bonusPercent(16, 15, 75) == 75,
            "Party MP bonus must obey its configured total cap");
        require(PartyBonusPolicy.bonusPercent(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE)
                == Integer.MAX_VALUE,
            "Bonus calculation must not overflow at extreme party/config values");
        require(PartyBonusPolicy.multiplier(4, -5, 75) == 1f
                && PartyBonusPolicy.multiplier(4, 15, -1) == 1f,
            "Invalid negative bonus settings must never reduce MP rewards");
        require(PartyQuestPolicy.isShareable("kill_elder_guardian", null)
                && !PartyQuestPolicy.isShareable("complete_daily", null),
            "Default party quest-sharing types must be enforced case-insensitively");
        require(PartyQuestPolicy.isShareable("COMPLETE_DAILY", new String[]{" complete_daily "})
                && !PartyQuestPolicy.isShareable("KILL_ELDER_GUARDIAN", new String[]{"COMPLETE_DAILY"})
                && !PartyQuestPolicy.isShareable("SURVIVE_RAID", new String[0]),
            "Party quest-sharing configuration must support custom allowlists and explicit disablement");

        float[] balanced = SharedManaPolicy.distribute(50d, new float[]{100f, 100f});
        require(Math.abs(balanced[0] - 25f) < 0.001f && Math.abs(balanced[1] - 25f) < 0.001f,
            "Shared Mana should be distributed evenly when pool capacities match");
        float[] unequal = SharedManaPolicy.distribute(400d, new float[]{100f, 300f});
        require(Math.abs(unequal[0] - 100f) < 0.001f && Math.abs(unequal[1] - 300f) < 0.001f
                && Math.abs(unequal[0] + unequal[1] - 400f) < 0.001f,
            "Shared Mana distribution must conserve the pool when member capacities differ");
        float[] bounded = SharedManaPolicy.distribute(1_000d, new float[]{10f, 20f});
        require(bounded[0] == 10f && bounded[1] == 20f,
            "Shared Mana must never exceed aggregate member capacity");

        UUID leader = UUID.randomUUID();
        UUID offlineMember = UUID.randomUUID();
        PartyManager.Party party = new PartyManager.Party(leader, "Leader");
        party.members.add(offlineMember);
        party.memberNames.put(offlineMember, "OfflinePlayer");
        party.offlineTicks.put(offlineMember, 100);
        String savedName = party.removeMemberRecord(offlineMember);
        require("OfflinePlayer".equals(savedName)
                && !party.members.contains(offlineMember)
                && !party.memberNames.containsKey(offlineMember)
                && !party.offlineTicks.containsKey(offlineMember),
            "Offline cleanup must preserve the display name before deleting membership metadata");

        System.out.println("PASS: party bonus caps and offline member cleanup are valid");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
