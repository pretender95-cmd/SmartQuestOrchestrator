package dev.pretender.smartquest;

import dev.pretender.smartquest.config.SmartQuestConfig;
import dev.pretender.smartquest.quest.QuestActionType;
import dev.pretender.smartquest.quest.QuestPlan;
import dev.pretender.smartquest.quest.QuestStep;
import dev.pretender.smartquest.quest.QuestTreeParser;
import eu.darkbot.api.PluginAPI;
import eu.darkbot.api.config.ConfigSetting;
import eu.darkbot.api.config.types.BoxInfo;
import eu.darkbot.api.config.types.NpcInfo;
import eu.darkbot.api.extensions.Configurable;
import eu.darkbot.api.extensions.Feature;
import eu.darkbot.api.extensions.InstructionProvider;
import eu.darkbot.api.extensions.Module;
import eu.darkbot.api.game.entities.Portal;
import eu.darkbot.api.game.other.EntityInfo;
import eu.darkbot.api.game.other.GameMap;
import eu.darkbot.api.game.other.Location;
import eu.darkbot.api.managers.BotAPI;
import eu.darkbot.api.managers.ConfigAPI;
import eu.darkbot.api.managers.EntitiesAPI;
import eu.darkbot.api.managers.HeroAPI;
import eu.darkbot.api.managers.MovementAPI;
import eu.darkbot.api.managers.QuestAPI;
import eu.darkbot.api.managers.StarSystemAPI;
import eu.darkbot.shared.modules.CollectorModule;
import eu.darkbot.shared.modules.LootModule;
import eu.darkbot.shared.modules.MapModule;
import eu.darkbot.shared.utils.SafetyFinder;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Feature(
        name = "Smart Quest Runner",
        description = "Автоматически считывает дерево целей взятого квеста (QuestAPI), соблюдает порядок шагов и безопасно выполняет PvE-цели"
)
public class SmartQuestModule implements Module, Configurable<SmartQuestConfig>, InstructionProvider {

    private final PluginAPI api;
    private final BotAPI bot;
    private final HeroAPI hero;
    private final QuestAPI questApi;
    private final StarSystemAPI starSystem;
    private final ConfigAPI configApi;
    private final MovementAPI movement;
    private final EntitiesAPI entities;
    private final SafetyFinder safety;
    private final LootModule lootModule;
    private final CollectorModule collectorModule;
    private final ConfigSetting<Integer> workingMapSetting;

    private final QuestTreeParser parser = new QuestTreeParser();
    private SmartQuestConfig config = new SmartQuestConfig();

    // Резервные копии временно изменённых флагов, чтобы не портить конфиг пользователя
    private final Map<String, NpcBackup> modifiedNpcs = new HashMap<>();
    private final Map<String, BoxBackup> modifiedBoxes = new HashMap<>();
    private Integer savedWorkingMap = null;
    private String activeStepSignature = null;

    private long nextAnalyzeAt = 0L;
    private QuestPlan currentPlan = null;
    private String statusText = "Инициализация квестера...";

    public SmartQuestModule(PluginAPI api) {
        this.api = api;
        this.bot = api.requireAPI(BotAPI.class);
        this.hero = api.requireAPI(HeroAPI.class);
        this.questApi = api.requireAPI(QuestAPI.class);
        this.starSystem = api.requireAPI(StarSystemAPI.class);
        this.configApi = api.requireAPI(ConfigAPI.class);
        this.movement = api.requireAPI(MovementAPI.class);
        this.entities = api.requireAPI(EntitiesAPI.class);
        this.safety = api.requireInstance(SafetyFinder.class);
        this.lootModule = api.requireInstance(LootModule.class);
        this.collectorModule = api.requireInstance(CollectorModule.class);
        this.workingMapSetting = configApi.requireConfig("general.working_map");
    }

    @Override
    public void setConfig(ConfigSetting<SmartQuestConfig> setting) {
        this.config = setting.getValue();
    }

    @Override
    public String instructions() {
        return "Smart Quest Runner читает текущий отображаемый квест из трекера игры, "
                + "разбирает порядок шагов (isEnabled / !isCompleted), сам летит на нужную карту "
                + "и временно настраивает цели NPC/коробок, не портя основной конфиг.\n"
                + "После завершения квестов бот автоматически переключается на базовый профиль (bl / palladium).";
    }

    @Override
    public boolean canRefresh() {
        return lootModule.canRefresh() && collectorModule.isNotWaiting();
    }

    @Override
    public String getStatus() {
        return statusText;
    }

    @Override
    public void onTickStopped() {
        restoreTemporaryOverrides();
        statusText = "Остановлен (настройки восстановлены)";
    }

    @Override
    public void onTickModule() {
        long now = System.currentTimeMillis();
        if (currentPlan == null || now >= nextAnalyzeAt) {
            analyzeActiveQuest();
            long intervalMs = Math.max(2, config.recheckSeconds) * 1000L;
            nextAnalyzeAt = now + intervalMs;
        }

        if (currentPlan == null || !currentPlan.hasActionableStep()) {
            handleNoActionableQuest();
            return;
        }

        QuestStep step = currentPlan.getCurrentStep().orElseThrow();
        statusText = String.format("Квест «%s» | Шаг %d: %s",
                shortTitle(currentPlan.getTitle()), step.getOrderIndex(), step.toStatusString());

        // Если нужно перелететь на другую карту
        if (step.getMapShortName() != null && !step.getMapShortName().isEmpty()) {
            Optional<GameMap> targetMapOpt = starSystem.findMap(step.getMapShortName());
            if (targetMapOpt.isPresent()) {
                GameMap targetMap = targetMapOpt.get();
                if (hero.getMap() == null || hero.getMap().getId() != targetMap.getId()) {
                    setWorkingMapTemporarily(targetMap.getId());
                    statusText = "Перелёт на " + targetMap.getShortName() + " (" + step.toStatusString() + ")";
                    MapModule mapModule = api.requireInstance(MapModule.class);
                    mapModule.setTarget(targetMap);
                    bot.setModule(mapModule);
                    return;
                }
            }
        }

        // Выполняем активный шаг на целевой карте
        executeStep(step);
    }

    private void analyzeActiveQuest() {
        QuestAPI.Quest quest = questApi.getDisplayedQuest();
        if (quest == null || quest.isCompleted()) {
            quest = questApi.getSelectedQuest();
        }
        if (quest == null || quest.isCompleted()) {
            currentPlan = null;
            return;
        }
        EntityInfo.Faction faction = hero.getEntityInfo() != null
                ? hero.getEntityInfo().getFaction()
                : EntityInfo.Faction.MMO;
        currentPlan = parser.parse(
                quest,
                faction,
                config.safePveOnly,
                config.allowPirateMaps,
                config.allowBlMaps,
                config.skipRaidBosses
        );
    }

    private void executeStep(QuestStep step) {
        String sig = step.getActionType() + ":" + step.getTargetName() + ":" + step.getMapShortName();
        if (!sig.equals(activeStepSignature)) {
            restoreTemporaryOverrides();
            activeStepSignature = sig;
            applyOverridesForStep(step);
        }

        switch (step.getActionType()) {
            case KILL_NPC, DAMAGE_NPC -> {
                if (step.isAvoidDeath() && !safety.tick()) {
                    return;
                }
                lootModule.onTickModule();
            }
            case COLLECT_BOX -> {
                if (step.isAvoidDeath() && !safety.tick()) {
                    return;
                }
                collectorModule.onTickModule();
            }
            case VISIT_MAP -> {
                // Мы уже на нужной карте, ждём засчитывания под прикрытием safety
                if (safety.tick()) {
                    hero.setRoamMode();
                    if (!movement.isMoving()) {
                        movement.moveRandom();
                    }
                }
            }
            case MOVE_COORDINATES -> {
                if (!safety.tick()) {
                    return;
                }
                hero.setRoamMode();
                Location dest = Location.of(step.getTargetX(), step.getTargetY());
                double dist = hero.distanceTo(dest);
                if (dist > config.coordinateTolerance) {
                    if (!movement.isMoving() || movement.getDestination().distanceTo(dest) > 150) {
                        movement.moveTo(dest);
                    }
                }
            }
            case TRAVEL_DISTANCE, WAIT_TIMER -> {
                if (!safety.tick()) {
                    return;
                }
                hero.setRoamMode();
                if (!movement.isMoving()) {
                    movement.moveRandom();
                }
            }
            case JUMP_PORTAL -> {
                if (!safety.tick()) {
                    return;
                }
                Portal nearest = entities.getPortals().stream()
                        .min(Comparator.comparingDouble(hero::distanceTo))
                        .orElse(null);
                if (nearest != null) {
                    if (hero.distanceTo(nearest) > 200) {
                        movement.moveTo(nearest);
                    } else {
                        movement.jumpPortal(nearest);
                    }
                }
            }
            default -> handleNoActionableQuest();
        }
    }

    private void applyOverridesForStep(QuestStep step) {
        if (step.getMapShortName() != null) {
            starSystem.findMap(step.getMapShortName())
                    .ifPresent(m -> setWorkingMapTemporarily(m.getId()));
        }
        if ((step.getActionType() == QuestActionType.KILL_NPC
                || step.getActionType() == QuestActionType.DAMAGE_NPC)
                && step.getTargetName() != null) {
            NpcInfo info = configApi.getOrCreateNpcInfo(step.getTargetName());
            modifiedNpcs.putIfAbsent(step.getTargetName(), new NpcBackup(info));
            info.setShouldKill(true);
            info.setPriority(-50);
        } else if (step.getActionType() == QuestActionType.COLLECT_BOX && step.getTargetName() != null) {
            BoxInfo info = configApi.getOrCreateBoxInfo(step.getTargetName());
            modifiedBoxes.putIfAbsent(step.getTargetName(), new BoxBackup(info));
            info.setShouldCollect(true);
            info.setPriority(-50);
        }
    }

    private void setWorkingMapTemporarily(int mapId) {
        if (savedWorkingMap == null) {
            savedWorkingMap = workingMapSetting.getValue();
        }
        if (!Integer.valueOf(mapId).equals(workingMapSetting.getValue())) {
            workingMapSetting.setValue(mapId);
        }
    }

    private void restoreTemporaryOverrides() {
        for (Map.Entry<String, NpcBackup> e : modifiedNpcs.entrySet()) {
            NpcInfo info = configApi.getOrCreateNpcInfo(e.getKey());
            info.setShouldKill(e.getValue().shouldKill);
            info.setPriority(e.getValue().priority);
        }
        modifiedNpcs.clear();

        for (Map.Entry<String, BoxBackup> e : modifiedBoxes.entrySet()) {
            BoxInfo info = configApi.getOrCreateBoxInfo(e.getKey());
            info.setShouldCollect(e.getValue().collect);
            info.setPriority(e.getValue().priority);
        }
        modifiedBoxes.clear();

        if (savedWorkingMap != null) {
            workingMapSetting.setValue(savedWorkingMap);
            savedWorkingMap = null;
        }
        activeStepSignature = null;
    }

    private void handleNoActionableQuest() {
        restoreTemporaryOverrides();
        String reason = currentPlan != null && currentPlan.getSkipReason() != null
                ? currentPlan.getSkipReason()
                : "Нет активных квестов";
        statusText = "Квесты завершены/пропущены: " + reason;

        if (config.switchWhenDone
                && config.fallbackProfile != null
                && !config.fallbackProfile.trim().isEmpty()
                && !config.fallbackProfile.equals(configApi.getCurrentProfile())
                && configApi.getConfigProfiles().contains(config.fallbackProfile)) {
            statusText = "Переключение на профиль " + config.fallbackProfile + " (" + reason + ")";
            configApi.setConfigProfile(config.fallbackProfile);
        } else if (safety.tick()) {
            hero.setRoamMode();
        }
    }

    private String shortTitle(String title) {
        if (title == null || title.isEmpty()) {
            return "Без названия";
        }
        return title.length() > 28 ? title.substring(0, 25) + "..." : title;
    }

    private static final class NpcBackup {
        final boolean shouldKill;
        final int priority;

        NpcBackup(NpcInfo info) {
            this.shouldKill = info.getShouldKill();
            this.priority = info.getPriority();
        }
    }

    private static final class BoxBackup {
        final boolean collect;
        final int priority;

        BoxBackup(BoxInfo info) {
            this.collect = info.shouldCollect();
            this.priority = info.getPriority();
        }
    }
}
