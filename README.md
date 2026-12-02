# SmartQuestOrchestrator (DarkBot 1.132.6 Plugin)

Открытый плагин для **DarkBot** (Java 17 / `DarkBotAPI`), объединяющий:
1. **`Smart Quest Runner`** (`SmartQuestModule`) — автоматическое чтение дерева целей активного квеста через официальный `eu.darkbot.api.managers.QuestAPI`, соблюдение порядка шагов (`isEnabled() && !isCompleted()`) и безопасное выполнение PvE-квестов для русского клиента DarkOrbit.
2. **`Smart Event & Farm Orchestrator`** (`SmartOrchestratorTask`) — единый приоритетный диспетчер профилей (окна «Пучина жадности» и «Mimesis Mutiny» → активные безопасные квесты → постоянные ивенты DSE/Астрал → базовый фарм BL или Палладия).

---

## Безопасность и чистота кода (для ревью на подпись DarkBot)
- Используется **только официальный** `eu.darkbot.api.*` и `eu.darkbot.shared.*`.
- **Нет** сетевых запросов, сторонних библиотек, рефлексии, обфускации и файлового ввода-вывода.
- Временные изменения `NpcInfo` / `BoxInfo` / `working_map` при выполнении шага квеста сохраняются в памяти и **гарантированно восстанавливаются** при переходе на следующий шаг, остановке или переключении профиля.
- Встроенный безопасный PvE-фильтр (`safePveOnly = true` по умолчанию):
  - пропускает PvP-цели (`KILL_PLAYERS`, `DAMAGE_PLAYERS`, `DAMAGE_ENEMY_PLAYERS`, `STEAL`);
  - пропускает вражеские карты других корпораций и боевые `4-1..4-5`;
  - пропускает рейдовых боссов (`Mindfire Behemoth`, `Cubikon`, `Deadly Battleray`, `Uber*`);
  - оркестратор никогда не переключает профиль внутри галактических врат (`isGG()`) или во время активного боя.

---

## Что умеет парсер квестов (`QuestTreeParser`)
- Читает вложенное дерево `Quest.getRequirements()` и `Requirement.getRequirements()`.
- Учитывает порядок этапов: берёт только разблокированные (`isEnabled() == true`) и невыполненные (`!isCompleted()`) шаги.
- Наследует контекст от родительских требований: карту (`MAP`) и ограничение «Не погибать» (`AVOID_DEATH`).
- Поддерживает типы целей:
  - `KILL_NPC`, `KILL_NPCS`, `DAMAGE_NPCS` (автовыбор карты по корпорации MMO/EIC/VRU из `MapNpcCatalog`)
  - `COLLECT`, `COLLECT_BONUS_BOX_TYPE`, `SALVAGE` (русские названия: бонусные/грузовые коробки, Палладий, Ринуск, трофеи, прометиум/эндуриум/тербиум, мукосум, скрапиум, призматиум, бифенон, люминиум)
  - `VISIT_MAP`, `MAP`, `COORDINATES`, `DISTANCE`, `TRAVEL`, `JUMP`, `TIMER`

---

## Локальная сборка и автотесты

```powershell
python build_and_test.py
```

Собранный JAR создаётся по пути:
`build/libs/SmartQuestOrchestrator-1.0.0.jar`

Также в корне лежит стандартный `build.gradle` (Java 17) для сборки через Gradle / IntelliJ IDEA.

---

## Как получить официальную подпись и установить в DarkBot

Официальный DarkBot 1.132.6 проверяет криптографическую подпись каждого `.jar` в `plugins/`. Чтобы подключить плагин штатно:

1. **Вариант 1 — Официальная подпись собственного плагина:**
   - Залей папку `SmartQuestOrchestrator` в публичный репозиторий на GitHub.
   - Зайди в официальный **Discord DarkBot** в раздел разработки плагинов (`#plugin-dev` / тикет на подпись плагина).
   - Отправь ссылку на репозиторий/исходники — проверяющие убедятся, что код чистый (без сети и вредоносной логики), и выдадут подписанный `SmartQuestOrchestrator.jar`.
2. **Вариант 2 — Pull Request в `SharedPlugin`:**
   - Отправь классы из `dev.pretender.smartquest` как PR в открытый репозиторий `Darkbot-Plugins/SharedPlugin`. После слияния они автоматически попадут в подписанный `SharedPlugin.jar`.
3. **Установка подписанного JAR:**
   - Положи подписанный `.jar` в `D:\DarkBot\plugins\`.
   - Запусти DarkBot → вкладка **Плагины** → включи `Smart Quest Runner` и `Smart Event & Farm Orchestrator`.
   - Создай копию профиля `bl` под именем `quests` и выбери в нём модуль **Smart Quest Runner** (в поле `fallbackProfile` оставь `bl` или `palladium`).
   - В профиле `bl` включи поведение **Smart Event & Farm Orchestrator** (и отключи `WeeklySchedule`, чтобы планировщики не конфликтовали).
