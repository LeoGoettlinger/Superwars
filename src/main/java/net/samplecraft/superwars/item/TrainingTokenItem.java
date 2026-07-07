package net.samplecraft.superwars.item;
import net.minecraft.world.InteractionResult;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.samplecraft.superwars.entity.TrainingDummyEntity;
import net.samplecraft.superwars.registry.SuperwarsEntities;

/**
 * Training Token — spawns a Training Dummy on right-click.
 * The dummy has 100 HP and absorbs all damage (displaying it)
 * without dying. Perfect for testing ability damage.
 */
public class TrainingTokenItem extends TooltipItem {

    public TrainingTokenItem(Item.Properties settings) { super(settings); }

    @Override
    protected void addTooltipLines(java.util.List<Component> tooltip) {
        tooltip.add(Component.literal("§7Spawns a §aTraining Dummy §7(100 HP)."));
        tooltip.add(Component.literal("§7Dummy displays §fdamage numbers§7, never dies."));
        tooltip.add(Component.literal("§8Right-click on a surface to place."));
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!(user instanceof ServerPlayer player)) return InteractionResult.PASS;
        if (!(world instanceof ServerLevel sw)) return InteractionResult.FAIL;

        // Raycast to find placement position
        var hit = player.pick(5, 1f, false);
        Vec3 spawnPos;
        if (hit instanceof BlockHitResult bhr) {
            BlockPos pos = bhr.getBlockPos().above();
            spawnPos = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        } else {
            spawnPos = player.getEyePosition().add(player.getLookAngle().scale(3));
        }

        TrainingDummyEntity dummy = new TrainingDummyEntity(SuperwarsEntities.TRAINING_DUMMY, sw);
        dummy.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        dummy.setOwner(player.getUUID(), player.getName().getString());
        sw.addFreshEntity(dummy);

        player.sendSystemMessage(Component.literal("§aTraining Dummy spawned! §7(100 HP — shows damage dealt)"));

        ItemStack stack = user.getItemInHand(hand);
        if (!player.isCreative()) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override public Component getName(ItemStack stack) { return Component.literal("§aTraining Token"); }
}
