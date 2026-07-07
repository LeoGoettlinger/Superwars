package net.samplecraft.superwars.config;

import net.samplecraft.superwars.SuperwarsMain;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates the loaded SuperwarsConfig for sane values.
 * Called after every load/reload. Logs warnings for invalid values
 * and clamps them to safe defaults automatically.
 */
public class ConfigValidator {

    public static List<String> validate(SuperwarsConfig cfg) {
        List<String> warnings = new ArrayList<>();
        // Validate DatabaseConfig type field
        DatabaseConfig db = net.samplecraft.superwars.config.ConfigManager.getDatabase();
        if (db != null) {
            if (!java.util.Set.of("sqlite","mysql","mariadb").contains(db.type.toLowerCase())) {
                warnings.add("database.type must be sqlite, mysql, or mariadb. Got: " + db.type + ". Defaulting to sqlite.");
                db.type = "sqlite";
            }
        }

        // Mana
        if (cfg.baseMaxMana < 10 || cfg.baseMaxMana > 10000) {
            warnings.add("base_max_mana out of range [10-10000], clamping to 100.");
            cfg.baseMaxMana = 100f;
        }
        if (cfg.baseRegenPerSecond < 0 || cfg.baseRegenPerSecond > 100) {
            warnings.add("base_regen_per_second out of range [0-100], clamping to 2.");
            cfg.baseRegenPerSecond = 2f;
        }
        if (cfg.manaOnRespawnPercent < 0 || cfg.manaOnRespawnPercent > 100) {
            warnings.add("mana_on_respawn_percent out of range [0-100], clamping to 50.");
            cfg.manaOnRespawnPercent = 50f;
        }
        if (cfg.manaDeathThreshold < 0 || cfg.manaDeathThreshold >= cfg.baseMaxMana) {
            warnings.add("mana_death_threshold invalid, clamping to 10.");
            cfg.manaDeathThreshold = 10f;
        }

        // Quest timings
        if (cfg.dailyQuestCount < 1 || cfg.dailyQuestCount > 20) {
            warnings.add("daily_quest_count out of range [1-20], clamping to 4.");
            cfg.dailyQuestCount = 4;
        }
        if (cfg.weeklyQuestCount < 1 || cfg.weeklyQuestCount > 10) {
            warnings.add("weekly_quest_count out of range [1-10], clamping to 2.");
            cfg.weeklyQuestCount = 2;
        }
        if (cfg.streakBonusMp < 0 || cfg.streakBonusMp > 10000) {
            warnings.add("streak_bonus_mp out of range, clamping to 20.");
            cfg.streakBonusMp = 20;
        }
        if (cfg.mpMultiplier <= 0 || cfg.mpMultiplier > 100) {
            warnings.add("mp_multiplier out of range (0-100], clamping to 1.0.");
            cfg.mpMultiplier = 1.0f;
        }

        // Balance multipliers
        if (cfg.quirkDamageMultiplier <= 0 || cfg.quirkDamageMultiplier > 50) {
            warnings.add("quirk_damage_multiplier out of range, clamping to 1.0.");
            cfg.quirkDamageMultiplier = 1.0f;
        }
        if (cfg.pvpCcDurationMultiplier < 0 || cfg.pvpCcDurationMultiplier > 1) {
            warnings.add("pvp_cc_duration_multiplier out of range [0-1], clamping to 0.5.");
            cfg.pvpCcDurationMultiplier = 0.5f;
        }
        if (cfg.cooldownMultiplier <= 0 || cfg.cooldownMultiplier > 10) {
            warnings.add("cooldown_multiplier out of range, clamping to 1.0.");
            cfg.cooldownMultiplier = 1.0f;
        }

        // Performance
        if (cfg.maxParticlesPerEffect < 1 || cfg.maxParticlesPerEffect > 500) {
            warnings.add("max_particles_per_effect out of range [1-500], clamping to 80.");
            cfg.maxParticlesPerEffect = 80;
        }
        if (cfg.maxClonesPerPlayer < 1 || cfg.maxClonesPerPlayer > 20) {
            warnings.add("max_clones_per_player out of range [1-20], clamping to 4.");
            cfg.maxClonesPerPlayer = 4;
        }
        if (cfg.maxClonesServerTotal < cfg.maxClonesPerPlayer) {
            warnings.add("max_clones_server_total < max_clones_per_player, clamping to 40.");
            cfg.maxClonesServerTotal = 40;
        }

        // Time string validation
        if (!isValidTimeString(cfg.dailyResetTimeUtc)) {
            warnings.add("daily_reset_time_utc is invalid (expected HH:MM), defaulting to 06:00.");
            cfg.dailyResetTimeUtc = "06:00";
        }

        // Permissions
        if (cfg.opLevelRequired < 0 || cfg.opLevelRequired > 4) {
            warnings.add("op_level_required out of range [0-4], clamping to 2.");
            cfg.opLevelRequired = 2;
        }

        if (!warnings.isEmpty()) {
            SuperwarsMain.LOGGER.warn("Superwars config validation found {} issue(s):", warnings.size());
            warnings.forEach(w -> SuperwarsMain.LOGGER.warn("  ⚠ {}", w));
        } else {
            SuperwarsMain.LOGGER.info("Superwars config validation passed — all values OK.");
        }

        return warnings;
    }

    private static boolean isValidTimeString(String s) {
        if (s == null || !s.matches("\\d{2}:\\d{2}")) return false;
        String[] parts = s.split(":");
        int h = Integer.parseInt(parts[0]), m = Integer.parseInt(parts[1]);
        return h >= 0 && h < 24 && m >= 0 && m < 60;
    }
}
