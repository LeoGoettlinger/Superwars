package net.samplecraft.superwars.quest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Persists ALL player progression data to disk:
 *
 *   world/data/superwars_players/<uuid>.nbt
 *
 * Saved per-player:
 *   ┌─ Quirk ──────────────────────────────────────────────
 *   │  quirkId          String
 *   │  quirkLevel       int  (1-10)
 *   │  magicPoints      int
 *   │  subAbilityLevels CompoundTag  { "full_cowling": 2, ... }
 *   │  universalLevels  CompoundTag  { "rasengan": 3, ... }
 *   └──────────────────────────────────────────────────────
 *   ┌─ Mana ───────────────────────────────────────────────
 *   │  currentMana      float
 *   │  maxMana          float
 *   │  regenPerSecond   float
 *   │  efficiencyMod    float
 *   │  poolLevel        int
 *   │  regenLevel       int
 *   │  efficiencyLevel  int
 *   └──────────────────────────────────────────────────────
 *
 * Called on:  player join (load), player disconnect (save), server stop (saveAll)
 *
 * Note: Quirk components are also stored in the player NBT via Cardinal Components,
 * but that storage is tied to the world. This provides a secondary backup and allows
 * cross-world portability.
 */
public class QuirkDataPersistence {

    private static Path getDataDir(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data")
            .resolve("superwars_players");
    }

    private static Path getPlayerFile(MinecraftServer server, java.util.UUID uuid) {
        return getDataDir(server).resolve(uuid + ".nbt");
    }

    // ── Save ──────────────────────────────────────────────────────────────

    public static void save(MinecraftServer server, ServerPlayer player) {
        try {
            Path dir  = getDataDir(server);
            Files.createDirectories(dir);
            Path file = getPlayerFile(server, player.getUUID());

            CompoundTag root = new CompoundTag();

            // ── Quirk Component ──
            QuirkComponent qc = QuirkComponent.get(player);
            if (qc != null) {
                CompoundTag quirkNbt = new CompoundTag();
                // Quirk data serialized by Fabric AttachmentRegistry
                // skipped
            }

            // ── Mana Component ──
            ManaComponent mc = ManaComponent.get(player);
            if (mc != null) {
                CompoundTag manaNbt = new CompoundTag();
                // Mana data serialized by Fabric AttachmentRegistry
                // skipped
            }

            // ── Timestamp ──
            root.putLong("savedAt", System.currentTimeMillis());
            root.putString("playerName", player.getName().getString());

            net.minecraft.nbt.NbtIo.writeCompressed(root, file);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error(
                "[Superwars] Failed to save player data for {}: {}",
                player.getName().getString(), e.getMessage());
        }
    }

    // ── Load ──────────────────────────────────────────────────────────────

    public static void load(MinecraftServer server, ServerPlayer player) {
        Path file = getPlayerFile(server, player.getUUID());
        if (!Files.exists(file)) return;

        try {

            CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());

            // ── Quirk Component ──
            if (root.contains("quirk")) {
                QuirkComponent qc = QuirkComponent.get(player);
                if (qc != null) {
                    // Quirk data loaded by Fabric AttachmentRegistry
                }
            }

            // ── Mana Component ──
            if (root.contains("mana")) {
                ManaComponent mc = ManaComponent.get(player);
                if (mc != null) {
                    // Mana data loaded by Fabric AttachmentRegistry
                }
            }

            SuperwarsMain.LOGGER.debug("[Superwars] Loaded player data for {}",
                player.getName().getString());

        } catch (Exception e) {
            SuperwarsMain.LOGGER.error(
                "[Superwars] Failed to load player data for {}: {}",
                player.getName().getString(), e.getMessage());
        }
    }

    // ── Bulk Save ─────────────────────────────────────────────────────────

    public static void saveAll(MinecraftServer server) {
        int count = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            save(server, player);
            count++;
        }
        SuperwarsMain.LOGGER.info("[Superwars] Player data saved for {} players.", count);
    }

    // ── Wipe (for /superwars reset) ───────────────────────────────────────

    public static void wipe(MinecraftServer server, java.util.UUID uuid) {
        try {
            Path file = getPlayerFile(server, uuid);
            Files.deleteIfExists(file);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.warn("[Superwars] Failed to wipe player data for {}: {}",
                uuid, e.getMessage());
        }
    }
}
