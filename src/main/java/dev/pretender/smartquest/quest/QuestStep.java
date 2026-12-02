package dev.pretender.smartquest.quest;

public class QuestStep {
    private final int orderIndex;
    private final QuestActionType actionType;
    private final String targetName;
    private final String mapShortName;
    private final double targetX;
    private final double targetY;
    private final double progress;
    private final double goal;
    private final boolean avoidDeath;
    private final String rawDescription;
    private final String unsafeReason;

    public QuestStep(
            int orderIndex,
            QuestActionType actionType,
            String targetName,
            String mapShortName,
            double targetX,
            double targetY,
            double progress,
            double goal,
            boolean avoidDeath,
            String rawDescription,
            String unsafeReason
    ) {
        this.orderIndex = orderIndex;
        this.actionType = actionType;
        this.targetName = targetName;
        this.mapShortName = mapShortName;
        this.targetX = targetX;
        this.targetY = targetY;
        this.progress = progress;
        this.goal = goal;
        this.avoidDeath = avoidDeath;
        this.rawDescription = rawDescription;
        this.unsafeReason = unsafeReason;
    }

    public int getOrderIndex() {
        return orderIndex;
    }

    public QuestActionType getActionType() {
        return actionType;
    }

    public String getTargetName() {
        return targetName;
    }

    public String getMapShortName() {
        return mapShortName;
    }

    public double getTargetX() {
        return targetX;
    }

    public double getTargetY() {
        return targetY;
    }

    public double getProgress() {
        return progress;
    }

    public double getGoal() {
        return goal;
    }

    public boolean isAvoidDeath() {
        return avoidDeath;
    }

    public String getRawDescription() {
        return rawDescription;
    }

    public String getUnsafeReason() {
        return unsafeReason;
    }

    public boolean isSafeAndActionable() {
        return actionType != QuestActionType.UNSUPPORTED_OR_UNSAFE && unsafeReason == null;
    }

    public String toStatusString() {
        String progressStr = goal > 0
                ? String.format(" (%.0f/%.0f)", progress, goal)
                : "";
        String mapStr = mapShortName != null && !mapShortName.isEmpty()
                ? " [" + mapShortName + "]"
                : "";
        return switch (actionType) {
            case KILL_NPC -> "Убить " + safeTarget() + progressStr + mapStr;
            case DAMAGE_NPC -> "Урон по " + safeTarget() + progressStr + mapStr;
            case COLLECT_BOX -> "Собрать " + safeTarget() + progressStr + mapStr;
            case VISIT_MAP -> "Перелёт на " + (mapShortName != null ? mapShortName : "карту");
            case MOVE_COORDINATES -> String.format("Лететь к (%.0f, %.0f)%s", targetX, targetY, mapStr);
            case TRAVEL_DISTANCE -> "Патруль дистанции" + progressStr + mapStr;
            case JUMP_PORTAL -> "Прыжок в портал" + progressStr + mapStr;
            case WAIT_TIMER -> "Ожидание таймера" + progressStr + mapStr;
            case UNSUPPORTED_OR_UNSAFE -> "Пропуск: " + (unsafeReason != null ? unsafeReason : rawDescription);
        };
    }

    private String safeTarget() {
        return targetName != null && !targetName.isEmpty() ? targetName : "цель";
    }
}
