package net.samplecraft.superwars.duel;

import java.util.UUID;

/** Dependency-free checks for pending duel challenge lifecycle and payload preservation. */
public final class DuelChallengeTrackerSelfTest {
    private DuelChallengeTrackerSelfTest() {}

    public static void main(String[] args) {
        DuelChallengeTracker tracker = new DuelChallengeTracker();
        UUID challenger = UUID.randomUUID();
        UUID defender = UUID.randomUUID();
        UUID thirdPlayer = UUID.randomUUID();
        UUID fourthPlayer = UUID.randomUUID();

        require(!tracker.issue(null, defender, DuelManager.DuelMode.CASUAL, 0, 0, 600),
            "A challenge without a challenger must be rejected");
        require(!tracker.issue(challenger, null, DuelManager.DuelMode.CASUAL, 0, 0, 600),
            "A challenge without a defender must be rejected");
        require(!tracker.issue(challenger, defender, DuelManager.DuelMode.CASUAL, 0, 0, 0),
            "A challenge must have a positive lifetime");
        require(!tracker.issue(challenger, defender, DuelManager.DuelMode.CASUAL, -1, 0, 600),
            "A challenge cannot carry a negative wager");

        require(tracker.issue(challenger, defender, DuelManager.DuelMode.BET, 75, 100, 600),
            "A valid bet challenge should be queued");
        require(!tracker.issue(challenger, thirdPlayer, DuelManager.DuelMode.CASUAL, 0, 101, 600),
            "A player cannot issue multiple pending challenges");
        require(!tracker.issue(thirdPlayer, defender, DuelManager.DuelMode.CASUAL, 0, 101, 600),
            "A player cannot receive multiple pending challenges");
        require(!tracker.issue(defender, defender, DuelManager.DuelMode.CASUAL, 0, 101, 600),
            "Self-challenges must be rejected");
        require(!tracker.issue(thirdPlayer, fourthPlayer, DuelManager.DuelMode.BET, 0, 101, 600),
            "A bet challenge must carry a positive stake");
        require(!tracker.issue(thirdPlayer, fourthPlayer, DuelManager.DuelMode.RANKED, 1, 101, 600),
            "Non-bet modes must not carry a stake");

        DuelChallengeTracker.Invitation invitation = tracker.accept(defender, 699)
            .orElseThrow(() -> new AssertionError("A challenge must remain valid until its expiry tick"));
        require(invitation.challengerId().equals(challenger)
                && invitation.defenderId().equals(defender)
                && invitation.mode() == DuelManager.DuelMode.BET
                && invitation.betAmount() == 75 && invitation.expiresAtTick() == 700,
            "Accepting a challenge must preserve its challenger, mode, stake, and deadline");
        require(!tracker.hasPlayer(challenger) && !tracker.hasPlayer(defender),
            "Accepting a challenge must release both participants from pending state");

        require(tracker.issue(challenger, defender, DuelManager.DuelMode.RANKED, 0, 1_000, 600),
            "A participant may issue another challenge after acceptance");
        require(tracker.accept(defender, 1_600).isEmpty(),
            "A challenge must be rejected at its exact expiry tick");
        require(!tracker.hasPlayer(challenger), "Expired challenges must release the challenger");

        require(tracker.issue(challenger, defender, DuelManager.DuelMode.CASUAL, 0, 2_000, 600),
            "A cleaned-up participant may challenge again");
        tracker.removePlayer(challenger);
        require(!tracker.hasPlayer(challenger) && !tracker.hasPlayer(defender),
            "Disconnect cleanup must remove pending challenges involving that player");

        require(tracker.issue(challenger, defender, DuelManager.DuelMode.CASUAL, 0, 3_000, 600),
            "A cleared tracker must accept a new challenge");
        tracker.removePlayer(defender);
        require(!tracker.hasPlayer(challenger) && !tracker.hasPlayer(defender),
            "Disconnect cleanup must also cancel challenges received by that player");

        DuelChallengeTracker overflowTracker = new DuelChallengeTracker();
        require(overflowTracker.issue(challenger, defender, DuelManager.DuelMode.CASUAL, 0,
                Long.MAX_VALUE - 1, 10), "Deadline arithmetic must safely handle near-overflow ticks");
        require(overflowTracker.accept(defender, Long.MAX_VALUE - 1).isPresent(),
            "An overflow-safe challenge deadline should remain valid before Long.MAX_VALUE");

        DuelChallengeTracker sweepTracker = new DuelChallengeTracker();
        UUID laterChallenger = UUID.randomUUID();
        UUID laterDefender = UUID.randomUUID();
        require(sweepTracker.issue(thirdPlayer, fourthPlayer, DuelManager.DuelMode.RANKED, 0, 40, 5),
            "A separate challenge should be available for expiry-sweeper coverage");
        require(sweepTracker.issue(laterChallenger, laterDefender, DuelManager.DuelMode.CASUAL, 0, 40, 10),
            "A later-expiring challenge should coexist with the first one");
        require(sweepTracker.expire(44).isEmpty() && sweepTracker.hasPlayer(thirdPlayer),
            "The expiry sweeper must preserve a challenge before its deadline");
        var swept = sweepTracker.expire(45);
        require(swept.size() == 1 && swept.getFirst().challengerId().equals(thirdPlayer)
                && swept.getFirst().defenderId().equals(fourthPlayer)
                && !sweepTracker.hasPlayer(thirdPlayer) && !sweepTracker.hasPlayer(fourthPlayer)
                && sweepTracker.hasPlayer(laterChallenger) && sweepTracker.hasPlayer(laterDefender),
            "The expiry sweeper must release only participants whose challenges reached their deadlines");
        var laterSwept = sweepTracker.expire(50);
        require(laterSwept.size() == 1 && laterSwept.getFirst().challengerId().equals(laterChallenger)
                && !sweepTracker.hasPlayer(laterChallenger) && !sweepTracker.hasPlayer(laterDefender),
            "A later batch expiry must return its metadata and release both participants");

        require(sweepTracker.issue(thirdPlayer, fourthPlayer, DuelManager.DuelMode.CASUAL, 0, 55, 5),
            "A swept participant should be free to challenge again");
        sweepTracker.clear();
        require(!sweepTracker.hasPlayer(thirdPlayer) && !sweepTracker.hasPlayer(fourthPlayer),
            "Clearing the tracker must release every pending participant");

        DuelChallengeTracker replacementTracker = new DuelChallengeTracker();
        UUID replacementDefender = UUID.randomUUID();
        require(replacementTracker.issue(challenger, defender, DuelManager.DuelMode.CASUAL, 0, 0, 5),
            "The replacement scenario should begin with a valid challenge");
        require(replacementTracker.issue(challenger, replacementDefender,
                DuelManager.DuelMode.RANKED, 0, 5, 5),
            "Issuing at an old challenge's expiry tick should expire it before enforcing exclusivity");
        require(!replacementTracker.hasPlayer(defender) && replacementTracker.hasPlayer(challenger)
                && replacementTracker.hasPlayer(replacementDefender),
            "A replacement challenge must release the old defender and reserve the new participants");

        verifySpectatorReturnSnapshots();
        System.out.println("PASS: duel challenges preserve mode/stake, expire, and spectator return snapshots are retained");
    }

    private static void verifySpectatorReturnSnapshots() {
        DuelSpectatorTracker tracker = new DuelSpectatorTracker();
        UUID spectator = UUID.randomUUID();
        UUID firstTarget = UUID.randomUUID();
        UUID nextTarget = UUID.randomUUID();
        var overworld = net.minecraft.resources.ResourceKey.<net.minecraft.world.level.Level>create(
            net.minecraft.core.registries.Registries.DIMENSION,
            net.minecraft.resources.Identifier.parse("minecraft:overworld"));
        var nether = net.minecraft.resources.ResourceKey.<net.minecraft.world.level.Level>create(
            net.minecraft.core.registries.Registries.DIMENSION,
            net.minecraft.resources.Identifier.parse("minecraft:the_nether"));
        var first = new DuelSpectatorTracker.Session(firstTarget, null,
            overworld, new net.minecraft.world.phys.Vec3(12.5, 64, -9), 90f, 15f, null);
        tracker.start(spectator, first);
        require(tracker.get(spectator) == first
                && tracker.get(spectator).dimension().equals(overworld),
            "A spectator session must retain the original return dimension, position, and target");

        var replacement = new DuelSpectatorTracker.Session(nextTarget, null,
            nether, new net.minecraft.world.phys.Vec3(-20, 70, 33), -45f, 5f, null);
        tracker.start(spectator, replacement);
        require(tracker.get(spectator) == replacement
                && tracker.get(spectator).dimension().equals(nether),
            "Replacing a spectator session must retain the new target and return dimension snapshot");
        require(tracker.finish(spectator) == replacement && tracker.get(spectator) == null,
            "Finishing spectating must return and remove its restoration snapshot");
        tracker.start(spectator, first);
        tracker.clear();
        require(tracker.get(spectator) == null,
            "World cleanup must discard outstanding spectator snapshots");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
