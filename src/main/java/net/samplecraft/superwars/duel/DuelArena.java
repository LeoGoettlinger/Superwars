package net.samplecraft.superwars.duel;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * DuelArena — manages pre-duel state saving and post-duel restoration.
 *
 * On duel start, saves:
 *   - Player position + dimension
 *   - Player health
 *   - Player food + saturation
 *   - Player inventory (as NBT)
 *   - All active status effects
 *
 * On duel end, restores everything to pre-duel state.
 * This prevents duels from permanently affecting the game world.
 *
 * Arena Positions:
 *   Duels can use either:
 *     A) In-place (players fight where they stand — default)
 *     B) Dedicated arena positions (configurable in config.json)
 *        When arena positions are set, both players are teleported
 *        to fixed spawn points, ensuring a fair environment.
 *
 * The arena system also handles:
 *   - Warmup countdown (3-2-1 GO with action bar messages)
 *   - Damage immunity during warmup
 *   - Teleporting spectators to vantage point
 */
public class DuelArena {

    /** Saved state for one player, captured at duel start. */
    public static class SavedState {
        public final Vec3    position;
        public final float    yaw, pitch;
        public final ResourceKey<Level> dimension;
        public final float    health;
        public final int      foodLevel;
        public final float    saturation;
        public final List<ItemStack> inventory;
        public final List<MobEffectInstance> effects;
        public final int      experienceLevel;
        public final float    experienceProgress;

        public SavedState(ServerPlayer player) {
            this.position          = player.position();
            this.yaw               = player.getYRot();
            this.pitch             = player.getXRot();
            this.dimension         = player.level().dimension();
            this.health            = player.getHealth();
            this.foodLevel         = player.getFoodData().getFoodLevel();
            this.saturation        = player.getFoodData().getSaturationLevel();
            this.experienceLevel   = player.experienceLevel;
            this.experienceProgress= player.experienceProgress;

            this.inventory = new ArrayList<>();
            if (net.samplecraft.superwars.config.ConfigManager.getDuels().saveRestoreInventory) {
                for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                    this.inventory.add(player.getInventory().getItem(slot).copy());
                }
            }

            // Save status effects
            this.effects = new ArrayList<>(player.getActiveEffects().stream()
                .map(e -> new MobEffectInstance(
                    e.getEffect(), e.getDuration(), e.getAmplifier(),
                    e.isAmbient(), e.isVisible()))
                .toList());
        }
    }

    // Stored pre-duel states: playerUUID → SavedState
    private static final Map<UUID, SavedState> SAVED = new java.util.concurrent.ConcurrentHashMap<>();

    /** Save a player's state before the duel starts. */
    public static void saveState(ServerPlayer player) {
        SAVED.put(player.getUUID(), new SavedState(player));
    }

    /**
     * Restore a player's pre-duel state.
     * Called after duel ends (win, loss, draw, or forfeit).
     */
    public static void restoreState(ServerPlayer player) {
        restoreState(player, true);
    }

    /** Restore a participant during server shutdown without adding temporary buffs. */
    public static void restoreStateForShutdown(ServerPlayer player) {
        restoreState(player, false);
    }

    private static void restoreState(ServerPlayer player, boolean grantAftercare) {
        SavedState state = SAVED.remove(player.getUUID());
        if (state == null) {
            // No saved state — ordinary duel completion heals; shutdown must not alter it.
            if (grantAftercare) player.setHealth(player.getMaxHealth());
            return;
        }

        var duelConfig = net.samplecraft.superwars.config.ConfigManager.getDuels();
        if (duelConfig == null || duelConfig.saveRestorePosition) {
            if (!DuelTeleport.teleport(player, state.dimension,
                    state.position.x, state.position.y, state.position.z, state.yaw, state.pitch)) {
                player.teleportTo(state.position.x, state.position.y, state.position.z);
                player.setYRot(state.yaw);
                player.setXRot(state.pitch);
            }
        }

        // Respect the configured post-duel floor, clamped to the player's current max health.
        float minimumHealth = duelConfig != null ? duelConfig.postDuelMinHp : 8f;
        player.setHealth(DuelArenaPolicy.restoredHealth(
            state.health, player.getMaxHealth(), minimumHealth));

        // Restore food, inventory, and experience according to duel settings.
        player.getFoodData().setFoodLevel(state.foodLevel);
        player.getFoodData().setSaturation(state.saturation);
        if (net.samplecraft.superwars.config.ConfigManager.getDuels().saveRestoreInventory
                && !state.inventory.isEmpty()) {
            int slots = Math.min(state.inventory.size(), player.getInventory().getContainerSize());
            for (int slot = 0; slot < slots; slot++) {
                player.getInventory().setItem(slot, state.inventory.get(slot).copy());
            }
        }
        player.experienceLevel = state.experienceLevel;
        player.experienceProgress = state.experienceProgress;

        // Clear current effects and restore original ones
        new ArrayList<>(player.getActiveEffects()).forEach(e -> player.removeEffect(e.getEffect()));
        state.effects.forEach(player::addEffect);

        // Grant brief invulnerability after ordinary duel completion, but do not
        // persist those temporary buffs when the server/world is closing.
        if (grantAftercare) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 4, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2, false, false));
        }
    }

    /** Clear saved player states after shutdown recovery has been attempted. */
    public static void clearAllState() { SAVED.clear(); }

    /** Clear saved state without restoring (e.g., player disconnect during duel). */
    public static void clearState(UUID playerUuid) {
        SAVED.remove(playerUuid);
    }

    /**
     * Apply duel warmup effects to a player.
     * During warmup, players are immune to damage and slowed.
     */
    public static void applyWarmup(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(
            MobEffects.RESISTANCE, 80, 4, false, false));   // 4s damage immunity
        player.addEffect(new MobEffectInstance(
            MobEffects.SLOWNESS, 80, 6, false, false));     // can't move during countdown
    }

    /**
     * Remove warmup effects when the duel begins.
     */
    public static void removeWarmup(ServerPlayer player) {
        player.removeEffect(MobEffects.RESISTANCE);
        player.removeEffect(MobEffects.SLOWNESS);
    }

    /** Teleport both players to configured arena positions if set in config. */
    public static void teleportToArena(ServerPlayer challenger, ServerPlayer defender,
                                        net.minecraft.server.level.ServerLevel world) {
        net.samplecraft.superwars.config.SuperwarsConfig cfg =
            net.samplecraft.superwars.config.SuperwarsConfig.get();

        // Only use the fixed arena when both configured spawn points are complete and finite.
        if (!DuelArenaPolicy.hasCompleteArena(
                cfg.duelArenaPos1X, cfg.duelArenaPos1Y, cfg.duelArenaPos1Z,
                cfg.duelArenaPos2X, cfg.duelArenaPos2Y, cfg.duelArenaPos2Z)) return;

        ServerLevel arenaWorld = resolveArenaWorld(world,
            net.samplecraft.superwars.config.ConfigManager.getDuels());
        if (!DuelTeleport.teleport(challenger, arenaWorld.dimension(),
                cfg.duelArenaPos1X, cfg.duelArenaPos1Y, cfg.duelArenaPos1Z,
                challenger.getYRot(), challenger.getXRot())) {
            challenger.teleportTo(cfg.duelArenaPos1X, cfg.duelArenaPos1Y, cfg.duelArenaPos1Z);
        }
        if (!DuelTeleport.teleport(defender, arenaWorld.dimension(),
                cfg.duelArenaPos2X, cfg.duelArenaPos2Y, cfg.duelArenaPos2Z,
                defender.getYRot(), defender.getXRot())) {
            defender.teleportTo(cfg.duelArenaPos2X, cfg.duelArenaPos2Y, cfg.duelArenaPos2Z);
        }
    }

    private static ServerLevel resolveArenaWorld(ServerLevel fallback,
            net.samplecraft.superwars.config.DuelsConfig config) {
        if (config == null || config.arenaDimension == null || config.arenaDimension.isBlank()) return fallback;
        try {
            var location = net.minecraft.resources.ResourceLocation.parse(config.arenaDimension.trim());
            var key = net.minecraft.resources.ResourceKey.<net.minecraft.world.level.Level>create(
                net.minecraft.core.registries.Registries.DIMENSION, location);
            ServerLevel configuredWorld = fallback.getServer().getLevel(key);
            return configuredWorld != null ? configuredWorld : fallback;
        } catch (IllegalArgumentException invalidDimension) {
            return fallback;
        }
    }
}
