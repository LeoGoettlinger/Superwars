package net.samplecraft.superwars.duel;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-thread-owned snapshot of spectator state needed to safely leave spectating. */
final class DuelSpectatorTracker {
    record Session(UUID targetId, DuelManager.Duel duel, ResourceKey<Level> dimension,
                   Vec3 position, float yaw, float pitch, MobEffectInstance previousInvisibility) {}

    private final Map<UUID, Session> sessions = new HashMap<>();

    void start(UUID spectatorId, Session session) {
        if (spectatorId == null || session == null) throw new IllegalArgumentException("spectator session is required");
        sessions.put(spectatorId, session);
    }

    Session get(UUID spectatorId) {
        return sessions.get(spectatorId);
    }

    Session finish(UUID spectatorId) {
        return sessions.remove(spectatorId);
    }

    void clear() {
        sessions.clear();
    }
}
