package net.samplecraft.superwars.upgrade;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.ability.universal.UniversalAbility;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.registry.AbilityRegistry;
import net.samplecraft.superwars.admin.ModBanManager;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.permission.PermissionManager;
import net.samplecraft.superwars.permission.SuperwarsPermission;
import net.samplecraft.superwars.permission.UniversalAbilityPermissions;

/**
 * Handles all MP-spending upgrade requests from the client Quest Menu.
 */
public class UpgradeHandler {

    // ---- Mana Upgrades ----

    private static final int[] POOL_COSTS = {0, 60, 130, 250, 400, 600};
    private static final int[] REGEN_COSTS = {0, 80, 180, 350};
    private static final int[] EFFICIENCY_COSTS = {0, 150, 300, 500};

    public static void handleManaUpgrade(ServerPlayer player, String upgradeId) {
        if (!canUseUpgradeSystem(player)) return;
        QuirkComponent qc = QuirkComponent.get(player);
        ManaComponent  mc = ManaComponent.get(player);
        if (qc == null || mc == null) return;

        switch (upgradeId) {
            case "pool" -> {
                int nextLevel = mc.getPoolLevel() + 1;
                if (nextLevel > 5) { player.sendSystemMessage(Component.literal("§cMana Pool is at max level!")); return; }
                int cost = POOL_COSTS[nextLevel];
                boolean isFree = net.samplecraft.superwars.event.EventManager.areFreeUpgrades(); if (!isFree && !qc.spendMagicPoints(cost)) { sendNotEnoughMp(player, cost); return; } if (!isFree) { net.samplecraft.superwars.admin.MpTransactionLog.record(player.getUUID(), net.samplecraft.superwars.admin.MpTransactionLog.Source.UPGRADE_SPEND, -cost, qc.getMagicPoints(), "Upgrade"); net.samplecraft.superwars.stats.ServerStatsTracker.recordMpSpent(cost); }
                mc.applyPoolUpgrade(nextLevel);
                player.sendSystemMessage(Component.literal("§bMana Pool upgraded to Lv" + nextLevel + "! Max Mana: " + (int)mc.getMaxMana()));
            }
            case "regen" -> {
                int nextLevel = mc.getRegenLevel() + 1;
                if (nextLevel > 3) { player.sendSystemMessage(Component.literal("§cMana Regen is at max level!")); return; }
                int cost = REGEN_COSTS[nextLevel];
                boolean isFree = net.samplecraft.superwars.event.EventManager.areFreeUpgrades(); if (!isFree && !qc.spendMagicPoints(cost)) { sendNotEnoughMp(player, cost); return; } if (!isFree) { net.samplecraft.superwars.admin.MpTransactionLog.record(player.getUUID(), net.samplecraft.superwars.admin.MpTransactionLog.Source.UPGRADE_SPEND, -cost, qc.getMagicPoints(), "Upgrade"); net.samplecraft.superwars.stats.ServerStatsTracker.recordMpSpent(cost); }
                mc.applyRegenUpgrade(nextLevel);
                player.sendSystemMessage(Component.literal("§bMana Regen upgraded to Lv" + nextLevel + "! Regen: " + mc.getRegenPerSecond() + "/s"));
            }
            case "efficiency" -> {
                int nextLevel = mc.getEfficiencyLevel() + 1;
                if (nextLevel > 3) { player.sendSystemMessage(Component.literal("§cMana Efficiency is at max level!")); return; }
                int cost = EFFICIENCY_COSTS[nextLevel];
                boolean isFree = net.samplecraft.superwars.event.EventManager.areFreeUpgrades(); if (!isFree && !qc.spendMagicPoints(cost)) { sendNotEnoughMp(player, cost); return; } if (!isFree) { net.samplecraft.superwars.admin.MpTransactionLog.record(player.getUUID(), net.samplecraft.superwars.admin.MpTransactionLog.Source.UPGRADE_SPEND, -cost, qc.getMagicPoints(), "Upgrade"); net.samplecraft.superwars.stats.ServerStatsTracker.recordMpSpent(cost); }
                mc.applyEfficiencyUpgrade(nextLevel);
                player.sendSystemMessage(Component.literal("§bMana Efficiency upgraded to Lv" + nextLevel + "! Cost reduction: " + (int)(mc.getEfficiencyModifier()*100) + "%"));
            }
            default -> player.sendSystemMessage(Component.literal("§cUnknown mana upgrade: " + upgradeId));
        }
    }

    // ---- Quirk Level & Sub-Ability Upgrades ----

    public static void handleQuirkUpgrade(ServerPlayer player, String type) {
        if (!canUseUpgradeSystem(player)) return;
        QuirkComponent qc = QuirkComponent.get(player);
        if (qc == null) return;
        Quirk quirk = qc.getQuirk();
        if (quirk == null) { player.sendSystemMessage(Component.literal("§cNo Quirk assigned!")); return; }

        if ("level".equals(type)) {
            // Level up the Quirk
            int currentLevel = qc.getQuirkLevel();
            if (currentLevel >= 10) { player.sendSystemMessage(Component.literal("§cQuirk is already at max level!")); return; }
            int cost = quirk.getLevelUpCost(currentLevel);
            boolean isFree = net.samplecraft.superwars.event.EventManager.areFreeUpgrades(); if (!isFree && !qc.spendMagicPoints(cost)) { sendNotEnoughMp(player, cost); return; } if (!isFree) { net.samplecraft.superwars.admin.MpTransactionLog.record(player.getUUID(), net.samplecraft.superwars.admin.MpTransactionLog.Source.UPGRADE_SPEND, -cost, qc.getMagicPoints(), "Upgrade"); net.samplecraft.superwars.stats.ServerStatsTracker.recordMpSpent(cost); }
            qc.setQuirkLevel(currentLevel + 1);
            int newLevel = qc.getQuirkLevel();
            // Refresh passive (some passives scale with level)
            quirk.removePassive(player, qc);
            quirk.applyPassive(player, qc);
            player.sendSystemMessage(Component.literal("§e" + quirk.getDisplayName() + " §aupgraded to §eLv" + newLevel + "§a!"));
            // Grant advancement at level 10
            if (newLevel == 10) {
                net.samplecraft.superwars.util.AdvancementUtil.grant(player, "quirk_mastery");
                player.sendSystemMessage(Component.literal("§6✦ QUIRK MASTERY ACHIEVED! You have reached Level 10! ✦"));
                net.samplecraft.superwars.util.SoundUtil.questComplete(player);
            }
        } else {
            // Sub-ability upgrade — type is the sub-ability ID
            SubAbility sa = quirk.getSubAbilities().stream()
                .filter(s -> s.getId().equals(type)).findFirst().orElse(null);
            if (sa == null) { player.sendSystemMessage(Component.literal("§cSub-ability not found: " + type)); return; }

            int currentSubLevel = qc.getSubAbilityLevel(type);
            int quirkLevel = qc.getQuirkLevel();

            if (quirkLevel < sa.getRequiredLevel()) {
                player.sendSystemMessage(Component.literal("§cRequires Quirk Level " + sa.getRequiredLevel() + " to unlock!"));
                return;
            }
            if (currentSubLevel >= 3) { player.sendSystemMessage(Component.literal("§cSub-ability is at max upgrade!")); return; }

            int nextSubLevel = currentSubLevel + 1;
            int cost = sa.getMpUpgradeCost(nextSubLevel);
            boolean isFree = net.samplecraft.superwars.event.EventManager.areFreeUpgrades(); if (!isFree && !qc.spendMagicPoints(cost)) { sendNotEnoughMp(player, cost); return; } if (!isFree) { net.samplecraft.superwars.admin.MpTransactionLog.record(player.getUUID(), net.samplecraft.superwars.admin.MpTransactionLog.Source.UPGRADE_SPEND, -cost, qc.getMagicPoints(), "Upgrade"); net.samplecraft.superwars.stats.ServerStatsTracker.recordMpSpent(cost); }
            qc.setSubAbilityLevel(type, nextSubLevel);
            player.sendSystemMessage(Component.literal("§e" + sa.getDisplayName() + " §aupgraded to §eLv" + nextSubLevel + "§a!"));
        }
    }

    // ---- Universal Ability Upgrades ----

    public static void handleUniversalUpgrade(ServerPlayer player, String abilityId) {
        if (!canUseUpgradeSystem(player)) return;
        if (!ConfigManager.getFeatures().universalAbilitiesEnabled) {
            player.sendSystemMessage(Component.literal("§cUniversal Abilities are disabled on this server."));
            return;
        }
        String abilityPermission = UniversalAbilityPermissions.nodeFor(abilityId);
        if (abilityPermission == null || !PermissionManager.has(player, abilityPermission)) {
            player.sendSystemMessage(Component.literal("§cYou don't have permission to unlock this Universal Ability."));
            return;
        }
        QuirkComponent qc = QuirkComponent.get(player);
        if (qc == null) return;

        UniversalAbility ability = AbilityRegistry.get(abilityId);
        if (ability == null) { player.sendSystemMessage(Component.literal("§cUnknown ability: " + abilityId)); return; }

        int currentLevel = qc.getUniversalAbilityLevel(abilityId);

        // Unlock (level 0 → 1)
        if (currentLevel == 0) {
            // Check prerequisites (20 quests + one UA at level 3 for Domain Expansions)
            if (abilityId.equals("infinite_void") || abilityId.equals("malevolent_shrine")) {
                long completedQuests = net.samplecraft.superwars.quest.QuestManager
                    .getPlayerQuests(player).stream().filter(q -> q.isComplete()).count();
                if (completedQuests < 20) {
                    player.sendSystemMessage(Component.literal("§cRequires 20 completed quests to unlock!")); return;
                }
                boolean hasUALevel3 = AbilityRegistry.getAllIds().stream()
                    .filter(id -> !id.equals(abilityId))
                    .anyMatch(id -> qc.getUniversalAbilityLevel(id) >= 3);
                if (!hasUALevel3) {
                    player.sendSystemMessage(Component.literal("§cRequires one Universal Ability at Level 3 first!")); return;
                }
            }
            int cost = ability.getUnlockCost();
            boolean isFree = net.samplecraft.superwars.event.EventManager.areFreeUpgrades(); if (!isFree && !qc.spendMagicPoints(cost)) { sendNotEnoughMp(player, cost); return; } if (!isFree) { net.samplecraft.superwars.admin.MpTransactionLog.record(player.getUUID(), net.samplecraft.superwars.admin.MpTransactionLog.Source.UPGRADE_SPEND, -cost, qc.getMagicPoints(), "Upgrade"); net.samplecraft.superwars.stats.ServerStatsTracker.recordMpSpent(cost); }
            qc.setUniversalAbilityLevel(abilityId, 1);
            player.sendSystemMessage(Component.literal("§d" + ability.getDisplayName() + " §aunlocked!"));
            return;
        }

        // Upgrade
        if (currentLevel >= ability.getMaxLevel()) {
            player.sendSystemMessage(Component.literal("§c" + ability.getDisplayName() + " is at max level!")); return;
        }
        int nextLevel = currentLevel + 1;
        int cost = ability.getMpUpgradeCost(nextLevel);
        boolean isFree = net.samplecraft.superwars.event.EventManager.areFreeUpgrades(); if (!isFree && !qc.spendMagicPoints(cost)) { sendNotEnoughMp(player, cost); return; } if (!isFree) { net.samplecraft.superwars.admin.MpTransactionLog.record(player.getUUID(), net.samplecraft.superwars.admin.MpTransactionLog.Source.UPGRADE_SPEND, -cost, qc.getMagicPoints(), "Upgrade"); net.samplecraft.superwars.stats.ServerStatsTracker.recordMpSpent(cost); }
        qc.setUniversalAbilityLevel(abilityId, nextLevel);
        player.sendSystemMessage(Component.literal("§d" + ability.getDisplayName() + " §aupgraded to §dLv" + nextLevel + "§a!"));
    }

    private static boolean canUseUpgradeSystem(ServerPlayer player) {
        if (ModBanManager.isBanned(player.getUUID())) {
            player.sendSystemMessage(Component.literal("§c[Superwars] You are banned from using mod features."));
            return false;
        }
        if (!ConfigManager.getFeatures().upgradeSystemEnabled) {
            player.sendSystemMessage(Component.literal("§cThe upgrade system is disabled on this server."));
            return false;
        }
        if (!PermissionManager.has(player, SuperwarsPermission.UPGRADES)) {
            player.sendSystemMessage(Component.literal("§cYou don't have permission to spend Magic Points on upgrades."));
            return false;
        }
        return true;
    }

    private static void sendNotEnoughMp(ServerPlayer player, int needed) {
        QuirkComponent qc = QuirkComponent.get(player);
        int current = qc != null ? qc.getMagicPoints() : 0;
        player.sendSystemMessage(Component.literal("§cNot enough Magic Points! Need §f" + needed + "§c, have §f" + current + "§c."));
    }
}
