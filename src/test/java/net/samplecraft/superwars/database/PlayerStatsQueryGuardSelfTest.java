package net.samplecraft.superwars.database;

import java.util.List;

/** Regression test for dynamic SQL identifier allowlists and leaderboard bounds. */
public final class PlayerStatsQueryGuardSelfTest {
    private PlayerStatsQueryGuardSelfTest() {}

    public static void main(String[] args) {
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
}
