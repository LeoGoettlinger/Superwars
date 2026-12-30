package net.samplecraft.superwars.component;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

/** Persistence regressions for QuirkComponent's saved fields and malformed legacy values. */
public final class ComponentPersistenceSelfTest {
    private ComponentPersistenceSelfTest() {}

    public static void main(String[] args) {
        verifiesPersistentStateRoundTripAndTransientReset();
        verifiesMalformedLevelAndMpAreNormalized();
        verifiesMalformedManaSnapshotsAreSafe();
        System.out.println("PASS: component persistence preserves durable state, resets transient state, and normalizes malformed bounds");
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

    private static void verifiesMalformedManaSnapshotsAreSafe() {
        ManaComponent.PersistedValues restored = ManaComponent.normalizeCodecValues(
            500f, 100f, 200f, 2f, 99, -1, 99, 100f, 2f);
        require(Float.isFinite(restored.currentMana()) && restored.currentMana() == 100f
                && restored.maxMana() == 100f,
            "Persisted Mana above its maximum must be clamped to the valid pool");
        require(Float.isFinite(restored.regenPerSecond())
                && restored.regenPerSecond() >= 0f && restored.regenPerSecond() <= 100f
                && restored.efficiencyModifier() == 0.99f,
            "Out-of-range regen must recover and over-100% efficiency must not create negative costs");
        require(restored.poolLevel() == 5 && restored.regenLevel() == 0
                && restored.efficiencyLevel() == 3,
            "Persisted Mana upgrade levels must clamp to their supported ranges");
        require(restored.efficiencyModifier() < 1f,
            "Persisted efficiency must stay below 100% so consuming Mana always has a nonnegative cost");

        ManaComponent.PersistedValues fallback = ManaComponent.normalizeCodecValues(
            Float.NaN, -1f, -10f, Float.NaN, Integer.MIN_VALUE, Integer.MAX_VALUE, -1,
            Float.NaN, Float.POSITIVE_INFINITY);
        require(Float.isFinite(fallback.currentMana()) && fallback.currentMana() == 0f
                && Float.isFinite(fallback.maxMana()) && fallback.maxMana() == 100f
                && Float.isFinite(fallback.regenPerSecond()) && fallback.regenPerSecond() == 2f
                && Float.isFinite(fallback.efficiencyModifier())
                && fallback.efficiencyModifier() == 0f,
            "Non-finite and negative persisted Mana values must recover to safe finite defaults");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
