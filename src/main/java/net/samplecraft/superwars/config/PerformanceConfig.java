package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * performance.json — Server performance and entity limits.
 *
 * Tune these settings based on your server hardware.
 * A well-tuned performance config can eliminate all lag from Superwars
 * even on lower-end servers with many players.
 */
public class PerformanceConfig {

    // ── Particles ─────────────────────────────────────────────────────────

    /** Maximum particles spawned per single ability effect burst. Range: 1–500. Default: 80. */
    @SerializedName("max_particles_per_effect")
    public int maxParticlesPerEffect = 80;

    /** TPS threshold below which particle counts are automatically reduced. Default: 15.0. */
    @SerializedName("particle_reduction_tps_threshold")
    public double particleReductionTpsThreshold = 15.0;

    /** Factor to multiply particle count by when under load. Range: 0.1–1.0. Default: 0.5. */
    @SerializedName("particle_reduction_factor")
    public float particleReductionFactor = 0.5f;

    /** If TPS falls below this, disable particles entirely for that tick. Default: 10.0. */
    @SerializedName("particle_disable_tps_threshold")
    public double particleDisableTpsThreshold = 10.0;

    // ── Entities ──────────────────────────────────────────────────────────

    /** Maximum Shadow Clone entities per player. Range: 1–20. Default: 4. */
    @SerializedName("max_clones_per_player")
    public int maxClonesPerPlayer = 4;

    /** Maximum total Shadow Clone entities across the server. Default: 40. */
    @SerializedName("max_clones_server_total")
    public int maxClonesServerTotal = 40;

    /** Maximum Training Dummies per player. Default: 3. */
    @SerializedName("max_training_dummies_per_player")
    public int maxTrainingDummiesPerPlayer = 3;

    /** Maximum Training Dummies total on the server. Default: 20. */
    @SerializedName("max_training_dummies_server_total")
    public int maxTrainingDummiesServerTotal = 20;

    /** Auto-remove Training Dummies after this many seconds of no hits. 0 = never. Default: 0. */
    @SerializedName("training_dummy_auto_remove_seconds")
    public int trainingDummyAutoRemoveSeconds = 0;

    // ── Tick rates ────────────────────────────────────────────────────────

    /** How often (ticks) client HUD data is synced to players. Default: 2 (10/s). */
    @SerializedName("hud_sync_interval_ticks")
    public int hudSyncIntervalTicks = 2;

    /** How often (ticks) the scoreboard is updated. Default: 20 (1/s). */
    @SerializedName("scoreboard_update_interval_ticks")
    public int scoreboardUpdateIntervalTicks = 20;

    /** How often (ticks) idle particle effects play (lower = more particles). Default: 15. */
    @SerializedName("idle_particle_interval_ticks")
    public int idleParticleIntervalTicks = 15;

    // ── Networking ────────────────────────────────────────────────────────

    /**
     * Maximum size (in bytes) of a stats response packet.
     * Stats are truncated if they exceed this. Default: 32767 (Minecraft packet limit).
     */
    @SerializedName("max_stats_packet_bytes")
    public int maxStatsPacketBytes = 32767;
}
