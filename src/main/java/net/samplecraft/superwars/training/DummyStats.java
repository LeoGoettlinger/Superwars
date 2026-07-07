package net.samplecraft.superwars.training;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * DummyStats — tracks per-dummy combat performance metrics.
 *
 * Updated on every damage event.
 *
 * Metrics:
 *   sessionDamage     — total hearts dealt in current session
 *   totalDamage       — lifetime total hearts dealt to this dummy
 *   peakSingleHit     — highest single hit (hearts) ever landed
 *   hitCount          — total number of distinct hits
 *   comboCount        — current combo (hits within 1.5s of each other)
 *   maxCombo          — highest combo ever achieved on this dummy
 *   dpsWindow         — rolling 5s window for DPS calculation (damage per 5s / 5)
 *   sessionStartMs    — when the current session began
 *   lastHitMs         — timestamp of most recent hit (for combo tracking)
 */
public class DummyStats {

    private static final long COMBO_WINDOW_MS = 1500; // 1.5s between hits = combo
    private static final int  DPS_WINDOW_S    = 5;

    public float sessionDamage   = 0f;
    public float totalDamage     = 0f;
    public float peakSingleHit   = 0f;
    public int   hitCount        = 0;
    public int   comboCount      = 0;
    public int   maxCombo        = 0;
    public long  sessionStartMs  = System.currentTimeMillis();
    public long  lastHitMs       = 0;

    // Rolling DPS window: each entry is (damageDealt, timestamp)
    private final Deque<float[]> dpsWindow = new ArrayDeque<>();

    /** Call every time the dummy takes damage. */
    public void recordHit(float heartsDealt) {
        long now = System.currentTimeMillis();

        sessionDamage += heartsDealt;
        totalDamage   += heartsDealt;
        hitCount++;
        peakSingleHit = Math.max(peakSingleHit, heartsDealt);

        // Combo tracking
        if (now - lastHitMs <= COMBO_WINDOW_MS) {
            comboCount++;
        } else {
            comboCount = 1;
        }
        maxCombo = Math.max(maxCombo, comboCount);
        lastHitMs = now;

        // DPS window
        dpsWindow.addLast(new float[]{ heartsDealt, now });
        // Remove entries older than DPS_WINDOW_S seconds
        long cutoff = now - (DPS_WINDOW_S * 1000L);
        while (!dpsWindow.isEmpty() && dpsWindow.peekFirst()[1] < cutoff) {
            dpsWindow.pollFirst();
        }
    }

    /** Current DPS (hearts per second over the last 5 seconds). */
    public float getDps() {
        long now = System.currentTimeMillis();
        long cutoff = now - (DPS_WINDOW_S * 1000L);
        float dmg = 0;
        for (float[] entry : dpsWindow) {
            if (entry[1] >= cutoff) dmg += entry[0];
        }
        return dmg / DPS_WINDOW_S;
    }

    /** Session duration in seconds. */
    public float getSessionSeconds() {
        return (System.currentTimeMillis() - sessionStartMs) / 1000f;
    }

    /** Average DPS for the whole session. */
    public float getSessionDps() {
        float elapsed = getSessionSeconds();
        return elapsed > 0 ? sessionDamage / elapsed : 0;
    }

    /** Reset session stats (but keep lifetime stats). */
    public void resetSession() {
        sessionDamage  = 0f;
        hitCount       = 0;
        comboCount     = 0;
        maxCombo       = 0;
        dpsWindow.clear();
        sessionStartMs = System.currentTimeMillis();
    }

    /** Format a full stat report. */
    public String formatFull(String dummyName) {
        return String.format(
            "§6§l━━━━ 🎯 Training Stats: %s §6§l━━━━\n" +
            "§eSession Damage: §f%.1f♥  §7(avg DPS: §f%.1f♥/s§7)\n" +
            "§eLive DPS (5s):  §f%.1f♥/s\n" +
            "§ePeak Single Hit: §f%.1f♥\n" +
            "§eHit Count:      §f%d\n" +
            "§eMax Combo:      §f%d §8(current: §f%d§8)\n" +
            "§eSession Time:   §f%.0fs\n" +
            "§eLifetime Damage:§f%.0f♥\n" +
            "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━",
            dummyName,
            sessionDamage, getSessionDps(),
            getDps(),
            peakSingleHit,
            hitCount,
            maxCombo, comboCount,
            getSessionSeconds(),
            totalDamage
        );
    }

    /** Format a compact one-liner for the action bar. */
    public String formatActionBar() {
        String comboStr = comboCount >= 3 ? " §6COMBO×" + comboCount : "";
        return String.format("§f%.1f♥ §7sess | §bDPS: %.1f♥/s §7| Peak: §c%.1f♥§7 | Hits: §f%d%s",
            sessionDamage, getDps(), peakSingleHit, hitCount, comboStr);
    }
}
