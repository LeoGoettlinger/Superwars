package net.samplecraft.superwars.world;
import net.minecraft.world.effect.MobEffectInstance;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.world.level.block.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.duel.DuelManager;
import net.samplecraft.superwars.network.SuperwarsNetwork;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.registry.QuirkRegistry;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;

/**
 * Wires all world events into quest progression and mod systems.
 *
 * Events registered:
 * - Block break     → Mining quests (iron, crops, etc.)
 * - Item use        → Smelt detection, Mana Potion use
 * - Player attack   → Quirk damage quest, duel damage
 * - Underground     → Quest: use Quirk below Y=30
 * - Craft events    → Handled in PlayerEntityMixin
 * - Sleep           → Mana restore (via ServerPlayerEntityMixin)
 */
public class SuperwarsWorldEvents {

    public static void register() {
        registerBlockBreak();
        registerItemUse();
        registerAttackEvents();
        SuperwarsMain.LOGGER.info("Superwars world events registered.");
    }

    // ── Block Break Events ────────────────────────────────────────────────

    private static void registerBlockBreak() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(player instanceof ServerPlayer sp)) return;

            Block block = state.getBlock();

            // Mining quests
            if (block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE) {
                QuestManager.progressQuest(sp, Quest.Type.MINE_IRON, 1);
            }
            // Gold, coal, diamond etc. could be added here

            // Farming quests
            if (block instanceof CropBlock || block instanceof SugarCaneBlock
                    || block == Blocks.MELON || block == Blocks.PUMPKIN
                    || block == Blocks.COCOA || block == Blocks.NETHER_WART) {
                QuestManager.progressQuest(sp, Quest.Type.HARVEST_CROPS, 1);
            }

            // Underground quirk-use quest: passive check when at low Y
            if (pos.getY() < 30) {
                sp.level().playSound(null, pos.getX(), pos.getY(), pos.getZ(),
                    net.minecraft.sounds.SoundEvents.STONE_STEP,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.1f, 1f);
            }
        });
    }

    // ── Item Use Events ───────────────────────────────────────────────────

    private static void registerItemUse() {
        // Detect furnace output (smelt quest) via item pickup from furnace
        // We track this via the PlayerInventory in the mixin instead.
        // Here we handle food consumption → Sugar Rush passive bonus
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;

            var stack = player.getItemInHand(hand);
            // Sugar Rush passive: eating food gives strength burst
            QuirkComponent qc = QuirkComponent.get(sp);
            if (qc != null && "sugar_rush".equals(qc.getQuirkId())) {
                if (stack.get(net.minecraft.core.component.DataComponents.FOOD) != null) {
                    // Trigger short strength burst (0.5s) on food eat
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.STRENGTH, 10, 0, false, false));
                }
            }

            return InteractionResult.PASS;
        });
    }

    // ── Attack Events ─────────────────────────────────────────────────────

    private static void registerAttackEvents() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            if (world.isClientSide()) return InteractionResult.PASS;

            // Duel: if both players are in a duel, track damage
            if (entity instanceof ServerPlayer target && DuelManager.isInDuel(sp.getUUID())) {
                if (!DuelManager.isInDuel(target.getUUID())) {
                    sp.sendSystemMessage(Component.literal("§cYou are in a duel! You cannot attack non-duel players."));
                    return InteractionResult.FAIL;
                }
            }

            // Underground Quirk use quest: attacking mobs while underground
            if (sp.getY() < 30) {
                QuirkComponent qc = QuirkComponent.get(sp);
                if (qc != null && qc.getQuirkId() != null) {
                    QuestManager.progressQuest(sp, Quest.Type.USE_QUIRK_UNDERGROUND, 1);
                }
            }

            return InteractionResult.PASS;
        });
    }

    // ── Player Join ───────────────────────────────────────────────────────

    /**
     * Called when a player joins.
     * - Assigns random Quirk if needed
     * - Ensures quests are populated
     * - Sends welcome back message with status
     */
    public static void onPlayerJoin(ServerPlayer player) {
        QuirkComponent qc = QuirkComponent.get(player);
        if (qc == null) return;

        // Assign random Quirk if none and config allows
        if (qc.getQuirkId() == null && SuperwarsConfig.get().randomQuirkOnFirstJoin
                && !SuperwarsConfig.get().opAssignOnly) {
            // Use banlist-aware random selection
            String randomId = net.samplecraft.superwars.admin.QuirkBanList.getRandomUnbanned();
            if (randomId == null) {
                player.sendSystemMessage(Component.literal(
                    "§cNo Quirks are currently available for random assignment. Ask an admin to unban one."));
            } else {
                qc.setQuirk(randomId);
                qc.getQuirk().applyPassive(player, qc);
                player.sendSystemMessage(Component.literal(
                    "\n§6════════════════════════════════\n" +
                    "§e    ⚡ WELCOME TO SUPERWARS V3 ⚡\n" +
                    "§6════════════════════════════════\n" +
                    "§7You have been assigned the Quirk:\n" +
                    "§b  ➤ §e" + qc.getQuirk().getDisplayName() + "\n" +
                    "§7Press §fF §7to use your Quirk!\n" +
                    "§7Type §f/quests §7to see your daily quests.\n" +
                    "§7Type §f/qstats §7for your stats.\n" +
                    "§6════════════════════════════════"), false);

                SoundUtil.questComplete(player);
            }
        } else if (qc.getQuirkId() != null) {
            // Returning player — reapply passive (lost on server restart)
            try {
                qc.getQuirk().applyPassive(player, qc);
            } catch (Exception e) {
                SuperwarsMain.LOGGER.warn("Could not reapply passive for {}: {}", player.getName().getString(), e.getMessage());
            }
            // Brief status message
            player.sendSystemMessage(Component.literal(String.format(
                "§7[Superwars] Welcome back! Quirk: §e%s §7(Lv§f%d§7) | MP: §6%d",
                qc.getQuirk().getDisplayName(), qc.getQuirkLevel(), qc.getMagicPoints())), false);
        }

        // Ensure quests are populated (may have been loaded from disk already)
        var quests = QuestManager.getPlayerQuests(player);
        if (quests.isEmpty()) {
            QuestManager.assignDailyQuests(player);
            QuestManager.assignWeeklyQuests(player);
            player.sendSystemMessage(Component.literal("§7New quests assigned! Type §f/quests §7to view them."));
        }

        // Sync immediately on join
        SuperwarsNetwork.syncManaToClient(player);
        SuperwarsNetwork.syncQuirkToClient(player);
    }
}
