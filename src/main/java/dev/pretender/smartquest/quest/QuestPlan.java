package dev.pretender.smartquest.quest;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class QuestPlan {
    private final int questId;
    private final String title;
    private final List<QuestStep> steps;
    private final boolean safe;
    private final String skipReason;

    public QuestPlan(int questId, String title, List<QuestStep> steps, boolean safe, String skipReason) {
        this.questId = questId;
        this.title = title;
        this.steps = steps == null ? Collections.emptyList() : Collections.unmodifiableList(steps);
        this.safe = safe;
        this.skipReason = skipReason;
    }

    public int getQuestId() {
        return questId;
    }

    public String getTitle() {
        return title;
    }

    public List<QuestStep> getSteps() {
        return steps;
    }

    public boolean isSafe() {
        return safe;
    }

    public String getSkipReason() {
        return skipReason;
    }

    public Optional<QuestStep> getCurrentStep() {
        if (!safe) {
            return Optional.empty();
        }
        return steps.stream()
                .filter(QuestStep::isSafeAndActionable)
                .findFirst();
    }

    public boolean hasActionableStep() {
        return getCurrentStep().isPresent();
    }
}
