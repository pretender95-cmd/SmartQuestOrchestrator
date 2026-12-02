package dev.pretender.smartquest;

import dev.pretender.smartquest.config.OrchestratorConfig;
import dev.pretender.smartquest.orchestrator.PriorityPlanner;
import dev.pretender.smartquest.quest.QuestActionType;
import dev.pretender.smartquest.quest.QuestPlan;
import dev.pretender.smartquest.quest.QuestStep;
import dev.pretender.smartquest.quest.QuestTreeParser;
import eu.darkbot.api.game.other.EntityInfo;
import eu.darkbot.api.managers.QuestAPI;

import java.time.LocalDateTime;
import java.util.List;

public class SmartQuestTests {

    private static int passed = 0;

    public static void main(String[] args) {
        QuestTreeParser parser = new QuestTreeParser();

        // Тест 1: Последовательный порядок шагов (completed -> enabled -> disabled)
        FakeReq step1Done = new FakeReq("VISIT_MAP", "Посети карту 1-6", 1, 1, true, true, List.of());
        FakeReq step2Active = new FakeReq("KILL_NPC", "Уничтожь 15 Kristallin на карте 1-6", 4, 15, false, true, List.of());
        FakeReq step3Locked = new FakeReq("KILL_NPC", "Уничтожь 5 Kristallon", 0, 5, false, false, List.of());
        FakeQuest q1 = new FakeQuest(101, "Охота на кристаллы", "", List.of(step1Done, step2Active, step3Locked));

        QuestPlan p1 = parser.parse(q1, EntityInfo.Faction.MMO, true, true, true, true);
        assertTrue(p1.isSafe(), "T1: plan should be safe");
        assertEq(1, p1.getSteps().size(), "T1: only enabled uncompleted step");
        QuestStep s1 = p1.getCurrentStep().orElseThrow();
        assertEq(QuestActionType.KILL_NPC, s1.getActionType(), "T1: action KILL_NPC");
        assertEq("-=[ Kristallin ]=-", s1.getTargetName(), "T1: target Kristallin");
        assertEq("1-6", s1.getMapShortName(), "T1: map 1-6");

        // Тест 2: Наследование карты и AVOID_DEATH в дереве требований (BL-дейлик)
        FakeReq childImpulse = new FakeReq("KILL_NPC", "Уничтожь 20 Impulse II", 3, 20, false, true, List.of());
        FakeReq parentMap = new FakeReq("MAP", "На карте 1-BL", 0, 1, false, true, List.of(childImpulse));
        FakeReq avoidDeath = new FakeReq("AVOID_DEATH", "Не погибай", 0, 1, false, true, List.of());
        FakeQuest q2 = new FakeQuest(102, "Ежедневный Black Light", "", List.of(avoidDeath, parentMap));

        QuestPlan p2 = parser.parse(q2, EntityInfo.Faction.MMO, true, true, true, true);
        assertTrue(p2.isSafe(), "T2: BL quest safe for MMO");
        QuestStep s2 = p2.getCurrentStep().orElseThrow();
        assertEq("\\\\ Impulse II //", s2.getTargetName(), "T2: Impulse II name");
        assertEq("1BL", s2.getMapShortName(), "T2: normalized 1BL");
        assertTrue(s2.isAvoidDeath(), "T2: inherited avoidDeath");

        // Тест 3: Русский квест на сбор Палладия и бонусных коробок
        FakeReq collectPala = new FakeReq("COLLECT", "Собери 50 Палладия", 10, 50, false, true, List.of());
        QuestPlan p3 = parser.parse(new FakeQuest(103, "Сбор Палладия", "", List.of(collectPala)),
                EntityInfo.Faction.MMO, true, true, true, true);
        assertTrue(p3.isSafe(), "T3: Palladium collect safe");
        assertEq("ore_8", p3.getCurrentStep().orElseThrow().getTargetName(), "T3: ore_8");
        assertEq("5-3", p3.getCurrentStep().orElseThrow().getMapShortName(), "T3: 5-3");

        FakeReq collectBonus = new FakeReq("COLLECT_BONUS_BOX_TYPE", "Собери 25 бонусных коробок", 0, 25, false, true, List.of());
        QuestPlan p3b = parser.parse(new FakeQuest(104, "Бонуски", "", List.of(collectBonus)),
                EntityInfo.Faction.EIC, true, true, true, true);
        assertEq("BONUS_BOX", p3b.getCurrentStep().orElseThrow().getTargetName(), "T3b: BONUS_BOX");
        assertEq("2-2", p3b.getCurrentStep().orElseThrow().getMapShortName(), "T3b: EIC map 2-2");

        // Тест 4: Пропуск PvP-квеста в безопасном режиме
        FakeReq pvpReq = new FakeReq("KILL_PLAYERS", "Уничтожь 5 вражеских кораблей", 0, 5, false, true, List.of());
        QuestPlan p4 = parser.parse(new FakeQuest(105, "Охота на пилотов", "", List.of(pvpReq)),
                EntityInfo.Faction.MMO, true, true, true, true);
        assertTrue(!p4.isSafe(), "T4: PvP quest must be skipped in safe mode");

        // Тест 5: Пропуск вражеской карты для MMO (карта EIC 2-6)
        FakeReq enemyMapReq = new FakeReq("KILL_NPC", "Уничтожь 10 Kristallin на карте 2-6", 0, 10, false, true, List.of());
        QuestPlan p5Safe = parser.parse(new FakeQuest(106, "Вторжение", "", List.of(enemyMapReq)),
                EntityInfo.Faction.MMO, true, true, true, true);
        assertTrue(!p5Safe.isSafe(), "T5: enemy map 2-6 skipped in safePveOnly");
        QuestPlan p5Unsafe = parser.parse(new FakeQuest(106, "Вторжение", "", List.of(enemyMapReq)),
                EntityInfo.Faction.MMO, false, true, true, true);
        assertTrue(p5Unsafe.isSafe(), "T5b: enemy map allowed when safePveOnly=false");

        // Тест 6: Пропуск рейдового босса Mindfire Behemoth
        FakeReq bossReq = new FakeReq("KILL_NPC", "Уничтожь 1 Mindfire Behemoth", 0, 1, false, true, List.of());
        QuestPlan p6 = parser.parse(new FakeQuest(107, "Бегемот", "", List.of(bossReq)),
                EntityInfo.Faction.MMO, true, true, true, true);
        assertTrue(!p6.isSafe(), "T6: Mindfire Behemoth skipped when skipRaidBosses=true");

        // Тест 7: Координаты
        FakeReq coordsReq = new FakeReq("COORDINATES", "Долети до координат X: 120, Y: 80 на карте 1-4", 0, 1, false, true, List.of());
        QuestPlan p7 = parser.parse(new FakeQuest(108, "Разведка", "", List.of(coordsReq)),
                EntityInfo.Faction.MMO, true, true, true, true);
        assertTrue(p7.isSafe(), "T7: coordinates quest safe");
        QuestStep s7 = p7.getCurrentStep().orElseThrow();
        assertEq(QuestActionType.MOVE_COORDINATES, s7.getActionType(), "T7: MOVE_COORDINATES");
        assertEq(12000.0, s7.getTargetX(), "T7: X=12000");
        assertEq(8000.0, s7.getTargetY(), "T7: Y=8000");
        assertEq("1-4", s7.getMapShortName(), "T7: map 1-4");

        // Тест 8: Оркестратор приоритетов
        PriorityPlanner planner = new PriorityPlanner();
        OrchestratorConfig oc = new OrchestratorConfig();
        oc.enabled = true;
        oc.greedEventEnabled = true;
        oc.mimesisEventEnabled = true;
        oc.prioritizeQuests = true;
        oc.baseFarmProfile = "bl";

        assertEq("greed", planner.decide(oc, LocalDateTime.of(2026, 12, 2, 19, 5), true).targetProfile, "T8a: Greed wins at 19:05");
        assertEq("mimesis", planner.decide(oc, LocalDateTime.of(2026, 12, 2, 14, 2), true).targetProfile, "T8b: Mimesis wins at 14:02");
        assertEq("quests", planner.decide(oc, LocalDateTime.of(2026, 12, 2, 14, 20), true).targetProfile, "T8c: Quests win at 14:20");
        assertEq("bl", planner.decide(oc, LocalDateTime.of(2026, 12, 2, 14, 20), false).targetProfile, "T8d: Base farm BL when no quests");

        System.out.println("ALL TESTS PASSED (" + passed + " assertions verified)!");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        passed++;
    }

    private static void assertEq(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FAILED: " + msg + " | expected=" + expected + ", actual=" + actual);
        }
        passed++;
    }

    private static final class FakeQuest implements QuestAPI.Quest {
        private final int id;
        private final String title;
        private final String desc;
        private final List<FakeReq> reqs;

        FakeQuest(int id, String title, String desc, List<FakeReq> reqs) {
            this.id = id;
            this.title = title;
            this.desc = desc;
            this.reqs = reqs;
        }

        @Override public int getId() { return id; }
        @Override public boolean isActive() { return true; }
        @Override public String getTitle() { return title; }
        @Override public String getDescription() { return desc; }
        @Override public boolean isCompleted() { return false; }
        @Override public List<? extends QuestAPI.Requirement> getRequirements() { return reqs; }
        @Override public List<? extends QuestAPI.Reward> getRewards() { return List.of(); }
    }

    private static final class FakeReq implements QuestAPI.Requirement {
        private final String type;
        private final String desc;
        private final double progress;
        private final double goal;
        private final boolean completed;
        private final boolean enabled;
        private final List<FakeReq> children;

        FakeReq(String type, String desc, double progress, double goal, boolean completed, boolean enabled, List<FakeReq> children) {
            this.type = type;
            this.desc = desc;
            this.progress = progress;
            this.goal = goal;
            this.completed = completed;
            this.enabled = enabled;
            this.children = children;
        }

        @Override public String getDescription() { return desc; }
        @Override public double getProgress() { return progress; }
        @Override public double getGoal() { return goal; }
        @Override public boolean isCompleted() { return completed; }
        @Override public String getType() { return type; }
        @Override public List<? extends QuestAPI.Requirement> getRequirements() { return children; }
        @Override public boolean isEnabled() { return enabled; }
    }
}
