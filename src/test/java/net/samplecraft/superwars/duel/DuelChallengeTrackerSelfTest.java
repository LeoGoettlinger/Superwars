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

        System.out.println("PASS: duel challenges preserve mode/stake, enforce exclusivity, expire, and clean up");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
