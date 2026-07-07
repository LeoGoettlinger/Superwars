package net.samplecraft.superwars.item;
import net.minecraft.world.InteractionResult;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;

/**
 * Magic Point Scroll.
 * Grants 25 MP on right-click use.
 * Stackable up to 16. Crafted from Paper + Gold Nugget (see recipe JSON).
 */
public class MagicPointScrollItem extends TooltipItem {

    private static final int MP_GRANT = 25;

    public MagicPointScrollItem(Item.Properties settings) { super(settings); }

    @Override
    protected void addTooltipLines(java.util.List<Component> tooltip) {
        tooltip.add(Component.literal("§7Right-click to gain §6+25 Magic Points§7."));
        tooltip.add(Component.literal("§8Crafted: Paper surrounded by Gold Nuggets."));
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!(user instanceof ServerPlayer player)) return InteractionResult.PASS;

        QuirkComponent qc = QuirkComponent.get(player);
        if (qc == null) return InteractionResult.FAIL;

        qc.addMagicPoints(MP_GRANT);

        ServerLevel sw = (ServerLevel) world;
        ParticleUtil.burst(sw, player.position().add(0,1,0), 20, ParticleTypes.HAPPY_VILLAGER, 0.3);
        sw.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.2f);

        player.sendSystemMessage(Component.literal("§6✦ Magic Point Scroll used! §f(+" + MP_GRANT + " MP)"));

        ItemStack stack = user.getItemInHand(hand);
        if (!player.isCreative()) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override public Component getName(ItemStack stack) { return Component.literal("§6✦ Magic Point Scroll"); }
}
