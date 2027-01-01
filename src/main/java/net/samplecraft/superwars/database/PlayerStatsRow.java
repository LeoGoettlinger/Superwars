package net.samplecraft.superwars.database;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.*;
import java.time.format.DateTimeFormatter;

/**
 * PlayerStatsRow — data transfer object for a single player's stats row.
 * Populated by SQL queries, formatted by PlayerStatsFormatter.
 */
public class PlayerStatsRow {

    public String uuid;
    public String username;
    public long   firstSeen;
    public long   lastSeen;
    public long   playtimeSeconds;

    // Quirk
    public String quirkId;
    public int    quirkLevel;
    public int    magicPoints;

    // Quest
    public int    questsDone;
    public int    streakBest;
    public int    mpEarned;
    public int    mpSpent;

    // Combat
    public int    abilityUses;
    public int    kills;
    public int    bossKills;
    public double totalDmg;
    public double peakDmg;

    // Duel
    public int    duelWins;
    public int    duelLosses;
    public int    duelDraws;
    public int    duelElo;
    public int    duelStreak;
    public int    duelBest;

    // Misc
    public int    domainsUsed;
    public int    quirkAssigns;
    public double manaMax;
    public int    manaPoolLevel;
    public int    uaUnlocked;

    // ── Computed helpers ──────────────────────────────────────────────────

    public int totalDuels() { return (int) Math.min(Integer.MAX_VALUE, totalDuelsLong()); }

    public float winRate() {
        long total = totalDuelsLong();
        return total == 0 ? 0f : (float) (100.0 * Math.max(0L, (long) duelWins) / total);
    }

    private long totalDuelsLong() {
        return Math.max(0L, (long) duelWins) + Math.max(0L, (long) duelLosses)
            + Math.max(0L, (long) duelDraws);
    }

    public String playtimeFormatted() {
        long safePlaytime = Math.max(0L, playtimeSeconds);
        long h = safePlaytime / 3600;
        long m = (safePlaytime % 3600) / 60;
        long s = safePlaytime % 60;
        if (h > 0)  return h + "h " + m + "m";
        if (m > 0)  return m + "m " + s + "s";
        return s + "s";
    }

    public String firstSeenFormatted() {
        return DateTimeFormatter.ofPattern("dd MMM yyyy")
            .withZone(ZoneOffset.UTC).format(Instant.ofEpochMilli(firstSeen));
    }

    public String lastSeenFormatted() {
        long now = System.currentTimeMillis();
        if (lastSeen >= now) return "Just now";
        long diff;
        try {
            diff = Math.subtractExact(now, lastSeen);
        } catch (ArithmeticException overflow) {
            diff = Long.MAX_VALUE;
        }
        if (diff < 60_000)       return "Just now";
        if (diff < 3_600_000)    return (diff / 60_000) + " min ago";
        if (diff < 86_400_000)   return (diff / 3_600_000) + "h ago";
        return (diff / 86_400_000) + "d ago";
    }

    public String eloRank() {
        if (duelElo >= 2000) return "§6§lLEGEND";
        if (duelElo >= 1700) return "§d§lDIAMOND";
        if (duelElo >= 1400) return "§b§lPLATINUM";
        if (duelElo >= 1200) return "§a§lGOLD";
        if (duelElo >= 1000) return "§7§lSILVER";
        return "§8§lBRONZE";
    }

    public String mpNetStr() {
        long net = (long) mpEarned - mpSpent;
        return (net >= 0 ? "§a+" : "§c") + net;
    }

    // ── Factory from SQL result set ───────────────────────────────────────

    public static PlayerStatsRow fromResultSet(ResultSet rs) throws SQLException {
        PlayerStatsRow r = new PlayerStatsRow();
        r.uuid           = rs.getString("uuid");
        r.username       = rs.getString("username");
        r.firstSeen      = rs.getLong("first_seen");
        r.lastSeen       = rs.getLong("last_seen");
        r.playtimeSeconds= rs.getLong("playtime_s");
        r.quirkId        = rs.getString("quirk_id");
        r.quirkLevel     = rs.getInt("quirk_level");
        r.magicPoints    = rs.getInt("magic_points");
        r.questsDone     = rs.getInt("quests_done");
        r.streakBest     = rs.getInt("streak_best");
        r.mpEarned       = rs.getInt("mp_earned");
        r.mpSpent        = rs.getInt("mp_spent");
        r.abilityUses    = rs.getInt("ability_uses");
        r.kills          = rs.getInt("kills");
        r.bossKills      = rs.getInt("boss_kills");
        r.totalDmg       = rs.getDouble("total_dmg");
        r.peakDmg        = rs.getDouble("peak_dmg");
        r.duelWins       = rs.getInt("duel_wins");
        r.duelLosses     = rs.getInt("duel_losses");
        r.duelDraws      = rs.getInt("duel_draws");
        r.duelElo        = rs.getInt("duel_elo");
        r.duelStreak     = rs.getInt("duel_streak");
        r.duelBest       = rs.getInt("duel_best");
        r.domainsUsed    = rs.getInt("domains_used");
        r.quirkAssigns   = rs.getInt("quirk_assigns");
        r.manaMax        = rs.getDouble("mana_max");
        r.manaPoolLevel  = rs.getInt("mana_pool_lv");
        r.uaUnlocked     = rs.getInt("ua_unlocked");
        return r;
    }
}
