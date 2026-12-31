package net.samplecraft.superwars.network;

import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.permission.SuperwarsPermission;
import net.samplecraft.superwars.permission.UniversalAbilityPermissions;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.quirk.base.SubAbilityCooldownPolicy;
import net.samplecraft.superwars.quirk.impl.BrainwashingQuirk;
import net.samplecraft.superwars.quirk.impl.ClonesQuirk;
import net.samplecraft.superwars.registry.QuirkRegistry;

import java.util.OptionalInt;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** Regression tests for server-authoritative timing, request guards, and sub-ability tiers. */
public final class AbilityChargeTrackerSelfTest {
    private AbilityChargeTrackerSelfTest() {}

    public static void main(String[] args) throws InterruptedException {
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
        verifyMalformedPayloadFuzz();
        verifyActiveNumericDataAccessors();
        verifyChargeAwareSubAbilityEntryPoint();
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
        require(!limiter.tryAcquire(first, 1_400)
                && !limiter.tryAcquire(first, 1_501),
            "Out-of-order timestamps must not bypass the cooldown or move its accepted-time marker backward");
        require(limiter.tryAcquire(second, 1_001), "Request cooldowns must be isolated by player");
        limiter.clear(first);
        require(limiter.tryAcquire(first, 1_501), "Disconnect cleanup must clear request cooldown state");
        verifyConcurrentRateLimiter(first);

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

        verifyAllRegisteredSubAbilityTiers();

        require(SuperwarsPermission.UNIVERSAL_RASENGAN.equals(UniversalAbilityPermissions.nodeFor("rasengan"))
                && SuperwarsPermission.UNIVERSAL_CHIDORI.equals(UniversalAbilityPermissions.nodeFor("chidori"))
                && SuperwarsPermission.UNIVERSAL_SHADOW_CLONE.equals(UniversalAbilityPermissions.nodeFor("shadow_clone"))
                && SuperwarsPermission.UNIVERSAL_INFINITE_VOID.equals(UniversalAbilityPermissions.nodeFor("infinite_void"))
                && SuperwarsPermission.UNIVERSAL_MAL_SHRINE.equals(UniversalAbilityPermissions.nodeFor("malevolent_shrine"))
                && UniversalAbilityPermissions.nodeFor("unknown") == null,
            "All Universal Abilities need individual permission nodes; unknown IDs fail closed");

        System.out.println("PASS: ability timing, limits, cooldowns, permissions, and real sub-ability tiers are validated");
    }

    private static void verifyAllRegisteredSubAbilityTiers() {
        QuirkRegistry.register();
        require(QuirkRegistry.getCount() == 52,
            "The test registry must contain every playable Quirk before checking ability configs");
        java.util.Set<String> quirkIds = new java.util.HashSet<>();
        int[] expectedUpgradeCosts = {50, 70, 100, 150, 200, 250, 300, 350, 400, 0};
        for (Quirk quirk : QuirkRegistry.getAll()) {
            require(quirk.getId() != null && !quirk.getId().isBlank() && quirkIds.add(quirk.getId()),
                "Quirk IDs must be non-empty and unique: " + quirk.getId());
            require(quirk.getDisplayName() != null && !quirk.getDisplayName().isBlank()
                    && quirk.getTier() != null,
                "Every registered Quirk must have a display name and tier: " + quirk.getId());
            for (int level = 1; level <= expectedUpgradeCosts.length; level++) {
                require(quirk.getLevelUpCost(level) == expectedUpgradeCosts[level - 1],
                    "Quirk level-up cost mismatch at level " + level + " for " + quirk.getId());
            }
            require(quirk.getLevelUpCost(0) == 0 && quirk.getLevelUpCost(11) == 0,
                "Out-of-range Quirk levels must not have upgrade costs: " + quirk.getId());
        }
        require(quirkIds.size() == QuirkRegistry.getAllIds().size()
                && QuirkRegistry.getAllIds().containsAll(quirkIds),
            "The public Quirk ID list must match the unique playable registry entries");
        int checkedAbilities = 0;
        for (Quirk quirk : QuirkRegistry.getAll()) {
            java.util.Set<String> ids = new java.util.HashSet<>();
            java.util.Set<Integer> slots = new java.util.HashSet<>();
            for (SubAbility ability : quirk.getSubAbilities()) {
                require(ability.getId() != null && !ability.getId().isBlank() && ids.add(ability.getId()),
                    "Sub-ability IDs must be non-empty and unique within " + quirk.getId());
                require(ability.getId().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 32,
                    "Sub-ability IDs must fit the network upgrade payload limit: " + ability.getId());
                require(ability.getSlotIndex() >= 0 && ability.getSlotIndex() <= 3
                        && slots.add(ability.getSlotIndex()),
                    "Sub-ability slots must be unique and map to one of the four keys: " + quirk.getId());
                require(ability.getRequiredLevel() >= 1 && ability.getRequiredLevel() <= 10,
                    "Sub-ability unlock levels must be in the supported Quirk level range: " + ability.getId());
                for (int level = 1; level <= 3; level++) {
                    float manaCost = ability.getManaCost(level);
                    require(Float.isFinite(manaCost) && manaCost >= 0,
                        "Mana costs must be finite and non-negative: " + quirk.getId() + "/" + ability.getId());
                    require(ability.getCooldownTicks(level) >= 0,
                        "Cooldowns must be non-negative: " + quirk.getId() + "/" + ability.getId());
                    require(ability.getMpUpgradeCost(level) >= 0,
                        "Upgrade costs must be non-negative: " + quirk.getId() + "/" + ability.getId());
                }
                checkedAbilities++;
            }
        }
        require(checkedAbilities > 0, "The Quirk registry must expose playable sub-abilities");
        System.out.println("PASS: all " + checkedAbilities + " sub-abilities across 52 Quirks have valid IDs, slots, and upgrade tiers");
    }

    private static void verifyChargeAwareSubAbilityEntryPoint() {
        SubAbility chargeAbility = new SubAbility("charge_probe", "Charge Probe", "", 1, 0) {
            @Override
            public boolean activate(ServerPlayer player, QuirkComponent component, int level) {
                return false; // A charged ability must not accidentally use this legacy path.
            }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent component, int level, int held) {
                return held >= 40;
            }
        };
        require(!chargeAbility.activate(null, null, 1, 39)
                && chargeAbility.activate(null, null, 1, 40),
            "Sub-ability dispatch must expose the server-measured hold duration to charge-aware abilities");
        require(!chargeAbility.activate(null, null, 1),
            "Legacy direct activation must remain available without fabricating a charge duration");
        System.out.println("PASS: charged sub-abilities receive server-measured hold duration");
    }

    private static void verifyActiveNumericDataAccessors() {
        QuirkComponent component = new QuirkComponent();
        component.setActiveData("float", Float.valueOf(1.25f));
        component.setActiveData("double", Integer.valueOf(7));
        component.setActiveData("int", Double.valueOf(9.8));
        component.setActiveData("text", "not numeric");

        require(component.getActiveFloat("float") == 1.25f,
            "Float active data must be read without relying on a particular boxed numeric type");
        require(component.getActiveDouble("double") == 7d,
            "Integer active data must safely convert to double");
        require(component.getActiveInt("int") == 9,
            "Double active data must safely convert to int");
        require(component.getActiveFloat("text") == 0f
                && component.getActiveDouble("missing") == 0d
                && component.getActiveInt("missing") == 0,
            "Missing and nonnumeric active data must safely fall back to zero");
        System.out.println("PASS: active ability data converts safely across numeric wrapper types");
    }

    private static void verifyMalformedPayloadFuzz() {
        Random random = new Random(0x5355504552574152L);
        int attempts = 8_000;
        for (int i = 0; i < attempts; i++) {
            byte[] payload = new byte[random.nextInt(514)];
            random.nextBytes(payload);
            // Random/truncated/malformed UTF-8, booleans, and integers must never escape the decoder.
            SuperwarsNetwork.decodePayload(payload, buf -> {
                String text = buf.readUtf(128);
                boolean flag = SuperwarsNetwork.readStrictBoolean(buf);
                int value = buf.readInt();
                return text.length() + (flag ? 1 : 0) + value;
            });
        }

        for (int value = 0; value <= 255; value++) {
            var decoded = SuperwarsNetwork.decodePayload(new byte[]{(byte) value},
                SuperwarsNetwork::readStrictBoolean);
            require(decoded.isPresent() == (value <= 1),
                "Strict boolean parser must accept exactly the two canonical byte values");
        }
        System.out.println("PASS: " + attempts + " deterministic malformed network payloads rejected safely");
    }

    private static void verifyConcurrentRateLimiter(UUID playerId) throws InterruptedException {
        int contenders = 48;
        RequestRateLimiter limiter = new RequestRateLimiter(500);
        CountDownLatch ready = new CountDownLatch(contenders);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger accepted = new AtomicInteger();
        Thread[] threads = new Thread[contenders];
        for (int i = 0; i < contenders; i++) {
            threads[i] = new Thread(() -> {
                ready.countDown();
                try {
                    start.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
                if (limiter.tryAcquire(playerId, 10_000)) accepted.incrementAndGet();
            }, "superwars-rate-limit-test-" + i);
            threads[i].start();
        }
        ready.await();
        start.countDown();
        for (Thread thread : threads) thread.join();
        require(accepted.get() == 1,
            "Concurrent requests for one player must allow exactly one request in the cooldown window");

        RequestRateLimiter rollover = new RequestRateLimiter(500);
        require(rollover.tryAcquire(playerId, Long.MAX_VALUE - 100), "First request near nanoTime rollover should pass");
        require(!rollover.tryAcquire(playerId, Long.MIN_VALUE + 100),
            "A short interval crossing nanoTime rollover must still be rate limited");
        require(rollover.tryAcquire(playerId, Long.MIN_VALUE + 600),
            "A request after the interval across nanoTime rollover should pass");
        System.out.println("PASS: concurrent and nanoTime-rollover request throttling");
    }

    private static void expectTicks(OptionalInt actual, int expected, String message) {
        require(actual.isPresent() && actual.getAsInt() == expected,
            message + " (expected " + expected + ", got " + actual + ")");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
