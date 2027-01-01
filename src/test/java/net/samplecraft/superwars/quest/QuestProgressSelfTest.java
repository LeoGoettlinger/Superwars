package net.samplecraft.superwars.quest;

/** Dependency-free regression tests for quest progress invariants. */
public final class QuestProgressSelfTest {
    private QuestProgressSelfTest() {}

    public static void main(String[] args) {
        Quest quest = newQuest(10, 5);
        require(!quest.addProgress(-4), "Negative progress must not complete a quest");
        require(quest.getProgress() == 0, "Negative progress must not lower the quest counter");

        require(!quest.addProgress(4), "Partial progress must not complete a quest");
        require(quest.getProgress() == 4, "Positive progress must accumulate");
        require(quest.addProgress(Integer.MAX_VALUE), "Large increments must safely complete a quest");
        require(quest.getProgress() == 10 && quest.isComplete(),
            "Progress must saturate at the target instead of overflowing");
        require(!quest.addProgress(1), "A completed quest must not complete and reward again");

        Quest maxTarget = newQuest(Integer.MAX_VALUE, Integer.MAX_VALUE);
        maxTarget.setProgress(Integer.MAX_VALUE - 2);
        require(!maxTarget.addProgress(1) && maxTarget.getProgress() == Integer.MAX_VALUE - 1
                && !maxTarget.isComplete(),
            "Progress near an Integer.MAX_VALUE goal must advance without premature overflow");
        require(maxTarget.addProgress(10) && maxTarget.getProgress() == Integer.MAX_VALUE
                && maxTarget.isComplete() && maxTarget.getProgressPercent() == 1f,
            "A maximum-sized goal must clamp and complete exactly at its target");
        maxTarget.setComplete(false);
        require(maxTarget.isComplete() && maxTarget.getProgress() == Integer.MAX_VALUE,
            "A completed maximum-sized quest must not be reopened by restored false state");

        Quest invalidTarget = newQuest(0, -20);
        require(invalidTarget.getTarget() > 0, "Non-positive targets must be normalized to a usable goal");
        require(invalidTarget.getRewardMp() >= 0, "Negative rewards must be normalized to zero");
        require(!invalidTarget.addProgress(0) && invalidTarget.getProgress() == 0,
            "Zero progress must not complete a quest");
        require(invalidTarget.addProgress(Integer.MAX_VALUE) && invalidTarget.isComplete(),
            "A valid positive increment should complete a normalized quest exactly once");

        Quest restored = newQuest(5, 1);
        restored.setProgress(Integer.MAX_VALUE);
        require(restored.getProgress() == 5 && restored.isComplete(),
            "Restored progress above the target must be clamped and made consistently complete");
        Quest restoredNegative = newQuest(5, 1);
        restoredNegative.setProgress(-1);
        require(restoredNegative.getProgress() == 0,
            "Restored negative progress must be clamped to zero");

        Quest inconsistentComplete = newQuest(5, 1);
        inconsistentComplete.setComplete(true);
        require(inconsistentComplete.getProgress() == 5,
            "Restoring a completed quest must also restore its target progress");

        System.out.println("PASS: quest progress rejects negatives, avoids overflow, and preserves restored invariants");
    }

    private static Quest newQuest(int target, int reward) {
        return new Quest("self_test", "Quest", "Test quest", Quest.Type.TRAVEL_BLOCKS,
            Quest.Category.EXPLORATION, target, reward, false);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
