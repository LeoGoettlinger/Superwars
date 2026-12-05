package net.samplecraft.superwars.permission.provider;

import net.luckperms.api.LuckPerms;
// LuckPermsProvider accessed via Class.forName to avoid name conflict
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.permission.SuperwarsPermission;

import java.util.UUID;

/**
 * LuckPermsProvider — LuckPerms integration for Superwars permission nodes.
 *
 * Auto-detected when LuckPerms is installed on the server.
 * Falls back to VanillaPermissionProvider if LuckPerms is unavailable.
 *
 * SETUP with LuckPerms:
 *
 *   Grant all player features to a group:
 *     /lp group default permission set superwars.use true
 *     /lp group default permission set superwars.quests true
 *     /lp group default permission set superwars.duel true
 *     /lp group default permission set superwars.party true
 *     /lp group default permission set superwars.stats true
 *     /lp group default permission set superwars.stats.others true
 *     /lp group default permission set superwars.training true
 *     /lp group default permission set superwars.upgrades true
 *     /lp group default permission set superwars.universal.rasengan true
 *     /lp group default permission set superwars.universal.chidori true
 *     /lp group default permission set superwars.universal.shadow_clone true
 *
 *   Restrict Domain Expansions to VIP:
 *     /lp group default permission set superwars.universal.infinite_void false
 *     /lp group vip permission set superwars.universal.infinite_void true
 *
 *   Grant admin permissions:
 *     /lp group admin permission set superwars.admin true
 *     (or individual nodes: superwars.admin.mp.give, superwars.admin.quirk.assign, etc.)
 *
 *   Grant everything to owner:
 *     /lp group owner permission set superwars.* true
 *
 * TIP: Use permission.json > default_player_permissions to auto-grant
 *      player permissions without needing manual LuckPerms setup.
 */
public class LuckPermsProvider implements PermissionProvider {

    private LuckPerms luckPerms;

    public LuckPermsProvider() {
        try {
            luckPerms = (LuckPerms) Class.forName("net.luckperms.api.LuckPermsProvider")
                .getMethod("getProvider").invoke(null);
            SuperwarsMain.LOGGER.info("[Permissions] LuckPerms {} detected and active.",
                luckPerms.getPluginMetadata().getVersion());
        } catch (Exception e) {
            throw new IllegalStateException("LuckPerms not available: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean hasPermission(ServerPlayer player, String node) {
        try {
            User user = luckPerms.getUserManager().getUser(player.getUUID());
            if (user == null) {
                // User not loaded yet — fall back to vanilla check
                try { return VanillaPermissionProvider.hasVanillaCommandLevel(player.permissions(), 2); } catch (Exception e) { return false; }
            }
            return user.getCachedData()
                .getPermissionData(QueryOptions.nonContextual())
                .checkPermission(node)
                .asBoolean();
        } catch (Exception e) {
            SuperwarsMain.LOGGER.warn("[Permissions] LuckPerms check failed for {}/{}: {}",
                player.getName().getString(), node, e.getMessage());
            // Safe fallback
            try { return VanillaPermissionProvider.hasVanillaCommandLevel(player.permissions(), 2); } catch (Exception ex) { return false; }
        }
    }

    @Override
    public boolean hasPermission(CommandSourceStack source, String node) {
        // Console always has all permissions
        if (!source.isPlayer()) return true;

        try {
            ServerPlayer player = source.getPlayer();
            if (player == null) return true;
            return hasPermission(player, node);
        } catch (Exception e) {
            try { return !source.isPlayer() || VanillaPermissionProvider.hasVanillaCommandLevel(source.permissions(), 2); } catch(Exception ex) { return false; }
        }
    }

    @Override
    public String  getName()       { return "LuckPerms " + luckPerms.getPluginMetadata().getVersion(); }
    @Override
    public boolean isLuckPerms()   { return true; }
}
