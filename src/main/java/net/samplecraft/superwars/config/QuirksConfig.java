package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;
import java.util.*;

/**
 * quirks.json — Quirk system configuration and per-Quirk overrides.
 *
 * Allows full per-Quirk tuning without touching source code.
 * Also controls the Quirk assignment pool and blacklist.
 */
public class QuirksConfig {

    // ── Assignment ────────────────────────────────────────────────────────

    /** Quirk IDs excluded from random assignment. Players can still be manually assigned these. */
    @SerializedName("banned_from_random_pool")
    public List<String> bannedFromRandomPool = new ArrayList<>();

    /**
     * If set, only these Quirk IDs can be randomly assigned.
     * Empty list = all Quirks (minus banned_from_random_pool) are in the pool.
     * This is useful for whitelisting a subset of Quirks for a specific game mode.
     */
    @SerializedName("random_pool_whitelist")
    public List<String> randomPoolWhitelist = new ArrayList<>();

    // ── Upgrade costs (all in Magic Points) ──────────────────────────────

    /** MP cost to level up Quirk from each level (index = from-level, value = cost). */
    @SerializedName("level_up_costs")
    public int[] levelUpCosts = {0, 0, 50, 70, 100, 150, 200, 250, 300, 350, 400};

    /** MP cost to upgrade a sub-ability from level 1 to 2. Default: 80. */
    @SerializedName("sub_ability_upgrade_l1_to_l2_cost")
    public int subAbilityUpgradeL1ToL2Cost = 80;

    /** MP cost to upgrade a sub-ability from level 2 to 3 (max). Default: 180. */
    @SerializedName("sub_ability_upgrade_l2_to_l3_cost")
    public int subAbilityUpgradeL2ToL3Cost = 180;

    // ── Quirk Crystal ─────────────────────────────────────────────────────

    /** MP cost to purchase a Quirk Crystal reroll from the Quest Menu shop. Default: 500. */
    @SerializedName("quirk_crystal_shop_cost")
    public int quirkCrystalShopCost = 500;

    /** Drop chance for Quirk Crystal from hostile mobs (0.0–1.0). Default: 0.005 (0.5%). */
    @SerializedName("quirk_crystal_mob_drop_chance")
    public float quirkCrystalMobDropChance = 0.005f;

    // ── Per-Quirk overrides ────────────────────────────────────────────────

    /**
     * Per-Quirk configuration overrides.
     * Any field not specified uses the global balance.json values.
     *
     * Structure:
     * {
     *   "explosion": {
     *     "damage_multiplier": 0.9,
     *     "cooldown_multiplier": 1.1,
     *     "mana_cost_multiplier": 1.0,
     *     "max_level": 10,
     *     "disabled": false
     *   }
     * }
     */
    @SerializedName("per_quirk_overrides")
    public Map<String, QuirkOverride> perQuirkOverrides = new LinkedHashMap<>();

    public static class QuirkOverride {
        @SerializedName("damage_multiplier")     public float   damageMultiplier    = 1.0f;
        @SerializedName("cooldown_multiplier")   public float   cooldownMultiplier  = 1.0f;
        @SerializedName("mana_cost_multiplier")  public float   manaCostMultiplier  = 1.0f;
        @SerializedName("max_level")             public int     maxLevel            = 10;
        @SerializedName("disabled")              public boolean disabled            = false;
        @SerializedName("notes")                 public String  notes               = "";
    }

    // ── Helper ────────────────────────────────────────────────────────────

    public QuirkOverride getOverride(String quirkId) {
        return perQuirkOverrides.getOrDefault(quirkId, new QuirkOverride());
    }
}
