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
        int  quirkAssignIncrement = 0;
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
        if (uuid == null || !Float.isFinite(hearts) || hearts <= 0) return;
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
        if (uuid == null || amount <= 0) return;
        dirty(uuid).mpSpentIncrement += amount;
        ServerStatsTracker.recordMpSpent(amount);
    }

    public static void onDomainExpansion(UUID uuid) {
        dirty(uuid).domainIncrement++;
        ServerStatsTracker.recordDomain();
    }

    public static void onQuirkAssigned(UUID uuid) {
        dirty(uuid).quirkAssignIncrement++;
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
        // The game event hooks and ticker run on the server thread. Each field is cleared only
        // after its own SQL update succeeds; unavailable/broken DB writes stay queued for retry.
        DIRTY.forEach((uuid, d) -> {
            if (flush(uuid, d, server) && isEmpty(d)) DIRTY.remove(uuid, d);
        });
    }

    private static boolean flush(UUID uuid, DirtyStats d, MinecraftServer server) {
        if (!SuperwarsDatabase.isReady()) return false;

        String playerId = uuid.toString();
        if (d.playtimeIncrementS > 0) {
            if (!PlayerStatsTable.increment(playerId, "playtime_s", d.playtimeIncrementS)) return false;
            d.playtimeIncrementS = 0;
        }
        if (d.abilityUseIncrement > 0) {
            if (!PlayerStatsTable.increment(playerId, "ability_uses", d.abilityUseIncrement)) return false;
            d.abilityUseIncrement = 0;
        }
        if (d.killIncrement > 0) {
            if (!PlayerStatsTable.increment(playerId, "kills", d.killIncrement)) return false;
            d.killIncrement = 0;
        }
        if (d.bossKillIncrement > 0) {
            if (!PlayerStatsTable.increment(playerId, "boss_kills", d.bossKillIncrement)) return false;
            d.bossKillIncrement = 0;
        }
        if (d.dmgIncrement > 0) {
            long damageTenths = (long) Math.floor(d.dmgIncrement * 10.0 + 1.0e-7);
            if (damageTenths > 0) {
                if (!PlayerStatsTable.increment(playerId, "total_dmg", damageTenths)) return false;
                d.dmgIncrement -= damageTenths / 10.0;
                if (Math.abs(d.dmgIncrement) < 1.0e-7) d.dmgIncrement = 0;
            }
        }
        if (d.peakDmgThisTick > 0) {
            if (!PlayerStatsTable.updatePeak(playerId, "peak_dmg", d.peakDmgThisTick)) return false;
            d.peakDmgThisTick = 0;
        }
        if (d.questIncrement > 0) {
            if (!PlayerStatsTable.increment(playerId, "quests_done", d.questIncrement)) return false;
            d.questIncrement = 0;
        }
        if (d.mpEarnedIncrement > 0) {
            if (!PlayerStatsTable.increment(playerId, "mp_earned", d.mpEarnedIncrement)) return false;
            d.mpEarnedIncrement = 0;
        }
        if (d.mpSpentIncrement > 0) {
            if (!PlayerStatsTable.increment(playerId, "mp_spent", d.mpSpentIncrement)) return false;
            d.mpSpentIncrement = 0;
        }
        if (d.domainIncrement > 0) {
            if (!PlayerStatsTable.increment(playerId, "domains_used", d.domainIncrement)) return false;
            d.domainIncrement = 0;
        }
        if (d.quirkAssignIncrement > 0) {
            if (!PlayerStatsTable.increment(playerId, "quirk_assigns", d.quirkAssignIncrement)) return false;
            d.quirkAssignIncrement = 0;
        }

        // Sync live data (Quirk, Mana, MP) from components
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        if (player != null) syncLiveData(player);
        return true;
    }

    private static boolean isEmpty(DirtyStats d) {
        return d.playtimeIncrementS == 0 && d.abilityUseIncrement == 0 && d.killIncrement == 0
            && d.bossKillIncrement == 0 && d.dmgIncrement == 0 && d.peakDmgThisTick == 0
            && d.questIncrement == 0 && d.mpEarnedIncrement == 0 && d.mpSpentIncrement == 0
            && d.domainIncrement == 0 && d.quirkAssignIncrement == 0;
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

    /** Clear world-scoped dirty state after shutdown persistence has been attempted. */
    public static void clearDirtyBuffer() {
        if (!DIRTY.isEmpty()) {
            SuperwarsMain.LOGGER.warn(
                "[DB] Clearing {} player stat buffer(s) with unflushed values after shutdown; the database was unavailable or rejected writes.",
                DIRTY.size());
        }
        DIRTY.clear();
    }

    /** Called on player disconnect — final flush. */
    public static void onPlayerLeave(ServerPlayer player, MinecraftServer server) {
        UUID uuid = player.getUUID();
        DirtyStats d = DIRTY.get(uuid);
        if (d != null && flush(uuid, d, server) && isEmpty(d)) DIRTY.remove(uuid, d);
        syncLiveData(player);
    }
}
