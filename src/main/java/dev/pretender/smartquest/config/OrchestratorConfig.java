package dev.pretender.smartquest.config;

import eu.darkbot.api.config.annotations.Configuration;
import eu.darkbot.api.config.annotations.Number;
import eu.darkbot.api.config.annotations.Option;

@Configuration("smart_orchestrator")
public class OrchestratorConfig {

    @Option("Включить умное авто-переключение режимов")
    public boolean enabled = true;

    @Option("Интервал проверки расписания и квестов (сек)")
    @Number(min = 10, max = 300, step = 10)
    public int checkIntervalSeconds = 30;

    @Option("Основной профиль фарма (bl или palladium)")
    public String baseFarmProfile = "bl";

    @Option("Переключаться на квесты при наличии безопасного активного квеста")
    public boolean prioritizeQuests = true;

    @Option("Профиль авто-квестера")
    public String questProfile = "quests";

    @Option("Ивент: Пучина жадности (окна 09, 11, 16, 19, 20, 22)")
    public boolean greedEventEnabled = true;

    @Option("Профиль Пучины жадности")
    public String greedProfile = "greed";

    @Option("Ивент: Mimesis Mutiny (первые 5 мин каждого часа 10:00-23:59)")
    public boolean mimesisEventEnabled = false;

    @Option("Профиль Mimesis Mutiny")
    public String mimesisProfile = "mimesis";

    @Option("Ивент: Эхо дальнего космоса (DSE)")
    public boolean dseEventEnabled = false;

    @Option("Профиль Эхо дальнего космоса")
    public String dseProfile = "dse";

    @Option("Ивент: Астральное вознесение (Astral)")
    public boolean astralEventEnabled = false;

    @Option("Профиль Астрального вознесения")
    public String astralProfile = "astral";

    @Option("Безопасный PvE-фильтр для проверки квестов")
    public boolean safePveOnly = true;

    @Option("Разрешить пиратские карты в квестах")
    public boolean allowPirateMaps = true;

    @Option("Разрешить BL-карту в квестах")
    public boolean allowBlMaps = true;

    @Option("Пропускать рейдовых боссов в квестах")
    public boolean skipRaidBosses = true;
}
