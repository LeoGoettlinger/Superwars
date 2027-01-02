package net.samplecraft.superwars.duel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.config.SuperwarsConfig;

import java.nio.file.*;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * DuelStats — persistent per-player duel statistics and ELO ranking system.
 *
 * Tracks per player:
 *   wins, losses, draws, total MP won, total MP lost,
 *   peak damage dealt in a single hit, total damage dealt in duels,
 *   longest win streak, current win streak,
 *   ELO rating (starts at 1000, adjusted ±32 per result),
 *   last 10 duel history entries.
 *
 * Data persisted to: world/data/superwars_duel_stats.nbt
 *
 * ELO formula (simplified):
 *   K = 32
 *   Expected = 1 / (1 + 10^((opponentElo - playerElo) / 400))
 *   Delta = K * (result - Expected)    [result: 1=win, 0=loss, 0.5=draw]
 */
public class DuelStats {

    public record HistoryEntry(
        String opponentName,
        String result,      // "WIN", "LOSS", "DRAW"
        int mpChange,
        long timestamp
    ) {
        public String format() {
            String col = switch (result) { case "WIN" -> "§a"; case "LOSS" -> "§c"; default -> "§e"; };
            String time = DateTimeFormatter.ofPattern("MM/dd HH:mm")
                .withZone(ZoneOffset.UTC).format(Instant.ofEpochMilli(timestamp));
            String mpStr = mpChange >= 0 ? "§6+" + mpChange + " MP" : "§c" + mpChange + " MP";
            return String.format("§7%s %s%s§7 vs §f%s §7(%s§7)", time, col, result, opponentName, mpStr);
        }
    }

    public static class PlayerDuelStats {
        public int wins          = 0;
        public int losses        = 0;
        public int draws         = 0;
        public int elo           = configuredStartingElo();
        public int totalMpWon    = 0;
        public int totalMpLost   = 0;
        public float peakDamage  = 0f;
        public float totalDamage = 0f;
        public int winStreak     = 0;
        public int bestStreak    = 0;
        public final Deque<HistoryEntry> history = new ArrayDeque<>();

        public int totalDuels()  { return (int) Math.min(Integer.MAX_VALUE, totalDuelsLong()); }
        public float winRate()   {
            long total = totalDuelsLong();
            return total == 0 ? 0f : (float) (100.0 * Math.max(0L, (long) wins) / total);
        }

        private long totalDuelsLong() {
            return Math.max(0L, (long) wins) + Math.max(0L, (long) losses) + Math.max(0L, (long) draws);
        }
        public String rank()     { return eloToRank(elo); }

        public String formatSummary(String playerName) {
            return String.format(
                "§6§l━━━━ ⚔ Duel Stats: %s §6§l━━━━\n" +
                "§eELO: §f%d §8(%s§8)\n" +
                "§eRecord: §a%dW §c%dL §e%dD §7(%.0f%% win rate)\n" +
                "§eTotal Duels: §f%d\n" +
                "§eMost MP Won: §6+%d  §eMost Lost: §c%d\n" +
                "§ePeak Hit: §f%.1f♥\n" +
                "§eWin Streak: §a%d §8(best: §a%d§8)\n" +
                "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━",
                playerName, elo, rank(),
                wins, losses, draws, winRate(),
                totalDuels(), totalMpWon, totalMpLost,
                peakDamage, winStreak, bestStreak
            );
        }
    }

    private static final Map<UUID, PlayerDuelStats> STATS = new ConcurrentHashMap<>();
    private static Path dataFile;

    public static void init(MinecraftServer server) {
        clearAllState();
        dataFile = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data").resolve("superwars_duel_stats.nbt");
        load();
    }

    public static void clearAllState() {
        STATS.clear();
        dataFile = null;
    }

    public static PlayerDuelStats get(UUID uuid) {
        return STATS.computeIfAbsent(uuid, k -> new PlayerDuelStats());
    }

    /** Record a duel result, updating ELO only for ranked matches. */
    public static void recordResult(
            UUID winnerId, String winnerName,
            UUID loserId,  String loserName,
            boolean isDraw, boolean ranked,
            int winnerMpChange, int loserMpChange,
            float winnerPeakDmg, float loserPeakDmg,
            float winnerTotalDmg, float loserTotalDmg) {

        if (winnerId == null || loserId == null || winnerId.equals(loserId)) {
            throw new IllegalArgumentException("A duel result requires two distinct player IDs");
        }
        PlayerDuelStats ws = get(winnerId);
        PlayerDuelStats ls = get(loserId);

        double winnerExpected = expected(ws.elo, ls.elo);
        double loserExpected  = expected(ls.elo, ws.elo);
        double winnerResult   = isDraw ? 0.5 : 1.0;
        double loserResult    = isDraw ? 0.5 : 0.0;

        int kFactor = DuelEloPolicy.kFactor(SuperwarsConfig.get().duelEloKFactor);
        int winnerEloDelta = ranked ? (int) Math.round(kFactor * (winnerResult - winnerExpected)) : 0;
        int loserEloDelta  = ranked ? (int) Math.round(kFactor * (loserResult  - loserExpected)) : 0;
        float safeWinnerPeak = Float.isFinite(winnerPeakDmg) ? Math.max(0f, winnerPeakDmg) : 0f;
        float safeLoserPeak = Float.isFinite(loserPeakDmg) ? Math.max(0f, loserPeakDmg) : 0f;
        float safeWinnerTotal = Float.isFinite(winnerTotalDmg) ? Math.max(0f, winnerTotalDmg) : 0f;
        float safeLoserTotal = Float.isFinite(loserTotalDmg) ? Math.max(0f, loserTotalDmg) : 0f;

        // Update winner
        if (isDraw) { ws.draws = saturatingIncrement(ws.draws); ws.winStreak = 0; }
        else {
            ws.wins = saturatingIncrement(ws.wins);
            ws.winStreak = saturatingIncrement(ws.winStreak);
            ws.bestStreak = Math.max(ws.bestStreak, ws.winStreak);
        }
        ws.elo          = boundedElo((long) ws.elo + winnerEloDelta);
        ws.totalMpWon   = saturatingAdd(ws.totalMpWon, Math.max(0, winnerMpChange));
        ws.peakDamage   = Math.max(ws.peakDamage, safeWinnerPeak);
        ws.totalDamage = saturatingDamageAdd(ws.totalDamage, safeWinnerTotal);
        addHistory(ws, loserName, isDraw ? "DRAW" : "WIN", winnerMpChange);

        // Update loser
        if (isDraw) { ls.draws = saturatingIncrement(ls.draws); ls.winStreak = 0; }
        else        { ls.losses = saturatingIncrement(ls.losses); ls.winStreak = 0; }
        ls.elo          = boundedElo((long) ls.elo + loserEloDelta);
        ls.totalMpLost  = saturatingAdd(ls.totalMpLost, (int) Math.min(Integer.MAX_VALUE, Math.max(0L, -(long) loserMpChange)));
        ls.peakDamage   = Math.max(ls.peakDamage, safeLoserPeak);
        ls.totalDamage = saturatingDamageAdd(ls.totalDamage, safeLoserTotal);
        addHistory(ls, winnerName, isDraw ? "DRAW" : "LOSS", loserMpChange);

        save();
    }

    private static void addHistory(PlayerDuelStats stats, String opponent, String result, int mpChange) {
        stats.history.addLast(new HistoryEntry(opponent, result, mpChange, System.currentTimeMillis()));
        while (stats.history.size() > 10) stats.history.pollFirst();
    }

    /** Get sorted ELO leaderboard from all stored players. */
    public static List<Map.Entry<UUID, PlayerDuelStats>> getEloLeaderboard(int limit) {
        if (limit <= 0) return List.of();
        return STATS.entrySet().stream()
            .filter(e -> e.getValue().totalDuels() > 0)
            .sorted(Comparator.comparingInt((Map.Entry<UUID, PlayerDuelStats> e) -> e.getValue().elo).reversed())
            .limit(limit)
            .toList();
    }

    private static int configuredStartingElo() {
        SuperwarsConfig config = SuperwarsConfig.get();
        return DuelEloPolicy.startingElo(config.duelEloStartingValue, config.duelEloMinimum);
    }

    private static int boundedElo(long elo) {
        return DuelEloPolicy.bound(elo, SuperwarsConfig.get().duelEloMinimum);
    }

    private static int saturatingIncrement(int value) {
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : Math.max(0, value) + 1;
    }

    private static int saturatingAdd(int value, int increment) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, (long) value + increment));
    }

    private static float saturatingDamageAdd(float value, float increment) {
        if (!Float.isFinite(value) || value < 0f) value = 0f;
        if (!Float.isFinite(increment) || increment < 0f) return value;
        return (float) Math.min(Float.MAX_VALUE, (double) value + increment);
    }

    private static double expected(int playerElo, int opponentElo) {
        return 1.0 / (1.0 + Math.pow(10, ((long) opponentElo - playerElo) / 400.0));
    }

    private static String eloToRank(int elo) {
        if (elo >= 2000) return "§6§lLEGEND";
        if (elo >= 1700) return "§d§lDIAMOND";
        if (elo >= 1400) return "§b§lPLATINUM";
        if (elo >= 1200) return "§a§lGOLD";
        if (elo >= 1000) return "§7§lSILVER";
        return "§8§lBRONZE";
    }

    // ── Persistence ────────────────────────────────────────────────────────

    private static void save() {
        if (dataFile == null) return;
        try {
            Files.createDirectories(dataFile.getParent());
            CompoundTag root = new CompoundTag();
            ListTag players = new ListTag();
            STATS.forEach((uuid, s) -> {
                CompoundTag p = new CompoundTag();
                p.putString("uuid", uuid.toString());
                p.putInt("wins", s.wins); p.putInt("losses", s.losses); p.putInt("draws", s.draws);
                p.putInt("elo", s.elo);
                p.putInt("totalMpWon", s.totalMpWon); p.putInt("totalMpLost", s.totalMpLost);
                p.putFloat("peakDamage", s.peakDamage); p.putFloat("totalDamage", s.totalDamage);
                p.putInt("winStreak", s.winStreak); p.putInt("bestStreak", s.bestStreak);
                ListTag hist = new ListTag();
                s.history.forEach(h -> {
                    CompoundTag e = new CompoundTag();
                    e.putString("opp", h.opponentName()); e.putString("result", h.result());
                    e.putInt("mp", h.mpChange()); e.putLong("ts", h.timestamp());
                    hist.add(e);
                });
                p.put("history", hist);
                players.add(p);
            });
            root.put("players", players);
            net.minecraft.nbt.NbtIo.writeCompressed(root, dataFile);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[Superwars] Failed to save duel stats: {}", e.getMessage());
        }
    }

    private static void load() {
        if (dataFile == null || !Files.exists(dataFile)) return;
        try {
            CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(dataFile,
                net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            ListTag players = root.getList("players").orElse(new net.minecraft.nbt.ListTag());
            int skippedPlayers = 0;
            for (int i = 0; i < players.size(); i++) {
                try {
                    CompoundTag p = players.getCompound(i).orElse(new net.minecraft.nbt.CompoundTag());
                    UUID uuid = UUID.fromString(p.getString("uuid").orElse(""));
                    PlayerDuelStats s = new PlayerDuelStats();
                    s.wins = Math.max(0, p.getInt("wins").orElse(0));
                    s.losses = Math.max(0, p.getInt("losses").orElse(0));
                    s.draws = Math.max(0, p.getInt("draws").orElse(0));
                    s.elo = boundedElo(p.getInt("elo").orElse(configuredStartingElo()));
                    s.totalMpWon = Math.max(0, p.getInt("totalMpWon").orElse(0));
                    s.totalMpLost = Math.max(0, p.getInt("totalMpLost").orElse(0));
                    float loadedPeak = p.getFloat("peakDamage").orElse(0f);
                    float loadedTotal = p.getFloat("totalDamage").orElse(0f);
                    s.peakDamage = Float.isFinite(loadedPeak) ? Math.max(0f, loadedPeak) : 0f;
                    s.totalDamage = Float.isFinite(loadedTotal) ? Math.max(0f, loadedTotal) : 0f;
                    s.winStreak = Math.max(0, p.getInt("winStreak").orElse(0));
                    s.bestStreak = Math.max(s.winStreak, Math.max(0, p.getInt("bestStreak").orElse(0)));
                    ListTag hist = p.getList("history").orElse(new net.minecraft.nbt.ListTag());
                    for (int j = 0; j < hist.size(); j++) {
                        CompoundTag e = hist.getCompound(j).orElse(new net.minecraft.nbt.CompoundTag());
                        s.history.addLast(new HistoryEntry(
                            e.getString("opp").orElse(""), e.getString("result").orElse(""),
                            e.getInt("mp").orElse(0), e.getLong("ts").orElse(0L)));
                        while (s.history.size() > 10) s.history.removeFirst();
                    }
                    STATS.put(uuid, s);
                } catch (RuntimeException malformedPlayer) {
                    skippedPlayers++;
                }
            }
            SuperwarsMain.LOGGER.info("[Superwars] Duel stats loaded for {} players; skipped {} malformed entries.",
                STATS.size(), skippedPlayers);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.warn("[Superwars] Could not load duel stats: {}", e.getMessage());
        }
    }
}
