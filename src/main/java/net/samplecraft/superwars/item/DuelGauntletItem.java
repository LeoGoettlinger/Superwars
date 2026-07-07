package net.samplecraft.superwars.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.samplecraft.superwars.duel.DuelManager;

/**
 * Duel Gauntlet — right-click a player to instantly challenge them to a Quirk Duel.
 * Can also be used via /duel command.
 */
public class DuelGauntletItem extends TooltipItem {

    public DuelGauntletItem(Item.Properties settings) { super(settings); }

    @Override
    protected void addTooltipLines(java.util.List<Component> tooltip) {
        tooltip.add(Component.literal("§7§lRight-click a player §r§7to challenge them to a duel."));
        tooltip.add(Component.literal("§aWinner: §f+50 MP§a. Loser: §f+15 MP §7(participation)."));
        tooltip.add(Component.literal("§8Also use: §f/duel <player>"));
    }

    @Override
    public net.minecraft.world.InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        if (!(user instanceof ServerPlayer challenger)) return InteractionResult.PASS;
        if (!(entity instanceof ServerPlayer target)) {
            user.sendSystemMessage(Component.literal("§cYou can only challenge players!"));
            return InteractionResult.FAIL;
        }
        DuelManager.challenge(challenger, target);
        return InteractionResult.SUCCESS;
    }

    @Override public Component getName(ItemStack stack) { return Component.literal("§cDuel Gauntlet §7[right-click a player]"); }
}
