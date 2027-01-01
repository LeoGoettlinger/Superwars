package net.samplecraft.superwars.quest;

import java.time.LocalDate;
import java.util.Objects;

/** Pure date/streak transition logic used when a player completes all daily quests. */
final class QuestStreakProgress {
    private QuestStreakProgress() {}

    record Advance(int streak, boolean advanced) {}

    static Advance advance(int currentStreak, LocalDate lastCompletion, LocalDate today) {
        Objects.requireNonNull(today, "today");
        int safeStreak = Math.max(0, currentStreak);
        if (today.equals(lastCompletion)) return new Advance(safeStreak, false);

        boolean completedYesterday = today.isAfter(LocalDate.MIN)
            && today.minusDays(1).equals(lastCompletion);
        int nextStreak = completedYesterday
            ? (safeStreak == Integer.MAX_VALUE ? Integer.MAX_VALUE : safeStreak + 1)
            : 1;
        return new Advance(nextStreak, true);
    }

    static boolean allDailyQuestsComplete(Iterable<Quest> quests) {
        boolean foundDailyQuest = false;
        for (Quest quest : quests) {
            if (quest.isWeekly()) continue;
            foundDailyQuest = true;
            if (!quest.isComplete()) return false;
        }
        return foundDailyQuest;
    }
}
