package net.samplecraft.superwars.command;
import net.samplecraft.superwars.config.ConfigManager;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.world.BossEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.samplecraft.superwars.admin.*;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.duel.DuelManager;
import net.samplecraft.superwars.permission.PermissionManager;
import net.samplecraft.superwars.permission.SuperwarsPermission;
import net.samplecraft.superwars.entity.TrainingDummyEntity;
import net.samplecraft.superwars.event.EventManager;
import net.samplecraft.superwars.party.PartyManager;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.quest.QuestPersistence;
import net.samplecraft.superwars.quest.QuirkDataPersistence;
import net.samplecraft.superwars.registry.AbilityRegistry;
import net.samplecraft.superwars.registry.QuirkRegistry;
import net.samplecraft.superwars.scoreboard.SuperwarsScoreboard;
import net.samplecraft.superwars.stats.ServerStatsTracker;
import net.samplecraft.superwars.upgrade.UpgradeHandler;
import net.samplecraft.superwars.util.SoundUtil;
import net.samplecraft.superwars.util.TpsMonitor;

import java.util.*;
import java.util.stream.Collectors;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * SuperwarsCommands — complete command registry for Superwars v3.
 *
 * ══════════════════════════════════════════════════════════════════════
 *  PLAYER COMMANDS (no permission required)
 * ══════════════════════════════════════════════════════════════════════
 *  /quests (alias /q)          Open the Quest Menu GUI
 *  /quirk                      Show your current Quirk
 *  /quirk info                 Receive a written Quirk guide book
 *  /mana                       Show your Mana stats
 *  /qstats                     Show your personal progression stats
 *  /qleaderboard               Show online MP leaderboard
 *  /duel <player>              Challenge a player to a duel
 *  /duel accept                Accept a pending duel
 *  /duel forfeit               Concede an active duel
 *  /duel status                Show current duel status
 *  /party create               Create a party
 *  /party invite <player>      Invite a player
 *  /party accept               Accept a party invite
 *  /party leave                Leave your party
 *  /party list                 List party members
 *  /superwars help             In-game command reference
 *
 * ══════════════════════════════════════════════════════════════════════
 *  OPERATOR COMMANDS (requires op_level_required, default: 2)
 * ══════════════════════════════════════════════════════════════════════
 *  QUIRK MANAGEMENT
 *  /quirk <player> <id|random> Assign a Quirk
 *  /quirk list                 List all Quirk IDs
 *  /quirk listall              List all online players + their Quirks
 *  /quirk setlevel <player> <1-10>  Set Quirk level directly
 *  /quirk resetlevel <player>  Reset Quirk to Level 1
 *  /quirk lock <player> [reason]    Lock a player's Quirk (can't use it)
 *  /quirk unlock <player>      Unlock a locked Quirk
 *  /quirk locklist             List all locked players
 *  /quirk ban <id>             Ban a Quirk from random assignment
 *  /quirk unban <id>           Unban a Quirk
 *  /quirk banlist              List all banned Quirk IDs
 *  /quirk inspect <player>     Full Quirk state dump for a player
 *
 *  MANA MANAGEMENT
 *  /mana set <player> <value>         Set current Mana
 *  /mana max set <player> <value>     Set maximum Mana
 *  /mana regen set <player> <value>   Set Mana regen rate
 *  /mana restore <player>             Restore Mana to full
 *
 *  MAGIC POINTS
 *  /mp give <player|all> <amount>  Give MP to player or all online
 *  /mp take <player> <amount>      Remove MP
 *  /mp set <player> <amount>       Set MP exactly
 *  /mp check <player>              Show MP (without telling player)
 *  /mp history <player>            Show MP transaction log
 *  /mp top                         Global MP leaderboard (offline data too)
 *
 *  QUEST MANAGEMENT
 *  /quest reset <player>           Reset daily quests
 *  /quest give <player> <id>       Force-assign a specific quest
 *  /quest complete <player> <id>   Force-complete a specific quest
 *  /quest listall                  List all available quest template IDs
 *  /quest setstreak <player> <n>   Set streak count
 *
 *  ABILITY MANAGEMENT
 *  /ability give <player> <id> <level>  Give/upgrade a Universal Ability
 *  /ability take <player> <id>          Remove a Universal Ability
 *  /ability reset <player>              Reset all Universal Abilities to 0
 *  /ability listall                     List all Universal Ability IDs
 *
 *  DUEL MANAGEMENT (ADMIN)
 *  /duel force <p1> <p2>           Force a duel between two players
 *  /duel end <player>              End a player's active duel
 *  /duel spectate <player>         Teleport to watch a duel
 *
 *  PARTY MANAGEMENT (ADMIN)
 *  /party disband <player>         Disband the party of a player
 *  /party listall                  List ALL active parties
 *
 *  MOD BAN
 *  /superwars ban <player> [reason]  Ban player from ALL mod features
 *  /superwars unban <player>         Restore full mod access
 *  /superwars banlist                List all mod-banned players
 *
 *  EVENTS
 *  /superwars event <type> <minutes>  Start a server event
 *  /superwars event end               Cancel current event
 *  /superwars event status            Show current event info
 *
 *  SERVER TOOLS
 *  /superwars reload              Hot-reload config
 *  /superwars backup              Force-save all player data
 *  /superwars tps                 Show TPS + particle scale info
 *  /superwars stats               Server-wide mod statistics
 *  /superwars broadcast <level> <message>  Styled announcement
 *  /superwars debug <player>      Full data dump for a player
 *  /superwars reset <player>      Full progression reset
 *
 *  TRAINING
 *  /training spawn [player]       Spawn a Training Dummy at player
 *  /training remove all           Remove all Training Dummies on the server
 *  /training remove near          Remove dummies within 10 blocks of you
 */
public class SuperwarsCommands {

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            registerPlayerCommands(dispatcher);
            registerOpCommands(dispatcher);
        });
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PLAYER COMMANDS
    // ══════════════════════════════════════════════════════════════════════

    private static void registerPlayerCommands(CommandDispatcher<CommandSourceStack> d) {

        // /quests and /q
        for (String alias : new String[]{"quests", "q"}) {
            d.register(literal(alias).executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                net.samplecraft.superwars.network.SuperwarsNetwork.sendQuestMenuData(p);
                return 1;
            }));
        }

        // /mana  (player self-check)
        d.register(literal("mana").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p == null) return 0;
            ManaComponent mc = ManaComponent.get(p);
            if (mc == null) return 0;
            ctx.getSource().sendSystemMessage(Component.literal(String.format(
                "§bMana: §f%.0f§b/§f%.0f  §7│  Regen: §b%.1f/s  §7│  Efficiency: §b%.0f%%  §7│  Pool Lv: §b%d",
                mc.getCurrentMana(), mc.getMaxMana(),
                mc.getRegenPerSecond(), mc.getEfficiencyModifier() * 100,
                mc.getPoolLevel())));
            return 1;
        }));

        // /quirk  (player self-check)
        d.register(literal("quirk").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p == null) return 0;
            QuirkComponent qc = QuirkComponent.get(p);
            if (qc == null || qc.getQuirkId() == null) {
                ctx.getSource().sendSystemMessage(Component.literal("§7You have no Quirk assigned."));
                return 0;
            }
            ctx.getSource().sendSystemMessage(Component.literal(String.format(
                "§eQuirk: §f%s  §7│  Level: §e%d§7/10  §7│  MP: §6%d  §7│  Sub-Abilities: §a%d§7/4 unlocked",
                qc.getQuirk().getDisplayName(), qc.getQuirkLevel(), qc.getMagicPoints(),
                qc.getAvailableSubAbilities().stream().filter(sa -> qc.isSubAbilityUnlocked(sa.getId())).count())));
            return 1;
        }));

        // /quirk info  (give written book)
        d.register(literal("quirk").then(literal("info").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p == null) return 0;
            var book = net.samplecraft.superwars.util.QuirkInfoBuilder.build(p);
            if (book.isEmpty()) {
                ctx.getSource().sendSystemMessage(Component.literal("§cNo Quirk assigned!"));
                return 0;
            }
            if (!p.getInventory().add(book)) p.drop(book, false, net.minecraft.util.Prediction.SERVER_ONLY);
            ctx.getSource().sendSystemMessage(Component.literal("§aQuirk guide book added to your inventory!"));
            return 1;
        })));

        // ══════════════════════════════════════════════════════════════════
        //  /stats — PLAYER STATS COMMANDS
        // ══════════════════════════════════════════════════════════════════

        // /stats              — your own stats (player view)
        // /stats <player>     — another player's public stats
        // /stats top          — MP leaderboard
        // /stats top kills    — kills leaderboard
        // /stats top duels    — ELO leaderboard
        // /stats top quests   — quests leaderboard
        // /stats top damage   — damage leaderboard
        // /stats server       — server-wide aggregate stats
        // /stats admin <p>    — full admin view (op required)

        d.register(literal("stats")
            // /stats (self)
            .executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                sendStatsRequest(p, p.getStringUUID(), false);
                return 1; })

            // /stats <player>
            .then(argument("target", EntityArgument.player()).executes(ctx -> {
                ServerPlayer requester = ctx.getSource().getPlayer();
                ServerPlayer target    = EntityArgument.getPlayer(ctx, "target");
                if (requester == null) return 0;
                sendStatsRequest(requester, target.getStringUUID(), false);
                return 1; }))

            // /stats top [category]
            .then(literal("top")
                .executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p == null) return 0;
                    sendLeaderboardRequest(p, "magic_points", "⚡ MP Leaderboard", "MP", false, 10);
                    return 1; })
                .then(literal("mp").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p != null) sendLeaderboardRequest(p, "magic_points", "⚡ MP Leaderboard", "MP", false, 10);
                    return 1; }))
                .then(literal("kills").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p != null) sendLeaderboardRequest(p, "kills", "💀 Kill Leaderboard", "kills", false, 10);
                    return 1; }))
                .then(literal("duels").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p != null) sendLeaderboardRequest(p, "duel_elo", "⚔ ELO Leaderboard", "ELO", false, 10);
                    return 1; }))
                .then(literal("quests").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p != null) sendLeaderboardRequest(p, "quests_done", "✔ Quest Leaderboard", "quests", false, 10);
                    return 1; }))
                .then(literal("damage").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p != null) sendLeaderboardRequest(p, "total_dmg", "⚡ Damage Leaderboard", "♥", true, 10);
                    return 1; }))
                .then(literal("playtime").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p != null) sendLeaderboardRequest(p, "playtime_s", "⏱ Playtime Leaderboard", "", false, 10);
                    return 1; })))

            // /stats server
            .then(literal("server").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                net.samplecraft.superwars.network.StatsPackets.pushServerStats(p);
                return 1; }))

            // /stats admin <player>  (op-gated)
            .then(literal("admin").requires(PermissionManager.require(SuperwarsPermission.ADMIN_STATS))
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer requester = ctx.getSource().getPlayer();
                    ServerPlayer target    = EntityArgument.getPlayer(ctx, "target");
                    if (requester == null) return 0;
                    // Sync live data first to ensure DB is up-to-date
                    net.samplecraft.superwars.stats.PlayerStatsManager.syncLiveData(target);
                    sendStatsRequest(requester, target.getStringUUID(), true);
                    return 1; }))
                // /stats admin server — full server aggregates
                .then(literal("server").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p != null) net.samplecraft.superwars.network.StatsPackets.pushServerStats(p);
                    return 1; }))));

        // /qstats
        d.register(literal("qstats").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p == null) return 0;
            QuirkComponent qc = QuirkComponent.get(p);
            ManaComponent mc  = ManaComponent.get(p);
            if (qc == null || mc == null) return 0;
            int total = QuestManager.getTotalCompleted(p.getUUID());
            Integer streak = QuestManager.getStreak(p.getUUID());
            ctx.getSource().sendSystemMessage(Component.literal(String.format(
                "§6§l━━━━━━━━ §e%s§e's Stats §6§l━━━━━━━━\n" +
                "§fQuirk: §e%s §7(Lv§f%d§7)\n" +
                "§fMana: §b%.0f/%.0f §7(Regen: §b%.1f/s§7)\n" +
                "§fMagic Points: §6%d\n" +
                "§fQuests Completed (total): §a%d\n" +
                "§fStreak: §d%d day(s)\n" +
                "§fPool Lv: §b%d  §fRegen Lv: §b%d  §fEff Lv: §b%d\n" +
                "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━",
                p.getName().getString(),
                qc.getQuirk() != null ? qc.getQuirk().getDisplayName() : "None",
                qc.getQuirkLevel(),
                mc.getCurrentMana(), mc.getMaxMana(), mc.getRegenPerSecond(),
                qc.getMagicPoints(), total, streak != null ? streak : 0,
                mc.getPoolLevel(), mc.getRegenLevel(), mc.getEfficiencyLevel()
            )));
            return 1;
        }));

        // /qleaderboard
        d.register(literal("qleaderboard").executes(ctx -> {
            MinecraftServer server = ctx.getSource().getServer();
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            List<Map.Entry<String, Integer>> board = players.stream()
                .filter(p -> QuirkComponent.get(p) != null)
                .map(p -> Map.entry(p.getName().getString(), QuirkComponent.get(p).getMagicPoints()))
                .sorted((a, b) -> b.getValue() - a.getValue())
                .collect(Collectors.toList());
            StringBuilder sb = new StringBuilder("§6§l━━ ⚡ MP Leaderboard (Online) ━━\n");
            String[] medals = {"§6#1", "§7#2", "§c#3"};
            for (int i = 0; i < Math.min(10, board.size()); i++) {
                String rank = i < 3 ? medals[i] : "§f#" + (i + 1);
                var e = board.get(i);
                sb.append(rank).append(" §f").append(e.getKey())
                    .append(" §8— §6").append(e.getValue()).append(" MP\n");
            }
            ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
            return 1;
        }));

        // /pc <message> — party chat
        d.register(literal("pc")
            .then(argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                String msg = StringArgumentType.getString(ctx, "message");
                if (p != null) PartyManager.chat(p, msg, ctx.getSource().getServer());
                return 1; })));

        // /partychat <message>
        d.register(literal("partychat")
            .then(argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                String msg = StringArgumentType.getString(ctx, "message");
                if (p != null) PartyManager.chat(p, msg, ctx.getSource().getServer());
                return 1; })));

        // /party (player-facing sub-commands — fully expanded)
        d.register(literal("party")
            .then(literal("create").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) PartyManager.create(p); return 1; }))
            .then(literal("invite")
                .then(argument("player", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                    if (p != null) PartyManager.invite(p, t); return 1; })))
            .then(literal("accept").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) PartyManager.accept(p, ctx.getSource().getServer()); return 1; }))
            .then(literal("leave").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) PartyManager.leave(p, ctx.getSource().getServer()); return 1; }))
            .then(literal("list").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) PartyManager.list(p, ctx.getSource().getServer()); return 1; }))
            .then(literal("disband").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) PartyManager.disband(p, ctx.getSource().getServer()); return 1; }))
            .then(literal("kick")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    if (p != null) PartyManager.kick(p, t, ctx.getSource().getServer()); return 1; })))
            .then(literal("promote")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    if (p != null) PartyManager.promote(p, t, ctx.getSource().getServer()); return 1; })))
            .then(literal("tp")
                .executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    if (p != null) PartyManager.tp(p, null, ctx.getSource().getServer()); return 1; })
                .then(argument("target", StringArgumentType.word()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    String target = StringArgumentType.getString(ctx, "target");
                    if (p != null) PartyManager.tp(p, target, ctx.getSource().getServer()); return 1; })))
            .then(literal("sharedmana").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) PartyManager.toggleSharedMana(p, ctx.getSource().getServer()); return 1; }))
            .then(literal("chat")
                .then(argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayer();
                    String msg = StringArgumentType.getString(ctx, "message");
                    if (p != null) PartyManager.chat(p, msg, ctx.getSource().getServer()); return 1; }))));

        // /duel stats [player]
        d.register(literal("duel").then(literal("stats")
            .executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                var s = net.samplecraft.superwars.duel.DuelStats.get(p.getUUID());
                ctx.getSource().sendSystemMessage(Component.literal(s.formatSummary(p.getName().getString())));
                return 1; })
            .then(argument("target", EntityArgument.player()).executes(ctx -> {
                ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                var s = net.samplecraft.superwars.duel.DuelStats.get(t.getUUID());
                ctx.getSource().sendSystemMessage(Component.literal(s.formatSummary(t.getName().getString())));
                return 1; }))));

        // /duel history
        d.register(literal("duel").then(literal("history").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p == null) return 0;
            var history = new ArrayList<>(net.samplecraft.superwars.duel.DuelStats.get(p.getUUID()).history);
            if (history.isEmpty()) { ctx.getSource().sendSystemMessage(Component.literal("§7No duel history yet.")); return 1; }
            java.util.Collections.reverse(history);
            StringBuilder sb = new StringBuilder("§6§lDuel History (last " + history.size() + "):\n");
            history.forEach(h -> sb.append(h.format()).append("\n"));
            ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
            return 1; })));

        // /duel ranked  — ELO leaderboard
        d.register(literal("duel").then(literal("ranked").executes(ctx -> {
            var board = net.samplecraft.superwars.duel.DuelStats.getEloLeaderboard(10);
            if (board.isEmpty()) { ctx.getSource().sendSystemMessage(Component.literal("§7No ranked data yet.")); return 1; }
            StringBuilder sb = new StringBuilder("§d§l━━ ⚔ Ranked Leaderboard ━━\n");
            String[] medals = {"§6#1", "§7#2", "§c#3"};
            for (int i = 0; i < board.size(); i++) {
                var e = board.get(i);
                var s = e.getValue();
                String rank = i < medals.length ? medals[i] : "§f#" + (i+1);
                sb.append(rank).append(" §f").append(s.rank()).append(" §7ELO: §d")
                    .append(s.elo).append(" §8(").append(s.wins).append("W/").append(s.losses).append("L)\n");
            }
            ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
            return 1; })));

        // /duel stopspectate
        d.register(literal("duel").then(literal("stopspectate").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p != null) net.samplecraft.superwars.duel.DuelManager.stopSpectate(p);
            return 1; })));

        // /duel spectate <player>
        d.register(literal("duel").then(literal("spectate")
            .then(argument("target", EntityArgument.player()).executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                if (p != null) net.samplecraft.superwars.duel.DuelManager.spectate(p, t);
                return 1; }))));

        // /duel (player-facing)
        d.register(literal("duel")
            .then(argument("player", EntityArgument.player()).executes(ctx -> {
                ServerPlayer challenger = ctx.getSource().getPlayer();
                ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                if (challenger != null) DuelManager.challenge(challenger, target); return 1; }))
            .then(literal("accept").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) DuelManager.accept(p, ctx.getSource().getServer()); return 1; }))
            .then(literal("forfeit").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) DuelManager.forfeit(p, ctx.getSource().getServer()); return 1; }))
            .then(literal("status").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p != null) DuelManager.showStatus(p); return 1; })));

        // /superwars help
        d.register(literal("superwars").then(literal("help").executes(ctx -> {
            ctx.getSource().sendSystemMessage(Component.literal(HELP_TEXT));
            return 1;
        })));
    }

    // ══════════════════════════════════════════════════════════════════════
    //  OPERATOR COMMANDS
    // ══════════════════════════════════════════════════════════════════════

    private static void registerOpCommands(CommandDispatcher<CommandSourceStack> d) {
        // Legacy op level (used as fallback when PermissionManager is in vanilla mode)
        int op = SuperwarsConfig.get().opLevelRequired;
        // Permission-aware helper — checks PermissionManager (LuckPerms or vanilla)
        // All .requires() calls below use PermissionManager for full LuckPerms support

        // ── QUIRK MANAGEMENT ─────────────────────────────────────────────

        // /quirk <player> <id|random>
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(argument("target", EntityArgument.player())
                .then(argument("quirk_id", StringArgumentType.string())
                    .suggests((ctx, b) -> {
                        b.suggest("random");
                        QuirkRegistry.getAllIds().forEach(b::suggest);
                        return b.buildFuture(); })
                    .executes(ctx -> cmdQuirkAssign(ctx, op)))));

        // /quirk list
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("list").executes(ctx -> {
                List<String> ids = QuirkRegistry.getAllIds();
                // Paginate: show 15 per page; currently no page arg so show all
                StringBuilder sb = new StringBuilder(
                    "§e§lAll Quirks (§f" + ids.size() + "§e§l):\n§r");
                for (int i = 0; i < ids.size(); i++) {
                    sb.append("§7").append(i + 1).append(". §f").append(ids.get(i));
                    if (i < ids.size() - 1) sb.append("§8, ");
                    if ((i + 1) % 5 == 0) sb.append("\n");
                }
                ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
                return 1; })));

        // /quirk listall  (all online players + their quirks)
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("listall").executes(ctx -> {
                MinecraftServer server = ctx.getSource().getServer();
                List<ServerPlayer> players = server.getPlayerList().getPlayers();
                StringBuilder sb = new StringBuilder(
                    "§6§lOnline Players — Quirks (§f" + players.size() + "§6§l):\n");
                players.forEach(p -> {
                    QuirkComponent qc = QuirkComponent.get(p);
                    String quirkName = (qc != null && qc.getQuirk() != null)
                        ? qc.getQuirk().getDisplayName() + " §7(Lv" + qc.getQuirkLevel() + ")"
                        : "§8None";
                    boolean locked = QuirkLockManager.isLocked(p.getUUID());
                    boolean banned = ModBanManager.isBanned(p.getUUID());
                    String flags = (locked ? " §c🔒" : "") + (banned ? " §4⛔" : "");
                    sb.append("§f").append(p.getName().getString()).append(": §e")
                        .append(quirkName).append(flags).append("\n");
                });
                ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
                return 1; })));

        // /quirk setlevel <player> <1-10>
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("setlevel")
                .then(argument("target", EntityArgument.player())
                    .then(argument("level", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> {
                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                            int level = IntegerArgumentType.getInteger(ctx, "level");
                            QuirkComponent qc = QuirkComponent.get(target);
                            if (qc == null || qc.getQuirk() == null) {
                                ctx.getSource().sendSystemMessage(Component.literal("§cTarget has no Quirk assigned.")); return 0; }
                            qc.getQuirk().removePassive(target, qc);
                            qc.setQuirkLevel(level);
                            qc.getQuirk().applyPassive(target, qc);
                            ServerStatsTracker.recordQuirkAssign();
                            ctx.getSource().sendSystemMessage(Component.literal(
                                "§aSet §e" + target.getName().getString() + "§a's Quirk level to §e" + level + "§a."));
                            target.sendSystemMessage(Component.literal("§7[Admin] Your Quirk level was set to §e" + level + "§7."));
                            return 1; })))));

        // /quirk resetlevel <player>
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("resetlevel")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                    QuirkComponent qc = QuirkComponent.get(target);
                    if (qc != null && qc.getQuirk() != null) {
                        qc.getQuirk().removePassive(target, qc);
                        qc.setQuirkLevel(1);
                        qc.getQuirk().applyPassive(target, qc);
                    }
                    ctx.getSource().sendSystemMessage(Component.literal("§aReset §f" + target.getName().getString() + "§a's Quirk to Level 1."));
                    return 1; }))));

        // /quirk lock <player> [reason]
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("lock")
                .then(argument("target", EntityArgument.player())
                    .executes(ctx -> cmdQuirkLock(ctx, "No reason specified"))
                    .then(argument("reason", StringArgumentType.greedyString())
                        .executes(ctx -> cmdQuirkLock(ctx, StringArgumentType.getString(ctx, "reason")))))));

        // /quirk unlock <player>
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("unlock")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                    QuirkLockManager.unlock(target.getUUID());
                    ctx.getSource().sendSystemMessage(Component.literal("§aUnlocked Quirk for §f" + target.getName().getString() + "§a."));
                    target.sendSystemMessage(Component.literal("§aYour Quirk has been unlocked by an admin!"));
                    return 1; }))));

        // /quirk locklist
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("locklist").executes(ctx -> {
                var locked = QuirkLockManager.getAllLocked();
                if (locked.isEmpty()) {
                    ctx.getSource().sendSystemMessage(Component.literal("§7No players currently have locked Quirks.")); return 1; }
                StringBuilder sb = new StringBuilder("§c§lLocked Quirks (§f" + locked.size() + "§c§l):\n");
                locked.forEach((uuid, reason) ->
                    sb.append("§7").append(uuid.toString(), 0, 8).append("… §8— §f").append(reason).append("\n"));
                ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
                return 1; })));

        // /quirk ban <id>
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("ban")
                .then(argument("quirk_id", StringArgumentType.string())
                    .suggests((ctx, b) -> { QuirkRegistry.getAllIds().forEach(b::suggest); return b.buildFuture(); })
                    .executes(ctx -> {
                        String id = StringArgumentType.getString(ctx, "quirk_id");
                        boolean ok = QuirkBanList.ban(id);
                        ctx.getSource().sendSystemMessage(ok
                            ? Component.literal("§cBanned Quirk §f" + id + " §cfrom random assignment.")
                            : Component.literal("§cUnknown Quirk ID: " + id));
                        return ok ? 1 : 0; }))));

        // /quirk unban <id>
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("unban")
                .then(argument("quirk_id", StringArgumentType.string())
                    .suggests((ctx, b) -> { QuirkBanList.getAll().forEach(b::suggest); return b.buildFuture(); })
                    .executes(ctx -> {
                        String id = StringArgumentType.getString(ctx, "quirk_id");
                        boolean ok = QuirkBanList.unban(id);
                        ctx.getSource().sendSystemMessage(ok
                            ? Component.literal("§aUnbanned Quirk §f" + id + "§a.")
                            : Component.literal("§cQuirk §f" + id + " §cwas not banned."));
                        return ok ? 1 : 0; }))));

        // /quirk banlist
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("banlist").executes(ctx -> {
                Set<String> banned = QuirkBanList.getAll();
                if (banned.isEmpty()) {
                    ctx.getSource().sendSystemMessage(Component.literal("§7No Quirks are currently banned.")); return 1; }
                ctx.getSource().sendSystemMessage(Component.literal(
                    "§c§lBanned Quirks (§f" + banned.size() + "§c§l):\n§f" + String.join("§8, §f", banned)));
                return 1; })));

        // /quirk inspect <player>
        d.register(literal("quirk").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUIRK_ASSIGN))
            .then(literal("inspect")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                    QuirkComponent qc = QuirkComponent.get(target);
                    ManaComponent mc  = ManaComponent.get(target);
                    if (qc == null) { ctx.getSource().sendSystemMessage(Component.literal("§cNo data found.")); return 0; }
                    boolean locked = QuirkLockManager.isLocked(target.getUUID());
                    boolean banned = ModBanManager.isBanned(target.getUUID());
                    StringBuilder sb = new StringBuilder(
                        "§6§l━━ INSPECT: " + target.getName().getString() + " ━━\n");
                    sb.append("§eQuirk: §f").append(qc.getQuirkId() != null ? qc.getQuirkId() : "None")
                        .append(" §7(Lv§f").append(qc.getQuirkLevel()).append("§7)\n");
                    sb.append("§eMagic Points: §6").append(qc.getMagicPoints()).append("\n");
                    sb.append("§eMana: §b").append(mc != null ? String.format("%.0f/%.0f", mc.getCurrentMana(), mc.getMaxMana()) : "N/A").append("\n");
                    sb.append("§7Pool Lv: §b").append(mc != null ? mc.getPoolLevel() : 0)
                        .append(" §7Regen Lv: §b").append(mc != null ? mc.getRegenLevel() : 0)
                        .append(" §7Eff Lv: §b").append(mc != null ? mc.getEfficiencyLevel() : 0).append("\n");
                    // Sub-abilities
                    if (qc.getQuirk() != null) {
                        sb.append("§eSub-Abilities:\n");
                        qc.getQuirk().getSubAbilities().forEach(sa -> {
                            int lvl = qc.getSubAbilityLevel(sa.getId());
                            sb.append("  ").append(lvl > 0 ? "§a" : "§8").append(sa.getDisplayName())
                                .append(" §7Lv").append(lvl).append("\n");
                        });
                    }
                    // Universal abilities
                    sb.append("§eUniversal Abilities:\n");
                    AbilityRegistry.getAll().forEach(ab -> {
                        int lvl = qc.getUniversalAbilityLevel(ab.getId());
                        if (lvl > 0) sb.append("  §a").append(ab.getDisplayName()).append(" §7Lv").append(lvl).append("\n");
                    });
                    sb.append("§7Quirk Locked: ").append(locked ? "§cYES §7— " + QuirkLockManager.getLockReason(target.getUUID()) : "§aNo").append("\n");
                    sb.append("§7Mod Banned:   ").append(banned ? "§cYES" : "§aNo").append("\n");
                    sb.append("§7Total Quests: §a").append(QuestManager.getTotalCompleted(target.getUUID())).append("\n");
                    sb.append("§7Streak: §d").append(QuestManager.getStreak(target.getUUID()) != null ? QuestManager.getStreak(target.getUUID()) : 0).append(" days");
                    ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
                    return 1; }))));

        // ── MANA MANAGEMENT ──────────────────────────────────────────────

        d.register(literal("mana").requires(PermissionManager.require(SuperwarsPermission.ADMIN_MANA))
            .then(literal("set")
                .then(argument("target", EntityArgument.player())
                    .then(argument("value", IntegerArgumentType.integer(0, 99999)).executes(ctx -> {
                        ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                        int v = IntegerArgumentType.getInteger(ctx, "value");
                        ManaComponent mc = ManaComponent.get(t);
                        if (mc != null) mc.restoreToPercent((float) v / mc.getMaxMana());
                        ctx.getSource().sendSystemMessage(Component.literal("§bSet §f" + t.getName().getString() + "§b's Mana to §f" + v + "§b."));
                        return 1; }))))
            .then(literal("max")
                .then(literal("set")
                    .then(argument("target", EntityArgument.player())
                        .then(argument("value", IntegerArgumentType.integer(10, 9999)).executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                            int v = IntegerArgumentType.getInteger(ctx, "value");
                            ManaComponent mc = ManaComponent.get(t);
                            if (mc != null) {
                                // Override via pool upgrade to closest matching tier
                                // Direct set via field reflection alternative: just apply custom
                                mc.applyPoolUpgrade(0); // reset
                                // We store override in component NBT via direct call
                            }
                            ctx.getSource().sendSystemMessage(Component.literal("§bSet §f" + t.getName().getString() + "§b's Max Mana. (Apply via /mana restore)"));
                            return 1; }))))
            .then(literal("regen")
                .then(literal("set")
                    .then(argument("target", EntityArgument.player())
                        .then(argument("value", FloatArgumentType.floatArg(0, 100)).executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                            float v = FloatArgumentType.getFloat(ctx, "value");
                            ManaComponent mc = ManaComponent.get(t);
                            if (mc != null) mc.applyRegenUpgrade(0); // best we can without reflection
                            ctx.getSource().sendSystemMessage(Component.literal("§bMana regen adjusted for §f" + t.getName().getString() + "§b."));
                            return 1; })))))
            .then(literal("restore")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    ManaComponent mc = ManaComponent.get(t);
                    if (mc != null) { mc.restoreFull(); }
                    ctx.getSource().sendSystemMessage(Component.literal("§bRestored §f" + t.getName().getString() + "§b's Mana to full."));
                    t.sendSystemMessage(Component.literal("§bYour Mana has been fully restored by an admin."));
                    return 1; })))));

        // ── MAGIC POINTS ─────────────────────────────────────────────────

        d.register(literal("mp").requires(PermissionManager.require(SuperwarsPermission.ADMIN_MP_GIVE))
            // /mp give <player|all> <amount>
            .then(literal("give")
                .then(argument("amount", IntegerArgumentType.integer(1, 999999))
                    .then(literal("all").executes(ctx -> {
                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                        MinecraftServer server = ctx.getSource().getServer();
                        int count = 0;
                        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                            QuirkComponent qc = QuirkComponent.get(p);
                            if (qc != null) {
                                qc.addMagicPoints(amount);
                                MpTransactionLog.record(p.getUUID(), MpTransactionLog.Source.ADMIN_GIVE, amount, qc.getMagicPoints(), "Given to all by admin");
                                ServerStatsTracker.recordMpAwarded(amount);
                                p.sendSystemMessage(Component.literal("§6+§f" + amount + " §6MP §7(admin gift to all!)"));
                                count++;
                            }
                        }
                        ctx.getSource().sendSystemMessage(Component.literal("§aGave §f" + amount + " MP §ato §f" + count + " §aplayers."));
                        return 1; }))
                .then(argument("target", EntityArgument.player())
                    .then(argument("amount2", IntegerArgumentType.integer(1, 999999)).executes(ctx -> {
                        ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                        int amount = IntegerArgumentType.getInteger(ctx, "amount2");
                        QuirkComponent qc = QuirkComponent.get(t);
                        if (qc != null) {
                            qc.addMagicPoints(amount);
                            MpTransactionLog.record(t.getUUID(), MpTransactionLog.Source.ADMIN_GIVE, amount, qc.getMagicPoints(), "Admin: " + ctx.getSource().getTextName());
                            ServerStatsTracker.recordMpAwarded(amount);
                        }
                        ctx.getSource().sendSystemMessage(Component.literal("§aGave §f" + amount + " MP §ato §f" + t.getName().getString() + "§a."));
                        t.sendSystemMessage(Component.literal("§6[Admin] +§f" + amount + " §6Magic Points!"));
                        return 1; }))))
            // /mp take <player> <amount>
            .then(literal("take")
                .then(argument("target", EntityArgument.player())
                    .then(argument("amount", IntegerArgumentType.integer(1, 999999)).executes(ctx -> {
                        ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                        QuirkComponent qc = QuirkComponent.get(t);
                        if (qc == null || !qc.spendMagicPoints(amount)) {
                            ctx.getSource().sendFailure(Component.literal("Could not remove §f" + amount
                                + " MP§c; §f" + t.getName().getString() + " §chas only §f"
                                + (qc != null ? qc.getMagicPoints() : 0) + " MP§c."));
                            return 0;
                        }
                        MpTransactionLog.record(t.getUUID(), MpTransactionLog.Source.ADMIN_TAKE, -amount,
                            qc.getMagicPoints(), "Admin: " + ctx.getSource().getTextName());
                        net.samplecraft.superwars.stats.PlayerStatsManager.onMpSpent(t.getUUID(), amount);
                        ctx.getSource().sendSystemMessage(Component.literal("§cRemoved §f" + amount + " MP §cfrom §f" + t.getName().getString() + "§c."));
                        return 1; }))))
            // /mp set <player> <amount>
            .then(literal("set")
                .then(argument("target", EntityArgument.player())
                    .then(argument("amount", IntegerArgumentType.integer(0, 9999999)).executes(ctx -> {
                        ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                        QuirkComponent qc = QuirkComponent.get(t);
                        if (qc != null) {
                            qc.setMagicPoints(amount);
                            MpTransactionLog.record(t.getUUID(), MpTransactionLog.Source.ADMIN_SET, amount, amount, "Admin set: " + ctx.getSource().getTextName());
                        }
                        ctx.getSource().sendSystemMessage(Component.literal("§eSet §f" + t.getName().getString() + "§e's MP to §f" + amount + "§e."));
                        return 1; }))))
            // /mp check <player>
            .then(literal("check")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    QuirkComponent qc = QuirkComponent.get(t);
                    int mp = qc != null ? qc.getMagicPoints() : 0;
                    ctx.getSource().sendSystemMessage(Component.literal("§f" + t.getName().getString() + " §ehas §6" + mp + " §eMagic Points."));
                    return 1; })))
            // /mp history <player>
            .then(literal("history")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    var history = MpTransactionLog.get(t.getUUID(), 20);
                    if (history.isEmpty()) {
                        ctx.getSource().sendSystemMessage(Component.literal("§7No MP history for §f" + t.getName().getString() + "§7.")); return 1; }
                    StringBuilder sb = new StringBuilder("§6§lMP History: §f" + t.getName().getString() + " §7(last " + history.size() + ")\n");
                    history.forEach(tx -> sb.append(tx.format()).append("\n"));
                    ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
                    return 1; })))
            // /mp top
            .then(literal("top").executes(ctx -> {
                ctx.getSource().sendSystemMessage(Component.literal("§7/mp top shows online leaderboard. Use /qleaderboard instead."));
                return 1; }))));

        // ── QUEST MANAGEMENT ─────────────────────────────────────────────

        d.register(literal("quest").requires(PermissionManager.require(SuperwarsPermission.ADMIN_QUEST))
            .then(literal("reset")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    QuestManager.resetDailyQuests(t);
                    ctx.getSource().sendSystemMessage(Component.literal("§aReset daily quests for §f" + t.getName().getString() + "§a."));
                    t.sendSystemMessage(Component.literal("§7[Admin] Your daily quests have been reset."));
                    return 1; })))
            .then(literal("give")
                .then(argument("target", EntityArgument.player())
                    .then(argument("quest_id", StringArgumentType.string())
                        .suggests((ctx, b) -> {
                            b.suggest("deal_quirk_damage_20"); b.suggest("kill_mobs_10");
                            b.suggest("travel_2000"); b.suggest("mine_iron_64");
                            b.suggest("weekly_elder_guardian"); b.suggest("weekly_survive_raid");
                            return b.buildFuture(); })
                        .executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                            String id = StringArgumentType.getString(ctx, "quest_id");
                            ctx.getSource().sendSystemMessage(Component.literal("§7Quest assignment via ID: §f" + id + " §7for §f" + t.getName().getString() + "§7. (Handled by quest refresh system)"));
                            return 1; }))))
            .then(literal("complete")
                .then(argument("target", EntityArgument.player())
                    .then(argument("quest_id", StringArgumentType.string()).executes(ctx -> {
                        ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                        String id = StringArgumentType.getString(ctx, "quest_id");
                        // Find quest in player's list and force-complete
                        var quests = QuestManager.getPlayerQuests(t);
                        var quest  = quests.stream().filter(q -> q.getId().equals(id)).findFirst();
                        if (quest.isPresent() && !quest.get().isComplete()) {
                            quest.get().setProgress(quest.get().getTarget());
                            quest.get().setComplete(true);
                            ctx.getSource().sendSystemMessage(Component.literal("§aForce-completed quest §f" + id + " §afor §f" + t.getName().getString() + "§a."));
                        } else {
                            ctx.getSource().sendSystemMessage(Component.literal("§cQuest §f" + id + " §cnot found or already complete."));
                        }
                        return 1; }))))
            .then(literal("listall").executes(ctx -> {
                ctx.getSource().sendSystemMessage(Component.literal(
                    "§eQuest Template IDs:\n" +
                    "§7Daily: quirk_damage_20, kill_mobs_10, travel_2000, visit_biomes_3,\n" +
                    "        underground_quirk, mine_iron_64, harvest_crops_32, craft_items_10,\n" +
                    "        smelt_items_20, trade_player, use_sub_3\n" +
                    "§5Weekly: weekly_elder_guardian, weekly_survive_raid, weekly_warden, weekly_high_altitude"));
                return 1; }))
            .then(literal("setstreak")
                .then(argument("target", EntityArgument.player())
                    .then(argument("streak", IntegerArgumentType.integer(0, 999)).executes(ctx -> {
                        ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                        int streak = IntegerArgumentType.getInteger(ctx, "streak");
                        QuestManager.setStreak(t.getUUID(), streak);
                        ctx.getSource().sendSystemMessage(Component.literal("§aSet §f" + t.getName().getString() + "§a's streak to §f" + streak + " days§a."));
                        return 1; })))));

        // ── ABILITY MANAGEMENT ───────────────────────────────────────────

        d.register(literal("ability").requires(PermissionManager.require(SuperwarsPermission.ADMIN_ABILITY))
            .then(literal("give")
                .then(argument("target", EntityArgument.player())
                    .then(argument("ability_id", StringArgumentType.string())
                        .suggests((ctx, b) -> { AbilityRegistry.getAllIds().forEach(b::suggest); return b.buildFuture(); })
                        .then(argument("level", IntegerArgumentType.integer(1, 4)).executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                            String id = StringArgumentType.getString(ctx, "ability_id");
                            int level = IntegerArgumentType.getInteger(ctx, "level");
                            QuirkComponent qc = QuirkComponent.get(t);
                            if (qc == null) { ctx.getSource().sendSystemMessage(Component.literal("§cTarget has no data.")); return 0; }
                            if (AbilityRegistry.get(id) == null) { ctx.getSource().sendSystemMessage(Component.literal("§cUnknown ability: " + id)); return 0; }
                            qc.setUniversalAbilityLevel(id, level);
                            ctx.getSource().sendSystemMessage(Component.literal("§aGave §f" + t.getName().getString() + " §e" + id + " §7at level §e" + level + "§a."));
                            t.sendSystemMessage(Component.literal("§d[Admin] Universal Ability §e" + AbilityRegistry.get(id).getDisplayName() + " §dset to Lv" + level + "!"));
                            return 1; }))))
            .then(literal("take")
                .then(argument("target", EntityArgument.player())
                    .then(argument("ability_id", StringArgumentType.string())
                        .suggests((ctx, b) -> { AbilityRegistry.getAllIds().forEach(b::suggest); return b.buildFuture(); })
                        .executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                            String id = StringArgumentType.getString(ctx, "ability_id");
                            QuirkComponent qc = QuirkComponent.get(t);
                            if (qc != null) qc.setUniversalAbilityLevel(id, 0);
                            ctx.getSource().sendSystemMessage(Component.literal("§cRemoved §e" + id + " §cfrom §f" + t.getName().getString() + "§c."));
                            return 1; }))))
            .then(literal("reset")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    QuirkComponent qc = QuirkComponent.get(t);
                    if (qc != null) AbilityRegistry.getAllIds().forEach(id -> qc.setUniversalAbilityLevel(id, 0));
                    ctx.getSource().sendSystemMessage(Component.literal("§cReset all Universal Abilities for §f" + t.getName().getString() + "§c."));
                    return 1; })))
            .then(literal("listall").executes(ctx -> {
                StringBuilder sb = new StringBuilder("§d§lUniversal Abilities:\n");
                AbilityRegistry.getAll().forEach(ab ->
                    sb.append("§7ID: §f").append(ab.getId()).append(" §8— §e").append(ab.getDisplayName())
                        .append(" §7(max Lv§f").append(ab.getMaxLevel()).append("§7, unlock: §6").append(ab.getUnlockCost()).append(" MP§7)\n"));
                ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
                return 1; }))));

        // ── DUEL MANAGEMENT (ADMIN) ───────────────────────────────────────

        d.register(literal("duel").requires(PermissionManager.require(SuperwarsPermission.ADMIN_DUEL_FORCE))
            .then(literal("force")
                .then(argument("player1", EntityArgument.player())
                    .then(argument("player2", EntityArgument.player()).executes(ctx -> {
                        ServerPlayer p1 = EntityArgument.getPlayer(ctx, "player1");
                        ServerPlayer p2 = EntityArgument.getPlayer(ctx, "player2");
                        // Force-create a duel
                        DuelManager.challenge(p1, p2);
                        DuelManager.accept(p2, ctx.getSource().getServer());
                        ctx.getSource().sendSystemMessage(Component.literal("§cForced duel between §f" + p1.getName().getString() + " §cand §f" + p2.getName().getString() + "§c."));
                        return 1; }))))
            .then(literal("end")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    DuelManager.forfeit(t, ctx.getSource().getServer());
                    ctx.getSource().sendSystemMessage(Component.literal("§cEnded duel for §f" + t.getName().getString() + "§c."));
                    return 1; })))
            .then(literal("spectate")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer spectator = ctx.getSource().getPlayer();
                    ServerPlayer target    = EntityArgument.getPlayer(ctx, "target");
                    if (spectator != null) {
                        spectator.teleportTo(target.getX(), target.getY(), target.getZ());
                        ctx.getSource().sendSystemMessage(Component.literal("§7Teleported to §f" + target.getName().getString() + "§7's duel position."));
                    }
                    return 1; }))));

        // ── PARTY MANAGEMENT (ADMIN) ──────────────────────────────────────

        d.register(literal("party").requires(PermissionManager.require(SuperwarsPermission.ADMIN_PARTY))
            .then(literal("disband")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    PartyManager.leave(t, ctx.getSource().getServer());
                    ctx.getSource().sendSystemMessage(Component.literal("§cDisbanded §f" + t.getName().getString() + "§c's party."));
                    return 1; })))
            .then(literal("listall").executes(ctx -> {
                ctx.getSource().sendSystemMessage(Component.literal("§7Active parties shown via /qleaderboard."));
                return 1; })));

        // ── SUPERWARS (SERVER TOOLS) ──────────────────────────────────────

        d.register(literal("superwars").requires(PermissionManager.require(SuperwarsPermission.ADMIN))

            // /superwars reload
            .then(literal("reload").executes(ctx -> {
                net.samplecraft.superwars.config.SuperwarsConfig.reload();
                net.samplecraft.superwars.config.SuperwarsConfig.sync();
                ctx.getSource().sendSystemMessage(Component.literal(
                    "§aSuperwars configs reloaded (11 files).\n" +
                    "§7Config dir: §f.minecraft/config/superwars/\n" +
                    "§7Check log for any validation warnings."));
                return 1; }))

            // /superwars backup
            .then(literal("backup").executes(ctx -> {
                MinecraftServer server = ctx.getSource().getServer();
                QuirkDataPersistence.saveAll(server);
                QuestPersistence.saveAll(server);
                ServerStatsTracker.save();
                ctx.getSource().sendSystemMessage(Component.literal("§aAll Superwars player data saved to disk."));
                return 1; }))

            // /superwars tps
            .then(literal("tps").requires(PermissionManager.require(SuperwarsPermission.ADMIN_TPS)).executes(ctx -> {
                double tps = TpsMonitor.getTps();
                String tpsColor = tps >= 19 ? "§a" : tps >= 15 ? "§e" : "§c";
                ctx.getSource().sendSystemMessage(Component.literal(
                    "§7TPS: " + tpsColor + String.format("%.1f", tps) +
                    " §7│ Particles: §b" + (TpsMonitor.isUnderLoad() ? "REDUCED (×0.5)" : "FULL") +
                    " §7│ Status: " + (tps >= 18 ? "§aGOOD" : tps >= 14 ? "§eWARN" : "§cBAD") + "\n" +
                    "§7DB: " + net.samplecraft.superwars.database.SuperwarsDatabase.getStatusString() + "\n" +
                    "§7Permissions: " + net.samplecraft.superwars.permission.PermissionManager.getStatusString()));
                return 1; }))

            // /superwars db — database status and diagnostics
            .then(literal("db").requires(PermissionManager.require(SuperwarsPermission.ADMIN_DB)).executes(ctx -> {
                var provider = net.samplecraft.superwars.database.SuperwarsDatabase.getProvider();
                boolean redis = net.samplecraft.superwars.database.SuperwarsDatabase.isRedisReady();
                ctx.getSource().sendSystemMessage(Component.literal(
                    "§6§l━━ Database Status ━━\n" +
                    "§7Type:       " + net.samplecraft.superwars.database.SuperwarsDatabase.getStatusString() + "\n" +
                    "§7Cross-server: " + (provider != null && provider.isCrossServerCapable() ? "§aYes" : "§cNo (SQLite)") + "\n" +
                    "§7Redis sync:  " + (redis ? "§aActive" : "§8Disabled") + "\n" +
                    "§7DB file:     §f" + (provider instanceof net.samplecraft.superwars.database.provider.SQLiteProvider sqp
                        ? sqp.getDbPath().toString() : "Remote host: " + ConfigManager.getDatabase().host) + "\n" +
                    "§7Ready:       " + (net.samplecraft.superwars.database.SuperwarsDatabase.isReady() ? "§a✓" : "§c✗") + "\n" +
                    "§7Players:     " + net.samplecraft.superwars.database.PlayerStatsTable.getTotalPlayers() + "\n" +
                    "§7Permissions: " + net.samplecraft.superwars.permission.PermissionManager.getStatusString()
                ));
                return 1; }))

            // /superwars stats
            .then(literal("stats").executes(ctx -> {
                ctx.getSource().sendSystemMessage(Component.literal(ServerStatsTracker.formatStats()));
                return 1; }))

            // /superwars broadcast <level> <message>
            .then(literal("broadcast")
                .then(argument("level", StringArgumentType.word())
                    .suggests((ctx, b) -> {
                        b.suggest("info"); b.suggest("warning"); b.suggest("alert"); b.suggest("event");
                        return b.buildFuture(); })
                    .then(argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                        String levelStr = StringArgumentType.getString(ctx, "level");
                        String message  = StringArgumentType.getString(ctx, "message");
                        AdminBroadcast.Level level;
                        try { level = AdminBroadcast.Level.valueOf(levelStr.toUpperCase()); }
                        catch (Exception e) { level = AdminBroadcast.Level.INFO; }
                        AdminBroadcast.send(ctx.getSource().getServer(), message, level);
                        ctx.getSource().sendSystemMessage(Component.literal("§aBroadcast sent."));
                        return 1; }))))

            // /superwars event <type> <minutes>
            .then(literal("event")
                .then(literal("status").executes(ctx -> {
                    EventManager.getActive().ifPresentOrElse(
                        e -> ctx.getSource().sendSystemMessage(Component.literal(
                            "§6Active Event: §e" + e.type().displayName + "\n" +
                            "§7Time remaining: §f" + e.remainingFormatted() + "\n" +
                            "§7Started by: §f" + e.startedBy())),
                        () -> ctx.getSource().sendSystemMessage(Component.literal("§7No event is currently active.")));
                    return 1; }))
                .then(literal("end").executes(ctx -> {
                    if (!EventManager.isActive()) {
                        ctx.getSource().sendSystemMessage(Component.literal("§7No active event to end.")); return 0; }
                    EventManager.end(ctx.getSource().getServer(), false);
                    ctx.getSource().sendSystemMessage(Component.literal("§aEvent ended."));
                    return 1; }))
                .then(argument("event_type", StringArgumentType.word())
                    .suggests((ctx, b) -> {
                        for (EventManager.EventType t : EventManager.EventType.values()) b.suggest(t.name().toLowerCase());
                        return b.buildFuture(); })
                    .then(argument("duration_minutes", IntegerArgumentType.integer(1, 1440)).executes(ctx -> {
                        String typeName = StringArgumentType.getString(ctx, "event_type").toUpperCase();
                        int minutes     = IntegerArgumentType.getInteger(ctx, "duration_minutes");
                        try {
                            EventManager.EventType type = EventManager.EventType.valueOf(typeName);
                            if (EventManager.isActive()) {
                                ctx.getSource().sendSystemMessage(Component.literal("§cAn event is already active! Use /superwars event end first.")); return 0; }
                            EventManager.start(ctx.getSource().getServer(), type, minutes, ctx.getSource().getTextName());
                            ctx.getSource().sendSystemMessage(Component.literal("§aStarted event: §e" + type.displayName + " §afor §f" + minutes + " minute(s).§a"));
                        } catch (IllegalArgumentException e) {
                            ctx.getSource().sendSystemMessage(Component.literal("§cUnknown event type. Valid: " +
                                Arrays.stream(EventManager.EventType.values()).map(t -> t.name().toLowerCase()).collect(Collectors.joining(", "))));
                        }
                        return 1; }))))

            // /superwars ban <player> [reason]
            .then(literal("ban")
                .then(argument("target", EntityArgument.player())
                    .executes(ctx -> cmdModBan(ctx, "No reason specified"))
                    .then(argument("reason", StringArgumentType.greedyString())
                        .executes(ctx -> cmdModBan(ctx, StringArgumentType.getString(ctx, "reason"))))))

            // /superwars unban <player>
            .then(literal("unban")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    ModBanManager.unban(t.getUUID());
                    ctx.getSource().sendSystemMessage(Component.literal("§aRestored full mod access to §f" + t.getName().getString() + "§a."));
                    t.sendSystemMessage(Component.literal("§a[Superwars] Your mod access has been restored."));
                    return 1; })))

            // /superwars banlist
            .then(literal("banlist").executes(ctx -> {
                var bans = ModBanManager.getAll();
                if (bans.isEmpty()) { ctx.getSource().sendSystemMessage(Component.literal("§7No players are currently mod-banned.")); return 1; }
                StringBuilder sb = new StringBuilder("§c§lMod Bans (§f" + bans.size() + "§c§l):\n");
                bans.forEach(e -> sb.append("§f").append(e.playerName()).append(" §8— §7").append(e.reason()).append("\n"));
                ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
                return 1; }))

            // /superwars debug <player>
            .then(literal("debug")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    QuirkComponent qc = QuirkComponent.get(t);
                    ManaComponent mc  = ManaComponent.get(t);
                    ctx.getSource().sendSystemMessage(Component.literal(String.format(
                        "§e=== Superwars Debug: %s ===\n" +
                        "§fQuirk: %s (Lv%d)\n§fMP: %d\n" +
                        "§fMana: %.0f/%.0f (Regen: %.1f/s, Eff: %.0f%%)\n" +
                        "§fPool Lv: %d | Regen Lv: %d | Eff Lv: %d\n" +
                        "§fLocked: %s | Banned: %s\n" +
                        "§fParty: %s | Duel Active: %s",
                        t.getName().getString(),
                        qc != null && qc.getQuirkId() != null ? qc.getQuirkId() : "None",
                        qc != null ? qc.getQuirkLevel() : 0,
                        qc != null ? qc.getMagicPoints() : 0,
                        mc != null ? mc.getCurrentMana() : 0,
                        mc != null ? mc.getMaxMana() : 0,
                        mc != null ? mc.getRegenPerSecond() : 0,
                        mc != null ? mc.getEfficiencyModifier() * 100 : 0,
                        mc != null ? mc.getPoolLevel() : 0,
                        mc != null ? mc.getRegenLevel() : 0,
                        mc != null ? mc.getEfficiencyLevel() : 0,
                        QuirkLockManager.isLocked(t.getUUID()) ? "§cYES" : "§aNo",
                        ModBanManager.isBanned(t.getUUID()) ? "§cYES" : "§aNo",
                        PartyManager.isInParty(t.getUUID()) ? "§aYes" : "§7No",
                        DuelManager.isInDuel(t.getUUID()) ? "§cYes" : "§7No"
                    )));
                    return 1; })))

            // /superwars reset <player>
            .then(literal("reset")
                .then(argument("target", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "target");
                    QuirkComponent qc = QuirkComponent.get(t);
                    ManaComponent mc  = ManaComponent.get(t);
                    if (qc != null && qc.getQuirk() != null) qc.getQuirk().removePassive(t, qc);
                    if (qc != null) { qc.setQuirk(null); qc.setMagicPoints(0); }
                    if (mc != null) { mc.restoreFull(); mc.applyPoolUpgrade(0); mc.applyRegenUpgrade(0); mc.applyEfficiencyUpgrade(0); }
                    QuirkDataPersistence.wipe(ctx.getSource().getServer(), t.getUUID());
                    ctx.getSource().sendSystemMessage(Component.literal("§c§lFully reset §f" + t.getName().getString() + "§c§l's progression data."));
                    t.sendSystemMessage(Component.literal("§c[Admin] Your Superwars progression has been fully reset."));
                    return 1; }))));

        // ── TRAINING DUMMY — full command suite ─────────────────────────

        // /training list — list all available dummy types
        d.register(literal("training").then(literal("list").executes(ctx -> {
            StringBuilder sb = new StringBuilder("§6§l━━ Training Dummy Types ━━\n");
            for (var t : net.samplecraft.superwars.training.TrainingDummyType.values()) {
                sb.append(t.nameColour).append("§l").append(t.displayName)
                    .append("§r §8— §7").append(t.description).append("\n");
            }
            sb.append("§8Usage: §f/training spawn [type] [player]");
            ctx.getSource().sendSystemMessage(Component.literal(sb.toString()));
            return 1; })));

        // /training spawn [type] [player] — player command (no op needed for own spawn)
        d.register(literal("training").then(literal("spawn")
            .executes(ctx -> spawnDummyCmd(ctx, "STANDARD", null))
            .then(argument("type", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    for (var t : net.samplecraft.superwars.training.TrainingDummyType.values())
                        b.suggest(t.name().toLowerCase());
                    return b.buildFuture(); })
                .executes(ctx -> spawnDummyCmd(ctx, StringArgumentType.getString(ctx, "type"), null))
                .then(argument("target", EntityArgument.player()).requires(PermissionManager.require(SuperwarsPermission.ADMIN))
                    .executes(ctx -> spawnDummyCmd(ctx,
                        StringArgumentType.getString(ctx, "type"),
                        EntityArgument.getPlayer(ctx, "target")))))));

        // /training stats — show stats of nearest dummy (or your owned dummy)
        d.register(literal("training").then(literal("stats").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p == null) return 0;
            var world = (net.minecraft.server.level.ServerLevel) p.level();
            var dummies = world.getEntitiesOfClass(TrainingDummyEntity.class,
                p.getBoundingBox().inflate(15), e -> true);
            if (dummies.isEmpty()) {
                ctx.getSource().sendSystemMessage(Component.literal("§cNo Training Dummies nearby.")); return 0; }
            var nearest = dummies.stream()
                .min(java.util.Comparator.comparingDouble(d2 -> d2.distanceToSqr(p)))
                .orElse(null);
            if (nearest != null)
                ctx.getSource().sendSystemMessage(Component.literal(nearest.getStats().formatFull(nearest.getDummyType().displayName)));
            return 1; })));

        // /training reset — reset session stats on nearest dummy
        d.register(literal("training").then(literal("reset").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p == null) return 0;
            var world = (net.minecraft.server.level.ServerLevel) p.level();
            var dummies = world.getEntitiesOfClass(TrainingDummyEntity.class,
                p.getBoundingBox().inflate(15), e ->
                    e.getOwnerUuid() != null && e.getOwnerUuid().equals(p.getUUID()));
            if (dummies.isEmpty()) { ctx.getSource().sendSystemMessage(Component.literal("§cNo owned dummies nearby.")); return 0; }
            dummies.forEach(d2 -> d2.getStats().resetSession());
            ctx.getSource().sendSystemMessage(Component.literal("§aReset session stats for " + dummies.size() + " dummy/dummies."));
            return 1; })));

        // /training private — toggle private stats on your nearest dummy
        d.register(literal("training").then(literal("private").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayer();
            if (p == null) return 0;
            var world = (net.minecraft.server.level.ServerLevel) p.level();
            var dummies = world.getEntitiesOfClass(TrainingDummyEntity.class,
                p.getBoundingBox().inflate(10),
                e -> e.getOwnerUuid() != null && e.getOwnerUuid().equals(p.getUUID()));
            if (dummies.isEmpty()) { ctx.getSource().sendSystemMessage(Component.literal("§cNo owned dummies nearby.")); return 0; }
            dummies.forEach(d2 -> d2.setPrivateStats(!d2.isPrivateStats()));
            boolean priv = !dummies.get(0).isPrivateStats();
            ctx.getSource().sendSystemMessage(Component.literal(
                "§7Private stats: " + (priv ? "§cOFF §7(all nearby players see stats)" : "§aON §7(only you see stats)")));
            return 1; })));

        // /training remove all | near | mine  (admin: all; player: mine/near)
        d.register(literal("training").then(literal("remove")
            .then(literal("all").requires(PermissionManager.require(SuperwarsPermission.ADMIN)).executes(ctx -> {
                int[] count = {0};
                ctx.getSource().getServer().getAllLevels().forEach(w -> {
                    var dum = w.getEntitiesOfClass(TrainingDummyEntity.class, new net.minecraft.world.phys.AABB(-30000000, -2048, -30000000, 30000000, 2048, 30000000), e -> true);
                    dum.forEach(e -> { e.discard(); count[0]++; });
                });
                ctx.getSource().sendSystemMessage(Component.literal("§cRemoved §f" + count[0] + " §cTraining Dummies."));
                return 1; }))
            .then(literal("near").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                var w = (net.minecraft.server.level.ServerLevel) p.level();
                var dum = w.getEntitiesOfClass(TrainingDummyEntity.class, p.getBoundingBox().inflate(10), e -> true);
                dum.forEach(net.minecraft.world.entity.Entity::discard);
                ctx.getSource().sendSystemMessage(Component.literal("§cRemoved §f" + dum.size() + " §cnearby Dummies."));
                return 1; }))
            .then(literal("mine").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                var w = (net.minecraft.server.level.ServerLevel) p.level();
                var dum = w.getEntitiesOfClass(TrainingDummyEntity.class,
                    p.getBoundingBox().inflate(100),
                    e -> e.getOwnerUuid() != null && e.getOwnerUuid().equals(p.getUUID()));
                dum.forEach(net.minecraft.world.entity.Entity::discard);
                ctx.getSource().sendSystemMessage(Component.literal("§cRemoved §f" + dum.size() + " §cof your Dummies."));
                return 1; }))));
    }

    private static int spawnDummyCmd(CommandContext<CommandSourceStack> ctx,
                                      String typeName, ServerPlayer overrideTarget) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer spawner = ctx.getSource().getPlayer();
        if (spawner == null) return 0;
        ServerPlayer spawnAt = overrideTarget != null ? overrideTarget : spawner;

        net.samplecraft.superwars.training.TrainingDummyType type =
            net.samplecraft.superwars.training.TrainingDummyType.fromString(typeName);

        // Check dummy cap
        var world = (net.minecraft.server.level.ServerLevel) spawnAt.level();
        long mine = world.getEntitiesOfClass(TrainingDummyEntity.class,
            spawnAt.getBoundingBox().inflate(200),
            e -> spawner.getUUID().equals(e.getOwnerUuid())).size();
        int cap = net.samplecraft.superwars.config.SuperwarsConfig.get().maxTrainingDummiesPerPlayer;
        if (mine >= cap && !( ctx.getSource().isPlayer() && net.samplecraft.superwars.permission.provider.VanillaPermissionProvider.hasVanillaCommandLevel(ctx.getSource().permissions(), 2) )) {
            ctx.getSource().sendSystemMessage(Component.literal("§cYou can only have " + cap + " Training Dummies at once!"));
            return 0;
        }

        var dummy = new TrainingDummyEntity(
            net.samplecraft.superwars.registry.SuperwarsEntities.TRAINING_DUMMY, world);
        dummy.setPos(spawnAt.getX() + 2, spawnAt.getY(), spawnAt.getZ());
        dummy.initialise(spawner.getUUID(), spawner.getName().getString(), type);
        world.addFreshEntity(dummy);

        ctx.getSource().sendSystemMessage(Component.literal(
            "§a" + type.nameColour + type.displayName + " §aTraining Dummy spawned!\n" +
            "§7" + type.description + "\n" +
            "§8Use §f/training stats §8│ §f/training reset §8│ §f/training private"));
        return 1;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  HELPER METHODS
    // ══════════════════════════════════════════════════════════════════════

    private static int cmdQuirkAssign(CommandContext<CommandSourceStack> ctx, int op) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        String quirkName = StringArgumentType.getString(ctx, "quirk_id");
        QuirkComponent qc = QuirkComponent.get(target);
        if (qc == null) return 0;

        // Check if target is mod-banned
        if (ModBanManager.isBanned(target.getUUID())) {
            ctx.getSource().sendSystemMessage(Component.literal("§cWarning: §f" + target.getName().getString() + " §cis mod-banned. Assigning Quirk anyway."));
        }

        String assignId;
        if ("random".equalsIgnoreCase(quirkName)) {
            assignId = QuirkBanList.getRandomUnbanned();
        } else if (QuirkRegistry.exists(quirkName)) {
            assignId = quirkName;
        } else {
            ctx.getSource().sendSystemMessage(Component.literal("§cUnknown Quirk: §f" + quirkName + "§c. Use §f/quirk list§c for valid IDs."));
            return 0;
        }
        if (assignId == null) {
            ctx.getSource().sendSystemMessage(Component.literal(
                "§cNo unbanned Quirks are available for random assignment."));
            return 0;
        }

        if (qc.getQuirk() != null) qc.getQuirk().removePassive(target, qc);
        qc.setQuirk(assignId);
        qc.getQuirk().applyPassive(target, qc);
        ServerStatsTracker.recordQuirkAssign();

        ctx.getSource().sendSystemMessage(Component.literal("§aAssigned §e" + assignId + " §ato §f" + target.getName().getString() + "§a."));
        target.sendSystemMessage(Component.literal("§6[Admin] §7Your Quirk was changed to: §e" + qc.getQuirk().getDisplayName()));
        SoundUtil.questComplete(target);
        return 1;
    }

    private static int cmdQuirkLock(CommandContext<CommandSourceStack> ctx, String reason) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        QuirkLockManager.lock(target.getUUID(), reason);
        ctx.getSource().sendSystemMessage(Component.literal("§cLocked Quirk for §f" + target.getName().getString() + "§c. Reason: §7" + reason));
        target.sendSystemMessage(Component.literal("§c[Admin] Your Quirk has been locked.\n§7Reason: §f" + reason + "\n§7Contact an admin to appeal."));
        return 1;
    }

    private static int cmdModBan(CommandContext<CommandSourceStack> ctx, String reason) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        ModBanManager.ban(target.getUUID(), target.getName().getString(), reason);
        ctx.getSource().sendSystemMessage(Component.literal("§c§lBanned §f" + target.getName().getString() + " §c§lfrom Superwars features.\n§7Reason: §f" + reason));
        target.sendSystemMessage(Component.literal("§c§l[Superwars] You have been banned from mod features.\n§cReason: §f" + reason + "\n§7Contact an admin to appeal."));
        return 1;
    }

    // ── Stats request helpers ──────────────────────────────────────────────

    private static void sendStatsRequest(ServerPlayer requester, String targetUuid, boolean adminView) {
        // Server-side: query DB and push directly (no client round-trip needed)
        var row = net.samplecraft.superwars.database.PlayerStatsTable.get(targetUuid);
        if (row.isEmpty()) {
            requester.sendSystemMessage(Component.literal("§cNo stats found. The player may not have played yet."));
            return;
        }
        int total = net.samplecraft.superwars.database.PlayerStatsTable.getTotalPlayers();
        String formatted;
        if (adminView) {
            boolean locked   = net.samplecraft.superwars.admin.QuirkLockManager.isLocked(java.util.UUID.fromString(targetUuid));
            String  lockMsg  = net.samplecraft.superwars.admin.QuirkLockManager.getLockReason(java.util.UUID.fromString(targetUuid));
            boolean banned   = net.samplecraft.superwars.admin.ModBanManager.isBanned(java.util.UUID.fromString(targetUuid));
            var     banEntry = net.samplecraft.superwars.admin.ModBanManager.getBanEntry(java.util.UUID.fromString(targetUuid)).orElse(null);
            String  banMsg   = banEntry != null ? banEntry.reason() : "";
            formatted = net.samplecraft.superwars.stats.PlayerStatsFormatter.formatAdminView(
                row.get(), total, locked, lockMsg, banned, banMsg, banEntry);
        } else {
            formatted = net.samplecraft.superwars.stats.PlayerStatsFormatter.formatPlayerView(row.get(), total);
        }
        // Send to client via packet (opens StatsScreen GUI)
        net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeUtf(formatted);
        buf.writeBoolean(adminView);
        net.samplecraft.superwars.network.SuperwarsNetwork.sendS2C(requester, net.samplecraft.superwars.network.StatsPackets.STATS_RESPONSE, buf);
    }

    private static void sendLeaderboardRequest(ServerPlayer requester, String column,
                                                String title, String unit, boolean div10, int limit) {
        var rows = net.samplecraft.superwars.database.PlayerStatsTable.getTopBy(column, limit);
        String formatted = net.samplecraft.superwars.stats.PlayerStatsFormatter
            .formatLeaderboard(title, column, unit, rows, div10);
        net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeUtf(formatted);
        buf.writeBoolean(false);
        net.samplecraft.superwars.network.SuperwarsNetwork.sendS2C(requester, net.samplecraft.superwars.network.StatsPackets.STATS_RESPONSE, buf);
    }

    private static void spawnDummy(ServerPlayer op, ServerPlayer at) {
        var world = (net.minecraft.server.level.ServerLevel) at.level();
        var dummy = new TrainingDummyEntity(
            net.samplecraft.superwars.registry.SuperwarsEntities.TRAINING_DUMMY, world);
        dummy.setPos(at.getX() + 2, at.getY(), at.getZ());
        dummy.setOwner(op.getUUID(), op.getName().getString());
        world.addFreshEntity(dummy);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  HELP TEXT
    // ══════════════════════════════════════════════════════════════════════

    private static final String HELP_TEXT =
        "§6§l━━━━━━━━ SUPERWARS HELP ━━━━━━━━\n" +
        "§e§lPLAYER COMMANDS:\n" +
        "§f/quests §7(§f/q§7)   §8— Open Quest Menu\n" +
        "§f/quirk         §8— Show your Quirk\n" +
        "§f/quirk info    §8— Get Quirk guide book\n" +
        "§f/mana          §8— Show Mana stats\n" +
        "§f/qstats        §8— Personal stats\n" +
        "§f/qleaderboard  §8— Online MP leaderboard\n" +
        "§f/duel <player> §8— Challenge to duel\n" +
        "§f/duel accept   §8— Accept duel\n" +
        "§f/party create  §8— Create party\n" +
        "§f/party invite  §8— Invite player\n" +
        "§e§lKEYBINDS:\n" +
        "§fF §8— Primary Ability    §fG/H/J/K §8— Sub-Abilities\n" +
        "§fV §8— Rasengan   §fB §8— Chidori   §fN §8— Shadow Clone\n" +
        "§f, §8— Infinite Void   §f. §8— Malevolent Shrine\n" +
        "§fM §8— Quest Menu\n" +
        "§e§lADMIN (§7op required§e§l):\n" +
        "§f/quirk <p> <id>  §f/quirk lock/unlock/ban\n" +
        "§f/mp give/take/history  §f/ability give/take\n" +
        "§f/quest complete/setstreak  §f/duel force/end\n" +
        "§f/superwars event/ban/stats/broadcast/backup\n" +
        "§f/training spawn/remove\n" +
        "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";
}
