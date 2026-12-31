package net.samplecraft.superwars.duel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Server-thread-owned pending duel challenge book with expiry and one-pending-challenge-per-player rules. */
final class DuelChallengeTracker {
    record Invitation(UUID challengerId, UUID defenderId, DuelManager.DuelMode mode,
                      int betAmount, long expiresAtTick) {}

    private final Map<UUID, Invitation> byDefender = new HashMap<>();

    boolean issue(UUID challengerId, UUID defenderId, DuelManager.DuelMode mode,
                  int betAmount, long nowTick, long lifetimeTicks) {
        if (challengerId == null || defenderId == null || challengerId.equals(defenderId)
                || mode == null || lifetimeTicks <= 0 || betAmount < 0
                || (mode == DuelManager.DuelMode.BET ? betAmount == 0 : betAmount != 0)) return false;
        expire(nowTick);
        if (hasPlayer(challengerId) || hasPlayer(defenderId)) return false;
        long expiresAtTick = nowTick > Long.MAX_VALUE - lifetimeTicks
            ? Long.MAX_VALUE : nowTick + lifetimeTicks;
        byDefender.put(defenderId,
            new Invitation(challengerId, defenderId, mode, betAmount, expiresAtTick));
        return true;
    }

    Optional<Invitation> accept(UUID defenderId, long nowTick) {
        Invitation invitation = byDefender.remove(defenderId);
        if (invitation == null || nowTick >= invitation.expiresAtTick()) return Optional.empty();
        return Optional.of(invitation);
    }

    List<Invitation> expire(long nowTick) {
        List<Invitation> expired = new ArrayList<>();
        Iterator<Invitation> invitations = byDefender.values().iterator();
        while (invitations.hasNext()) {
            Invitation invitation = invitations.next();
            if (nowTick >= invitation.expiresAtTick()) {
                expired.add(invitation);
                invitations.remove();
            }
        }
        return expired;
    }

    boolean hasPlayer(UUID playerId) {
        return byDefender.containsKey(playerId)
            || byDefender.values().stream().anyMatch(invitation -> invitation.challengerId().equals(playerId));
    }

    List<Invitation> removePlayer(UUID playerId) {
        List<Invitation> removed = new ArrayList<>();
        byDefender.entrySet().removeIf(entry -> {
            boolean matches = entry.getKey().equals(playerId)
                || entry.getValue().challengerId().equals(playerId);
            if (matches) removed.add(entry.getValue());
            return matches;
        });
        return removed;
    }

    void clear() {
        byDefender.clear();
    }
}
