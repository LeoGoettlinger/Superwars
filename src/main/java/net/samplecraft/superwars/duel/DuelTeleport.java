package net.samplecraft.superwars.duel;

import java.util.Set;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;

/** Cross-dimension-safe server-side player teleport helper for duel flows. */
final class DuelTeleport {
    private DuelTeleport() {}

    static boolean teleport(ServerPlayer player, ResourceKey<Level> dimension,
                            double x, double y, double z, float yaw, float pitch) {
        if (dimension == null || !(player.level() instanceof ServerLevel currentLevel)) return false;
        var server = currentLevel.getServer();
        if (server == null) return false;
        ServerLevel destination = server.getLevel(dimension);
        if (destination == null) return false;
        player.teleportTo(destination, x, y, z, Set.<RelativeMovement>of(), yaw, pitch);
        return true;
    }
}
