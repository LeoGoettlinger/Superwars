package net.samplecraft.superwars.database;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Small no-framework lifecycle test, run by the Gradle check task. */
public final class RestartableExecutorSelfTest {
    private static final String THREAD_NAME = "SuperwarsDB-LifecycleTest";
    private static final int LIFECYCLE_CYCLES = 12;

    public static void main(String[] args) throws Exception {
        RestartableExecutor restartable = new RestartableExecutor(THREAD_NAME);
        ScheduledExecutorService previous = null;

        for (int session = 0; session < LIFECYCLE_CYCLES; session++) {
            var executor = restartable.get();
            if (executor != restartable.get()) {
                throw new AssertionError("get() replaced a live executor during session " + session);
            }
            if (executor == previous) {
                throw new AssertionError("Executor instance was reused after shutdown at session " + session);
            }

            AtomicReference<Thread> worker = new AtomicReference<>();
            executor.submit(() -> worker.set(Thread.currentThread()))
                .get(5, TimeUnit.SECONDS);
            Thread thread = worker.get();
            if (thread == null || !THREAD_NAME.equals(thread.getName()) || !thread.isDaemon()) {
                throw new AssertionError("Executor must run tasks on a named daemon worker");
            }

            CountDownLatch scheduledTaskRan = new CountDownLatch(1);
            executor.schedule(scheduledTaskRan::countDown, 1, TimeUnit.MILLISECONDS);
            if (!scheduledTaskRan.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Scheduled task did not run during session " + session);
            }

            restartable.shutdownAndAwait();
            restartable.shutdownAndAwait(); // closing an already-closed world is harmless
            if (!executor.isTerminated()) {
                throw new AssertionError("Executor worker did not terminate at session " + session);
            }
            previous = executor;
        }

        // A call after the final shutdown still gets a fresh usable worker.
        var restarted = restartable.get();
        if (restarted == previous) throw new AssertionError("Executor did not restart after final shutdown");
        restarted.submit(() -> {}).get(5, TimeUnit.SECONDS);
        restartable.shutdownAndAwait();
        if (!restarted.isTerminated()) throw new AssertionError("Final executor worker did not terminate");

        System.out.println("PASS: scheduled DB executor completed " + LIFECYCLE_CYCLES
            + " clean stop/restart cycles with daemon workers");
    }
}
