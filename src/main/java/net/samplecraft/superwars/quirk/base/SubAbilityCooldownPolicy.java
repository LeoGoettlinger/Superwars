package net.samplecraft.superwars.quirk.base;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/** Shared cooldown rules for server-side sub-ability activation. */
public final class SubAbilityCooldownPolicy {
    public enum Result { COOLDOWN, FAILED, ACTIVATED }

    private SubAbilityCooldownPolicy() {}

    /**
     * Runs one activation through the same cooldown and fallback path used by the network handler.
     * An active toggle can be deactivated during cooldown, but activation starts a cooldown if the
     * sub-ability did not apply one itself.
     */
    public static Result activate(int cooldownTicksRemaining, boolean toggle, boolean wasActive,
                                  int configuredCooldownTicks, BooleanSupplier action,
                                  IntSupplier cooldownAfterAction, Runnable startFallbackCooldown) {
        if (cooldownTicksRemaining > 0 && !(toggle && wasActive)) return Result.COOLDOWN;
        if (!action.getAsBoolean()) return Result.FAILED;
        if (!wasActive && configuredCooldownTicks > 0
                && cooldownAfterAction.getAsInt() <= cooldownTicksRemaining) {
            startFallbackCooldown.run();
        }
        return Result.ACTIVATED;
    }
}
