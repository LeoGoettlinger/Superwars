package net.samplecraft.superwars.admin;

import net.samplecraft.superwars.SuperwarsMain;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MpTransactionLog
 *
 * Records every Magic Points change with source, amount, and timestamp.
 * Stores the last 50 transactions per player in memory.
 * Used by /mp history <player>.
 *
 * Transaction sources:
 *   QUEST, ADMIN_GIVE, ADMIN_TAKE, ADMIN_SET,
 *   ITEM_SCROLL, ITEM_TOME, DUEL_WIN, DUEL_LOSE,
 *   STREAK_BONUS, UPGRADE_SPEND, PARTY_BONUS
 */
public class MpTransactionLog {

    public enum Source {
        QUEST, ADMIN_GIVE, ADMIN_TAKE, ADMIN_SET,
        ITEM_SCROLL, ITEM_TOME, DUEL_WIN, DUEL_LOSE,
        STREAK_BONUS, UPGRADE_SPEND, PARTY_BONUS
    }

    public record Transaction(
        Source source,
        int    amount,   // positive = gained, negative = spent
        int    balance,  // MP balance after this transaction
        String detail,   // optional description (quest name, admin name, etc.)
        long   timestamp // System.currentTimeMillis()
    ) {
        public String format() {
            String sign   = amount >= 0 ? "§a+" : "§c";
            String srcStr = "§8[" + source.name() + "]";
            String time   = DateTimeFormatter.ofPattern("MM/dd HH:mm")
                .withZone(ZoneOffset.UTC).format(Instant.ofEpochMilli(timestamp));
            return String.format("§7%s %s%s%d MP §8(→%d)%s §8%s",
                time, srcStr, sign, amount, balance,
                detail.isBlank() ? "" : " §7" + detail, "UTC");
        }
    }

    private static final int MAX_PER_PLAYER = 50;
    private static final Map<UUID, Deque<Transaction>> LOG = new ConcurrentHashMap<>();

    public static void record(UUID playerUuid, Source source, int amount, int newBalance, String detail) {
        LOG.computeIfAbsent(playerUuid, k -> new ArrayDeque<>())
            .addLast(new Transaction(source, amount, newBalance, detail != null ? detail : "",
                System.currentTimeMillis()));

        // Keep only the last MAX_PER_PLAYER entries
        Deque<Transaction> deque = LOG.get(playerUuid);
        while (deque != null && deque.size() > MAX_PER_PLAYER) {
            deque.pollFirst();
        }
    }

    /** Get last N transactions for a player (most recent first). */
    public static List<Transaction> get(UUID playerUuid, int limit) {
        Deque<Transaction> deque = LOG.getOrDefault(playerUuid, new ArrayDeque<>());
        List<Transaction> result = new ArrayList<>(deque);
        Collections.reverse(result);
        return result.subList(0, Math.min(limit, result.size()));
    }

    public static void clear(UUID playerUuid) { LOG.remove(playerUuid); }

    /** Clear all in-memory logs (called on server stop for singleplayer cleanup). */
    public static void clearAll() { LOG.clear(); }
}
