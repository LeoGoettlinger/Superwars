package net.samplecraft.superwars.network;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.ability.universal.UniversalAbility;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.registry.AbilityRegistry;
import net.samplecraft.superwars.registry.QuirkRegistry;
import net.samplecraft.superwars.scoreboard.DomainBossBar;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Runtime probes for real ServerPlayer ability behavior, invoked only by the CI smoke test. */
public final class ServerAbilityGameplayProbe {
    private ServerAbilityGameplayProbe() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(ServerAbilityGameplayProbe::runAllGameplayProbes);
    }

    private static void runAllGameplayProbes(MinecraftServer server) {
        SuperwarsMain.LOGGER.info("[CI gameplay] Starting exhaustive ability runtime probe.");
        verifyHardeningAndDash(server);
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
                    if (quirk.activate(primaryPlayer, primaryState, 1_200)) {
                        primarySuccessCount++;
                        primarySuccessIds.add(quirk.getId());
                        quirk.tickActive(primaryPlayer, primaryState);
                    }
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
                        quirk.activate(player, component, 1_200);
                        mana.restoreFull();
                        if (subAbility.activate(player, component, upgradeLevel)) {
                            subAbilityTierSuccessCount++;
                            subAbility.tickActive(player, component, upgradeLevel);
                            quirk.tickActive(player, component);
                        }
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
                prepareMana(player);
                player.tickCount = 1;
                try {
                    require(ability.activate(player, component, level, 40),
                        "Universal ability should activate with full Mana and its minimum charge: "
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
        require(universalTierCount == 20,
            "All five Universal Abilities must be activated and ticked at every upgrade tier");
        SuperwarsMain.LOGGER.info(
            "[CI gameplay] All {} Quirk primaries were exercised at levels 1 and 10 ({} of {} attempts activated), all {} registered sub-ability tiers were attempted ({} activated), and all {} Universal-Ability tiers activated and ticked without runtime exceptions.",
            primaryCount, primarySuccessCount, primaryAttemptCount, subAbilityTierAttemptCount,
            subAbilityTierSuccessCount, universalTierCount);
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
        return mana;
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
