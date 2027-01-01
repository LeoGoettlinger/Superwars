package net.samplecraft.superwars.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.ManaConfig;
import net.samplecraft.superwars.registry.SuperwarsComponents;

/**
 * ManaComponent — persistent player Mana state.
 *
 * Stored via Fabric AttachmentRegistry (replaces Cardinal Components).
 * Serialised automatically via CODEC to player NBT data.
 *
 * Fields saved: currentMana, maxMana, regenPerSecond, efficiencyModifier,
 *               poolLevel, regenLevel, efficiencyLevel.
 */
public class ManaComponent {

    // ── Codec for Fabric AttachmentRegistry serialisation ─────────────────
    public static final Codec<ManaComponent> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.FLOAT.fieldOf("currentMana").forGetter(c -> c.currentMana),
            Codec.FLOAT.fieldOf("maxMana").forGetter(c -> c.maxMana),
            Codec.FLOAT.fieldOf("regenPerSecond").forGetter(c -> c.regenPerSecond),
            Codec.FLOAT.fieldOf("efficiencyModifier").forGetter(c -> c.efficiencyModifier),
            Codec.INT.fieldOf("poolLevel").forGetter(c -> c.poolLevel),
            Codec.INT.fieldOf("regenLevel").forGetter(c -> c.regenLevel),
            Codec.INT.fieldOf("efficiencyLevel").forGetter(c -> c.efficiencyLevel)
        ).apply(instance, ManaComponent::fromCodec)
    );

    static ManaComponent fromCodec(float cur, float max, float regen,
                                            float eff, int pool, int regenLv, int effLv) {
        ManaComponent c = new ManaComponent(null);
        PersistedValues values = normalizeCodecValues(cur, max, regen, eff,
            pool, regenLv, effLv, c.maxMana, c.regenPerSecond);
        c.currentMana = values.currentMana();
        c.maxMana = values.maxMana();
        c.regenPerSecond = values.regenPerSecond();
        c.efficiencyModifier = values.efficiencyModifier();
        c.poolLevel = values.poolLevel();
        c.regenLevel = values.regenLevel();
        c.efficiencyLevel = values.efficiencyLevel();
        return c;
    }

    record PersistedValues(float currentMana, float maxMana, float regenPerSecond,
                           float efficiencyModifier, int poolLevel, int regenLevel,
                           int efficiencyLevel) {}

    static PersistedValues normalizeCodecValues(float cur, float max, float regen,
            float eff, int pool, int regenLv, int effLv, float configuredMax, float configuredRegen) {
        float defaultMax = Float.isFinite(configuredMax)
                && configuredMax >= 10f && configuredMax <= 10_000f
            ? configuredMax : 100f;
        float safeMax = Float.isFinite(max) && max >= 10f && max <= 10_000f
            ? max : defaultMax;
        float safeCurrent = Float.isFinite(cur)
            ? Math.max(0f, Math.min(cur, safeMax)) : 0f;
        float defaultRegen = Float.isFinite(configuredRegen)
                && configuredRegen >= 0f && configuredRegen <= 100f
            ? configuredRegen : 2f;
        float safeRegen = Float.isFinite(regen) && regen >= 0f && regen <= 100f
            ? regen : defaultRegen;
        float safeEfficiency = Float.isFinite(eff)
            ? Math.max(0f, Math.min(eff, 0.99f)) : 0f;
        return new PersistedValues(safeCurrent, safeMax, safeRegen, safeEfficiency,
            Math.max(0, Math.min(pool, 5)), Math.max(0, Math.min(regenLv, 3)),
            Math.max(0, Math.min(effLv, 3)));
    }

    // ── State ─────────────────────────────────────────────────────────────
    private float currentMana;
    private float maxMana;
    private float regenPerSecond;
    private float efficiencyModifier;
    private int   regenPauseTicks;
    private boolean lockedOut;

    private int poolLevel;
    private int regenLevel;
    private int efficiencyLevel;

    public ManaComponent(Player owner) {
        ManaConfig cfg   = ConfigManager.getMana();
        this.maxMana     = cfg != null ? cfg.baseMaxMana      : 100f;
        this.currentMana = this.maxMana;
        this.regenPerSecond = cfg != null ? cfg.baseRegenPerSecond : 2f;
    }

    // ── Tick ──────────────────────────────────────────────────────────────
    public void tick(ServerPlayer player) {
        if (regenPauseTicks > 0) { regenPauseTicks--; return; }

        float regen = regenPerSecond / 20f;
        ManaConfig cfg = ConfigManager.getMana();
        if (cfg != null && cfg.halveRegenWhileDamaged && player.getLastDamageSource() != null)
            regen *= 0.5f;

        currentMana = Math.min(maxMana, currentMana + regen);

        float threshold = cfg != null ? cfg.lockoutThreshold : 10f;
        if (lockedOut && currentMana >= threshold) lockedOut = false;
        if (!lockedOut && currentMana <= 0)         lockedOut = true;
    }

    // ── Mana operations ───────────────────────────────────────────────────
    public boolean consume(float amount) {
        if (!Float.isFinite(amount) || amount < 0f) return false;
        float actual = amount * (1f - efficiencyModifier);
        if (!Float.isFinite(actual) || actual < 0f || lockedOut || currentMana < actual) return false;
        currentMana = Math.max(0, currentMana - actual);
        pauseRegen();
        return true;
    }

    public boolean consumeRaw(float amount) {
        if (!Float.isFinite(amount) || amount < 0f || lockedOut || currentMana < amount) return false;
        currentMana = Math.max(0, currentMana - amount);
        return true;
    }

    public void pauseRegen() {
        ManaConfig cfg = ConfigManager.getMana();
        regenPauseTicks = (int)((cfg != null ? cfg.regenPauseAfterAbilitySeconds : 2f) * 20);
    }

    public void restoreToPercent(float pct) {
        if (!Float.isFinite(pct)) {
            currentMana = 0f;
            lockedOut = false;
            return;
        }
        currentMana = maxMana * Math.min(1f, Math.max(0f, pct));
        lockedOut   = false;
    }

    /** Synchronize shared-pool Mana without bypassing the depletion lockout. */
    public void syncSharedMana(float amount) {
        ManaConfig config = ConfigManager.getMana();
        float threshold = config != null && Float.isFinite(config.lockoutThreshold)
            ? Math.max(0f, config.lockoutThreshold) : 10f;
        syncSharedMana(amount, threshold);
    }

    void syncSharedMana(float amount, float lockoutThreshold) {
        currentMana = Float.isFinite(amount) ? Math.max(0f, Math.min(maxMana, amount)) : 0f;
        lockedOut = sharedManaLockoutState(lockedOut, currentMana, lockoutThreshold);
    }

    static boolean sharedManaLockoutState(boolean wasLockedOut, float currentMana, float lockoutThreshold) {
        float threshold = Float.isFinite(lockoutThreshold) ? Math.max(0f, lockoutThreshold) : 10f;
        boolean locked = wasLockedOut;
        if (locked && currentMana >= threshold) locked = false;
        if (!locked && currentMana <= 0f) locked = true;
        return locked;
    }

    public void restoreFull() { currentMana = maxMana; lockedOut = false; }

    // ── Upgrade methods ───────────────────────────────────────────────────
    public void applyPoolUpgrade(int level) {
        ManaConfig cfg = ConfigManager.getMana();
        float[] defaults = {100f, 125f, 150f, 200f, 250f, 300f};
        float[] vals = cfg != null && cfg.poolUpgradeMaxMana != null && cfg.poolUpgradeMaxMana.length > 0
            ? cfg.poolUpgradeMaxMana : defaults;
        int appliedLevel = clampUpgradeIndex(level, vals.length, 5);
        float value = vals[appliedLevel];
        if (!Float.isFinite(value) || value < 10f || value > 10_000f)
            value = defaults[Math.min(appliedLevel, defaults.length - 1)];
        this.poolLevel = appliedLevel;
        this.maxMana = value;
        this.currentMana = Float.isFinite(currentMana) ? Math.max(0f, Math.min(currentMana, maxMana)) : 0f;
    }

    public void applyRegenUpgrade(int level) {
        ManaConfig cfg = ConfigManager.getMana();
        float[] defaults = {2f, 3f, 4f, 6f};
        float[] vals = cfg != null && cfg.regenUpgradePerSecond != null && cfg.regenUpgradePerSecond.length > 0
            ? cfg.regenUpgradePerSecond : defaults;
        int appliedLevel = clampUpgradeIndex(level, vals.length, 3);
        float value = vals[appliedLevel];
        if (!Float.isFinite(value) || value < 0f || value > 100f)
            value = defaults[Math.min(appliedLevel, defaults.length - 1)];
        this.regenLevel = appliedLevel;
        this.regenPerSecond = value;
    }

    public void applyEfficiencyUpgrade(int level) {
        ManaConfig cfg = ConfigManager.getMana();
        float[] defaults = {0f, 0.08f, 0.16f, 0.26f};
        float[] vals = cfg != null && cfg.efficiencyUpgradeReduction != null
                && cfg.efficiencyUpgradeReduction.length > 0
            ? cfg.efficiencyUpgradeReduction : defaults;
        int appliedLevel = clampUpgradeIndex(level, vals.length, 3);
        float value = vals[appliedLevel];
        if (!Float.isFinite(value) || value < 0f || value > 0.99f)
            value = defaults[Math.min(appliedLevel, defaults.length - 1)];
        this.efficiencyLevel = appliedLevel;
        this.efficiencyModifier = value;
    }

    private static int clampUpgradeIndex(int level, int valueCount, int supportedMaximum) {
        return Math.max(0, Math.min(level, Math.min(valueCount - 1, supportedMaximum)));
    }

    // ── Getters ───────────────────────────────────────────────────────────
    public float   getCurrentMana()       { return currentMana; }
    public float   getMaxMana()           { return maxMana; }
    public float   getRegenPerSecond()    { return regenPerSecond; }
    public float   getEfficiencyModifier(){ return efficiencyModifier; }
    public boolean isLockedOut()          { return lockedOut; }
    public int     getPoolLevel()         { return poolLevel; }
    public int     getRegenLevel()        { return regenLevel; }
    public int     getEfficiencyLevel()   { return efficiencyLevel; }

    // ── Static accessor ───────────────────────────────────────────────────
    public static ManaComponent get(Player player) {
        return SuperwarsComponents.getMana(player);
    }
}
