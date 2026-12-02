package dev.pretender.smartquest;

import dev.pretender.smartquest.config.OrchestratorConfig;
import dev.pretender.smartquest.orchestrator.PriorityPlanner;
import dev.pretender.smartquest.quest.QuestPlan;
import dev.pretender.smartquest.quest.QuestTreeParser;
import eu.darkbot.api.PluginAPI;
import eu.darkbot.api.config.ConfigSetting;
import eu.darkbot.api.extensions.Behavior;
import eu.darkbot.api.extensions.Configurable;
import eu.darkbot.api.extensions.Feature;
import eu.darkbot.api.extensions.InstructionProvider;
import eu.darkbot.api.game.other.EntityInfo;
import eu.darkbot.api.game.other.GameMap;
import eu.darkbot.api.managers.AttackAPI;
import eu.darkbot.api.managers.ConfigAPI;
import eu.darkbot.api.managers.HeroAPI;
import eu.darkbot.api.managers.QuestAPI;

import java.time.LocalDateTime;

@Feature(
        name = "Smart Event & Farm Orchestrator",
        description = "Автоматически переключает профили (Пучина, Mimesis, Квесты, DSE, Астрал, BL/Палладий) по максимальной выгоде"
)
public class SmartOrchestratorTask implements Behavior, Configurable<OrchestratorConfig>, InstructionProvider {

    private final HeroAPI hero;
    private final AttackAPI attack;
    private final ConfigAPI configApi;
    private final QuestAPI questApi;

    private final QuestTreeParser questParser = new QuestTreeParser();
    private final PriorityPlanner planner = new PriorityPlanner();
    private OrchestratorConfig config = new OrchestratorConfig();

    private long nextCheckAt = 0L;

    public SmartOrchestratorTask(PluginAPI api) {
        this.hero = api.requireAPI(HeroAPI.class);
        this.attack = api.requireAPI(AttackAPI.class);
        this.configApi = api.requireAPI(ConfigAPI.class);
        this.questApi = api.requireAPI(QuestAPI.class);
    }

    @Override
    public void setConfig(ConfigSetting<OrchestratorConfig> setting) {
        this.config = setting.getValue();
    }

    @Override
    public String instructions() {
        return "Единый диспетчер приоритетов:\n"
                + "1. Срочные окна ивентов (Пучина жадности / Mimesis Mutiny)\n"
                + "2. Активные безопасные PvE-квесты (профиль quests)\n"
                + "3. Постоянные ивенты (DSE / Астрал, если включены)\n"
                + "4. Базовый фарм (BL или Палладий).\n"
                + "Никогда не прерывает галактические врата (GG) и активный бой.";
    }

    @Override
    public void onTickBehavior() {
        if (config == null || !config.enabled) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        if (nowMs < nextCheckAt) {
            return;
        }
        nextCheckAt = nowMs + Math.max(10, config.checkIntervalSeconds) * 1000L;

        // Защита: не прерывать прохождение галактических врат и активный бой
        GameMap currentMap = hero.getMap();
        if (currentMap != null && currentMap.isGG()) {
            return;
        }
        if (attack.hasTarget() || hero.isAttacking()) {
            return;
        }

        boolean hasQuest = hasSafeActionableQuest();
        PriorityPlanner.Decision decision = planner.decide(config, LocalDateTime.now(), hasQuest);
        String target = decision.targetProfile;

        if (target == null || target.isEmpty()) {
            return;
        }
        if (target.equals(configApi.getCurrentProfile())) {
            return;
        }
        if (configApi.getConfigProfiles().contains(target)) {
            configApi.setConfigProfile(target);
        }
    }

    private boolean hasSafeActionableQuest() {
        QuestAPI.Quest quest = questApi.getDisplayedQuest();
        if (quest == null || quest.isCompleted()) {
            quest = questApi.getSelectedQuest();
        }
        if (quest == null || quest.isCompleted()) {
            return false;
        }
        EntityInfo.Faction faction = hero.getEntityInfo() != null
                ? hero.getEntityInfo().getFaction()
                : EntityInfo.Faction.MMO;
        QuestPlan plan = questParser.parse(
                quest,
                faction,
                config.safePveOnly,
                config.allowPirateMaps,
                config.allowBlMaps,
                config.skipRaidBosses
        );
        return plan.hasActionableStep();
    }
}
