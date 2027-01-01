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
        verifiesMalformedManaUpgradeTablesAreRepaired();
        verifiesPartySettingsAreValidated();
        System.out.println("PASS: config validation accepts documented boundaries and repairs malformed values");
    }

    private static void verifiesAcceptedBoundaries() {
        ManaConfig mana = new ManaConfig();
        mana.baseMaxMana = 10;
        mana.baseRegenPerSecond = 0;
        mana.respawnRestorePercent = 100;
        mana.lockoutThreshold = 0;
        mana.regenPauseAfterAbilitySeconds = 0;
        mana.manaSurgeEventMultiplier = 100;
        mana.globalCostMultiplier = 0;
        mana.quirkCostMultiplier = 100;
        mana.subAbilityCostMultiplier = 0;
        mana.universalAbilityCostMultiplier = 100;

        BalanceConfig balance = new BalanceConfig();
        balance.mpRewardMultiplier = 100;
        balance.quirkDamageMultiplier = 50;
        balance.pvpCcDurationMultiplier = 0;
        balance.cooldownMultiplier = 10;

        QuestsConfig quests = new QuestsConfig();
        quests.dailyQuestCount = 20;
        quests.weeklyQuestCount = 10;
        quests.streakBonusMp = 10_000;
        quests.streakRequiredDays = 365;
        quests.weeklyResetDay = "sunday";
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
        require(quests.streakRequiredDays == 365 && "SUNDAY".equals(quests.weeklyResetDay),
            "Valid streak bounds and case-insensitive weekly reset days should be accepted and normalized");
    }

    private static void verifiesInvalidAndNonFiniteValuesAreNormalized() {
        ManaConfig mana = new ManaConfig();
        mana.baseMaxMana = Float.NaN;
        mana.baseRegenPerSecond = Float.POSITIVE_INFINITY;
        mana.respawnRestorePercent = -1;
        mana.lockoutThreshold = Float.NaN;
        mana.regenPauseAfterAbilitySeconds = Float.POSITIVE_INFINITY;
        mana.manaSurgeEventMultiplier = Float.NaN;
        mana.globalCostMultiplier = -1f;
        mana.quirkCostMultiplier = Float.NaN;
        mana.subAbilityCostMultiplier = 101f;
        mana.universalAbilityCostMultiplier = Float.NEGATIVE_INFINITY;

        BalanceConfig balance = new BalanceConfig();
        balance.mpRewardMultiplier = 0;
        balance.quirkDamageMultiplier = Float.NaN;
        balance.pvpCcDurationMultiplier = 2;
        balance.cooldownMultiplier = Float.POSITIVE_INFINITY;

        QuestsConfig quests = new QuestsConfig();
        quests.dailyQuestCount = 0;
        quests.weeklyQuestCount = 11;
        quests.streakBonusMp = -1;
        quests.streakRequiredDays = 0;
        quests.weeklyResetDay = "NOT_A_DAY";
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
                && mana.respawnRestorePercent == 50 && mana.lockoutThreshold == 10
                && mana.regenPauseAfterAbilitySeconds == 2 && mana.manaSurgeEventMultiplier == 5
                && mana.globalCostMultiplier == 1 && mana.quirkCostMultiplier == 1
                && mana.subAbilityCostMultiplier == 1 && mana.universalAbilityCostMultiplier == 1,
            "All malformed Mana scalars and multipliers must return to safe defaults");
        require(balance.mpRewardMultiplier == 1 && balance.quirkDamageMultiplier == 1
                && balance.pvpCcDurationMultiplier == 0.5f && balance.cooldownMultiplier == 1,
            "Balance values must return to safe defaults, including NaN and infinity");
        require(quests.dailyQuestCount == 4 && quests.weeklyQuestCount == 2
                && quests.streakBonusMp == 20 && quests.streakRequiredDays == 3
                && "MONDAY".equals(quests.weeklyResetDay)
                && "06:00".equals(quests.dailyResetTimeUtc),
            "Quest counts, rewards, streak settings, weekly day, and clock values must be normalized");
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

    private static void verifiesMalformedManaUpgradeTablesAreRepaired() {
        ManaConfig mana = new ManaConfig();
        mana.poolUpgradeMaxMana = new float[]{100f, Float.NaN, 150f, -1f, 250f, 300f, 50_000f};
        mana.regenUpgradePerSecond = null;
        mana.efficiencyUpgradeReduction = new float[]{0f, 0.08f, Float.POSITIVE_INFINITY, -0.1f};

        var warnings = ConfigValidator.validate(mana, new BalanceConfig(), new QuestsConfig(),
            new PerformanceConfig(), new PermissionsConfig(), new DatabaseConfig());
        require(mana.poolUpgradeMaxMana.length == 6
                && mana.poolUpgradeMaxMana[0] == 100f && mana.poolUpgradeMaxMana[1] == 125f
                && mana.poolUpgradeMaxMana[2] == 150f && mana.poolUpgradeMaxMana[3] == 200f
                && mana.poolUpgradeMaxMana[4] == 250f && mana.poolUpgradeMaxMana[5] == 300f,
            "Invalid, missing, and extra pool tiers must be repaired without discarding valid entries");
        require(mana.regenUpgradePerSecond.length == 4
                && mana.regenUpgradePerSecond[0] == 2f && mana.regenUpgradePerSecond[3] == 6f,
            "A null Mana regen upgrade table must be replaced with documented defaults");
        require(mana.efficiencyUpgradeReduction.length == 4
                && mana.efficiencyUpgradeReduction[0] == 0f
                && mana.efficiencyUpgradeReduction[1] == 0.08f
                && mana.efficiencyUpgradeReduction[2] == 0.16f
                && mana.efficiencyUpgradeReduction[3] == 0.26f,
            "Non-finite or negative efficiency tiers must be repaired individually");
        require(warnings.stream().anyMatch(warning -> warning.contains("pool_upgrade_max_mana"))
                && warnings.stream().anyMatch(warning -> warning.contains("regen_upgrade_per_second"))
                && warnings.stream().anyMatch(warning -> warning.contains("efficiency_upgrade_reduction")),
            "Every malformed Mana upgrade table must emit an operator-facing warning");
        require(ConfigValidator.validate(mana, new BalanceConfig(), new QuestsConfig(),
                new PerformanceConfig(), new PermissionsConfig(), new DatabaseConfig()).isEmpty(),
            "Repaired Mana upgrade tables must remain valid on repeated validation");
    }

    private static void verifiesPartySettingsAreValidated() {
        PartyConfig party = new PartyConfig();
        party.maxPartySize = 2;
        party.inviteExpireSeconds = 1;
        party.offlineGraceMinutes = 1;
        party.mpBonusPercentPerMember = 0;
        party.maxMpBonusPercent = 0;
        party.partyChatCooldownMs = 0;
        require(ConfigValidator.validate(new ManaConfig(), new BalanceConfig(), new QuestsConfig(),
                new PerformanceConfig(), new PermissionsConfig(), new DatabaseConfig(), party).isEmpty(),
            "Documented party setting lower bounds must be accepted");

        party.maxPartySize = 1;
        party.inviteExpireSeconds = 0;
        party.offlineGraceMinutes = Integer.MAX_VALUE;
        party.mpBonusPercentPerMember = -1;
        party.maxMpBonusPercent = 501;
        party.partyChatCooldownMs = -1;

        var warnings = ConfigValidator.validate(new ManaConfig(), new BalanceConfig(), new QuestsConfig(),
            new PerformanceConfig(), new PermissionsConfig(), new DatabaseConfig(), party);
        require(warnings.size() >= 6,
            "Every out-of-range party setting should emit an operator warning: " + warnings);
        require(party.maxPartySize == 4 && party.inviteExpireSeconds == 60
                && party.offlineGraceMinutes == 5 && party.mpBonusPercentPerMember == 15
                && party.maxMpBonusPercent == 75 && party.partyChatCooldownMs == 500,
            "Invalid party settings must be normalized to safe defaults");
        require(ConfigValidator.validate(new ManaConfig(), new BalanceConfig(), new QuestsConfig(),
                new PerformanceConfig(), new PermissionsConfig(), new DatabaseConfig(), party).isEmpty(),
            "Normalized party settings must remain valid on subsequent validation");

        party.maxPartySize = 16;
        party.inviteExpireSeconds = 3_600;
        party.offlineGraceMinutes = 1_440;
        party.mpBonusPercentPerMember = 100;
        party.maxMpBonusPercent = 500;
        party.partyChatCooldownMs = 60_000;
        require(ConfigValidator.validate(new ManaConfig(), new BalanceConfig(), new QuestsConfig(),
                new PerformanceConfig(), new PermissionsConfig(), new DatabaseConfig(), party).isEmpty(),
            "Documented party setting upper bounds must be accepted");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
