package net.samplecraft.superwars.stats;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.database.*;
import net.samplecraft.superwars.duel.DuelStats;
import net.samplecraft.superwars.quest.QuestManager;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PlayerStatsManager — coordinates all player stat tracking and DB synchronisation.
 *
 * ┌─────────────────────────────────────────────────────────────────┐
 * │  ARCHITECTURE                                                   │
 * │                                                                 │
 * │  ┌──────────┐   events    ┌────────────────────┐               │
 * │  │ Game     │────────────▶│ PlayerStatsManager │               │
 * │  │ Events   │             │  (in-memory cache) │               │
 * │  └──────────┘             └────────┬───────────┘               │
 * │                                    │ batch write every 60s     │
 * │                                    ▼                           │
 * │                           ┌────────────────────┐               │
 * │                           │  SQLite Database   │               │
 * │                           │  superwars.db      │               │
 * │                           └────────────────────┘               │
 * │                                    │ read on /stats request    │
 * │                                    ▼                           │
 * │                           ┌────────────────────┐               │
 * │                           │  Network Packet    │               │
 * │                           │  → Client Display  │               │
 * │                           └────────────────────┘               │
 * └─────────────────────────────────────────────────────────────────┘
 *
 * MULTIPLAYER SAFETY:
 *   All DB writes happen SERVER-SIDE ONLY.
 *   Clients receive formatted text via packets — never raw DB access.
 *   The database file lives under world/data/ — on the server's disk.
 *   In singleplayer, the integrated server manages the DB identically.
 */
public class PlayerStatsManager {

    // In-memory counters that are flushed to DB periodically
    // Avoids a DB write on every single ability use (20/s)
    private static final Map<UUID, DirtyStats> DIRTY = new ConcurrentHashMap<>();

    /** Pending increments not yet flushed to DB. */
    private static class DirtyStats {
        long playtimeIncrementS = 0;
        int  abilityUseIncrement = 0;
        int  killIncrement       = 0;
        int  bossKillIncrement   = 0;
        double dmgIncrement      = 0;
        double peakDmgThisTick   = 0;
        int  questIncrement      = 0;
        int  mpEarnedIncrement   = 0;
        int  mpSpentIncrement    = 0;
        int  domainIncrement     = 0;
    }

    private static DirtyStats dirty(UUID uuid) {
        return DIRTY.computeIfAbsent(uuid, k -> new DirtyStats());
    }

    // ── Event hooks (called from existing systems) ─────────────────────────

    public static void onAbilityUsed(UUID uuid, String abilityId) {
        dirty(uuid).abilityUseIncrement++;
        AbilityUsageTable.increment(uuid.toString(), abilityId);
        ServerStatsTracker.recordAbilityUse();
    }

    public static void onMobKill(UUID uuid) {
        dirty(uuid).killIncrement++;
    }

    public static void onBossKill(UUID uuid) {
        dirty(uuid).bossKillIncrement++;
        dirty(uuid).killIncrement++;
    }

    public static void onDamageDealt(UUID uuid, float hearts) {
        DirtyStats d = dirty(uuid);
        d.dmgIncrement += hearts;
        d.peakDmgThisTick = Math.max(d.peakDmgThisTick, hearts);
    }

    public static void onQuestComplete(UUID uuid, String questId, String questName,
                                        int mpReward, boolean isWeekly) {
        dirty(uuid).questIncrement++;
        dirty(uuid).mpEarnedIncrement += mpReward;
        QuestLogTable.record(uuid.toString(), questId, questName, mpReward, isWeekly);
        ServerStatsTracker.recordQuestComplete();
        ServerStatsTracker.recordMpAwarded(mpReward);
    }

    public static void onMpSpent(UUID uuid, int amount) {
        dirty(uuid).mpSpentIncrement += amount;
        ServerStatsTracker.recordMpSpent(amount);
    }

    public static void onDomainExpansion(UUID uuid) {
        dirty(uuid).domainIncrement++;
        ServerStatsTracker.recordDomain();
    }

    public static void onQuirkAssigned(UUID uuid) {
        PlayerStatsTable.increment(uuid.toString(), "quirk_assigns", 1);
        ServerStatsTracker.recordQuirkAssign();
    }

    // ── Tick (called from SuperwarsTicker) ────────────────────────────────

    /** Called every 20 ticks (1 second). Increments playtime per online player. */
    public static void tickPlaytime(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            dirty(player.getUUID()).playtimeIncrementS++;
        }
    }

    /** Called every 1200 ticks (60 seconds). Flushes dirty stats to DB. */
    public static void flushAll(MinecraftServer server) {
        DIRTY.forEach((uuid, d) -> flush(uuid, d, server));
        DIRTY.clear();
    }

    private static void flush(UUID uuid, DirtyStats d, MinecraftServer server) {
        if (!SuperwarsDatabase.isReady()) return;

        // Batch increment queries
        if (d.playtimeIncrementS > 0)
            PlayerStatsTable.increment(uuid.toString(), "playtime_s", d.playtimeIncrementS);
        if (d.abilityUseIncrement > 0)
            PlayerStatsTable.increment(uuid.toString(), "ability_uses", d.abilityUseIncrement);
        if (d.killIncrement > 0)
            PlayerStatsTable.increment(uuid.toString(), "kills", d.killIncrement);
        if (d.bossKillIncrement > 0)
            PlayerStatsTable.increment(uuid.toString(), "boss_kills", d.bossKillIncrement);
        if (d.dmgIncrement > 0)
            PlayerStatsTable.increment(uuid.toString(), "total_dmg", (long)(d.dmgIncrement * 10));
        if (d.peakDmgThisTick > 0)
            PlayerStatsTable.updatePeak(uuid.toString(), "peak_dmg", d.peakDmgThisTick);
        if (d.questIncrement > 0)
            PlayerStatsTable.increment(uuid.toString(), "quests_done", d.questIncrement);
        if (d.mpEarnedIncrement > 0)
            PlayerStatsTable.increment(uuid.toString(), "mp_earned", d.mpEarnedIncrement);
        if (d.mpSpentIncrement > 0)
            PlayerStatsTable.increment(uuid.toString(), "mp_spent", d.mpSpentIncrement);
        if (d.domainIncrement > 0)
            PlayerStatsTable.increment(uuid.toString(), "domains_used", d.domainIncrement);

        // Sync live data (Quirk, Mana, MP) from components
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        if (player != null) {
            syncLiveData(player);
        }
    }

    /** Sync dynamic fields (quirk, level, MP, mana) that change frequently. */
    public static void syncLiveData(ServerPlayer player) {
        QuirkComponent qc = QuirkComponent.get(player);
        ManaComponent  mc = ManaComponent.get(player);
        if (qc == null || mc == null) return;

        // Update username and live dynamic fields
        String uuid = player.getStringUUID();

        // Duel ELO from DuelStats
        int elo = DuelStats.get(player.getUUID()).elo;

        // Count UA unlocked
        int uaCount = (int) net.samplecraft.superwars.registry.AbilityRegistry.getAllIds().stream()
            .filter(id -> qc.getUniversalAbilityLevel(id) >= 1).count();

        // Best streak from QuestManager
        Integer streakBest = QuestManager.getStreak(player.getUUID());

        try (java.sql.Connection conn = SuperwarsDatabase.get();
             java.sql.PreparedStatement ps = conn.prepareStatement("""
                UPDATE player_stats SET
                    username=?, last_seen=?,
                    quirk_id=?, quirk_level=?, magic_points=?,
                    duel_elo=?, duel_wins=?, duel_losses=?, duel_draws=?,
                    duel_streak=?, duel_best=?,
                    streak_best=?, mana_max=?, mana_pool_lv=?, ua_unlocked=?
                WHERE uuid=?
                """)) {
            DuelStats.PlayerDuelStats ds = DuelStats.get(player.getUUID());
            ps.setString(1,  player.getName().getString());
            ps.setLong(2,    System.currentTimeMillis());
            ps.setString(3,  qc.getQuirkId() != null ? qc.getQuirkId() : "");
            ps.setInt(4,     qc.getQuirkLevel());
            ps.setInt(5,     qc.getMagicPoints());
            ps.setInt(6,     ds.elo);
            ps.setInt(7,     ds.wins);
            ps.setInt(8,     ds.losses);
            ps.setInt(9,     ds.draws);
            ps.setInt(10,    ds.winStreak);
            ps.setInt(11,    ds.bestStreak);
            ps.setInt(12,    streakBest != null ? streakBest : 0);
            ps.setDouble(13, mc.getMaxMana());
            ps.setInt(14,    mc.getPoolLevel());
            ps.setInt(15,    uaCount);
            ps.setString(16, uuid);
            ps.executeUpdate();
        } catch (java.sql.SQLException e) {
            SuperwarsMain.LOGGER.warn("[DB] syncLiveData failed for {}: {}", player.getName().getString(), e.getMessage());
        }
    }

    /** Called on player join — ensure DB row exists and sync. */
    public static void onPlayerJoin(ServerPlayer player) {
        String uuid = player.getStringUUID();
        PlayerStatsTable.ensureExists(uuid, player.getName().getString());
    }

    /** Clear dirty buffer (called on server stop). */
    public static void clearDirtyBuffer() { DIRTY.clear(); }

    /** Called on player disconnect — final flush. */
    public static void onPlayerLeave(ServerPlayer player, MinecraftServer server) {
        UUID uuid = player.getUUID();
        DirtyStats d = DIRTY.remove(uuid);
        if (d != null) flush(uuid, d, server);
        syncLiveData(player);
    }
}
