package dev.pretender.smartquest.orchestrator;

import dev.pretender.smartquest.config.OrchestratorConfig;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Приоритетный планировщик выбора самого выгодного профиля в текущий момент времени.
 * Порядок приоритетов:
 * 1. Срочные ивентовые окна (Пучина жадности -> Mimesis Mutiny)
 * 2. Активные безопасные PvE-квесты
 * 3. Постоянные ивенты (DSE / Астрал, если включены)
 * 4. Базовый непрерывный фарм (BL или Палладий)
 */
public class PriorityPlanner {

    private static final Set<Integer> GREED_HOURS = Set.of(9, 11, 16, 19, 20, 22);

    public Decision decide(OrchestratorConfig cfg, LocalDateTime now, boolean hasActionableQuest) {
        if (cfg == null || !cfg.enabled) {
            return new Decision(null, "Оркестратор отключён");
        }

        int hour = now.getHour();
        int minute = now.getMinute();

        // 1. Окно входа в Пучину жадности (первые 12 минут открытого часа)
        if (cfg.greedEventEnabled && isNotBlank(cfg.greedProfile)
                && GREED_HOURS.contains(hour) && minute < 12) {
            return new Decision(cfg.greedProfile, "Окно ивента «Пучина жадности» (" + hour + ":00)");
        }

        // 2. Окно входа в Mimesis Mutiny (первые 5 минут часа, 10:00-23:59)
        if (cfg.mimesisEventEnabled && isNotBlank(cfg.mimesisProfile)
                && hour >= 10 && minute < 5) {
            return new Decision(cfg.mimesisProfile, "Окно конвоя «Mimesis Mutiny» (" + hour + ":00)");
        }

        // 3. Активные безопасные PvE-квесты
        if (cfg.prioritizeQuests && hasActionableQuest && isNotBlank(cfg.questProfile)) {
            return new Decision(cfg.questProfile, "Выполнение активного квеста");
        }

        // 4. Постоянные ивенты (если пользователь включил их на период проведения)
        if (cfg.dseEventEnabled && isNotBlank(cfg.dseProfile)) {
            return new Decision(cfg.dseProfile, "Активен ивент «Эхо дальнего космоса»");
        }
        if (cfg.astralEventEnabled && isNotBlank(cfg.astralProfile)) {
            return new Decision(cfg.astralProfile, "Активен ивент «Астральное вознесение»");
        }

        // 5. Базовый фарм (BL или Палладий)
        if (isNotBlank(cfg.baseFarmProfile)) {
            return new Decision(cfg.baseFarmProfile, "Основной фарм (" + cfg.baseFarmProfile + ")");
        }

        return new Decision(null, "Профиль не задан");
    }

    private boolean isNotBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    public static final class Decision {
        public final String targetProfile;
        public final String reason;

        public Decision(String targetProfile, String reason) {
            this.targetProfile = targetProfile;
            this.reason = reason;
        }
    }
}
