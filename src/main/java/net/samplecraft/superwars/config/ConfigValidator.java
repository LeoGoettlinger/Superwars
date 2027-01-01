package net.samplecraft.superwars.config;

import net.samplecraft.superwars.SuperwarsMain;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Validates loaded configuration objects, replacing unsafe or unusable values with defaults. */
public final class ConfigValidator {
    private ConfigValidator() {}

    public static List<String> validate(ManaConfig mana, BalanceConfig balance, QuestsConfig quests,
                                        PerformanceConfig performance, PermissionsConfig permissions,
                                        DatabaseConfig database) {
        return validate(mana, balance, quests, performance, permissions, database, new PartyConfig());
    }

    public static List<String> validate(ManaConfig mana, BalanceConfig balance, QuestsConfig quests,
                                        PerformanceConfig performance, PermissionsConfig permissions,
                                        DatabaseConfig database, PartyConfig party) {
        List<String> warnings = new ArrayList<>();

        if (database.type == null || !Set.of("sqlite", "mysql", "mariadb")
                .contains(database.type.toLowerCase(Locale.ROOT))) {
            warnings.add("database.type must be sqlite, mysql, or mariadb. Defaulting to sqlite.");
            database.type = "sqlite";
        } else {
            database.type = database.type.toLowerCase(Locale.ROOT);
        }

        if (party == null) {
            warnings.add("party config is missing; using safe party defaults.");
            party = new PartyConfig();
        }
        if (party.maxPartySize < 2 || party.maxPartySize > 16) {
            warnings.add("max_party_size out of range [2-16], defaulting to 4.");
            party.maxPartySize = 4;
        }
        if (party.inviteExpireSeconds < 1 || party.inviteExpireSeconds > 3_600) {
            warnings.add("invite_expire_seconds out of range [1-3600], defaulting to 60.");
            party.inviteExpireSeconds = 60;
        }
        if (party.offlineGraceMinutes < 1 || party.offlineGraceMinutes > 1_440) {
            warnings.add("offline_grace_minutes out of range [1-1440], defaulting to 5.");
            party.offlineGraceMinutes = 5;
        }
        if (party.mpBonusPercentPerMember < 0 || party.mpBonusPercentPerMember > 100) {
            warnings.add("mp_bonus_percent_per_member out of range [0-100], defaulting to 15.");
            party.mpBonusPercentPerMember = 15;
        }
        if (party.maxMpBonusPercent < 0 || party.maxMpBonusPercent > 500) {
            warnings.add("max_mp_bonus_percent out of range [0-500], defaulting to 75.");
            party.maxMpBonusPercent = 75;
        }
        if (party.partyChatCooldownMs < 0 || party.partyChatCooldownMs > 60_000) {
            warnings.add("party_chat_cooldown_ms out of range [0-60000], defaulting to 500.");
            party.partyChatCooldownMs = 500;
        }

        if (!finiteInRange(mana.baseMaxMana, 10, 10_000)) {
            warnings.add("base_max_mana out of range [10-10000], clamping to 100.");
            mana.baseMaxMana = 100f;
        }
        if (!finiteInRange(mana.baseRegenPerSecond, 0, 100)) {
            warnings.add("base_regen_per_second out of range [0-100], clamping to 2.");
            mana.baseRegenPerSecond = 2f;
        }
        if (!finiteInRange(mana.respawnRestorePercent, 0, 100)) {
            warnings.add("respawn_restore_percent out of range [0-100], clamping to 50.");
            mana.respawnRestorePercent = 50f;
        }
        if (!Float.isFinite(mana.lockoutThreshold) || mana.lockoutThreshold < 0
                || mana.lockoutThreshold >= mana.baseMaxMana) {
            warnings.add("lockout_threshold invalid, clamping to 10 or less than maximum Mana.");
            mana.lockoutThreshold = Math.min(10f, mana.baseMaxMana / 2f);
        }
        mana.poolUpgradeMaxMana = normalizeManaUpgradeArray(mana.poolUpgradeMaxMana,
            new float[]{100f, 125f, 150f, 200f, 250f, 300f}, 10f, 10_000f,
            "pool_upgrade_max_mana", warnings);
        mana.regenUpgradePerSecond = normalizeManaUpgradeArray(mana.regenUpgradePerSecond,
            new float[]{2f, 3f, 4f, 6f}, 0f, 100f, "regen_upgrade_per_second", warnings);
        mana.efficiencyUpgradeReduction = normalizeManaUpgradeArray(mana.efficiencyUpgradeReduction,
            new float[]{0f, 0.08f, 0.16f, 0.26f}, 0f, 0.99f,
            "efficiency_upgrade_reduction", warnings);
        if (!finiteInRange(mana.regenPauseAfterAbilitySeconds, 0f, 10f)) {
            warnings.add("regen_pause_after_ability_seconds out of range [0-10], clamping to 2.");
            mana.regenPauseAfterAbilitySeconds = 2f;
        }
        if (!finiteInRange(mana.manaSurgeEventMultiplier, 0f, 100f)) {
            warnings.add("mana_surge_event_multiplier out of range [0-100], clamping to 5.");
            mana.manaSurgeEventMultiplier = 5f;
        }
        if (!finiteInRange(mana.globalCostMultiplier, 0f, 100f)) {
            warnings.add("global_cost_multiplier out of range [0-100], clamping to 1.");
            mana.globalCostMultiplier = 1f;
        }
        if (!finiteInRange(mana.quirkCostMultiplier, 0f, 100f)) {
            warnings.add("quirk_cost_multiplier out of range [0-100], clamping to 1.");
            mana.quirkCostMultiplier = 1f;
        }
        if (!finiteInRange(mana.subAbilityCostMultiplier, 0f, 100f)) {
            warnings.add("sub_ability_cost_multiplier out of range [0-100], clamping to 1.");
            mana.subAbilityCostMultiplier = 1f;
        }
        if (!finiteInRange(mana.universalAbilityCostMultiplier, 0f, 100f)) {
            warnings.add("universal_ability_cost_multiplier out of range [0-100], clamping to 1.");
            mana.universalAbilityCostMultiplier = 1f;
        }

        if (quests.dailyQuestCount < 1 || quests.dailyQuestCount > 20) {
            warnings.add("daily_quest_count out of range [1-20], clamping to 4.");
            quests.dailyQuestCount = 4;
        }
        if (quests.weeklyQuestCount < 1 || quests.weeklyQuestCount > 10) {
            warnings.add("weekly_quest_count out of range [1-10], clamping to 2.");
            quests.weeklyQuestCount = 2;
        }
        if (quests.streakBonusMp < 0 || quests.streakBonusMp > 10_000) {
            warnings.add("streak_bonus_mp out of range, clamping to 20.");
            quests.streakBonusMp = 20;
        }
        if (quests.streakRequiredDays < 1 || quests.streakRequiredDays > 365) {
            warnings.add("streak_required_days out of range [1-365], clamping to 3.");
            quests.streakRequiredDays = 3;
        }
        if (!isValidDayOfWeek(quests.weeklyResetDay)) {
            warnings.add("weekly_reset_day is invalid, defaulting to MONDAY.");
            quests.weeklyResetDay = "MONDAY";
        } else {
            quests.weeklyResetDay = quests.weeklyResetDay.trim().toUpperCase(Locale.ROOT);
        }
        if (!finiteInRange(balance.mpRewardMultiplier, Float.MIN_VALUE, 100)) {
            warnings.add("mp_reward_multiplier out of range (0-100], clamping to 1.0.");
            balance.mpRewardMultiplier = 1.0f;
        }

        if (!finiteInRange(balance.quirkDamageMultiplier, Float.MIN_VALUE, 50)) {
            warnings.add("quirk_damage_multiplier out of range, clamping to 1.0.");
            balance.quirkDamageMultiplier = 1.0f;
        }
        if (!finiteInRange(balance.pvpCcDurationMultiplier, 0, 1)) {
            warnings.add("pvp_cc_duration_multiplier out of range [0-1], clamping to 0.5.");
            balance.pvpCcDurationMultiplier = 0.5f;
        }
        if (!finiteInRange(balance.cooldownMultiplier, Float.MIN_VALUE, 10)) {
            warnings.add("cooldown_multiplier out of range, clamping to 1.0.");
            balance.cooldownMultiplier = 1.0f;
        }

        if (performance.maxParticlesPerEffect < 1 || performance.maxParticlesPerEffect > 500) {
            warnings.add("max_particles_per_effect out of range [1-500], clamping to 80.");
            performance.maxParticlesPerEffect = 80;
        }
        if (performance.maxClonesPerPlayer < 1 || performance.maxClonesPerPlayer > 20) {
            warnings.add("max_clones_per_player out of range [1-20], clamping to 4.");
            performance.maxClonesPerPlayer = 4;
        }
        if (performance.maxClonesServerTotal < performance.maxClonesPerPlayer) {
            warnings.add("max_clones_server_total < max_clones_per_player, clamping to 40.");
            performance.maxClonesServerTotal = 40;
        }

        if (!isValidTimeString(quests.dailyResetTimeUtc)) {
            warnings.add("daily_reset_time_utc is invalid (expected HH:MM), defaulting to 06:00.");
            quests.dailyResetTimeUtc = "06:00";
        }

        if (permissions.defaultAdminOpLevel < 0 || permissions.defaultAdminOpLevel > 4) {
            warnings.add("default_admin_op_level out of range [0-4], clamping to 2.");
            permissions.defaultAdminOpLevel = 2;
        }

        if (permissions.nodeOpLevelOverrides == null) {
            warnings.add("node_op_level_overrides is missing, replacing with an empty map.");
            permissions.nodeOpLevelOverrides = new LinkedHashMap<>();
        } else {
            Iterator<Map.Entry<String, Integer>> overrides = permissions.nodeOpLevelOverrides.entrySet().iterator();
            while (overrides.hasNext()) {
                Map.Entry<String, Integer> override = overrides.next();
                String node = override.getKey();
                Integer level = override.getValue();
                if (node == null || node.isBlank() || level == null || level < 0 || level > 4) {
                    warnings.add("node_op_level_overrides contains an invalid node or op level; removing it.");
                    overrides.remove();
                }
            }
        }

        if (!warnings.isEmpty()) {
            SuperwarsMain.LOGGER.warn("Superwars config validation found {} issue(s):", warnings.size());
            warnings.forEach(warning -> SuperwarsMain.LOGGER.warn("  ⚠ {}", warning));
        } else {
            SuperwarsMain.LOGGER.info("Superwars config validation passed — all values OK.");
        }
        return warnings;
    }

    private static float[] normalizeManaUpgradeArray(float[] values, float[] defaults,
            float minimum, float maximum, String propertyName, List<String> warnings) {
        float[] normalized = defaults.clone();
        boolean repaired = values == null || values.length != defaults.length;
        if (values != null) {
            int sharedLength = Math.min(values.length, defaults.length);
            for (int i = 0; i < sharedLength; i++) {
                if (finiteInRange(values[i], minimum, maximum)) normalized[i] = values[i];
                else repaired = true;
            }
        }
        if (repaired) {
            warnings.add(propertyName + " must contain " + defaults.length
                + " finite values in [" + minimum + "-" + maximum + "]; repairing malformed tiers.");
        }
        return normalized;
    }

    private static boolean finiteInRange(float value, float minimum, float maximum) {
        return Float.isFinite(value) && value >= minimum && value <= maximum;
    }

    private static boolean isValidDayOfWeek(String value) {
        if (value == null || value.isBlank()) return false;
        try {
            java.time.DayOfWeek.valueOf(value.trim().toUpperCase(Locale.ROOT));
            return true;
        } catch (IllegalArgumentException invalidDay) {
            return false;
        }
    }

    private static boolean isValidTimeString(String value) {
        if (value == null || !value.matches("\\d{2}:\\d{2}")) return false;
        int hour = Integer.parseInt(value.substring(0, 2));
        int minute = Integer.parseInt(value.substring(3, 5));
        return hour < 24 && minute < 60;
    }
}
