package net.samplecraft.superwars.network;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.ability.universal.UniversalAbility;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.ManaConfig;
import net.samplecraft.superwars.entity.ShadowCloneEntity;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.registry.AbilityRegistry;
import net.samplecraft.superwars.registry.QuirkRegistry;
import net.samplecraft.superwars.scoreboard.DomainBossBar;
import net.samplecraft.superwars.util.CombatUtil;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Runtime probes for real ServerPlayer ability behavior, invoked only by the CI smoke test. */
public final class ServerAbilityGameplayProbe {
    private record HomingProbeFixture(ServerPlayer player, QuirkComponent component,
                                      ManaComponent mana, Quirk homing, LivingEntity target) {}
    private record BigFistProbeFixture(ServerPlayer player, QuirkComponent component,
                                       ManaComponent mana, SubAbility doubleChop, LivingEntity target) {}
    private record AcidProbeFixture(ServerPlayer player, QuirkComponent component,
                                    ManaComponent mana, SubAbility supernova, LivingEntity target) {}
    private record RasenganProbeFixture(ServerPlayer player, QuirkComponent component,
                                        ManaComponent mana, LivingEntity target) {}
    private record ShadowCloneProbeFixture(ServerPlayer player, QuirkComponent component,
                                           ManaComponent mana) {}
    private record LiveUniversalTargetFixture(String abilityId, ServerPlayer player,
                                              QuirkComponent component, ManaComponent mana,
                                              LivingEntity target) {}

    private ServerAbilityGameplayProbe() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            java.util.concurrent.atomic.AtomicReference<HomingProbeFixture> homingFixture =
                new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicReference<BigFistProbeFixture> bigFistFixture =
                new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicReference<AcidProbeFixture> acidFixture =
                new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicReference<RasenganProbeFixture> rasenganFixture =
                new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicReference<ShadowCloneProbeFixture> shadowCloneFixture =
                new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicReference<LiveUniversalTargetFixture> chidoriFixture =
                new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicReference<LiveUniversalTargetFixture> infiniteVoidFixture =
                new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicReference<LiveUniversalTargetFixture> shrineFixture =
                new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicInteger stage = new java.util.concurrent.atomic.AtomicInteger();
            ServerTickEvents.END_SERVER_TICK.register(tickServer -> {
                if (tickServer != server || stage.get() >= 3) return;
                if (homingFixture.get() == null || bigFistFixture.get() == null
                        || acidFixture.get() == null || rasenganFixture.get() == null
                        || shadowCloneFixture.get() == null || chidoriFixture.get() == null
                        || infiniteVoidFixture.get() == null || shrineFixture.get() == null) {
                    // Spawn all cases on one completed tick, then test after entity sections have indexed them.
                    if (homingFixture.get() == null) homingFixture.set(prepareHomingProbeFixture(server));
                    if (bigFistFixture.get() == null) bigFistFixture.set(prepareBigFistProbeFixture(server));
                    if (acidFixture.get() == null) acidFixture.set(prepareAcidProbeFixture(server));
                    if (rasenganFixture.get() == null) rasenganFixture.set(prepareRasenganProbeFixture(server));
                    if (shadowCloneFixture.get() == null) shadowCloneFixture.set(prepareShadowCloneProbeFixture(server));
                    if (chidoriFixture.get() == null) chidoriFixture.set(prepareLiveUniversalTargetFixture(
                        server, "chidori-live-target-impact", "chidori", 8.5, 8.5));
                    if (infiniteVoidFixture.get() == null) infiniteVoidFixture.set(prepareLiveUniversalTargetFixture(
                        server, "infinite-void-live-target-tick", "infinite_void", 8.5, 8.5));
                    if (shrineFixture.get() == null) shrineFixture.set(prepareLiveUniversalTargetFixture(
                        server, "malevolent-shrine-live-target-slash", "malevolent_shrine", 8.5, 8.5));
                    return;
                }
                if (stage.compareAndSet(0, 1)) {
                    verifyHomingPrimaryDamagesNearbyTarget(tickServer, homingFixture.get());
                    verifyBigFistDoubleChopDamagesNearbyTarget(tickServer, bigFistFixture.get());
                    verifyAcidSupernovaDamagesAndPoisonsNearbyTarget(acidFixture.get());
                    verifyChargedRasenganDamagesAndRootsTarget(rasenganFixture.get());
                    verifyChidoriLiveTargetImpact(chidoriFixture.get());
                    verifyInfiniteVoidLiveTargetTick(infiniteVoidFixture.get());
                    verifyMalevolentShrineLiveTargetSlash(shrineFixture.get());
                    activateShadowCloneFromNetwork(shadowCloneFixture.get());
                    return;
                }
                if (stage.compareAndSet(1, 2)) {
                    verifyShadowCloneEntitiesAfterWorldTick(shadowCloneFixture.get());
                    runAllGameplayProbes(tickServer);
                    homingFixture.get().target().discard();
                    homingFixture.get().player().discard();
                    bigFistFixture.get().target().discard();
                    bigFistFixture.get().player().discard();
                    acidFixture.get().target().discard();
                    acidFixture.get().player().discard();
                    rasenganFixture.get().target().discard();
                    rasenganFixture.get().player().discard();
                    ServerLevel world = tickServer.overworld();
                    world.getEntitiesOfClass(ShadowCloneEntity.class,
                        shadowCloneFixture.get().player().getBoundingBox().inflate(16), clone -> true)
                        .forEach(Entity::discard);
                    shadowCloneFixture.get().player().discard();
                    stage.set(3);
                }
            });
        });
    }

    private static void runAllGameplayProbes(MinecraftServer server) {
        SuperwarsMain.LOGGER.info("[CI gameplay] Starting exhaustive ability runtime probe.");
        verifyInvalidUniversalLevelsRejected(server);
        verifyUniversalUpgradeTransactions(server);
        verifyHardeningAndDash(server);
        verifyChargedHomingSubAbility(server);
        verifyHalfColdHoldThreshold(server);
        int primaryCount = 0;
        int primaryAttemptCount = 0;
        int primarySuccessCount = 0;
        Set<String> primarySuccessIds = new HashSet<>();
        int subAbilityTierAttemptCount = 0;
        int subAbilityTierSuccessCount = 0;
        int universalTierCount = 0;
        Set<String> universalIds = new HashSet<>();
        int expectedUniversalTierCount = 0;
        for (UniversalAbility ability : AbilityRegistry.getAll()) {
            require(ability.getId() != null && !ability.getId().isBlank() && universalIds.add(ability.getId()),
                "Universal Ability IDs must be non-empty and unique");
            require(ability.getUnlockCost() >= 0 && ability.getMaxLevel() > 0,
                "Universal Ability unlock cost and maximum level must be valid: " + ability.getId());
            expectedUniversalTierCount += ability.getMaxLevel();
            for (int level = 1; level <= ability.getMaxLevel(); level++) {
                require(Float.isFinite(ability.getManaCost(level)) && ability.getManaCost(level) >= 0f,
                    "Universal Ability Mana must be finite and non-negative: " + ability.getId() + " level " + level);
                require(Float.isFinite(ability.getDamage(level)) && ability.getDamage(level) >= 0f,
                    "Universal Ability damage must be finite and non-negative: " + ability.getId() + " level " + level);
                require(ability.getCooldownTicks(level) >= 0 && ability.getMpUpgradeCost(level) >= 0,
                    "Universal Ability cooldown and MP tier costs must be non-negative: " + ability.getId() + " level " + level);
            }
        }
        require(universalIds.size() == 5 && expectedUniversalTierCount == 20,
            "The full Universal Ability catalog must include five abilities and twenty upgrade tiers");
        ServerLevel world = server.overworld();

        for (Quirk quirk : QuirkRegistry.getAll()) {
            for (int quirkLevel : new int[]{1, 10}) {
                ServerPlayer primaryPlayer = fakePlayer(world, "quirk-primary-" + quirk.getId() + "-" + quirkLevel);
                QuirkComponent primaryState = QuirkComponent.get(primaryPlayer);
                primaryState.setQuirk(quirk.getId());
                primaryState.setQuirkLevel(quirkLevel);
                prepareMana(primaryPlayer);
                primaryPlayer.tickCount = 1;
                SuperwarsMain.LOGGER.info(
                    "[CI gameplay] Running Quirk primary {} at level {}.", quirk.getId(), quirkLevel);
                try {
                    require(quirk.activate(primaryPlayer, primaryState, 1_200),
                        "Quirk primary must activate with full Mana and maximum charge: "
                            + quirk.getId() + " level " + quirkLevel);
                    primarySuccessCount++;
                    primarySuccessIds.add(quirk.getId());
                    quirk.tickActive(primaryPlayer, primaryState);
                } catch (Throwable error) {
                    throw new IllegalStateException(
                        "Quirk primary runtime probe failed for " + quirk.getId() + " level " + quirkLevel, error);
                }
                primaryAttemptCount++;
                cleanupNearbyEntities(world, primaryPlayer);
            }

            for (SubAbility subAbility : quirk.getSubAbilities()) {
                for (int upgradeLevel = 1; upgradeLevel <= 3; upgradeLevel++) {
                    ServerPlayer player = fakePlayer(world,
                        "sub-" + quirk.getId() + "-" + subAbility.getId() + "-" + upgradeLevel);
                    QuirkComponent component = QuirkComponent.get(player);
                    component.setQuirk(quirk.getId());
                    component.setQuirkLevel(10);
                    component.setSubAbilityLevel(subAbility.getId(), upgradeLevel);
                    ManaComponent mana = prepareMana(player);
                    player.tickCount = 1;
                    try {
                        // Establish the Quirk's ordinary toggle/state when a sub-ability depends
                        // on its parent, then replenish Mana so the requested tier is testable.
                        require(quirk.activate(player, component, 1_200),
                            "Parent Quirk must activate before its sub-ability probe: " + quirk.getId());
                        mana.restoreFull();
                        require(subAbility.activate(player, component, upgradeLevel, 1_200),
                            "Sub-ability must activate at its configured tier: " + quirk.getId() + "/"
                                + subAbility.getId() + " level " + upgradeLevel);
                        subAbilityTierSuccessCount++;
                        subAbility.tickActive(player, component, upgradeLevel);
                        quirk.tickActive(player, component);
                    } catch (Throwable error) {
                        throw new IllegalStateException(
                            "Sub-ability runtime probe failed for " + quirk.getId() + "/"
                                + subAbility.getId() + " upgrade level " + upgradeLevel, error);
                    } finally {
                        cleanupNearbyEntities(world, player);
                    }
                    subAbilityTierAttemptCount++;
                }
            }
            primaryCount++;
            SuperwarsMain.LOGGER.info(
                "[CI gameplay] Quirk probe progress: {}/{} primaries, {} sub-ability tiers attempted.",
                primaryCount, QuirkRegistry.getAll().size(), subAbilityTierAttemptCount);
        }

        for (UniversalAbility ability : AbilityRegistry.getAll()) {
            for (int level = 1; level <= ability.getMaxLevel(); level++) {
                ServerPlayer player = fakePlayer(world, "universal-" + ability.getId() + "-" + level);
                QuirkComponent component = QuirkComponent.get(player);
                component.setUniversalAbilityLevel(ability.getId(), level);
                ManaComponent mana = prepareMana(player);
                player.tickCount = 1;
                try {
                    int minimumCharge = minimumUniversalCharge(ability.getId());
                    if (level == 1 && minimumCharge > 0) {
                        float manaBeforeUndercharge = mana.getCurrentMana();
                        require(!ability.activate(player, component, level, minimumCharge - 1),
                            "Universal ability must reject a hold one tick below its charge threshold: "
                                + ability.getId());
                        require(mana.getCurrentMana() == manaBeforeUndercharge,
                            "Undercharged Universal Ability attempts must not consume Mana: " + ability.getId());
                    }
                    int heldTicks = level == 1 && minimumCharge > 0 ? minimumCharge : 40;
                    require(ability.activate(player, component, level, heldTicks),
                        "Universal ability should activate with full Mana at its charge threshold: "
                            + ability.getId() + " level " + level);
                    universalTierCount++;
                    ability.tickActive(player, component, level);
                } catch (Throwable error) {
                    throw new IllegalStateException(
                        "Universal ability runtime probe failed for " + ability.getId() + " level " + level, error);
                } finally {
                    DomainBossBar.remove(player.getUUID());
                    if (ability.getId().equals("infinite_void")) {
                        net.samplecraft.superwars.ability.universal.InfiniteVoidAbility.ACTIVE_DOMAINS
                            .remove(player.getUUID());
                    } else if (ability.getId().equals("malevolent_shrine")) {
                        net.samplecraft.superwars.ability.universal.MalevolentShrineAbility.ACTIVE_DOMAINS
                            .remove(player.getUUID());
                    }
                }
                cleanupNearbyEntities(world, player);
                SuperwarsMain.LOGGER.info(
                    "[CI gameplay] Universal-ability probe progress: {}/20 tiers; latest {}/{}.",
                    universalTierCount, ability.getId(), level);
            }
        }

        int expectedSubAbilities = QuirkRegistry.getAll().stream()
            .mapToInt(quirk -> quirk.getSubAbilities().size()).sum();
        require(primaryCount == 52, "Expected runtime coverage for all 52 registered Quirk primaries");
        require(primaryAttemptCount == 104, "Every Quirk primary must be exercised at levels 1 and 10");
        require(primarySuccessIds.size() == primaryCount,
            "Every registered Quirk primary must activate successfully at least once with full Mana and full charge");
        require(subAbilityTierAttemptCount == expectedSubAbilities * 3,
            "Every registered sub-ability must receive runtime activation attempts at all three upgrade tiers");
        require(subAbilityTierSuccessCount == expectedSubAbilities * 3,
            "Every registered sub-ability tier must activate successfully with parent state and full Mana");
        require(universalTierCount == 20,
            "All five Universal Abilities must be activated and ticked at every upgrade tier");
        verifyPlayerStatsDirtyFlush(server);
        SuperwarsMain.LOGGER.info(
            "[CI gameplay] All {} Quirk primaries were exercised at levels 1 and 10 ({} of {} activated), all {} of {} registered sub-ability tiers activated, and all {} Universal-Ability tiers activated and ticked without runtime exceptions.",
            primaryCount, primarySuccessCount, primaryAttemptCount, subAbilityTierSuccessCount,
            subAbilityTierAttemptCount, universalTierCount);
    }

    private static void verifyPlayerStatsDirtyFlush(MinecraftServer server) {
        ServerPlayer damageSource = fakePlayer(server.overworld(), "player-stats-dirty-flush-probe");
        damageSource.setPos(400.5, 64.0, 400.5);
        UUID playerId = damageSource.getUUID();
        String uuid = playerId.toString();
        LivingEntity target = spawnCombatProbeTarget(server.overworld(), damageSource);
        net.samplecraft.superwars.stats.PlayerStatsManager.onMobKill(playerId);
        net.samplecraft.superwars.stats.PlayerStatsManager.flushAll(server);
        require(net.samplecraft.superwars.database.PlayerStatsTable.get(uuid).isEmpty(),
            "A failed stat flush for a missing player row must not silently create or discard data");

        net.samplecraft.superwars.database.PlayerStatsTable.ensureExists(uuid, "SuperwarsStatsProbe");
        var before = net.samplecraft.superwars.database.PlayerStatsTable.get(uuid)
            .orElseThrow(() -> new AssertionError("Stats probe row must exist before retrying dirty counters"));

        net.samplecraft.superwars.stats.PlayerStatsManager.onQuirkAssigned(playerId);
        float targetHealthBefore = target.getHealth();
        CombatUtil.dealDamage(target, damageSource, 2.5f);
        require(target.getHealth() < targetHealthBefore,
            "CombatUtil must apply probe damage before it can be counted in player stats");
        net.samplecraft.superwars.stats.PlayerStatsManager.onDamageDealt(playerId, 0.04f);
        net.samplecraft.superwars.stats.PlayerStatsManager.onDamageDealt(playerId, Float.NaN);
        net.samplecraft.superwars.stats.PlayerStatsManager.onDamageDealt(playerId, -1f);
        net.samplecraft.superwars.stats.PlayerStatsManager.flushAll(server);
        // The tenths-of-a-heart remainder must survive one flush and combine with later damage.
        net.samplecraft.superwars.stats.PlayerStatsManager.onDamageDealt(playerId, 0.06f);
        net.samplecraft.superwars.stats.PlayerStatsManager.flushAll(server);

        var after = net.samplecraft.superwars.database.PlayerStatsTable.get(uuid)
            .orElseThrow(() -> new AssertionError("Stats probe row must remain readable after flushing"));
        require(after.kills == before.kills + 1,
            "Dirty player kill counters must persist exactly once: before=" + before.kills + ", after=" + after.kills);
        require(after.quirkAssigns == before.quirkAssigns + 1,
            "Dirty Quirk-assignment counters must persist exactly once");
        require(after.totalDmg == before.totalDmg + 26,
            "Dirty damage counters must preserve sub-tenth remainder and ignore malformed values: before="
                + before.totalDmg + ", after=" + after.totalDmg);
        require(after.peakDmg == Math.max(before.peakDmg, 2.5),
            "Peak damage must persist as the largest raw heart amount: before="
                + before.peakDmg + ", after=" + after.peakDmg);
        try (java.sql.Connection connection = net.samplecraft.superwars.database.SuperwarsDatabase.get();
             java.sql.PreparedStatement delete = connection.prepareStatement(
                 "DELETE FROM player_stats WHERE uuid = ?")) {
            delete.setString(1, uuid);
            require(delete.executeUpdate() == 1, "The temporary stats probe row must be cleaned up");
        } catch (java.sql.SQLException e) {
            throw new AssertionError("Could not remove the temporary player-stats probe row", e);
        } finally {
            target.discard();
            damageSource.discard();
        }
        SuperwarsMain.LOGGER.info("[CI gameplay] Player-stat dirty counters flushed, retried, and verified in the active database.");
    }

    private static LiveUniversalTargetFixture prepareLiveUniversalTargetFixture(
            MinecraftServer server, String label, String abilityId, double x, double z) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fakePlayer(world, label);
        double y = switch (abilityId) {
            case "chidori" -> 64.0;
            case "infinite_void" -> 144.0;
            case "malevolent_shrine" -> 224.0;
            default -> throw new IllegalArgumentException("Unsupported live universal probe: " + abilityId);
        };
        player.setPos(x, y, z);
        world.setChunkForced(player.blockPosition().getX() >> 4,
            player.blockPosition().getZ() >> 4, true);
        world.getChunkAt(player.blockPosition());
        QuirkComponent component = QuirkComponent.get(player);
        component.setUniversalAbilityLevel(abilityId, 4);
        ManaComponent mana = prepareMana(player);
        double targetOffset = abilityId.equals("chidori") ? 0.5 : 2.0;
        LivingEntity target = spawnCombatProbeTarget(world,
            player.position().add(targetOffset, 0.0, 0.0));
        require(world.hasChunkAt(target.blockPosition()),
            "Live universal-ability target fixture must remain in a loaded chunk: " + abilityId);
        return new LiveUniversalTargetFixture(abilityId, player, component, mana, target);
    }

    private static void verifyChidoriLiveTargetImpact(LiveUniversalTargetFixture fixture) {
        ServerPlayer player = fixture.player();
        QuirkComponent component = fixture.component();
        ManaComponent mana = fixture.mana();
        LivingEntity target = fixture.target();
        var ability = AbilityRegistry.get(fixture.abilityId());
        float manaBefore = mana.getCurrentMana();
        try {
            List<LivingEntity> inRadius = CombatUtil.getEntitiesInRadius(
                (ServerLevel) player.level(), player.position(), 1.5, player);
            require(inRadius.contains(target),
                "Chidori probe target must be visible to the live radius query before activation: candidates="
                    + inRadius.size() + ", entityLookup="
                    + (((ServerLevel) player.level()).getEntity(target.getUUID()) == target)
                    + ", chunkLoaded=" + player.level().hasChunkAt(target.blockPosition())
                    + ", removed=" + target.isRemoved());
            AbilityActivationHandler.handleInput(player, "ua1", true, 100);
            AbilityActivationHandler.handleInput(player, "ua1", false, 114);
            require(mana.getCurrentMana() == manaBefore
                    && component.getCooldownTicks("ua_chidori") == 0,
                "A network-dispatched undercharged Chidori must not consume Mana or start cooldown");
            AbilityActivationHandler.handleInput(player, "ua1", true, 200);
            AbilityActivationHandler.handleInput(player, "ua1", false, 215);
            require(component.getCooldownTicks("ua_chidori") > 0,
                "A network-dispatched Chidori must activate at its 15-tick minimum charge");
            float targetHealthBefore = target.getHealth();
            ability.tickActive(player, component, 4);
            require(target.getHealth() < targetHealthBefore,
                "Level-4 Chidori must damage its in-radius live target: before=" + targetHealthBefore
                    + ", after=" + target.getHealth() + ", distance=" + player.distanceTo(target)
                    + ", dashTicks=" + component.getActiveData("chidori_dash_ticks"));
            require(target.hasEffect(MobEffects.SLOWNESS) && target.hasEffect(MobEffects.WEAKNESS),
                "Level-4 Chidori must apply Slowness and Weakness on impact: slowness="
                    + target.hasEffect(MobEffects.SLOWNESS) + ", weakness="
                    + target.hasEffect(MobEffects.WEAKNESS));
            require(mana.getCurrentMana() < manaBefore
                    && component.getCooldownTicks("ua_chidori") > 0,
                "A successful Chidori impact must consume Mana and start cooldown");
            SuperwarsMain.LOGGER.info(
                "[CI gameplay] Charged level-4 Chidori damaged and debuffed a live target.");
        } finally {
            AbilityChargeTracker.clear(player.getUUID());
            target.discard();
            player.discard();
        }
    }

    private static void verifyInfiniteVoidLiveTargetTick(LiveUniversalTargetFixture fixture) {
        ServerPlayer player = fixture.player();
        QuirkComponent component = fixture.component();
        ManaComponent mana = fixture.mana();
        LivingEntity target = fixture.target();
        var ability = AbilityRegistry.get(fixture.abilityId());
        float manaBefore = mana.getCurrentMana();
        try {
            require(ability.activate(player, component, 4, 40),
                "Infinite Void must activate at its 40-tick charge threshold");
            float targetHealthBefore = target.getHealth();
            ability.tickActive(player, component, 4);
            require(target.getHealth() < targetHealthBefore
                    && target.hasEffect(MobEffects.SLOWNESS),
                "Infinite Void's first scheduled domain pulse must damage and root a live target");
            require(mana.getCurrentMana() < manaBefore
                    && component.getCooldownTicks("ua_infinite_void") > 0
                    && net.samplecraft.superwars.ability.universal.InfiniteVoidAbility.ACTIVE_DOMAINS
                        .contains(player.getUUID()),
                "Infinite Void activation must consume Mana, start cooldown, and track the active domain");
            component.setActiveData("iv_ticks", 0);
            ability.tickActive(player, component, 4);
            require(!net.samplecraft.superwars.ability.universal.InfiniteVoidAbility.ACTIVE_DOMAINS
                    .contains(player.getUUID()),
                "An expired Infinite Void must be removed from active-domain tracking");
            SuperwarsMain.LOGGER.info(
                "[CI gameplay] Infinite Void's domain pulse damaged and rooted a live target.");
        } finally {
            net.samplecraft.superwars.scoreboard.DomainBossBar.remove(player.getUUID());
            net.samplecraft.superwars.ability.universal.InfiniteVoidAbility.ACTIVE_DOMAINS.remove(player.getUUID());
            target.discard();
            player.discard();
        }
    }

    private static void verifyMalevolentShrineLiveTargetSlash(LiveUniversalTargetFixture fixture) {
        ServerPlayer player = fixture.player();
        QuirkComponent component = fixture.component();
        ManaComponent mana = fixture.mana();
        LivingEntity target = fixture.target();
        var ability = AbilityRegistry.get(fixture.abilityId());
        float manaBefore = mana.getCurrentMana();
        try {
            require(ability.activate(player, component, 4, 40),
                "Malevolent Shrine must activate at its 40-tick charge threshold");
            float targetHealthBefore = target.getHealth();
            ability.tickActive(player, component, 4);
            require(target.getHealth() < targetHealthBefore,
                "Malevolent Shrine's first scheduled slash must damage a live target");
            require(mana.getCurrentMana() < manaBefore
                    && component.getCooldownTicks("ua_malevolent_shrine") > 0,
                "Malevolent Shrine activation must consume Mana and start cooldown");
            require(net.samplecraft.superwars.ability.universal.MalevolentShrineAbility.ACTIVE_DOMAINS
                    .contains(player.getUUID()),
                "Malevolent Shrine must register its active domain for cleanup tracking");
            component.setActiveData("ms_ticks", 0);
            ability.tickActive(player, component, 4);
            require(!net.samplecraft.superwars.ability.universal.MalevolentShrineAbility.ACTIVE_DOMAINS
                    .contains(player.getUUID()),
                "An expired Malevolent Shrine must be removed from active-domain tracking");
            SuperwarsMain.LOGGER.info(
                "[CI gameplay] Malevolent Shrine's first domain slash damaged a live target.");
        } finally {
            net.samplecraft.superwars.scoreboard.DomainBossBar.remove(player.getUUID());
            net.samplecraft.superwars.ability.universal.MalevolentShrineAbility.ACTIVE_DOMAINS
                .remove(player.getUUID());
            target.discard();
            player.discard();
        }
    }

    private static void verifyInvalidUniversalLevelsRejected(MinecraftServer server) {
        ServerPlayer player = fakePlayer(server.overworld(), "invalid-universal-level-guard");
        QuirkComponent component = QuirkComponent.get(player);
        ManaComponent mana = prepareMana(player);
        String[] abilityIds = {"rasengan", "chidori", "shadow_clone", "infinite_void", "malevolent_shrine"};
        float manaBefore = mana.getCurrentMana();
        try {
            for (int slot = 0; slot < abilityIds.length; slot++) {
                String abilityId = abilityIds[slot];
                component.setUniversalAbilityLevel(abilityId, 99);
                String key = "ua" + slot;
                int tick = 100 + slot;
                AbilityActivationHandler.handleInput(player, key, true, tick);
                AbilityActivationHandler.handleInput(player, key, false, tick);
                require(component.getCooldownTicks("ua_" + abilityId) == 0,
                    "Out-of-range Universal Ability level must be rejected without cooldown: " + abilityId);
            }
            require(mana.getCurrentMana() == manaBefore,
                "Out-of-range Universal Ability levels must not consume Mana");
            SuperwarsMain.LOGGER.info(
                "[CI gameplay] All five Universal Abilities safely rejected out-of-range levels through input dispatch.");
        } finally {
            AbilityChargeTracker.clear(player.getUUID());
            player.discard();
        }
    }

    private static void verifyUniversalUpgradeTransactions(MinecraftServer server) {
        ServerPlayer player = fakePlayer(server.overworld(), "universal-upgrade-transactions");
        QuirkComponent component = QuirkComponent.get(player);
        String abilityId = "rasengan";
        try {
            component.setMagicPoints(99);
            net.samplecraft.superwars.upgrade.UpgradeHandler.handleUniversalUpgrade(player, abilityId);
            require(component.getUniversalAbilityLevel(abilityId) == 0
                    && component.getMagicPoints() == 99,
                "Insufficient MP must not partially unlock a Universal Ability");

            component.setMagicPoints(100);
            net.samplecraft.superwars.upgrade.UpgradeHandler.handleUniversalUpgrade(player, abilityId);
            require(component.getUniversalAbilityLevel(abilityId) == 1
                    && component.getMagicPoints() == 0,
                "The exact unlock cost must atomically unlock Rasengan and debit MP");

            component.setMagicPoints(79);
            net.samplecraft.superwars.upgrade.UpgradeHandler.handleUniversalUpgrade(player, abilityId);
            require(component.getUniversalAbilityLevel(abilityId) == 1
                    && component.getMagicPoints() == 79,
                "Insufficient MP must not partially upgrade a Universal Ability");

            component.setMagicPoints(80);
            net.samplecraft.superwars.upgrade.UpgradeHandler.handleUniversalUpgrade(player, abilityId);
            require(component.getUniversalAbilityLevel(abilityId) == 2
                    && component.getMagicPoints() == 0,
                "The exact tier-2 cost must upgrade Rasengan and debit MP");

            component.setUniversalAbilityLevel(abilityId, 4);
            component.setMagicPoints(500);
            net.samplecraft.superwars.upgrade.UpgradeHandler.handleUniversalUpgrade(player, abilityId);
            require(component.getUniversalAbilityLevel(abilityId) == 4
                    && component.getMagicPoints() == 500,
                "A maximum-level ability must not consume MP or advance beyond its cap");

            net.samplecraft.superwars.upgrade.UpgradeHandler.handleUniversalUpgrade(player, "not_registered");
            require(component.getMagicPoints() == 500,
                "Unknown Universal Ability upgrade IDs must not spend MP");
            SuperwarsMain.LOGGER.info(
                "[CI gameplay] Universal Ability unlock and upgrade MP transactions passed exact-cost, insufficient-cost, and max-level cases.");
        } finally {
            net.samplecraft.superwars.admin.MpTransactionLog.clear(player.getUUID());
            player.discard();
        }
    }

    private static void verifyHardeningAndDash(MinecraftServer server) {
        ServerPlayer player = fakePlayer(server.overworld(), "hardening-dash-regression");
        QuirkComponent component = QuirkComponent.get(player);
        component.setQuirk("hardening");
        component.setQuirkLevel(6);

        Quirk hardening = QuirkRegistry.get("hardening");
        require(hardening != null, "Hardening must be present in the initialized Quirk registry");
        AbilityActivationHandler.handleInput(player, "primary", true, 100);
        AbilityActivationHandler.handleInput(player, "primary", false, 102);
        require(component.isToggleActive("hardened"),
            "Server-observed key hold/release must activate Hardening through the network handler");
        require(net.samplecraft.superwars.util.GlobalCooldown.isOnGcd(player.getUUID()),
            "A successful network-dispatched primary activation must trigger the global cooldown");
        require(player.hasEffect(MobEffects.SLOWNESS), "Hardening must apply its configured movement penalty");

        SubAbility dash = hardening.getSubAbilities().stream()
            .filter(ability -> ability.getId().equals("hardened_dash"))
            .findFirst().orElseThrow(() -> new AssertionError("Hardening Dash was not registered"));
        component.setSubAbilityLevel(dash.getId(), 1);
        ManaComponent mana = prepareMana(player);
        float manaBefore = mana.getCurrentMana();
        String dashKey = "sub" + dash.getSlotIndex();
        AbilityActivationHandler.handleInput(player, dashKey, true, 103);
        AbilityActivationHandler.handleInput(player, dashKey, false, 104);
        require(component.getCooldownTicks("sub_" + dash.getId()) > 0,
            "Network-dispatched Hardened Dash must receive its configured activation cooldown");
        require(mana.getCurrentMana() < manaBefore, "Hardened Dash must consume its configured Mana cost");
        require(Integer.valueOf(6).equals(component.getActiveData("hardened_dash_ticks")),
            "Hardened Dash must schedule six active collision ticks");
        require(component.getActiveData("hardened_dash_dmg") instanceof Number,
            "Hardened Dash must retain numeric damage between activation and ticks");

        // This real ServerLevel tick previously cast the stored Float as a Double and crashed.
        player.tickCount = 1;
        hardening.tickActive(player, component);
        require(Integer.valueOf(5).equals(component.getActiveData("hardened_dash_ticks")),
            "The first dash tick must process and decrement its active timer");

        require(hardening.activate(player, component, 0), "Hardening should deactivate cleanly");
        require(!component.isToggleActive("hardened"), "Hardening toggle must turn off");
        require(!player.hasEffect(MobEffects.SLOWNESS), "Deactivating Hardening must remove Slowness");
        AbilityChargeTracker.clear(player.getUUID());
        net.samplecraft.superwars.util.GlobalCooldown.clear(player.getUUID());
        player.discard();
    }

    private static int minimumUniversalCharge(String abilityId) {
        return switch (abilityId) {
            case "chidori" -> 15;
            case "infinite_void", "malevolent_shrine" -> 40;
            default -> 0;
        };
    }

    private static void verifyHalfColdHoldThreshold(MinecraftServer server) {
        ServerLevel world = server.overworld();
        Quirk halfCold = QuirkRegistry.get("half_cold_half_hot");
        require(halfCold != null, "Half-Cold Half-Hot must be registered");

        ServerPlayer icePlayer = fakePlayer(world, "half-cold-ice-threshold");
        QuirkComponent iceComponent = QuirkComponent.get(icePlayer);
        iceComponent.setQuirk(halfCold.getId());
        iceComponent.setQuirkLevel(10);
        ManaComponent iceMana = prepareMana(icePlayer);
        float iceBefore = iceMana.getCurrentMana();
        require(halfCold.activate(icePlayer, iceComponent, 19),
            "A 19-tick Half-Cold Half-Hot hold must select the tap/ice branch");
        require(iceBefore - iceMana.getCurrentMana() == 16f,
            "The tap/ice branch must consume its level-10 Mana cost");
        cleanupNearbyEntities(world, icePlayer);

        ServerPlayer firePlayer = fakePlayer(world, "half-cold-fire-threshold");
        QuirkComponent fireComponent = QuirkComponent.get(firePlayer);
        fireComponent.setQuirk(halfCold.getId());
        fireComponent.setQuirkLevel(10);
        ManaComponent fireMana = prepareMana(firePlayer);
        float fireBefore = fireMana.getCurrentMana();
        require(halfCold.activate(firePlayer, fireComponent, 20),
            "A 20-tick Half-Cold Half-Hot hold must select the hold/fire branch");
        require(fireBefore - fireMana.getCurrentMana() == 18f,
            "The hold/fire branch must consume its distinct level-10 Mana cost");
        cleanupNearbyEntities(world, firePlayer);
    }

    private static HomingProbeFixture prepareHomingProbeFixture(MinecraftServer server) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fakePlayer(world, "homing-primary-target-damage");
        // Keep the combat case near spawn; the other probe players stay far above ground to
        // avoid interactions with ambient entities during broad catalog sweeps.
        player.setPos(0.5, 64.0, 0.5);
        // Point directly at the fixture target so the primary exercises the intended
        // look-ray branch instead of depending on entity-query ordering in spawn.
        player.setYRot(-90f);
        player.setXRot(0f);
        Quirk homing = QuirkRegistry.get("homing");
        require(homing != null, "Homing must be registered before target-damage probing");
        QuirkComponent component = QuirkComponent.get(player);
        component.setQuirk(homing.getId());
        component.setQuirkLevel(10);
        ManaComponent mana = prepareMana(player);
        LivingEntity target = spawnCombatProbeTarget(world, player);
        return new HomingProbeFixture(player, component, mana, homing, target);
    }

    private static BigFistProbeFixture prepareBigFistProbeFixture(MinecraftServer server) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fakePlayer(world, "big-fist-double-chop-target-damage");
        // Isolate from the Homing fixture so both abilities can damage once without sharing
        // Minecraft's per-entity hurt-resistance window.
        player.setPos(100.5, 64.0, 100.5);
        Quirk bigFist = QuirkRegistry.get("big_fist");
        require(bigFist != null, "Big Fist must be registered before AoE damage probing");
        QuirkComponent component = QuirkComponent.get(player);
        component.setQuirk(bigFist.getId());
        component.setQuirkLevel(10);
        SubAbility doubleChop = bigFist.getSubAbilities().stream()
            .filter(ability -> ability.getId().equals("double_chop"))
            .findFirst().orElseThrow(() -> new AssertionError("Big Fist Double Chop was not registered"));
        component.setSubAbilityLevel(doubleChop.getId(), 1);
        ManaComponent mana = prepareMana(player);
        LivingEntity target = spawnCombatProbeTarget(world, player);
        return new BigFistProbeFixture(player, component, mana, doubleChop, target);
    }

    private static AcidProbeFixture prepareAcidProbeFixture(MinecraftServer server) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fakePlayer(world, "acid-supernova-target-damage");
        player.setPos(200.5, 64.0, 200.5);
        Quirk acid = QuirkRegistry.get("acid");
        require(acid != null, "Acid must be registered before Supernova damage probing");
        QuirkComponent component = QuirkComponent.get(player);
        component.setQuirk(acid.getId());
        component.setQuirkLevel(10);
        SubAbility supernova = acid.getSubAbilities().stream()
            .filter(ability -> ability.getId().equals("supernova"))
            .findFirst().orElseThrow(() -> new AssertionError("Acid Supernova was not registered"));
        component.setSubAbilityLevel(supernova.getId(), 1);
        ManaComponent mana = prepareMana(player);
        LivingEntity target = spawnCombatProbeTarget(world, player);
        return new AcidProbeFixture(player, component, mana, supernova, target);
    }

    private static RasenganProbeFixture prepareRasenganProbeFixture(MinecraftServer server) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fakePlayer(world, "rasengan-charged-target-damage");
        player.setPos(300.5, 64.0, 300.5);
        QuirkComponent component = QuirkComponent.get(player);
        component.setUniversalAbilityLevel("rasengan", 4);
        ManaComponent mana = prepareMana(player);
        Vec3 impact = player.getEyePosition().add(player.getLookAngle().scale(15));
        LivingEntity target = spawnCombatProbeTarget(world, impact);
        return new RasenganProbeFixture(player, component, mana, target);
    }

    private static ShadowCloneProbeFixture prepareShadowCloneProbeFixture(MinecraftServer server) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fakePlayer(world, "shadow-clone-network-spawn-regression");
        // Keep summoned entities in the always-loaded spawn chunk for deterministic tick/query coverage.
        player.setPos(8.5, 64.0, 8.5);
        QuirkComponent component = QuirkComponent.get(player);
        component.setUniversalAbilityLevel("shadow_clone", 4);
        ManaComponent mana = prepareMana(player);
        world.setChunkForced(player.blockPosition().getX() >> 4,
            player.blockPosition().getZ() >> 4, true);
        world.getChunkAt(player.blockPosition());
        require(world.hasChunkAt(player.blockPosition()),
            "Shadow Clone probe fixture must reside in a forced, loaded chunk");
        return new ShadowCloneProbeFixture(player, component, mana);
    }

    private static void verifyHomingPrimaryDamagesNearbyTarget(
            MinecraftServer server, HomingProbeFixture fixture) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fixture.player();
        LivingEntity target = fixture.target();
        var candidates = CombatUtil.getEntitiesInRadius(world, player.position(), 60, player);
        require(candidates.contains(target),
            "The in-world nearby-entity query must include the target: player=" + player.position()
                + ", target=" + target.position() + ", candidates=" + candidates.size()
                + ", entityLookup=" + (world.getEntity(target.getUUID()) == target)
                + ", chunkLoaded=" + world.hasChunkAt(target.blockPosition())
                + ", removed=" + target.isRemoved());
        float healthBefore = target.getHealth();
        float manaBefore = fixture.mana().getCurrentMana();
        require(fixture.homing().activate(player, fixture.component(), 1_200),
            "Homing primary should activate while a durable target is inside its attack range");
        require(target.getHealth() < healthBefore,
            "Homing primary must damage a nearby target using its sight-line or radius fallback: before="
                + healthBefore + ", after=" + target.getHealth() + ", lookedAt="
                + CombatUtil.getLookedAtEntity(player, 150) + ", nearby="
                + candidates.stream().map(entity -> entity.getType() + "@" + entity.position()).toList());
        require(fixture.mana().getCurrentMana() < manaBefore
                && fixture.component().getCooldownTicks("primary") > 0,
            "A target-damaging Homing primary must spend Mana and start its cooldown");
    }

    private static void verifyBigFistDoubleChopDamagesNearbyTarget(
            MinecraftServer server, BigFistProbeFixture fixture) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fixture.player();
        LivingEntity target = fixture.target();
        var candidates = CombatUtil.getEntitiesInRadius(world, player.position(), 4, player);
        require(candidates.contains(target),
            "Big Fist Double Chop's live radius query must include its isolated target");

        float healthBefore = target.getHealth();
        float manaBefore = fixture.mana().getCurrentMana();
        String key = "sub" + fixture.doubleChop().getSlotIndex();
        AbilityActivationHandler.handleInput(player, key, true, 1_200);
        AbilityActivationHandler.handleInput(player, key, false, 1_201);
        require(target.getHealth() < healthBefore,
            "Network-dispatched Big Fist Double Chop must damage a nearby live target");
        require(fixture.mana().getCurrentMana() < manaBefore
                && fixture.component().getCooldownTicks("sub_" + fixture.doubleChop().getId()) > 0,
            "A target-damaging Double Chop must spend Mana and start its configured sub-ability cooldown");
        SuperwarsMain.LOGGER.info(
            "[CI gameplay] Big Fist Double Chop damaged a nearby live target through the network activation handler.");
    }

    private static void verifyAcidSupernovaDamagesAndPoisonsNearbyTarget(AcidProbeFixture fixture) {
        ServerPlayer player = fixture.player();
        LivingEntity target = fixture.target();
        var candidates = CombatUtil.getEntitiesInRadius((ServerLevel) player.level(), player.position(), 6, player);
        require(candidates.contains(target), "Acid Supernova's live radius query must include its isolated target");

        float healthBefore = target.getHealth();
        float manaBefore = fixture.mana().getCurrentMana();
        String key = "sub" + fixture.supernova().getSlotIndex();
        AbilityActivationHandler.handleInput(player, key, true, 2_200);
        AbilityActivationHandler.handleInput(player, key, false, 2_201);
        require(target.getHealth() < healthBefore,
            "Network-dispatched Acid Supernova must damage a nearby live target");
        require(target.hasEffect(MobEffects.POISON),
            "Acid Supernova must apply its configured poison effect to a nearby target");
        require(fixture.mana().getCurrentMana() < manaBefore
                && fixture.component().getCooldownTicks("sub_" + fixture.supernova().getId()) > 0,
            "A target-damaging Acid Supernova must spend Mana and start its cooldown");
        SuperwarsMain.LOGGER.info(
            "[CI gameplay] Acid Supernova damaged and poisoned a nearby live target through the network activation handler.");
    }

    private static void verifyChargedRasenganDamagesAndRootsTarget(RasenganProbeFixture fixture) {
        ServerPlayer player = fixture.player();
        LivingEntity target = fixture.target();
        Vec3 impact = player.getEyePosition().add(player.getLookAngle().scale(15));
        require(CombatUtil.getEntitiesInRadius((ServerLevel) player.level(), impact, 7, player).contains(target),
            "Fully charged Rasengan's expanded impact radius must include its isolated target");

        float healthBefore = target.getHealth();
        float manaBefore = fixture.mana().getCurrentMana();
        AbilityActivationHandler.handleInput(player, "ua0", true, 2_400);
        AbilityActivationHandler.handleInput(player, "ua0", false, 2_420);
        require(target.getHealth() < healthBefore,
            "A server-measured full-charge Rasengan must damage a target at its impact point");
        require(target.hasEffect(MobEffects.SLOWNESS),
            "Level-4 fully charged Rasengan must root targets in its impact area");
        require(fixture.mana().getCurrentMana() < manaBefore
                && fixture.component().getCooldownTicks("ua_rasengan") > 0,
            "A target-damaging Rasengan must consume Mana and start its cooldown");
        SuperwarsMain.LOGGER.info(
            "[CI gameplay] Charged Rasengan damaged and rooted a live target through the network activation handler.");
    }

    private static void activateShadowCloneFromNetwork(ShadowCloneProbeFixture fixture) {
        ServerPlayer player = fixture.player();
        ServerLevel world = (ServerLevel) player.level();
        int nearbyClones = world.getEntitiesOfClass(ShadowCloneEntity.class,
            player.getBoundingBox().inflate(16), clone -> true).size();
        require(nearbyClones == 0, "Shadow Clone spawn probe must begin without nearby clones");
        float manaBefore = fixture.mana().getCurrentMana();

        AbilityActivationHandler.handleInput(player, "ua2", true, 2_600);
        AbilityActivationHandler.handleInput(player, "ua2", false, 2_600);
        require(fixture.mana().getCurrentMana() < manaBefore
                && fixture.component().getCooldownTicks("ua_shadow_clone") > 0,
            "A successful Shadow Clone activation must spend Mana and start its cooldown");
    }

    private static void verifyShadowCloneEntitiesAfterWorldTick(ShadowCloneProbeFixture fixture) {
        ServerPlayer player = fixture.player();
        ServerLevel world = (ServerLevel) player.level();
        var bounds = player.getBoundingBox().inflate(16);
        var clones = world.getEntitiesOfClass(ShadowCloneEntity.class, bounds, clone -> true);
        int expectedCount = Math.min(4, net.samplecraft.superwars.config.SuperwarsConfig.get().maxClonesPerPlayer);
        require(clones.size() == expectedCount,
            "Network-dispatched level-4 Shadow Clone must spawn the configured number of clones after a world tick: expected "
                + expectedCount + ", found " + clones.size() + ", chunkLoaded="
                + world.hasChunkAt(player.blockPosition()) + ", nearbyEntities="
                + world.getEntitiesOfClass(Entity.class, bounds, entity -> true).size());
        for (ShadowCloneEntity clone : clones) {
            var maxHealth = clone.getAttribute(Attributes.MAX_HEALTH);
            var attackDamage = clone.getAttribute(Attributes.ATTACK_DAMAGE);
            require(maxHealth != null && maxHealth.getValue() == 14.0,
                "Level-4 Shadow Clones must receive their configured maximum health");
            require(attackDamage != null && attackDamage.getValue() == 7.0,
                "Level-4 Shadow Clones must receive their configured attack damage");
            require(clone.getHealth() == 14.0f,
                "Level-4 Shadow Clones must start at their configured current health");
        }

        net.samplecraft.superwars.config.SuperwarsConfig config =
            net.samplecraft.superwars.config.SuperwarsConfig.get();
        int originalServerCloneCap = config.maxClonesServerTotal;
        float manaBeforeCappedAttempt = fixture.mana().getCurrentMana();
        try {
            config.maxClonesServerTotal = clones.size();
            fixture.component().setCooldown("ua_shadow_clone", 0);
            boolean cappedActivation = AbilityRegistry.get("shadow_clone")
                .activate(player, fixture.component(), 4, 0);
            require(!cappedActivation,
                "Shadow Clone must reject activation when the configured server-wide clone cap is reached");
            require(fixture.mana().getCurrentMana() == manaBeforeCappedAttempt,
                "A rejected Shadow Clone activation must not consume Mana");
            require(fixture.component().getCooldownTicks("ua_shadow_clone") == 0,
                "A rejected Shadow Clone activation must not start a cooldown");
        } finally {
            config.maxClonesServerTotal = originalServerCloneCap;
        }

        ShadowCloneEntity explosiveClone = clones.get(0);
        LivingEntity blastTarget = spawnCombatProbeTarget(world,
            explosiveClone.position().add(1.0, 0.0, 0.0));
        float targetHealthBeforeBlast = blastTarget.getHealth();
        explosiveClone.hurt(world.damageSources().generic(), 1_000.0f);
        require(!explosiveClone.isAlive(),
            "Lethal damage must kill a level-4 Shadow Clone so its death effect can run");
        require(blastTarget.getHealth() < targetHealthBeforeBlast,
            "A level-4 Shadow Clone's death must damage a nearby live target");
        blastTarget.discard();
        explosiveClone.discard();

        SuperwarsMain.LOGGER.info(
            "[CI gameplay] Network-dispatched Shadow Clone spawned {} level-4 entities, received full health, and triggered its death blast.",
            expectedCount);
    }

    private static LivingEntity spawnCombatProbeTarget(ServerLevel world, ServerPlayer player) {
        return spawnCombatProbeTarget(world, new Vec3(player.getX() + 2.0, player.getY(), player.getZ()));
    }

    private static LivingEntity spawnCombatProbeTarget(ServerLevel world, Vec3 position) {
        EntityType<?> sheepType = BuiltInRegistries.ENTITY_TYPE
            .get(Identifier.fromNamespaceAndPath("minecraft", "sheep")).orElseThrow().value();
        Entity created = sheepType.create(world, EntitySpawnReason.TRIGGERED);
        require(created instanceof LivingEntity,
            "Minecraft must construct the living target used by the combat probe");
        LivingEntity target = (LivingEntity) created;
        if (target instanceof Mob mob) mob.setNoAi(true);
        var maxHealth = target.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) maxHealth.setBaseValue(1_024.0);
        target.setHealth(1_024.0f);
        target.setPos(position.x, position.y, position.z);
        world.getChunkAt(net.minecraft.core.BlockPos.containing(target.position()));
        require(world.addFreshEntity(target), "The combat target must be added to the live ServerLevel");
        return target;
    }

    private static void verifyChargedHomingSubAbility(MinecraftServer server) {
        ServerLevel world = server.overworld();
        ServerPlayer player = fakePlayer(world, "homing-dead-eye-charge-regression");
        QuirkComponent component = QuirkComponent.get(player);
        component.setQuirk("homing");
        component.setQuirkLevel(10);
        SubAbility deadEye = QuirkRegistry.get("homing").getSubAbilities().stream()
            .filter(ability -> ability.getId().equals("dead_eye"))
            .findFirst().orElseThrow(() -> new AssertionError("Homing Dead Eye was not registered"));
        component.setSubAbilityLevel(deadEye.getId(), 1);
        ManaComponent mana = prepareMana(player);

        AbilityActivationHandler.handleInput(player, "sub" + deadEye.getSlotIndex(), true, 100);
        AbilityActivationHandler.handleInput(player, "sub" + deadEye.getSlotIndex(), false, 139);
        require(mana.getCurrentMana() == mana.getMaxMana()
                && component.getCooldownTicks("sub_" + deadEye.getId()) == 0,
            "A 39-tick Dead Eye hold must fail without spending Mana or starting cooldown");

        AbilityActivationHandler.handleInput(player, "sub" + deadEye.getSlotIndex(), true, 200);
        AbilityActivationHandler.handleInput(player, "sub" + deadEye.getSlotIndex(), false, 240);
        require(mana.getCurrentMana() < mana.getMaxMana(),
            "A server-measured 40-tick Dead Eye hold must reach activation and spend Mana");
        require(component.getCooldownTicks("sub_" + deadEye.getId()) > 0,
            "A successfully charged Dead Eye must enter cooldown");

        AbilityChargeTracker.clear(player.getUUID());
        cleanupNearbyEntities(world, player);
    }

    private static ServerPlayer fakePlayer(ServerLevel world, String label) {
        UUID uuid = UUID.nameUUIDFromBytes(label.getBytes(StandardCharsets.UTF_8));
        ServerPlayer player = FakePlayer.get(world, new GameProfile(uuid, "SuperwarsCI"));
        player.setPos(0.5, 200, 0.5);
        return player;
    }

    private static ManaComponent prepareMana(ServerPlayer player) {
        ManaComponent mana = ManaComponent.get(player);
        mana.applyPoolUpgrade(5);
        mana.restoreFull();
        mana.applyPoolUpgrade(-1);
        mana.applyRegenUpgrade(-1);
        mana.applyEfficiencyUpgrade(-1);
        require(mana.getPoolLevel() == 0 && mana.getRegenLevel() == 0
                && mana.getEfficiencyLevel() == 0
                && Float.isFinite(mana.getMaxMana()) && Float.isFinite(mana.getRegenPerSecond())
                && Float.isFinite(mana.getEfficiencyModifier())
                && mana.getCurrentMana() <= mana.getMaxMana(),
            "Negative Mana upgrade levels must clamp to safe tier zero without exceeding the pool");
        mana.applyPoolUpgrade(Integer.MAX_VALUE);
        mana.applyRegenUpgrade(Integer.MAX_VALUE);
        mana.applyEfficiencyUpgrade(Integer.MAX_VALUE);
        require(mana.getPoolLevel() <= 5 && mana.getRegenLevel() <= 3
                && mana.getEfficiencyLevel() <= 3
                && Float.isFinite(mana.getMaxMana()) && Float.isFinite(mana.getRegenPerSecond())
                && Float.isFinite(mana.getEfficiencyModifier())
                && mana.getEfficiencyModifier() <= 0.99f,
            "Oversized Mana upgrade levels must clamp to their supported tiers and safe values");
        verifyMalformedManaUpgradeArrays(mana);
        // Return the fixture to its expected baseline upgrades before ability cost assertions.
        mana.applyPoolUpgrade(5);
        mana.applyRegenUpgrade(0);
        mana.applyEfficiencyUpgrade(0);
        mana.restoreFull();
        float startingMana = mana.getCurrentMana();
        float efficiency = mana.getEfficiencyModifier();
        float regularCost = 5f;
        require(mana.consume(regularCost)
                && Math.abs(mana.getCurrentMana() - (startingMana - regularCost * (1f - efficiency))) < 0.0001f,
            "Regular Mana consumption must subtract the configured efficiency-adjusted cost");
        mana.restoreFull();
        float beforeRawCost = mana.getCurrentMana();
        require(mana.consumeRaw(regularCost) && mana.getCurrentMana() == beforeRawCost - regularCost,
            "Raw Mana consumption must subtract the exact requested amount");
        mana.restoreFull();
        float beforeZeroCost = mana.getCurrentMana();
        require(mana.consume(0f) && mana.getCurrentMana() == beforeZeroCost
                && mana.consumeRaw(0f) && mana.getCurrentMana() == beforeZeroCost,
            "Zero-cost consumption must succeed without changing the Mana pool");
        mana.restoreToPercent(0f);
        require(!mana.consume(1f) && mana.getCurrentMana() == 0f
                && !mana.consumeRaw(1f) && mana.getCurrentMana() == 0f,
            "Unaffordable regular and raw costs must fail without making Mana negative");
        mana.restoreFull();
        for (float invalidCost : new float[]{-1f, Float.NaN,
                Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.MAX_VALUE}) {
            require(!mana.consume(invalidCost) && mana.getCurrentMana() == startingMana,
                "Regular Mana consumption must reject invalid costs without changing the pool");
            require(!mana.consumeRaw(invalidCost) && mana.getCurrentMana() == startingMana,
                "Raw Mana consumption must reject invalid costs without changing the pool");
        }
        for (float invalidPercent : new float[]{Float.NaN,
                Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            mana.restoreToPercent(invalidPercent);
            require(Float.isFinite(mana.getCurrentMana()) && mana.getCurrentMana() == 0f,
                "Restoring Mana from a non-finite percentage must not poison the pool");
            mana.restoreFull();
        }
        mana.restoreToPercent(-1f);
        require(mana.getCurrentMana() == 0f,
            "Restoring with a negative percentage must clamp to an empty pool");
        mana.restoreToPercent(2f);
        require(mana.getCurrentMana() == mana.getMaxMana(),
            "Restoring above 100 percent must clamp to the configured pool maximum");
        mana.restoreFull();
        return mana;
    }

    private static void verifyMalformedManaUpgradeArrays(ManaComponent mana) {
        ManaConfig config = ConfigManager.getMana();
        require(config != null, "The gameplay probe must have loaded Mana configuration");
        float[] originalPool = config.poolUpgradeMaxMana;
        float[] originalRegen = config.regenUpgradePerSecond;
        float[] originalEfficiency = config.efficiencyUpgradeReduction;
        try {
            config.poolUpgradeMaxMana = new float[]{Float.NaN};
            config.regenUpgradePerSecond = new float[]{Float.POSITIVE_INFINITY};
            config.efficiencyUpgradeReduction = new float[]{Float.NaN};
            mana.applyPoolUpgrade(0);
            mana.applyRegenUpgrade(0);
            mana.applyEfficiencyUpgrade(0);
            require(mana.getMaxMana() == 100f && mana.getRegenPerSecond() == 2f
                    && mana.getEfficiencyModifier() == 0f,
                "Non-finite upgrade configuration values must fall back to safe tier defaults");

            config.poolUpgradeMaxMana = new float[0];
            config.regenUpgradePerSecond = null;
            config.efficiencyUpgradeReduction = new float[0];
            mana.applyPoolUpgrade(Integer.MAX_VALUE);
            mana.applyRegenUpgrade(Integer.MAX_VALUE);
            mana.applyEfficiencyUpgrade(Integer.MAX_VALUE);
            require(mana.getPoolLevel() == 5 && mana.getMaxMana() == 300f
                    && mana.getRegenLevel() == 3 && mana.getRegenPerSecond() == 6f
                    && mana.getEfficiencyLevel() == 3 && mana.getEfficiencyModifier() == 0.26f,
                "Missing upgrade arrays must use complete defaults and retain bounded maximum tiers");
        } finally {
            config.poolUpgradeMaxMana = originalPool;
            config.regenUpgradePerSecond = originalRegen;
            config.efficiencyUpgradeReduction = originalEfficiency;
        }
    }

    private static void cleanupNearbyEntities(ServerLevel world, ServerPlayer player) {
        AABB cleanupBounds = player.getBoundingBox().inflate(48);
        for (Entity entity : world.getEntitiesOfClass(Entity.class, cleanupBounds,
                candidate -> !(candidate instanceof ServerPlayer))) {
            entity.discard();
        }
        // Fake players remain real ServerPlayer entities in the level. Remove each after its
        // isolated case so area abilities cannot target an ever-growing pile of previous probes.
        player.discard();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
