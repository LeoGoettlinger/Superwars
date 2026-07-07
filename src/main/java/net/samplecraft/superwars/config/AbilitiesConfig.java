package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * abilities.json — Universal Abilities and upgrade system costs.
 */
public class AbilitiesConfig {

    // ── Universal Ability unlock costs ────────────────────────────────────

    /** MP cost to unlock Rasengan. Default: 100. */
    @SerializedName("rasengan_unlock_cost")          public int rasenganUnlockCost       = 100;
    @SerializedName("rasengan_upgrade_costs")        public int[] rasenganUpgradeCosts   = {0, 0, 80, 180, 320};

    /** MP cost to unlock Chidori. Default: 100. */
    @SerializedName("chidori_unlock_cost")           public int chidoriUnlockCost        = 100;
    @SerializedName("chidori_upgrade_costs")         public int[] chidoriUpgradeCosts    = {0, 0, 80, 180, 320};

    /** MP cost to unlock Shadow Clone Jutsu. Default: 120. */
    @SerializedName("shadow_clone_unlock_cost")      public int shadowCloneUnlockCost    = 120;
    @SerializedName("shadow_clone_upgrade_costs")    public int[] shadowCloneUpgradeCosts= {0, 0, 80, 180, 320};

    /** MP cost to unlock Infinite Void. Default: 250. */
    @SerializedName("infinite_void_unlock_cost")     public int infiniteVoidUnlockCost   = 250;
    @SerializedName("infinite_void_upgrade_costs")   public int[] infiniteVoidUpgradeCosts = {0, 0, 150, 300, 500};

    /** MP cost to unlock Malevolent Shrine. Default: 250. */
    @SerializedName("malevolent_shrine_unlock_cost")   public int malevolentShrineUnlockCost  = 250;
    @SerializedName("malevolent_shrine_upgrade_costs") public int[] malevolentShrineUpgradeCosts = {0, 0, 150, 300, 500};

    // ── Domain Expansion prerequisites ───────────────────────────────────

    /** Minimum quests completed to unlock either Domain Expansion. Default: 20. */
    @SerializedName("domain_expansion_quest_prerequisite")
    public int domainExpansionQuestPrerequisite = 20;

    /** Minimum Universal Ability level elsewhere required before Domain Expansion unlock. Default: 3. */
    @SerializedName("domain_expansion_ua_level_prerequisite")
    public int domainExpansionUaLevelPrerequisite = 3;

    // ── Mana upgrade costs ────────────────────────────────────────────────

    @SerializedName("mana_pool_upgrade_costs")
    public int[] manaPoolUpgradeCosts = {0, 60, 130, 250, 400, 600};

    @SerializedName("mana_regen_upgrade_costs")
    public int[] manaRegenUpgradeCosts = {0, 80, 180, 350};

    @SerializedName("mana_efficiency_upgrade_costs")
    public int[] manaEfficiencyUpgradeCosts = {0, 150, 300, 500};
}
