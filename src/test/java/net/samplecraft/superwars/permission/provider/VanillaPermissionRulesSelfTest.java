package net.samplecraft.superwars.permission.provider;

import net.samplecraft.superwars.config.PermissionsConfig;
import net.samplecraft.superwars.permission.SuperwarsPermission;

/** Tests the vanilla permission node-to-op-level policy independently of a running server. */
public final class VanillaPermissionRulesSelfTest {
    private VanillaPermissionRulesSelfTest() {}

    public static void main(String[] args) {
        PermissionsConfig config = new PermissionsConfig();
        require(VanillaPermissionProvider.requiredLevelFor(SuperwarsPermission.USE, config) == 0,
            "Ordinary player features should be available at op level 0 by default");
        require(VanillaPermissionProvider.requiredLevelFor(SuperwarsPermission.ADMIN_MP_GIVE, config) == 2,
            "Admin features should use the configured default admin level");
        require(VanillaPermissionProvider.requiredLevelFor(SuperwarsPermission.ALL, config) == 4,
            "The superadmin wildcard must require owner-level permissions");
        require(VanillaPermissionProvider.requiredLevelFor("thirdparty.permission", config) == 0,
            "Unmapped non-admin nodes should retain the documented player-level default");

        config.defaultAdminOpLevel = 3;
        require(VanillaPermissionProvider.requiredLevelFor(SuperwarsPermission.ADMIN_EVENT, config) == 3,
            "Admin requirements must follow a changed default op level");
        config.nodeOpLevelOverrides.put(SuperwarsPermission.ADMIN_EVENT, 1);
        config.nodeOpLevelOverrides.put(SuperwarsPermission.DUEL, 4);
        config.nodeOpLevelOverrides.put(SuperwarsPermission.ALL, 2);
        require(VanillaPermissionProvider.requiredLevelFor(SuperwarsPermission.ADMIN_EVENT, config) == 1,
            "A node-specific admin override must take precedence over the admin default");
        require(VanillaPermissionProvider.requiredLevelFor(SuperwarsPermission.DUEL, config) == 4,
            "A node-specific player override must take precedence over the player default");
        require(VanillaPermissionProvider.requiredLevelFor(SuperwarsPermission.ALL, config) == 2,
            "A valid explicit wildcard override must take precedence over the built-in wildcard level");

        System.out.println("PASS: vanilla permission node policies honor defaults, wildcard, and explicit overrides");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
