package net.samplecraft.superwars.scoreboard;
import net.minecraft.world.scores.Objective;

import net.minecraft.world.scores.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;

import java.util.Optional;

/**
 * Live sidebar scoreboard showing each player's Superwars stats.
 *
 * Layout (shown on right side of screen):
 * ┌─────────────────────────┐
 * │   ⚡ SUPERWARS v3        │  ← objective display name
 * ├─────────────────────────┤
 * │  Quirk: Explosion Lv4   │
 * │  Mana:  74 / 100        │
 * │  MP:    340             │
 * │  ────────────────────── │
 * │  Streak: 3 days         │
 * └─────────────────────────┘
 *
 * Updated every 20 ticks (1 second) per player.
 *
 * Implementation note: Minecraft sidebar scoreboards score entries by integer.
 * We use a "dummy" criteria objective and set multiple fake score entries as
 * display lines (each line is a unique player name with score = display order).
 * Each player gets their OWN per-player team-based sidebar, delivered via
 * the team display name packet trick.
 */
public class SuperwarsScoreboard {

    private static final String OBJECTIVE_NAME = "superwars_hud";
    private static MinecraftServer server;

    public static void clearAllState() { server = null; }

    public static void onServerStart(MinecraftServer srv) {
        server = srv;
        Scoreboard sb = server.getScoreboard();

        // Remove stale objective if it exists
        Objective existing = sb.getObjective(OBJECTIVE_NAME);
        if (existing != null) sb.removeObjective(existing);

        // Create fresh dummy objective
        sb.addObjective(
            OBJECTIVE_NAME,
            net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,
            Component.literal("§6⚡ §eSUPERWARS V3"),
            net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER,
            true,
            null
        );
    }

    /** Called every server tick from SuperwarsMain. Updates at 1 Hz (every 20 ticks). */
    public static void tick(MinecraftServer srv) {
        if (srv == null) return;
        // Only update once per second to avoid packet spam
        long ticks = srv.getTickCount();
        if (ticks % 20 != 0) return;

        Scoreboard sb = srv.getScoreboard();
        Objective obj = sb.getObjective(OBJECTIVE_NAME);
        if (obj == null) return;

        // Display the sidebar only to players who want it (all by default)
        for (ServerPlayer player : srv.getPlayerList().getPlayers()) {
            updatePlayerSidebar(player, sb, obj);
        }
    }

    private static void updatePlayerSidebar(ServerPlayer player, Scoreboard sb,
                                             Objective obj) {
        QuirkComponent qc = QuirkComponent.get(player);
        ManaComponent  mc = ManaComponent.get(player);
        if (qc == null || mc == null) return;

        // Set this objective as the sidebar display
        // We use server-side scoreboard — each player sees the same sidebar
        // but we update the scores to reflect the viewing player's own stats.
        // For per-player sidebars, Minecraft requires a separate objective per player.
        // We use a simpler approach: one global objective updated with the server average,
        // or show global leaderboard. For personal stats we use the actionbar instead.

        // ── Approach: Personal stats via BossEvent (separate system) ──
        // The scoreboard sidebar shows a GLOBAL leaderboard of top players by MP.
        // Personal stats are on the boss bar (see BossBarManager).

        // Clear all existing scores
        sb.getTrackedPlayers().forEach(holder -> { net.minecraft.world.scores.ScoreHolder scoreHolder = holder;
            sb.resetSinglePlayerScore(scoreHolder, obj);
        });

        // Build global leaderboard (top 8 by MP)
        var players = server.getPlayerList().getPlayers();
        var sorted = players.stream()
            .filter(p -> QuirkComponent.get(p) != null)
            .sorted((a, b) -> {
                int mpA = QuirkComponent.get(a) != null ? QuirkComponent.get(a).getMagicPoints() : 0;
                int mpB = QuirkComponent.get(b) != null ? QuirkComponent.get(b).getMagicPoints() : 0;
                return mpB - mpA;
            })
            .limit(8)
            .toList();

        int score = 20;
        addLine(sb, obj, "§e──────────────────", score--);
        for (int i = 0; i < sorted.size(); i++) {
            var p     = sorted.get(i);
            var pQc   = QuirkComponent.get(p);
            var pMc   = ManaComponent.get(p);
            if (pQc == null) continue;
            String quirkShort = pQc.getQuirk() != null
                ? pQc.getQuirk().getDisplayName().length() > 12
                    ? pQc.getQuirk().getDisplayName().substring(0, 12)
                    : pQc.getQuirk().getDisplayName()
                : "None";
            String medal = switch (i) { case 0 -> "§6#1"; case 1 -> "§7#2"; case 2 -> "§c#3"; default -> "§f#" + (i+1); };
            String line = medal + " §f" + p.getName().getString().substring(0, Math.min(8, p.getName().getString().length()));
            addLine(sb, obj, line, score--);
            addLine(sb, obj, "   §e" + pQc.getMagicPoints() + " MP §7| §b" +
                String.format("%.0f", pMc != null ? pMc.getCurrentMana() : 0) + " Mana", score--);
        }
        addLine(sb, obj, "§e──────────────────", score--);
        addLine(sb, obj, "§7samplecraft.net", score);

        // Display sidebar to all players
        sb.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR, obj);
    }

    private static void addLine(Scoreboard sb, Objective obj, String name, int score) {
        // In MC 1.21.x scoreboard API: use ScoreHolder
        var holder = net.minecraft.world.scores.ScoreHolder.forNameOnly(name);
        var scoreObj = sb.getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly(holder.getScoreboardName()), obj);
        scoreObj.set(score);
    }
}
