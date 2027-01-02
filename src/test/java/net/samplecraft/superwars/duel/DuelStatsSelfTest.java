package net.samplecraft.superwars.duel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Regression checks for duel result accounting, ELO bounds, and persisted stats. */
public final class DuelStatsSelfTest {
    private DuelStatsSelfTest() {}

    public static void main(String[] args) throws Exception {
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

        require(DuelStats.getEloLeaderboard(0).isEmpty() && DuelStats.getEloLeaderboard(-1).isEmpty(),
            "Non-positive leaderboard limits should be empty");
        DuelStats.get(UUID.randomUUID()); // A stats record without a duel must stay off the leaderboard.
        var leaderboard = DuelStats.getEloLeaderboard(10);
        require(leaderboard.size() == 4,
            "Leaderboard should include played players and exclude untouched stats records");
        require(leaderboard.getFirst().getKey().equals(rankedWinner)
                && leaderboard.getLast().getKey().equals(rankedLoser),
            "Leaderboard entries should be ordered by descending ELO");
        require(DuelStats.getEloLeaderboard(1).size() == 1
                && DuelStats.getEloLeaderboard(1).getFirst().getKey().equals(rankedWinner),
            "Leaderboard limit should return only the highest-ranked players");

        casualWinStats.elo = Integer.MAX_VALUE;
        casualLossStats.elo = Integer.MIN_VALUE;
        leaderboard = DuelStats.getEloLeaderboard(10);
        require(leaderboard.getFirst().getKey().equals(casualWinner)
                && leaderboard.getLast().getKey().equals(casualLoser),
            "Leaderboard ordering must remain correct at integer ELO extremes");

        DuelStats.PlayerDuelStats rankProbe = new DuelStats.PlayerDuelStats();
        int[] rankThresholds = {999, 1000, 1200, 1400, 1700, 2000};
        String[] expectedRanks = {
            "§8§lBRONZE", "§7§lSILVER", "§a§lGOLD", "§b§lPLATINUM", "§d§lDIAMOND", "§6§lLEGEND"
        };
        for (int i = 0; i < rankThresholds.length; i++) {
            rankProbe.elo = rankThresholds[i];
            require(rankProbe.rank().equals(expectedRanks[i]),
                "Rank name should match ELO threshold " + rankThresholds[i]);
        }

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
        require(Math.abs(casualWinStats.winRate() - (100f / 3f)) < 0.01f
                && casualWinStats.formatSummary("OverflowProbe").contains("33% win rate"),
            "Win rate must use the unsaturated 64-bit duel total rather than the displayed int total");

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
        verifyConfiguredEloSettings();
        verifyPersistenceRoundTripAndSanitization();

        DuelStats.clearAllState();
        System.out.println("PASS: duel result stats cover casual/ranked ELO, draws, damage, MP, leaderboard, and invalid IDs");
    }

    private static void verifyConfiguredEloSettings() {
        var config = net.samplecraft.superwars.config.SuperwarsConfig.get();
        int oldKFactor = config.duelEloKFactor;
        int oldStarting = config.duelEloStartingValue;
        int oldMinimum = config.duelEloMinimum;
        try {
            config.duelEloKFactor = 40;
            config.duelEloStartingValue = 1_250;
            config.duelEloMinimum = 1_100;
            DuelStats.clearAllState();
            UUID winnerId = UUID.randomUUID();
            UUID loserId = UUID.randomUUID();
            require(DuelStats.get(winnerId).elo == 1_250,
                "New duel stats must use the configured starting ELO");
            require(DuelEloPolicy.minimumElo(1_100) == 1_100
                    && DuelEloPolicy.startingElo(500, 1_100) == 1_100
                    && DuelEloPolicy.startingElo(20_000, 0) == 1_000
                    && DuelEloPolicy.kFactor(40) == 40
                    && DuelEloPolicy.kFactor(-1) == 32,
                "ELO settings must be normalized to supported bounds");

            DuelStats.recordResult(winnerId, "ConfiguredWinner", loserId, "ConfiguredLoser",
                false, true, 0, 0, 0f, 0f, 0f, 0f);
            require(DuelStats.get(winnerId).elo == 1_270 && DuelStats.get(loserId).elo == 1_230,
                "Ranked result changes must use the configured K-factor");

            config.duelEloMinimum = 1_300;
            DuelStats.recordResult(winnerId, "ConfiguredWinner", loserId, "ConfiguredLoser",
                false, true, 0, 0, 0f, 0f, 0f, 0f);
            require(DuelStats.get(winnerId).elo >= 1_300 && DuelStats.get(loserId).elo >= 1_300,
                "ELO updates must respect the configured rating floor");
        } finally {
            config.duelEloKFactor = oldKFactor;
            config.duelEloStartingValue = oldStarting;
            config.duelEloMinimum = oldMinimum;
            DuelStats.clearAllState();
        }
    }

    private static void verifyPersistenceRoundTripAndSanitization() throws Exception {
        Path directory = Files.createTempDirectory("superwars-duel-stats-");
        Path dataFile = directory.resolve("duel-stats.nbt");
        try {
            DuelStats.clearAllState();
            setDataFile(dataFile);
            UUID savedId = UUID.randomUUID();
            UUID opponentId = UUID.randomUUID();
            DuelStats.recordResult(savedId, "SavedPlayer", opponentId, "Opponent",
                false, true, 9, -4, 3f, 2f, 7f, 5f);

            DuelStats.clearAllState();
            setDataFile(dataFile);
            invokeLoad();
            DuelStats.PlayerDuelStats restored = DuelStats.get(savedId);
            require(restored.wins == 1 && restored.elo > 1000
                    && restored.totalMpWon == 9 && restored.peakDamage == 3f
                    && restored.totalDamage == 7f && restored.history.size() == 1,
                "Saved duel stats should round-trip from compressed NBT");

            CompoundTag root = new CompoundTag();
            ListTag players = new ListTag();
            CompoundTag malformed = new CompoundTag();
            malformed.putString("uuid", "not-a-uuid");
            players.add(malformed);

            UUID sanitizedId = UUID.randomUUID();
            CompoundTag corruptStats = new CompoundTag();
            corruptStats.putString("uuid", sanitizedId.toString());
            corruptStats.putInt("wins", -9);
            corruptStats.putInt("losses", 7);
            corruptStats.putInt("draws", -2);
            corruptStats.putInt("elo", 15_000);
            corruptStats.putInt("totalMpWon", -5);
            corruptStats.putInt("totalMpLost", -6);
            corruptStats.putFloat("peakDamage", Float.NaN);
            corruptStats.putFloat("totalDamage", -2f);
            corruptStats.putInt("winStreak", -4);
            corruptStats.putInt("bestStreak", 3);
            ListTag history = new ListTag();
            for (int i = 0; i < 12; i++) {
                CompoundTag entry = new CompoundTag();
                entry.putString("opp", "Opponent" + i);
                entry.putString("result", "WIN");
                entry.putInt("mp", 5);
                entry.putLong("ts", 123L + i);
                history.add(entry);
            }
            corruptStats.put("history", history);
            players.add(corruptStats);
            root.put("players", players);
            NbtIo.writeCompressed(root, dataFile);

            DuelStats.clearAllState();
            setDataFile(dataFile);
            invokeLoad();
            DuelStats.PlayerDuelStats sanitized = DuelStats.get(sanitizedId);
            require(sanitized.wins == 0 && sanitized.losses == 7 && sanitized.draws == 0
                    && sanitized.elo == 10_000 && sanitized.totalMpWon == 0
                    && sanitized.totalMpLost == 0 && sanitized.peakDamage == 0f
                    && sanitized.totalDamage == 0f && sanitized.winStreak == 0
                    && sanitized.bestStreak == 3 && sanitized.history.size() == 10
                    && sanitized.history.getFirst().opponentName().equals("Opponent2")
                    && sanitized.history.getLast().opponentName().equals("Opponent11"),
                "Malformed rows must be skipped, corrupt values sanitized, and loaded history capped to the newest ten");
        } finally {
            DuelStats.clearAllState();
            Files.deleteIfExists(dataFile);
            Files.deleteIfExists(directory);
        }
    }

    private static void setDataFile(Path dataFile) throws Exception {
        Field field = DuelStats.class.getDeclaredField("dataFile");
        field.setAccessible(true);
        field.set(null, dataFile);
    }

    private static void invokeLoad() throws Exception {
        Method method = DuelStats.class.getDeclaredMethod("load");
        method.setAccessible(true);
        method.invoke(null);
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
