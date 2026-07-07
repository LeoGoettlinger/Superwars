package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;
import java.util.*;

/**
 * permissions.json — Permission system configuration.
 *
 * ════════════════════════════════════════════════════════════════════════
 *  PERMISSION SYSTEM OVERVIEW
 * ════════════════════════════════════════════════════════════════════════
 *
 *  The permission system has three modes:
 *
 *  MODE 1 — Disabled (default for small servers):
 *    "permission_system_enabled": false
 *    → Everyone has all player features. Only OPs have admin commands.
 *    → No LuckPerms needed.
 *
 *  MODE 2 — Vanilla (op levels):
 *    "permission_system_enabled": true
 *    "force_vanilla_permissions": true   (or LuckPerms not installed)
 *    → Player features: everyone (op level 0)
 *    → Admin features: op level 2 (default)
 *    → Individual node overrides in "node_op_level_overrides"
 *
 *  MODE 3 — LuckPerms (auto-detected):
 *    "permission_system_enabled": true
 *    + LuckPerms installed on server
 *    → Uses LuckPerms nodes (superwars.use, superwars.admin.*, etc.)
 *    → Full per-group, per-player control
 *    → "default_player_permissions" auto-grants to all players without LP config
 *
 * ════════════════════════════════════════════════════════════════════════
 *  TOGGLING INDIVIDUAL PERMISSIONS
 * ════════════════════════════════════════════════════════════════════════
 *
 *  Any permission node can be disabled globally regardless of LuckPerms:
 *    "disabled_nodes": ["superwars.duel.bet", "superwars.training.types.boss"]
 *
 *  A disabled node is ALWAYS false — even if LuckPerms grants it.
 *  Use this to hard-disable specific features without editing LuckPerms.
 *
 * ════════════════════════════════════════════════════════════════════════
 */
public class PermissionsConfig {

    // ════════════════════════════════════════════════════════════════════
    //  MASTER SWITCH
    // ════════════════════════════════════════════════════════════════════

    /**
     * Enable the permission system.
     *
     *   false → All players have all player features. OPs have admin commands.
     *           Easiest setup for small servers / singleplayer.
     *
     *   true  → Permissions are checked via LuckPerms (if installed) or
     *           vanilla op levels. Full per-player/group control.
     *
     * Default: false (simple — no setup required)
     */
    @SerializedName("permission_system_enabled")
    public boolean permissionSystemEnabled = false;

    // ════════════════════════════════════════════════════════════════════
    //  PROVIDER SELECTION
    // ════════════════════════════════════════════════════════════════════

    /**
     * Force vanilla op-level permissions even if LuckPerms is installed.
     *
     *   false → Auto-detect: use LuckPerms if available, vanilla if not. (default)
     *   true  → Always use vanilla op levels, ignore LuckPerms.
     */
    @SerializedName("force_vanilla_permissions")
    public boolean forceVanillaPermissions = false;

    // ════════════════════════════════════════════════════════════════════
    //  VANILLA PERMISSION SETTINGS
    // ════════════════════════════════════════════════════════════════════

    /**
     * Default op level required for all admin commands when using vanilla permissions.
     * Range: 0–4. Default: 2.
     *
     * Minecraft op levels:
     *   0 = everyone (all players)
     *   1 = bypass spawn protection
     *   2 = /gamemode, /give (typical admin)  ← default
     *   3 = /kick, /ban, /op
     *   4 = /stop, /whitelist (server owner)
     */
    @SerializedName("default_admin_op_level")
    public int defaultAdminOpLevel = 2;

    /**
     * Per-node op level overrides for vanilla permissions.
     * Overrides the default_admin_op_level for specific nodes.
     *
     * Example:
     * {
     *   "superwars.admin.reset":    4,    ← Only server owner can reset players
     *   "superwars.admin.event":    3,    ← Senior admins can run events
     *   "superwars.duel":           0,    ← All players (already default)
     *   "superwars.duel.bet":       0,    ← All players can bet
     *   "superwars.training.types.boss": 2  ← Admins only for boss dummies
     * }
     */
    @SerializedName("node_op_level_overrides")
    public Map<String, Integer> nodeOpLevelOverrides = new LinkedHashMap<>();

    // ════════════════════════════════════════════════════════════════════
    //  LUCKPERMS INTEGRATION
    // ════════════════════════════════════════════════════════════════════

    /**
     * Auto-grant these permission nodes to ALL players when LuckPerms is active.
     * This avoids needing to manually /lp group default permission set superwars.* true.
     *
     * Players in LuckPerms with an EXPLICIT DENY on a node will still be denied,
     * even if it's in this list.
     *
     * Remove nodes from this list to restrict them to specific LuckPerms groups.
     *
     * Default: all player-facing features granted to everyone.
     */
    @SerializedName("default_player_permissions")
    public List<String> defaultPlayerPermissions = new ArrayList<>(Arrays.asList(
        "superwars.use",
        "superwars.quests",
        "superwars.stats",
        "superwars.stats.others",
        "superwars.duel",
        "superwars.duel.spectate",
        "superwars.party",
        "superwars.training",
        "superwars.upgrades",
        "superwars.quirk.reroll"
        // Note: Universal Abilities NOT auto-granted — require LuckPerms assignment
        // Note: superwars.duel.bet NOT auto-granted — optional feature
        // Note: superwars.training.types.boss NOT auto-granted — restricted by default
    ));

    /**
     * LuckPerms groups that automatically have ALL Superwars admin permissions.
     * Equivalent to running: /lp group <name> permission set superwars.admin true
     *
     * Useful if you don't want to manually configure LuckPerms for admins.
     * Leave empty if you manage admin permissions through LuckPerms directly.
     *
     * Default: ["admin", "owner", "staff"]
     */
    @SerializedName("auto_admin_groups")
    public List<String> autoAdminGroups = new ArrayList<>(Arrays.asList(
        "admin", "owner", "staff"
    ));

    // ════════════════════════════════════════════════════════════════════
    //  INDIVIDUAL NODE TOGGLES
    // ════════════════════════════════════════════════════════════════════

    /**
     * List of permission nodes that are GLOBALLY DISABLED.
     *
     * A disabled node is ALWAYS false — even if LuckPerms grants it.
     * This is the simplest way to hard-disable specific features.
     *
     * Examples:
     *   Disable duels entirely:
     *     "disabled_nodes": ["superwars.duel"]
     *
     *   Disable only betting in duels:
     *     "disabled_nodes": ["superwars.duel.bet"]
     *
     *   Disable both Domain Expansions:
     *     "disabled_nodes": [
     *       "superwars.universal.infinite_void",
     *       "superwars.universal.malevolent_shrine"
     *     ]
     *
     *   Disable boss training dummies:
     *     "disabled_nodes": ["superwars.training.types.boss"]
     *
     * Default: empty (nothing disabled)
     */
    @SerializedName("disabled_nodes")
    public List<String> disabledNodes = new ArrayList<>();

    // ════════════════════════════════════════════════════════════════════
    //  FEATURE-LEVEL TOGGLES (interact with features.json)
    // ════════════════════════════════════════════════════════════════════

    /**
     * If true, LuckPerms group context is included when checking permissions.
     * This allows per-world or per-server permission inheritance in networks.
     * Default: true.
     */
    @SerializedName("use_luckperms_context")
    public boolean useLuckPermsContext = true;

    /**
     * Log every permission check to the console (debug mode).
     * Very verbose — only enable for troubleshooting.
     * Default: false.
     */
    @SerializedName("debug_permission_checks")
    public boolean debugPermissionChecks = false;
}
