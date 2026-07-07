package net.samplecraft.superwars.client.state;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Client-side mirror of the player's Superwars state.
 * Updated by server-to-client sync packets.
 */
@Environment(EnvType.CLIENT)
public class ClientState {

    // Mana
    public static float currentMana  = 100f;
    public static float maxMana      = 100f;
    public static boolean manaLocked = false;

    // Quirk
    public static String quirkId    = null;
    public static String quirkName  = null;
    public static int    quirkLevel = 1;
    public static int    magicPoints= 0;
    public static int    primaryCooldownTicks = 0;

    // Sub-ability cooldowns (up to 4 slots)
    public static final String[] subAbilityIds      = new String[4];
    public static final int[]    subAbilityCooldowns = new int[4];
    public static final int[]    subAbilityLevels    = new int[4];

    // Visual effects
    public static float voidWhiteIntensity    = 0f; // for Domain Expansion screen wash
    public static String activeDomainEffect   = null;

    // HUD animation state
    public static float manaBarFlashTimer = 0f;    // positive = red flash (not enough mana)
    public static boolean manaBarFullFlash = false;

    // Reset all
    public static void reset() {
        currentMana = 100f; maxMana = 100f; manaLocked = false;
        quirkId = null; quirkName = null; quirkLevel = 1; magicPoints = 0;
        primaryCooldownTicks = 0;
        for (int i = 0; i < 4; i++) { subAbilityIds[i] = null; subAbilityCooldowns[i] = 0; subAbilityLevels[i] = 0; }
        voidWhiteIntensity = 0f; activeDomainEffect = null;
    }
}
