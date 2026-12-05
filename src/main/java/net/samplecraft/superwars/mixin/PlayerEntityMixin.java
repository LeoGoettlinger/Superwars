package net.samplecraft.superwars.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerEntityMixin {

    /** Track craft events for quest progress. */
    @Inject(method = "onCraft", at = @At("TAIL"))
    private void onCraftItem(net.minecraft.world.inventory.CraftingContainer inv, net.minecraft.world.item.ItemStack result, CallbackInfo ci) {
        Player self = (Player)(Object)this;
        if (self instanceof ServerPlayer sp && !result.isEmpty()) {
            QuestManager.progressQuest(sp, Quest.Type.CRAFT_ITEMS, 1);
        }
    }

    /** Wall cling for Frog / PopOff quirks — handled by preventing y-velocity while sneaking against a wall. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void onTick(CallbackInfo ci) {
        Player self = (Player)(Object)this;
        if (!(self instanceof ServerPlayer sp)) return;

        QuirkComponent qc = QuirkComponent.get(sp);
        if (qc == null) return;
        String id = qc.getQuirkId();

        // Wall cling for frog and pop_off
        if (("frog".equals(id) || "pop_off".equals(id)) && sp.isCrouching()) {
            if (!sp.onGround() && sp.horizontalCollision) {
                // Prevent downward velocity (wall cling)
                if (sp.getDeltaMovement().y < 0) {
                    sp.setDeltaMovement(sp.getDeltaMovement().x, 0, sp.getDeltaMovement().z);
                    sp.syncVelocity = true;
                }
            }
        }
    }
}
