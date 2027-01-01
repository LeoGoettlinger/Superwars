package net.samplecraft.superwars;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.network.SuperwarsNetwork;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.registry.AbilityRegistry;
import net.samplecraft.superwars.util.TpsMonitor;
import net.samplecraft.superwars.world.ScheduledBlockRemover;
import net.samplecraft.superwars.world.ScheduledErasureRemover;

/**
 * Central server tick handler — runs every server tick (20/s).
 *
 * Responsibilities:
 *  • Mana regeneration per player
 *  • Quirk primary + sub-ability tick (sustained effects)
 *  • Universal ability tick (Chidori dash, Domain Expansion DPS, etc.)
 *  • Cooldown countdown
 *  • Scheduled block removal (ice walls, etc.)
 *  • Scheduled erasure expiry (Aizawa Permanent Seal)
 *  • Quest refresh check (every 60 s)
 *  • Client sync (every 2 ticks)
 *  • TPS monitoring for particle scaling
 *  • Exploration quest ticking (block travel, biome detection)
 *  • Duel timeout management
 */
public class SuperwarsTicker {

    private static long lastQuestCheckMs = 0;

    // Exploration tracking per player (position snapshots every 2 s)
    private static final java.util.Map<java.util.UUID, net.minecraft.world.phys.Vec3>
        LAST_POS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, Double>
        TRAVEL_ACCUM = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, java.util.Set<String>>
        VISITED_BIOMES = new java.util.concurrent.ConcurrentHashMap<>();

    // Flush counter for DB writes every 60 seconds
    private static int flushCounter = 0;

    public static void onServerTick(MinecraftServer server) {
        net.samplecraft.superwars.duel.DuelManager.tickPendingChallenges(server);
        // Update TPS monitor
        TpsMonitor.update(server);

        long now = System.currentTimeMillis();

        // Playtime tracking: every 20 ticks (1 second)
        if (server.getTickCount() % 20 == 0) {
            net.samplecraft.superwars.stats.PlayerStatsManager.tickPlaytime(server);
        }

        // DB flush: every 1200 ticks (60 seconds)
        flushCounter++;
        if (flushCounter >= 1200) {
            flushCounter = 0;
            net.samplecraft.superwars.stats.PlayerStatsManager.flushAll(server);
        }

        tickServerState();

        // Scheduled world events
        ScheduledBlockRemover.tick();
        ScheduledErasureRemover.tick();

        // Per-player ticks
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player, server);
        }

        // Quest refresh check every 60 seconds
        if (now - lastQuestCheckMs > 60_000) {
            QuestManager.checkRefresh(server);
            lastQuestCheckMs = now;
        }
    }

    static void tickServerState() {
        // These global state machines must advance once per server tick, not once per player.
        net.samplecraft.superwars.util.GlobalCooldown.tickAll();
        net.samplecraft.superwars.party.PartyManager.tick();
    }

    private static void tickPlayer(ServerPlayer player, MinecraftServer server) {
        ManaComponent mana = ManaComponent.get(player);
        QuirkComponent quirk = QuirkComponent.get(player);
        if (mana == null || quirk == null) return;

        // ── 1. Mana regen ──────────────────────────────────────────────────
        mana.tick(player);

        // ── 2. Cooldown countdown ──────────────────────────────────────────
        quirk.tickCooldowns();

        // ── 3. Quirk primary + sub-abilities ──────────────────────────────
        quirk.tickActiveAbilities(player);

        // ── 4. Universal ability sustained ticks ──────────────────────────
        tickUniversalAbilities(player, quirk);

        // ── 5. Exploration quest tracking (every 40 ticks = 2 s) ──────────
        if (player.tickCount % 40 == 0) {
            tickExploration(player, quirk);
        }

        // ── 6. Altitude quest check (every 20 ticks = 1 s) ────────────────
        if (player.tickCount % 20 == 0 && player.getY() > 180) {
            QuestManager.progressQuest(player, net.samplecraft.superwars.quest.Quest.Type.REACH_HIGH_ALTITUDE, 1);
        }

        // ── 7. Underground quirk use tracking handled in ability activation ─

        // ── 8. Duel timeout ────────────────────────────────────────────────
        net.samplecraft.superwars.duel.DuelManager.tickPlayer(player);

        // ── 9. Client sync (every 2 ticks = 10/s) ─────────────────────────
        if (player.tickCount % 2 == 0) {
            SuperwarsNetwork.syncManaToClient(player);
            SuperwarsNetwork.syncQuirkToClient(player);
        }
    }

    private static void tickUniversalAbilities(ServerPlayer player, QuirkComponent quirk) {
        for (var ability : AbilityRegistry.getAll()) {
            int level = quirk.getUniversalAbilityLevel(ability.getId());
            if (level > 0) {
                ability.tickActive(player, quirk, level);
            }
        }
    }

    private static void tickExploration(ServerPlayer player, QuirkComponent quirk) {
        java.util.UUID uid = player.getUUID();
        var pos = player.position();

        // Travel distance accumulation
        var last = LAST_POS.get(uid);
        if (last != null) {
            double dist = pos.distanceTo(last);
            double accumulated = TRAVEL_ACCUM.getOrDefault(uid, 0.0) + dist;
            TRAVEL_ACCUM.put(uid, accumulated);
            // Progress quest in 100-block chunks
            if (accumulated >= 100) {
                int chunks = (int)(accumulated / 100);
                QuestManager.progressQuest(player,
                    net.samplecraft.superwars.quest.Quest.Type.TRAVEL_BLOCKS,
                    chunks * 100);
                TRAVEL_ACCUM.put(uid, accumulated % 100);
            }
        }
        LAST_POS.put(uid, pos);

        // Biome detection
        var world = (net.minecraft.server.level.ServerLevel) player.level();
        var biomeKey = world.getBiome(player.blockPosition()).unwrapKey();
        if (biomeKey.isPresent()) {
            var biomeSet = VISITED_BIOMES.computeIfAbsent(uid, k -> new java.util.HashSet<>());
            String biomeName = biomeKey.get().toString();
            if (biomeSet.add(biomeName)) {
                QuestManager.progressQuest(player,
                    net.samplecraft.superwars.quest.Quest.Type.VISIT_BIOMES, 1);
            }
        }
    }

    /** Clear all exploration state (singleplayer world switch). */
    public static void clearExplorationState() {
        LAST_POS.clear();
        TRAVEL_ACCUM.clear();
        VISITED_BIOMES.clear();
        lastQuestCheckMs = 0;
        flushCounter = 0;
    }

    /** Reset exploration tracking when a player leaves. */
    public static void onPlayerLeave(ServerPlayer player) {
        java.util.UUID uid = player.getUUID();
        LAST_POS.remove(uid);
        TRAVEL_ACCUM.remove(uid);
        // Keep visited biomes persistent for the session
    }

    /** Reset biome tracking on daily quest refresh. */
    public static void resetDailyExploration(java.util.UUID uid) {
        VISITED_BIOMES.remove(uid);
        TRAVEL_ACCUM.put(uid, 0.0);
    }
}
