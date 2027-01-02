package net.samplecraft.superwars.quest;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.network.SuperwarsNetwork;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages quest assignment, progress tracking, and daily/weekly refresh.
 */
public class QuestManager {

    // player UUID → their active quests
    private static final Map<UUID, List<Quest>> PLAYER_QUESTS = new ConcurrentHashMap<>();
    // player UUID → streak count
    private static final Map<UUID, Integer> STREAK = new ConcurrentHashMap<>();
    // player UUID → last daily completion date (as ISO string for persistence)
    private static final Map<UUID, LocalDate> LAST_STREAK_DATE = new ConcurrentHashMap<>();
    // total quests completed ever (for Domain Expansion prerequisite)
    private static final Map<UUID, Integer> TOTAL_COMPLETED = new ConcurrentHashMap<>();

    private static MinecraftServer SERVER;
    private static LocalDateTime lastDailyReset = null;
    private static LocalDateTime lastWeeklyReset = null;

    public static void onServerStart(MinecraftServer server) {
        SERVER = server;
        lastDailyReset  = LocalDateTime.now(ZoneOffset.UTC);
        lastWeeklyReset = LocalDateTime.now(ZoneOffset.UTC);
    }

    /** Check if a refresh is due (called every 60s). */
    public static void checkRefresh(MinecraftServer server) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        SuperwarsConfig cfg = SuperwarsConfig.get();

        // Parse daily reset time
        try {
            LocalTime resetTime = LocalTime.parse(cfg.dailyResetTimeUtc);
            LocalDateTime dailyResetAt = QuestRefreshPolicy.dailyResetAt(now.toLocalDate(), resetTime);
            if (QuestRefreshPolicy.isDue(now, lastDailyReset, dailyResetAt)) {
                refreshDaily(server);
                lastDailyReset = dailyResetAt;
            }

            // Refresh against the most recent scheduled boundary, even if the tick misses its minute.
            DayOfWeek weeklyResetDay = DayOfWeek.valueOf(cfg.weeklyResetDay);
            LocalDateTime weeklyResetAt = QuestRefreshPolicy.latestWeeklyResetAt(
                now.toLocalDate(), weeklyResetDay, resetTime);
            if (QuestRefreshPolicy.isDue(now, lastWeeklyReset, weeklyResetAt)) {
                refreshWeekly(server);
                lastWeeklyReset = weeklyResetAt;
            }
        } catch (Exception e) {
            // Parsing error — skip
        }
    }

    private static void refreshDaily(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            List<Quest> quests = PLAYER_QUESTS.get(player.getUUID());
            if (quests != null) {
                // Remove daily quests, keep weekly
                quests.removeIf(q -> !q.isWeekly());
            }
            // Assign new daily quests
            assignDailyQuests(player);
            player.sendSystemMessage(Component.literal("§6Daily quests have refreshed! Check /quests"));
        }
    }

    private static void refreshWeekly(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            List<Quest> quests = PLAYER_QUESTS.get(player.getUUID());
            if (quests != null) quests.removeIf(Quest::isWeekly);
            assignWeeklyQuests(player);
            player.sendSystemMessage(Component.literal("§5Weekly quests have refreshed! Check /quests"));
        }
    }

    /** Get or create quests for a player. */
    public static List<Quest> getPlayerQuests(ServerPlayer player) {
        return PLAYER_QUESTS.computeIfAbsent(player.getUUID(), uuid -> {
            List<Quest> list = new ArrayList<>();
            list.addAll(generateDailyQuests(SuperwarsConfig.get().dailyQuestCount));
            list.addAll(generateWeeklyQuests(SuperwarsConfig.get().weeklyQuestCount));
            return list;
        });
    }

    public static void assignDailyQuests(ServerPlayer player) {
        List<Quest> quests = PLAYER_QUESTS.computeIfAbsent(player.getUUID(), uuid -> new ArrayList<>());
        quests.addAll(generateDailyQuests(SuperwarsConfig.get().dailyQuestCount));
    }

    public static void assignWeeklyQuests(ServerPlayer player) {
        List<Quest> quests = PLAYER_QUESTS.computeIfAbsent(player.getUUID(), uuid -> new ArrayList<>());
        quests.addAll(generateWeeklyQuests(SuperwarsConfig.get().weeklyQuestCount));
    }

    /** Mark a quest type complete for a player and reward MP. */
    public static void progressQuest(ServerPlayer player, Quest.Type type, int amount) {
        applyQuestProgress(player, type, amount, true);
    }

    /** Apply shared party progress without recursively rebroadcasting the same credit. */
    public static void progressSharedQuest(ServerPlayer player, Quest.Type type, int amount) {
        applyQuestProgress(player, type, amount, false);
    }

    private static void applyQuestProgress(ServerPlayer player, Quest.Type type, int amount,
                                           boolean shareCompletedQuest) {
        if (net.samplecraft.superwars.admin.ModBanManager.isBanned(player.getUUID())) return;
        List<Quest> quests = PLAYER_QUESTS.get(player.getUUID());
        if (quests == null) return;

        for (Quest q : quests) {
            if (q.getType() == type && !q.isComplete()) {
                boolean completed = q.addProgress(amount);
                if (completed) {
                    onQuestComplete(player, q, shareCompletedQuest);
                }
                break; // progress only the first matching active quest
            }
        }
    }

    private static void onQuestComplete(ServerPlayer player, Quest quest, boolean shareCompletedQuest) {
        TOTAL_COMPLETED.merge(player.getUUID(), 1, Integer::sum);
        // Only original gameplay credit fans out; party-shared credit must not recurse.
        if (shareCompletedQuest
                && ((net.minecraft.server.level.ServerLevel) player.level()).getServer() != null) {
            net.samplecraft.superwars.party.PartyManager.shareQuestCredit(
                player, quest.getType(), 1, ((net.minecraft.server.level.ServerLevel) player.level()).getServer());
        }
        // Base reward × event multiplier (double_mp, triple_mp events)
        int baseReward = (int)(quest.getRewardMp() * net.samplecraft.superwars.event.EventManager.getMpMultiplier());
        // Apply party bonus (+15% per extra member)
        int reward = net.samplecraft.superwars.party.PartyManager.applyPartyBonus(player, baseReward);
        QuirkComponent qc = QuirkComponent.get(player);
        if (qc != null) {
            qc.addMagicPoints(reward);
            // Log transaction (in-memory + DB)
            net.samplecraft.superwars.admin.MpTransactionLog.record(
                player.getUUID(),
                net.samplecraft.superwars.admin.MpTransactionLog.Source.QUEST,
                reward, qc.getMagicPoints(), quest.getDisplayName());
            net.samplecraft.superwars.database.MpTransactionTable.record(
                player.getStringUUID(),
                net.samplecraft.superwars.admin.MpTransactionLog.Source.QUEST,
                reward, qc.getMagicPoints(), quest.getDisplayName());
            // PlayerStats DB update
            net.samplecraft.superwars.stats.PlayerStatsManager.onQuestComplete(
                player.getUUID(), quest.getId(), quest.getDisplayName(), reward, quest.isWeekly());
        }

        // Party bonus display
        boolean hasPartyBonus = reward > baseReward;
        String partyTag = hasPartyBonus ? " §6[Party +" + (reward - baseReward) + " MP]" : "";

        player.sendSystemMessage(Component.literal(
            "§a✔ Quest Complete: §f" + quest.getDisplayName() + " §a(+" + reward + " MP)"), false);

        // Check streak
        checkStreakBonus(player);

        // Update client
        SuperwarsNetwork.syncQuirkToClient(player);
    }

    private static void checkStreakBonus(ServerPlayer player) {
        List<Quest> quests = PLAYER_QUESTS.get(player.getUUID());
        if (quests == null) return;

        if (!QuestStreakProgress.allDailyQuestsComplete(quests)) return;

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate last = LAST_STREAK_DATE.get(player.getUUID());

        QuestStreakProgress.Advance advance = QuestStreakProgress.advance(
            STREAK.getOrDefault(player.getUUID(), 0), last, today);
        if (advance.advanced()) {
            LAST_STREAK_DATE.put(player.getUUID(), today);
            int streak = advance.streak();
            STREAK.put(player.getUUID(), streak);

            if (streak >= SuperwarsConfig.get().streakRequiredDays) {
                int bonus = SuperwarsConfig.get().streakBonusMp;
                QuirkComponent qc = QuirkComponent.get(player);
                if (qc != null) qc.addMagicPoints(bonus);
                player.sendSystemMessage(Component.literal("§6⭐ " + streak + "-day streak bonus! §f+" + bonus + " MP"));
                // Reset streak after bonus
                STREAK.put(player.getUUID(), 0);
            } else {
                player.sendSystemMessage(Component.literal("§e⭐ Streak: " + streak + " day(s). Keep going for the bonus!"));
            }
        }
    }

    /** Get a player's active quest list (read-only mirror for packet). */
    public static List<Quest> getPlayerQuestsDirect(ServerPlayer player) {
        return PLAYER_QUESTS.getOrDefault(player.getUUID(), Collections.emptyList());
    }

    /** Directly set quest list (used by persistence load). */
    public static void setPlayerQuests(ServerPlayer player, List<Quest> quests) {
        PLAYER_QUESTS.put(player.getUUID(), quests);
    }

    // Streak & persistence accessors
    public static Integer getStreak(UUID uuid) { return STREAK.get(uuid); }
    public static void setStreak(UUID uuid, int value) { STREAK.put(uuid, value); }
    public static String getLastStreakDate(UUID uuid) {
        LocalDate d = LAST_STREAK_DATE.get(uuid);
        return d != null ? d.toString() : null;
    }
    public static void setLastStreakDate(UUID uuid, String dateStr) {
        try { LAST_STREAK_DATE.put(uuid, LocalDate.parse(dateStr)); } catch (Exception ignored) {}
    }
    public static int getTotalCompleted(UUID uuid) { return TOTAL_COMPLETED.getOrDefault(uuid, 0); }
    public static void setTotalCompleted(UUID uuid, int value) { TOTAL_COMPLETED.put(uuid, value); }

    /** Clear all in-memory state (called on server stop for singleplayer session isolation). */
    public static void clearAllState() {
        PLAYER_QUESTS.clear();
        STREAK.clear();
        LAST_STREAK_DATE.clear();
        TOTAL_COMPLETED.clear();
        SERVER = null;
        lastDailyReset = null;
        lastWeeklyReset = null;
    }

    public static void resetDailyQuests(ServerPlayer player) {
        List<Quest> quests = PLAYER_QUESTS.get(player.getUUID());
        if (quests != null) quests.removeIf(q -> !q.isWeekly());
        assignDailyQuests(player);
    }

    // ---- Quest generation ----

    private static final Random RANDOM = new Random();

    private static List<Quest> generateDailyQuests(int count) {
        List<Quest> pool = getAllDailyQuestTemplates();
        Collections.shuffle(pool, RANDOM);
        return new ArrayList<>(pool.subList(0, Math.min(count, pool.size())));
    }

    private static List<Quest> generateWeeklyQuests(int count) {
        List<Quest> pool = getAllWeeklyQuestTemplates();
        Collections.shuffle(pool, RANDOM);
        return new ArrayList<>(pool.subList(0, Math.min(count, pool.size())));
    }

    private static List<Quest> getAllDailyQuestTemplates() {
        List<Quest> templates = new ArrayList<>();

        // Combat
        templates.add(new Quest("quirk_damage_20","Deal Quirk Damage 20 Times","Activate your Quirk's primary ability 20 times in combat.",
            Quest.Type.DEAL_QUIRK_DAMAGE, Quest.Category.COMBAT, 20, 40, false));
        templates.add(new Quest("kill_mobs_10","Defeat 10 Mobs with Your Quirk","Defeat 10 hostile mobs using only your Quirk.",
            Quest.Type.KILL_MOBS_WITH_QUIRK, Quest.Category.COMBAT, 10, 35, false));
        templates.add(new Quest("use_sub_3","Use 3 Sub-Abilities in Combat","Activate 3 different sub-abilities in one combat session.",
            Quest.Type.USE_SUB_ABILITIES, Quest.Category.COMBAT, 3, 30, false));

        // Exploration
        templates.add(new Quest("travel_2000","Travel 2000 Blocks","Travel 2000 blocks from your spawn point.",
            Quest.Type.TRAVEL_BLOCKS, Quest.Category.EXPLORATION, 2000, 25, false));
        templates.add(new Quest("visit_biomes_3","Visit 3 Biomes","Visit 3 different biomes in one session.",
            Quest.Type.VISIT_BIOMES, Quest.Category.EXPLORATION, 3, 25, false));
        templates.add(new Quest("underground_quirk","Underground Quirk Use","Use your Quirk's primary ability at Y-level below 30.",
            Quest.Type.USE_QUIRK_UNDERGROUND, Quest.Category.EXPLORATION, 1, 20, false));

        // Farming
        templates.add(new Quest("mine_iron_64","Mine 64 Iron Ore","Mine 64 iron ore blocks.",
            Quest.Type.MINE_IRON, Quest.Category.FARMING, 64, 20, false));
        templates.add(new Quest("harvest_crops_32","Harvest 32 Crops","Harvest 32 crop blocks.",
            Quest.Type.HARVEST_CROPS, Quest.Category.FARMING, 32, 15, false));
        templates.add(new Quest("craft_items_10","Craft 10 Items","Craft 10 items using the crafting table.",
            Quest.Type.CRAFT_ITEMS, Quest.Category.FARMING, 10, 15, false));
        templates.add(new Quest("smelt_items_20","Smelt 20 Items","Smelt 20 items in a furnace.",
            Quest.Type.SMELT_ITEMS, Quest.Category.FARMING, 20, 15, false));

        // Social
        templates.add(new Quest("trade_player","Trade with a Player","Trade items with another player.",
            Quest.Type.TRADE_PLAYER, Quest.Category.SOCIAL, 1, 25, false));

        return templates;
    }

    private static List<Quest> getAllWeeklyQuestTemplates() {
        List<Quest> templates = new ArrayList<>();

        templates.add(new Quest("weekly_elder_guardian","Defeat the Elder Guardian",
            "Defeat an Elder Guardian using your Quirk.",
            Quest.Type.KILL_ELDER_GUARDIAN, Quest.Category.BOSS, 1, 100, true));

        templates.add(new Quest("weekly_survive_raid","Survive a Raid",
            "Survive a full Raid while using your Quirk abilities.",
            Quest.Type.SURVIVE_RAID, Quest.Category.BOSS, 1, 120, true));

        templates.add(new Quest("weekly_warden","Defeat a Warden",
            "Defeat a Warden using only your Quirk's primary attack.",
            Quest.Type.DEFEAT_WARDEN, Quest.Category.BOSS, 1, 150, true));

        templates.add(new Quest("weekly_high_altitude","Reach High Altitude",
            "Reach Y-level above 180.",
            Quest.Type.REACH_HIGH_ALTITUDE, Quest.Category.EXPLORATION, 1, 80, true));

        return templates;
    }
}
