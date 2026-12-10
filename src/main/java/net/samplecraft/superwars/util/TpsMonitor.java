package net.samplecraft.superwars.util;

import net.minecraft.server.MinecraftServer;
import net.samplecraft.superwars.config.SuperwarsConfig;

/**
 * Lightweight TPS (Ticks Per Second) monitor.
 * Used to automatically scale particle effects when the server is under load.
 *
 * Minecraft reports MSPT (milliseconds per tick) via server.getTickTime().
 * TPS = min(20, 1000 / MSPT).
 */
public class TpsMonitor {

    private static double currentTps = 20.0;
    private static float particleScale = 1.0f;

    /** Called every server tick from SuperwarsTicker. */
    public static void update(MinecraftServer server) {
        double avgMspt;
        try {
            // MC 26.1: use getAverageTickTimeNanos() / 1_000_000 for ms
            long nanos = server.getAverageTickTimeNanos();
            avgMspt = nanos / 1_000_000.0;
        } catch (Exception e) {
            avgMspt = 50.0; // default to 20 TPS
        }
        currentTps = avgMspt > 0 ? Math.min(20.0, 1000.0 / avgMspt) : 20.0;

        // Auto-scale particles
        double threshold = SuperwarsConfig.get().reduceParticlesOnTpsBelow;
        if (currentTps < threshold) {
            particleScale = SuperwarsConfig.get().particleReductionFactor;
        } else {
            particleScale = 1.0f;
        }
    }

    public static void clearAllState() {
        currentTps = 20.0;
        particleScale = 1.0f;
    }

    public static double getTps() { return currentTps; }

    /**
     * Returns the effective particle count after TPS scaling.
     * ParticleUtil uses this to cap particle spawning dynamically.
     */
    public static int scaleParticleCount(int requested) {
        int max = (int)(SuperwarsConfig.get().maxParticlesPerEffect * particleScale);
        return Math.min(requested, max);
    }

    public static boolean isUnderLoad() { return currentTps < 15.0; }
}
