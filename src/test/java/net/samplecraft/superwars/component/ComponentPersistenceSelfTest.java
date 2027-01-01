package net.samplecraft.superwars.component;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.samplecraft.superwars.config.ConfigManager;

/** Persistence regressions for component round trips and malformed saved values. */
public final class ComponentPersistenceSelfTest {
    private ComponentPersistenceSelfTest() {}

    public static void main(String[] args) {
        verifiesPersistentStateRoundTripAndTransientReset();
        verifiesMalformedLevelAndMpAreNormalized();
        verifiesMagicPointSpendingBoundaries();
        verifiesMagicPointBalanceBounds();
        verifiesMalformedManaSnapshotsAreSafe();
        verifiesManaNormalizationBoundaries();
        verifiesSharedManaRespectsDepletionLockout();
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

    private static void verifiesMagicPointSpendingBoundaries() {
        QuirkComponent component = new QuirkComponent();
        component.setMagicPoints(12);
        require(!component.spendMagicPoints(-1) && component.getMagicPoints() == 12,
            "A negative MP spend must be rejected without crediting the balance");
        require(component.spendMagicPoints(0) && component.getMagicPoints() == 12,
            "Spending zero MP must be a successful no-op");
        require(component.spendMagicPoints(12) && component.getMagicPoints() == 0,
            "Spending the exact MP balance must succeed and leave zero");
        require(!component.spendMagicPoints(1) && component.getMagicPoints() == 0,
            "An unaffordable MP spend must fail without changing the balance");
    }

    private static void verifiesMagicPointBalanceBounds() {
        QuirkComponent component = new QuirkComponent();
        component.setMagicPoints(Integer.MAX_VALUE - 1);
        component.addMagicPoints(10);
        require(component.getMagicPoints() == Integer.MAX_VALUE,
            "Adding MP near the integer limit must saturate rather than overflow negative");

        component.setMagicPoints(5);
        component.addMagicPoints(-10);
        require(component.getMagicPoints() == 0,
            "Negative MP adjustments must not leave an invalid negative balance");
        component.addMagicPoints(Integer.MIN_VALUE);
        require(component.getMagicPoints() == 0,
            "The most negative MP adjustment must remain safely clamped at zero");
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

    private static void verifiesManaNormalizationBoundaries() {
        ManaComponent.PersistedValues minimum = ManaComponent.normalizeCodecValues(
            -1f, 10f, 0f, -1f, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE,
            100f, 2f);
        require(minimum.currentMana() == 0f && minimum.maxMana() == 10f
                && minimum.regenPerSecond() == 0f && minimum.efficiencyModifier() == 0f
                && minimum.poolLevel() == 0 && minimum.regenLevel() == 0
                && minimum.efficiencyLevel() == 0,
            "Supported lower bounds and underflowed values must normalize to their exact safe limits");

        ManaComponent.PersistedValues maximum = ManaComponent.normalizeCodecValues(
            Float.POSITIVE_INFINITY, 10_000f, 100f, 1f,
            Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, 100f, 2f);
        require(maximum.currentMana() == 0f && maximum.maxMana() == 10_000f
                && maximum.regenPerSecond() == 100f && maximum.efficiencyModifier() == 0.99f
                && maximum.poolLevel() == 5 && maximum.regenLevel() == 3
                && maximum.efficiencyLevel() == 3,
            "Supported upper bounds and overflowed upgrade levels must normalize to exact safe limits");

        ManaComponent.PersistedValues configuredFallbacks = ManaComponent.normalizeCodecValues(
            200f, 9.99f, -0.01f, Float.NEGATIVE_INFINITY,
            2, 1, 2, 250f, 7f);
        require(configuredFallbacks.currentMana() == 200f && configuredFallbacks.maxMana() == 250f
                && configuredFallbacks.regenPerSecond() == 7f
                && configuredFallbacks.efficiencyModifier() == 0f,
            "Invalid saved max, regen, and non-finite efficiency must use safe configured fallbacks");

        ManaComponent.PersistedValues hardFallbacks = ManaComponent.normalizeCodecValues(
            1f, Float.POSITIVE_INFINITY, Float.NaN, 0.5f,
            0, 0, 0, Float.NEGATIVE_INFINITY, Float.NaN);
        require(hardFallbacks.currentMana() == 1f && hardFallbacks.maxMana() == 100f
                && hardFallbacks.regenPerSecond() == 2f
                && hardFallbacks.efficiencyModifier() == 0.5f,
            "Invalid configured defaults must fall back to deterministic built-in Mana values");
    }

    private static void verifiesSharedManaRespectsDepletionLockout() {
        ManaComponent component = new ManaComponent(null);
        float threshold = ConfigManager.getMana() != null
            ? ConfigManager.getMana().lockoutThreshold : 10f;
        component.syncSharedMana(0f);
        require(component.isLockedOut(), "An empty shared Mana allocation must preserve depletion lockout");
        if (threshold > 0f) {
            component.syncSharedMana(threshold / 2f);
            require(component.isLockedOut(), "Below-threshold shared Mana must not clear an existing lockout");
            component.syncSharedMana(threshold);
        } else {
            component.syncSharedMana(1f);
        }
        require(!component.isLockedOut(), "Shared Mana at the configured recovery threshold must clear lockout");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
