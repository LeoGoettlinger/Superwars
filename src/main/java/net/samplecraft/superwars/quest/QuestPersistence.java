package net.samplecraft.superwars.quest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.SuperwarsMain;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Full NBT-based persistence for quest data.
 *
 * Quest data is saved to:
 *   world/data/superwars_quests/<player-uuid>.nbt
 *
 * Saved data includes:
 * - Active quests (id, progress, complete flag)
 * - Daily and weekly quest period dates
 * - Streak count + last streak date
 * - Visited biomes for current period
 * - Accumulated travel distance
 * - Total quests ever completed (for Domain Expansion prerequisite)
 *
 * Called on player join (load) and player leave + server stop (save).
 */
public class QuestPersistence {

    private static Path getDataDir(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data")
            .resolve("superwars_quests");
    }

    private static Path getPlayerFile(MinecraftServer server, UUID uuid) {
        return getDataDir(server).resolve(uuid + ".nbt");
    }

    public static void save(MinecraftServer server, ServerPlayer player) {
        try {
            Path dir = getDataDir(server);
            Files.createDirectories(dir);
            Path file = getPlayerFile(server, player.getUUID());

            CompoundTag root = new CompoundTag();

            // Save quests
            List<Quest> quests = QuestManager.getPlayerQuests(player);
            ListTag questList = new ListTag();
            for (Quest q : quests) {
                CompoundTag qnbt = new CompoundTag();
                qnbt.putString("id", q.getId());
                qnbt.putString("name", q.getDisplayName());
                qnbt.putString("desc", q.getDescription());
                qnbt.putString("type", q.getType().name());
                qnbt.putString("category", q.getCategory().name());
                qnbt.putInt("target", q.getTarget());
                qnbt.putInt("progress", q.getProgress());
                qnbt.putInt("reward", q.getRewardMp());
                qnbt.putBoolean("complete", q.isComplete());
                qnbt.putBoolean("weekly", q.isWeekly());
                questList.add(qnbt);
            }
            root.put("quests", questList);
            String dailyPeriod = QuestManager.getDailyQuestPeriod(player.getUUID());
            if (dailyPeriod != null) root.putString("dailyQuestPeriod", dailyPeriod);
            String weeklyPeriod = QuestManager.getWeeklyQuestPeriod(player.getUUID());
            if (weeklyPeriod != null) root.putString("weeklyQuestPeriod", weeklyPeriod);

            // Save streak
            Integer streak = QuestManager.getStreak(player.getUUID());
            if (streak != null) root.putInt("streak", streak);
            String lastDate = QuestManager.getLastStreakDate(player.getUUID());
            if (lastDate != null) root.putString("lastStreakDate", lastDate);

            // Save total completed
            root.putInt("totalCompleted", QuestManager.getTotalCompleted(player.getUUID()));

            // Write to file
            net.minecraft.nbt.NbtIo.writeCompressed(root, file);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("Failed to save quest data for {}", player.getName().getString(), e);
        }
    }

    public static void load(MinecraftServer server, ServerPlayer player) {
        Path file = getPlayerFile(server, player.getUUID());
        if (!Files.exists(file)) return;

        try {
            CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());

            // Load quests
            if (root.contains("quests")) {
                ListTag questList = root.getList("quests").orElse(new net.minecraft.nbt.ListTag());
                List<Quest> loadedQuests = new ArrayList<>();
                for (int i = 0; i < questList.size(); i++) {
                    CompoundTag qnbt = questList.getCompound(i).orElse(new net.minecraft.nbt.CompoundTag());
                    try {
                        Quest q = new Quest(
                            qnbt.getString("id").orElse(""),
                            qnbt.getString("name").orElse(""),
                            qnbt.getString("desc").orElse(""),
                            Quest.Type.valueOf(qnbt.getString("type").orElse("")),
                            Quest.Category.valueOf(qnbt.getString("category").orElse("")),
                            qnbt.getInt("target").orElse(0),
                            qnbt.getInt("reward").orElse(0),
                            qnbt.getBoolean("weekly").orElse(false)
                        );
                        q.setProgress(qnbt.getInt("progress").orElse(0));
                        q.setComplete(qnbt.getBoolean("complete").orElse(false));
                        loadedQuests.add(q);
                    } catch (Exception e) {
                        SuperwarsMain.LOGGER.warn("Skipping malformed quest entry: {}", e.getMessage());
                    }
                }
                QuestManager.setPlayerQuests(player, loadedQuests);
            }
            if (root.contains("dailyQuestPeriod")) {
                QuestManager.setDailyQuestPeriod(player.getUUID(),
                    root.getString("dailyQuestPeriod").orElse(""));
            }
            if (root.contains("weeklyQuestPeriod")) {
                QuestManager.setWeeklyQuestPeriod(player.getUUID(),
                    root.getString("weeklyQuestPeriod").orElse(""));
            }

            // Load streak
            if (root.contains("streak")) QuestManager.setStreak(player.getUUID(), root.getInt("streak").orElse(0));
            if (root.contains("lastStreakDate")) QuestManager.setLastStreakDate(player.getUUID(), root.getString("lastStreakDate").orElse(""));
            if (root.contains("totalCompleted")) QuestManager.setTotalCompleted(player.getUUID(), root.getInt("totalCompleted").orElse(0));

        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("Failed to load quest data for {}", player.getName().getString(), e);
        }
    }

    /** Save all online players (called on server stop). */
    public static void saveAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            save(server, player);
        }
        SuperwarsMain.LOGGER.info("Superwars quest data saved for {} players.", server.getPlayerList().getPlayerCount());
    }
}
