package net.samplecraft.superwars.ability.universal;

import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.component.QuirkComponent;

/**
 * Base class for all Universal Abilities (Rasengan, Chidori, Shadow Clone,
 * Infinite Void, Malevolent Shrine).
 */
public abstract class UniversalAbility {

    private final String id;
    private final String displayName;
    private final String description;
    private final int unlockCost;       // MP to unlock (level 1)
    private final int maxLevel;

    public UniversalAbility(String id, String displayName, String description,
                             int unlockCost, int maxLevel) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.unlockCost = unlockCost;
        this.maxLevel = maxLevel;
    }

    /**
     * Called when the player activates this universal ability.
     * @param player        the activating player
     * @param component     the player's QuirkComponent
     * @param upgradeLevel  current upgrade level (1-maxLevel)
     * @param held          how many ticks the key was held (0 = tap)
     * @return true if activation succeeded
     */
    public abstract boolean activate(ServerPlayer player, QuirkComponent component,
                                     int upgradeLevel, int held);

    /**
     * Called every server tick if this ability has sustained effects.
     */
    public void tickActive(ServerPlayer player, QuirkComponent component, int upgradeLevel) {}

    // ---- Info ----
    public String getId()           { return id; }
    public String getDisplayName()  { return displayName; }
    public String getDescription()  { return description; }
    public int getUnlockCost()      { return unlockCost; }
    public int getMaxLevel()        { return maxLevel; }

    public abstract int getMpUpgradeCost(int toLevel);
    public abstract float getManaCost(int level);
    public abstract int getCooldownTicks(int level);
    public abstract float getDamage(int level);
}
