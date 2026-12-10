package net.samplecraft.superwars.admin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.registry.QuirkRegistry;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * QuirkBanList
 *
 * Maintains a set of Quirk IDs that are banned from:
 *   - Random assignment on first join
 *   - /quirk <player> random  assignment
 *
 * Banned Quirks can still be manually assigned via /quirk <player> <id>.
 * This allows admins to reserve powerful Quirks (e.g. all_might_ofa)
 * for special players only.
 *
 * Commands:
 *   /quirk ban <quirk_id>
 *   /quirk unban <quirk_id>
 *   /quirk banlist
 */
public class QuirkBanList {

    private static final Set<String> BANNED_QUIRKS = new CopyOnWriteArraySet<>();
    private static Path dataFile;

    public static void init(MinecraftServer server) {
        clearAllState();
        dataFile = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data").resolve("superwars_quirk_banlist.nbt");
        load();
    }

    public static boolean ban(String quirkId) {
        if (!QuirkRegistry.exists(quirkId)) return false;
        boolean added = BANNED_QUIRKS.add(quirkId);
        if (added) save();
        return added;
    }

    public static boolean unban(String quirkId) {
        boolean removed = BANNED_QUIRKS.remove(quirkId);
        if (removed) save();
        return removed;
    }

    public static boolean isBanned(String quirkId) {
        return BANNED_QUIRKS.contains(quirkId);
    }

    public static Set<String> getAll() {
        return Collections.unmodifiableSet(BANNED_QUIRKS);
    }

    public static void clearAllState() {
        BANNED_QUIRKS.clear();
        dataFile = null;
    }

    /** Get a random Quirk ID that is NOT on the ban list. */
    public static String getRandomUnbanned() {
        List<String> pool = new ArrayList<>();
        for (String id : QuirkRegistry.getAllIds()) {
            if (!BANNED_QUIRKS.contains(id)) pool.add(id);
        }
        if (pool.isEmpty()) return QuirkRegistry.getRandomId(); // fallback
        return pool.get(new java.util.Random().nextInt(pool.size()));
    }

    private static void save() {
        if (dataFile == null) return;
        try {
            Files.createDirectories(dataFile.getParent());
            CompoundTag root = new CompoundTag();
            ListTag list = new ListTag();
            BANNED_QUIRKS.forEach(id -> list.add(StringTag.valueOf(id)));
            root.put("banned", list);
            net.minecraft.nbt.NbtIo.writeCompressed(root, dataFile);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[Superwars] Failed to save quirk banlist: {}", e.getMessage());
        }
    }

    private static void load() {
        if (dataFile == null || !Files.exists(dataFile)) return;
        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(dataFile)))) {
            CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(dataFile, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            ListTag list = root.getList("banned").orElse(new net.minecraft.nbt.ListTag());
            for (int i = 0; i < list.size(); i++) {
                BANNED_QUIRKS.add(list.getString(i).orElse(""));
            }
            SuperwarsMain.LOGGER.info("[Superwars] Loaded {} banned Quirk(s).", BANNED_QUIRKS.size());
        } catch (Exception e) {
            SuperwarsMain.LOGGER.warn("[Superwars] Could not load quirk banlist: {}", e.getMessage());
        }
    }
}
