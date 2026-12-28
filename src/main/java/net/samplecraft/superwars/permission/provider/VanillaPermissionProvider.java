package net.samplecraft.superwars.permission.provider;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.PermissionsConfig;
import net.samplecraft.superwars.permission.SuperwarsPermission;

/**
 * VanillaPermissionProvider — fallback using Minecraft operator levels.
 *
 * Maps each permission node to a required op level defined in permissions.json.
 *
 * Default mapping:
 *   Player permissions (use, quests, duel, party, stats, etc.) → op level 0 (everyone)
 *   Admin permissions  (quirk.assign, mp.give, etc.)           → op level 2 (default admin)
 *   superwars.*        (superadmin)                             → op level 4 (owner)
 *
 * Op levels in vanilla:
 *   0 = everyone (including non-ops)
 *   1 = bypass spawn protection
 *   2 = use cheats, /gamemode, /give
 *   3 = /kick, /ban, /op
 *   4 = /stop, /whitelist, RCON
 */
public class VanillaPermissionProvider implements PermissionProvider {

    @Override
    public boolean hasPermission(ServerPlayer player, String node) {
        int required = getRequiredLevel(node);
        // Level 0 = everyone
        if (required == 0) return true;
        // Match the configured vanilla operator level through Minecraft's 26.3 permission API.
        try { return hasVanillaCommandLevel(player.permissions(), required); } catch (Exception e) { return false; }
    }

    @Override
    public boolean hasPermission(CommandSourceStack source, String node) {
        int required = getRequiredLevel(node);
        if (!source.isPlayer()) return true;
        try { return hasVanillaCommandLevel(source.permissions(), required); } catch(Exception e) { return false; }
    }

    @Override
    public String getName() { return "Vanilla (Op Levels)"; }

    /** Check a vanilla command permission level using the Minecraft 26.3 permission model. */
    public static boolean hasVanillaCommandLevel(PermissionSet permissions, int level) {
        return permissions.hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(level)));
    }

    /**
     * Determine the required op level for a permission node.
     * Reads from permissions.json if configured, falls back to defaults.
     */
    private int getRequiredLevel(String node) {
        return requiredLevelFor(node, ConfigManager.getPermissions());
    }

    static int requiredLevelFor(String node, PermissionsConfig cfg) {
        // Check per-node override in permissions.json first
        if (cfg.nodeOpLevelOverrides.containsKey(node)) {
            return cfg.nodeOpLevelOverrides.get(node);
        }

        // Superadmin wildcard
        if (node.equals(SuperwarsPermission.ALL)) return 4;

        // All admin nodes → configured admin level (default: 2)
        if (node.startsWith("superwars.admin")) return cfg.defaultAdminOpLevel;

        // All player nodes → 0 (everyone)
        return 0;
    }
}
