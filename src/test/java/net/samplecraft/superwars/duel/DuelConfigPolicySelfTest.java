package net.samplecraft.superwars.duel;

/** Dependency-free boundary checks for duel timing, wager, and defeat settings. */
public final class DuelConfigPolicySelfTest {
    private DuelConfigPolicySelfTest() {}

    public static void main(String[] args) {
        require(DuelConfigPolicy.challengeLifetimeTicks(1) == 20
                && DuelConfigPolicy.challengeLifetimeTicks(3_600) == 72_000,
            "Challenge expiry must convert configured seconds to server ticks");
        require(DuelConfigPolicy.challengeLifetimeTicks(0) == 600
                && DuelConfigPolicy.challengeLifetimeTicks(Integer.MAX_VALUE) == 600,
            "Invalid challenge expiry must use the documented default");
        require(DuelConfigPolicy.warmupTicks(0) == 0 && DuelConfigPolicy.warmupTicks(1_200) == 1_200
                && DuelConfigPolicy.warmupTicks(-1) == 80 && DuelConfigPolicy.warmupTicks(1_201) == 80,
            "Warmup settings must accept valid bounds and safely repair invalid values");
        require(DuelConfigPolicy.warmupEffectTicks(0) == 1
                && DuelConfigPolicy.warmupEffectTicks(1_200) == 1_200
                && DuelConfigPolicy.warmupEffectTicks(-1) == 80,
            "Warmup effects must last through the configured countdown, including an immediate-start duel");
        var arenaConfig = new net.samplecraft.superwars.config.DuelsConfig();
        require(DuelConfigPolicy.canStartInPlace(true, arenaConfig)
                && !DuelConfigPolicy.canStartInPlace(false, arenaConfig),
            "Players in different dimensions must not start an in-place duel without an arena");
        arenaConfig.arenaPos1Y = 64;
        arenaConfig.arenaPos2Y = 64;
        require(DuelConfigPolicy.canStartInPlace(false, arenaConfig),
            "A complete configured arena must permit duels across dimensions");
        require(DuelConfigPolicy.maxDurationTicks(120) == 2_400
                && DuelConfigPolicy.maxDurationTicks(0) == 2_400,
            "Duel duration must honor valid config and default invalid values");
        require(DuelConfigPolicy.betWithinLimit(500, 500)
                && !DuelConfigPolicy.betWithinLimit(501, 500)
                && DuelConfigPolicy.betWithinLimit(Integer.MAX_VALUE, 0)
                && !DuelConfigPolicy.betWithinLimit(0, 0)
                && DuelConfigPolicy.betWithinLimit(500, -1),
            "Configured max bets must be enforced, with zero retaining its documented unlimited meaning");
        require(DuelConfigPolicy.defeatHealthThreshold(6f) == 6f
                && DuelConfigPolicy.defeatHealthThreshold(Float.NaN) == 4f
                && DuelConfigPolicy.defeatHealthThreshold(-1f) == 4f,
            "Defeat threshold must honor valid settings and recover from malformed values");
        var duelConfig = new net.samplecraft.superwars.config.DuelsConfig();
        require(DuelConfigPolicy.drawReward(0) == 0
                && DuelConfigPolicy.drawReward(25) == 25
                && DuelConfigPolicy.drawReward(-1) == 15
                && DuelConfigPolicy.drawReward(Integer.MAX_VALUE) == 15,
            "Draw rewards must use the dedicated config value and reject unsafe amounts");
        require(DuelConfigPolicy.isolateDamage(duelConfig)
                && DuelConfigPolicy.broadcastResults(duelConfig)
                && DuelConfigPolicy.broadcastEloChanges(duelConfig),
            "Missing or default duel config must preserve safe combat and broadcast defaults");
        duelConfig.isolateDuelDamage = false;
        duelConfig.broadcastResults = false;
        duelConfig.broadcastEloChanges = false;
        require(!DuelConfigPolicy.isolateDamage(duelConfig)
                && !DuelConfigPolicy.broadcastResults(duelConfig)
                && !DuelConfigPolicy.broadcastEloChanges(duelConfig),
            "Duel damage isolation and result broadcasting settings must be honored");
        System.out.println("PASS: duel runtime config boundaries are enforced");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
