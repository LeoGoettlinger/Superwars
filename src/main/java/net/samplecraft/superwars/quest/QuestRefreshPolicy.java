package net.samplecraft.superwars.quest;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

/** Date-boundary calculations for refreshes checked by an interval-based server tick. */
final class QuestRefreshPolicy {
    private QuestRefreshPolicy() {}

    static LocalDateTime dailyResetAt(LocalDate date, LocalTime resetTime) {
        return LocalDateTime.of(date, resetTime);
    }

    static LocalDateTime latestWeeklyResetAt(LocalDate date, DayOfWeek resetDay,
                                              LocalTime resetTime) {
        LocalDate resetDate = date.with(TemporalAdjusters.previousOrSame(resetDay));
        return LocalDateTime.of(resetDate, resetTime);
    }

    static boolean isDue(LocalDateTime now, LocalDateTime lastReset,
                         LocalDateTime scheduledReset) {
        return now != null && lastReset != null && scheduledReset != null
            && !now.isBefore(scheduledReset) && lastReset.isBefore(scheduledReset);
    }
}
