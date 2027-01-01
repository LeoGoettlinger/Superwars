package net.samplecraft.superwars;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.samplecraft.superwars.admin.*;
import net.samplecraft.superwars.command.SuperwarsCommands;
import net.samplecraft.superwars.database.SuperwarsDatabase;
import net.samplecraft.superwars.stats.PlayerStatsManager;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.event.EventManager;
import net.samplecraft.superwars.item.SuperwarsItems;
import net.samplecraft.superwars.loot.SuperwarsLootTables;
import net.samplecraft.superwars.network.SuperwarsNetwork;
import net.samplecraft.superwars.network.StatsPackets;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.quest.QuestPersistence;
import net.samplecraft.superwars.quest.QuirkDataPersistence;
import net.samplecraft.superwars.registry.*;
import net.samplecraft.superwars.scoreboard.DomainBossBar;
import net.samplecraft.superwars.scoreboard.SuperwarsScoreboard;
import net.samplecraft.superwars.stats.ServerStatsTracker;
import net.samplecraft.superwars.world.SuperwarsWorldEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SuperwarsMain implements ModInitializer {

    public static final String MOD_ID = "superwars";
    public static final Logger LOGGER  = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("╔══════════════════════════════════════╗");
        LOGGER.info("║       SUPERWARS V3 — LOADING         ║");
        LOGGER.info("╚══════════════════════════════════════╝");

        // 1. Configuration — load all 11 config files, then sync to legacy facade
        SuperwarsConfig.load();    // calls ConfigManager.loadAll()
        SuperwarsConfig.sync();    // populates legacy SuperwarsConfig.get().* fields

        // 2. Registries
        SuperwarsComponents.register();
        SuperwarsEffects.register();
        SuperwarsParticles.register();
        SuperwarsEntities.register();
        SuperwarsItems.register();
        QuirkRegistry.register();
        AbilityRegistry.register();
        QuestRegistry.register();

        // 3. Network
        SuperwarsNetwork.registerPayloadTypes();
        StatsPackets.registerPayloadTypes();
        SuperwarsNetwork.registerServerPackets();
        StatsPackets.registerServerPackets();

        // 4. Commands (full suite — player + 40+ admin)
        SuperwarsCommands.register();

        // 5. Level events
        SuperwarsWorldEvents.register();
        SuperwarsLootTables.register();

        // 6. Server lifecycle
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            // Init SQLite/MySQL/MariaDB database FIRST
            SuperwarsDatabase.init(server);

            // Init permission system (auto-detects LuckPerms)
            net.samplecraft.superwars.permission.PermissionManager.init();

            // Init all persistent systems
            QuirkLockManager.init(server);
            QuirkBanList.init(server);
            ModBanManager.init(server);
            ServerStatsTracker.init(server);
            net.samplecraft.superwars.duel.DuelStats.init(server);
            net.samplecraft.superwars.party.PartyManager.init(server);

            QuestManager.onServerStart(server);
            SuperwarsScoreboard.onServerStart(server);

            LOGGER.info("╔══════════════════════════════════════╗");
            LOGGER.info("║  SUPERWARS V3 READY  |  {} Quirks  ║", String.format("%-4d", QuirkRegistry.getCount()));
            LOGGER.info("╚══════════════════════════════════════╝");
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            // Restore players interrupted in a duel before the server persists their world state.
            net.samplecraft.superwars.duel.DuelManager.onServerShutdown(server);
            // 1. Flush all in-memory stats to SQLite
            PlayerStatsManager.flushAll(server);
            // 2. Save all persistent data
            QuestPersistence.saveAll(server);
            QuirkDataPersistence.saveAll(server);
            ServerStatsTracker.save();
            // 3. Close database cleanly
            SuperwarsDatabase.close();
            // 4. Clear all in-memory static state (critical for singleplayer world switching)
            net.samplecraft.superwars.world.SuperwarsStateManager.clearAll(server);
            LOGGER.info("[Superwars] All data saved and state cleared. Goodbye!");
        });

        // 7. Per-tick
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            SuperwarsTicker.onServerTick(server);
            SuperwarsScoreboard.tick(server);
            DomainBossBar.tick(server);
            EventManager.tick(server);
            ServerStatsTracker.tick();
        });

        // 8. Player join
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var player = handler.player;
            QuirkDataPersistence.load(server, player);
            QuestPersistence.load(server, player);
            ModBanManager.checkOnJoin(player);
            PlayerStatsManager.onPlayerJoin(player);  // Ensure DB row exists
            SuperwarsWorldEvents.onPlayerJoin(player);
        });

        // 9. Player leave
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var player = handler.player;
            net.samplecraft.superwars.duel.DuelManager.onPlayerDisconnect(player, server);
            net.samplecraft.superwars.party.PartyManager.onPlayerDisconnect(player.getUUID());
            QuirkDataPersistence.save(server, player);
            QuestPersistence.save(server, player);
            PlayerStatsManager.onPlayerLeave(player, server); // Final DB flush
            SuperwarsTicker.onPlayerLeave(player);
        });

        if ("1".equals(System.getenv("SUPERWARS_RUN_ABILITY_PROBE"))) {
            try {
                Class.forName("net.samplecraft.superwars.network.ServerAbilityGameplayProbe")
                    .getMethod("register").invoke(null);
            } catch (ReflectiveOperationException | LinkageError error) {
                throw new IllegalStateException("CI requested an ability gameplay probe, but it could not be loaded", error);
            }
        }

        LOGGER.info("[Superwars] Initialization complete.");
    }
}
