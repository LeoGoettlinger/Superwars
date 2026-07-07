package net.samplecraft.superwars.item;
import net.minecraft.world.InteractionResult;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.registry.QuirkRegistry;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;

/**
 * Quirk Crystal item.
 * Right-click to re-roll your Quirk (resets Quirk level and sub-abilities,
 * but keeps Magic Points and Mana upgrades).
 *
 * Drops from any hostile mob with a 0.5% chance (configured in loot table).
 * Can also be purchased from the Quest Menu at a high MP cost (500 MP).
 *
 * Visual: Sparkles in blue-white when held. Right-click triggers a spiral
 * particle burst and the Quirk re-rolls.
 */
public class QuirkCrystalItem extends TooltipItem {

    public QuirkCrystalItem(Item.Properties settings) { super(settings); }

    @Override
    protected void addTooltipLines(java.util.List<Component> tooltip) {
        tooltip.add(Component.literal("§7Right-click to §b§lRe-Roll§r§7 your Quirk."));
        tooltip.add(Component.literal("§7Keeps your §6Magic Points§7 and §bMana upgrades§7."));
        tooltip.add(Component.literal("§8Drops from hostile mobs (0.5%)."));
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!(user instanceof ServerPlayer player)) return InteractionResult.PASS;

        QuirkComponent qc = QuirkComponent.get(player);
        if (qc == null) return InteractionResult.FAIL;

        String oldQuirk = qc.getQuirkId();

        // Remove old passive
        if (qc.getQuirk() != null) {
            qc.getQuirk().removePassive(player, qc);
        }

        // Re-roll (avoid same Quirk if possible)
        String newId;
        int attempts = 0;
        do {
            newId = QuirkRegistry.getRandomId();
            attempts++;
        } while (newId.equals(oldQuirk) && attempts < 20);

        qc.setQuirk(newId);
        qc.getQuirk().applyPassive(player, qc);

        // Visual + sound
        ServerLevel sw = (ServerLevel) world;
        ParticleUtil.risingSpiral(sw, player.position(), 2, 60, ParticleUtil.dust(0.3f, 0.8f, 1f, 1.5f), 3);
        ParticleUtil.burst(sw, player.position().add(0, 1, 0), 30, ParticleTypes.END_ROD, 0.5);
        sw.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.8f);
        sw.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENCHANTMENT_TABLE_USE, net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.2f);

        player.sendSystemMessage(Component.literal(
            "§d✦ Quirk Crystal used!\n§7Old Quirk: §c" + (oldQuirk != null ? oldQuirk : "None") +
            "\n§7New Quirk: §a" + qc.getQuirk().getDisplayName()), false);

        // Consume item
        ItemStack stack = user.getItemInHand(hand);
        if (!player.isCreative()) stack.shrink(1);

        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal("§b✦ Quirk Crystal");
    }
}
