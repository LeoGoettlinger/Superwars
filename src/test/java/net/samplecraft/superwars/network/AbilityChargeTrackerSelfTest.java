package net.samplecraft.superwars.network;

import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.permission.SuperwarsPermission;
import net.samplecraft.superwars.permission.UniversalAbilityPermissions;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.quirk.base.SubAbilityCooldownPolicy;
import net.samplecraft.superwars.quirk.impl.BrainwashingQuirk;
import net.samplecraft.superwars.quirk.impl.ClonesQuirk;

import java.util.OptionalInt;
import java.util.UUID;

/** Regression tests for server-authoritative timing, request guards, and sub-ability tiers. */
public final class AbilityChargeTrackerSelfTest {
    private AbilityChargeTrackerSelfTest() {}

    public static void main(String[] args) {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        require(AbilityChargeTracker.finish(first, "primary", 10).isEmpty(),
            "A release without a server-observed start must not activate an ability");

        require(Boolean.FALSE.equals(SuperwarsNetwork.decodePayload(new byte[]{0}, SuperwarsNetwork::readStrictBoolean).orElse(null))
                && Boolean.TRUE.equals(SuperwarsNetwork.decodePayload(new byte[]{1}, SuperwarsNetwork::readStrictBoolean).orElse(null)),
            "Strict boolean decoding must accept only encoded false and true");
        require(SuperwarsNetwork.decodePayload(new byte[]{2}, SuperwarsNetwork::readStrictBoolean).isEmpty(),
            "Non-canonical boolean encodings must be rejected");
        require(SuperwarsNetwork.decodePayload(new byte[]{1}, buf -> buf.readInt()).isEmpty(),
            "Truncated payloads must be rejected");
        require(SuperwarsNetwork.decodePayload(new byte[]{1, 2}, buf -> buf.readByte()).isEmpty(),
            "Trailing payload bytes must be rejected");
        require(SuperwarsNetwork.decodePayload(new byte[513], buf -> true).isEmpty(),
            "Oversize payloads must be rejected");
        require(SuperwarsNetwork.decodePayload(new byte[0], buf -> true).orElse(false),
            "An exactly empty payload must be accepted for the quest-menu request");
        require(!AbilityChargeTracker.start(first, "not-an-ability", 10),
            "Unknown ability types must not allocate hold state");

        require(AbilityChargeTracker.start(first, "primary", 100), "First key-down edge should be recorded");
        require(!AbilityChargeTracker.start(first, "primary", 120), "Duplicate key-down must not reset start time");
        require(AbilityChargeTracker.start(first, "ua0", 110), "Independent ability keys may be tracked together");
        require(AbilityChargeTracker.start(second, "primary", 115), "Players must have independent hold state");

        expectTicks(AbilityChargeTracker.finish(first, "primary", 140), 40, "Server duration must be measured from first press");
        expectTicks(AbilityChargeTracker.finish(first, "ua0", 130), 20, "Concurrent ability duration must be independent");
        expectTicks(AbilityChargeTracker.finish(second, "primary", 120), 5, "Player hold state must be isolated");

        require(AbilityChargeTracker.start(first, "ua1", 0), "Long hold should be recorded");
        expectTicks(AbilityChargeTracker.finish(first, "ua1", 5_000), 1_200,
            "Very long durations must be bounded before reaching ability code");

        require(AbilityChargeTracker.start(first, "sub0", 100), "Start before clear should be recorded");
        AbilityChargeTracker.clear(first);
        require(AbilityChargeTracker.finish(first, "sub0", 110).isEmpty(),
            "Disconnect cleanup must discard pending holds");

        require(AbilityChargeTracker.start(first, "ua2", 200), "Start before invalid interval should be recorded");
        require(AbilityChargeTracker.finish(first, "ua2", 199).isEmpty(),
            "A negative/wrapped server tick interval must be rejected");

        RequestRateLimiter limiter = new RequestRateLimiter(500);
        require(limiter.tryAcquire(first, 1_000), "First stats request should be allowed");
        require(!limiter.tryAcquire(first, 1_499), "Repeated stats requests inside the cooldown must be rejected");
        require(limiter.tryAcquire(first, 1_500), "Stats request should be allowed when the cooldown expires");
        require(limiter.tryAcquire(second, 1_001), "Request cooldowns must be isolated by player");
        limiter.clear(first);
        require(limiter.tryAcquire(first, 1_501), "Disconnect cleanup must clear request cooldown state");

        int[] actions = {0};
        int[] fallbackCooldowns = {0};
        SubAbilityCooldownPolicy.Result blocked = SubAbilityCooldownPolicy.activate(
            20, false, false, 40, () -> { actions[0]++; return true; }, () -> 0,
            () -> fallbackCooldowns[0]++);
        require(blocked == SubAbilityCooldownPolicy.Result.COOLDOWN && actions[0] == 0,
            "A cooling-down sub-ability must be rejected before its effect runs");

        SubAbilityCooldownPolicy.Result activated = SubAbilityCooldownPolicy.activate(
            0, false, false, 40, () -> { actions[0]++; return true; }, () -> 0,
            () -> fallbackCooldowns[0]++);
        require(activated == SubAbilityCooldownPolicy.Result.ACTIVATED && fallbackCooldowns[0] == 1,
            "Successful abilities without internal cooldowns must receive a fallback cooldown");

        SubAbilityCooldownPolicy.Result internalCooldown = SubAbilityCooldownPolicy.activate(
            0, false, false, 40, () -> true, () -> 30, () -> fallbackCooldowns[0]++);
        require(internalCooldown == SubAbilityCooldownPolicy.Result.ACTIVATED && fallbackCooldowns[0] == 1,
            "An ability's own cooldown must not be overwritten by the fallback");

        SubAbilityCooldownPolicy.Result deactivated = SubAbilityCooldownPolicy.activate(
            20, true, true, 40, () -> true, () -> 20, () -> fallbackCooldowns[0]++);
        require(deactivated == SubAbilityCooldownPolicy.Result.ACTIVATED && fallbackCooldowns[0] == 1,
            "An active toggle must be allowed to turn off without restarting cooldown");

        SubAbilityCooldownPolicy.Result toggleBlocked = SubAbilityCooldownPolicy.activate(
            20, true, false, 40, () -> { actions[0]++; return true; }, () -> 0,
            () -> fallbackCooldowns[0]++);
        require(toggleBlocked == SubAbilityCooldownPolicy.Result.COOLDOWN && actions[0] == 1,
            "An inactive toggle must not be activated during its cooldown");

        SubAbilityCooldownPolicy.Result failed = SubAbilityCooldownPolicy.activate(
            0, false, false, 40, () -> false, () -> 0, () -> fallbackCooldowns[0]++);
        require(failed == SubAbilityCooldownPolicy.Result.FAILED && fallbackCooldowns[0] == 1,
            "Failed activations must not receive a fallback cooldown");

        SubAbility sparseLevels = new SubAbility("sparse_test", "Sparse Test", "", 1, 0) {
            {
                manaCost[1] = 12;
                manaCost[2] = 9;
                cooldown[1] = 100;
            }
            @Override
            public boolean activate(ServerPlayer player, QuirkComponent component, int level) { return true; }
        };
        require(sparseLevels.getManaCost(1) == 12
                && sparseLevels.getManaCost(2) == 9
                && sparseLevels.getManaCost(3) == 9,
            "Unspecified higher mana levels must inherit the most recently configured cost");
        require(sparseLevels.getCooldownTicks(1) == 100
                && sparseLevels.getCooldownTicks(2) == 100
                && sparseLevels.getCooldownTicks(3) == 100,
            "Unspecified higher cooldown levels must inherit the most recently configured cooldown");
        require(sparseLevels.getMpUpgradeCost(-1) == 0,
            "Invalid negative MP upgrade indices must not index outside the cost table");

        SubAbility freeToggle = new SubAbility("free_test", "Free Test", "", 1, 0) {
            {
                manaCost[1] = 0;
                cooldown[1] = 20;
                cooldown[2] = 10;
                cooldown[3] = 0;
            }
            @Override
            public boolean activate(ServerPlayer player, QuirkComponent component, int level) { return true; }
        };
        require(freeToggle.getManaCost(3) == 0 && freeToggle.getCooldownTicks(3) == 10,
            "Explicitly free mana must remain free while cooldowns inherit the previous positive tier");

        SubAbility cloneSacrifice = new ClonesQuirk().getSubAbilities().stream()
            .filter(ability -> ability.getId().equals("clone_sacrifice"))
            .findFirst().orElseThrow();
        require(cloneSacrifice.getManaCost(1) == 10
                && cloneSacrifice.getManaCost(2) == 10
                && cloneSacrifice.getManaCost(3) == 10,
            "Clone Sacrifice's configured mana cost must not become free after upgrading");

        SubAbility extendedBrainwash = new BrainwashingQuirk().getSubAbilities().stream()
            .filter(ability -> ability.getId().equals("extended_hold_bw"))
            .findFirst().orElseThrow();
        require(extendedBrainwash.getCooldownTicks(1) == 200
                && extendedBrainwash.getCooldownTicks(2) == 200
                && extendedBrainwash.getCooldownTicks(3) == 200,
            "Extended Brainwash must retain its cooldown at upgraded tiers");

        require(SuperwarsPermission.UNIVERSAL_RASENGAN.equals(UniversalAbilityPermissions.nodeFor("rasengan"))
                && SuperwarsPermission.UNIVERSAL_CHIDORI.equals(UniversalAbilityPermissions.nodeFor("chidori"))
                && SuperwarsPermission.UNIVERSAL_SHADOW_CLONE.equals(UniversalAbilityPermissions.nodeFor("shadow_clone"))
                && SuperwarsPermission.UNIVERSAL_INFINITE_VOID.equals(UniversalAbilityPermissions.nodeFor("infinite_void"))
                && SuperwarsPermission.UNIVERSAL_MAL_SHRINE.equals(UniversalAbilityPermissions.nodeFor("malevolent_shrine"))
                && UniversalAbilityPermissions.nodeFor("unknown") == null,
            "All Universal Abilities need individual permission nodes; unknown IDs fail closed");

        System.out.println("PASS: ability timing, limits, cooldowns, permissions, and real sub-ability tiers are validated");
    }

    private static void expectTicks(OptionalInt actual, int expected, String message) {
        require(actual.isPresent() && actual.getAsInt() == expected,
            message + " (expected " + expected + ", got " + actual + ")");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
