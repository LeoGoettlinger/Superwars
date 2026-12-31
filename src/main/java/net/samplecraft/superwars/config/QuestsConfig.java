package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * quests.json — Quest system configuration.
 */
public class QuestsConfig {

    // ── Refresh schedule ──────────────────────────────────────────────────

    /** Number of daily quests assigned per player. Range: 1–20. Default: 4. */
    @SerializedName("daily_quest_count")       public int    dailyQuestCount      = 4;

    /** Number of weekly quests assigned per player. Range: 1–10. Default: 2. */
    @SerializedName("weekly_quest_count")      public int    weeklyQuestCount     = 2;

    /** UTC time for daily quest reset (HH:MM format). Default: "06:00". */
    @SerializedName("daily_reset_time_utc")    public String dailyResetTimeUtc    = "06:00";

    /** Day of week for weekly quest reset. Case-insensitive; Default: "MONDAY". */
    @SerializedName("weekly_reset_day")        public String weeklyResetDay       = "MONDAY";

    // ── Streak ────────────────────────────────────────────────────────────

    /** MP bonus awarded for completing all daily quests N consecutive days. Default: 20. */
    @SerializedName("streak_bonus_mp")         public int    streakBonusMp        = 20;

    /** Consecutive days required for the streak bonus. Range: 1–365. Default: 3. */
    @SerializedName("streak_required_days")    public int    streakRequiredDays   = 3;

    // ── Rewards ───────────────────────────────────────────────────────────

    /** MP reward range for Combat quests [min, max]. */
    @SerializedName("combat_reward_range")     public int[]  combatRewardRange     = {15, 40};

    /** MP reward range for Exploration quests [min, max]. */
    @SerializedName("explore_reward_range")    public int[]  exploreRewardRange    = {10, 25};

    /** MP reward range for Farming/Crafting quests [min, max]. */
    @SerializedName("farming_reward_range")    public int[]  farmingRewardRange    = {10, 20};

    /** MP reward range for Boss/Challenge weekly quests [min, max]. */
    @SerializedName("boss_reward_range")       public int[]  bossRewardRange       = {80, 150};

    /** MP reward range for Social quests [min, max]. */
    @SerializedName("social_reward_range")     public int[]  socialRewardRange     = {20, 35};

    // ── Quest sharing ─────────────────────────────────────────────────────

    /** Quest types shared to party members (comma-separated Type names). */
    @SerializedName("party_shared_quest_types")
    public String[] partySharedQuestTypes = {"KILL_ELDER_GUARDIAN", "DEFEAT_WARDEN", "SURVIVE_RAID"};
}
