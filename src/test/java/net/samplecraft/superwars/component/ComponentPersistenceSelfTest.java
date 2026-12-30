package net.samplecraft.superwars.component;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

/** Persistence regressions for QuirkComponent's saved fields and malformed legacy values. */
public final class ComponentPersistenceSelfTest {
    private ComponentPersistenceSelfTest() {}

    public static void main(String[] args) {
        verifiesPersistentStateRoundTripAndTransientReset();
        verifiesMalformedLevelAndMpAreNormalized();
        System.out.println("PASS: Quirk component persistence preserves durable state and normalizes malformed bounds");
    }

    private static void verifiesPersistentStateRoundTripAndTransientReset() {
        QuirkComponent original = new QuirkComponent();
        original.setQuirk("hardening");
        original.setQuirkLevel(7);
        original.setMagicPoints(321);
        original.setSubAbilityLevel("hardened_dash", 2);
        original.setUniversalAbilityLevel("rasengan", 3);
        original.setCooldown("primary", 80);
        original.setToggle("hardened", true);
        original.setActiveData("dash_ticks", 4);

        JsonObject encoded = QuirkComponent.CODEC.encodeStart(JsonOps.INSTANCE, original)
            .result().orElseThrow().getAsJsonObject();
        QuirkComponent restored = QuirkComponent.CODEC.parse(JsonOps.INSTANCE, encoded)
            .result().orElseThrow();

        require("hardening".equals(restored.getQuirkId())
                && restored.getQuirkLevel() == 7
                && restored.getMagicPoints() == 321
                && restored.getSubAbilityLevel("hardened_dash") == 2
                && restored.getUniversalAbilityLevel("rasengan") == 3,
            "Quirk, levels, MP, and upgrade maps must survive persistence round trips");
        require(restored.getCooldownTicks("primary") == 0
                && !restored.isToggleActive("hardened")
                && restored.getActiveData("dash_ticks") == null,
            "Cooldowns, toggles, and active ability state must reset instead of persisting");
        require(!encoded.has("cooldownTicks") && !encoded.has("activeToggles")
                && !encoded.has("activeAbilityData"),
            "Transient state must not appear in the serialized component payload");
    }

    private static void verifiesMalformedLevelAndMpAreNormalized() {
        QuirkComponent component = new QuirkComponent();
        component.setQuirk("hardening");
        JsonObject encoded = QuirkComponent.CODEC.encodeStart(JsonOps.INSTANCE, component)
            .result().orElseThrow().getAsJsonObject().deepCopy();
        encoded.addProperty("quirkLevel", Integer.MAX_VALUE);
        encoded.addProperty("magicPoints", -50);

        QuirkComponent restored = QuirkComponent.CODEC.parse(JsonOps.INSTANCE, encoded)
            .result().orElseThrow();
        require(restored.getQuirkLevel() == 10,
            "Malformed persisted Quirk levels must clamp to the supported maximum");
        require(restored.getMagicPoints() == 0,
            "Malformed negative persisted MP must not create a negative balance");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
