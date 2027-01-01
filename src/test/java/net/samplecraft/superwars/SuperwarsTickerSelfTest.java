package net.samplecraft.superwars;

import java.util.UUID;
import net.samplecraft.superwars.util.GlobalCooldown;

/** Dependency-free check that server-wide tick state advances once per invocation. */
public final class SuperwarsTickerSelfTest {
    private SuperwarsTickerSelfTest() {}

    public static void main(String[] args) {
        UUID player = UUID.randomUUID();
        try {
            GlobalCooldown.trigger(player);
            SuperwarsTicker.tickServerState();
            require(GlobalCooldown.getRemaining(player) == GlobalCooldown.GCD_TICKS - 1,
                "A server tick must decrement a global cooldown exactly once");

            SuperwarsTicker.tickServerState();
            require(GlobalCooldown.getRemaining(player) == GlobalCooldown.GCD_TICKS - 2,
                "Each subsequent server tick must decrement the cooldown exactly once");
        } finally {
            GlobalCooldown.clear(player);
        }
        System.out.println("PASS: global state advances once per server tick invocation");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
