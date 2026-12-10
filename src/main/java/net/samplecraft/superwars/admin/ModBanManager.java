package net.samplecraft.superwars.admin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.SuperwarsMain;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ModBanManager
 *
 * Bans a player from using ALL Superwars features:
 *   - No Quirk activation
 *   - No Universal Abilities
 *   - No Quest rewards (can still see quests but can't complete them)
 *   - No Duel participation
 *
 * Differentiated from Quirk Lock (which only blocks abilities).
 * Mod-banned players are notified on login.
 *
 * Commands:
 *   /superwars ban <player> [reason]
 *   /superwars unban <player>
 *   /superwars banlist
 */
public class ModBanManager {

    public record BanEntry(UUID uuid, String playerName, String reason, long bannedAt) {}

    private static final Map<UUID, BanEntry> BANNED = new ConcurrentHashMap<>();
    private static Path dataFile;

    public static void init(MinecraftServer server) {
        clearAllState();
        dataFile = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data").resolve("superwars_modbans.nbt");
        load();
    }

    public static void ban(UUID uuid, String name, String reason) {
        BANNED.put(uuid, new BanEntry(uuid, name,
            reason != null && !reason.isBlank() ? reason : "Banned by admin",
            System.currentTimeMillis()));
        save();
    }

    public static void unban(UUID uuid) {
        BANNED.remove(uuid);
        save();
    }

    public static boolean isBanned(UUID uuid) {
        return BANNED.containsKey(uuid);
    }

    public static Optional<BanEntry> getBanEntry(UUID uuid) {
        return Optional.ofNullable(BANNED.get(uuid));
    }

    public static Collection<BanEntry> getAll() {
        return Collections.unmodifiableCollection(BANNED.values());
    }

    public static void clearAllState() {
        BANNED.clear();
        dataFile = null;
    }

    /** Called on player join — notifies them if banned. */
    public static void checkOnJoin(ServerPlayer player) {
        getBanEntry(player.getUUID()).ifPresent(entry -> {
            player.sendSystemMessage(Component.literal(
                "§c§l[Superwars] You are banned from mod features.\n" +
                "§cReason: §f" + entry.reason() + "\n" +
                "§7Contact an admin to appeal."), false);
        });
    }

    private static void save() {
        if (dataFile == null) return;
        try {
            Files.createDirectories(dataFile.getParent());
            CompoundTag root = new CompoundTag();
            ListTag list = new ListTag();
            BANNED.values().forEach(e -> {
                CompoundTag entry = new CompoundTag();
                entry.putString("uuid", e.uuid().toString());
                entry.putString("name", e.playerName());
                entry.putString("reason", e.reason());
                entry.putLong("bannedAt", e.bannedAt());
                list.add(entry);
            });
            root.put("bans", list);
            net.minecraft.nbt.NbtIo.writeCompressed(root, dataFile);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[Superwars] Failed to save mod ban data: {}", e.getMessage());
        }
    }

    private static void load() {
        if (dataFile == null || !Files.exists(dataFile)) return;
        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(dataFile)))) {
            CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(dataFile, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            ListTag list = root.getList("bans").orElse(new net.minecraft.nbt.ListTag());
            for (int i = 0; i < list.size(); i++) {
                CompoundTag e = list.getCompound(i).orElse(new net.minecraft.nbt.CompoundTag());
                UUID uuid = UUID.fromString(e.getString("uuid").orElse(""));
                BANNED.put(uuid, new BanEntry(uuid, e.getString("name").orElse(""),
                    e.getString("reason").orElse(""), e.getLong("bannedAt").orElse(0L)));
            }
            SuperwarsMain.LOGGER.info("[Superwars] Loaded {} mod ban(s).", BANNED.size());
        } catch (Exception e) {
            SuperwarsMain.LOGGER.warn("[Superwars] Could not load mod ban data: {}", e.getMessage());
        }
    }
}
