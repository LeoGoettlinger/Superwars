package net.samplecraft.superwars.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.samplecraft.superwars.client.animation.AbilityAnimationState;
import net.samplecraft.superwars.client.hud.*;
import net.samplecraft.superwars.client.state.ClientState;
import net.samplecraft.superwars.network.SuperwarsNetwork;

/**
 * Client entry point — registers all keybinds, HUD layers, and tick handlers.
 *
 * Keybind layout:
 *   F   → Primary Quirk ability
 *   G   → Sub-ability 1
 *   H   → Sub-ability 2
 *   J   → Sub-ability 3
 *   K   → Sub-ability 4
 *   V   → Rasengan
 *   B   → Chidori
 *   N   → Shadow Clone
 *   ,   → Domain Expansion: Infinite Void
 *   .   → Domain Expansion: Malevolent Shrine
 *   M   → Open Quest Menu
 *
 * All keybinds are configurable via Minecraft's built-in key bindings screen.
 *
 * HUD render order (bottom to top):
 *   1. DomainExpansionOverlay  (fullscreen when domain is active)
 *   2. ManaHud                 (below hunger bar)
 *   3. QuirkHud                (bottom-right: name + cooldowns)
 *   4. AbilityChargeHud        (near crosshair: charge progress)
 */
@Environment(EnvType.CLIENT)
public class SuperwarsClient implements ClientModInitializer {

    // ── Keybinds ──────────────────────────────────────────────────────────
    public static KeyMapping PRIMARY_ABILITY;
    public static KeyMapping SUB_ABILITY_1;
    public static KeyMapping SUB_ABILITY_2;
    public static KeyMapping SUB_ABILITY_3;
    public static KeyMapping SUB_ABILITY_4;
    public static KeyMapping UNIVERSAL_1;
    public static KeyMapping UNIVERSAL_2;
    public static KeyMapping UNIVERSAL_3;
    public static KeyMapping UNIVERSAL_4;
    public static KeyMapping UNIVERSAL_5;
    public static KeyMapping OPEN_QUEST_MENU;

    // Chargeable abilities (hold to charge)
    private static final boolean[] IS_CHARGEABLE = {
        true,  // primary — chargeable
        false, // sub0
        false, // sub1
        false, // sub2
        false, // sub3
        true,  // ua0 — Rasengan (hold to charge)
        true,  // ua1 — Chidori (must hold 0.75s)
        false, // ua2 — Shadow Clone (tap)
        true,  // ua3 — Infinite Void (hold 2s)
        true   // ua4 — Malevolent Shrine (hold 2s)
    };

    private static final int[] HOLD_TICKS   = new int[10];
    private static final boolean[] PREV_STATE = new boolean[10];

    private static final String[] ABILITY_TYPES = {
        "primary", "sub0", "sub1", "sub2", "sub3",
        "ua0", "ua1", "ua2", "ua3", "ua4"
    };

    // ── Initialise ────────────────────────────────────────────────────────

    @Override
    public void onInitializeClient() {
        registerKeybinds();
        ClientNetworkHandlers.register();
        net.samplecraft.superwars.client.particle.SuperwarsParticlesClient.register();
        registerHud();
        registerTickHandler();
        net.samplecraft.superwars.SuperwarsMain.LOGGER.info(
            "[Superwars] Client initialization complete (keybinds, network handlers, particles, HUD, and tick handler registered)."
        );
    }

    private void registerKeybinds() {
        final KeyMapping.Category cat = KeyMapping.Category.MISC;
        PRIMARY_ABILITY  = reg("primary_ability",            70,      cat);
        SUB_ABILITY_1    = reg("sub_ability_1",              71,      cat);
        SUB_ABILITY_2    = reg("sub_ability_2",              72,      cat);
        SUB_ABILITY_3    = reg("sub_ability_3",              74,      cat);
        SUB_ABILITY_4    = reg("sub_ability_4",              75,      cat);
        UNIVERSAL_1      = reg("universal_rasengan",          86,     cat);
        UNIVERSAL_2      = reg("universal_chidori",           66,     cat);
        UNIVERSAL_3      = reg("universal_shadow_clone",      78,     cat);
        UNIVERSAL_4      = reg("universal_infinite_void",     44, cat);
        UNIVERSAL_5      = reg("universal_malevolent_shrine", 46,cat);
        OPEN_QUEST_MENU  = reg("open_quest_menu",             77,     cat);
    }

    private KeyMapping reg(String id, int key, KeyMapping.Category cat) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.superwars." + id, InputConstants.Type.KEYBOARD, key, cat));
    }

    private void registerHud() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("superwars", "custom_hud"), (ctx, tickDelta) -> {
            DomainExpansionOverlay.render(ctx, tickDelta);
            ManaHud.render(ctx, tickDelta);
            QuirkHud.render(ctx, tickDelta);
            AbilityChargeHud.render(ctx, tickDelta);
            if (ClientState.manaLocked && ClientState.manaBarFlashTimer > 0) {
                int screenWidth = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth();
                int screenHeight = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight();
                int alpha = (int) (ClientState.manaBarFlashTimer * 60);
                ctx.fill(screenWidth / 2 + 10, screenHeight - 33, screenWidth / 2 + 91, screenHeight - 28,
                    (alpha << 24) | 0xFF2222);
            }
            AbilityAnimationState.tick(tickDelta.getRealtimeDeltaTicks());
        });
    }

    private void registerTickHandler() {
        KeyMapping[] keys = {
            PRIMARY_ABILITY, SUB_ABILITY_1, SUB_ABILITY_2, SUB_ABILITY_3, SUB_ABILITY_4,
            UNIVERSAL_1, UNIVERSAL_2, UNIVERSAL_3, UNIVERSAL_4, UNIVERSAL_5
        };

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            // Quest menu keybind
            if (OPEN_QUEST_MENU.consumeClick()) {
                ClientPlayNetworking.send(SuperwarsNetwork.payload(SuperwarsNetwork.OPEN_QUEST_MENU, new FriendlyByteBuf(Unpooled.buffer())));
            }

            for (int i = 0; i < keys.length; i++) {
                KeyMapping kb  = keys[i];
                boolean pressed = kb.isDown();

                if (pressed) {
                    if (!PREV_STATE[i]) sendAbilityInput(i, true);
                    HOLD_TICKS[i]++;

                    // Update charge HUD for chargeable abilities
                    if (IS_CHARGEABLE[i]) {
                        AbilityAnimationState.isCharging       = true;
                        AbilityAnimationState.chargingAbilityId = ABILITY_TYPES[i];
                        // Max charge time varies by ability
                        int maxCharge = getMaxChargeTicks(i);
                        AbilityAnimationState.chargeProgress   = Math.min(1f, HOLD_TICKS[i] / (float) maxCharge);
                    }

                } else if (PREV_STATE[i]) {
                    // Key just released — send packet
                    int held = HOLD_TICKS[i];
                    HOLD_TICKS[i] = 0;

                    // Reset charge display
                    if (IS_CHARGEABLE[i]) {
                        AbilityAnimationState.resetCharge();
                    }

                    // Client-side animation hints
                    applyClientAnimation(i, held);

                    // The server measures this interval from its own observed key-down edge.
                    sendAbilityInput(i, false);
                }

                PREV_STATE[i] = pressed;
            }
        });
    }

    private void sendAbilityInput(int abilityIndex, boolean pressed) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeUtf(ABILITY_TYPES[abilityIndex]);
        buf.writeBoolean(pressed);
        ClientPlayNetworking.send(SuperwarsNetwork.payload(SuperwarsNetwork.ABILITY_ACTIVATE, buf));
    }

    private int getMaxChargeTicks(int abilityIndex) {
        return switch (abilityIndex) {
            case 0  -> 20;  // Primary: 1 second
            case 5  -> 20;  // Rasengan: 1 second
            case 6  -> 15;  // Chidori: 0.75 second
            case 7  -> 40;  // Infinite Void: 2 seconds
            case 8  -> 40;  // Malevolent Shrine: 2 seconds
            default -> 20;
        };
    }

    private void applyClientAnimation(int abilityIndex, int held) {
        Minecraft client = net.minecraft.client.Minecraft.getInstance();
        if (client.player == null) return;

        String quirkId = ClientState.quirkId;

        switch (abilityIndex) {
            case 0 -> { // Primary
                if ("one_for_all".equals(quirkId) || "all_might_ofa".equals(quirkId)) {
                    AbilityAnimationState.triggerSmashFlash();
                } else if ("electrification".equals(quirkId)) {
                    AbilityAnimationState.triggerLightningFlash();
                } else if ("engine".equals(quirkId)) {
                    AbilityAnimationState.triggerSpeedFov(15f);
                }
            }
            case 6 -> { // Chidori
                if (held >= 15) AbilityAnimationState.triggerChidoriTilt();
            }
            case 7 -> { // Infinite Void
                if (held >= 40) {
                    ClientState.activeDomainEffect = "infinite_void";
                    ClientState.voidWhiteIntensity = 0.05f;
                }
            }
            case 8 -> { // Malevolent Shrine
                if (held >= 40) ClientState.activeDomainEffect = "malevolent_shrine";
            }
        }
    }
}
