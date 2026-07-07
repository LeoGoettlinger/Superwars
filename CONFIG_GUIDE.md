# Superwars v3 — Configuration Guide

## Overview

Superwars v3 uses a **folder-based config system** with 11 separate JSON files.
Each file controls a specific aspect of the mod.

### Config Location
```
.minecraft/config/superwars/
  features.json       ← Toggle every feature on/off
  database.json       ← SQLite DB path, backup, WAL settings
  mana.json           ← Mana regen, pool sizes, cost multipliers
  balance.json        ← Global damage/cooldown multipliers, per-Quirk overrides
  quirks.json         ← Quirk assignment pool, per-Quirk overrides, upgrade costs
  quests.json         ← Daily/weekly counts, rewards, refresh times
  duels.json          ← Arena positions, ELO, timeouts, rewards
  party.json          ← Party size, bonuses, shared mana settings
  abilities.json      ← Universal Ability unlock/upgrade costs
  performance.json    ← Particle limits, TPS thresholds, entity caps
  messages.json       ← Every player-facing message (fully customisable)
```

All files are:
- **Auto-generated** with defaults on first run
- **Hot-reloaded** via `/superwars reload` (no server restart)
- **Validated** on load (invalid values auto-corrected with a log warning)
- **Documented** with comments inside the file

---

## features.json — Feature Toggles

The most important config file. Disable any feature without uninstalling the mod.

```json
{
  "mod_enabled": true,
  "mana_system_enabled": true,
  "quests_enabled": true,
  "duels_enabled": true,
  "party_enabled": true,
  "universal_abilities_enabled": true,
  "upgrade_system_enabled": true,
  "quirk_pvp_enabled": true,
  "domain_expansion_pvp_enabled": true,
  "scoreboard_enabled": true,
  "domain_bossbar_enabled": true,
  "player_stats_enabled": true,
  "database_enabled": true,
  "quirk_crystal_drops_enabled": true,
  "training_dummies_enabled": true,
  "players_can_spawn_dummies": true,
  "adrenaline_effect_enabled": true,
  "mana_shield_effect_enabled": true,
  "brainwashing_on_players": true,
  "erasure_on_players": true,
  "events_enabled": true,
  "sleep_restores_mana": true,
  ...
}
```

**Example — PvE-only server (disable all PvP Quirk damage):**
```json
{
  "quirk_pvp_enabled": false,
  "domain_expansion_pvp_enabled": false,
  "universal_ability_pvp_enabled": false,
  "duels_enabled": false,
  "brainwashing_on_players": false,
  "erasure_on_players": false
}
```

**Example — Minigame server (quests and stats only, no abilities):**
```json
{
  "mana_system_enabled": false,
  "universal_abilities_enabled": false,
  "upgrade_system_enabled": false,
  "training_dummies_enabled": false
}
```

---

## database.json — Database Configuration

```json
{
  "custom_db_path": "",
  "journal_mode": "WAL",
  "synchronous_mode": "NORMAL",
  "cache_size_kb": 4000,
  "flush_interval_ticks": 1200,
  "async_writes": true,
  "auto_backup_enabled": true,
  "backup_interval_hours": 24,
  "max_backups_to_keep": 7,
  "max_mp_transactions_per_player": 200,
  "quest_log_retention_days": 30,
  "slow_query_log_ms": 100,
  "log_stats_on_startup": true
}
```

### Custom Database Path

To share a database between multiple server instances (e.g. lobby network):
```json
{
  "custom_db_path": "/srv/minecraft/shared/superwars.db"
}
```

Leave blank to use `<world>/data/superwars.db` (default).

### Database Location
- **Multiplayer server:** `server/world/data/superwars.db`
- **Singleplayer:**       `saves/<world_name>/data/superwars.db`
- **Custom path:**        whatever you set in `custom_db_path`

The `.db` file is a standard SQLite database — open it with:
- [DB Browser for SQLite](https://sqlitebrowser.org/) (free, GUI)
- Any SQL client that supports SQLite
- `sqlite3 superwars.db` from the command line

---

## balance.json — Global Balance Multipliers

```json
{
  "quirk_damage_multiplier": 1.0,
  "quirk_pvp_damage_multiplier": 1.0,
  "universal_ability_damage_multiplier": 1.0,
  "cooldown_multiplier": 1.0,
  "global_cooldown_ticks": 10,
  "pvp_cc_duration_multiplier": 0.5,
  "mp_reward_multiplier": 1.0,
  "level_damage_scaling": 0.10,
  "level_cooldown_scaling": 0.05,
  "per_quirk_damage_overrides": {
    "one_for_all": 0.85,
    "all_might_ofa": 0.70,
    "explosion": 0.90
  }
}
```

### Recommended PvP settings
```json
{
  "quirk_pvp_damage_multiplier": 0.65,
  "pvp_cc_duration_multiplier": 0.4,
  "global_cooldown_ticks": 15,
  "per_quirk_damage_overrides": {
    "one_for_all": 0.75,
    "all_might_ofa": 0.55
  }
}
```

---

## mana.json — Mana System

```json
{
  "base_max_mana": 100.0,
  "base_regen_per_second": 2.0,
  "regen_pause_after_ability_seconds": 2.0,
  "lockout_threshold": 10.0,
  "respawn_restore_percent": 50.0,
  "halve_regen_while_damaged": true,
  "sleep_restores_mana_full": true,
  "mana_surge_event_multiplier": 5.0,
  "pool_upgrade_max_mana": [100, 125, 150, 200, 250, 300],
  "regen_upgrade_per_second": [2.0, 3.0, 4.0, 6.0],
  "efficiency_upgrade_reduction": [0.0, 0.08, 0.16, 0.26],
  "global_cost_multiplier": 1.0,
  "quirk_cost_multiplier": 1.0,
  "universal_ability_cost_multiplier": 1.0
}
```

---

## quirks.json — Quirk System

```json
{
  "banned_from_random_pool": ["all_might_ofa", "erasure"],
  "random_pool_whitelist": [],
  "level_up_costs": [0, 0, 50, 70, 100, 150, 200, 250, 300, 350, 400],
  "quirk_crystal_shop_cost": 500,
  "quirk_crystal_mob_drop_chance": 0.005,
  "per_quirk_overrides": {
    "one_for_all": {
      "damage_multiplier": 0.9,
      "cooldown_multiplier": 1.0,
      "mana_cost_multiplier": 1.0,
      "max_level": 10,
      "disabled": false,
      "notes": "Slightly nerfed for PvP balance"
    }
  }
}
```

---

## duels.json — Duel Settings

```json
{
  "challenge_expire_seconds": 30,
  "warmup_ticks": 80,
  "max_duration_seconds": 120,
  "defeat_hp_threshold": 4.0,
  "win_mp_reward": 50,
  "lose_mp_reward": 15,
  "draw_mp_reward": 15,
  "max_bet_amount": 500,
  "elo_k_factor": 32,
  "elo_starting_value": 1000,
  "isolate_duel_damage": true,
  "broadcast_results": true,
  "arena_pos1_x": 0, "arena_pos1_y": 0, "arena_pos1_z": 0,
  "arena_pos2_x": 0, "arena_pos2_y": 0, "arena_pos2_z": 0,
  "save_restore_inventory": true,
  "save_restore_position": true,
  "post_duel_min_hp": 8.0
}
```

### Set up a fixed arena
```json
{
  "arena_pos1_x": 100, "arena_pos1_y": 64, "arena_pos1_z": 0,
  "arena_pos2_x": 110, "arena_pos2_y": 64, "arena_pos2_z": 0,
  "arena_dimension": "minecraft:overworld"
}
```

---

## messages.json — Custom Messages

Every player-facing message is fully customisable. Supports:
- Minecraft colour codes (`§e`, `§a`, `§c`, etc.)
- Placeholders: `{player}`, `{quirk}`, `{level}`, `{mp}`, `{mana}`, `{quest}`, `{opponent}`, `{elo}`
- Empty string `""` to suppress the message entirely

```json
{
  "welcome_new_player": "\n§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n§e§l  ⚡ WELCOME TO {player}'s QUIRK JOURNEY ⚡\n§7Your Quirk: §e{quirk}\n§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━",
  "quest_complete": "§a[Quests] ✔ {quest} complete! §6+{mp} MP",
  "duel_start": "§c§l⚔ ROUND 1 — FIGHT! ⚔"
}
```

---

## performance.json — Performance Tuning

```json
{
  "max_particles_per_effect": 80,
  "particle_reduction_tps_threshold": 15.0,
  "particle_reduction_factor": 0.5,
  "particle_disable_tps_threshold": 10.0,
  "max_clones_per_player": 4,
  "max_clones_server_total": 40,
  "max_training_dummies_per_player": 3,
  "max_training_dummies_server_total": 20,
  "hud_sync_interval_ticks": 2,
  "scoreboard_update_interval_ticks": 20,
  "idle_particle_interval_ticks": 15
}
```

### Low-end server settings
```json
{
  "max_particles_per_effect": 30,
  "particle_reduction_tps_threshold": 18.0,
  "particle_reduction_factor": 0.25,
  "particle_disable_tps_threshold": 14.0,
  "max_clones_server_total": 20,
  "hud_sync_interval_ticks": 4,
  "scoreboard_update_interval_ticks": 40
}
```

---

## Hot Reloading

All config files can be reloaded at runtime:
```
/superwars reload
```

This reloads all 11 config files simultaneously. Changes take effect immediately.
No server restart required.

The reload command will print a summary and log any validation warnings.

---

## Multiplayer vs Singleplayer

| Aspect | Multiplayer | Singleplayer |
|--------|-------------|--------------|
| Config location | `.minecraft/config/superwars/` | `.minecraft/config/superwars/` |
| Database location | `server/world/data/superwars.db` | `saves/<world>/data/superwars.db` |
| Data isolation | All players share one DB | Per-world DB |
| State on world switch | Auto-cleared on server stop | Auto-cleared on world exit |
| Config same? | ✅ Yes | ✅ Yes |

Configs are always in `.minecraft/config/` — never inside a world folder.
This means config changes affect ALL worlds on that installation.
