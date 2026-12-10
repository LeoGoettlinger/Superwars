package net.samplecraft.superwars.admin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.SuperwarsMain;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * QuirkLockManager
 *
 * Provides administrators the ability to lock a player's Quirk usage
 * without removing their Quirk assignment. Useful for punishment,
 * event management, or testing.
 *
 * Locked players:
 *   - Cannot activate primary ability, sub-abilities, or universal abilities
 *   - Still appear in /quirk listall with a 🔒 indicator
 *   - Receive a message explaining the lock when they try to use abilities
 *   - Data is persisted to disk (survives server restarts)
 *
 * Commands (managed via SuperwarsCommands):
 *   /quirk lock <player> [reason]
 *   /quirk unlock <player>
 *   /quirk locklist
 */
public class QuirkLockManager {

    // UUID → reason for lock
    private static final Map<UUID, String> LOCKED_PLAYERS = new ConcurrentHashMap<>();

    private static Path dataFile;

    public static void init(MinecraftServer server) {
        clearAllState();
        dataFile = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data").resolve("superwars_quirk_locks.nbt");
        load();
    }

    // ── Lock / Unlock ─────────────────────────────────────────────────────

    public static void lock(UUID uuid, String reason) {
        LOCKED_PLAYERS.put(uuid, reason != null && !reason.isBlank() ? reason : "Locked by admin");
        save();
    }

    public static void unlock(UUID uuid) {
        LOCKED_PLAYERS.remove(uuid);
        save();
    }

    public static boolean isLocked(UUID uuid) {
        return LOCKED_PLAYERS.containsKey(uuid);
    }

    public static String getLockReason(UUID uuid) {
        return LOCKED_PLAYERS.getOrDefault(uuid, "Unknown reason");
    }

    public static Map<UUID, String> getAllLocked() {
        return Collections.unmodifiableMap(LOCKED_PLAYERS);
    }

    public static void clearAllState() {
        LOCKED_PLAYERS.clear();
        dataFile = null;
    }

    // ── Persistence ───────────────────────────────────────────────────────

    private static void save() {
        if (dataFile == null) return;
        try {
            Files.createDirectories(dataFile.getParent());
            CompoundTag root = new CompoundTag();
            ListTag list = new ListTag();
            LOCKED_PLAYERS.forEach((uuid, reason) -> {
                CompoundTag entry = new CompoundTag();
                entry.putString("uuid", uuid.toString());
                entry.putString("reason", reason);
                list.add(entry);
            });
            root.put("locks", list);
            net.minecraft.nbt.NbtIo.writeCompressed(root, dataFile);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[Superwars] Failed to save quirk lock data: {}", e.getMessage());
        }
    }

    private static void load() {
        if (dataFile == null || !Files.exists(dataFile)) return;
        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(dataFile)))) {
            CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(dataFile, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            ListTag list = root.getList("locks").orElse(new net.minecraft.nbt.ListTag());
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i).orElse(new net.minecraft.nbt.CompoundTag());
                UUID uuid = UUID.fromString(entry.getString("uuid").orElse(""));
                String reason = entry.getString("reason").orElse("");
                LOCKED_PLAYERS.put(uuid, reason);
            }
            SuperwarsMain.LOGGER.info("[Superwars] Loaded {} quirk lock(s).", LOCKED_PLAYERS.size());
        } catch (Exception e) {
            SuperwarsMain.LOGGER.warn("[Superwars] Could not load quirk lock data: {}", e.getMessage());
        }
    }
}
