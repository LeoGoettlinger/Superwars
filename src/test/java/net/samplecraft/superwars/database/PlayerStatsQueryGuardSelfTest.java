package net.samplecraft.superwars.database;

import java.util.List;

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

    private static void verifyStatsRowCalculationsAndFormatting() {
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
    }
}
