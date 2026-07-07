package net.samplecraft.superwars.mixin;

import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tracks furnace crafting (smelting) for the SMELT_ITEMS quest type.
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class FurnaceOutputMixin {

    @Inject(
        method = "craftRecipe",
        at = @At("TAIL")
    )
    private void onCraft(
        net.minecraft.world.item.crafting.RecipeHolder<?> recipe,
        net.minecraft.world.Container inventory,
        int count,
        CallbackInfo ci
    ) {
        AbstractFurnaceBlockEntity self = (AbstractFurnaceBlockEntity)(Object)this;
        var world = self.getLevel();
        if (world == null || world.isClientSide()) return;

        BlockPos furnacePos = self.getBlockPos();

        // Find nearest online ServerPlayer within 8 blocks
        ((net.minecraft.server.level.ServerLevel) world).getPlayers(p -> true).stream()
            .filter(p -> p instanceof ServerPlayer)
            .filter(p -> p.blockPosition().distSqr(furnacePos) <= 8 * 8)
            .min((a, b) -> Double.compare(
                a.distanceToSqr(furnacePos.getX() + 0.5, furnacePos.getY() + 0.5, furnacePos.getZ() + 0.5),
                b.distanceToSqr(furnacePos.getX() + 0.5, furnacePos.getY() + 0.5, furnacePos.getZ() + 0.5)))
            .ifPresent(p -> QuestManager.progressQuest(
                (ServerPlayer) p,
                Quest.Type.SMELT_ITEMS,
                count
            ));
    }
}
