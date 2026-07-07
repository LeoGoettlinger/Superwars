package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * features.json — Toggle every major Superwars feature independently.
 *
 * Set any value to false to completely disable that feature.
 * Disabling a feature:
 *   - Removes its commands from the command tree
 *   - Blocks all related ability activations
 *   - Hides its HUD elements
 *   - Skips its tick processing (performance gain)
 *
 * All values default to true (full feature set enabled).
 */
public class FeaturesConfig {

    // ── Core systems ──────────────────────────────────────────────────────

    /** Master switch — set false to completely disable Superwars without uninstalling. */
    @SerializedName("mod_enabled")
    public boolean modEnabled = true;

    /** Assign a random Quirk to new players on first join. */
    @SerializedName("auto_assign_quirk_on_join")
    public boolean autoAssignQuirkOnJoin = true;

    /** Only operators can assign Quirks; disables random assignment entirely. */
    @SerializedName("op_only_quirk_assignment")
    public boolean opOnlyQuirkAssignment = false;

    // ── Game systems ──────────────────────────────────────────────────────

    /** Enable the Mana system (bar, regen, costs). If false, all abilities are free. */
    @SerializedName("mana_system_enabled")
    public boolean manaSystemEnabled = true;

    /** Enable the Quest system (daily/weekly quests, MP rewards). */
    @SerializedName("quests_enabled")
    public boolean questsEnabled = true;

    /** Enable the Duel system (/duel commands, ELO, arena). */
    @SerializedName("duels_enabled")
    public boolean duelsEnabled = true;

    /** Enable the Party system (/party commands, bonuses, chat). */
    @SerializedName("party_enabled")
    public boolean partyEnabled = true;

    /** Enable Universal Abilities (Rasengan, Chidori, Shadow Clone, Domain Expansions). */
    @SerializedName("universal_abilities_enabled")
    public boolean universalAbilitiesEnabled = true;

    /** Enable the Upgrade system (Quest Menu, MP spending on upgrades). */
    @SerializedName("upgrade_system_enabled")
    public boolean upgradeSystemEnabled = true;

    // ── Combat ────────────────────────────────────────────────────────────

    /** Enable Quirk abilities dealing damage to players (PvP). */
    @SerializedName("quirk_pvp_enabled")
    public boolean quirkPvpEnabled = true;

    /** Enable Domain Expansion abilities in PvP. */
    @SerializedName("domain_expansion_pvp_enabled")
    public boolean domainExpansionPvpEnabled = true;

    /** Enable Universal Abilities in PvP. */
    @SerializedName("universal_ability_pvp_enabled")
    public boolean universalAbilityPvpEnabled = true;

    /** Enable the Global Cooldown (GCD) between abilities. */
    @SerializedName("global_cooldown_enabled")
    public boolean globalCooldownEnabled = true;

    // ── Social ────────────────────────────────────────────────────────────

    /** Enable the Scoreboard sidebar showing MP leaderboard. */
    @SerializedName("scoreboard_enabled")
    public boolean scoreboardEnabled = true;

    /** Enable Domain Expansion Boss Bar countdown timer. */
    @SerializedName("domain_bossbar_enabled")
    public boolean domainBossbarEnabled = true;

    /** Enable the Player Stats system (/stats commands + GUI). */
    @SerializedName("player_stats_enabled")
    public boolean playerStatsEnabled = true;

    /** Enable the SQLite database (if false, falls back to NBT files). */
    @SerializedName("database_enabled")
    public boolean databaseEnabled = true;

    // ── Items ─────────────────────────────────────────────────────────────

    /** Allow Quirk Crystals to drop from mobs and appear in loot tables. */
    @SerializedName("quirk_crystal_drops_enabled")
    public boolean quirkCrystalDropsEnabled = true;

    /** Allow mod items to appear in dungeon/village/bastion loot tables. */
    @SerializedName("loot_table_injection_enabled")
    public boolean lootTableInjectionEnabled = true;

    // ── Training ──────────────────────────────────────────────────────────

    /** Enable the Training Dummy feature (/training commands). */
    @SerializedName("training_dummies_enabled")
    public boolean trainingDummiesEnabled = true;

    /** Allow players to spawn their own Training Dummies (not just admins). */
    @SerializedName("players_can_spawn_dummies")
    public boolean playersCanSpawnDummies = true;

    // ── Specific features ─────────────────────────────────────────────────

    /** Enable the Adrenaline Effect (auto-triggers at low HP). */
    @SerializedName("adrenaline_effect_enabled")
    public boolean adrenalineEffectEnabled = true;

    /** Enable Mana Shield (absorbs damage by draining Mana). */
    @SerializedName("mana_shield_effect_enabled")
    public boolean manaShieldEffectEnabled = true;

    /** Enable Shinsou's Brainwashing on players (PvP control effect). */
    @SerializedName("brainwashing_on_players")
    public boolean brainwashingOnPlayers = true;

    /** Enable Erasure Quirk erasing other players' Quirks. */
    @SerializedName("erasure_on_players")
    public boolean erasureOnPlayers = true;

    /** Enable server-wide event system (/superwars event). */
    @SerializedName("events_enabled")
    public boolean eventsEnabled = true;

    /** Enable sleeping in a bed to restore Mana to full. */
    @SerializedName("sleep_restores_mana")
    public boolean sleepRestoresMana = true;
}
