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
        check(QuestStreakProgress.advance(4, LocalDate.of(2024, 2, 29), LocalDate.of(2024, 3, 1)), 5, true,
            "Leap-day completion must continue on the next calendar day");
        check(QuestStreakProgress.advance(7, null, LocalDate.MIN), 1, true,
            "The earliest representable date must safely start a streak");
        check(QuestStreakProgress.advance(7, LocalDate.MIN, LocalDate.MIN), 7, false,
            "Same-day completion at the earliest representable date must remain idempotent");
        check(QuestStreakProgress.advance(7, LocalDate.MAX.minusDays(1), LocalDate.MAX), 8, true,
            "The latest representable date must safely continue from the prior day");
        check(QuestStreakProgress.advance(-3, today.minusDays(1), today), 1, true,
            "Malformed negative streak state must recover safely");
        check(QuestStreakProgress.advance(Integer.MAX_VALUE, today.minusDays(1), today),
            Integer.MAX_VALUE, true, "Streak increments must not overflow");

        Quest dailyIncomplete = newQuest(false, false);
        Quest dailyComplete = newQuest(false, true);
        Quest weeklyIncomplete = newQuest(true, false);
        require(!QuestStreakProgress.allDailyQuestsComplete(java.util.List.of()),
            "An empty quest list must not count as completing all daily quests");
        require(!QuestStreakProgress.allDailyQuestsComplete(java.util.List.of(weeklyIncomplete)),
            "A weekly-only quest list must not award a daily streak");
        require(!QuestStreakProgress.allDailyQuestsComplete(java.util.List.of(dailyIncomplete)),
            "Every assigned daily quest must be completed for a streak day");
        require(QuestStreakProgress.allDailyQuestsComplete(java.util.List.of(dailyComplete, weeklyIncomplete)),
            "Completed daily quests should count regardless of incomplete weekly quests");

        System.out.println("PASS: streak transitions and daily-completion eligibility handle gaps, malformed state, and weekly-only lists");
    }

    private static Quest newQuest(boolean weekly, boolean complete) {
        Quest quest = new Quest("streak_test", "Quest", "Test quest", Quest.Type.TRAVEL_BLOCKS,
            Quest.Category.EXPLORATION, 1, 1, weekly);
        if (complete) {
            quest.addProgress(1);
        }
        return quest;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void check(QuestStreakProgress.Advance result, int expectedStreak,
                              boolean expectedAdvanced, String message) {
        if (result.streak() != expectedStreak || result.advanced() != expectedAdvanced) {
            throw new AssertionError(message + ": expected streak=" + expectedStreak
                + ", advanced=" + expectedAdvanced + "; got " + result);
        }
    }
}
