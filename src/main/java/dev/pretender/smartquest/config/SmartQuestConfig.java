package dev.pretender.smartquest.config;

import eu.darkbot.api.config.annotations.Configuration;
import eu.darkbot.api.config.annotations.Number;
import eu.darkbot.api.config.annotations.Option;

@Configuration("smart_quest")
public class SmartQuestConfig {

    @Option("Безопасный PvE-режим (пропускать PvP и вражеские карты)")
    public boolean safePveOnly = true;

    @Option("Разрешить пиратские карты (5-1, 5-2, 5-3)")
    public boolean allowPirateMaps = true;

    @Option("Разрешить домашнюю Black Light карту (X-BL)")
    public boolean allowBlMaps = true;

    @Option("Пропускать рейдовых боссов (Mindfire, Cubikon, Uber)")
    public boolean skipRaidBosses = true;

    @Option("Переключаться на базовый профиль после завершения квестов")
    public boolean switchWhenDone = true;

    @Option("Базовый профиль после квестов (например: bl или palladium)")
    public String fallbackProfile = "bl";

    @Option("Интервал перепроверки квеста (сек)")
    @Number(min = 2, max = 60, step = 1)
    public int recheckSeconds = 5;

    @Option("Радиус достижения целевых координат")
    @Number(min = 100, max = 1000, step = 50)
    public int coordinateTolerance = 300;
}
