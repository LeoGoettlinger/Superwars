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
        int subAbilityCount = 0;
        int subAbilitySuccessCount = 0;
        int universalTierCount = 0;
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
                        quirk.tickActive(primaryPlayer, primaryState);
                    }
                } catch (Throwable error) {
                    throw new IllegalStateException(
                        "Quirk primary runtime probe failed for " + quirk.getId() + " level " + quirkLevel, error);
                }
                primaryAttemptCount++;
                cleanupNearbyEntities(world, primaryPlayer);
            }

            ServerPlayer player = fakePlayer(world, "quirk-subabilities-" + quirk.getId());
            QuirkComponent component = QuirkComponent.get(player);
            component.setQuirk(quirk.getId());
            component.setQuirkLevel(10);
            ManaComponent mana = prepareMana(player);
            player.tickCount = 1;
            for (SubAbility subAbility : quirk.getSubAbilities()) {
                mana.restoreFull();
                component.setSubAbilityLevel(subAbility.getId(), 1);
                try {
                    if (subAbility.activate(player, component, 1)) {
                        subAbilitySuccessCount++;
                        subAbility.tickActive(player, component, 1);
                        quirk.tickActive(player, component);
                    }
                } catch (Throwable error) {
                    throw new IllegalStateException(
                        "Sub-ability runtime probe failed for " + quirk.getId() + "/" + subAbility.getId(), error);
                }
                subAbilityCount++;
            }
            cleanupNearbyEntities(world, player);
            primaryCount++;
            SuperwarsMain.LOGGER.info(
                "[CI gameplay] Quirk probe progress: {}/{} primaries, {} sub-abilities attempted.",
                primaryCount, QuirkRegistry.getAll().size(), subAbilityCount);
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
        require(subAbilityCount == expectedSubAbilities,
            "Every registered sub-ability must receive a runtime activation attempt");
        require(universalTierCount == 20,
            "All five Universal Abilities must be activated and ticked at every upgrade tier");
        SuperwarsMain.LOGGER.info(
            "[CI gameplay] All {} Quirk primaries were exercised at levels 1 and 10 ({} of {} attempts activated), {} sub-abilities ({} activated), and all {} Universal-Ability tiers activated and ticked without runtime exceptions.",
            primaryCount, primarySuccessCount, primaryAttemptCount, subAbilityCount, subAbilitySuccessCount, universalTierCount);
    }

    private static void verifyHardeningAndDash(MinecraftServer server) {
        ServerPlayer player = fakePlayer(server.overworld(), "hardening-dash-regression");
        QuirkComponent component = QuirkComponent.get(player);
        component.setQuirk("hardening");
        component.setQuirkLevel(6);

        Quirk hardening = QuirkRegistry.get("hardening");
        require(hardening != null, "Hardening must be present in the initialized Quirk registry");
        require(hardening.activate(player, component, 0), "Hardening primary activation should succeed");
        require(component.isToggleActive("hardened"), "Hardening must enter its active toggle state");
        require(player.hasEffect(MobEffects.SLOWNESS), "Hardening must apply its configured movement penalty");

        SubAbility dash = hardening.getSubAbilities().stream()
            .filter(ability -> ability.getId().equals("hardened_dash"))
            .findFirst().orElseThrow(() -> new AssertionError("Hardening Dash was not registered"));
        component.setSubAbilityLevel(dash.getId(), 1);
        ManaComponent mana = prepareMana(player);
        float manaBefore = mana.getCurrentMana();
        require(dash.activate(player, component, 1), "Hardened Dash should activate while Hardening is on");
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
