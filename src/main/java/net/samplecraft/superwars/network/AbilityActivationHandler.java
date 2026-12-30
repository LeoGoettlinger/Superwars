package net.samplecraft.superwars.network;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.ability.universal.UniversalAbility;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.permission.UniversalAbilityPermissions;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.quirk.base.SubAbilityCooldownPolicy;
import net.samplecraft.superwars.quirk.impl.ErasureQuirk;
import net.samplecraft.superwars.registry.AbilityRegistry;

import java.util.List;
import java.util.OptionalInt;

/**
 * Handles all ability activations triggered by client keybinds.
 * Called on server thread.
 */
public class AbilityActivationHandler {

    /** Processes a key edge using only the server's own tick counter. */
    public static void handleInput(ServerPlayer player, String abilityType, boolean pressed, int serverTick) {
        if (pressed) {
            AbilityChargeTracker.start(player.getUUID(), abilityType, serverTick);
            return;
        }
        OptionalInt held = AbilityChargeTracker.finish(player.getUUID(), abilityType, serverTick);
        held.ifPresent(ticks -> handle(player, abilityType, ticks));
    }

    /**
     * @param abilityType "primary", "sub0"-"sub3", "ua0"-"ua4"
     * @param held        server-observed ticks key was held (0 = tap)
     */
    private static void handle(ServerPlayer player, String abilityType, int held) {
        QuirkComponent component = QuirkComponent.get(player);
        if (component == null) return;

        // Check if Quirk is erased (Aizawa)
        if (ErasureQuirk.isErased(player.getUUID())) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cYour Quirk is erased!"));
            return;
        }

        // Check mod ban
        if (net.samplecraft.superwars.admin.ModBanManager.isBanned(player.getUUID())) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c[Superwars] You are banned from using mod features."));
            return;
        }

        // Check base use permission (superwars.use)
        if (!net.samplecraft.superwars.permission.PermissionManager.has(player,
                net.samplecraft.superwars.permission.SuperwarsPermission.USE)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c[Superwars] You don't have permission to use Quirk abilities."));
            return;
        }

        // Check Quirk lock (primary + sub-abilities only, not universal)
        boolean isQuirkAbility = abilityType.equals("primary") || abilityType.startsWith("sub");
        if (isQuirkAbility && net.samplecraft.superwars.admin.QuirkLockManager.isLocked(player.getUUID())) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§c🔒 Your Quirk is locked by an admin.\n§7Reason: §f" +
                net.samplecraft.superwars.admin.QuirkLockManager.getLockReason(player.getUUID())), true);
            return;
        }

        // Sub-abilities use their own server-enforced cooldowns instead of the global cooldown.
        boolean isSubAbility = abilityType.startsWith("sub");
        if (!isSubAbility && net.samplecraft.superwars.util.GlobalCooldown.isOnGcd(player.getUUID())) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§8[GCD] §7Please wait " +
                net.samplecraft.superwars.util.GlobalCooldown.getRemaining(player.getUUID()) / 20f +
                "s..."), true);
            return;
        }

        switch (abilityType) {
            case "primary" -> activatePrimary(player, component, held);
            case "sub0"    -> activateSubAbility(player, component, 0, held);
            case "sub1"    -> activateSubAbility(player, component, 1, held);
            case "sub2"    -> activateSubAbility(player, component, 2, held);
            case "sub3"    -> activateSubAbility(player, component, 3, held);
            case "ua0"     -> activateUniversalAbility(player, component, RasenganId(), held);
            case "ua1"     -> activateUniversalAbility(player, component, ChidoriId(), held);
            case "ua2"     -> activateUniversalAbility(player, component, ShadowCloneId(), held);
            case "ua3"     -> activateUniversalAbility(player, component, InfiniteVoidId(), held);
            case "ua4"     -> activateUniversalAbility(player, component, MalevolentShrineId(), held);
        }
    }

    private static void activatePrimary(ServerPlayer player, QuirkComponent component, int held) {
        Quirk quirk = component.getQuirk();
        if (quirk == null) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§7You have no Quirk assigned."));
            return;
        }
        boolean success = quirk.activate(player, component, held);
        if (success) {
            net.samplecraft.superwars.util.GlobalCooldown.trigger(player.getUUID());
            net.samplecraft.superwars.stats.PlayerStatsManager.onAbilityUsed(player.getUUID(), "primary");
            // First-use advancement
            net.samplecraft.superwars.util.AdvancementUtil.grant(player, "first_activation");
            // Quirk damage quest progress
            net.samplecraft.superwars.quest.QuestManager.progressQuest(player,
                net.samplecraft.superwars.quest.Quest.Type.DEAL_QUIRK_DAMAGE, 1);
            // Underground quest
            if (player.getY() < 30) {
                net.samplecraft.superwars.quest.QuestManager.progressQuest(player,
                    net.samplecraft.superwars.quest.Quest.Type.USE_QUIRK_UNDERGROUND, 1);
            }
        }
    }

    private static void activateSubAbility(ServerPlayer player, QuirkComponent component, int slot, int held) {
        Quirk quirk = component.getQuirk();
        if (quirk == null) return;

        List<SubAbility> available = component.getAvailableSubAbilities();
        // Filter to the correct slot
        for (SubAbility sa : available) {
            if (sa.getSlotIndex() == slot) {
                int upgradeLevel = component.getSubAbilityLevel(sa.getId());
                if (upgradeLevel < 1 || upgradeLevel > 3) {
                    player.sendSystemMessage(Component.literal("§c" + sa.getDisplayName() + " is locked!"));
                    return;
                }

                String cooldownKey = "sub_" + sa.getId();
                String toggleKey = sa.getToggleKey();
                boolean isToggle = toggleKey != null;
                boolean wasActive = isToggle && component.isToggleActive(toggleKey);
                int cooldownBefore = component.getCooldownTicks(cooldownKey);
                SubAbilityCooldownPolicy.Result result = SubAbilityCooldownPolicy.activate(
                    cooldownBefore, isToggle, wasActive, sa.getCooldownTicks(upgradeLevel),
                    () -> sa.activate(player, component, upgradeLevel, held),
                    () -> component.getCooldownTicks(cooldownKey),
                    () -> sa.startActivationCooldown(component, upgradeLevel));
                if (result == SubAbilityCooldownPolicy.Result.COOLDOWN) {
                    player.sendSystemMessage(Component.literal("§c" + sa.getDisplayName()
                        + " on cooldown! (" + (cooldownBefore / 20f) + "s)"));
                }
                return;
            }
        }
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§7No sub-ability in slot " + (slot + 1)));
    }

    private static void activateUniversalAbility(ServerPlayer player, QuirkComponent component,
                                                  String abilityId, int held) {
        if (!net.samplecraft.superwars.config.ConfigManager.getFeatures().universalAbilitiesEnabled) {
            player.sendSystemMessage(Component.literal("§cUniversal Abilities are disabled on this server."));
            return;
        }
        String permission = UniversalAbilityPermissions.nodeFor(abilityId);
        if (permission == null || !net.samplecraft.superwars.permission.PermissionManager.has(player, permission)) {
            player.sendSystemMessage(Component.literal("§cYou don't have permission to use this Universal Ability."));
            return;
        }
        UniversalAbility ability = AbilityRegistry.get(abilityId);
        if (ability == null) return;

        int level = component.getUniversalAbilityLevel(abilityId);
        if (level < 1) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c" + ability.getDisplayName() + " is not unlocked!"));
            return;
        }
        if (level > ability.getMaxLevel()) {
            player.sendSystemMessage(Component.literal("§cInvalid upgrade level for " + ability.getDisplayName() + "."));
            return;
        }
        boolean success = ability.activate(player, component, level, held);
        if (success) {
            net.samplecraft.superwars.stats.PlayerStatsManager.onAbilityUsed(player.getUUID(), abilityId);
            // Domain Expansion advancement + stats
            if (abilityId.equals(InfiniteVoidId()) || abilityId.equals(MalevolentShrineId())) {
                net.samplecraft.superwars.util.AdvancementUtil.grant(player, "domain_expansion");
                net.samplecraft.superwars.stats.PlayerStatsManager.onDomainExpansion(player.getUUID());
            }
            // Universal ability use quest
            net.samplecraft.superwars.quest.QuestManager.progressQuest(player,
                net.samplecraft.superwars.quest.Quest.Type.HIT_PLAYER_WITH_UA, 1);
        }
    }

    // Constant ID accessors (avoids string literals scattered everywhere)
    private static String RasenganId()        { return net.samplecraft.superwars.ability.universal.RasenganAbility.ID; }
    private static String ChidoriId()         { return net.samplecraft.superwars.ability.universal.ChidoriAbility.ID; }
    private static String ShadowCloneId()     { return net.samplecraft.superwars.ability.universal.ShadowCloneAbility.ID; }
    private static String InfiniteVoidId()    { return net.samplecraft.superwars.ability.universal.InfiniteVoidAbility.ID; }
    private static String MalevolentShrineId(){ return net.samplecraft.superwars.ability.universal.MalevolentShrineAbility.ID; }
}
