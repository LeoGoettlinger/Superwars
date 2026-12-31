package net.samplecraft.superwars.quest;

import java.time.LocalDate;

/** Dependency-free checks for daily quest streak transitions. */
public final class QuestStreakProgressSelfTest {
    private QuestStreakProgressSelfTest() {}

    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2026, 12, 5);
        check(QuestStreakProgress.advance(0, null, today), 1, true,
            "First daily completion must start a streak");
        check(QuestStreakProgress.advance(4, today.minusDays(1), today), 5, true,
            "Completing on the following day must continue a streak");
        check(QuestStreakProgress.advance(4, today, today), 4, false,
            "Repeated completion on the same date must not increase the streak twice");
        check(QuestStreakProgress.advance(4, today.minusDays(2), today), 1, true,
            "A missed calendar day must restart the streak");
        check(QuestStreakProgress.advance(4, today.plusDays(1), today), 1, true,
            "A future saved completion date must not freeze streak progress");
        check(QuestStreakProgress.advance(-3, today.minusDays(1), today), 1, true,
            "Malformed negative streak state must recover safely");
        check(QuestStreakProgress.advance(Integer.MAX_VALUE, today.minusDays(1), today),
            Integer.MAX_VALUE, true, "Streak increments must not overflow");

        System.out.println("PASS: daily streaks advance once per day, reset after gaps, and recover from malformed state");
    }

    private static void check(QuestStreakProgress.Advance result, int expectedStreak,
                              boolean expectedAdvanced, String message) {
        if (result.streak() != expectedStreak || result.advanced() != expectedAdvanced) {
            throw new AssertionError(message + ": expected streak=" + expectedStreak
                + ", advanced=" + expectedAdvanced + "; got " + result);
        }
    }
}
