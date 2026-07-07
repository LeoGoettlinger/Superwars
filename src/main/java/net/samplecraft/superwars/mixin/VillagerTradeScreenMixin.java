package net.samplecraft.superwars.mixin;

import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.server.MinecraftServer;

/**
 * VillagerTradeScreenMixin disabled — Villager class not accessible in MC 26.1 via this mixin.
 * Trade quest progress is handled through ServerPlayConnectionEvents instead.
 */
@Mixin(MinecraftServer.class)
public abstract class VillagerTradeScreenMixin {
    // Villager trade tracking moved to event-based system
}
