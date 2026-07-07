package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * balance.json — Global balance multipliers and PvP tuning.
 *
 * Adjust these to tune the mod for your server without touching source code.
 * All values are multipliers (1.0 = no change, 2.0 = double, 0.5 = half).
 */
public class BalanceConfig {

    // ── Damage multipliers ────────────────────────────────────────────────

    /**
     * Global damage multiplier for ALL Quirk abilities.
     * Recommended for PvP servers: 0.6–0.75 (reduces one-shot potential).
     * Default: 1.0 (tuned for PvE).
     */
    @SerializedName("quirk_damage_multiplier")
    public float quirkDamageMultiplier = 1.0f;

    /**
     * Separate multiplier for Quirk damage dealt TO players (PvP).
     * Applied ON TOP of quirk_damage_multiplier.
     * Example: set 0.7 so Quirks deal 70% of their PvE damage in PvP.
     * Default: 1.0 (same as PvE).
     */
    @SerializedName("quirk_pvp_damage_multiplier")
    public float quirkPvpDamageMultiplier = 1.0f;

    /** Global damage multiplier for Universal Abilities. Default: 1.0. */
    @SerializedName("universal_ability_damage_multiplier")
    public float universalAbilityDamageMultiplier = 1.0f;

    // ── Cooldown multipliers ──────────────────────────────────────────────

    /**
     * Global cooldown multiplier for all abilities.
     * 0.5 = half cooldowns (faster-paced), 2.0 = double (strategic play).
     * Default: 1.0.
     */
    @SerializedName("cooldown_multiplier")
    public float cooldownMultiplier = 1.0f;

    /** Global Cooldown duration in ticks (shared between all abilities). Default: 10 ticks (0.5s). */
    @SerializedName("global_cooldown_ticks")
    public int globalCooldownTicks = 10;

    // ── PvP crowd-control ─────────────────────────────────────────────────

    /**
     * Multiplier for CC (Slowness, Root, Blindness) duration when applied TO PLAYERS.
     * 0.5 = players are CC'd for half as long as mobs. Default: 0.5.
     * Set to 1.0 for same CC duration as mobs.
     */
    @SerializedName("pvp_cc_duration_multiplier")
    public float pvpCcDurationMultiplier = 0.5f;

    // ── Magic Points ──────────────────────────────────────────────────────

    /**
     * Global multiplier for ALL Magic Point rewards (quests, duel rewards, etc.).
     * Use 2.0 during special events. Default: 1.0.
     */
    @SerializedName("mp_reward_multiplier")
    public float mpRewardMultiplier = 1.0f;

    // ── Per-Quirk damage overrides ────────────────────────────────────────

    /**
     * Override damage multiplier per specific Quirk ID.
     * Useful for nerfing/buffing specific Quirks without changing all others.
     *
     * Example:
     * {
     *   "one_for_all":  0.85,
     *   "explosion":    0.90,
     *   "all_might_ofa": 0.70
     * }
     *
     * Any Quirk not listed uses the global quirk_damage_multiplier.
     */
    @SerializedName("per_quirk_damage_overrides")
    public Map<String, Float> perQuirkDamageOverrides = new LinkedHashMap<>();

    // ── Quirk Level scaling ───────────────────────────────────────────────

    /**
     * Damage bonus per Quirk level above 1 (as a multiplier).
     * Default: 0.10 (each level adds 10% more damage, so Lv10 = +90%).
     * Formula: baseDamage × (1 + (level-1) × levelScaling)
     */
    @SerializedName("level_damage_scaling")
    public float levelDamageScaling = 0.10f;

    /**
     * Cooldown reduction per Quirk level above 1.
     * Default: 0.05 (each level reduces cooldown by 5%, so Lv10 = -45%).
     * Formula: baseCooldown × (1 - (level-1) × levelCooldownScaling)
     */
    @SerializedName("level_cooldown_scaling")
    public float levelCooldownScaling = 0.05f;
}
