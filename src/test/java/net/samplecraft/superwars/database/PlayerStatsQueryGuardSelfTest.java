package net.samplecraft.superwars.database;

import java.lang.reflect.Proxy;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Regression test for dynamic SQL identifier allowlists and leaderboard bounds. */
public final class PlayerStatsQueryGuardSelfTest {
    private PlayerStatsQueryGuardSelfTest() {}

    public static void main(String[] args) {
        verifyStatsRowCalculationsAndFormatting();
        List<String> incrementColumns = List.of(
            "playtime_s", "ability_uses", "kills", "boss_kills", "total_dmg", "quests_done",
            "mp_earned", "mp_spent", "domains_used", "quirk_assigns");
        for (String column : incrementColumns) {
            if (!PlayerStatsTable.isIncrementColumnAllowed(column)) {
                throw new AssertionError("Expected increment column to be accepted: " + column);
            }
        }

        List<String> rankingColumns = List.of(
            "magic_points", "duel_elo", "kills", "quests_done", "total_dmg", "ability_uses");
        for (String column : rankingColumns) {
            if (!PlayerStatsTable.isRankColumnAllowed(column)) {
                throw new AssertionError("Expected ranking column to be accepted: " + column);
            }
        }

        List<String> leaderboardColumns = List.of(
            "magic_points", "duel_elo", "kills", "quests_done", "total_dmg", "playtime_s", "ability_uses");
        for (String column : leaderboardColumns) {
            if (!PlayerStatsTable.isLeaderboardColumnAllowed(column)) {
                throw new AssertionError("Expected leaderboard column to be accepted: " + column);
            }
        }

        if (!PlayerStatsTable.isPeakColumnAllowed("peak_dmg")) {
            throw new AssertionError("Expected peak_dmg to be accepted for peak updates");
        }

        List<String> rejected = List.of(
            "", "kills DESC", "kills; DROP TABLE player_stats", "magic_points)--", "UUID", "unknown_column");
        for (String column : rejected) {
            if (PlayerStatsTable.isIncrementColumnAllowed(column)
                    || PlayerStatsTable.isPeakColumnAllowed(column)
                    || PlayerStatsTable.isRankColumnAllowed(column)
                    || PlayerStatsTable.isLeaderboardColumnAllowed(column)) {
                throw new AssertionError("Unsafe or unsupported SQL identifier was accepted: " + column);
            }
        }
        if (PlayerStatsTable.isLeaderboardColumnAllowed(null)
                || PlayerStatsTable.isRankColumnAllowed(null)
                || PlayerStatsTable.isIncrementColumnAllowed(null)
                || PlayerStatsTable.isPeakColumnAllowed(null)) {
            throw new AssertionError("Null SQL identifier must be rejected");
        }

        if (PlayerStatsTable.safeLeaderboardLimit(10) != 10
                || PlayerStatsTable.safeLeaderboardLimit(0) != 0
                || PlayerStatsTable.safeLeaderboardLimit(-1) != 0
                || PlayerStatsTable.safeLeaderboardLimit(Integer.MAX_VALUE) != 100) {
            throw new AssertionError("Leaderboard limit validation did not enforce 1..100 bounds");
        }

        System.out.println("PASS: player-stat SQL identifiers are allowlisted and leaderboard limits are bounded");
    }

    private static void verifyStatsRowResultMapping() {
        Map<String, Object> values = new HashMap<>();
        values.put("uuid", "player-uuid");
        values.put("username", "player-name");
        values.put("first_seen", 1L);
        values.put("last_seen", 2L);
        values.put("playtime_s", 3L);
        values.put("quirk_id", "hardening");
        values.put("quirk_level", 4);
        values.put("magic_points", 5);
        values.put("quests_done", 6);
        values.put("streak_best", 7);
        values.put("mp_earned", 8);
        values.put("mp_spent", 9);
        values.put("ability_uses", 10);
        values.put("kills", 11);
        values.put("boss_kills", 12);
        values.put("total_dmg", 13.5d);
        values.put("peak_dmg", 14.5d);
        values.put("duel_wins", 15);
        values.put("duel_losses", 16);
        values.put("duel_draws", 17);
        values.put("duel_elo", 18);
        values.put("duel_streak", 19);
        values.put("duel_best", 20);
        values.put("domains_used", 21);
        values.put("quirk_assigns", 22);
        values.put("mana_max", 23.5d);
        values.put("mana_pool_lv", 24);
        values.put("ua_unlocked", 25);
        ResultSet resultSet = (ResultSet) Proxy.newProxyInstance(
            ResultSet.class.getClassLoader(), new Class<?>[]{ResultSet.class}, (proxy, method, arguments) -> {
                if (method.getName().startsWith("get") && arguments != null
                        && arguments.length == 1 && arguments[0] instanceof String column) {
                    Object value = values.get(column);
                    if (value == null) throw new AssertionError("Unexpected result-set column: " + column);
                    return switch (method.getName()) {
                        case "getString" -> value.toString();
                        case "getLong" -> ((Number) value).longValue();
                        case "getInt" -> ((Number) value).intValue();
                        case "getDouble" -> ((Number) value).doubleValue();
                        default -> throw new AssertionError("Unexpected result-set accessor: " + method.getName());
                    };
                }
                throw new AssertionError("Unexpected ResultSet method: " + method.getName());
            });

        PlayerStatsRow row;
        try {
            row = PlayerStatsRow.fromResultSet(resultSet);
        } catch (java.sql.SQLException error) {
            throw new AssertionError("Mapping a complete stats row must not fail", error);
        }
        if (!"player-uuid".equals(row.uuid) || !"player-name".equals(row.username)
                || row.firstSeen != 1 || row.lastSeen != 2 || row.playtimeSeconds != 3
                || !"hardening".equals(row.quirkId) || row.quirkLevel != 4 || row.magicPoints != 5
                || row.questsDone != 6 || row.streakBest != 7 || row.mpEarned != 8 || row.mpSpent != 9
                || row.abilityUses != 10 || row.kills != 11 || row.bossKills != 12
                || row.totalDmg != 13.5d || row.peakDmg != 14.5d || row.duelWins != 15
                || row.duelLosses != 16 || row.duelDraws != 17 || row.duelElo != 18
                || row.duelStreak != 19 || row.duelBest != 20 || row.domainsUsed != 21
                || row.quirkAssigns != 22 || row.manaMax != 23.5d || row.manaPoolLevel != 24
                || row.uaUnlocked != 25) {
            throw new AssertionError("SQL result columns must map to the corresponding stats fields");
        }
    }

    private static void verifyStatsRowCalculationsAndFormatting() {
        verifyStatsRowResultMapping();
        PlayerStatsRow empty = new PlayerStatsRow();
        if (empty.totalDuels() != 0 || empty.winRate() != 0f || !"0s".equals(empty.playtimeFormatted())) {
            throw new AssertionError("Empty stats must report zero duels, zero win rate, and zero playtime");
        }

        PlayerStatsRow row = new PlayerStatsRow();
        row.duelWins = 2;
        row.duelLosses = 1;
        row.duelDraws = 1;
        if (row.totalDuels() != 4 || row.winRate() != 50f) {
            throw new AssertionError("Win rate must include wins, losses, and draws in its denominator");
        }
        row.duelWins = 0;
        if (row.winRate() != 0f) {
            throw new AssertionError("A player with no wins must have a zero win rate");
        }

        long[] seconds = {59, 60, 3_599, 3_600, 90_061};
        String[] formatted = {"59s", "1m 0s", "59m 59s", "1h 0m", "25h 1m"};
        for (int i = 0; i < seconds.length; i++) {
            row.playtimeSeconds = seconds[i];
            if (!formatted[i].equals(row.playtimeFormatted())) {
                throw new AssertionError("Unexpected playtime format at " + seconds[i] + " seconds");
            }
        }
        PlayerStatsRow epoch = new PlayerStatsRow();
        epoch.firstSeen = 0;
        if (!"01 Jan 1970".equals(epoch.firstSeenFormatted())) {
            throw new AssertionError("First-seen timestamps must be formatted in UTC");
        }
        long now = System.currentTimeMillis();
        epoch.lastSeen = now + 60_000;
        if (!"Just now".equals(epoch.lastSeenFormatted())) {
            throw new AssertionError("Future timestamps should be treated as just now");
        }
        epoch.lastSeen = now - 30_000;
        if (!"Just now".equals(epoch.lastSeenFormatted())) {
            throw new AssertionError("Recent timestamps should be formatted as just now");
        }
        epoch.lastSeen = now - 70_000;
        if (!"1 min ago".equals(epoch.lastSeenFormatted())) {
            throw new AssertionError("Recent past timestamps should be formatted in minutes");
        }
        epoch.lastSeen = now - 3_700_000;
        if (!"1h ago".equals(epoch.lastSeenFormatted())) {
            throw new AssertionError("Older timestamps should be formatted in hours");
        }
        epoch.lastSeen = now - 2L * 86_400_000;
        if (!"2d ago".equals(epoch.lastSeenFormatted())) {
            throw new AssertionError("Old timestamps should be formatted in days");
        }

        int[] eloValues = {999, 1_000, 1_199, 1_200, 1_399, 1_400, 1_699, 1_700, 1_999, 2_000};
        String[] ranks = {
            "§8§lBRONZE", "§7§lSILVER", "§7§lSILVER", "§a§lGOLD", "§a§lGOLD",
            "§b§lPLATINUM", "§b§lPLATINUM", "§d§lDIAMOND", "§d§lDIAMOND", "§6§lLEGEND"
        };
        for (int i = 0; i < eloValues.length; i++) {
            row.duelElo = eloValues[i];
            if (!ranks[i].equals(row.eloRank())) {
                throw new AssertionError("Unexpected ELO rank at " + eloValues[i] + " ELO");
            }
        }

        row.mpEarned = 100;
        row.mpSpent = 35;
        if (!"§a+65".equals(row.mpNetStr())) {
            throw new AssertionError("Positive net MP must carry a plus sign");
        }
        row.mpSpent = 100;
        if (!"§a+0".equals(row.mpNetStr())) {
            throw new AssertionError("Zero net MP must remain non-negative");
        }
        row.mpSpent = 135;
        if (!"§c-35".equals(row.mpNetStr())) {
            throw new AssertionError("Negative net MP must be formatted without a plus sign");
        }

        row.mpEarned = Integer.MAX_VALUE;
        row.mpSpent = Integer.MIN_VALUE;
        if (!"§a+4294967295".equals(row.mpNetStr())) {
            throw new AssertionError("Net MP must not overflow when earned and spent values have opposite extremes");
        }
        row.mpEarned = Integer.MIN_VALUE;
        row.mpSpent = Integer.MAX_VALUE;
        if (!"§c-4294967295".equals(row.mpNetStr())) {
            throw new AssertionError("Negative net MP must not overflow at opposite integer extremes");
        }

        row.duelWins = Integer.MAX_VALUE;
        row.duelLosses = Integer.MAX_VALUE;
        row.duelDraws = Integer.MAX_VALUE;
        if (row.totalDuels() != Integer.MAX_VALUE || Math.abs(row.winRate() - (100f / 3f)) > 0.001f) {
            throw new AssertionError("Duel totals and win rate must remain valid when counters exceed int range in sum");
        }
        row.duelWins = -1;
        row.duelLosses = -1;
        row.duelDraws = -1;
        if (row.totalDuels() != 0 || row.winRate() != 0f) {
            throw new AssertionError("Corrupt negative duel counters must not produce negative totals or rates");
        }

        row.playtimeSeconds = -1;
        if (!"0s".equals(row.playtimeFormatted())) {
            throw new AssertionError("Negative/corrupt playtime must be clamped to zero");
        }
        epoch.lastSeen = Long.MIN_VALUE;
        if (!"106751991167d ago".equals(epoch.lastSeenFormatted())) {
            throw new AssertionError("Extreme old timestamps must not wrap into a recent last-seen value");
        }
    }
}
