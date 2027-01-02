package net.samplecraft.superwars.party;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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
        require(PartyInvitePolicy.canJoin(false, false)
                && !PartyInvitePolicy.canJoin(true, false)
                && !PartyInvitePolicy.canJoin(false, true),
            "Accepting an invite must recheck existing membership and current party capacity");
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

        UUID savedPartyId = UUID.randomUUID();
        UUID savedLeaderId = UUID.randomUUID();
        UUID savedMemberId = UUID.randomUUID();
        CompoundTag savedParty = new CompoundTag();
        savedParty.putString("id", savedPartyId.toString());
        savedParty.putString("leader", savedLeaderId.toString());
        savedParty.putBoolean("sharedMana", true);
        ListTag savedMembers = new ListTag();
        CompoundTag leaderEntry = new CompoundTag();
        leaderEntry.putString("uuid", savedLeaderId.toString());
        leaderEntry.putString("name", "SavedLeader");
        savedMembers.add(leaderEntry);
        CompoundTag memberEntry = new CompoundTag();
        memberEntry.putString("uuid", savedMemberId.toString());
        memberEntry.putString("name", "SavedMember");
        savedMembers.add(memberEntry);
        savedParty.put("members", savedMembers);
        PartyManager.Party restoredParty = PartyManager.restoreParty(savedParty);
        require(restoredParty != null && restoredParty.id.equals(savedPartyId)
                && restoredParty.leaderUuid.equals(savedLeaderId)
                && restoredParty.members.size() == 2
                && "SavedMember".equals(restoredParty.memberNames.get(savedMemberId))
                && restoredParty.sharedManaMode,
            "Party persistence restore must preserve the saved id, leader, members, names, and shared mana setting");

        CompoundTag malformedParty = new CompoundTag();
        malformedParty.putString("id", "bad id");
        malformedParty.putString("leader", "not a uuid");
        malformedParty.put("members", new ListTag());
        require(PartyManager.restoreParty(malformedParty) == null,
            "A malformed persisted party must be skipped instead of aborting all party loading");
        UUID recoveryMemberId = UUID.randomUUID();
        ListTag recoverableMembers = new ListTag();
        CompoundTag recoverableMember = new CompoundTag();
        recoverableMember.putString("uuid", recoveryMemberId.toString());
        recoverableMember.putString("name", "RecoveryMember");
        recoverableMembers.add(recoverableMember);
        CompoundTag invalidMember = new CompoundTag();
        invalidMember.putString("uuid", "bad uuid");
        recoverableMembers.add(invalidMember);
        CompoundTag duplicateMember = new CompoundTag();
        duplicateMember.putString("uuid", recoveryMemberId.toString());
        duplicateMember.putString("name", "DuplicateName");
        recoverableMembers.add(duplicateMember);
        CompoundTag malformedLeaderParty = new CompoundTag();
        malformedLeaderParty.putString("leader", "bad leader");
        malformedLeaderParty.put("members", recoverableMembers);
        PartyManager.Party recoveredParty = PartyManager.restoreParty(malformedLeaderParty);
        require(recoveredParty != null && recoveredParty.leaderUuid.equals(recoveryMemberId)
                && recoveredParty.members.size() == 1
                && "RecoveryMember".equals(recoveredParty.memberNames.get(recoveryMemberId)),
            "Malformed member entries must be ignored and leadership must recover to a valid member");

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
