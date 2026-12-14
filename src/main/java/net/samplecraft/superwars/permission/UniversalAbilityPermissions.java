package net.samplecraft.superwars.permission;

import java.util.Map;

/** Maps registered universal ability IDs to their individually configurable permission nodes. */
public final class UniversalAbilityPermissions {
    private static final Map<String, String> NODES = Map.of(
        "rasengan", SuperwarsPermission.UNIVERSAL_RASENGAN,
        "chidori", SuperwarsPermission.UNIVERSAL_CHIDORI,
        "shadow_clone", SuperwarsPermission.UNIVERSAL_SHADOW_CLONE,
        "infinite_void", SuperwarsPermission.UNIVERSAL_INFINITE_VOID,
        "malevolent_shrine", SuperwarsPermission.UNIVERSAL_MAL_SHRINE);

    private UniversalAbilityPermissions() {}

    /** Returns null for an unknown/unmapped ability so callers can fail closed. */
    public static String nodeFor(String abilityId) {
        return NODES.get(abilityId);
    }
}
