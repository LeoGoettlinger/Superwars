package net.samplecraft.superwars.stats;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.samplecraft.superwars.SuperwarsMain;

import java.io.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * ServerStatsTracker
 *
 * Tracks server-wide Superwars statistics.
 * Persisted to world/data/superwars_stats.nbt.
 *
 * Stats tracked:
 *   totalAbilityActivations   — every time any ability is used
 *   totalQuestsCompleted      — cumulative quest completions
 *   totalMpAwarded            — total MP handed out to all players
 *   totalMpSpent              — total MP spent on upgrades
 *   totalDuelsPlayed          — total completed duels
 *   totalDomainExpansions     — total Domain Expansion activations
 *   totalQuirkAssignments     — total Quirk assign/reassign events
 *   serverUptimeTicks         — total ticks the mod has been active
 *
 * Used by:  /superwars stats
 */
public class ServerStatsTracker {

    private static final AtomicLong totalAbilityActivations = new AtomicLong();
    private static final AtomicLong totalQuestsCompleted    = new AtomicLong();
    private static final AtomicLong totalMpAwarded          = new AtomicLong();
    private static final AtomicLong totalMpSpent            = new AtomicLong();
    private static final AtomicLong totalDuelsPlayed        = new AtomicLong();
    private static final AtomicLong totalDomainExpansions   = new AtomicLong();
    private static final AtomicLong totalQuirkAssignments   = new AtomicLong();
    private static final AtomicLong serverUptimeTicks       = new AtomicLong();

    private static Path dataFile;

    public static void init(MinecraftServer server) {
        clearAllState();
        dataFile = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data").resolve("superwars_stats.nbt");
        load();
    }

    /** Reset session counters and release the previous world's data path. */
    public static void clearAllState() {
        totalAbilityActivations.set(0);
        totalQuestsCompleted.set(0);
        totalMpAwarded.set(0);
        totalMpSpent.set(0);
        totalDuelsPlayed.set(0);
        totalDomainExpansions.set(0);
        totalQuirkAssignments.set(0);
        serverUptimeTicks.set(0);
        dataFile = null;
    }

    // ── Increment helpers (called from relevant systems) ──────────────────

    public static void recordAbilityUse()       { totalAbilityActivations.incrementAndGet(); }
    public static void recordQuestComplete()    { totalQuestsCompleted.incrementAndGet(); }
    public static void recordMpAwarded(int mp)  { totalMpAwarded.addAndGet(mp); }
    public static void recordMpSpent(int mp)    { totalMpSpent.addAndGet(mp); }
    public static void recordDuel()             { totalDuelsPlayed.incrementAndGet(); }
    public static void recordDomain()          { totalDomainExpansions.incrementAndGet(); }
    public static void recordQuirkAssign()      { totalQuirkAssignments.incrementAndGet(); }
    public static void tick()                   { serverUptimeTicks.incrementAndGet(); }

    // ── Formatted output for /superwars stats ─────────────────────────────

    public static String formatStats() {
        long upSeconds = serverUptimeTicks.get() / 20;
        long upHours   = upSeconds / 3600;
        long upMins    = (upSeconds % 3600) / 60;
        return "§6§l━━━━━━ SUPERWARS SERVER STATS ━━━━━━\n" +
            "§7⚡ Ability Activations: §f" + fmt(totalAbilityActivations.get()) + "\n" +
            "§7✔ Quests Completed:    §f" + fmt(totalQuestsCompleted.get()) + "\n" +
            "§7💰 Total MP Awarded:   §f" + fmt(totalMpAwarded.get()) + "\n" +
            "§7💸 Total MP Spent:     §f" + fmt(totalMpSpent.get()) + "\n" +
            "§7⚔ Duels Played:       §f" + fmt(totalDuelsPlayed.get()) + "\n" +
            "§7🌀 Domain Expansions:  §f" + fmt(totalDomainExpansions.get()) + "\n" +
            "§7🔮 Quirk Assignments:  §f" + fmt(totalQuirkAssignments.get()) + "\n" +
            "§7⏱ Mod Uptime:         §f" + upHours + "h " + upMins + "m\n" +
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";
    }

    private static String fmt(long n) {
        if (n >= 1_000_000) return String.format("%.1fM", n / 1_000_000.0);
        if (n >= 1_000)     return String.format("%.1fK", n / 1_000.0);
        return String.valueOf(n);
    }

    // ── Persistence ───────────────────────────────────────────────────────

    public static void save() {
        if (dataFile == null) return;
        try {
            Files.createDirectories(dataFile.getParent());
            CompoundTag root = new CompoundTag();
            root.putLong("abilityActivations", totalAbilityActivations.get());
            root.putLong("questsCompleted",    totalQuestsCompleted.get());
            root.putLong("mpAwarded",          totalMpAwarded.get());
            root.putLong("mpSpent",            totalMpSpent.get());
            root.putLong("duels",              totalDuelsPlayed.get());
            root.putLong("domains",            totalDomainExpansions.get());
            root.putLong("quirkAssignments",   totalQuirkAssignments.get());
            root.putLong("uptimeTicks",        serverUptimeTicks.get());
            net.minecraft.nbt.NbtIo.writeCompressed(root, dataFile);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[Superwars] Failed to save stats: {}", e.getMessage());
        }
    }

    private static void load() {
        if (dataFile == null || !Files.exists(dataFile)) return;
        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(dataFile)))) {
            CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(dataFile, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            totalAbilityActivations.set(root.getLong("abilityActivations").orElse(0L));
            totalQuestsCompleted.set(   root.getLong("questsCompleted").orElse(0L));
            totalMpAwarded.set(         root.getLong("mpAwarded").orElse(0L));
            totalMpSpent.set(           root.getLong("mpSpent").orElse(0L));
            totalDuelsPlayed.set(       root.getLong("duels").orElse(0L));
            totalDomainExpansions.set(  root.getLong("domains").orElse(0L));
            totalQuirkAssignments.set(  root.getLong("quirkAssignments").orElse(0L));
            serverUptimeTicks.set(      root.getLong("uptimeTicks").orElse(0L));
            SuperwarsMain.LOGGER.info("[Superwars] Server stats loaded.");
        } catch (Exception e) {
            SuperwarsMain.LOGGER.warn("[Superwars] Could not load stats: {}", e.getMessage());
        }
    }
}
