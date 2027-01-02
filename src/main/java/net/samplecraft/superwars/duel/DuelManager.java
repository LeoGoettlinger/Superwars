package net.samplecraft.superwars.duel;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.admin.MpTransactionLog;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.event.EventManager;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.scoreboard.DomainBossBar;
import net.samplecraft.superwars.stats.ServerStatsTracker;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * DuelManager — fully featured Quirk Duel system.
 *
 * ┌─────────────────────────────────────────────────────────────────┐
 * │  DUEL FLOW                                                      │
 * │                                                                 │
 * │  1. /duel <player> [bet] → challenge sent (30s to accept)       │
 * │  2. /duel accept         → saves state, starts 3-2-1 warmup     │
 * │  3. WARMUP (4 ticks each): "3..." "2..." "1..." "⚔ FIGHT!"     │
 * │  4. ACTIVE: both players deal damage; spectators watch          │
 * │  5. END CONDITIONS:                                             │
 * │       • One player HP ≤ 2 hearts                               │
 * │       • Duration > max (configurable, default 2 min)           │
 * │       • /duel forfeit                                          │
 * │       • One player disconnects                                  │
 * │  6. RESTORE: positions, HP, food, inventory, effects restored   │
 * │  7. STATS: ELO, wins/losses, MP bet resolved, history recorded  │
 * └─────────────────────────────────────────────────────────────────┘
 *
 * MODES:
 *   Casual  — no ELO change, configurable base MP reward
 *   Ranked  — ELO changes, announced server-wide
 *   Bet     — winner takes the bet from loser's MP
 *
 * DAMAGE ISOLATION:
 *   Non-duel players cannot deal or receive duel damage.
 *   Damage mixin (LivingEntityMixin) checks DuelManager.isInDuel().
 *
 * SPECTATORS:
 *   Any player can type /duel spectate <player> to watch from ringside.
 *   Spectators are teleported near the duel, given Spectator-like
 *   invisibility, and notified of key events.
 */
public class DuelManager {

    // ── Duel State ────────────────────────────────────────────────────────

    public enum DuelState   { PENDING, WARMUP, ACTIVE, FINISHED }
    public enum DuelMode    { CASUAL, RANKED, BET }

    public static class Duel {
        public final UUID      challengerId;
        public final UUID      defenderId;
        public final DuelMode  mode;
        public final int       betAmount;   // 0 = no bet
        public DuelState       state;
        public int             warmupTicks; // countdown from 80 (4s) to 0
        public int             durationTicks;
        public int             maxDurationTicks;
        public float           challengerPeakDmg;
        public float           defenderPeakDmg;
        public float           challengerTotalDmg;
        public float           defenderTotalDmg;
        public boolean         timeoutWarned30;
        public boolean         timeoutWarned10;

        // Spectator UUIDs watching this duel
        public final Set<UUID> spectators = new HashSet<>();

        public Duel(UUID challenger, UUID defender, DuelMode mode, int bet) {
            this.challengerId     = challenger;
            this.defenderId       = defender;
            this.mode             = mode;
            this.betAmount        = bet;
            this.state            = DuelState.PENDING;
            // Use the compatibility facade here so pure lifecycle self-tests can construct a Duel
            // without eagerly initializing Fabric's config-directory environment.
            this.maxDurationTicks = DuelConfigPolicy.maxDurationTicks(
                SuperwarsConfig.get().duelMaxDurationSeconds);
        }
    }

    // ── Storage ────────────────────────────────────────────────────────────

    private static final Map<UUID, Duel> PLAYER_DUELS = new ConcurrentHashMap<>();
    private static final DuelChallengeTracker PENDING_CHALLENGES = new DuelChallengeTracker();
    // Spectator → duel participant they are watching
    private static final Map<UUID, UUID> SPECTATING          = new ConcurrentHashMap<>();
    private static final DuelSpectatorTracker SPECTATOR_TRACKER = new DuelSpectatorTracker();

    // ══════════════════════════════════════════════════════════════════════
    //  CHALLENGE
    // ══════════════════════════════════════════════════════════════════════

    public static boolean challenge(ServerPlayer challenger, ServerPlayer defender) {
        return challenge(challenger, defender, DuelMode.CASUAL, 0);
    }

    public static boolean challenge(ServerPlayer challenger, ServerPlayer defender,
                                     DuelMode mode, int bet) {
        if (mode == null || bet < 0 || (mode == DuelMode.BET ? bet == 0 : bet != 0)) {
            challenger.sendSystemMessage(Component.literal("§cInvalid duel mode or bet amount."));
            return false;
        }
        if (net.samplecraft.superwars.admin.ModBanManager.isBanned(challenger.getUUID())
                || net.samplecraft.superwars.admin.ModBanManager.isBanned(defender.getUUID())) {
            challenger.sendSystemMessage(Component.literal("§cA mod-banned player cannot participate in duels."));
            return false;
        }
        var duelConfig = net.samplecraft.superwars.config.ConfigManager.getDuels();
        int configuredMaximumBet = duelConfig != null ? duelConfig.maxBetAmount : 500;
        if (mode == DuelMode.BET && !DuelConfigPolicy.betWithinLimit(bet, configuredMaximumBet)) {
            int maximumBet = DuelConfigPolicy.maximumBet(configuredMaximumBet);
            challenger.sendSystemMessage(Component.literal(
                "§cThe maximum duel bet is §f" + maximumBet + " MP§c."));
            return false;
        }
        if (challenger.getUUID().equals(defender.getUUID())) {
            challenger.sendSystemMessage(Component.literal("§cYou cannot duel yourself!")); return false; }
        if (!DuelConfigPolicy.canStartInPlace(
                challenger.level().dimension().equals(defender.level().dimension()), duelConfig)) {
            challenger.sendSystemMessage(Component.literal(
                "§cPlayers in different dimensions need a configured duel arena."));
            return false;
        }

        MinecraftServer server = ((net.minecraft.server.level.ServerLevel) defender.level()).getServer();
        if (server == null) return false;
        tickPendingChallenges(server);

        if (isInDuel(challenger.getUUID()) || PENDING_CHALLENGES.hasPlayer(challenger.getUUID())) {
            challenger.sendSystemMessage(Component.literal("§cYou are already in a duel or have a pending challenge!")); return false; }
        if (isInDuel(defender.getUUID()) || PENDING_CHALLENGES.hasPlayer(defender.getUUID())) {
            challenger.sendSystemMessage(Component.literal("§c" + defender.getName().getString() + " is already in a duel or has a pending challenge!")); return false; }

        if (mode == DuelMode.BET) {
            QuirkComponent cQc = QuirkComponent.get(challenger);
            QuirkComponent dQc = QuirkComponent.get(defender);
            if (cQc == null || cQc.getMagicPoints() < bet || dQc == null || dQc.getMagicPoints() < bet) {
                challenger.sendSystemMessage(Component.literal("§cBoth players need at least §f" + bet + " MP §cto accept this bet."));
                return false;
            }
        }

        long nowTick = server.getTickCount();
        int challengeLifetime = DuelConfigPolicy.challengeLifetimeTicks(
            duelConfig != null ? duelConfig.challengeExpireSeconds : 30);
        int challengeSeconds = challengeLifetime / 20;
        if (!PENDING_CHALLENGES.issue(challenger.getUUID(), defender.getUUID(), mode, bet,
                nowTick, challengeLifetime)) {
            challenger.sendSystemMessage(Component.literal("§cOne of the players already has a pending duel challenge."));
            return false;
        }

        String modeTag = switch (mode) {
            case RANKED -> " §d[RANKED]";
            case BET    -> " §6[BET: " + bet + " MP]";
            default     -> "";
        };
        String challengerName = challenger.getName().getString();

        challenger.sendSystemMessage(Component.literal(
            "§6⚔ Challenge sent to §e" + defender.getName().getString() + modeTag + "§6!\n" +
            "§7Waiting for acceptance... (" + challengeSeconds + "s)"), false);

        defender.sendSystemMessage(Component.literal(
            "\n§6§l⚔ QUIRK DUEL CHALLENGE ⚔\n" +
            "§e" + challengerName + " §7challenges you to a duel!" + modeTag + "\n" +
            "§7Type §f/duel accept §7to fight or ignore to decline.\n" +
            "§8(Challenge expires in " + challengeSeconds + " seconds)"), false);

        SoundUtil.questComplete(defender);
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  ACCEPT → START WARMUP
    // ══════════════════════════════════════════════════════════════════════

    public static boolean accept(ServerPlayer defender, MinecraftServer server) {
        Optional<DuelChallengeTracker.Invitation> pending =
            PENDING_CHALLENGES.accept(defender.getUUID(), server.getTickCount());
        if (pending.isEmpty()) {
            defender.sendSystemMessage(Component.literal("§cNo pending duel challenge, or it has expired!")); return false; }
        DuelChallengeTracker.Invitation invitation = pending.get();
        UUID challengerId = invitation.challengerId();

        ServerPlayer challenger = server.getPlayerList().getPlayer(challengerId);
        if (challenger == null) {
            defender.sendSystemMessage(Component.literal("§cChallenger is no longer online.")); return false; }
        if (net.samplecraft.superwars.admin.ModBanManager.isBanned(defender.getUUID())
                || net.samplecraft.superwars.admin.ModBanManager.isBanned(challengerId)) {
            defender.sendSystemMessage(Component.literal("§cA mod-banned player cannot participate in duels."));
            return false;
        }
        var duelConfig = net.samplecraft.superwars.config.ConfigManager.getDuels();
        if (!DuelConfigPolicy.canStartInPlace(
                challenger.level().dimension().equals(defender.level().dimension()), duelConfig)) {
            defender.sendSystemMessage(Component.literal(
                "§cPlayers in different dimensions need a configured duel arena."));
            return false;
        }
        if (isInDuel(challengerId) || isInDuel(defender.getUUID())) {
            defender.sendSystemMessage(Component.literal("§cA player is already in another duel.")); return false;
        }
        if (SPECTATING.containsKey(challengerId)) stopSpectate(challenger);
        if (SPECTATING.containsKey(defender.getUUID())) stopSpectate(defender);
        if (invitation.betAmount() > 0) {
            QuirkComponent challengerStats = QuirkComponent.get(challenger);
            QuirkComponent defenderStats = QuirkComponent.get(defender);
            if (challengerStats == null || challengerStats.getMagicPoints() < invitation.betAmount()
                    || defenderStats == null || defenderStats.getMagicPoints() < invitation.betAmount()) {
                defender.sendSystemMessage(Component.literal("§cBoth players must still have enough MP for the bet."));
                return false;
            }
        }

        // Create duel with the mode and wager that were actually challenged.
        Duel duel = new Duel(challengerId, defender.getUUID(), invitation.mode(), invitation.betAmount());
        duel.state = DuelState.WARMUP;
        int configuredWarmupTicks = duelConfig != null ? duelConfig.warmupTicks : 80;
        duel.warmupTicks = DuelConfigPolicy.warmupTicks(configuredWarmupTicks);

        PLAYER_DUELS.put(challengerId, duel);
        PLAYER_DUELS.put(defender.getUUID(), duel);

        // Save pre-duel states
        DuelArena.saveState(challenger);
        DuelArena.saveState(defender);

        // Apply warmup effects (damage immunity + slow)
        DuelArena.applyWarmup(challenger, duel.warmupTicks);
        DuelArena.applyWarmup(defender, duel.warmupTicks);

        // Teleport to arena if configured
        DuelArena.teleportToArena(challenger, defender,
            (net.minecraft.server.level.ServerLevel) challenger.level());

        // Broadcast
        int warmupSeconds = (duel.warmupTicks + 19) / 20;
        String announce = "§6⚔ §eDuel: §f" + challenger.getName().getString() +
            " §6vs §f" + defender.getName().getString() + " §6— Starting in " + warmupSeconds + " seconds...";
        server.getPlayerList().broadcastSystemMessage(Component.literal(announce), false);

        // Quest credit for both
        QuestManager.progressQuest(challenger, Quest.Type.PARTICIPATE_DUEL, 1);
        QuestManager.progressQuest(defender, Quest.Type.PARTICIPATE_DUEL, 1);

        ServerStatsTracker.recordDuel();
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  FORFEIT
    // ══════════════════════════════════════════════════════════════════════

    public static void forfeit(ServerPlayer player, MinecraftServer server) {
        Duel duel = PLAYER_DUELS.get(player.getUUID());
        if (duel == null || duel.state == DuelState.PENDING || duel.state == DuelState.FINISHED) {
            player.sendSystemMessage(Component.literal("§cYou are not in an active duel!")); return; }

        UUID opponentId = duel.challengerId.equals(player.getUUID()) ? duel.defenderId : duel.challengerId;
        ServerPlayer opponent = server.getPlayerList().getPlayer(opponentId);
        endDuel(duel, opponent, player, server, "forfeit");
    }

    // ══════════════════════════════════════════════════════════════════════
    //  STATUS
    // ══════════════════════════════════════════════════════════════════════

    public static void showStatus(ServerPlayer player) {
        Duel duel = PLAYER_DUELS.get(player.getUUID());
        if (duel == null) {
            player.sendSystemMessage(Component.literal("§7You are not in a duel.")); return; }

        int remaining = (duel.maxDurationTicks - duel.durationTicks) / 20;
        player.sendSystemMessage(Component.literal(String.format(
            "§6Duel Status: §e%s §7│ Time left: §f%ds §7│ Spectators: §f%d",
            duel.state.name(), remaining, duel.spectators.size())), false);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SPECTATE
    // ══════════════════════════════════════════════════════════════════════

    public static void spectate(ServerPlayer spectator, ServerPlayer target) {
        Duel duel = PLAYER_DUELS.get(target.getUUID());
        if (duel == null || duel.state != DuelState.ACTIVE) {
            spectator.sendSystemMessage(Component.literal("§c" + target.getName().getString() + " is not in an active duel!"));
            return;
        }
        if (spectator.getUUID().equals(target.getUUID()) || isInDuelOrPending(spectator.getUUID())) {
            spectator.sendSystemMessage(Component.literal("§cYou cannot spectate while participating in or awaiting a duel."));
            return;
        }

        // End any previous session first so it cannot leave a stale spectator in another duel.
        if (SPECTATING.containsKey(spectator.getUUID())) stopSpectate(spectator);
        MobEffectInstance oldInvisibility = spectator.getEffect(MobEffects.INVISIBILITY);
        MobEffectInstance savedInvisibility = oldInvisibility == null ? null : new MobEffectInstance(
            oldInvisibility.getEffect(), oldInvisibility.getDuration(), oldInvisibility.getAmplifier(),
            oldInvisibility.isAmbient(), oldInvisibility.isVisible());
        SPECTATOR_TRACKER.start(spectator.getUUID(), new DuelSpectatorTracker.Session(
            target.getUUID(), duel, spectator.level().dimension(), spectator.position(),
            spectator.getYRot(), spectator.getXRot(), savedInvisibility));
        SPECTATING.put(spectator.getUUID(), target.getUUID());
        duel.spectators.add(spectator.getUUID());

        // Teleport to a position 8 blocks to the side of the target
        Vec3 pos = target.position().add(8, 2, 0);
        if (!DuelTeleport.teleport(spectator, target.level().dimension(),
                pos.x, pos.y, pos.z, target.getYRot(), target.getXRot())) {
            spectator.teleportTo(pos.x, pos.y, pos.z);
        }
        spectator.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, Integer.MAX_VALUE, 0, false, false));

        spectator.sendSystemMessage(Component.literal(
            "§7Now spectating §e" + target.getName().getString() + "§7's duel.\n" +
            "§8Type §f/duel stopspectate §8to leave."), false);
    }

    public static void stopSpectate(ServerPlayer spectator) {
        UUID spectatorId = spectator.getUUID();
        DuelSpectatorTracker.Session session = SPECTATOR_TRACKER.finish(spectatorId);
        SPECTATING.remove(spectatorId);
        if (session != null) {
            if (session.duel() != null) session.duel().spectators.remove(spectatorId);
            if (!DuelTeleport.teleport(spectator, session.dimension(),
                    session.position().x, session.position().y, session.position().z,
                    session.yaw(), session.pitch())) {
                spectator.teleportTo(session.position().x, session.position().y, session.position().z);
                spectator.setYRot(session.yaw());
                spectator.setXRot(session.pitch());
            }
        }
        spectator.removeEffect(MobEffects.INVISIBILITY);
        if (session != null && session.previousInvisibility() != null) {
            MobEffectInstance old = session.previousInvisibility();
            spectator.addEffect(new MobEffectInstance(old.getEffect(), old.getDuration(), old.getAmplifier(),
                old.isAmbient(), old.isVisible()));
        }
        spectator.sendSystemMessage(Component.literal("§7You left spectator mode."));
    }

    // ══════════════════════════════════════════════════════════════════════
    //  TICK — called every server tick
    // ══════════════════════════════════════════════════════════════════════

    public static void tickPlayer(ServerPlayer player) {
        Duel duel = PLAYER_DUELS.get(player.getUUID());
        if (duel == null) return;
        // Only process for the challenger (avoids double-ticking)
        if (!duel.challengerId.equals(player.getUUID())) return;

        MinecraftServer server = ((net.minecraft.server.level.ServerLevel) player.level()).getServer();
        if (server == null) return;

        ServerPlayer challenger = server.getPlayerList().getPlayer(duel.challengerId);
        ServerPlayer defender   = server.getPlayerList().getPlayer(duel.defenderId);

        // Handle disconnect
        if (challenger == null || defender == null) {
            ServerPlayer remaining = challenger != null ? challenger : defender;
            endDuel(duel, remaining, null, server, "disconnect");
            return;
        }

        // ── WARMUP PHASE ──────────────────────────────────────────────────
        if (duel.state == DuelState.WARMUP) {
            duel.warmupTicks--;
            tickWarmup(duel, challenger, defender);
            return;
        }

        // ── ACTIVE PHASE ──────────────────────────────────────────────────
        if (duel.state != DuelState.ACTIVE) return;
        duel.durationTicks++;

        // Timeout warnings
        int remaining = duel.maxDurationTicks - duel.durationTicks;
        if (remaining == 20 * 30 && !duel.timeoutWarned30) {
            duel.timeoutWarned30 = true;
            broadcastToDuel(duel, "§e⚔ 30 seconds remaining!", server);
        }
        if (remaining == 20 * 10 && !duel.timeoutWarned10) {
            duel.timeoutWarned10 = true;
            broadcastToDuel(duel, "§c⚔ 10 seconds remaining!", server);
        }

        // Update action bar for both duelists
        if (player.tickCount % 10 == 0) {
            updateDuelActionBar(duel, challenger, defender, remaining);
        }

        var duelConfig = net.samplecraft.superwars.config.ConfigManager.getDuels();
        float defeatThreshold = DuelConfigPolicy.defeatHealthThreshold(
            duelConfig != null ? duelConfig.defeatHpThreshold : 4f);
        if (challenger.getHealth() <= defeatThreshold) {
            endDuel(duel, defender, challenger, server, "near-death");
        } else if (defender.getHealth() <= defeatThreshold) {
            endDuel(duel, challenger, defender, server, "near-death");
        } else if (duel.durationTicks >= duel.maxDurationTicks) {
            // Timeout — most HP wins, or draw
            if (Math.abs(challenger.getHealth() - defender.getHealth()) < 1f) {
                endDuelDraw(duel, challenger, defender, server, "timeout-draw");
            } else if (challenger.getHealth() > defender.getHealth()) {
                endDuel(duel, challenger, defender, server, "timeout");
            } else {
                endDuel(duel, defender, challenger, server, "timeout");
            }
        }
    }

    private static void tickWarmup(Duel duel, ServerPlayer challenger, ServerPlayer defender) {
        int seconds = (duel.warmupTicks + 19) / 20;
        String msg = switch (seconds) {
            case 4, 3, 2 -> "§e§l" + seconds + "...";
            case 1        -> "§c§l1...";
            default       -> null;
        };
        if (msg != null && duel.warmupTicks % 20 == 0) {
            challenger.sendSystemMessage(Component.literal(msg));
            defender.sendSystemMessage(Component.literal(msg));
        }

        if (duel.warmupTicks <= 0) {
            // Warmup over — FIGHT!
            duel.state = DuelState.ACTIVE;
            DuelArena.removeWarmup(challenger);
            DuelArena.removeWarmup(defender);
            String fightMsg = "§6§l⚔ FIGHT! ⚔";
            challenger.sendSystemMessage(Component.literal(fightMsg));
            defender.sendSystemMessage(Component.literal(fightMsg));
            // Particle burst at both positions
            net.minecraft.server.level.ServerLevel world =
                (net.minecraft.server.level.ServerLevel) challenger.level();
            ParticleUtil.burst(world, challenger.position().add(0,1,0), 30,
                ParticleUtil.dust(1f,0.5f,0f,1.5f), 0.4);
            ParticleUtil.burst(world, defender.position().add(0,1,0), 30,
                ParticleUtil.dust(1f,0.5f,0f,1.5f), 0.4);
            SoundUtil.allMightSmash(challenger);
            SoundUtil.allMightSmash(defender);
        }
    }

    private static void updateDuelActionBar(Duel duel, ServerPlayer challenger,
                                             ServerPlayer defender, int remainingTicks) {
        float cHp  = challenger.getHealth() / challenger.getMaxHealth();
        float dHp  = defender.getHealth() / defender.getMaxHealth();
        String cBar = hpBar(cHp, 8);
        String dBar = hpBar(dHp, 8);
        int remSec  = remainingTicks / 20;

        // Show each player their own HP on left, opponent on right
        challenger.sendSystemMessage(Component.literal(
            cBar + " §fYou §8vs §f" + defender.getName().getString() + " " + dBar +
            " §8│ §7" + remSec + "s"), true);
        defender.sendSystemMessage(Component.literal(
            dBar + " §fYou §8vs §f" + challenger.getName().getString() + " " + cBar +
            " §8│ §7" + remSec + "s"), true);
    }

    private static String hpBar(float fraction, int segments) {
        int filled = (int) (fraction * segments);
        String color = fraction > 0.5f ? "§a" : fraction > 0.25f ? "§e" : "§c";
        return color + "█".repeat(Math.max(0, filled)) + "§8" + "░".repeat(Math.max(0, segments - filled));
    }

    // ══════════════════════════════════════════════════════════════════════
    //  END DUEL
    // ══════════════════════════════════════════════════════════════════════

    private static void endDuel(Duel duel, ServerPlayer winner,
                                 ServerPlayer loser, MinecraftServer server, String reason) {
        if (duel.state == DuelState.FINISHED) return;
        duel.state = DuelState.FINISHED;

        PLAYER_DUELS.remove(duel.challengerId);
        PLAYER_DUELS.remove(duel.defenderId);

        int winMp  = EventManager.getDuelWinMp();
        int loseMp = SuperwarsConfig.get().duelLoseMp;

        // Handle bet resolution
        if (duel.betAmount > 0 && winner != null && loser != null) {
            QuirkComponent loserQc = QuirkComponent.get(loser);
            QuirkComponent winnerQc = QuirkComponent.get(winner);
            int actualBet = Math.min(duel.betAmount,
                loserQc != null ? loserQc.getMagicPoints() : 0);
            if (loserQc  != null) loserQc.spendMagicPoints(actualBet);
            if (winnerQc != null) winnerQc.addMagicPoints(actualBet);
            winMp += actualBet;
        }

        // Award MP
        if (winner != null) {
            QuirkComponent wQc = QuirkComponent.get(winner);
            if (wQc != null) {
                wQc.addMagicPoints(winMp);
                MpTransactionLog.record(winner.getUUID(), MpTransactionLog.Source.DUEL_WIN,
                    winMp, wQc.getMagicPoints(), "Duel vs " + (loser != null ? loser.getName().getString() : "?"));
            }
        }
        if (loser != null) {
            QuirkComponent lQc = QuirkComponent.get(loser);
            if (lQc != null) {
                lQc.addMagicPoints(loseMp);
                MpTransactionLog.record(loser.getUUID(), MpTransactionLog.Source.DUEL_LOSE,
                    loseMp, lQc.getMagicPoints(), "Duel vs " + (winner != null ? winner.getName().getString() : "?"));
            }
        }

        // Record ELO stats
        String winnerName = winner != null ? winner.getName().getString() : "Unknown";
        String loserName  = loser  != null ? loser.getName().getString()  : "Unknown";
        UUID   winnerId   = winner != null ? winner.getUUID() : duel.challengerId;
        UUID   loserId    = loser  != null ? loser.getUUID()  : duel.defenderId;
        boolean challengerWon = winnerId.equals(duel.challengerId);
        int winnerEloBefore = DuelStats.get(winnerId).elo;
        int loserEloBefore = DuelStats.get(loserId).elo;
        float winnerPeak = challengerWon ? duel.challengerPeakDmg : duel.defenderPeakDmg;
        float loserPeak = challengerWon ? duel.defenderPeakDmg : duel.challengerPeakDmg;
        float winnerTotal = challengerWon ? duel.challengerTotalDmg : duel.defenderTotalDmg;
        float loserTotal = challengerWon ? duel.defenderTotalDmg : duel.challengerTotalDmg;
        DuelStats.recordResult(winnerId, winnerName, loserId, loserName, false,
            duel.mode == DuelMode.RANKED, winMp, loseMp, winnerPeak, loserPeak, winnerTotal, loserTotal);
        long winnerEloChange = (long) DuelStats.get(winnerId).elo - winnerEloBefore;
        long loserEloChange = (long) DuelStats.get(loserId).elo - loserEloBefore;

        // Send messages
        if (winner != null) {
            winner.sendSystemMessage(Component.literal("§a§l⚔ YOU WIN! §r§f(+" + winMp + " MP)"));
            SoundUtil.questComplete(winner);
        }
        if (loser != null) {
            loser.sendSystemMessage(Component.literal("§c§l⚔ DEFEAT. §r§7(+" + loseMp + " MP participation)"));
        }

        // Server-wide broadcast (ranked and non-draw)
        String broadcastMsg = "§6⚔ §eDuel Result: §f" + winnerName +
            " §6defeats §f" + loserName + " §8(" + reason + ")";
        if (duel.mode == DuelMode.RANKED) {
            broadcastMsg += " §d[RANKED]";
            if (DuelConfigPolicy.broadcastEloChanges(
                    net.samplecraft.superwars.config.ConfigManager.getDuels())) {
                broadcastMsg += " §d[ELO " + (winnerEloChange >= 0 ? "+" : "")
                    + winnerEloChange + " / " + (loserEloChange >= 0 ? "+" : "")
                    + loserEloChange + "]";
            }
        }
        if (DuelConfigPolicy.broadcastResults(
                net.samplecraft.superwars.config.ConfigManager.getDuels())) {
            server.getPlayerList().broadcastSystemMessage(Component.literal(broadcastMsg), false);
        }

        // ELO changes only in ranked duels.
        if (duel.mode == DuelMode.RANKED) {
            if (winner != null) {
                int winElo = DuelStats.get(winnerId).elo;
                winner.sendSystemMessage(Component.literal("§dELO: §f" + winElo + " §8(" + DuelStats.get(winnerId).rank() + "§8)"));
            }
            if (loser != null) {
                int loseElo = DuelStats.get(loserId).elo;
                loser.sendSystemMessage(Component.literal("§dELO: §f" + loseElo + " §8(" + DuelStats.get(loserId).rank() + "§8)"));
            }
        }

        // Restore states
        if (winner != null) DuelArena.restoreState(winner);
        if (loser  != null) DuelArena.restoreState(loser);

        restoreSpectators(duel, server);

        // Dismiss domain boss bar if active
        DomainBossBar.remove(winnerId);
        DomainBossBar.remove(loserId);
    }

    private static void endDuelDraw(Duel duel, ServerPlayer p1, ServerPlayer p2,
                                     MinecraftServer server, String reason) {
        if (duel.state == DuelState.FINISHED) return;
        duel.state = DuelState.FINISHED;
        PLAYER_DUELS.remove(duel.challengerId);
        PLAYER_DUELS.remove(duel.defenderId);

        var duelConfig = net.samplecraft.superwars.config.ConfigManager.getDuels();
        int drawMp = DuelConfigPolicy.drawReward(duelConfig != null ? duelConfig.drawMpReward : 15);
        for (ServerPlayer p : new ServerPlayer[]{p1, p2}) {
            if (p == null) continue;
            QuirkComponent qc = QuirkComponent.get(p);
            if (qc != null) qc.addMagicPoints(drawMp);
            p.sendSystemMessage(Component.literal("§e§l⚔ DRAW! §r§7(+" + drawMp + " MP)"));
            DuelArena.restoreState(p);
        }
        boolean p1IsChallenger = p1.getUUID().equals(duel.challengerId);
        DuelStats.recordResult(p1.getUUID(), p1.getName().getString(),
            p2.getUUID(), p2.getName().getString(), true, duel.mode == DuelMode.RANKED,
            drawMp, drawMp,
            p1IsChallenger ? duel.challengerPeakDmg : duel.defenderPeakDmg,
            p1IsChallenger ? duel.defenderPeakDmg : duel.challengerPeakDmg,
            p1IsChallenger ? duel.challengerTotalDmg : duel.defenderTotalDmg,
            p1IsChallenger ? duel.defenderTotalDmg : duel.challengerTotalDmg);
        if (DuelConfigPolicy.broadcastResults(
                net.samplecraft.superwars.config.ConfigManager.getDuels())) {
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                "§6⚔ Duel Draw: §f" + p1.getName().getString() + " §6vs §f" +
                    p2.getName().getString() + " §8(" + reason + ")"), false);
        }
        restoreSpectators(duel, server);
    }

    private static void restoreSpectators(Duel duel, MinecraftServer server) {
        for (UUID spectatorId : new HashSet<>(duel.spectators)) {
            ServerPlayer spectator = server.getPlayerList().getPlayer(spectatorId);
            if (spectator != null) {
                stopSpectate(spectator);
                spectator.sendSystemMessage(Component.literal("§7Duel ended. You were returned to your previous position."));
            } else {
                SPECTATING.remove(spectatorId);
                SPECTATOR_TRACKER.finish(spectatorId);
                duel.spectators.remove(spectatorId);
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  DAMAGE TRACKING (called from LivingEntityMixin)
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Check duel damage isolation before a player hit is applied.
     * Returns false if the attacker and victim are not valid opponents in an active duel.
     */
    public static boolean handleDuelDamage(ServerPlayer attacker,
                                            ServerPlayer victim, float amount) {
        if (!DuelConfigPolicy.isolateDamage(
                net.samplecraft.superwars.config.ConfigManager.getDuels())) return true;
        boolean attackerInDuel = isInDuel(attacker.getUUID());
        boolean victimInDuel   = isInDuel(victim.getUUID());

        Duel attackerDuel = PLAYER_DUELS.get(attacker.getUUID());
        Duel victimDuel = PLAYER_DUELS.get(victim.getUUID());
        return DuelDamagePolicy.shouldAllow(attackerInDuel, victimInDuel,
            attackerDuel != null && attackerDuel == victimDuel,
            attackerDuel != null && attackerDuel.state == DuelState.ACTIVE,
            attacker.getUUID().equals(victim.getUUID()), amount);
    }

    /** Record damage only after the server confirms that the hit was applied. */
    public static void recordDuelDamage(ServerPlayer attacker, ServerPlayer victim, float amount) {
        Duel duel = PLAYER_DUELS.get(attacker.getUUID());
        if (duel == null || duel != PLAYER_DUELS.get(victim.getUUID())
                || duel.state != DuelState.ACTIVE || attacker.getUUID().equals(victim.getUUID())) return;

        if (attacker.getUUID().equals(duel.challengerId)) {
            DuelDamagePolicy.DamageTotals totals = DuelDamagePolicy.afterAppliedHit(
                duel.challengerPeakDmg, duel.challengerTotalDmg, amount);
            duel.challengerPeakDmg = totals.peakHearts();
            duel.challengerTotalDmg = totals.totalHearts();
        } else {
            DuelDamagePolicy.DamageTotals totals = DuelDamagePolicy.afterAppliedHit(
                duel.defenderPeakDmg, duel.defenderTotalDmg, amount);
            duel.defenderPeakDmg = totals.peakHearts();
            duel.defenderTotalDmg = totals.totalHearts();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  HELPER UTILITIES
    // ══════════════════════════════════════════════════════════════════════

    public static boolean isInDuel(UUID uuid) {
        Duel d = PLAYER_DUELS.get(uuid);
        return d != null && (d.state == DuelState.ACTIVE || d.state == DuelState.WARMUP);
    }

    /** Expire unaccepted challenges even if neither participant issues another command. */
    public static void tickPendingChallenges(MinecraftServer server) {
        for (DuelChallengeTracker.Invitation invitation :
                PENDING_CHALLENGES.expire(server.getTickCount())) {
            ServerPlayer challenger = server.getPlayerList().getPlayer(invitation.challengerId());
            ServerPlayer defender = server.getPlayerList().getPlayer(invitation.defenderId());
            if (challenger != null) challenger.sendSystemMessage(Component.literal("§7Your duel challenge expired."));
            if (defender != null) defender.sendSystemMessage(Component.literal("§7The duel challenge expired."));
        }
    }

    /** Remove pending challenges and resolve an active duel before the disconnecting player is saved. */
    public static void onPlayerDisconnect(ServerPlayer player, MinecraftServer server) {
        UUID playerId = player.getUUID();
        for (DuelChallengeTracker.Invitation invitation : PENDING_CHALLENGES.removePlayer(playerId)) {
            UUID otherId = invitation.challengerId().equals(playerId)
                ? invitation.defenderId() : invitation.challengerId();
            ServerPlayer other = otherId != null ? server.getPlayerList().getPlayer(otherId) : null;
            if (other != null) other.sendSystemMessage(Component.literal("§7The duel challenge was cancelled because a player disconnected."));
        }

        Duel duel = PLAYER_DUELS.get(playerId);
        if (duel != null && duel.state != DuelState.FINISHED) {
            UUID opponentId = duel.challengerId.equals(playerId) ? duel.defenderId : duel.challengerId;
            ServerPlayer opponent = server.getPlayerList().getPlayer(opponentId);
            if (opponent != null) endDuel(duel, opponent, player, server, "disconnect");
            else {
                duel.state = DuelState.FINISHED;
                PLAYER_DUELS.remove(duel.challengerId);
                PLAYER_DUELS.remove(duel.defenderId);
                DuelArena.restoreStateForShutdown(player);
            }
        }
        if (SPECTATING.containsKey(playerId)) stopSpectate(player);
    }

    // Clear methods for state manager
    /** Restore online duel participants and discard every session-bound duel reference. */
    public static void onServerShutdown(MinecraftServer server) {
        if (server != null) {
            for (UUID playerId : new HashSet<>(PLAYER_DUELS.keySet())) {
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (player != null) DuelArena.restoreStateForShutdown(player);
            }
            for (UUID spectatorId : new HashSet<>(SPECTATING.keySet())) {
                ServerPlayer spectator = server.getPlayerList().getPlayer(spectatorId);
                if (spectator != null) stopSpectate(spectator);
                else {
                    SPECTATING.remove(spectatorId);
                    SPECTATOR_TRACKER.finish(spectatorId);
                }
            }
        }
        PLAYER_DUELS.clear();
        PENDING_CHALLENGES.clear();
        SPECTATING.clear();
        SPECTATOR_TRACKER.clear();
        DuelArena.clearAllState();
    }

    public static java.util.Map<UUID, Duel> getPlayerDuelsForClear() { return PLAYER_DUELS; }
    public static java.util.Map<UUID, UUID> getSpectatingForClear() { return SPECTATING; }

    public static boolean isInDuelOrPending(UUID uuid) {
        return PLAYER_DUELS.containsKey(uuid) || PENDING_CHALLENGES.hasPlayer(uuid);
    }


    private static void broadcastToDuel(Duel duel, String msg, MinecraftServer server) {
        for (UUID id : new UUID[]{duel.challengerId, duel.defenderId}) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) p.sendSystemMessage(Component.literal(msg));
        }
        duel.spectators.forEach(id -> {
            ServerPlayer s = server.getPlayerList().getPlayer(id);
            if (s != null) s.sendSystemMessage(Component.literal(msg));
        });
    }

    public static Optional<Duel> getDuel(UUID playerUuid) {
        return Optional.ofNullable(PLAYER_DUELS.get(playerUuid));
    }
}
