package net.samplecraft.superwars.admin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

/**
 * AdminBroadcast — styled server-wide announcements for admins.
 *
 * Provides three tiers:
 *   INFO    — §7 grey box, informational
 *   WARNING — §e yellow box, attention-required
 *   ALERT   — §c red box, urgent / critical
 *   EVENT   — §6 gold box, celebratory
 *
 * Used by /superwars broadcast and internal event system.
 */
public class AdminBroadcast {

    public enum Level { INFO, WARNING, ALERT, EVENT }

    private static final String BAR_CHAR = "━";
    private static final int    BAR_LEN  = 30;

    public static void send(MinecraftServer server, String message, Level level) {
        String[] parts = buildParts(message, level);
        Component text = Component.literal(parts[0] + "\n" + parts[1] + "\n" + parts[2]);
        server.getPlayerList().broadcastSystemMessage(text, false);
    }

    /** Send to a single player (e.g. admin confirmation). */
    public static void sendTo(ServerPlayer player, String message, Level level) {
        String[] parts = buildParts(message, level);
        player.sendSystemMessage(Component.literal(parts[0] + "\n" + parts[1] + "\n" + parts[2]));
    }

    private static String[] buildParts(String message, Level level) {
        String colour = switch (level) {
            case INFO    -> "§7";
            case WARNING -> "§e";
            case ALERT   -> "§c";
            case EVENT   -> "§6";
        };
        String icon = switch (level) {
            case INFO    -> "ℹ";
            case WARNING -> "⚠";
            case ALERT   -> "✖";
            case EVENT   -> "⭐";
        };
        String bar = colour + "§l" + BAR_CHAR.repeat(BAR_LEN);
        String header = bar;
        String body   = colour + "  " + icon + " §f" + message;
        String footer = bar;
        return new String[]{ header, body, footer };
    }

    /** Quick helpers */
    public static void info(MinecraftServer s, String m)    { send(s, m, Level.INFO); }
    public static void warning(MinecraftServer s, String m) { send(s, m, Level.WARNING); }
    public static void alert(MinecraftServer s, String m)   { send(s, m, Level.ALERT); }
    public static void event(MinecraftServer s, String m)   { send(s, m, Level.EVENT); }
}
