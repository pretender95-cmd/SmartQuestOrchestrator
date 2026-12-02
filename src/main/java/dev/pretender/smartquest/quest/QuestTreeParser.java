package dev.pretender.smartquest.quest;

import eu.darkbot.api.game.other.EntityInfo;
import eu.darkbot.api.managers.QuestAPI;
import eu.darkbot.api.managers.QuestAPI.Requirement.RequirementType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Рекурсивный парсер дерева требований QuestAPI.
 * Учитывает порядок выполнения (isEnabled && !isCompleted), наследует контекст
 * карты и ограничения (например, AVOID_DEATH) от родительских узлов к дочерним.
 */
public class QuestTreeParser {

    private static final Pattern COORDS_PATTERN = Pattern.compile(
            "(?i)(?:x\\s*[:=]?\\s*(\\d{1,5})\\s*[,;/\\s]+y\\s*[:=]?\\s*(\\d{1,5})|\\b(\\d{1,3})\\s*[/;:]\\s*(\\d{1,3})\\b)"
    );

    private static final Set<RequirementType> PVP_TYPES = EnumSet.of(
            RequirementType.KILL_PLAYERS,
            RequirementType.DAMAGE_PLAYERS,
            RequirementType.DAMAGE_ENEMY_PLAYERS,
            RequirementType.STEAL
    );

    public QuestPlan parse(
            QuestAPI.Quest quest,
            EntityInfo.Faction heroFaction,
            boolean safePveOnly,
            boolean allowPirateMaps,
            boolean allowBlMaps,
            boolean skipRaidBosses
    ) {
        if (quest == null || quest.isCompleted()) {
            return new QuestPlan(-1, "", List.of(), true, "Квест уже завершён");
        }

        List<QuestStep> steps = new ArrayList<>();
        String inheritedMap = MapNpcCatalog.extractMapFromText(quest.getDescription());
        boolean inheritedAvoidDeath = false;

        List<? extends QuestAPI.Requirement> roots = quest.getRequirements();
        if (roots != null) {
            // Первый проход: собираем глобальные модификаторы верхнего уровня (например, AVOID_DEATH или MAP)
            for (QuestAPI.Requirement req : roots) {
                if (req == null || req.isCompleted()) {
                    continue;
                }
                RequirementType type = req.getRequirementType();
                if (type == RequirementType.AVOID_DEATH) {
                    inheritedAvoidDeath = true;
                } else if (type == RequirementType.MAP || type == RequirementType.VISIT_MAP) {
                    String m = MapNpcCatalog.extractMapFromText(req.getDescription());
                    if (m != null && inheritedMap == null) {
                        inheritedMap = m;
                    }
                }
            }

            // Второй проход: рекурсивно извлекаем активные шаги с соблюдением порядка (isEnabled)
            for (QuestAPI.Requirement req : roots) {
                collectSteps(
                        req,
                        inheritedMap,
                        inheritedAvoidDeath,
                        heroFaction,
                        safePveOnly,
                        allowPirateMaps,
                        allowBlMaps,
                        skipRaidBosses,
                        steps
                );
            }
        }

        // Проверяем безопасность всего квеста: если есть блокирующий небезопасный шаг (например PvP), помечаем квест
        for (QuestStep step : steps) {
            if (!step.isSafeAndActionable() && step.getUnsafeReason() != null) {
                return new QuestPlan(
                        quest.getId(),
                        quest.getTitle(),
                        steps,
                        false,
                        step.getUnsafeReason()
                );
            }
        }

        if (steps.isEmpty()) {
            return new QuestPlan(
                    quest.getId(),
                    quest.getTitle(),
                    steps,
                    false,
                    "Нет поддерживаемых активных подцелей"
            );
        }

        return new QuestPlan(quest.getId(), quest.getTitle(), steps, true, null);
    }

    private void collectSteps(
            QuestAPI.Requirement req,
            String parentMap,
            boolean parentAvoidDeath,
            EntityInfo.Faction heroFaction,
            boolean safePveOnly,
            boolean allowPirateMaps,
            boolean allowBlMaps,
            boolean skipRaidBosses,
            List<QuestStep> out
    ) {
        if (req == null || req.isCompleted() || !req.isEnabled()) {
            return;
        }

        RequirementType type = req.getRequirementType();
        String desc = req.getDescription() != null ? req.getDescription() : "";
        String localMap = MapNpcCatalog.extractMapFromText(desc);
        String effectiveMap = localMap != null ? localMap : parentMap;
        boolean effectiveAvoidDeath = parentAvoidDeath || type == RequirementType.AVOID_DEATH;

        // Если это контейнер с подцелями — спускаемся внутрь в порядке объявления
        List<? extends QuestAPI.Requirement> children = req.getRequirements();
        if (children != null && !children.isEmpty()) {
            boolean anyChildAdded = false;
            int before = out.size();
            for (QuestAPI.Requirement child : children) {
                collectSteps(
                        child,
                        effectiveMap,
                        effectiveAvoidDeath,
                        heroFaction,
                        safePveOnly,
                        allowPirateMaps,
                        allowBlMaps,
                        skipRaidBosses,
                        out
                );
            }
            anyChildAdded = out.size() > before;
            if (anyChildAdded) {
                return;
            }
        }

        // Пропускаем чисто пассивные модификаторы (они уже учтены как флаги/ограничения)
        if (type == RequirementType.AVOID_DEATH
                || type == RequirementType.AVOID_DAMAGE
                || type == RequirementType.AVOID_DAMAGE_NPCS
                || type == RequirementType.AVOID_DAMAGE_PLAYERS
                || type == RequirementType.AVOID_KILL_NPC
                || type == RequirementType.AVOID_KILL_NPCS
                || type == RequirementType.AVOID_KILL_PLAYERS
                || type == RequirementType.AVOID_JUMP
                || type == RequirementType.SAVE_AMMUNITION
                || type == RequirementType.DURING_EVENT
                || type == RequirementType.EMPTY) {
            return;
        }

        int order = out.size() + 1;

        // 1. Проверка PvP-требований
        if (PVP_TYPES.contains(type) || isRussianPvpText(desc)) {
            if (safePveOnly) {
                out.add(unsafeStep(order, desc, "PvP-цель пропущена (безопасный PvE-режим)", effectiveAvoidDeath));
                return;
            }
        }

        // 2. Убийство или нанесение урона NPC
        if (type == RequirementType.KILL_NPC
                || type == RequirementType.KILL_NPCS
                || type == RequirementType.DAMAGE_NPCS
                || type == RequirementType.DAMAGE) {
            MapNpcCatalog.NpcMatch npc = MapNpcCatalog.matchNpc(desc, heroFaction);
            if (npc == null) {
                out.add(unsafeStep(order, desc, "Не удалось распознать имя NPC в тексте: " + desc, effectiveAvoidDeath));
                return;
            }
            if (skipRaidBosses && npc.raidBoss) {
                out.add(unsafeStep(order, desc, "Рейдовый босс " + npc.darkbotName + " пропущен по настройкам", effectiveAvoidDeath));
                return;
            }
            String mapToUse = effectiveMap != null ? effectiveMap : npc.recommendedMap;
            String mapUnsafe = MapNpcCatalog.checkMapSafety(mapToUse, heroFaction, safePveOnly, allowPirateMaps, allowBlMaps);
            if (mapUnsafe != null) {
                out.add(unsafeStep(order, desc, mapUnsafe, effectiveAvoidDeath));
                return;
            }
            QuestActionType action = (type == RequirementType.DAMAGE_NPCS || type == RequirementType.DAMAGE)
                    ? QuestActionType.DAMAGE_NPC
                    : QuestActionType.KILL_NPC;
            out.add(new QuestStep(
                    order, action, npc.darkbotName, mapToUse,
                    0, 0, req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        // 3. Сбор коробок, ресурсов, руд
        if (type == RequirementType.COLLECT
                || type == RequirementType.COLLECT_BONUS_BOX_TYPE
                || type == RequirementType.SALVAGE) {
            MapNpcCatalog.BoxMatch box = MapNpcCatalog.matchBoxOrOre(desc, heroFaction);
            String boxType = box != null ? box.boxType : "BONUS_BOX";
            String mapToUse = effectiveMap != null ? effectiveMap : (box != null ? box.recommendedMap : MapNpcCatalog.resolveTemplateMap("X-2", heroFaction));
            String mapUnsafe = MapNpcCatalog.checkMapSafety(mapToUse, heroFaction, safePveOnly, allowPirateMaps, allowBlMaps);
            if (mapUnsafe != null) {
                out.add(unsafeStep(order, desc, mapUnsafe, effectiveAvoidDeath));
                return;
            }
            out.add(new QuestStep(
                    order, QuestActionType.COLLECT_BOX, boxType, mapToUse,
                    0, 0, req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        // 4. Посещение карты
        if (type == RequirementType.VISIT_MAP || type == RequirementType.MAP || type == RequirementType.MAP_DIVERSE) {
            if (effectiveMap == null) {
                out.add(unsafeStep(order, desc, "Не указана карта для перелёта: " + desc, effectiveAvoidDeath));
                return;
            }
            String mapUnsafe = MapNpcCatalog.checkMapSafety(effectiveMap, heroFaction, safePveOnly, allowPirateMaps, allowBlMaps);
            if (mapUnsafe != null) {
                out.add(unsafeStep(order, desc, mapUnsafe, effectiveAvoidDeath));
                return;
            }
            out.add(new QuestStep(
                    order, QuestActionType.VISIT_MAP, effectiveMap, effectiveMap,
                    0, 0, req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        // 5. Полёт к координатам
        if (type == RequirementType.COORDINATES || type == RequirementType.PROXIMITY) {
            double[] xy = extractCoordinates(desc);
            if (xy == null) {
                out.add(unsafeStep(order, desc, "Не найдены координаты в описании: " + desc, effectiveAvoidDeath));
                return;
            }
            String mapUnsafe = MapNpcCatalog.checkMapSafety(effectiveMap, heroFaction, safePveOnly, allowPirateMaps, allowBlMaps);
            if (mapUnsafe != null) {
                out.add(unsafeStep(order, desc, mapUnsafe, effectiveAvoidDeath));
                return;
            }
            out.add(new QuestStep(
                    order, QuestActionType.MOVE_COORDINATES, "Координаты", effectiveMap,
                    xy[0], xy[1], req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        // 6. Дистанция / путешествие / таймер / прыжок
        if (type == RequirementType.DISTANCE || type == RequirementType.TRAVEL) {
            String mapToUse = effectiveMap != null ? effectiveMap : MapNpcCatalog.resolveTemplateMap("X-2", heroFaction);
            String mapUnsafe = MapNpcCatalog.checkMapSafety(mapToUse, heroFaction, safePveOnly, allowPirateMaps, allowBlMaps);
            if (mapUnsafe != null) {
                out.add(unsafeStep(order, desc, mapUnsafe, effectiveAvoidDeath));
                return;
            }
            out.add(new QuestStep(
                    order, QuestActionType.TRAVEL_DISTANCE, "Дистанция", mapToUse,
                    0, 0, req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        if (type == RequirementType.JUMP) {
            out.add(new QuestStep(
                    order, QuestActionType.JUMP_PORTAL, "Портал", effectiveMap,
                    0, 0, req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        if (type == RequirementType.TIMER || type == RequirementType.ENDURANCE) {
            out.add(new QuestStep(
                    order, QuestActionType.WAIT_TIMER, "Таймер", effectiveMap,
                    0, 0, req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        // Fallback: эвристика по русскому описанию, если тип UNKNOWN / MISCELLANEOUS
        MapNpcCatalog.NpcMatch fallbackNpc = MapNpcCatalog.matchNpc(desc, heroFaction);
        if (fallbackNpc != null) {
            if (skipRaidBosses && fallbackNpc.raidBoss) {
                out.add(unsafeStep(order, desc, "Рейдовый босс " + fallbackNpc.darkbotName + " пропущен", effectiveAvoidDeath));
                return;
            }
            String mapToUse = effectiveMap != null ? effectiveMap : fallbackNpc.recommendedMap;
            String mapUnsafe = MapNpcCatalog.checkMapSafety(mapToUse, heroFaction, safePveOnly, allowPirateMaps, allowBlMaps);
            if (mapUnsafe != null) {
                out.add(unsafeStep(order, desc, mapUnsafe, effectiveAvoidDeath));
                return;
            }
            out.add(new QuestStep(
                    order, QuestActionType.KILL_NPC, fallbackNpc.darkbotName, mapToUse,
                    0, 0, req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        MapNpcCatalog.BoxMatch fallbackBox = MapNpcCatalog.matchBoxOrOre(desc, heroFaction);
        if (fallbackBox != null) {
            String mapToUse = effectiveMap != null ? effectiveMap : fallbackBox.recommendedMap;
            String mapUnsafe = MapNpcCatalog.checkMapSafety(mapToUse, heroFaction, safePveOnly, allowPirateMaps, allowBlMaps);
            if (mapUnsafe != null) {
                out.add(unsafeStep(order, desc, mapUnsafe, effectiveAvoidDeath));
                return;
            }
            out.add(new QuestStep(
                    order, QuestActionType.COLLECT_BOX, fallbackBox.boxType, mapToUse,
                    0, 0, req.getProgress(), req.getGoal(),
                    effectiveAvoidDeath, desc, null
            ));
            return;
        }

        out.add(unsafeStep(order, desc, "Неподдерживаемый тип цели (" + type + "): " + desc, effectiveAvoidDeath));
    }

    private QuestStep unsafeStep(int order, String desc, String reason, boolean avoidDeath) {
        return new QuestStep(
                order, QuestActionType.UNSUPPORTED_OR_UNSAFE, null, null,
                0, 0, 0, 0, avoidDeath, desc, reason
        );
    }

    private boolean isRussianPvpText(String desc) {
        if (desc == null || desc.isEmpty()) {
            return false;
        }
        String l = desc.toLowerCase(Locale.ROOT);
        return l.contains("вражеских корабл")
                || l.contains("кораблей игроков")
                || l.contains("игроков вражеской")
                || l.contains("пилотов")
                || l.contains("уничтожь игроков");
    }

    public static double[] extractCoordinates(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        Matcher m = COORDS_PATTERN.matcher(text);
        if (!m.find()) {
            return null;
        }
        String sx = m.group(1) != null ? m.group(1) : m.group(3);
        String sy = m.group(2) != null ? m.group(2) : m.group(4);
        double x = Double.parseDouble(sx);
        double y = Double.parseDouble(sy);
        // В DarkOrbit координаты в тексте квестов обычно даны в единицах мини-карты (0..210 / 0..131)
        if (x <= 250 && y <= 250) {
            x *= 100.0;
            y *= 100.0;
        }
        return new double[]{x, y};
    }
}
