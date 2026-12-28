package net.samplecraft.superwars.network;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.registry.QuirkRegistry;

import java.util.UUID;

/** Runtime probe for real ServerPlayer ability behavior, invoked only by the CI smoke test. */
public final class ServerAbilityGameplayProbe {
    private ServerAbilityGameplayProbe() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(ServerAbilityGameplayProbe::verifyHardeningAndDash);
    }

    private static void verifyHardeningAndDash(MinecraftServer server) {
        ServerPlayer player = FakePlayer.get(server.overworld(), new GameProfile(
            UUID.fromString("cf7b9ac9-c831-4bd6-9b84-a3c5e6a091ac"), "SuperwarsCITest"));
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
        ManaComponent mana = ManaComponent.get(player);
        float manaBefore = mana.getCurrentMana();
        require(dash.activate(player, component, 1), "Hardened Dash should activate while Hardening is on");
        require(mana.getCurrentMana() < manaBefore,
            "Hardened Dash must consume its configured Mana cost");
        require(Integer.valueOf(6).equals(component.getActiveData("hardened_dash_ticks")),
            "Hardened Dash must schedule six active collision ticks");
        require(component.getActiveData("hardened_dash_dmg") instanceof Number,
            "Hardened Dash must retain its numeric damage value between activation and ticks");

        // This exercises the real ServerLevel tick path. It used to cast the stored
        // Float as a Double and crash the server with ClassCastException.
        player.tickCount = 1;
        hardening.tickActive(player, component);
        require(Integer.valueOf(5).equals(component.getActiveData("hardened_dash_ticks")),
            "The first dash tick must process and decrement the active timer");

        require(hardening.activate(player, component, 0), "Hardening should deactivate cleanly");
        require(!component.isToggleActive("hardened"), "Hardening toggle must turn off");
        require(!player.hasEffect(MobEffects.SLOWNESS), "Deactivating Hardening must remove Slowness");

        SuperwarsMain.LOGGER.info(
            "[CI gameplay] Fake-player Hardening activation, Mana-costed Dash, server tick, and deactivation passed.");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
