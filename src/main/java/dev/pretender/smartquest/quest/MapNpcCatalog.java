package dev.pretender.smartquest.quest;

import eu.darkbot.api.game.other.EntityInfo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Справочник карт, NPC и русских названий коробок/ресурсов DarkOrbit.
 * Используется парсером квестов для вывода оптимальной безопасной карты
 * и точного сопоставления целей с DarkBot NpcInfo/BoxInfo.
 */
public final class MapNpcCatalog {

    private static final Pattern MAP_PATTERN = Pattern.compile(
            "(?i)\\b([123]-[1-8]|4-[1-5]|5-[1-4]|[123]-?BL)\\b"
    );

    /**
     * Упорядоченный словарь: более специфичные имена (Boss / Uber / II / IX) идут раньше базовых!
     */
    private static final List<NpcEntry> NPC_CATALOG = List.of(
            // Black Light
            new NpcEntry("mindfire behemoth", "Mindfire Behemoth", "XBL", true),
            new NpcEntry("invoke xvi", "Invoke XVI", "XBL", true),
            new NpcEntry("attend ix", "\\\\ Attend IX //", "XBL", false),
            new NpcEntry("impulse ii", "\\\\ Impulse II //", "XBL", false),

            // Pirates (5-1 .. 5-3)
            new NpcEntry("deadly battleray", "-=[ Deadly Battleray ]=-", "5-3", true),
            new NpcEntry("uber battleray", "( Uber Battleray )", "5-3", true),
            new NpcEntry("battleray", "-=[ Battleray ]=-", "5-3", true),
            new NpcEntry("uber annihilator", "( Uber Annihilator )", "5-2", true),
            new NpcEntry("annihilator", "-=[ Annihilator ]=-", "5-3", false),
            new NpcEntry("uber barracuda", "( Uber Barracuda )", "5-3", true),
            new NpcEntry("barracuda", "-=[ Barracuda ]=-", "5-3", false),
            new NpcEntry("uber saboteur", "( Uber Saboteur )", "5-2", true),
            new NpcEntry("saboteur", "-=[ Saboteur ]=-", "5-2", false),
            new NpcEntry("uber interceptor", "( Uber Interceptor )", "5-2", true),
            new NpcEntry("interceptor", "-=[ Interceptor ]=-", "5-2", false),

            // Raid / High-threat standard NPCs
            new NpcEntry("cubikon", "-=[ Cubikon ]=-", "X-6", true),
            new NpcEntry("protegit", "-=[ Protegit ]=-", "X-6", true),
            new NpcEntry("uber kristallon", "UberKristallon", "4-5", true),
            new NpcEntry("uber tallon", "UberKristallon", "4-5", true),
            new NpcEntry("uber kristallin", "UberKristallin", "4-5", true),
            new NpcEntry("uber sibelonit", "UberSibelonit", "4-5", true),
            new NpcEntry("uber sibelon", "UberSibelon", "4-5", true),
            new NpcEntry("uber lordakium", "UberLordakium", "4-5", true),
            new NpcEntry("uber devolarium", "UberDevolarium", "4-5", true),
            new NpcEntry("uber saimon", "UberSaimon", "4-5", true),
            new NpcEntry("uber mordon", "UberMordon", "4-5", true),
            new NpcEntry("uber lordakia", "UberLordakia", "4-5", true),
            new NpcEntry("uber streuner", "UberStreuner", "4-5", true),

            // Boss variants
            new NpcEntry("boss kristallon", "..::{ Boss Kristallon }::..", "X-7", false),
            new NpcEntry("boss kristallin", "..::{ Boss Kristallin }::..", "X-6", false),
            new NpcEntry("boss sibelonit", "..::{ Boss Sibelonit }::..", "X-5", false),
            new NpcEntry("boss sibelon", "..::{ Boss Sibelon }::..", "X-4", false),
            new NpcEntry("boss lordakium", "..::{ Boss Lordakium }::..", "X-5", false),
            new NpcEntry("boss devolarium", "..::{ Boss Devolarium }::..", "X-3", false),
            new NpcEntry("boss saimon", "..::{ Boss Saimon }::..", "X-4", false),
            new NpcEntry("boss mordon", "..::{ Boss Mordon }::..", "X-3", false),
            new NpcEntry("boss lordakia", "..::{ Boss Lordakia }::..", "X-2", false),
            new NpcEntry("boss streuner", "..::{ Boss Streuner }::..", "X-2", false),

            // Standard faction maps X-1 .. X-8
            new NpcEntry("kristallon", "-=[ Kristallon ]=-", "X-7", false),
            new NpcEntry("kristallin", "-=[ Kristallin ]=-", "X-6", false),
            new NpcEntry("sibelonit", "-=[ Sibelonit ]=-", "X-5", false),
            new NpcEntry("sibelon", "-=[ Sibelon ]=-", "X-4", false),
            new NpcEntry("lordakium", "-=[ Lordakium ]=-", "X-5", false),
            new NpcEntry("devolarium", "-=[ Devolarium ]=-", "X-3", false),
            new NpcEntry("saimon", "-=[ Saimon ]=-", "X-4", false),
            new NpcEntry("mordon", "-=[ Mordon ]=-", "X-3", false),
            new NpcEntry("lordakia", "-=[ Lordakia ]=-", "X-2", false),
            new NpcEntry("streuner", "-=[ Streuner ]=-", "X-1", false)
    );

    /**
     * Русские ключевые слова в описаниях квестов -> внутренний тип коробки/руды DarkBot.
     */
    private static final Map<String, BoxMapping> RU_BOX_CATALOG = new LinkedHashMap<>();

    static {
        RU_BOX_CATALOG.put("паллади", new BoxMapping("ore_8", "5-3"));
        RU_BOX_CATALOG.put("palladium", new BoxMapping("ore_8", "5-3"));
        RU_BOX_CATALOG.put("ринуск", new BoxMapping("FROM_SHIP", "XBL"));
        RU_BOX_CATALOG.put("rinusk", new BoxMapping("FROM_SHIP", "XBL"));
        RU_BOX_CATALOG.put("золотой трофей", new BoxMapping("PIRATE_BOOTY_GOLD", "X-2"));
        RU_BOX_CATALOG.put("золот", new BoxMapping("PIRATE_BOOTY_GOLD", "X-2"));
        RU_BOX_CATALOG.put("синий трофей", new BoxMapping("PIRATE_BOOTY_BLUE", "X-2"));
        RU_BOX_CATALOG.put("красный трофей", new BoxMapping("PIRATE_BOOTY_RED", "X-2"));
        RU_BOX_CATALOG.put("пиратск", new BoxMapping("PIRATE_BOOTY", "X-2"));
        RU_BOX_CATALOG.put("зелён", new BoxMapping("PIRATE_BOOTY", "X-2"));
        RU_BOX_CATALOG.put("зелен", new BoxMapping("PIRATE_BOOTY", "X-2"));
        RU_BOX_CATALOG.put("грузов", new BoxMapping("FROM_SHIP", "X-2"));
        RU_BOX_CATALOG.put("бонусн", new BoxMapping("BONUS_BOX", "X-2"));
        RU_BOX_CATALOG.put("прометиум", new BoxMapping("ore_0", "X-1"));
        RU_BOX_CATALOG.put("эндуриум", new BoxMapping("ore_1", "X-2"));
        RU_BOX_CATALOG.put("тербиум", new BoxMapping("ore_2", "X-3"));
        RU_BOX_CATALOG.put("мукосум", new BoxMapping("MUCOSUM", "X-2"));
        RU_BOX_CATALOG.put("скрапиум", new BoxMapping("SCRAPIUM", "X-2"));
        RU_BOX_CATALOG.put("призматиум", new BoxMapping("PRISMATIUM", "X-2"));
        RU_BOX_CATALOG.put("болтрум", new BoxMapping("BOLTRUM", "X-2"));
        RU_BOX_CATALOG.put("бифенон", new BoxMapping("BIFENON", "X-6"));
        RU_BOX_CATALOG.put("люминиум", new BoxMapping("LUMINIUM", "X-5"));
    }

    private static final Set<String> PIRATE_MAPS = Set.of("5-1", "5-2", "5-3", "5-4");
    private static final Set<String> PVP_BATTLE_MAPS = Set.of("4-1", "4-2", "4-3", "4-4", "4-5");

    private MapNpcCatalog() {
    }

    public static int factionNumber(EntityInfo.Faction faction) {
        if (faction == EntityInfo.Faction.EIC) {
            return 2;
        }
        if (faction == EntityInfo.Faction.VRU) {
            return 3;
        }
        return 1; // MMO by default
    }

    public static String resolveTemplateMap(String template, EntityInfo.Faction faction) {
        if (template == null || template.isEmpty()) {
            return null;
        }
        int f = factionNumber(faction);
        if ("XBL".equalsIgnoreCase(template)) {
            return f + "BL";
        }
        if (template.startsWith("X-")) {
            return f + template.substring(1);
        }
        return normalizeMapShortName(template);
    }

    public static String normalizeMapShortName(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (trimmed.matches("[123]-BL")) {
            return trimmed.charAt(0) + "BL";
        }
        return trimmed;
    }

    public static String extractMapFromText(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        Matcher m = MAP_PATTERN.matcher(text);
        if (m.find()) {
            return normalizeMapShortName(m.group(1));
        }
        return null;
    }

    public static NpcMatch matchNpc(String text, EntityInfo.Faction faction) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        // Special case: StreuneR on X-8 (uppercase R in DarkOrbit name)
        if (text.contains("StreuneR") && !lower.contains("boss") && !lower.contains("uber")) {
            return new NpcMatch("-=[ StreuneR ]=-", resolveTemplateMap("X-8", faction), false);
        }
        for (NpcEntry entry : NPC_CATALOG) {
            if (lower.contains(entry.needle)) {
                return new NpcMatch(
                        entry.darkbotName,
                        resolveTemplateMap(entry.defaultMapTemplate, faction),
                        entry.raidBoss
                );
            }
        }
        return null;
    }

    public static BoxMatch matchBoxOrOre(String text, EntityInfo.Faction faction) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, BoxMapping> e : RU_BOX_CATALOG.entrySet()) {
            if (lower.contains(e.getKey())) {
                BoxMapping bm = e.getValue();
                return new BoxMatch(bm.boxType, resolveTemplateMap(bm.defaultMapTemplate, faction));
            }
        }
        return null;
    }

    public static String checkMapSafety(
            String mapShortName,
            EntityInfo.Faction heroFaction,
            boolean safePveOnly,
            boolean allowPirateMaps,
            boolean allowBlMaps
    ) {
        if (mapShortName == null || mapShortName.isEmpty()) {
            return null;
        }
        String norm = normalizeMapShortName(mapShortName);
        int myFaction = factionNumber(heroFaction);

        if (PVP_BATTLE_MAPS.contains(norm)) {
            return safePveOnly ? "PvP-карта " + norm + " отключена в безопасном режиме" : null;
        }
        if (PIRATE_MAPS.contains(norm)) {
            return !allowPirateMaps ? "Пиратская карта " + norm + " отключена в настройках" : null;
        }
        if (norm.endsWith("BL") && norm.length() == 3) {
            int mapFaction = Character.digit(norm.charAt(0), 10);
            if (!allowBlMaps) {
                return "BL-карта " + norm + " отключена в настройках";
            }
            if (safePveOnly && mapFaction != myFaction) {
                return "Чужая BL-карта " + norm + " (твоя фракция: " + myFaction + "BL)";
            }
            return null;
        }
        if (norm.matches("[123]-[1-8]")) {
            int mapFaction = Character.digit(norm.charAt(0), 10);
            if (safePveOnly && mapFaction != myFaction) {
                return "Вражеская карта " + norm + " (безопасный PvE-режим)";
            }
        }
        return null;
    }

    public static final class NpcMatch {
        public final String darkbotName;
        public final String recommendedMap;
        public final boolean raidBoss;

        public NpcMatch(String darkbotName, String recommendedMap, boolean raidBoss) {
            this.darkbotName = darkbotName;
            this.recommendedMap = recommendedMap;
            this.raidBoss = raidBoss;
        }
    }

    public static final class BoxMatch {
        public final String boxType;
        public final String recommendedMap;

        public BoxMatch(String boxType, String recommendedMap) {
            this.boxType = boxType;
            this.recommendedMap = recommendedMap;
        }
    }

    private static final class NpcEntry {
        final String needle;
        final String darkbotName;
        final String defaultMapTemplate;
        final boolean raidBoss;

        NpcEntry(String needle, String darkbotName, String defaultMapTemplate, boolean raidBoss) {
            this.needle = needle;
            this.darkbotName = darkbotName;
            this.defaultMapTemplate = defaultMapTemplate;
            this.raidBoss = raidBoss;
        }
    }

    private static final class BoxMapping {
        final String boxType;
        final String defaultMapTemplate;

        BoxMapping(String boxType, String defaultMapTemplate) {
            this.boxType = boxType;
            this.defaultMapTemplate = defaultMapTemplate;
        }
    }
}
