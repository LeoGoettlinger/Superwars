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
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.util.ParticleUtil;

/**
 * Mana Potion — instantly restores 50 Mana on consumption.
 * Brewed from Water Bottle + Lapis Lazuli in a brewing stand (see recipe).
 */
public class ManaPotionItem extends TooltipItem {

    private static final float MANA_RESTORE = 50f;

    public ManaPotionItem(Item.Properties settings) { super(settings); }

    @Override
    protected void addTooltipLines(java.util.List<Component> tooltip) {
        tooltip.add(Component.literal("§7Instantly restores §b+50 Mana§7."));
        tooltip.add(Component.literal("§8Crafted: Water Bottle + Lapis + Glowstone."));
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!(user instanceof ServerPlayer player)) return InteractionResult.PASS;

        ManaComponent mana = ManaComponent.get(player);
        if (mana == null) return InteractionResult.FAIL;

        float before = mana.getCurrentMana();
        float restored = Math.min(MANA_RESTORE, mana.getMaxMana() - before);

        // Direct raw restore (bypasses efficiency — it's a potion)
        mana.restoreToPercent((before + restored) / mana.getMaxMana());

        ServerLevel sw = (ServerLevel) world;
        ParticleUtil.burst(sw, player.position().add(0,1.2,0), 15, ParticleUtil.dust(0.3f,0.6f,1f,1.5f), 0.2);
        sw.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.8f, 1.1f);

        player.sendSystemMessage(Component.literal(String.format(
            "§bMana Potion! §f+%.0f Mana (%.0f/%.0f)", restored,
            mana.getCurrentMana(), mana.getMaxMana())), true);

        ItemStack stack = user.getItemInHand(hand);
        if (!player.isCreative()) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override public Component getName(ItemStack stack) { return Component.literal("§bMana Potion"); }
}
