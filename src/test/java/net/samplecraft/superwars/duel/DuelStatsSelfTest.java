package net.samplecraft.superwars.duel;

import java.util.UUID;

/** Dependency-free regression checks for duel result accounting and ranked-only ELO. */
public final class DuelStatsSelfTest {
    private DuelStatsSelfTest() {}

    public static void main(String[] args) {
        DuelStats.clearAllState();
        UUID casualWinner = UUID.randomUUID();
        UUID casualLoser = UUID.randomUUID();
        DuelStats.recordResult(casualWinner, "CasualWinner", casualLoser, "CasualLoser",
            false, false, 12, -12, 5f, 3f, 18f, 11f);

        DuelStats.PlayerDuelStats casualWinStats = DuelStats.get(casualWinner);
        DuelStats.PlayerDuelStats casualLossStats = DuelStats.get(casualLoser);
        require(casualWinStats.wins == 1 && casualLossStats.losses == 1,
            "Casual result should update win/loss counters");
        require(casualWinStats.elo == 1000 && casualLossStats.elo == 1000,
            "Casual result must not alter ELO");
        require(casualWinStats.peakDamage == 5f && casualWinStats.totalDamage == 18f
                && casualLossStats.peakDamage == 3f && casualLossStats.totalDamage == 11f,
            "Peak and total damage must be accounted independently");
        require(casualWinStats.totalMpWon == 12 && casualLossStats.totalMpLost == 12,
            "MP changes should be accumulated with the correct sign");

        for (int i = 0; i < 11; i++) {
            DuelStats.recordResult(casualWinner, "CasualWinner", casualLoser, "CasualLoser",
                false, false, 0, 0, 0f, 0f, 0f, 0f);
        }
        require(casualWinStats.winStreak == 12 && casualWinStats.bestStreak == 12
                && casualWinStats.history.size() == 10,
            "Consecutive wins should advance streaks while history remains capped at ten entries");
        DuelStats.recordResult(casualWinner, "CasualWinner", casualLoser, "CasualLoser",
            true, false, 0, 0, 0f, 0f, 0f, 0f);
        require(casualWinStats.draws == 1 && casualLossStats.draws == 1
                && casualWinStats.winStreak == 0 && casualLossStats.winStreak == 0,
            "A draw should count for both players and reset active win streaks");

        UUID rankedWinner = UUID.randomUUID();
        UUID rankedLoser = UUID.randomUUID();
        DuelStats.recordResult(rankedWinner, "RankedWinner", rankedLoser, "RankedLoser",
            false, true, 0, 0, 1f, 2f, 1f, 2f);
        require(DuelStats.get(rankedWinner).elo > 1000 && DuelStats.get(rankedLoser).elo < 1000,
            "Ranked win/loss must apply opposite ELO changes");

        int winnerEloBeforeDraw = DuelStats.get(rankedWinner).elo;
        int loserEloBeforeDraw = DuelStats.get(rankedLoser).elo;
        DuelStats.recordResult(rankedWinner, "RankedWinner", rankedLoser, "RankedLoser",
            true, true, 0, 0, Float.NaN, Float.POSITIVE_INFINITY, -3f, 4f);
        require(DuelStats.get(rankedWinner).draws == 1 && DuelStats.get(rankedLoser).draws == 1,
            "Draw should increment both draw counters");
        require(DuelStats.get(rankedWinner).elo != winnerEloBeforeDraw
                && DuelStats.get(rankedLoser).elo != loserEloBeforeDraw,
            "Ranked draw should calculate ELO for both players");
        require(DuelStats.get(rankedWinner).peakDamage == 1f
                && DuelStats.get(rankedWinner).totalDamage == 1f
                && DuelStats.get(rankedLoser).peakDamage == 2f
                && DuelStats.get(rankedLoser).totalDamage == 6f,
            "Negative and non-finite damage values must not poison stats");

        require(DuelStats.getEloLeaderboard(0).isEmpty(), "Non-positive leaderboard limits should be empty");
        require(DuelStats.getEloLeaderboard(10).size() == 4,
            "Leaderboard should include players who have recorded a duel");

        casualWinStats.wins = Integer.MAX_VALUE;
        casualWinStats.losses = Integer.MAX_VALUE;
        casualWinStats.draws = Integer.MAX_VALUE;
        casualWinStats.winStreak = Integer.MAX_VALUE;
        casualWinStats.bestStreak = Integer.MAX_VALUE - 1;
        casualWinStats.totalMpWon = Integer.MAX_VALUE;
        casualWinStats.totalDamage = Float.MAX_VALUE;
        DuelStats.recordResult(casualWinner, "CasualWinner", casualLoser, "CasualLoser",
            false, false, Integer.MAX_VALUE, Integer.MIN_VALUE, 1f, 1f, 2f, 2f);
        require(casualWinStats.wins == Integer.MAX_VALUE
                && casualWinStats.losses == Integer.MAX_VALUE
                && casualWinStats.draws == Integer.MAX_VALUE
                && casualWinStats.totalDuels() == Integer.MAX_VALUE,
            "Duel counters and their total must saturate instead of overflowing");
        require(casualWinStats.winStreak == Integer.MAX_VALUE
                && casualWinStats.bestStreak == Integer.MAX_VALUE
                && casualWinStats.totalMpWon == Integer.MAX_VALUE
                && casualWinStats.totalDamage == Float.MAX_VALUE,
            "Streak, MP, and damage totals must saturate safely");

        DuelStats.PlayerDuelStats boundedWinner = DuelStats.get(rankedWinner);
        DuelStats.PlayerDuelStats boundedLoser = DuelStats.get(rankedLoser);
        boundedWinner.elo = Integer.MAX_VALUE;
        boundedLoser.elo = Integer.MIN_VALUE;
        DuelStats.recordResult(rankedWinner, "RankedWinner", rankedLoser, "RankedLoser",
            false, true, 0, 0, 0f, 0f, 0f, 0f);
        require(boundedWinner.elo == 10_000 && boundedLoser.elo == 0,
            "Ranked ELO must remain inside the supported range even from extreme stored values");

        expectIllegalArgument(() -> DuelStats.recordResult(rankedWinner, "same", rankedWinner, "same",
            false, false, 0, 0, 0f, 0f, 0f, 0f));

        DuelStats.clearAllState();
        System.out.println("PASS: duel result stats cover casual/ranked ELO, draws, damage, MP, leaderboard, and invalid IDs");
    }

    private static void expectIllegalArgument(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // Expected validation path.
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
