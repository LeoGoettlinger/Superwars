package net.samplecraft.superwars.admin;

import java.util.List;
import java.util.Random;
import java.util.Set;

/** Regression checks for random assignment when the ban list excludes every Quirk. */
public final class QuirkBanPolicySelfTest {
    private QuirkBanPolicySelfTest() {}

    public static void main(String[] args) {
        require("alpha".equals(QuirkBanPolicy.selectUnbanned(
                List.of("alpha", "beta"), Set.of("beta"), new Random(0))),
            "Random selection must stay within the unbanned pool");
        require(QuirkBanPolicy.selectUnbanned(
                List.of("alpha", "beta"), Set.of("alpha", "beta"), new Random(0)) == null,
            "An exhausted unbanned pool must not silently select a banned Quirk");
        require(QuirkBanPolicy.selectUnbanned(
                List.of("alpha", "beta"), Set.of(), new Random(0)) != null,
            "An empty ban list must keep random assignment available");
        System.out.println("PASS: random Quirk selection never falls back to a banned Quirk");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
