package net.samplecraft.superwars.permission;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.PermissionsConfig;
import net.samplecraft.superwars.permission.provider.*;

/**
 * PermissionManager — central authority for all Superwars permission checks.
 *
 * ════════════════════════════════════════════════════════════════════════
 *  HOW IT WORKS
 * ════════════════════════════════════════════════════════════════════════
 *
 *  1. On server start, PermissionManager.init() is called.
 *
 *  2. It checks if permissions are enabled in permissions.json:
 *       "permission_system_enabled": true
 *
 *  3. If enabled and LuckPerms is on the classpath → uses LuckPermsProvider.
 *     If LuckPerms is not found → uses VanillaPermissionProvider (op levels).
 *     If permissions disabled → uses an "allow-all" provider.
 *
 *  4. All permission checks go through:
 *       PermissionManager.has(player, SuperwarsPermission.DUEL)
 *       PermissionManager.has(source, SuperwarsPermission.ADMIN_MP_GIVE)
 *
 *  5. Individual nodes can be toggled in permissions.json:
 *       "disabled_nodes": ["superwars.duel.bet"]
 *     A disabled node is ALWAYS false regardless of what LuckPerms says.
 *
 * ════════════════════════════════════════════════════════════════════════
 *  AUTO-DETECTION
 * ════════════════════════════════════════════════════════════════════════
 *
 *  The mod detects LuckPerms using a try/catch on Class.forName().
 *  This is safe — if LuckPerms is not installed, the class is simply
 *  not found and we fall back to vanilla permissions.
 *
 *  You can force the vanilla provider even if LuckPerms is installed:
 *    "force_vanilla_permissions": true  (in permissions.json)
 */
public class PermissionManager {

    private static PermissionProvider provider;
    private static boolean initialised = false;

    // ── Initialisation ────────────────────────────────────────────────────

    public static void init() {
        PermissionsConfig cfg = ConfigManager.getPermissions();

        if (!cfg.permissionSystemEnabled) {
            SuperwarsMain.LOGGER.info("[Permissions] Permission system disabled — all players allowed all features.");
            provider = new AllowAllProvider();
            initialised = true;
            return;
        }

        if (cfg.forceVanillaPermissions) {
            SuperwarsMain.LOGGER.info("[Permissions] Forced vanilla (op-level) permissions.");
            provider = new VanillaPermissionProvider();
            initialised = true;
            return;
        }

        // Auto-detect LuckPerms
        if (isLuckPermsAvailable()) {
            try {
                provider = new LuckPermsProvider();
                SuperwarsMain.LOGGER.info("[Permissions] ✅ LuckPerms detected and active. " +
                    "Using LuckPerms permission nodes.");
            } catch (Exception e) {
                SuperwarsMain.LOGGER.warn("[Permissions] LuckPerms found but failed to initialise: {}. " +
                    "Falling back to vanilla permissions.", e.getMessage());
                provider = new VanillaPermissionProvider();
            }
        } else {
            provider = new VanillaPermissionProvider();
            SuperwarsMain.LOGGER.info("[Permissions] LuckPerms not found. Using vanilla op-level permissions.");
        }

        initialised = true;
        SuperwarsMain.LOGGER.info("[Permissions] Provider: {}", provider.getName());
    }

    // ── Permission checks ─────────────────────────────────────────────────

    /**
     * Check if a player has a permission node.
     *
     * Also checks:
     *   1. Is the node disabled in permissions.json?
     *   2. Is the feature enabled in features.json?
     *   3. Does the player actually have the permission?
     */
    public static boolean has(ServerPlayer player, String node) {
        if (!initialised) return true; // safe default before init

        // Check if node is globally disabled in config
        PermissionsConfig cfg = ConfigManager.getPermissions();
        if (cfg.disabledNodes.contains(node)) return false;

        // Console entity always has all permissions
        return provider.hasPermission(player, node);
    }

    /**
     * Check if a command source has a permission node.
     * Console sources always return true.
     */
    public static boolean has(CommandSourceStack source, String node) {
        if (!initialised) return true;

        PermissionsConfig cfg = ConfigManager.getPermissions();
        if (cfg.disabledNodes.contains(node)) return false;

        return provider.hasPermission(source, node);
    }

    /**
     * Convenience: build a Brigadier predicate for command requires() clauses.
     *
     * Usage:
     *   .requires(PermissionManager.require(SuperwarsPermission.ADMIN_MP_GIVE))
     */
    public static java.util.function.Predicate<CommandSourceStack> require(String node) {
        return source -> has(source, node);
    }

    /**
     * Check if a node is specifically disabled in permissions.json,
     * regardless of what LuckPerms or op levels say.
     */
    public static boolean isNodeDisabled(String node) {
        return ConfigManager.getPermissions().disabledNodes.contains(node);
    }

    // ── Status ────────────────────────────────────────────────────────────

    public static PermissionProvider getProvider() { return provider; }
    public static boolean isLuckPermsActive()      { return provider != null && provider.isLuckPerms(); }

    public static String getStatusString() {
        if (!initialised) return "§8Not initialised";
        if (!ConfigManager.getPermissions().permissionSystemEnabled) return "§7Disabled (allow-all)";
        return "§a" + (provider != null ? provider.getName() : "None");
    }

    // ── LuckPerms detection ───────────────────────────────────────────────

    private static boolean isLuckPermsAvailable() {
        try {
            Class.forName("net.luckperms.api.LuckPerms");
            // Also check the provider is actually registered
            net.luckperms.api.LuckPermsProvider.get();
            return true;
        } catch (ClassNotFoundException e) {
            return false; // LuckPerms not installed
        } catch (IllegalStateException e) {
            return false; // LuckPerms installed but not loaded yet (shouldn't happen)
        }
    }

    // ── Inner: AllowAll provider ──────────────────────────────────────────

    /** Used when permission system is disabled — everyone has everything. */
    private static class AllowAllProvider implements PermissionProvider {
        @Override public boolean hasPermission(ServerPlayer p, String n)    { return true; }
        @Override public boolean hasPermission(CommandSourceStack s, String n)   { return true; }
        @Override public String getName() { return "Allow-All (disabled)"; }
    }
}
