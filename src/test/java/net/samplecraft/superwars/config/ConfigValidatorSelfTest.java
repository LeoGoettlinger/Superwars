package net.samplecraft.superwars.config;

/** Boundary and malformed-value regression tests for configuration normalization. */
public final class ConfigValidatorSelfTest {
    private ConfigValidatorSelfTest() {}

    public static void main(String[] args) {
        verifiesAcceptedBoundaries();
        verifiesInvalidAndNonFiniteValuesAreNormalized();
        verifiesMessageTemplateFormatting();
        verifiesInvalidPermissionOverridesAreRemoved();
        verifiesMissingPermissionOverrideMapIsRecovered();
        System.out.println("PASS: config validation accepts documented boundaries and repairs malformed values");
    }

    private static void verifiesAcceptedBoundaries() {
        ManaConfig mana = new ManaConfig();
        mana.baseMaxMana = 10;
        mana.baseRegenPerSecond = 0;
        mana.respawnRestorePercent = 100;
        mana.lockoutThreshold = 0;

        BalanceConfig balance = new BalanceConfig();
        balance.mpRewardMultiplier = 100;
        balance.quirkDamageMultiplier = 50;
        balance.pvpCcDurationMultiplier = 0;
        balance.cooldownMultiplier = 10;

        QuestsConfig quests = new QuestsConfig();
        quests.dailyQuestCount = 20;
        quests.weeklyQuestCount = 10;
        quests.streakBonusMp = 10_000;
        quests.dailyResetTimeUtc = "23:59";

        PerformanceConfig performance = new PerformanceConfig();
        performance.maxParticlesPerEffect = 500;
        performance.maxClonesPerPlayer = 20;
        performance.maxClonesServerTotal = 20;

        PermissionsConfig permissions = new PermissionsConfig();
        permissions.defaultAdminOpLevel = 4;
        DatabaseConfig database = new DatabaseConfig();
        database.type = "MYSQL";

        var warnings = ConfigValidator.validate(mana, balance, quests, performance, permissions, database);
        require(warnings.isEmpty(), "Documented boundary values should not produce warnings: " + warnings);
        require("mysql".equals(database.type), "Valid database type should be normalized to lowercase");
        require(quests.dailyResetTimeUtc.equals("23:59"), "Last valid minute of day should be accepted");
    }

    private static void verifiesInvalidAndNonFiniteValuesAreNormalized() {
        ManaConfig mana = new ManaConfig();
        mana.baseMaxMana = Float.NaN;
        mana.baseRegenPerSecond = Float.POSITIVE_INFINITY;
        mana.respawnRestorePercent = -1;
        mana.lockoutThreshold = Float.NaN;

        BalanceConfig balance = new BalanceConfig();
        balance.mpRewardMultiplier = 0;
        balance.quirkDamageMultiplier = Float.NaN;
        balance.pvpCcDurationMultiplier = 2;
        balance.cooldownMultiplier = Float.POSITIVE_INFINITY;

        QuestsConfig quests = new QuestsConfig();
        quests.dailyQuestCount = 0;
        quests.weeklyQuestCount = 11;
        quests.streakBonusMp = -1;
        quests.dailyResetTimeUtc = "24:00";

        PerformanceConfig performance = new PerformanceConfig();
        performance.maxParticlesPerEffect = 0;
        performance.maxClonesPerPlayer = 21;
        performance.maxClonesServerTotal = 3;

        PermissionsConfig permissions = new PermissionsConfig();
        permissions.defaultAdminOpLevel = -1;
        DatabaseConfig database = new DatabaseConfig();
        database.type = null;

        var warnings = ConfigValidator.validate(mana, balance, quests, performance, permissions, database);
        require(warnings.size() >= 15, "Each malformed group should be reported; got " + warnings.size());
        require(mana.baseMaxMana == 100 && mana.baseRegenPerSecond == 2
                && mana.respawnRestorePercent == 50 && mana.lockoutThreshold == 10,
            "Mana values must return to safe defaults, including NaN and infinity");
        require(balance.mpRewardMultiplier == 1 && balance.quirkDamageMultiplier == 1
                && balance.pvpCcDurationMultiplier == 0.5f && balance.cooldownMultiplier == 1,
            "Balance values must return to safe defaults, including NaN and infinity");
        require(quests.dailyQuestCount == 4 && quests.weeklyQuestCount == 2
                && quests.streakBonusMp == 20 && "06:00".equals(quests.dailyResetTimeUtc),
            "Quest count, reward, and clock values must be normalized");
        require(performance.maxParticlesPerEffect == 80 && performance.maxClonesPerPlayer == 4
                && performance.maxClonesServerTotal == 40,
            "Performance caps must be normalized in a safe order");
        require(permissions.defaultAdminOpLevel == 2, "Invalid admin op level must default to 2");
        require("sqlite".equals(database.type), "Null database type must safely fall back to SQLite");

        var secondPassWarnings = ConfigValidator.validate(mana, balance, quests, performance, permissions, database);
        require(secondPassWarnings.isEmpty(),
            "Normalized config values must remain valid on repeated validation: " + secondPassWarnings);
    }

    private static void verifiesMessageTemplateFormatting() {
        String formatted = MessagesConfig.fmt(
            "{name}: {count} uses; {name} again", "name", "A&B", "count", 3);
        require("A&B: 3 uses; A&B again".equals(formatted),
            "Message placeholders must be replaced repeatedly without altering replacement text");
        require("plain {value}".equals(MessagesConfig.fmt("plain {value}")),
            "Templates without replacement pairs must remain unchanged");
        require("value=null".equals(MessagesConfig.fmt("value={value}", "value", null)),
            "Null placeholder values must format consistently");
        require("x=1".equals(MessagesConfig.fmt("x={x}", "x", 1, "ignored")),
            "An unmatched trailing formatting argument must be ignored");
    }

    private static void verifiesInvalidPermissionOverridesAreRemoved() {
        ManaConfig mana = new ManaConfig();
        BalanceConfig balance = new BalanceConfig();
        QuestsConfig quests = new QuestsConfig();
        PerformanceConfig performance = new PerformanceConfig();
        PermissionsConfig permissions = new PermissionsConfig();
        permissions.nodeOpLevelOverrides.put("superwars.admin.too_low", -1);
        permissions.nodeOpLevelOverrides.put("superwars.admin.too_high", 5);
        permissions.nodeOpLevelOverrides.put("superwars.admin.missing_level", null);
        permissions.nodeOpLevelOverrides.put("", 2);
        permissions.nodeOpLevelOverrides.put("superwars.duel", 0);
        permissions.nodeOpLevelOverrides.put("superwars.admin.owner_only", 4);
        DatabaseConfig database = new DatabaseConfig();

        var warnings = ConfigValidator.validate(mana, balance, quests, performance, permissions, database);
        require(warnings.stream().anyMatch(warning -> warning.contains("node_op_level_overrides")),
            "Invalid op-level overrides must be reported");
        require(permissions.nodeOpLevelOverrides.size() == 2
                && permissions.nodeOpLevelOverrides.get("superwars.duel") == 0
                && permissions.nodeOpLevelOverrides.get("superwars.admin.owner_only") == 4,
            "Only non-empty permission nodes with op levels in 0..4 should be retained");
        require(ConfigValidator.validate(mana, balance, quests, performance, permissions, database).isEmpty(),
            "Permission override cleanup must be idempotent");
    }

    private static void verifiesMissingPermissionOverrideMapIsRecovered() {
        PermissionsConfig permissions = new PermissionsConfig();
        permissions.nodeOpLevelOverrides = null;
        var warnings = ConfigValidator.validate(new ManaConfig(), new BalanceConfig(), new QuestsConfig(),
            new PerformanceConfig(), permissions, new DatabaseConfig());
        require(permissions.nodeOpLevelOverrides != null && permissions.nodeOpLevelOverrides.isEmpty(),
            "A missing override map must be restored to an empty safe map");
        require(warnings.stream().anyMatch(warning -> warning.contains("node_op_level_overrides")),
            "A missing override map must be reported to the operator");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
