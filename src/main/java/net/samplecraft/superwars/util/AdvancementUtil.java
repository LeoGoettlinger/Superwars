package net.samplecraft.superwars.util;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;

/**
 * Utility for granting Superwars advancements from code.
 * Advancements are defined as JSON in data/superwars/advancements/.
 *
 * Usage:
 *   AdvancementUtil.grant(player, "first_activation");
 *   AdvancementUtil.grant(player, "quirk_mastery");
 *   AdvancementUtil.grant(player, "domain_expansion");
 */
public class AdvancementUtil {

    public static void grant(ServerPlayer player, String advancementPath) {
        var server = ((net.minecraft.server.level.ServerLevel) player.level()).getServer();
        if (server == null) return;

        Identifier id = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, advancementPath);
        var advancementLoader = server.getAdvancements();

        AdvancementHolder entry = advancementLoader.get(id);
        if (entry == null) {
            SuperwarsMain.LOGGER.warn("Advancement not found: {}", id);
            return;
        }

        var tracker = player.getAdvancements();
        AdvancementProgress progress = tracker.getOrStartProgress(entry);

        if (progress.isDone()) return; // already granted

        // Grant all criteria
        for (String criterion : progress.getRemainingCriteria()) {
            tracker.award(entry, criterion);
        }
    }

    public static boolean hasAdvancement(ServerPlayer player, String advancementPath) {
        var server = ((net.minecraft.server.level.ServerLevel) player.level()).getServer();
        if (server == null) return false;
        Identifier id = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, advancementPath);
        var entry = server.getAdvancements().get(id);
        if (entry == null) return false;
        return player.getAdvancements().getOrStartProgress(entry).isDone();
    }
}
