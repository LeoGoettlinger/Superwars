package net.samplecraft.superwars.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tracks completed furnace outputs for the SMELT_ITEMS quest type. */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class FurnaceOutputMixin {

    @Unique
    private int superwars$smeltOutputBeforeTick;

    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void superwars$captureOutputBeforeTick(ServerLevel level, BlockPos pos, BlockState state,
                                                           AbstractFurnaceBlockEntity furnace, CallbackInfo ci) {
        ((FurnaceOutputMixin)(Object)furnace).superwars$smeltOutputBeforeTick = furnace.getItem(2).getCount();
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void superwars$trackSmeltedOutput(ServerLevel level, BlockPos pos, BlockState state,
                                                       AbstractFurnaceBlockEntity furnace, CallbackInfo ci) {
        FurnaceOutputMixin mixin = (FurnaceOutputMixin)(Object)furnace;
        int produced = furnace.getItem(2).getCount() - mixin.superwars$smeltOutputBeforeTick;
        if (produced <= 0) return;

        level.getPlayers(player -> true).stream()
            .filter(player -> player.blockPosition().distSqr(pos) <= 8 * 8)
            .min((a, b) -> Double.compare(
                a.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5),
                b.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)))
            .ifPresent(player -> QuestManager.progressQuest(player, Quest.Type.SMELT_ITEMS, produced));
    }
}
