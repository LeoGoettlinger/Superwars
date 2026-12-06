package net.samplecraft.superwars.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {

    /** Track crafted items when the player takes a crafting result. */
    @Inject(method = "onTake", at = @At("TAIL"))
    private void onCrafted(Player player, ItemStack result, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer && !result.isEmpty()) {
            QuestManager.progressQuest(serverPlayer, Quest.Type.CRAFT_ITEMS, 1);
        }
    }
}
