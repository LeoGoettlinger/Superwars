package net.samplecraft.superwars.quest;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Boundary checks for daily and weekly quest refreshes under delayed tick polling. */
public final class QuestRefreshPolicySelfTest {
    private QuestRefreshPolicySelfTest() {}

    public static void main(String[] args) {
        LocalTime resetTime = LocalTime.of(6, 0);
        LocalDate monday = LocalDate.of(2026, 6, 1);
        LocalDateTime lastDaily = QuestRefreshPolicy.dailyResetAt(monday, resetTime);
        LocalDateTime tuesdayReset = QuestRefreshPolicy.dailyResetAt(monday.plusDays(1), resetTime);
        require(QuestRefreshPolicy.isDue(tuesdayReset.plusMinutes(1), lastDaily, tuesdayReset),
            "A delayed periodic check must still run a daily reset after the scheduled minute");
        require(!QuestRefreshPolicy.isDue(tuesdayReset.minusMinutes(1), lastDaily, tuesdayReset),
            "A daily reset must not run before its configured time");
        require(!QuestRefreshPolicy.isDue(tuesdayReset.plusMinutes(1), tuesdayReset, tuesdayReset),
            "A daily reset must run only once per scheduled boundary");

        LocalDateTime lastWeekly = QuestRefreshPolicy.latestWeeklyResetAt(
            monday.minusWeeks(1), DayOfWeek.MONDAY, resetTime);
        LocalDateTime weeklyDue = QuestRefreshPolicy.latestWeeklyResetAt(
            monday.plusDays(1), DayOfWeek.MONDAY, resetTime);
        require(weeklyDue.equals(QuestRefreshPolicy.dailyResetAt(monday, resetTime))
                && QuestRefreshPolicy.isDue(weeklyDue.plusHours(2), lastWeekly, weeklyDue),
            "Weekly refreshes must use the most recent scheduled weekday even after a delayed check");
        System.out.println("PASS: daily and weekly quest refreshes survive delayed tick checks");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
