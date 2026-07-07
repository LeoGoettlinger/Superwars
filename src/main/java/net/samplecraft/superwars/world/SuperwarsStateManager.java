package net.samplecraft.superwars.world;

import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.ability.universal.InfiniteVoidAbility;
import net.samplecraft.superwars.ability.universal.MalevolentShrineAbility;
import net.samplecraft.superwars.admin.MpTransactionLog;
import net.samplecraft.superwars.duel.DuelManager;
import net.samplecraft.superwars.party.PartyManager;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.quirk.impl.BrainwashingQuirk;
import net.samplecraft.superwars.quirk.impl.ErasureQuirk;
import net.samplecraft.superwars.scoreboard.DomainBossBar;
import net.samplecraft.superwars.stats.PlayerStatsManager;
import net.samplecraft.superwars.util.GlobalCooldown;

/**
 * SuperwarsStateManager — manages in-memory state lifecycle.
 *
 * CRITICAL for singleplayer: When a player exits to the main menu and
 * loads a different world (or the same world again), all static in-memory
 * Maps/Sets from the previous session must be cleared. Otherwise:
 *   - Old party data leaks into the new session
 *   - Duel states from the old session prevent new duels
 *   - Erased Quirks remain erased permanently
 *   - ELO rankings show stale data
 *
 * This class is called on:
 *   SERVER_STOPPING → clearAll()    (world close / exit to menu)
 *   SERVER_STARTED  → nothing needed (all maps start empty)
 *
 * For MULTIPLAYER servers this is also important for graceful restarts.
 */
public class SuperwarsStateManager {

    /**
     * Clear ALL in-memory static state.
     * Called when the server (integrated or dedicated) is stopping.
     *
     * After this call, all static Maps/Sets are empty, ready for the next
     * world load without any cross-session pollution.
     */
    public static void clearAll() {
        SuperwarsMain.LOGGER.info("[Superwars] Clearing in-memory state...");

        // ── Duel system ───────────────────────────────────────────────────
        clearMap("DuelManager.PLAYER_DUELS",    getDuelManagerDuels());
        clearMap("DuelManager.PENDING",         getDuelManagerPending());
        clearMap("DuelManager.SPECTATING",      getDuelManagerSpectating());

        // ── Domain Expansion ──────────────────────────────────────────────
        InfiniteVoidAbility.ACTIVE_DOMAINS.clear();
        MalevolentShrineAbility.ACTIVE_DOMAINS.clear();

        // ── Quirk effects ─────────────────────────────────────────────────
        ErasureQuirk.ERASED_PLAYERS.clear();
        BrainwashingQuirk.BRAINWASHED_PLAYERS.clear();

        // ── Quest manager ─────────────────────────────────────────────────
        QuestManager.clearAllState();

        // ── MP transaction log (in-memory) ────────────────────────────────
        MpTransactionLog.clearAll();

        // ── Global cooldowns ──────────────────────────────────────────────
        GlobalCooldown.clearAll();

        // ── Player stats dirty buffer ─────────────────────────────────────
        PlayerStatsManager.clearDirtyBuffer();

        // ── Scheduled tasks ───────────────────────────────────────────────
        ScheduledBlockRemover.clearAll();
        ScheduledErasureRemover.clearAll();

        // ── SuperwarsTicker exploration tracking ──────────────────────────
        net.samplecraft.superwars.SuperwarsTicker.clearExplorationState();

        SuperwarsMain.LOGGER.info("[Superwars] In-memory state cleared successfully.");
    }

    // ── Access helpers via reflection-free approach ────────────────────────
    // We can't directly access private static fields, so we add clear()
    // methods to each class that needs it (see below companion methods).

    private static java.util.Map<?, ?> getDuelManagerDuels() {
        return net.samplecraft.superwars.duel.DuelManager.getPlayerDuelsForClear();
    }
    private static java.util.Map<?, ?> getDuelManagerPending() {
        return net.samplecraft.superwars.duel.DuelManager.getPendingChallengesForClear();
    }
    private static java.util.Map<?, ?> getDuelManagerSpectating() {
        return net.samplecraft.superwars.duel.DuelManager.getSpectatingForClear();
    }

    private static void clearMap(String name, java.util.Map<?, ?> map) {
        if (map != null) {
            int size = map.size();
            map.clear();
            if (size > 0) SuperwarsMain.LOGGER.info("[Superwars]   Cleared {} ({} entries)", name, size);
        }
    }
}
