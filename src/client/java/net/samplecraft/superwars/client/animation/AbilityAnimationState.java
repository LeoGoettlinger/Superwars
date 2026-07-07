package net.samplecraft.superwars.client.animation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Client-side animation state machine.
 * Tracks visual effects that should play locally (charge animations,
 * screen flashes, FOV changes during speed bursts).
 *
 * Updated by:
 * - Network packets from server (ability success)
 * - ClientTickHandler (keybind hold)
 */
@Environment(EnvType.CLIENT)
public class AbilityAnimationState {

    // Charge progress for chargeable abilities (0.0 → 1.0)
    public static float chargeProgress = 0f;
    public static boolean isCharging = false;
    public static String chargingAbilityId = null;

    // Screen flash
    public static float flashRed   = 0f;   // 0-1, decays each frame
    public static float flashWhite = 0f;
    public static float flashBlue  = 0f;

    // FOV modifier (for speed abilities)
    public static float fovModifier = 0f;  // added to base FOV, decays over time
    public static float targetFov   = 0f;

    // Screen shake (for smash abilities)
    public static float shakeIntensity = 0f;
    public static int   shakeTicksLeft = 0;

    // Camera tilt (for Chidori dash)
    public static float cameraTilt = 0f;

    // Quirk glow overlay (colour matched to Quirk tier)
    public static float glowIntensity = 0f;
    public static int   glowColor     = 0xFFFFFF;

    /** Called from InGameHudMixin or ClientTickEvents to decay animations. */
    public static void tick(float deltaTime) {
        // Decay flashes
        flashRed   = Math.max(0, flashRed   - deltaTime * 0.05f);
        flashWhite = Math.max(0, flashWhite - deltaTime * 0.04f);
        flashBlue  = Math.max(0, flashBlue  - deltaTime * 0.03f);

        // FOV decay
        if (fovModifier != 0) {
            fovModifier = lerp(fovModifier, targetFov, deltaTime * 0.1f);
            if (Math.abs(fovModifier - targetFov) < 0.01f) fovModifier = targetFov;
        }

        // Camera tilt decay
        if (cameraTilt != 0) {
            cameraTilt = lerp(cameraTilt, 0, deltaTime * 0.15f);
            if (Math.abs(cameraTilt) < 0.01f) cameraTilt = 0;
        }

        // Screen shake decay
        if (shakeTicksLeft > 0) {
            shakeTicksLeft--;
            if (shakeTicksLeft == 0) shakeIntensity = 0;
        }

        // Glow decay
        glowIntensity = Math.max(0, glowIntensity - deltaTime * 0.02f);
    }

    // ── Trigger helpers called from ClientNetworkHandlers ─────────────────

    public static void triggerSmashFlash() {
        flashWhite = 0.8f;
        shakeIntensity = 3f;
        shakeTicksLeft = 6;
    }

    public static void triggerLightningFlash() {
        flashWhite = 0.6f;
        flashBlue  = 0.4f;
    }

    public static void triggerSpeedFov(float boost) {
        targetFov   = boost;
        fovModifier = boost * 0.3f;
    }

    public static void triggerQuirkGlow(int color) {
        glowColor     = color;
        glowIntensity = 0.5f;
    }

    public static void triggerChidoriTilt() {
        cameraTilt = 8f;
    }

    public static void triggerManaEmpty() {
        flashRed = 0.3f;
    }

    public static void resetCharge() {
        chargeProgress   = 0f;
        isCharging       = false;
        chargingAbilityId = null;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
