package net.samplecraft.superwars.world;

import net.minecraft.server.MinecraftServer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.SuperwarsTicker;
import net.samplecraft.superwars.ability.universal.InfiniteVoidAbility;
import net.samplecraft.superwars.ability.universal.MalevolentShrineAbility;
import net.samplecraft.superwars.admin.ModBanManager;
import net.samplecraft.superwars.admin.MpTransactionLog;
import net.samplecraft.superwars.admin.QuirkBanList;
import net.samplecraft.superwars.admin.QuirkLockManager;
import net.samplecraft.superwars.duel.DuelManager;
import net.samplecraft.superwars.duel.DuelStats;
import net.samplecraft.superwars.event.EventManager;
import net.samplecraft.superwars.party.PartyManager;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.quirk.impl.BrainwashingQuirk;
import net.samplecraft.superwars.quirk.impl.ErasureQuirk;
import net.samplecraft.superwars.quirk.impl.ZeroGravityQuirk;
import net.samplecraft.superwars.scoreboard.DomainBossBar;
import net.samplecraft.superwars.scoreboard.SuperwarsScoreboard;
import net.samplecraft.superwars.stats.PlayerStatsManager;
import net.samplecraft.superwars.stats.ServerStatsTracker;
import net.samplecraft.superwars.util.GlobalCooldown;
import net.samplecraft.superwars.util.TpsMonitor;

/** Clears world/session-bound static state when an integrated or dedicated server stops. */
public final class SuperwarsStateManager {
    private SuperwarsStateManager() {}

    /**
     * Clear world state after persistence has been flushed. A non-null server is
     * used to restore players interrupted in a duel before their world is saved.
     */
    public static void clearAll(MinecraftServer server) {
        SuperwarsMain.LOGGER.info("[Superwars] Clearing in-memory state...");

        DuelManager.onServerShutdown(server);
        PartyManager.shutdown();
        EventManager.clearAllState();
        DomainBossBar.clearAllState();
        SuperwarsScoreboard.clearAllState();

        InfiniteVoidAbility.ACTIVE_DOMAINS.clear();
        MalevolentShrineAbility.ACTIVE_DOMAINS.clear();
        ErasureQuirk.ERASED_PLAYERS.clear();
        BrainwashingQuirk.BRAINWASHED_PLAYERS.clear();
        ZeroGravityQuirk.clearAllState();

        QuestManager.clearAllState();
        DuelStats.clearAllState();
        QuirkLockManager.clearAllState();
        QuirkBanList.clearAllState();
        ModBanManager.clearAllState();
        ServerStatsTracker.clearAllState();
        MpTransactionLog.clearAll();
        GlobalCooldown.clearAll();
        PlayerStatsManager.clearDirtyBuffer();
        ScheduledBlockRemover.clearAll();
        ScheduledErasureRemover.clearAll();
        SuperwarsTicker.clearExplorationState();
        TpsMonitor.clearAllState();

        SuperwarsMain.LOGGER.info("[Superwars] In-memory state cleared successfully.");
    }
}
