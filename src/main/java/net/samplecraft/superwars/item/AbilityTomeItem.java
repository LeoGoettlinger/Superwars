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
import net.samplecraft.superwars.registry.AbilityRegistry;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Ability Tome — rare drop from dungeon chests and Wardens.
 * Right-click: upgrades a random Universal Ability by 1 level (unlocks it if not unlocked).
 * If all Universal Abilities are at max, grants 100 MP instead.
 */
public class AbilityTomeItem extends TooltipItem {

    private static final Random RANDOM = new Random();

    public AbilityTomeItem(Item.Properties settings) { super(settings); }

    @Override
    protected void addTooltipLines(java.util.List<Component> tooltip) {
        tooltip.add(Component.literal("§7Right-click to upgrade a §dUniversal Ability§7."));
        tooltip.add(Component.literal("§7If all abilities are maxed: §6+100 MP§7 instead."));
        tooltip.add(Component.literal("§8Found in End City & Ancient City chests."));
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!(user instanceof ServerPlayer player)) return InteractionResult.PASS;

        QuirkComponent qc = QuirkComponent.get(player);
        if (qc == null) return InteractionResult.FAIL;

        // Find upgradeable abilities
        List<String> upgradeable = new ArrayList<>();
        for (var ability : AbilityRegistry.getAll()) {
            int level = qc.getUniversalAbilityLevel(ability.getId());
            if (level < ability.getMaxLevel()) {
                upgradeable.add(ability.getId());
            }
        }

        String message;
        if (upgradeable.isEmpty()) {
            // All maxed — grant MP instead
            qc.addMagicPoints(100);
            message = "§dAbility Tome: All abilities maxed! §f(+100 MP)";
        } else {
            String chosenId = upgradeable.get(RANDOM.nextInt(upgradeable.size()));
            var ability = AbilityRegistry.get(chosenId);
            int currentLevel = qc.getUniversalAbilityLevel(chosenId);
            qc.setUniversalAbilityLevel(chosenId, currentLevel + 1);
            message = "§dAbility Tome: §e" + ability.getDisplayName() + " §dupgraded to §eLv" + (currentLevel + 1) + "§d!";
        }

        ServerLevel sw = (ServerLevel) world;
        ParticleUtil.sphere(sw, player.position().add(0,1,0), 2, 40, ParticleUtil.dust(0.6f,0.2f,1f,1.5f));
        sw.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 0.7f);

        player.sendSystemMessage(Component.literal(message));

        ItemStack stack = user.getItemInHand(hand);
        if (!player.isCreative()) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override public Component getName(ItemStack stack) { return Component.literal("§dAbility Tome"); }
}
