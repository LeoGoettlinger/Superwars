package net.samplecraft.superwars.database;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Small no-framework lifecycle test, run by the Gradle check task. */
public final class RestartableExecutorSelfTest {
    public static void main(String[] args) throws Exception {
        RestartableExecutor restartable = new RestartableExecutor("SuperwarsDB-LifecycleTest");
        var first = restartable.get();
        AtomicReference<String> firstThread = new AtomicReference<>();
        first.submit(() -> firstThread.set(Thread.currentThread().getName()))
            .get(5, TimeUnit.SECONDS);
        if (!"SuperwarsDB-LifecycleTest".equals(firstThread.get())) {
            throw new AssertionError("Executor did not run on its named daemon worker");
        }

        restartable.shutdownAndAwait();
        if (!first.isShutdown()) throw new AssertionError("Executor did not stop at world shutdown");

        var second = restartable.get();
        AtomicReference<String> secondThread = new AtomicReference<>();
        second.submit(() -> secondThread.set(Thread.currentThread().getName()))
            .get(5, TimeUnit.SECONDS);
        if (second == first || !"SuperwarsDB-LifecycleTest".equals(secondThread.get())) {
            throw new AssertionError("Executor did not restart for the next integrated world");
        }
        restartable.shutdownAndAwait();
        System.out.println("PASS: database executor shuts down and restarts for a new integrated world");
    }
}
