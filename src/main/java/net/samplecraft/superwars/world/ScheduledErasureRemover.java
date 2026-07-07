package net.samplecraft.superwars.world;

import net.samplecraft.superwars.quirk.impl.ErasureQuirk;

import java.util.*;

/** Removes Erasure effects after a scheduled delay. */
public class ScheduledErasureRemover {

    private record Removal(UUID playerId, int ticks) {}
    private static final List<Removal> SCHEDULED = Collections.synchronizedList(new ArrayList<>());

    public static void schedule(UUID playerId, int ticks) {
        SCHEDULED.add(new Removal(playerId, ticks));
    }

    public static void clearAll() { SCHEDULED.clear(); }

    public static void tick() {
        SCHEDULED.replaceAll(r -> new Removal(r.playerId(), r.ticks() - 1));
        SCHEDULED.removeIf(r -> {
            if (r.ticks() <= 0) {
                ErasureQuirk.ERASED_PLAYERS.remove(r.playerId());
                return true;
            }
            return false;
        });
    }
}
