package net.samplecraft.superwars.world;

import net.minecraft.world.phys.Vec3;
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
import net.samplecraft.superwars.stats.PlayerStatsManager;
import net.samplecraft.superwars.stats.ServerStatsTracker;
import net.samplecraft.superwars.util.GlobalCooldown;
import net.samplecraft.superwars.util.TpsMonitor;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Regression test for static-state leakage when integrated worlds are switched. */
public final class SuperwarsStateManagerSelfTest {
    private SuperwarsStateManagerSelfTest() {}

    public static void main(String[] args) throws Exception {
        UUID player = UUID.randomUUID();
        UUID other = UUID.randomUUID();

        // Populate real lifecycle-owned structures using normal APIs where possible.
        seedPendingDuelChallenge(player, other);
        DuelManager.getSpectatingForClear().put(player, other);
        DuelManager.Duel duel = new DuelManager.Duel(
            player, other, DuelManager.DuelMode.CASUAL, 0);
        DuelManager.getPlayerDuelsForClear().put(player, duel);
        DuelManager.getPlayerDuelsForClear().put(other, duel);
        InfiniteVoidAbility.ACTIVE_DOMAINS.add(player);
        MalevolentShrineAbility.ACTIVE_DOMAINS.add(player);
        ErasureQuirk.ERASED_PLAYERS.add(player);
        BrainwashingQuirk.BRAINWASHED_PLAYERS.add(player);
        privateMap(ZeroGravityQuirk.class, "FLOATING_ENTITIES").put(other, 40);
        QuestManager.setStreak(player, 7);
        QuestManager.setTotalCompleted(player, 19);
        MpTransactionLog.record(player, MpTransactionLog.Source.QUEST, 3, 3, "lifecycle probe");
        GlobalCooldown.trigger(player);
        PlayerStatsManager.onMobKill(player);
        ScheduledErasureRemover.schedule(player, 20);
        QuirkLockManager.lock(player, "lifecycle probe");
        ModBanManager.ban(player, "lifecycle-probe", "lifecycle probe");
        DuelStats.PlayerDuelStats previousDuelStats = DuelStats.get(player);
        previousDuelStats.wins = 4;
        ServerStatsTracker.recordAbilityUse();
        setPrivateField(TpsMonitor.class, "currentTps", 2.5d);
        setPrivateField(TpsMonitor.class, "particleScale", 0.25f);

        // Exercise private session stores without adding test-only production APIs.
        PartyManager.Party party = new PartyManager.Party(player, "lifecycle-probe");
        privateMap(PartyManager.class, "PARTIES").put(party.id, party);
        privateMap(PartyManager.class, "PLAYER_PARTY").put(player, party.id);
        privateMap(PartyManager.class, "PENDING_INVITE").put(other, party.id);
        privateMap(PartyManager.class, "INVITE_TICKS").put(other, 10);
        privateMap(PartyManager.class, "CHAT_COOLDOWN").put(player, 1L);
        privateSet(QuirkBanList.class, "BANNED_QUIRKS").add("lifecycle_probe");
        @SuppressWarnings("unchecked")
        AtomicReference<EventManager.ActiveEvent> activeEvent =
            (AtomicReference<EventManager.ActiveEvent>) privateField(EventManager.class, "ACTIVE");
        activeEvent.set(new EventManager.ActiveEvent(
            EventManager.EventType.DOUBLE_MP, System.currentTimeMillis() + 60_000, "lifecycle-probe"));
        privateMap(SuperwarsTicker.class, "LAST_POS").put(player, new Vec3(1, 2, 3));
        privateMap(SuperwarsTicker.class, "TRAVEL_ACCUM").put(player, 42.0);
        privateMap(SuperwarsTicker.class, "VISITED_BIOMES").put(player, Set.of("minecraft:plains"));

        if (!QuirkLockManager.isLocked(player) || !ModBanManager.isBanned(player)
                || !QuirkBanList.isBanned("lifecycle_probe") || !GlobalCooldown.isOnGcd(player)
                || !EventManager.isActive() || privateMap(PlayerStatsManager.class, "DIRTY").isEmpty()
                || privateMap(ZeroGravityQuirk.class, "FLOATING_ENTITIES").isEmpty()
                || TpsMonitor.getTps() != 2.5d || !TpsMonitor.isUnderLoad()
                || (float) privateField(TpsMonitor.class, "particleScale") != 0.25f
                || !ServerStatsTracker.formatStats().contains("Ability Activations: §f1")) {
            throw new AssertionError("Lifecycle probe failed to seed session state");
        }

        SuperwarsStateManager.clearAll(null);
        SuperwarsStateManager.clearAll(null); // shutdown cleanup must be idempotent

        if (!DuelManager.getPlayerDuelsForClear().isEmpty()
                || hasPendingDuelChallenge(player) || hasPendingDuelChallenge(other)
                || !DuelManager.getSpectatingForClear().isEmpty()
                || !InfiniteVoidAbility.ACTIVE_DOMAINS.isEmpty()
                || !MalevolentShrineAbility.ACTIVE_DOMAINS.isEmpty()
                || !ErasureQuirk.ERASED_PLAYERS.isEmpty()
                || !BrainwashingQuirk.BRAINWASHED_PLAYERS.isEmpty()
                || !privateMap(ZeroGravityQuirk.class, "FLOATING_ENTITIES").isEmpty()
                || QuestManager.getStreak(player) != null
                || QuestManager.getTotalCompleted(player) != 0
                || !MpTransactionLog.get(player, 10).isEmpty()
                || GlobalCooldown.isOnGcd(player)
                || QuirkLockManager.isLocked(player)
                || ModBanManager.isBanned(player)
                || QuirkBanList.isBanned("lifecycle_probe")
                || EventManager.isActive()
                || !PartyManager.getAllParties().isEmpty()
                || PartyManager.isInParty(player)
                || !privateMap(PartyManager.class, "PENDING_INVITE").isEmpty()
                || !privateMap(PartyManager.class, "INVITE_TICKS").isEmpty()
                || !privateMap(PartyManager.class, "CHAT_COOLDOWN").isEmpty()
                || !privateMap(SuperwarsTicker.class, "LAST_POS").isEmpty()
                || !privateMap(SuperwarsTicker.class, "TRAVEL_ACCUM").isEmpty()
                || !privateMap(SuperwarsTicker.class, "VISITED_BIOMES").isEmpty()
                || !privateMap(PlayerStatsManager.class, "DIRTY").isEmpty()
                || TpsMonitor.getTps() != 20.0d || TpsMonitor.isUnderLoad()
                || (float) privateField(TpsMonitor.class, "particleScale") != 1.0f
                || !privateList(ScheduledErasureRemover.class, "SCHEDULED").isEmpty()
                || DuelStats.get(player) == previousDuelStats
                || DuelStats.get(player).wins != 0
                || !ServerStatsTracker.formatStats().contains("Ability Activations: §f0")) {
            throw new AssertionError("Static world/session state leaked after clearAll()");
        }

        DomainBossBar.clearAllState();
        System.out.println("PASS: world/session state was cleared across repeated lifecycle cleanup");
    }

    private static void seedPendingDuelChallenge(UUID challenger, UUID defender) throws Exception {
        Object tracker = privateField(DuelManager.class, "PENDING_CHALLENGES");
        var issue = tracker.getClass().getDeclaredMethod("issue", UUID.class, UUID.class,
            DuelManager.DuelMode.class, int.class, long.class, long.class);
        issue.setAccessible(true);
        if (!(boolean) issue.invoke(tracker, challenger, defender, DuelManager.DuelMode.CASUAL, 0, 0L, 100L)) {
            throw new AssertionError("Could not seed pending duel challenge");
        }
    }

    private static boolean hasPendingDuelChallenge(UUID playerId) throws Exception {
        Object tracker = privateField(DuelManager.class, "PENDING_CHALLENGES");
        var hasPlayer = tracker.getClass().getDeclaredMethod("hasPlayer", UUID.class);
        hasPlayer.setAccessible(true);
        return (boolean) hasPlayer.invoke(tracker, playerId);
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> privateMap(Class<?> owner, String name) throws Exception {
        return (Map<K, V>) privateField(owner, name);
    }

    @SuppressWarnings("unchecked")
    private static <T> Set<T> privateSet(Class<?> owner, String name) throws Exception {
        return (Set<T>) privateField(owner, name);
    }

    @SuppressWarnings("unchecked")
    private static <T> java.util.List<T> privateList(Class<?> owner, String name) throws Exception {
        return (java.util.List<T>) privateField(owner, name);
    }

    private static Object privateField(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void setPrivateField(Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }
}
