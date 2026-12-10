package net.samplecraft.superwars.scoreboard;

import net.minecraft.world.BossEvent;
import net.minecraft.server.bossevents.CustomBossEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * BossEvent countdown timer for Domain Expansions.
 *
 * When a Domain Expansion activates, a boss bar appears at the top of
 * all nearby players' screens showing:
 *
 *   Infinite Void — [██████████░░░░░░░░░░░░] 8.5s
 *
 * The bar drains from full to empty over the domain duration.
 * Colour coding:
 *   Infinite Void     → BLUE  (void)
 *   Malevolent Shrine → RED   (blood)
 *
 * Auto-removes itself when the domain expires.
 */
public class DomainBossBar {

    private record ActiveDomain(
        CustomBossEvent bar,
        int totalTicks,
        int remainingTicks,
        Set<UUID> nearbyPlayers,
        ServerPlayer caster
    ) {}

    private static final Map<UUID, ActiveDomain> ACTIVE = new ConcurrentHashMap<>();

    /**
     * Create a new domain boss bar for a player.
     * @param caster      the player who activated the domain
     * @param domainName  display name (e.g. "Domain Expansion: Infinite Void")
     * @param totalTicks  total duration in ticks
     * @param isVoid      true = blue (Infinite Void), false = red (Malevolent Shrine)
     */
    public static void create(ServerPlayer caster, String domainName,
                               int totalTicks, boolean isVoid) {
        // Remove any existing domain bar for this caster
        remove(caster.getUUID());

        net.minecraft.server.level.ServerLevel world = (net.minecraft.server.level.ServerLevel) caster.level();
        CustomBossEvent bar = world.getServer().getCustomBossEvents().create(
            world.getRandom(),
            Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, caster.getUUID().toString()),
            Component.literal("§" + (isVoid ? "b" : "c") + "✦ " + domainName + " ✦"));
        bar.setColor(isVoid ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.RED);
        bar.setOverlay(BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setVisible(true);
        bar.setProgress(1.0f);
        bar.setDarkenScreen(true); // darkens sky for dramatic effect
        // setCreateFog not available in MC 26.1

        // Add all players within 50 blocks
        Set<UUID> nearby = new HashSet<>();
        ((net.minecraft.server.level.ServerLevel)caster.level()).getServer().getPlayerList().getPlayers().stream()
            .filter(p -> p.distanceToSqr(caster) <= 2500)
            .forEach(p -> {
                bar.addPlayer(p);
                nearby.add(p.getUUID());
            });

        ACTIVE.put(caster.getUUID(), new ActiveDomain(bar, totalTicks, totalTicks, nearby, caster));
    }

    /**
     * Called every server tick. Updates all active domain boss bars.
     */
    public static void tick(MinecraftServer server) {
        List<UUID> toRemove = new ArrayList<>();

        ACTIVE.forEach((casterUuid, domain) -> {
            int remaining = domain.remainingTicks() - 1;

            if (remaining <= 0) {
                toRemove.add(casterUuid);
                return;
            }

            // Update progress
            float progress = (float) remaining / domain.totalTicks();
            domain.bar().setProgress(Math.max(0f, progress));

            // Update title with countdown
            float seconds = remaining / 20f;
            domain.bar().setName(Component.literal(
                domain.bar().getName().getString().replaceAll(" ✦$", "") +
                String.format(" §f(%.1fs) ✦", seconds)
            ));

            // Pulse effect at low time (< 25%)
            if (progress < 0.25f && server.getTickCount() % 10 < 5) {
                domain.bar().setOverlay(BossEvent.BossBarOverlay.PROGRESS);
            } else {
                domain.bar().setOverlay(BossEvent.BossBarOverlay.NOTCHED_10);
            }

            // Replace the remaining ticks
            ACTIVE.put(casterUuid, new ActiveDomain(
                domain.bar(), domain.totalTicks(), remaining,
                domain.nearbyPlayers(), domain.caster()
            ));
        });

        toRemove.forEach(DomainBossBar::remove);
    }

    /**
     * Remove and dismiss a domain boss bar.
     */
    public static void remove(UUID casterUuid) {
        ActiveDomain domain = ACTIVE.remove(casterUuid);
        if (domain != null) {
            domain.bar().removeAllPlayers();
            domain.bar().setVisible(false);
        }
    }

    public static boolean hasActiveDomain(UUID casterUuid) {
        return ACTIVE.containsKey(casterUuid);
    }

    /** Remove all boss bars and references before their world is unloaded. */
    public static void clearAllState() {
        new ArrayList<>(ACTIVE.keySet()).forEach(DomainBossBar::remove);
    }
}
