package net.samplecraft.superwars.event;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.config.SuperwarsConfig;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * EventManager — time-limited server-wide events that modify mod behaviour.
 *
 * Active events affect all players simultaneously.
 * Only one event can be active at a time.
 *
 * Available events:
 * ┌─────────────────┬────────────────────────────────────────────────────┐
 * │ DOUBLE_MP       │ All quest MP rewards ×2                            │
 * │ TRIPLE_MP       │ All quest MP rewards ×3                            │
 * │ ZERO_COOLDOWN   │ All ability cooldowns reduced to 0.1s              │
 * │ MANA_SURGE      │ Mana regenerates ×5 faster                         │
 * │ QUIRK_BOOST     │ All Quirk damage ×1.5                              │
 * │ TRAINING        │ Spawn 3 Training Dummies per player automatically   │
 * │ DUEL_FRENZY     │ Duels reward ×3 MP, all duels last 60s max         │
 * │ FREE_UPGRADES   │ All Quest Menu upgrades cost 0 MP for the duration │
 * └─────────────────┴────────────────────────────────────────────────────┘
 *
 * Commands:
 *   /superwars event <type> <minutes>   — start an event
 *   /superwars event end                — cancel current event
 *   /superwars event status             — show active event info
 */
public class EventManager {

    public enum EventType {
        DOUBLE_MP        ("Double MP",        "§6All quest rewards doubled!"),
        TRIPLE_MP        ("Triple MP",        "§6All quest rewards tripled!"),
        ZERO_COOLDOWN    ("Zero Cooldown",    "§bAbility cooldowns reduced to near-zero!"),
        MANA_SURGE       ("Mana Surge",       "§bMana regenerates ×5 faster!"),
        QUIRK_BOOST      ("Quirk Boost",      "§eAll Quirk damage increased ×1.5!"),
        DUEL_FRENZY      ("Duel Frenzy",      "§cDuel MP rewards ×3 — fight everyone!"),
        FREE_UPGRADES    ("Free Upgrades",    "§aAll upgrades cost §l0 MP§r§a for the duration!");

        public final String displayName;
        public final String announcement;

        EventType(String displayName, String announcement) {
            this.displayName = displayName;
            this.announcement = announcement;
        }
    }

    public record ActiveEvent(EventType type, long endTimeMs, String startedBy) {
        public boolean isExpired() { return System.currentTimeMillis() > endTimeMs; }
        public long remainingMs()  { return Math.max(0, endTimeMs - System.currentTimeMillis()); }
        public String remainingFormatted() {
            long mins = remainingMs() / 60000;
            long secs = (remainingMs() % 60000) / 1000;
            return mins > 0 ? mins + "m " + secs + "s" : secs + "s";
        }
    }

    private static final AtomicReference<ActiveEvent> ACTIVE = new AtomicReference<>(null);

    // ── Start / End ───────────────────────────────────────────────────────

    public static void start(MinecraftServer server, EventType type, int durationMinutes, String startedBy) {
        long endTime = System.currentTimeMillis() + (long) durationMinutes * 60_000;
        ActiveEvent event = new ActiveEvent(type, endTime, startedBy);
        ACTIVE.set(event);

        // Broadcast to all players
        Component announcement = Component.literal(
            "\n§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "§e§l  ⚡ SUPERWARS EVENT STARTED ⚡\n" +
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "§f  " + type.announcement + "\n" +
            "§7  Duration: §f" + durationMinutes + " minute" + (durationMinutes == 1 ? "" : "s") + "\n" +
            "§7  Started by: §f" + startedBy + "\n" +
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
        );
        server.getPlayerList().broadcastSystemMessage(announcement, false);

        // Apply immediate effects
        applyOnStart(server, type);
    }

    public static void end(MinecraftServer server, boolean expired) {
        ActiveEvent event = ACTIVE.getAndSet(null);
        if (event == null) return;

        // Restore modified config values
        restoreConfig(event.type());

        String reason = expired ? "Time's up!" : "Ended by admin";
        server.getPlayerList().broadcastSystemMessage(Component.literal(
            "§8[Superwars] §7Event §f" + event.type().displayName + " §7ended. " + reason
        ), false);
    }

    // ── Tick (called from SuperwarsTicker) ────────────────────────────────

    public static void tick(MinecraftServer server) {
        ActiveEvent event = ACTIVE.get();
        if (event != null && event.isExpired()) {
            end(server, true);
        }
    }

    // ── Query ─────────────────────────────────────────────────────────────

    public static Optional<ActiveEvent> getActive() {
        return Optional.ofNullable(ACTIVE.get());
    }

    public static boolean isActive() { return ACTIVE.get() != null; }

    /** Clear transient event state when its world/session is unloaded. */
    public static void clearAllState() { ACTIVE.set(null); }

    public static boolean hasEvent(EventType type) {
        ActiveEvent e = ACTIVE.get();
        return e != null && e.type() == type;
    }

    /**
     * Returns the effective MP multiplier including any active event bonus.
     * Called from QuestManager.onQuestComplete().
     */
    public static float getMpMultiplier() {
        ActiveEvent e = ACTIVE.get();
        if (e == null) return SuperwarsConfig.get().mpMultiplier;
        return switch (e.type()) {
            case DOUBLE_MP -> SuperwarsConfig.get().mpMultiplier * 2f;
            case TRIPLE_MP -> SuperwarsConfig.get().mpMultiplier * 3f;
            default        -> SuperwarsConfig.get().mpMultiplier;
        };
    }

    /**
     * Returns the effective Quirk damage multiplier including event bonus.
     */
    public static float getDamageMultiplier() {
        return hasEvent(EventType.QUIRK_BOOST)
            ? SuperwarsConfig.get().quirkDamageMultiplier * 1.5f
            : SuperwarsConfig.get().quirkDamageMultiplier;
    }

    /**
     * Returns the effective cooldown multiplier.
     */
    public static float getCooldownMultiplier() {
        return hasEvent(EventType.ZERO_COOLDOWN) ? 0.05f : SuperwarsConfig.get().cooldownMultiplier;
    }

    /**
     * Returns the effective Mana regen per second.
     */
    public static float getManaRegenMultiplier() {
        return hasEvent(EventType.MANA_SURGE) ? 5.0f : 1.0f;
    }

    /**
     * Returns whether all upgrades are free.
     */
    public static boolean areFreeUpgrades() {
        return hasEvent(EventType.FREE_UPGRADES);
    }

    /**
     * Returns the effective duel win MP including event bonus.
     */
    public static int getDuelWinMp() {
        int base = SuperwarsConfig.get().duelWinMp;
        return hasEvent(EventType.DUEL_FRENZY) ? base * 3 : base;
    }

    // ── Internal helpers ───────────────────────────────────────────────────

    private static void applyOnStart(MinecraftServer server, EventType type) {
        // Most effects are applied via the getter methods above.
        // TRAINING type needs immediate action.
    }

    private static void restoreConfig(EventType type) {
        // All effects are read dynamically via getters — nothing to restore
    }
}
