package net.samplecraft.superwars.quirk.base;
import net.minecraft.network.chat.Component;

import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;

/**
 * Represents a single sub-ability belonging to a Quirk.
 * Sub-abilities have:
 *  - An ID (unique within the Quirk)
 *  - A display name
 *  - A required Quirk level to unlock
 *  - 3 upgrade levels (level 1 = base unlock, 2-3 = upgrades)
 *  - MP costs for each upgrade
 *  - Cooldown and Mana cost per level
 */
public abstract class SubAbility {

    private final String id;
    private final String displayName;
    private final String description;
    private final int requiredLevel; // Quirk level required to unlock (4, 6, 8, or 10)
    private final int slotIndex;     // 0-3, maps to G/H/J/K keys

    // Per-upgrade-level stats (index 1-3)
    protected float[] damage = new float[4];
    protected float[] manaCost = new float[4];
    protected int[]   cooldown = new int[4]; // in ticks
    protected int[]   mpUpgradeCost = {0, 0, 80, 180}; // cost to go to level 2, then 3

    public SubAbility(String id, String displayName, String description, int requiredLevel, int slotIndex) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.requiredLevel = requiredLevel;
        this.slotIndex = slotIndex;
    }

    /**
     * Called when the player activates this sub-ability.
     * @param player the player
     * @param component the QuirkComponent
     * @param upgradeLevel the current upgrade level (1-3)
     * @return true if activation succeeded
     */
    public abstract boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel);

    /**
     * Charge-aware activation entry point. Existing abilities remain source-compatible,
     * while abilities that require a hold duration can use the server-measured value.
     */
    public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel, int held) {
        return activate(player, component, upgradeLevel);
    }

    /** Toggle-backed sub-abilities may be deactivated even while their activation cooldown is running. */
    public String getToggleKey() { return null; }

    /** Apply the configured cooldown when an activation implementation omits its own cooldown handling. */
    public void startActivationCooldown(QuirkComponent component, int upgradeLevel) {
        setCooldown(component, upgradeLevel);
    }

    /**
     * Called every server tick if this sub-ability has a sustained effect.
     */
    public void tickActive(ServerPlayer player, QuirkComponent component, int upgradeLevel) {}

    // ---- Utility ----

    protected float getScaledDamage(int level) {
        return levelValue(damage, level) * SuperwarsConfig.get().quirkDamageMultiplier;
    }

    protected boolean consumeMana(ServerPlayer player, int upgradeLevel) {
        float cost = getManaCost(upgradeLevel);
        var mana = net.samplecraft.superwars.component.ManaComponent.get(player);
        if (mana == null || !mana.consume(cost)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§bNot enough Mana!"));
            return false;
        }
        return true;
    }

    /** Missing (zero-default) tiers inherit the nearest lower configured tier. */
    private static float levelValue(float[] values, int level) {
        int boundedLevel = Math.max(1, Math.min(level, 3));
        for (int candidate = boundedLevel; candidate >= 1; candidate--) {
            if (values[candidate] != 0) return values[candidate];
        }
        return 0;
    }

    private static int levelValue(int[] values, int level) {
        int boundedLevel = Math.max(1, Math.min(level, 3));
        for (int candidate = boundedLevel; candidate >= 1; candidate--) {
            if (values[candidate] != 0) return values[candidate];
        }
        return 0;
    }

    protected boolean isOnCooldown(QuirkComponent component) {
        return component.isOnCooldown("sub_" + id);
    }

    protected void setCooldown(QuirkComponent component, int upgradeLevel) {
        int ticks = (int)(cooldown[Math.min(upgradeLevel, 3)] * SuperwarsConfig.get().cooldownMultiplier);
        component.setCooldown("sub_" + id, ticks);
    }

    // ---- Getters ----
    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
    public int getRequiredLevel() { return requiredLevel; }
    public int getSlotIndex() { return slotIndex; }
    public int getMpUpgradeCost(int toLevel) {
        if (toLevel < 1) return 0;
        return toLevel < mpUpgradeCost.length ? mpUpgradeCost[toLevel] : mpUpgradeCost[mpUpgradeCost.length - 1];
    }
    public float getManaCost(int level) { return levelValue(manaCost, level); }
    public int getCooldownTicks(int level) { return levelValue(cooldown, level); }
}
