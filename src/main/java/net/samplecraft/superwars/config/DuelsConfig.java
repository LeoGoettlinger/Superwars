package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * duels.json — Quirk Duel system configuration.
 */
public class DuelsConfig {

    // ── Timing ────────────────────────────────────────────────────────────

    /** Seconds a duel challenge is valid before expiring. Default: 30. */
    @SerializedName("challenge_expire_seconds")  public int     challengeExpireSeconds  = 30;

    /** Warmup duration in ticks (3-2-1 countdown before fight starts). Default: 80 (4s). */
    @SerializedName("warmup_ticks")              public int     warmupTicks             = 80;

    /** Maximum duel duration in seconds before HP tiebreak. Default: 120. */
    @SerializedName("max_duration_seconds")      public int     maxDurationSeconds      = 120;

    /** HP threshold (raw) below which a player is considered defeated. Default: 4.0 (2 hearts). */
    @SerializedName("defeat_hp_threshold")       public float   defeatHpThreshold       = 4.0f;

    // ── Rewards ───────────────────────────────────────────────────────────

    /** MP awarded to duel winner. Default: 50. */
    @SerializedName("win_mp_reward")             public int     winMpReward             = 50;

    /** MP awarded to duel loser (participation). Default: 15. */
    @SerializedName("lose_mp_reward")            public int     loseMpReward            = 15;

    /** MP awarded to both players on a draw. Default: 15. */
    @SerializedName("draw_mp_reward")            public int     drawMpReward            = 15;

    /** Maximum MP that can be bet in a single duel. 0 = no limit. Default: 500. */
    @SerializedName("max_bet_amount")            public int     maxBetAmount            = 500;

    // ── ELO ───────────────────────────────────────────────────────────────

    /** ELO K-factor (how much ELO changes per duel). Default: 32. */
    @SerializedName("elo_k_factor")              public int     eloKFactor              = 32;

    /** Starting ELO for new players. Default: 1000. */
    @SerializedName("elo_starting_value")        public int     eloStartingValue        = 1000;

    /** Minimum ELO (floor). Default: 0. */
    @SerializedName("elo_minimum")               public int     eloMinimum              = 0;

    // ── PvP rules ─────────────────────────────────────────────────────────

    /** If true, players outside a duel cannot damage players inside a duel, and vice versa. */
    @SerializedName("isolate_duel_damage")       public boolean isolateDuelDamage       = true;

    /** If true, the server broadcasts the duel result to all online players. */
    @SerializedName("broadcast_results")         public boolean broadcastResults        = true;

    /** If true, ranked duels show ELO changes in the broadcast. */
    @SerializedName("broadcast_elo_changes")     public boolean broadcastEloChanges     = true;

    // ── Arena positions ───────────────────────────────────────────────────

    /**
     * Optional fixed arena positions. When set (Y != 0), both players are
     * teleported to these coordinates at duel start.
     * Leave Y at 0 to fight in-place (no teleport).
     */
    @SerializedName("arena_pos1_x")              public double  arenaPos1X              = 0;
    @SerializedName("arena_pos1_y")              public double  arenaPos1Y              = 0;
    @SerializedName("arena_pos1_z")              public double  arenaPos1Z              = 0;
    @SerializedName("arena_pos2_x")              public double  arenaPos2X              = 0;
    @SerializedName("arena_pos2_y")              public double  arenaPos2Y              = 0;
    @SerializedName("arena_pos2_z")              public double  arenaPos2Z              = 0;

    /** Dimension for the arena (e.g. "minecraft:overworld"). Empty = same as challenger. */
    @SerializedName("arena_dimension")           public String  arenaDimension          = "";

    // ── State save/restore ────────────────────────────────────────────────

    /** Save and restore player inventory before/after duel. Default: true. */
    @SerializedName("save_restore_inventory")    public boolean saveRestoreInventory    = true;

    /** Save and restore player position after duel. Default: true. */
    @SerializedName("save_restore_position")     public boolean saveRestorePosition     = true;

    /** Minimum HP to restore post-duel (prevents dying immediately after). Default: 8.0 (4 hearts). */
    @SerializedName("post_duel_min_hp")          public float   postDuelMinHp           = 8.0f;
}
