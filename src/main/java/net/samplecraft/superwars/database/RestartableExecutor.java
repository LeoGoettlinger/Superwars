package net.samplecraft.superwars.database;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** A daemon scheduler that can be stopped and recreated across integrated-world sessions. */
final class RestartableExecutor {
    private final String threadName;
    private ScheduledExecutorService executor;

    RestartableExecutor(String threadName) {
        this.threadName = threadName;
    }

    synchronized ScheduledExecutorService get() {
        if (executor == null || executor.isShutdown() || executor.isTerminated()) {
            executor = Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, threadName);
                thread.setDaemon(true);
                return thread;
            });
        }
        return executor;
    }

    void shutdownAndAwait() {
        ScheduledExecutorService stopping;
        synchronized (this) {
            stopping = executor;
            executor = null;
            if (stopping != null) stopping.shutdown();
        }
        if (stopping == null) return;
        try {
            if (!stopping.awaitTermination(5, TimeUnit.SECONDS)) stopping.shutdownNow();
        } catch (InterruptedException e) {
            stopping.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
