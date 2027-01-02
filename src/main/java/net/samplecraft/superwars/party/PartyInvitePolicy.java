package net.samplecraft.superwars.party;

/** Revalidates mutable party membership when an invitation is accepted. */
final class PartyInvitePolicy {
    private PartyInvitePolicy() {}

    static boolean canJoin(boolean alreadyInParty, boolean partyFull) {
        return !alreadyInParty && !partyFull;
    }
}
