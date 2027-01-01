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
