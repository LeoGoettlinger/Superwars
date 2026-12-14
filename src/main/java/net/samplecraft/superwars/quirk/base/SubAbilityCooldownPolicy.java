package net.samplecraft.superwars.quirk.base;

/** Shared cooldown rules for server-side sub-ability activation. */
public final class SubAbilityCooldownPolicy {
    private SubAbilityCooldownPolicy() {}

    /** Active toggles may always be switched off, but cooling-down abilities cannot be activated. */
    public static boolean canActivate(int cooldownTicksRemaining, boolean toggle, boolean currentlyActive) {
        return cooldownTicksRemaining <= 0 || (toggle && currentlyActive);
    }

    /** A successful activation starts cooldown; deactivating an existing toggle does not. */
    public static boolean shouldStartCooldown(boolean succeeded, boolean wasActive) {
        return succeeded && !wasActive;
    }
}
