package net.samplecraft.superwars.permission.provider;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/**
 * PermissionProvider — abstraction over permission systems.
 *
 * Implementations:
 *   VanillaPermissionProvider  — uses Minecraft op levels (fallback)
 *   LuckPermsProvider          — uses LuckPerms nodes (auto-detected)
 */
public interface PermissionProvider {

    /**
     * Check if a player has a specific permission node.
     *
     * @param player the player to check
     * @param node   the permission node (e.g. "superwars.duel")
     * @return true if the player has the permission
     */
    boolean hasPermission(ServerPlayer player, String node);

    /**
     * Check if a command source has a specific permission node.
     * Handles both player sources and console/command-block sources.
     *
     * @param source the command source
     * @param node   the permission node
     * @return true if the source has the permission
     */
    boolean hasPermission(CommandSourceStack source, String node);

    /**
     * @return the name of this permission provider for logging
     */
    String getName();

    /**
     * @return true if this provider is the LuckPerms integration
     */
    default boolean isLuckPerms() { return false; }
}
