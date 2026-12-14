package net.samplecraft.superwars.network;

import java.util.OptionalInt;
import java.util.UUID;
import net.samplecraft.superwars.quirk.base.SubAbilityCooldownPolicy;

/** Dependency-free regression tests for server-authoritative ability hold timing. */
public final class AbilityChargeTrackerSelfTest {
    private AbilityChargeTrackerSelfTest() {}

    public static void main(String[] args) {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        require(AbilityChargeTracker.finish(first, "primary", 10).isEmpty(),
            "A release without a server-observed start must not activate an ability");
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

        require(SubAbilityCooldownPolicy.canActivate(0, false, false),
            "Ready non-toggle sub-abilities should be usable");
        require(!SubAbilityCooldownPolicy.canActivate(20, false, false),
            "Non-toggle sub-abilities must honor their cooldown");
        require(!SubAbilityCooldownPolicy.canActivate(20, true, false),
            "A cooling-down toggle must not be activated");
        require(SubAbilityCooldownPolicy.canActivate(20, true, true),
            "An active toggle must remain deactivatable during cooldown");
        require(SubAbilityCooldownPolicy.shouldStartCooldown(true, false)
                && !SubAbilityCooldownPolicy.shouldStartCooldown(false, false)
                && !SubAbilityCooldownPolicy.shouldStartCooldown(true, true),
            "Cooldowns should begin on activation, not failed attempts or toggle deactivation");

        System.out.println("PASS: ability timing and per-action cooldown policies are bounded");
    }

    private static void expectTicks(OptionalInt actual, int expected, String message) {
        require(actual.isPresent() && actual.getAsInt() == expected,
            message + " (expected " + expected + ", got " + actual + ")");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
