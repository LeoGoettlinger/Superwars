package net.samplecraft.superwars.stats;

import net.samplecraft.superwars.database.AbilityUsageTable;
import net.samplecraft.superwars.database.DuelHistoryTable;
import net.samplecraft.superwars.database.PlayerStatsRow;
import net.samplecraft.superwars.database.PlayerStatsTable;

import java.util.List;
import java.util.Map;

/**
 * PlayerStatsFormatter
 *
 * Two stat views:
 *
 * ══════════════════════════════════════════════════════════════════
 *  PLAYER VIEW — /stats [player]
 *  Clean, colourful, motivating. Shows personal progress.
 *  Visible to everyone. No sensitive admin data.
 * ══════════════════════════════════════════════════════════════════
 *
 * ══════════════════════════════════════════════════════════════════
 *  ADMIN VIEW — /stats admin <player>
 *  Full technical breakdown. Shows all fields including:
 *    - MP economy (earned vs spent, transaction rate)
 *    - Ability usage breakdown (most used abilities)
 *    - Duel history (last 5 duels with details)
 *    - System flags (locked, banned, quirk assigns)
 *    - Rank positions across all players
 *    - First seen, playtime, last seen
 * ══════════════════════════════════════════════════════════════════
 */
public class PlayerStatsFormatter {

    // ══════════════════════════════════════════════════════════════════════
    //  PLAYER VIEW
    // ══════════════════════════════════════════════════════════════════════

    public static String formatPlayerView(PlayerStatsRow r, int totalPlayers) {
        int mpRank      = PlayerStatsTable.getRank(r.uuid, "magic_points");
        int eloRank     = PlayerStatsTable.getRank(r.uuid, "duel_elo");
        int killsRank   = PlayerStatsTable.getRank(r.uuid, "kills");
        int questsRank  = PlayerStatsTable.getRank(r.uuid, "quests_done");

        String quirkDisplay = r.quirkId.isEmpty() ? "§8None" : "§e" + formatQuirkName(r.quirkId);

        return String.format(
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "§e§l   ⚡ SUPERWARS STATS — %s\n" +
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "\n" +
            "§8▌ §eQUIRK\n" +
            "  §7Quirk:   %s §8(§fLv%d§8)\n" +
            "  §7Magic Points: §6%s §8(Rank §f#%d§8/§f%d§8)\n" +
            "  §7Mana Max: §b%.0f §8│ Pool Lv: §b%d\n" +
            "  §7Universal Abilities: §d%d §7unlocked\n" +
            "\n" +
            "§8▌ §eQUESTS\n" +
            "  §7Completed: §a%d §8(Rank §f#%d§8/§f%d§8)\n" +
            "  §7Best Streak: §d%d §7days\n" +
            "  §7MP Earned: §6%s   §7MP Spent: §c%s   §7Net: %s\n" +
            "\n" +
            "§8▌ §eCOMBAT\n" +
            "  §7Ability Uses: §f%s\n" +
            "  §7Mob Kills: §a%s §8(Rank §f#%d§8/§f%d§8) §8│ Boss Kills: §c%d\n" +
            "  §7Total Dmg: §f%.0f♥  §8│  Peak Hit: §c%.1f♥\n" +
            "  §7Domains Used: §5%d\n" +
            "\n" +
            "§8▌ §eDUELS\n" +
            "  §7ELO: §f%d §8(%s§8) §8│ Rank §f#%d§8/§f%d\n" +
            "  §7Record: §a%dW §c%dL §e%dD §8(Win Rate: §f%.0f%%§8)\n" +
            "  §7Best Streak: §a%d §7wins\n" +
            "\n" +
            "§8▌ §ePROFILE\n" +
            "  §7Playtime: §f%s\n" +
            "  §7First seen: §f%s\n" +
            "\n" +
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━",

            r.username,

            // Quirk
            quirkDisplay, r.quirkLevel,
            fmt(r.magicPoints), mpRank, totalPlayers,
            r.manaMax, r.manaPoolLevel,
            r.uaUnlocked,

            // Quests
            fmt(r.questsDone), questsRank, totalPlayers,
            r.streakBest,
            fmt(r.mpEarned), fmt(r.mpSpent), r.mpNetStr(),

            // Combat
            fmt(r.abilityUses),
            fmt(r.kills), killsRank, totalPlayers, r.bossKills,
            r.totalDmg / 10.0, r.peakDmg,  // totalDmg stored ×10
            r.domainsUsed,

            // Duels
            r.duelElo, r.eloRank(), eloRank, totalPlayers,
            r.duelWins, r.duelLosses, r.duelDraws, r.winRate(),
            r.duelBest,

            // Profile
            r.playtimeFormatted(),
            r.firstSeenFormatted()
        );
    }

    // ══════════════════════════════════════════════════════════════════════
    //  ADMIN VIEW
    // ══════════════════════════════════════════════════════════════════════

    public static String formatAdminView(
            PlayerStatsRow r, int totalPlayers,
            boolean isLocked, String lockReason,
            boolean isBanned, String banReason,
            net.samplecraft.superwars.admin.ModBanManager.BanEntry banEntry) {

        int mpRank    = PlayerStatsTable.getRank(r.uuid, "magic_points");
        int eloRank   = PlayerStatsTable.getRank(r.uuid, "duel_elo");
        int killsRank = PlayerStatsTable.getRank(r.uuid, "kills");
        int dmgRank   = PlayerStatsTable.getRank(r.uuid, "total_dmg");

        // Top abilities
        List<Map.Entry<String, Integer>> topAbilities = AbilityUsageTable.getTopAbilities(r.uuid, 5);

        // Recent duels
        List<Map<String, Object>> recentDuels = DuelHistoryTable.getRecentDuels(r.uuid, 5);

        StringBuilder sb = new StringBuilder();

        sb.append(String.format(
            "§4§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "§c§l    ⚠ ADMIN STATS — %s\n" +
            "§4§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "\n" +
            "§8▌ §cPLAYER INFO\n" +
            "  §7UUID:       §f%s\n" +
            "  §7Username:   §f%s\n" +
            "  §7First Seen: §f%s\n" +
            "  §7Last Seen:  §f%s\n" +
            "  §7Playtime:   §f%s\n" +
            "  §7Quirk Lock: %s\n" +
            "  §7Mod Ban:    %s\n" +
            "\n" +
            "§8▌ §cQUIRK & PROGRESSION\n" +
            "  §7Quirk:         §e%s §7(Lv §f%d§7)\n" +
            "  §7Quirk Assigns: §f%d §7times reassigned\n" +
            "  §7Magic Points:  §6%d §8(Rank #%d/%d)\n" +
            "  §7MP Earned:     §a%d\n" +
            "  §7MP Spent:      §c%d\n" +
            "  §7MP Net:        %s\n" +
            "  §7Quests Done:   §a%d\n" +
            "  §7Best Streak:   §d%d days\n" +
            "  §7UA Unlocked:   §d%d\n" +
            "  §7Mana Max:      §b%.0f §7(Pool Lv %d)\n" +
            "\n" +
            "§8▌ §cCOMBAT ANALYSIS\n" +
            "  §7Ability Uses:  §f%d (Rank #%d/%d)\n" +
            "  §7Total Kills:   §a%d §8(Rank #%d/%d)\n" +
            "  §7Boss Kills:    §c%d\n" +
            "  §7Total Dmg:     §f%.1f♥ §8(Rank #%d/%d)\n" +
            "  §7Peak Hit:      §c%.1f♥\n" +
            "  §7Domains Used:  §5%d\n",

            r.username,

            // Player info
            r.uuid, r.username,
            r.firstSeenFormatted(),
            r.lastSeenFormatted(),
            r.playtimeFormatted(),
            isLocked ? "§c§lYES §7— " + lockReason : "§aNo",
            isBanned  ? "§c§lYES §7— " + (banEntry != null ? banEntry.reason() : banReason) : "§aNo",

            // Quirk
            r.quirkId.isEmpty() ? "None" : r.quirkId, r.quirkLevel,
            r.quirkAssigns,
            r.magicPoints, mpRank, totalPlayers,
            r.mpEarned, r.mpSpent, r.mpNetStr(),
            r.questsDone, r.streakBest,
            r.uaUnlocked,
            r.manaMax, r.manaPoolLevel,

            // Combat
            r.abilityUses, PlayerStatsTable.getRank(r.uuid, "ability_uses"), totalPlayers,
            r.kills, killsRank, totalPlayers,
            r.bossKills,
            r.totalDmg / 10.0, dmgRank, totalPlayers,
            r.peakDmg,
            r.domainsUsed
        ));

        // Top abilities
        sb.append("\n§8▌ §cTOP ABILITIES\n");
        if (topAbilities.isEmpty()) {
            sb.append("  §8(no ability usage recorded)\n");
        } else {
            for (int i = 0; i < topAbilities.size(); i++) {
                var e = topAbilities.get(i);
                sb.append(String.format("  §7%d. §f%-25s §8×§f%d\n", i+1, e.getKey(), e.getValue()));
            }
        }

        // Duel breakdown
        sb.append(String.format(
            "\n§8▌ §cDUEL BREAKDOWN\n" +
            "  §7ELO:    §f%d §8(%s§8) §8— Rank #%d/%d\n" +
            "  §7Record: §a%dW §c%dL §e%dD §8(%d total, %.0f%% win rate)\n" +
            "  §7Best Streak: §a%d\n",
            r.duelElo, r.eloRank(), eloRank, totalPlayers,
            r.duelWins, r.duelLosses, r.duelDraws, r.totalDuels(), r.winRate(),
            r.duelBest
        ));

        // Recent duels
        sb.append("  §7Recent Duels:\n");
        if (recentDuels.isEmpty()) {
            sb.append("    §8(no duels recorded)\n");
        } else {
            for (Map<String, Object> d : recentDuels) {
                String result = (String) d.get("result");
                String col    = result.equals("WIN") ? "§a" : result.equals("LOSS") ? "§c" : "§e";
                int eloDelta  = (int) d.get("elo_delta");
                String eloStr = (eloDelta >= 0 ? "§a+" : "§c") + eloDelta;
                sb.append(String.format("    %s%s§7 vs §f%s §8│ %s ELO §8│ %.1f♥ peak\n",
                    col, result, d.get("opponent"), eloStr, (double) d.get("peak_dmg")));
            }
        }

        sb.append("\n§4§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        return sb.toString();
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SERVER-WIDE LEADERBOARDS
    // ══════════════════════════════════════════════════════════════════════

    /** Format a leaderboard for any column. */
    public static String formatLeaderboard(String title, String column, String unit,
                                            List<PlayerStatsRow> rows, boolean isDivide10) {
        String[] medals = {"§6#1", "§7#2", "§c#3"};
        StringBuilder sb = new StringBuilder("§6§l━━ ").append(title).append(" ━━\n");
        for (int i = 0; i < rows.size(); i++) {
            PlayerStatsRow r = rows.get(i);
            String rank = i < medals.length ? medals[i] : "§f#" + (i+1);
            long value = switch (column) {
                case "magic_points"  -> r.magicPoints;
                case "duel_elo"      -> r.duelElo;
                case "kills"         -> r.kills;
                case "quests_done"   -> r.questsDone;
                case "total_dmg"     -> (long)(r.totalDmg / 10.0);
                case "playtime_s"    -> r.playtimeSeconds;
                case "ability_uses"  -> r.abilityUses;
                default              -> 0L;
            };
            String valStr = isDivide10 ? String.format("%.1f", r.totalDmg/10.0) : fmt(value);
            sb.append(String.format("%s §f%-16s §8— §e%s%s\n",
                rank, truncate(r.username, 16), valStr, unit.isEmpty() ? "" : " " + unit));
        }
        return sb.toString();
    }

    /** Format server-wide aggregate stats for /stats server. */
    public static String formatServerStats(Map<String, Object> agg, int totalPlayers) {
        return String.format(
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "§e§l    📊 SERVER STATS — SUPERWARS V3\n" +
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "\n" +
            "§7Players Tracked:  §f%s\n" +
            "§7Total Quests:     §a%s\n" +
            "§7Total MP Earned:  §6%s\n" +
            "§7Total Abilities:  §b%s\n" +
            "§7Total Kills:      §c%s\n" +
            "§7Boss Kills:       §c%s\n" +
            "§7Total Duels:      §e%s\n" +
            "§7Domain Expansions:§5%s\n" +
            "§7Server Peak Hit:  §c%.1f♥\n" +
            "§7Peak ELO Ever:    §d%d\n" +
            "§7Average ELO:      §7%d\n" +
            "\n" +
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━",
            fmt(totalPlayers),
            fmt((long) agg.getOrDefault("total_quests", 0L)),
            fmt((long) agg.getOrDefault("total_mp_earned", 0L)),
            fmt((long) agg.getOrDefault("total_abilities", 0L)),
            fmt((long) agg.getOrDefault("total_kills", 0L)),
            fmt((long) agg.getOrDefault("total_boss_kills", 0L)),
            fmt((long) agg.getOrDefault("total_duels", 0L)),
            fmt((long) agg.getOrDefault("total_domains", 0L)),
            (double) agg.getOrDefault("server_peak_dmg", 0.0),
            (int) agg.getOrDefault("server_peak_elo", 1000),
            (int) agg.getOrDefault("avg_elo", 1000)
        );
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private static String fmt(long n) {
        if (n >= 1_000_000_000) return String.format("%.1fB", n / 1_000_000_000.0);
        if (n >= 1_000_000)     return String.format("%.1fM", n / 1_000_000.0);
        if (n >= 1_000)         return String.format("%.1fK", n / 1_000.0);
        return String.valueOf(n);
    }

    private static String truncate(String s, int max) {
        return s.length() > max ? s.substring(0, max-1) + "…" : s;
    }

    private static String formatQuirkName(String id) {
        // Convert snake_case to Title Case with spaces
        String[] words = id.split("_");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            sb.append(Character.toUpperCase(w.charAt(0)));
            if (w.length() > 1) sb.append(w.substring(1));
            sb.append(' ');
        }
        return sb.toString().trim();
    }
}
