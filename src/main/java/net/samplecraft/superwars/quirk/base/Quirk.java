package net.samplecraft.superwars.quirk.base;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Abstract base for all Quirks.
 *
 * Every Quirk implementation subclasses this and overrides:
 *   - activate(player, component)       — primary keybind (F)
 *   - tickActive(player, component)     — called each server tick (for toggles/sustained)
 *   - applyPassive(player, component)   — called on equip / login (once)
 *   - removePassive(player, component)  — called on Quirk removal
 *   - spawnPassiveParticles(player)     — called client-side for idle effects
 *
 * Sub-abilities are registered via addSubAbility() in the constructor.
 */
public abstract class Quirk {

    protected final String id;
    protected final String displayName;
    protected final QuirkTier tier;

    // Level-based stats (index 0 = unused, 1-10 = levels)
    protected final float[] damageByLevel   = new float[11];
    protected final float[] manaCostByLevel = new float[11];
    protected final int[]   cooldownByLevel  = new int[11]; // in ticks

    protected final List<SubAbility> subAbilities = new ArrayList<>();

    // Magic Point costs for levelling (cumulative per level 2-10)
    protected static final int[] LEVEL_COSTS = {0, 0, 50, 70, 100, 150, 200, 250, 300, 350, 400};

    public Quirk(String id, String displayName, QuirkTier tier) {
        this.id = id;
        this.displayName = displayName;
        this.tier = tier;
    }

    // ---- Core lifecycle ----

    /**
     * Called when the player presses the primary ability keybind (F).
     * @param player the activating player
     * @param component the player's QuirkComponent
     * @param held how long the key was held in ticks (0 = tap)
     * @return true if activation succeeded, false if on cooldown / no mana
     */
    public abstract boolean activate(ServerPlayer player, QuirkComponent component, int held);

    /**
     * Called every server tick while this Quirk is assigned.
     * Use for toggle drains, sustained beams, countdown-based effects.
     */
    public void tickActive(ServerPlayer player, QuirkComponent component) {}

    /**
     * Called once when the Quirk is assigned to the player.
     * Use for passive attribute modifiers, permanent effects.
     */
    public void applyPassive(ServerPlayer player, QuirkComponent component) {}

    /**
     * Called when the Quirk is removed/reassigned.
     * Clean up all passive effects, attribute modifiers, etc.
     */
    public void removePassive(ServerPlayer player, QuirkComponent component) {}

    // ---- Utility helpers ----

    protected boolean checkAndConsumeMana(ServerPlayer player, int level) {
        ManaComponent mana = ManaComponent.get(player);
        float cost = getManaCost(level);
        if (mana == null || !mana.consume(cost)) {
            sendNoManaMessage(player);
            return false;
        }
        return true;
    }

    protected boolean checkCooldown(ServerPlayer player, QuirkComponent component) {
        if (component.isOnCooldown("primary")) {
            int remaining = component.getCooldownTicks("primary");
            player.sendSystemMessage(Component.literal("§cAbility on cooldown! (" + (remaining / 20) + "s)"));
            return false;
        }
        return true;
    }

    protected void setCooldown(QuirkComponent component, int level) {
        // Apply event cooldown modifier (zero_cooldown event = 0.05×)
        int ticks = (int)(getCooldownTicks(level) * net.samplecraft.superwars.event.EventManager.getCooldownMultiplier());
        component.setCooldown("primary", Math.max(1, ticks));
    }

    protected void sendNoManaMessage(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("§bNot enough Mana!"));
    }

    protected float getScaledDamage(int level) {
        // Apply both config multiplier and any active event bonus
        return damageByLevel[level] * net.samplecraft.superwars.event.EventManager.getDamageMultiplier();
    }

    protected float getManaCost(int level) {
        return manaCostByLevel[level];
    }

    protected int getCooldownTicks(int level) {
        return cooldownByLevel[level];
    }

    // ---- Sub-ability registration ----

    protected void addSubAbility(SubAbility sa) {
        subAbilities.add(sa);
    }

    // ---- Getters ----

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public QuirkTier getTier() { return tier; }
    public List<SubAbility> getSubAbilities() { return subAbilities; }

    public int getLevelUpCost(int fromLevel) {
        if (fromLevel < 1 || fromLevel >= 10) return 0;
        return LEVEL_COSTS[fromLevel + 1];
    }

    public Identifier getTextureId() {
        return Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "textures/gui/quirk/" + id + ".png");
    }

    public enum QuirkTier {
        EMITTER,      // Ranged / energy projection
        TRANSFORMATION,  // Body modification / defensive
        MUTATION,     // Permanent physical mutations
        ACCUMULATION, // Builds up / charge-based
        EXTRA,        // Doesn't fit standard categories
        SUPPORT       // Utility / healing / control
    }
}
