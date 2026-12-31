package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * mana.json — Complete Mana system configuration.
 *
 * The Mana system is the core pacing mechanic of Superwars.
 * All ability costs are multiplied by the cost multipliers here,
 * allowing full server-side control without touching ability code.
 */
public class ManaConfig {

    // ── Base stats ────────────────────────────────────────────────────────

    /** Starting maximum Mana for all new players. Range: 10–10000. Default: 100. */
    @SerializedName("base_max_mana")
    public float baseMaxMana = 100f;

    /** Base Mana regenerated per second (passive, always active). Range: 0–100. Default: 2.0. */
    @SerializedName("base_regen_per_second")
    public float baseRegenPerSecond = 2.0f;

    /** Seconds Mana regen is paused after ANY ability activation. Range: 0–10. Default: 2.0. */
    @SerializedName("regen_pause_after_ability_seconds")
    public float regenPauseAfterAbilitySeconds = 2.0f;

    /**
     * Mana below this threshold locks all abilities until it recovers.
     * Prevents annoying 1-Mana ability flickering.
     * Range: 0–50. Default: 10.
     */
    @SerializedName("lockout_threshold")
    public float lockoutThreshold = 10f;

    /** Percentage of max Mana restored when a player respawns. Range: 0–100. Default: 50. */
    @SerializedName("respawn_restore_percent")
    public float respawnRestorePercent = 50f;

    // ── Regen modifiers ───────────────────────────────────────────────────

    /** If true, Mana regen is halved while player is actively taking damage. Default: true. */
    @SerializedName("halve_regen_while_damaged")
    public boolean halveRegenWhileDamaged = true;

    /** If true, sleeping in a bed instantly restores Mana to full. Default: true. */
    @SerializedName("sleep_restores_mana_full")
    public boolean sleepRestoresManaFull = true;

    /** Mana regen rate multiplier during Mana Surge. Range: 0–100. Default: 5.0. */
    @SerializedName("mana_surge_event_multiplier")
    public float manaSurgeEventMultiplier = 5.0f;

    // ── Upgrade tier values ────────────────────────────────────────────────
    // These define what each upgrade tier grants.
    // Costs are defined in abilities.json (mana upgrade section).

    /** Max Mana added per Pool upgrade tier [tier0..tier5]. */
    @SerializedName("pool_upgrade_max_mana")
    public float[] poolUpgradeMaxMana = {100f, 125f, 150f, 200f, 250f, 300f};

    /** Regen/s for each Regen upgrade tier [tier0..tier3]. */
    @SerializedName("regen_upgrade_per_second")
    public float[] regenUpgradePerSecond = {2.0f, 3.0f, 4.0f, 6.0f};

    /** Mana cost reduction per Efficiency tier [tier0..tier3]. */
    @SerializedName("efficiency_upgrade_reduction")
    public float[] efficiencyUpgradeReduction = {0.0f, 0.08f, 0.16f, 0.26f};

    // ── HUD display ───────────────────────────────────────────────────────

    /** Show the Mana bar in the HUD. Default: true. */
    @SerializedName("show_mana_bar")
    public boolean showManaBar = true;

    /** Show numerical Mana value on the bar (e.g. "74/100"). Default: true. */
    @SerializedName("show_mana_numbers")
    public boolean showManaNumbers = true;

    /** Flash the Mana bar red when a player tries to use an ability without enough Mana. Default: true. */
    @SerializedName("flash_on_empty")
    public boolean flashOnEmpty = true;

    // ── Cost multipliers ──────────────────────────────────────────────────

    /** Global multiplier applied to ALL Mana costs. Range: 0–100; 0.5 makes abilities cheaper. Default: 1.0. */
    @SerializedName("global_cost_multiplier")
    public float globalCostMultiplier = 1.0f;

    /** Mana cost multiplier for Quirk primary abilities only. Range: 0–100. Default: 1.0. */
    @SerializedName("quirk_cost_multiplier")
    public float quirkCostMultiplier = 1.0f;

    /** Mana cost multiplier for Sub-Abilities only. Range: 0–100. Default: 1.0. */
    @SerializedName("sub_ability_cost_multiplier")
    public float subAbilityCostMultiplier = 1.0f;

    /** Mana cost multiplier for Universal Abilities. Range: 0–100. Default: 1.0. */
    @SerializedName("universal_ability_cost_multiplier")
    public float universalAbilityCostMultiplier = 1.0f;
}
