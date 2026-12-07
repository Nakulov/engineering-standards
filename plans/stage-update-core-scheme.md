# Команды stage и update по схеме ядра

**Цель:** перевести `task stage create` и `task update` на схему ядра (запрос → факты → решение → действия) и удалить старый разбор команд.
**Архитектура:** решение — чистые функции в `:core`; чтение и запись внешнего мира — адаптеры в `:adapters` (порты фактов и обработчики действий); оболочка команды в `:app` — Clikt-команда, которая разбирает аргументы, зовёт ядро и `runDecision`. Старая команда уходит в том же блоке, где появляется новая.
**Стек:** Kotlin, Gradle (`:core`, `:adapters`, `:app`, `:repo-checks`), Dagger 2, Clikt 5.2.1, Kotest + KotestKit, mockk, Jimfs, detekt, Kover.

---

## Ограничения
- Не трогать: модуль `:scripts` целиком, кроме удаляемых в этой задаче файлов — удаление модуля — задача #166; `Git.kt`, `PluginRoot.kt` и спеки плагина в нём остаются.
- Не трогать: `TaskError.Refusal` и `Board.STATUSES` — решение пользователя при плане: `Refusal` ещё бросают `PrBody`, `IssueParts`, `Board`, `CheckActionHandler`, `BranchActionHandler` и ловят `PlanFacts`, `PullRequestPublication`, `Board`; `STATUSES` читают `Board.kt:90` и `GitHubFacts.kt:74`. Замена `Refusal` — отдельная задача.
- Без `@Suppress` (KT-DOC-7): нарушение detekt исправляется в коде.
- Бейзлайны `scripts/detekt-baseline-*.xml` только уменьшаются; новых записей нет; `:core` и `:adapters` — без бейзлайна, поэтому переезжающий код приводится к банку.
- В тестах только моки своих интерфейсов (`mockk`) и Jimfs — без `System.*`, `File(…)`, процессов и сети (правило эпика).
- Порог `:core` — 100; порог `:app` не снижается.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: `task stage create` и `task update` работают через `runDecision`; из `:scripts` уходят `StageCommand`, `UpdateCommand`, `Options`, `Task`, `Command`, `WorkingDirectory`, `LegacyCommand` с обёрткой графа.
- Какую проблему решает, что даёт: логика с ветвлениями (проверка описания этапа, выбор версии) покрыта на 100 % в ядре; тесты команд — без моков процессов; бейзлайны `:scripts` уменьшаются.
- Как встраивается: Clikt-команды `stage` и `update` — `@IntoSet` в `CliModule`, как `final`; решения возвращают `Decision`, действия выполняет `AdapterActionExecutor`.
- Критерии цели:
  - тест набора команд против `task --help` зелёный;
  - в бейзлайнах `:scripts` нет записей файлов `stage`, `update` и удалённого разбора;
  - порог покрытия `:app` — по замеру, `./gradlew :app:check` зелёный;
  - вручную: `task stage create …` на тестовом репозитории и `task update`.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/StageCommand.kt:14-58` — старая команда `stage`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/StageBody.kt` — проверка разделов описания этапа (чистый код, 27 строк);
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/UpdateCommand.kt:16-55`, `TaskInstallation.kt`, `GitHubToken.kt` — старая команда `update` и её части;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt:13-16`, `ToolCommandModule.kt`, `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/LegacyCommand.kt` — обёртка прежних команд;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt:36-82` — набор `@IntoSet`; `WorkspaceComponent.kt:13-31` — рабочий граф с `getCommands()`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:35-49` — обработчик области GitHub; `AdapterActionExecutor.kt:17-47` и `fact/AdapterFactSource.kt:14-29` — маршрутизаторы областей;
  - `docs/commands/stage.md`, `docs/commands/update.md` — документы команд.
- Паттерны (образец — `final` из #340):
  - команда: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/FinalCommand.kt:28-73` и спека `FinalCommandSpec.kt:24-129`;
  - запрос и факты: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/newtask/NewRequest.kt:9-27`, `NewFacts.kt:15-56`;
  - действие: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:78-122`; обработчик: `GitHubActionHandler.kt:89-130`.
- Образец расходится с банком: `StageBody.kt` (объект с приватными константами внутри, параметры функции в столбец) нарушает KT-CLASS-1 и KT-FMT-10, `StageBodySpecData.kt` читает `System.getProperty` и `File` — нарушает правило эпика о тестах; пишем по банку при переносе. Спеки `StageCommandSpec`, `UpdateCommandSpec` на моках процессов не переносятся — пишутся заново по `FinalCommandSpec`.
- Зависимости: порядок блоков — действие вехи → решение → команда `stage`; переезд токена → переезд установки → факты версий → действие установки → решение и команда `update` → очистка. Блок 9 после блоков 3 и 8.

## Структура файлов
Карта по блокам; «≈ N» — файлы блока с тестами и данными, удаления не считаются.

**Блок 1 — веха создаётся действием (6):**
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:78` — `CreateStage(title, description, due)`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — описание, отчёт, `isDestructive`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:35` — ветка `CreateStage` → `POST …/milestones`, итог — ссылка
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt` — случаи без срока и со сроком

**Блок 2 — описание этапа проверяет ядро (9):**
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/github/StageBody.kt` (перенос из `:scripts`, по банку); тесты `…/test/…/task/github/StageBodySpec.kt`, `StageBodySpecData.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/stage/StageRequest.kt` — запрос и `collectStageFacts`; тесты `StageRequestSpec.kt`, `StageRequestSpecData.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/stage/StageFacts.kt` — факты и `decideStage`; тесты `StageFactsSpec.kt`, `StageFactsSpecData.kt`

**Блок 3 — команда `task stage` по схеме ядра (10):**
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/StageCommand.kt` — корень `stage` с подкомандой; `StageCreateCommand.kt` — `create` (`internal`)
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/StageCommandSpec.kt`, `StageCommandSpecData.kt`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/WorkflowCliModule.kt` — подкоманды рабочего цикла задачи (`commit`, `done`, `final`, `pr`, `start`), вынесенные из `CliModule`: с `provideStage` в нём стало бы 12 функций при пределе detekt `TooManyFunctions` 11
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `provideStage`, без перенесённых провайдеров; `TaskComponent.kt:11` — `WorkflowCliModule` в `modules`; `LegacyCliModule.kt:13` — строка `stage`; `ToolCommandModule.kt:23` — `provideStage`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt:34`, `WorkspaceComponentSpecData.kt:8,27`
- Изменить: `docs/commands/stage.md`
- Удалить (не считаются): `scripts/src/main/…/command/StageCommand.kt`, `scripts/src/test/…/command/StageCommandSpec.kt`, `StageCommandSpecData.kt`, ресурсы `scripts/src/test/resources/stage/`, `scripts/src/main/…/github/StageBody.kt`, спека и данные `StageBodySpec*.kt`

**Блок 4 — токен task лежит в `:adapters` (6):**
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/install/GitHubToken.kt` (перенос, конструктор от `Launch`); тесты `GitHubTokenSpec.kt`, `GitHubTokenSpecData.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/ToolCommandModule.kt:33-46` — старый `provideUpdate` под новый конструктор; `scripts/src/test/…/install/UpdateCommandSpec.kt:32`, `UpdateCommandSpecData.kt` — токен от `Launch`
- Удалить (не считаются): `GitHubToken.kt`, `GitHubTokenSpec.kt` в `:scripts`; `GitHubTokenSpecData.kt` в `:scripts` остаётся копией до блока 8

**Блок 5 — установка task лежит в `:adapters` (7):**
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/install/TaskInstallation.kt` (перенос, конструктор от `Launch`); тесты `TaskInstallationSpec.kt`, `TaskInstallationSpecData.kt`; ресурсы `scripts/adapters/src/test/resources/install/task-1.0.2.zip`, `task-broken.zip`
- Изменить: `ToolCommandModule.kt:33-46` — старый `provideUpdate` под новый конструктор; `scripts/src/test/…/install/UpdateCommandSpec.kt:24` — установка от `Launch`
- Удалить (не считаются): `TaskInstallation.kt`, `TaskInstallationSpec.kt` в `:scripts`; `TaskInstallationSpecData.kt` и ресурсы `scripts/src/test/resources/install/` в `:scripts` остаются копией до блока 8

**Блок 6 — версии task читаются из GitHub Packages (8):**
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/update/UpdateFacts.kt` — факты (`installed`, `versions`); `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/ReleaseFactSource.kt` — порт
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:8-15` — порт в списке
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/PackageReleaseFacts.kt`; тесты `PackageReleaseFactsSpec.kt`, `PackageReleaseFactsSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:14-29`, `…/test/…/fact/AdapterFactSourceSpec.kt`

**Блок 7 — архив task ставится действием (8):**
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/ReleaseAction.kt`; тесты `ReleaseActionSpec.kt`, `ReleaseActionSpecData.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/ReleaseActionHandler.kt`; тесты `ReleaseActionHandlerSpec.kt`, `ReleaseActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:17-47`, `…/test/…/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt`

**Блок 8 — команда `task update` по схеме ядра (10):**
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/update/UpdateFacts.kt` — `decideUpdate`; создать тесты `UpdateFactsSpec.kt`, `UpdateFactsSpecData.kt`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/UpdateCommand.kt`; тесты `UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `provideUpdate`; `WorkspaceComponent.kt` — без `getCommands()` и `ToolCommandModule`; `TaskComponent.kt:11` — без `LegacyCliModule` (остаются `LaunchModule`, `CliModule`, `WorkflowCliModule`); `…/test/…/graph/WorkspaceComponentSpec.kt` — без тестов обёртки
- Удалить (не считаются): `LegacyCommand.kt`, `LegacyCommandSpec.kt`, `LegacyCliModule.kt`, `ToolCommandModule.kt`, `scripts/src/main/…/install/UpdateCommand.kt`, `scripts/src/test/…/install/UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`; копии данных в `:scripts`: `GitHubTokenSpecData.kt`, `TaskInstallationSpecData.kt`, ресурсы `scripts/src/test/resources/install/` и `scripts/src/test/resources/update/`

**Блок 9 — старый разбор удалён, порог и бейзлайны обновлены (8):**
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи удалённых файлов; `scripts/app/build.gradle.kts:99` — порог; `scripts/ARCHITECTURE.md:35-37` — строка порога; `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpecData.kt:8,27` — данные прежних команд
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/StageTemplateSpec.kt`, `ReadStageTemplate.kt` — шаблон этапа сверяется с `StageBody`
- Изменить: `scripts/repo-checks/build.gradle.kts:22-29` — шаблон этапа в `inputs.files`, иначе правка шаблона оставляет тест `UP-TO-DATE`
- Удалить (не считаются): `Task.kt`, `Command.kt`, `WorkingDirectory.kt`, `Options.kt` и их спеки, данные (`TaskSpec*`, `WorkingDirectorySpec*`, `OptionsSpec*`, `CommandSpecData.kt`)

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — форма команды из #164 (запрос, факты, решение в `:core`, Clikt-команда в `:app`). Подходов не пересматривали.
- Решения:
  - `stage`: запрос и шаблон — абсолютные пути (шаблон — от `Launch.pluginRoot`, файл описания — от папки `-C`), оба читает `FactSource.findFileText`; веха создаётся одним действием `GitHubAction.CreateStage`, итог обработчика — ссылка на веху. Вывод команды — две строки («веха «…» создана» и ссылка) вместо одной «этап «…»: ссылка»: `runDecision` печатает `report()` и итог отдельно; потребителей строки вне `docs/commands/stage.md` нет (`grep` по `skills`, `agents`, `hooks`, `docs`, `templates`).
  - `stage`: срок вне формата — ошибка разбора Clikt (код 2, как раньше «сбой»); нет файла описания и нет шаблона — отказ решения (код 1, раньше сбой кода 2): как у `new` и `final`.
  - `update`: решению нужны установленная версия и все версии из `maven-metadata.xml`; выбор последней по номеру — в решении (`1.0.10` новее `1.0.9`). Нет токена, нет ответа Packages, нет ни одной версии — сбой адаптера фактов (код 2), решением сбой не бывает. «Нет архива» — сбой обработчика действия: архив скачивается при выполнении, не при сборе фактов.
  - `update`: токен читается дважды — в фактах и в обработчике; второе чтение — только когда нужна установка, цена — один вызов `gh auth token`, когда `gpr.key` нет.
  - Изменено при плане (по сравнению с #211): `UpdateRequest` и `collectUpdateFacts` не заводятся — у команды нет аргументов, запрос был бы пустым типом с неиспользуемым параметром, а сбор фактов — одним вызовом порта `getUpdateFacts()`; `LegacyCommand` и обёртка графа уходят в блоке 8, а не в последнем: после перевода обеих команд они мертвы, а `getCommands()` без команд не собирается; `TaskError.Refusal` и константы статусов остаются (Решение 6 задачи #211 — удалить `Board.STATUSES` и `Refusal` — не выполняется по решению пользователя; перед закрытием #211 внести это в «Решено в работе»); блоков 9, а не 3 — по счёту файлов 3 блока давали бы 22, 35 и 8 файлов; токен и установка — два блока, а не один: общий блок из-за копий данных для старой `UpdateCommandSpec` выходил на 11 файлов.
  - `GitHubToken` и `TaskInstallation` — `@Inject constructor(launch: Launch)` (ARCHITECTURE.md, «Правила»: адаптеры подключаются `@Inject`); папка установки — `launch.home` + `TaskInstallation.DIRECTORY`.
- Как вписывается в систему: новые порты — `ReleaseFactSource` в списке `FactSource`, `ReleaseAction` — своя область в `AdapterActionExecutor` (как `CheckAction`); новых зависимостей модулей нет, таблица в `ARCHITECTURE.md` не меняется.
- Обратная совместимость: нужна — `task stage create …` и `task update` принимают те же аргументы. Меняется поведение: вывод `stage` (две строки); код выхода при отсутствии файла описания (1 вместо 2); текст ошибки использования — теперь его печатает Clikt, а не прежний разбор: лишний аргумент у `task update` раньше давал «task update — без аргументов», у `stage` — прежние тексты «сбоя» разбора. Код выхода при ошибке использования — 2, как раньше. Остальные тексты (отказы, сбои адаптеров) — те же.
- Запасной: нет — подход из груминга без альтернативы.
- Отклонено: обобщённый `TaskCommand<R, F>` (абстракция ради одной строки); сбор фактов в Clikt-команде (ветвления в `:app`); сквозная спека команды через подменённый граф (случаи решения второй раз) — из груминга. При плане: удаление `TaskError.Refusal` в этой задаче — ≈ 20 файлов и ещё блок, отдельная задача.

## Технические детали
- Структуры данных:
  - `GitHubAction.CreateStage(title: String, description: String, due: String? = null)`;
  - `StageRequest(title, bodyPath, templatePath, due)`, `StageFacts(template: String? = null, body: String? = null)`;
  - `UpdateFacts(installed: String?, versions: List<String>)`, порт `ReleaseFactSource.getUpdateFacts()`;
  - `ReleaseAction.InstallRelease(version: String, previous: String?)`.
- Параметры и форматы: `POST repos/{owner}/{repo}/milestones` с `-f title=…`, `-f description=…`, `-f due_on=ГГГГ-ММ-ДДT00:00:00Z`, `--jq .html_url`; архив — `<PACKAGES>/<версия>/task-<версия>.zip`, метаданные — `<PACKAGES>/maven-metadata.xml`, `PACKAGES = https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task` (константа `PackageReleaseFacts.PACKAGES`).
- Поток обработки:
  - `stage`: Clikt разбирает → `StageRequest` → `collectStageFacts` читает шаблон, при его наличии — файл → `decideStage`: отказ (нет шаблона, нет файла, пустые разделы) или `CreateStage` → `runDecision` печатает отказ в stderr (код 1) либо отчёт и ссылку;
  - `update`: `getUpdateFacts` (токен, метаданные, установленная версия) → `decideUpdate`: заметка «task X — последняя версия» без действий либо `InstallRelease` → обработчик скачивает архив и ставит.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: веха создаётся действием
  - [x] Задача 1: действие `CreateStage` и его обработчик
  - [x] Приёмка
- PR 2: описание этапа проверяет ядро
  - [x] Задача 2: `StageBody` переезжает в `:core`
  - [x] Задача 3: запрос и сбор фактов `stage`
  - [x] Задача 4: решение `decideStage`
  - [x] Приёмка
- PR 3: команда `task stage` по схеме ядра
  - [x] Задача 5: Clikt-команда `stage create`, проводка и документ
  - [x] Приёмка
- PR 4: токен task лежит в `:adapters`
  - [x] Задача 6: `GitHubToken` переезжает в `:adapters`
  - [x] Приёмка
- PR 5: установка task лежит в `:adapters`
  - [x] Задача 7: `TaskInstallation` переезжает в `:adapters`
  - [x] Приёмка
- PR 6: версии task читаются из GitHub Packages
  - [x] Задача 8: факты версий — порт, адаптер, проводка
  - [x] Приёмка
- PR 7: архив task ставится действием
  - [x] Задача 9: действие `InstallRelease`, обработчик, исполнитель
  - [x] Приёмка
- PR 8: команда `task update` по схеме ядра
  - [x] Задача 10: решение `decideUpdate`
  - [ ] Задача 11: Clikt-команда `update`, проводка, удаление обёртки прежних команд
  - [ ] Приёмка
- PR 9: старый разбор удалён, порог и бейзлайны обновлены
  - [ ] Задача 12: удаление `Task`, `Command`, `WorkingDirectory`, `Options`
  - [ ] Задача 13: сверка шаблона этапа в `:repo-checks`
  - [ ] Задача 14: бейзлайны, порог `:app`, `ARCHITECTURE.md`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- [ ] Ручная проверка `task stage create` и `task update` на тестовом репозитории (см. «После завершения» ниже).
- [ ] Перед закрытием #211 записать в «Решено в работе» задачи отклонения от неё: `Board.STATUSES` и `TaskError.Refusal` не удалены (Решение 6 не выполнено — решение пользователя при плане: `Refusal` ещё используют `PrBody`, `IssueParts`, `Board`, `CheckActionHandler`, `BranchActionHandler`); `UpdateRequest` и `collectUpdateFacts` не заводились; `LegacyCommand` удалён в блоке 8.
- [ ] Закрыть #211 после слияния итоговой ветки; завести отдельной задачей замену `TaskError.Refusal` (`task new`, сказать явно, входит ли в эпик #107).

## PR 1: веха создаётся действием
**Объём:** `scripts/core/…/action/GitHubAction.kt`, спека и данные; `scripts/adapters/…/action/GitHubActionHandler.kt`, спека и данные; ≈ 6 файлов

### Задача 1: действие `CreateStage` и его обработчик
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:78` — новый тип после `EditIssueBody`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:35-49` — ветка и функция
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt`

Действие и обработчик — одним коммитом: новый тип `GitHubAction` без ветки в `when` обработчика не собирает `:adapters`.

- [x] 1. Падающие тесты. В `GitHubActionSpecData.kt` добавить данные, в `GitHubActionSpec.kt` — три теста в корне спеки (после последнего `shouldReturnTest`, перед закрывающей `})`):
  ```kotlin
  // GitHubActionSpecData.kt
  const val STAGE_ACTION_TITLE = "Этап 1"
  const val STAGE_ACTION_DESCRIBE = "создать веху «Этап 1»"
  const val STAGE_ACTION_REPORT = "веха «Этап 1» создана"

  fun makeStageCreate(): GitHubAction.CreateStage {
      return GitHubAction.CreateStage(
          title = STAGE_ACTION_TITLE,
          description = "## Цель\nПилот.",
          due = null,
      )
  }
  ```
  ```kotlin
  // GitHubActionSpec.kt
  shouldReturnTest(expected = STAGE_ACTION_DESCRIBE, options = TestOptions(name = "веха: строка вместо выполнения")) {
      makeStageCreate().describe()
  }

  shouldReturnTest(expected = STAGE_ACTION_REPORT, options = TestOptions(name = "веха: строка после выполнения")) {
      makeStageCreate().report()
  }

  shouldReturnTest(expected = false, options = TestOptions(name = "создание вехи не удаляет")) {
      makeStageCreate().isDestructive
  }
  ```
  В `GitHubActionHandlerSpecData.kt`:
  ```kotlin
  const val STAGE_HANDLER_TITLE = "Этап 1"
  const val STAGE_HANDLER_DESCRIPTION = "## Цель\nПилот."
  const val STAGE_HANDLER_DUE = "2026-12-01"
  const val STAGE_HANDLER_URL = "https://github.com/o/r/milestone/1"

  fun makeHandlerStageCreate(): GitHubAction.CreateStage {
      return GitHubAction.CreateStage(
          title = STAGE_HANDLER_TITLE,
          description = STAGE_HANDLER_DESCRIPTION,
          due = null,
      )
  }

  fun makeHandlerStageCreateWithDue(): GitHubAction.CreateStage {
      return GitHubAction.CreateStage(
          title = STAGE_HANDLER_TITLE,
          description = STAGE_HANDLER_DESCRIPTION,
          due = STAGE_HANDLER_DUE,
      )
  }

  fun makeStageCreateArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "POST",
          "repos/{owner}/{repo}/milestones",
          "-f",
          "title=$STAGE_HANDLER_TITLE",
          "-f",
          "description=$STAGE_HANDLER_DESCRIPTION",
          "--jq",
          ".html_url",
      )
  }

  fun makeStageCreateWithDueArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "POST",
          "repos/{owner}/{repo}/milestones",
          "-f",
          "title=$STAGE_HANDLER_TITLE",
          "-f",
          "description=$STAGE_HANDLER_DESCRIPTION",
          "-f",
          "due_on=${STAGE_HANDLER_DUE}T00:00:00Z",
          "--jq",
          ".html_url",
      )
  }
  ```
  В `GitHubActionHandlerSpec.kt` — после последнего `given` (нужен импорт `io.github.nakulov.kotestkit.case` и `io.github.nakulov.kotestkit.withGivens`):
  ```kotlin
  withGivens(
      nameFn = { case -> "создание вехи: ${case.arg1}" },
      case(
          arg1 = "без срока",
          arg2 = makeHandlerStageCreate(),
          arg3 = makeStageCreateArgs(),
      ),
      case(
          arg1 = "со сроком",
          arg2 = makeHandlerStageCreateWithDue(),
          arg3 = makeStageCreateWithDueArgs(),
      ),
  ) { _, action, args ->
      every { gitHub.write(args) } returns STAGE_HANDLER_URL
      `when` {
          val result = handler.perform(action)
          then {
              result shouldBe STAGE_HANDLER_URL
              verifySequence { gitHub.write(args) }
          }
      }
  }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Unresolved reference: CreateStage`. Затем `./gradlew :adapters:test --tests '*GitHubActionHandlerSpec*'` — падает: `Unresolved reference: CreateStage` (`:adapters` собирается против `:core`, где типа ещё нет).
- [x] 3. Минимальный код. В `GitHubAction.kt` после `EditIssueBody`:
  ```kotlin
  /**
   * Создать веху [title] с описанием [description]; [due] — срок `ГГГГ-ММ-ДД`, `null` — без срока. Итог — ссылка на
   * веху: её даёт GitHub только после выполнения.
   */
  data class CreateStage(
      val title: String,
      val description: String,
      val due: String? = null,
  ) : GitHubAction {

      override val isDestructive: Boolean = false

      override fun describe(): String {
          return "создать веху «$title»"
      }

      override fun report(): String {
          return "веха «$title» создана"
      }
  }
  ```
  В `GitHubActionHandler.kt`: константы рядом с `REFS`, замена литерала `"POST"` в `createBranch` на `POST` (литерал теперь встречается дважды — KT-CLASS-3), ветка и функция:
  ```kotlin
  private const val POST = "POST"
  private const val MILESTONES = "$REPOSITORY/milestones"
  private const val JQ = "--jq"
  private const val HTML_URL = ".html_url"
  ```
  ```kotlin
  // perform: к документации «Итог» дописать «ссылка на веху у вехи»; рядом с остальными ветками
  is GitHubAction.CreateStage -> result = createStage(action)
  ```
  ```kotlin
  private fun createStage(action: GitHubAction.CreateStage): String {
      val due = action.due?.let { date -> listOf(FIELD, "due_on=${date}T00:00:00Z") }
          .orEmpty()
      val fields = listOf(
          FIELD,
          "title=${action.title}",
          FIELD,
          "description=${action.description}",
      ) + due
      val create = listOf(
          API,
          METHOD,
          POST,
          MILESTONES,
      )
      return gitHub.write(create + fields + listOf(JQ, HTML_URL))
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` и `./gradlew :adapters:test --tests '*GitHubActionHandlerSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `task commit --message-file <файл>`: тест и код вместе.

### Приёмка
- [x] Что даёт этот PR — проверено: `CreateStage` создаёт `POST …/milestones`, возвращает ссылку; поведение команд не менялось
- [x] Крайние случаи обработаны: срок есть и нет
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: описание этапа проверяет ядро
**Объём:** `scripts/core/…/task/github/StageBody.kt` и спека; `scripts/core/…/task/stage/` — запрос, факты, спеки; ≈ 9 файлов

### Задача 2: `StageBody` переезжает в `:core`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/github/StageBody.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/github/StageBodySpec.kt`, `StageBodySpecData.kt` — по образцу прежних, без `System` и файлов
- Удалить: `scripts/src/main/…/task/github/StageBody.kt`, `scripts/src/test/…/task/github/StageBodySpec.kt`, `StageBodySpecData.kt`

Пока команда `stage` старая, она зовёт `StageBody` из `:core`: пакет `io.github.nakulov.standards.task.github` прежний, `:scripts` зависит от `:core`.

- [x] 1. Падающий тест: `StageBodySpecData.kt` — образцы строками вместо `System.getProperty` и ресурсов; `StageBodySpec.kt` — один `withGivens` вместо трёх одинаковых тестов (KT-KIT-7):
  ```kotlin
  // StageBodySpecData.kt
  package io.github.nakulov.standards.task.github

  const val STAGE_TEMPLATE = "## Цель\n\n## Критерий завершения\n<!-- Проверяемый: «этап завершён, когда …». -->\n\n" +
      "## Не входит\n\n## Эпики и порядок\n"
  const val STAGE_FULL = "## Цель\nНовый проект подключается одной командой.\n\n## Критерий завершения\n" +
      "<!-- Проверяемый: «этап завершён, когда …». -->\nЭтап завершён, когда пилотный проект работает.\n\n" +
      "## Не входит\nНет\n\n## Эпики и порядок\n1. #14\n"
  const val STAGE_PARTIAL = "## Цель\nНовый проект подключается одной командой.\n\n## Критерий завершения\n" +
      "<!-- Проверяемый: «этап завершён, когда …». -->\n\n## Эпики и порядок\n"

  fun makeStagePartialEmpty(): List<String> {
      return listOf(
          "Критерий завершения",
          "Не входит",
          "Эпики и порядок",
      )
  }

  fun makeStageAllSections(): List<String> {
      return listOf(
          "Цель",
          "Критерий завершения",
          "Не входит",
          "Эпики и порядок",
      )
  }
  ```
  ```kotlin
  // StageBodySpec.kt
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class StageBodySpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "описание этапа: ${case.arg1}" },
          case(
              arg1 = "всё заполнено",
              arg2 = STAGE_FULL,
              arg3 = emptyList<String>(),
          ),
          case(
              arg1 = "часть разделов пуста или не написана",
              arg2 = STAGE_PARTIAL,
              arg3 = makeStagePartialEmpty(),
          ),
          case(
              arg1 = "текста нет",
              arg2 = "",
              arg3 = makeStageAllSections(),
          ),
      ) { name, text, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              StageBody.emptySections(template = STAGE_TEMPLATE, text = text)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*StageBodySpec*'` — падает: `Unresolved reference: StageBody` (в `:core` его ещё нет).
- [x] 3. Минимальный код: файл `StageBody.kt` в `:core`, поведение прежнее; приведён к банку — константы наверху файла (KT-CLASS-1), сигнатура одной строкой (KT-FMT-10), цепочки с новой строки (KT-FMT-2):
  ```kotlin
  package io.github.nakulov.standards.task.github

  private const val HEADING = "## "
  private val COMMENT = Regex(pattern = "<!--.*?-->", option = RegexOption.DOT_MATCHES_ALL)
  private val SECTION_START = Regex(pattern = "(?m)^(?=$HEADING)")

  /**
   * Описание этапа по шаблону этапа (`templates/github/stage.md`): веха создаётся только с заполненными разделами.
   * Пустой раздел пишется «Нет»; комментарии `<!-- … -->` за содержание не считаются.
   */
  object StageBody {

      /** Разделы шаблона, которых в тексте нет или они пусты, — в порядке шаблона. */
      fun emptySections(template: String, text: String): List<String> {
          val filled = sections(text).filterValues { content -> content.isNotBlank() }
              .keys
          return sections(template).keys
              .filter { section -> section !in filled }
      }

      private fun sections(text: String): Map<String, String> {
          val parts = COMMENT.replace(input = text, replacement = "")
              .split(SECTION_START)
          return parts.filter { part -> part.startsWith(prefix = HEADING) }
              .associate { part ->
                  val name = part.lineSequence()
                      .first()
                      .removePrefix(prefix = HEADING)
                      .trim()
                  name to part.substringAfter(delimiter = "\n", missingDelimiterValue = "")
              }
      }
  }
  ```
  Старые `StageBody.kt`, `StageBodySpec.kt`, `StageBodySpecData.kt` в `:scripts` удалить (`git rm`).
- [x] 4. Запустить `./gradlew :core:test --tests '*StageBodySpec*'` и `./gradlew :scripts:test --tests '*StageCommandSpec*'` — `BUILD SUCCESSFUL` (старая команда зовёт `StageBody` из `:core`).
- [x] 5. Запустить `./gradlew :core:check :scripts:check` — `BUILD SUCCESSFUL`. Detekt назвал правило в `StageBody*` — исправить по банку, не подавлять.
- [x] 6. Коммит.

### Задача 3: запрос и сбор фактов `stage`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/stage/StageRequest.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/stage/StageRequestSpec.kt`, `StageRequestSpecData.kt`
- Создать (пустой тип нужен для компиляции): `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/stage/StageFacts.kt` — только `data class StageFacts`; решение — задача 4

- [x] 1. Падающий тест:
  ```kotlin
  // StageRequestSpecData.kt
  package io.github.nakulov.standards.task.stage

  const val STAGE_TITLE = "Этап 1"
  const val STAGE_DUE = "2026-12-01"
  const val STAGE_BODY_PATH = "/work/stage.md"
  const val STAGE_TEMPLATE_PATH = "/plugin/templates/github/stage.md"
  const val STAGE_TEMPLATE_TEXT = "## Цель\n\n## Критерий завершения\n"
  const val STAGE_BODY_TEXT = "## Цель\nПилот.\n\n## Критерий завершения\nГотов.\n"

  fun makeStageRequest(): StageRequest {
      return StageRequest(
          title = STAGE_TITLE,
          bodyPath = STAGE_BODY_PATH,
          templatePath = STAGE_TEMPLATE_PATH,
          due = STAGE_DUE,
      )
  }

  fun makeStageTemplateOnlyFacts(): StageFacts {
      return StageFacts(template = STAGE_TEMPLATE_TEXT)
  }

  fun makeStageFilledFacts(): StageFacts {
      return StageFacts(template = STAGE_TEMPLATE_TEXT, body = STAGE_BODY_TEXT)
  }
  ```
  ```kotlin
  // StageRequestSpec.kt
  package io.github.nakulov.standards.task.stage

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class StageRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource>()
      val request = makeStageRequest()

      // Нет шаблона — файл описания не читается: вызов без заглушки уронил бы тест.
      shouldReturnTest(expected = StageFacts(), options = TestOptions(name = "шаблона нет — описание не читается")) {
          every { source.findFileText(STAGE_TEMPLATE_PATH) } returns null
          request.collectStageFacts(source)
      }

      shouldReturnTest(expected = makeStageTemplateOnlyFacts(), options = TestOptions(name = "файла описания нет")) {
          every { source.findFileText(STAGE_TEMPLATE_PATH) } returns STAGE_TEMPLATE_TEXT
          every { source.findFileText(STAGE_BODY_PATH) } returns null
          request.collectStageFacts(source)
      }

      shouldReturnTest(expected = makeStageFilledFacts(), options = TestOptions(name = "шаблон и описание прочитаны")) {
          every { source.findFileText(STAGE_TEMPLATE_PATH) } returns STAGE_TEMPLATE_TEXT
          every { source.findFileText(STAGE_BODY_PATH) } returns STAGE_BODY_TEXT
          request.collectStageFacts(source)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*StageRequestSpec*'` — падает: `Unresolved reference: StageRequest`.
- [x] 3. Минимальный код:
  ```kotlin
  // StageFacts.kt (решение дописывается в задаче 4)
  package io.github.nakulov.standards.task.stage

  /**
   * Факты `task stage create`: [template] — текст шаблона этапа, `null` — шаблона нет; [body] — текст файла описания,
   * `null` — файла нет или шаблона нет (файл тогда не читается).
   */
  data class StageFacts(
      val template: String? = null,
      val body: String? = null,
  )
  ```
  ```kotlin
  // StageRequest.kt
  package io.github.nakulov.standards.task.stage

  import io.github.nakulov.standards.fact.FactSource

  /**
   * Аргументы `task stage create`: [title] — название вехи, [bodyPath] — файл описания, [templatePath] — шаблон
   * этапа плагина, оба — абсолютные пути; [due] — срок `ГГГГ-ММ-ДД`, `null` — без срока.
   */
  data class StageRequest(
      val title: String,
      val bodyPath: String,
      val templatePath: String,
      val due: String? = null,
  )

  /** Факты решения [decideStage]. Шаблона нет — файл описания не читается: решение откажет. */
  fun StageRequest.collectStageFacts(source: FactSource): StageFacts {
      val template = source.findFileText(templatePath) ?: return StageFacts()
      return StageFacts(template = template, body = source.findFileText(bodyPath))
  }
  ```
  Упоминание `[decideStage]` в KDoc до задачи 4 — не ссылка компилятора; детект на KDoc не ругается.
- [x] 4. Запустить `./gradlew :core:test --tests '*StageRequestSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит.

### Задача 4: решение `decideStage`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/stage/StageFacts.kt` — `decideStage`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/stage/StageFactsSpec.kt`, `StageFactsSpecData.kt`

- [x] 1. Падающий тест:
  ```kotlin
  // StageFactsSpecData.kt
  package io.github.nakulov.standards.task.stage

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitHubAction

  const val STAGE_PARTIAL_TEXT = "## Цель\nПилот.\n\n## Критерий завершения\n"
  const val STAGE_DESCRIPTION = "## Цель\nПилот.\n\n## Критерий завершения\nГотов."

  fun makeStagePartialFacts(): StageFacts {
      return StageFacts(template = STAGE_TEMPLATE_TEXT, body = STAGE_PARTIAL_TEXT)
  }

  fun makeStageBlankFacts(): StageFacts {
      return StageFacts(template = STAGE_TEMPLATE_TEXT, body = "")
  }

  fun makeStageRequestWithoutDue(): StageRequest {
      return StageRequest(
          title = STAGE_TITLE,
          bodyPath = STAGE_BODY_PATH,
          templatePath = STAGE_TEMPLATE_PATH,
      )
  }

  fun makeStageNoTemplateRefusal(): Decision.Refused {
      return Decision.Refused(text = "нет шаблона этапа $STAGE_TEMPLATE_PATH — переустановите task")
  }

  fun makeStageNoBodyRefusal(): Decision.Refused {
      return Decision.Refused(text = "нет файла $STAGE_BODY_PATH — сначала запишите описание этапа по шаблону")
  }

  fun makeStageOneEmptyRefusal(): Decision.Refused {
      return Decision.Refused(text = "в описании этапа пусты разделы: «Критерий завершения» — заполните, пустой — «Нет»")
  }

  fun makeStageAllEmptyRefusal(): Decision.Refused {
      return Decision.Refused(
          text = "в описании этапа пусты разделы: «Цель», «Критерий завершения» — заполните, пустой — «Нет»",
      )
  }

  fun makeStageCreateProceed(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              GitHubAction.CreateStage(
                  title = STAGE_TITLE,
                  description = STAGE_DESCRIPTION,
                  due = STAGE_DUE,
              ),
          ),
      )
  }

  fun makeStageCreateWithoutDueProceed(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(GitHubAction.CreateStage(title = STAGE_TITLE, description = STAGE_DESCRIPTION)),
      )
  }
  ```
  ```kotlin
  // StageFactsSpec.kt
  package io.github.nakulov.standards.task.stage

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class StageFactsSpec : BehaviorSpec({
      val request = makeStageRequest()

      withGivens(
          nameFn = { case -> "решение: ${case.arg1}" },
          case(
              arg1 = "нет шаблона",
              arg2 = StageFacts(),
              arg3 = makeStageNoTemplateRefusal(),
          ),
          case(
              arg1 = "нет файла описания",
              arg2 = makeStageTemplateOnlyFacts(),
              arg3 = makeStageNoBodyRefusal(),
          ),
          case(
              arg1 = "пуст один раздел",
              arg2 = makeStagePartialFacts(),
              arg3 = makeStageOneEmptyRefusal(),
          ),
          case(
              arg1 = "пусты все разделы",
              arg2 = makeStageBlankFacts(),
              arg3 = makeStageAllEmptyRefusal(),
          ),
          case(
              arg1 = "всё заполнено — веха со сроком",
              arg2 = makeStageFilledFacts(),
              arg3 = makeStageCreateProceed(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideStage(request)
          }
      }

      shouldReturnTest(expected = makeStageCreateWithoutDueProceed(), options = TestOptions(name = "срока нет")) {
          makeStageFilledFacts().decideStage(makeStageRequestWithoutDue())
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*StageFactsSpec*'` — падает: `Unresolved reference: decideStage`.
- [x] 3. Минимальный код — в `StageFacts.kt` (импорты `Decision`, `GitHubAction`, `Rules`, `StageBody`):
  ```kotlin
  /**
   * Решение `task stage create`. Отказ: нет шаблона этапа, нет файла описания, в описании пусты разделы шаблона.
   * Иначе — одно действие: создать веху.
   */
  fun StageFacts.decideStage(request: StageRequest): Decision {
      val refusal = Rules.findFirstRefusal(
          { findMissingTemplateRefusal(request) },
          { findMissingBodyRefusal(request) },
          { findEmptySectionsRefusal() },
      )
      if (refusal != null) return refusal
      // Отказы выше вернулись без шаблона и без файла: здесь оба есть.
      val create = GitHubAction.CreateStage(
          title = request.title,
          description = checkNotNull(body).trim(),
          due = request.due,
      )
      return Decision.Proceed(actions = listOf(element = create))
  }

  private fun StageFacts.findMissingTemplateRefusal(request: StageRequest): Decision.Refused? {
      if (template != null) return null
      return Decision.Refused(text = "нет шаблона этапа ${request.templatePath} — переустановите task")
  }

  private fun StageFacts.findMissingBodyRefusal(request: StageRequest): Decision.Refused? {
      if (body != null) return null
      return Decision.Refused(text = "нет файла ${request.bodyPath} — сначала запишите описание этапа по шаблону")
  }

  private fun StageFacts.findEmptySectionsRefusal(): Decision.Refused? {
      val empty = StageBody.emptySections(template = checkNotNull(template), text = checkNotNull(body))
      if (empty.isEmpty()) return null
      val names = empty.joinToString(separator = ", ") { section -> "«$section»" }
      return Decision.Refused(text = "в описании этапа пусты разделы: $names — заполните, пустой — «Нет»")
  }
  ```
  Импорт `io.github.nakulov.standards.task.github.StageBody`.
- [x] 4. Запустить `./gradlew :core:test --tests '*StageFactsSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог 100).
- [x] 6. Коммит.

### Приёмка
- [x] Что даёт этот PR — проверено: ядро умеет проверить описание этапа и выдать `CreateStage`; команда `stage` по-прежнему старая и работает
- [x] Крайние случаи обработаны: нет шаблона, нет файла, пустые разделы (один и все), срока нет
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 3: команда `task stage` по схеме ядра
**Объём:** `scripts/app/…/cli/StageCommand.kt`, `StageCreateCommand.kt`, спека и данные; проводка `CliModule`, новый `WorkflowCliModule`, `TaskComponent`, `LegacyCliModule`, `ToolCommandModule`; спека графа; `docs/commands/stage.md`; ≈ 11 файлов

### Задача 5: Clikt-команда `stage create`, проводка и документ
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/StageCommand.kt`, `StageCreateCommand.kt`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/StageCommandSpec.kt`, `StageCommandSpecData.kt`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/WorkflowCliModule.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt:78-82`, `TaskComponent.kt:11`, `LegacyCliModule.kt:13-16`, `ToolCommandModule.kt:17-31`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt:34-44`, `WorkspaceComponentSpecData.kt:8,27-32`
- Изменить: `docs/commands/stage.md`
- Удалить: `scripts/src/main/…/command/StageCommand.kt`, `scripts/src/test/…/command/StageCommandSpec.kt`, `StageCommandSpecData.kt`, `scripts/src/test/resources/stage/`

Подкоманда `create` — `internal` класс, его ветки проходят через спеку корня `stage` (KT-CLASS-6); отдельной спеки у него нет.

- [x] 1. Падающий тест:
  ```kotlin
  // StageCommandSpecData.kt
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.action.GitHubAction

  const val STAGE_COMMAND_TITLE = "Этап 1"
  const val STAGE_COMMAND_DUE = "2026-12-01"
  const val STAGE_COMMAND_BAD_DUE = "1 декабря"
  const val STAGE_COMMAND_EXTRA = "x"
  const val STAGE_COMMAND_BODY_FILE = "stage.md"
  const val STAGE_COMMAND_BODY_PATH = "$COMMAND_DIRECTORY/$STAGE_COMMAND_BODY_FILE"
  const val STAGE_COMMAND_TEMPLATE_PATH = "$COMMAND_DIRECTORY/templates/github/stage.md"
  const val STAGE_COMMAND_TEMPLATE = "## Цель\n\n## Критерий завершения\n"
  const val STAGE_COMMAND_FILLED = "## Цель\nПилот.\n\n## Критерий завершения\nГотов.\n"
  const val STAGE_COMMAND_EMPTY = "## Цель\nПилот.\n\n## Критерий завершения\n"
  const val STAGE_COMMAND_URL = "https://github.com/o/r/milestone/1"
  const val STAGE_COMMAND_REPORT = "веха «Этап 1» создана"
  const val STAGE_COMMAND_REFUSAL =
      "в описании этапа пусты разделы: «Критерий завершения» — заполните, пустой — «Нет»"

  fun makeStageCreateArgs(): List<String> {
      return listOf(
          "create",
          "--title",
          STAGE_COMMAND_TITLE,
          "--body-file",
          STAGE_COMMAND_BODY_FILE,
          "--due",
          STAGE_COMMAND_DUE,
      )
  }

  fun makeStageCommandAction(): GitHubAction.CreateStage {
      return GitHubAction.CreateStage(
          title = STAGE_COMMAND_TITLE,
          description = "## Цель\nПилот.\n\n## Критерий завершения\nГотов.",
          due = STAGE_COMMAND_DUE,
      )
  }

  fun makeNoSubcommandStageArgs(): List<String> {
      return listOf(
          "--title",
          STAGE_COMMAND_TITLE,
          "--body-file",
          STAGE_COMMAND_BODY_FILE,
      )
  }

  fun makeUnknownSubcommandStageArgs(): List<String> {
      return listOf(
          "list",
          "--title",
          STAGE_COMMAND_TITLE,
          "--body-file",
          STAGE_COMMAND_BODY_FILE,
      )
  }

  fun makeNoTitleStageArgs(): List<String> {
      return listOf(
          "create",
          "--body-file",
          STAGE_COMMAND_BODY_FILE,
      )
  }

  fun makeNoBodyStageArgs(): List<String> {
      return listOf(
          "create",
          "--title",
          STAGE_COMMAND_TITLE,
      )
  }

  fun makeBadDueStageArgs(): List<String> {
      return listOf(
          "create",
          "--title",
          STAGE_COMMAND_TITLE,
          "--body-file",
          STAGE_COMMAND_BODY_FILE,
          "--due",
          STAGE_COMMAND_BAD_DUE,
      )
  }

  fun makeExtraStageArgs(): List<String> {
      return listOf(
          "create",
          "--title",
          STAGE_COMMAND_TITLE,
          "--body-file",
          STAGE_COMMAND_BODY_FILE,
          STAGE_COMMAND_EXTRA,
      )
  }
  ```
  ```kotlin
  // StageCommandSpec.kt
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.ProgramResult
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.context
  import com.github.ajalt.clikt.core.obj
  import com.github.ajalt.clikt.core.parse
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldThrowTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceComponent
  import io.github.nakulov.standards.task.graph.makeLaunch
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class StageCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      val source = mockk<FactSource> {
          every { findFileText(STAGE_COMMAND_TEMPLATE_PATH) } returns STAGE_COMMAND_TEMPLATE
          every { findFileText(STAGE_COMMAND_BODY_PATH) } returns STAGE_COMMAND_FILLED
      }
      val executor = mockk<ActionExecutor>()
      val console = mockk<Console>(relaxUnitFun = true)
      val workspace = mockk<WorkspaceComponent> {
          every { getFactSource() } returns source
          every { getActionExecutor() } returns executor
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      // pluginRoot = папка -C: путь шаблона в факты идёт /work/templates/github/stage.md.
      val command = StageCommand(
          component,
          console,
          makeLaunch(directory),
      )
      command.context { obj = directory }

      given(name = "описание заполнено: веха создана, ссылка напечатана") {
          every { executor.perform(makeStageCommandAction()) } returns STAGE_COMMAND_URL
          `when` {
              command.parse(makeStageCreateArgs())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.findFileText(STAGE_COMMAND_TEMPLATE_PATH)
                      source.findFileText(STAGE_COMMAND_BODY_PATH)
                      workspace.getActionExecutor()
                      executor.perform(makeStageCommandAction())
                      console.line(STAGE_COMMAND_REPORT)
                      console.line(STAGE_COMMAND_URL)
                  }
              }
          }
      }

      given(name = "пустой раздел: отказ, код 1") {
          every { source.findFileText(STAGE_COMMAND_BODY_PATH) } returns STAGE_COMMAND_EMPTY
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(makeStageCreateArgs())
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.findFileText(STAGE_COMMAND_TEMPLATE_PATH)
                      source.findFileText(STAGE_COMMAND_BODY_PATH)
                      workspace.getActionExecutor()
                      console.error(STAGE_COMMAND_REFUSAL)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы stage: ${case.arg1}" },
          case(arg1 = makeNoSubcommandStageArgs()),
          case(arg1 = makeUnknownSubcommandStageArgs()),
          case(arg1 = makeNoTitleStageArgs()),
          case(arg1 = makeNoBodyStageArgs()),
          case(arg1 = makeBadDueStageArgs()),
          case(arg1 = makeExtraStageArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }
  })
  ```
  Порядок в `verifySequence` — как в `run()` ниже: факты собираются до того, как граф отдаёт исполнитель.
- [x] 2. Запустить `./gradlew :app:test --tests '*StageCommandSpec*'` — падает: `Unresolved reference: StageCommand`.
- [x] 3. Минимальный код.
  ```kotlin
  // StageCommand.kt
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.subcommands
  import io.github.nakulov.standards.task.graph.TaskComponent

  private const val STAGE_HELP = "create --title «…» --body-file <файл> [--due ГГГГ-ММ-ДД] — веха этапа по шаблону"

  /** `stage`: у этапа одна подкоманда — [StageCreateCommand]; весь разбор и вызов ядра — в ней. */
  class StageCommand(
      component: TaskComponent,
      console: Console,
      launch: Launch,
  ) : CoreCliktCommand(name = "stage") {

      init {
          subcommands(
              StageCreateCommand(
                  component,
                  console,
                  launch,
              ),
          )
      }

      override fun help(context: Context): String {
          return STAGE_HELP
      }

      override fun run() {
          // Корень только отдаёт управление подкоманде: папка -C уже в контексте.
      }
  }
  ```
  ```kotlin
  // StageCreateCommand.kt
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.options.option
  import com.github.ajalt.clikt.parameters.options.required
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.stage.StageRequest
  import io.github.nakulov.standards.task.stage.collectStageFacts
  import io.github.nakulov.standards.task.stage.decideStage
  import java.nio.file.Path

  private const val CREATE_HELP = "создать веху этапа по шаблону этапа плагина"
  private const val STAGE_TEMPLATE = "templates/github/stage.md"
  private val DATE = Regex(pattern = "[0-9]{4}-[0-9]{2}-[0-9]{2}")

  /**
   * `stage create --title «…» --body-file <файл> [--due ГГГГ-ММ-ДД]`: веха с описанием по шаблону этапа. Файл
   * описания — от папки `-C`, шаблон — от корня плагина. Неверные аргументы — ошибка Clikt (код 2); решение — в ядре,
   * выполнение — [runDecision].
   */
  internal class StageCreateCommand(
      private val component: TaskComponent,
      private val console: Console,
      private val launch: Launch,
  ) : CoreCliktCommand(name = "create") {

      private val directory: Path by requireObject()
      private val title: String by option(
          "--title",
          metavar = "«…»",
          help = "название вехи",
      ).required()
      private val bodyFile: String by option(
          "--body-file",
          metavar = "<файл>",
          help = "описание этапа по шаблону этапа",
      ).required()
      private val due: String? by option(
          "--due",
          metavar = "ГГГГ-ММ-ДД",
          help = "срок вехи; без опции срока нет",
      )

      override fun help(context: Context): String {
          return CREATE_HELP
      }

      override fun run() {
          val date = due
          if (date != null && !DATE.matches(input = date)) {
              throw UsageError(message = "срок «$date» — в формате ГГГГ-ММ-ДД")
          }
          val request = StageRequest(
              title = title,
              bodyPath = directory.resolve(bodyFile)
                  .toString(),
              templatePath = launch.pluginRoot.resolve(STAGE_TEMPLATE)
                  .toString(),
              due = date,
          )
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = request.collectStageFacts(workspace.getFactSource())
              .decideStage(request)
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }
  }
  ```
  Предел detekt `TooManyFunctions` — 11 функций в объекте, а с `provideStage` в `CliModule` их стало бы 12. Поэтому новый `WorkflowCliModule.kt` (пакет `graph`, `@Module object`, KDoc «Подкоманды рабочего цикла задачи: от старта до слияния») получает провайдеры `provideCommit`, `provideDone`, `provideFinal`, `providePr`, `provideStart` — перенос из `CliModule` как есть, вместе с импортами `CommitCommand`, `DoneCommand`, `FinalCommand`, `PrCommand`, `StartCommand`, `Console`; из `CliModule` они и ставшие лишними импорты удаляются. `TaskComponent.kt:11` — `@Component(modules = [LaunchModule::class, CliModule::class, WorkflowCliModule::class, LegacyCliModule::class])`.
  `CliModule.kt` — после `providePlan`:
  ```kotlin
  @Provides
  @IntoSet
  fun provideStage(
      component: TaskComponent,
      console: Console,
      launch: Launch,
  ): CoreCliktCommand {
      return StageCommand(
          component,
          console,
          launch,
      )
  }
  ```
  (импорт `StageCommand`). `LegacyCliModule.kt` — удалить строку `"stage" to …` из `LEGACY_USAGES`. `ToolCommandModule.kt` — удалить `STAGE_TEMPLATE`, `provideStage` и ставшие лишними импорты (`StageCommand`, `GitHub`, `Launch` остаётся для `provideUpdate`). Старые `StageCommand`, спеки и ресурсы `stage/` в `:scripts` — `git rm`. `WorkspaceComponentSpecData.kt` — удалить `STAGE_COMMAND`, оставить в `makeLegacyCommandNames()` только `UPDATE_COMMAND`; `WorkspaceComponentSpec.kt:34-44` — `withGivens` из двух случаев заменить:
  ```kotlin
  shouldReturnTest(
      expected = LEGACY_USAGES.getValue(UPDATE_COMMAND),
      options = TestOptions(name = "справка прежней команды: update"),
  ) {
      workspace.getCommands()
          .getValue(UPDATE_COMMAND)
          .usage
  }
  ```
  (импорты `case`, `withGivens` убрать, если больше не нужны).
  `docs/commands/stage.md` — разделы «Что проверяет» и «Отказы»:
  ```markdown
  ## Что проверяет
  1. Первый аргумент — `create`; `--title` и `--body-file` заданы. Иначе ошибка разбора (код 2) со строкой использования.
  2. `--due`, если задан, — в формате `ГГГГ-ММ-ДД`. Иначе ошибка разбора (код 2).
  3. Шаблон этапа есть в установке `task`, файл `--body-file` читается. Иначе отказ (код 1).
  4. В описании нет пустых разделов шаблона этапа.

  Команда печатает «веха «<название>» создана» и ссылку на веху.

  ## Отказы
  Код выхода 1. Текст — как печатает `task`, с подстановками `<путь>`, `<разделы>`.

  | Текст | Причина | Что делать |
  |-------|---------|------------|
  | `нет шаблона этапа <путь> — переустановите task` | в установке `task` нет `templates/github/stage.md` | `task update` |
  | `нет файла <путь> — сначала запишите описание этапа по шаблону` | файла `--body-file` нет | записать описание по шаблону этапа |
  | `в описании этапа пусты разделы: <разделы> — заполните, пустой — «Нет»` | в файле `--body-file` есть пустые разделы шаблона | заполнить; пустой раздел — «Нет» |
  ```
  Там же в разделе «Когда звать» (строка 8) заменить «печатает «этап «<название>»: <ссылка>»» на «печатает «веха «<название>» создана» и ссылку на веху».
  Перед правкой проверить, что потребителей прежней строки «этап «…»: ссылка» нет: `grep -rn 'этап «' skills agents hooks docs templates` — найдено только в `docs/commands/stage.md` (строка 8 «Когда звать»).
- [x] 4. Запустить `./gradlew :app:test --tests '*StageCommandSpec*'` и `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :app:check :scripts:check` — `BUILD SUCCESSFUL` (порог `:app` — 74; упал — добавить случай, не снижать).
- [x] 6. Коммит.

### Приёмка
- [x] Что даёт этот PR — проверено: `task stage create …` идёт через ядро; в `task --help` строка `stage` есть, `./gradlew :app:test --tests '*TaskComponentSpec*'` (сверка справки с настоящим графом, `TASK_HELP`) зелёный
- [x] Крайние случаи обработаны: срок, нет шаблона, нет файла, пустые разделы
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 4: токен task лежит в `:adapters`
**Объём:** `scripts/adapters/…/install/GitHubToken.kt`, спека и данные; `ToolCommandModule.kt`; старые `UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt` в `:scripts`; ≈ 6 файлов

Поведение не меняется: класс переезжает, конструктор принимает `Launch`, чтобы Dagger создавал его сам (ARCHITECTURE.md, «Правила»). Старая команда `update` и её спека живут в `:scripts` до PR 8 и берут класс из `:adapters`; данные её спеки (`makeHomeWithGradleKey`, `GRADLE_TOKEN`) остаются в `:scripts` копией — тесты `:adapters` их не видят. Копии удаляются вместе со старой спекой в PR 8.

### Задача 6: `GitHubToken` переезжает в `:adapters`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/install/GitHubToken.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/install/GitHubTokenSpec.kt`, `GitHubTokenSpecData.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/ToolCommandModule.kt:33-46`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/UpdateCommandSpec.kt:32`, `UpdateCommandSpecData.kt` — токен от `Launch`
- Удалить: `scripts/src/main/…/install/GitHubToken.kt`, `scripts/src/test/…/install/GitHubTokenSpec.kt`; `GitHubTokenSpecData.kt` в `:scripts` остаётся копией до PR 8

- [x] 1. Падающий тест: `git mv` `GitHubTokenSpec.kt` из `scripts/src/test/…/install/` в `scripts/adapters/src/test/…/install/`; `GitHubTokenSpecData.kt` — копия (`cp`), оригинал остаётся в `:scripts`. Копия в `:adapters` зависит от `HOME` из `TaskInstallationSpecData.kt` (его переносит PR 5) — в ней `HOME` объявить самой (`const val HOME = "/home/u"`), а в PR 5 убрать этот дубль из копии `TaskInstallationSpecData.kt` в `:adapters`. Заменить создание токена на `Launch`:
  ```kotlin
  // GitHubTokenSpecData.kt — добавить
  fun makeTokenLaunch(home: Path): Launch {
      return Launch(
          directory = home,
          debug = false,
          home = home,
          path = "",
          tempDirectory = home,
          pluginRoot = home,
      )
  }
  ```
  В `GitHubTokenSpec.kt`: `GitHubToken(homeSupplier(), shell).find()` → `GitHubToken(makeTokenLaunch(homeSupplier()), shell).find()`; `GitHubToken(makeHome(fileSystem), shell).find()` → `GitHubToken(makeTokenLaunch(makeHome(fileSystem)), shell).find()`. Импорт `io.github.nakulov.standards.task.cli.Launch` в данные.
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubTokenSpec*'` — падает: `Unresolved reference: GitHubToken` (в `:adapters` его ещё нет).
- [x] 3. Минимальный код: `git mv` `GitHubToken.kt` в `scripts/adapters/src/main/…/install/`; конструктор:
  ```kotlin
  class GitHubToken
  @Inject constructor(
      private val launch: Launch,
      private val shell: Shell,
  ) {
  ```
  В `findGradleKey()`: `val properties = launch.home.resolve(GRADLE_PROPERTIES)`; импорты `io.github.nakulov.standards.task.cli.Launch`, `jakarta.inject.Inject`; параметр `home` убрать. Старый `provideUpdate` в `ToolCommandModule.kt` — `GitHubToken(launch, shell)` вместо `GitHubToken(launch.home, shell)`.
  Старая `UpdateCommandSpec.kt:32`: `token = GitHubToken(home, mockk<Shell>())` → `token = GitHubToken(makeUpdateLaunch(home), mockk<Shell>())`. В `UpdateCommandSpecData.kt` добавить (импорты `io.github.nakulov.standards.task.cli.Launch`, `java.nio.file.Path`; `Launch` — из `:core`, `:scripts` на него зависит):
  ```kotlin
  fun makeUpdateLaunch(home: Path): Launch {
      return Launch(
          directory = home,
          debug = false,
          home = home,
          path = "",
          tempDirectory = home,
          pluginRoot = home,
      )
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubTokenSpec*'` и `./gradlew :scripts:test --tests '*UpdateCommandSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:compileKotlin` — `BUILD SUCCESSFUL`. Detekt назвал правило в перенесённых файлах — исправить по банку; файла бейзлайна у `:adapters` нет.
- [x] 6. Коммит.

### Приёмка
- [x] Что даёт этот PR — проверено: `GitHubToken` в `:adapters`, `task update` работает как раньше (`./gradlew :scripts:test --tests '*UpdateCommandSpec*'`)
- [x] Крайние случаи обработаны: те же, что в перенесённой спеке (ключ в `gradle.properties`, `gh auth token`, пустой токен)
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 5: установка task лежит в `:adapters`
**Объём:** `scripts/adapters/…/install/TaskInstallation.kt`, спека, данные, два ресурса; `ToolCommandModule.kt`; старая `UpdateCommandSpec.kt` в `:scripts`; ≈ 7 файлов

Поведение не меняется. Данные и два `.zip` остаются в `:scripts` копией до PR 8 — их читает старая `UpdateCommandSpec` (`makeInstallFileSystem`, `makeArchive`, `makeOldInstallation`, `makeCurrentInstallation`).

### Задача 7: `TaskInstallation` переезжает в `:adapters`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/install/TaskInstallation.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/install/TaskInstallationSpec.kt`, `TaskInstallationSpecData.kt`; ресурсы `scripts/adapters/src/test/resources/install/task-1.0.2.zip`, `task-broken.zip`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/ToolCommandModule.kt:33-46`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/UpdateCommandSpec.kt:24` — установка от `Launch`
- Удалить: `scripts/src/main/…/install/TaskInstallation.kt`, `scripts/src/test/…/install/TaskInstallationSpec.kt`; `TaskInstallationSpecData.kt` и ресурсы `scripts/src/test/resources/install/` в `:scripts` остаются копией до PR 8

- [x] 1. Падающий тест: `git mv` `TaskInstallationSpec.kt`; `TaskInstallationSpecData.kt` и два `.zip` (`scripts/src/test/resources/install/`) — копии (`cp`), оригиналы остаются в `:scripts`. В копии `TaskInstallationSpecData.kt` в `:adapters` убрать `const val HOME` (он в `GitHubTokenSpecData.kt` из PR 4, тот же пакет) и добавить:
  ```kotlin
  fun makeInstallLaunch(fileSystem: FileSystem): Launch {
      val home = fileSystem.getPath(HOME)
      return makeTokenLaunch(home)
  }
  ```
  В `TaskInstallationSpec.kt:20`: `val installation = TaskInstallation(directory)` → `val installation = TaskInstallation(makeInstallLaunch(fileSystem))` (`INSTALL_DIRECTORY = "$HOME/.local/share/engineering-standards/task"` совпадает с `launch.home` + `TaskInstallation.DIRECTORY`).
- [x] 2. Запустить `./gradlew :adapters:test --tests '*TaskInstallationSpec*'` — падает: `Unresolved reference: TaskInstallation`.
- [x] 3. Минимальный код: `git mv` `TaskInstallation.kt` в `:adapters`; конструктор и папка:
  ```kotlin
  class TaskInstallation
  @Inject constructor(
      launch: Launch,
  ) {

      companion object {

          // Папка установки от домашней папки; ссылка ~/.local/bin/task ведёт в её bin/task.
          const val DIRECTORY = ".local/share/engineering-standards/task"
      }

      private val directory: Path = launch.home.resolve(DIRECTORY)
  ```
  Импорты `Launch`, `jakarta.inject.Inject`. Старый `provideUpdate` в `ToolCommandModule.kt`: `TaskInstallation(launch)` вместо `TaskInstallation(launch.home.resolve(TaskInstallation.DIRECTORY))`.
  Старая `UpdateCommandSpec.kt:24`: `val installation = TaskInstallation(home.resolve(TaskInstallation.DIRECTORY))` → `val installation = TaskInstallation(makeUpdateLaunch(home))` (`makeUpdateLaunch` — из PR 4).
- [x] 4. Запустить `./gradlew :adapters:test --tests '*TaskInstallationSpec*'` и `./gradlew :scripts:test` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :adapters:check :app:check :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит.

### Приёмка
- [x] Что даёт этот PR — проверено: `TaskInstallation` в `:adapters`, `task update` работает как раньше (`./gradlew :scripts:test --tests '*UpdateCommandSpec*'`)
- [x] Крайние случаи обработаны: те же, что в перенесённой спеке (первая установка, замена, битый архив, пустой архив)
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 6: версии task читаются из GitHub Packages
**Объём:** `scripts/core/…/task/update/UpdateFacts.kt`, `fact/ReleaseFactSource.kt`, `FactSource.kt`; `scripts/adapters/…/fact/PackageReleaseFacts.kt`, `AdapterFactSource.kt`, спеки и данные; ≈ 8 файлов

### Задача 8: факты версий — порт, адаптер, проводка
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/update/UpdateFacts.kt`, `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/ReleaseFactSource.kt`, `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/update/UpdateFactsSpec.kt`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:8-15`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/PackageReleaseFacts.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/PackageReleaseFactsSpec.kt`, `PackageReleaseFactsSpecData.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositoryFacts.kt`, `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositoryFactsSpec.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:14-29`, `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt`

Всё одним коммитом: порт в `FactSource` без реализации в `AdapterFactSource` не собирает `:adapters`.

- [x] 1. Падающий тест:
  ```kotlin
  // PackageReleaseFactsSpecData.kt
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.task.update.UpdateFacts

  const val RELEASE_TOKEN = "ghp_release"
  const val RELEASE_INSTALLED = "1.0.5"
  const val RELEASE_METADATA_URL =
      "https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task/maven-metadata.xml"
  const val NO_RELEASES_MESSAGE = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"

  fun makeReleaseMetadata(): ByteArray {
      val xml = "<metadata><versioning><versions>" +
          "<version>1.0.9</version><version>1.0.10</version><version>1.0.5</version>" +
          "</versions></versioning></metadata>"
      return xml.toByteArray()
  }

  fun makeEmptyReleaseMetadata(): ByteArray {
      val xml = "<metadata><versioning><versions></versions></versioning></metadata>"
      return xml.toByteArray()
  }

  fun makeInstalledUpdateFacts(): UpdateFacts {
      return UpdateFacts(
          installed = RELEASE_INSTALLED,
          versions = listOf(
              "1.0.9",
              "1.0.10",
              "1.0.5",
          ),
      )
  }

  fun makeNotInstalledUpdateFacts(): UpdateFacts {
      return UpdateFacts(
          installed = null,
          versions = listOf(
              "1.0.9",
              "1.0.10",
              "1.0.5",
          ),
      )
  }
  ```
  ```kotlin
  // PackageReleaseFactsSpec.kt
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.install.Download
  import io.github.nakulov.standards.task.install.GitHubToken
  import io.github.nakulov.standards.task.install.TaskInstallation
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class PackageReleaseFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val token = mockk<GitHubToken> {
          every { find() } returns RELEASE_TOKEN
      }
      val download = mockk<Download>()
      val installation = mockk<TaskInstallation>()
      val facts = PackageReleaseFacts(
          token,
          download,
          installation,
      )

      shouldReturnTest(expected = makeInstalledUpdateFacts(), options = TestOptions(name = "версии и установленная")) {
          every { download.read(url = RELEASE_METADATA_URL, token = RELEASE_TOKEN) } returns makeReleaseMetadata()
          every { installation.readVersion() } returns RELEASE_INSTALLED
          facts.getUpdateFacts()
      }

      shouldReturnTest(expected = makeNotInstalledUpdateFacts(), options = TestOptions(name = "task не установлен")) {
          every { download.read(url = RELEASE_METADATA_URL, token = RELEASE_TOKEN) } returns makeReleaseMetadata()
          every { installation.readVersion() } returns null
          facts.getUpdateFacts()
      }

      shouldThrowWithMessageTest<TaskError.Failure>(
          NO_RELEASES_MESSAGE,
          options = TestOptions(name = "метаданных нет"),
      ) {
          every { download.read(url = RELEASE_METADATA_URL, token = RELEASE_TOKEN) } returns null
          facts.getUpdateFacts()
      }

      shouldThrowWithMessageTest<TaskError.Failure>(
          NO_RELEASES_MESSAGE,
          options = TestOptions(name = "версий нет"),
      ) {
          every { download.read(url = RELEASE_METADATA_URL, token = RELEASE_TOKEN) } returns makeEmptyReleaseMetadata()
          facts.getUpdateFacts()
      }
  })
  ```
  `AdapterFactSourceSpec.kt`: в `val source = AdapterFactSource(…)` добавить `release = release`; перед ним —
  ```kotlin
  val release = mockk<PackageReleaseFacts> {
      every { getUpdateFacts() } returns makeInstalledUpdateFacts()
  }
  ```
  и в конец спеки —
  ```kotlin
  shouldReturnTest(expected = makeInstalledUpdateFacts()) {
      source.getUpdateFacts()
  }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*PackageReleaseFactsSpec*'` — падает: `Unresolved reference: PackageReleaseFacts`.
- [x] 3. Минимальный код.
  ```kotlin
  // core: task/update/UpdateFacts.kt (решение — задача 10)
  package io.github.nakulov.standards.task.update

  /**
   * Факты `task update`: [installed] — установленная версия, `null` — task не установлен; [versions] — версии,
   * опубликованные в GitHub Packages, не пуст: без версий адаптер фактов бросает сбой.
   */
  data class UpdateFacts(
      val installed: String?,
      val versions: List<String>,
  )
  ```
  ```kotlin
  // core: fact/ReleaseFactSource.kt
  package io.github.nakulov.standards.fact

  import io.github.nakulov.standards.task.update.UpdateFacts

  /** Факты версий task для решения `update`: установленная и опубликованные; только чтение, реализация — `:adapters`. */
  interface ReleaseFactSource {

      fun getUpdateFacts(): UpdateFacts
  }
  ```
  ```kotlin
  // core test: task/update/UpdateFactsSpec.kt (покрытие `:core` 100%; решение — задача 10 добавит свои тесты)
  package io.github.nakulov.standards.task.update

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  private const val INSTALLED = "1.0.5"
  private const val FIRST = "1.0.9"
  private const val SECOND = "1.0.10"

  class UpdateFactsSpec : BehaviorSpec({
      shouldReturnTest(expected = INSTALLED, options = TestOptions(name = "установленная версия")) {
          UpdateFacts(installed = INSTALLED, versions = listOf(FIRST)).installed
      }

      shouldReturnTest(expected = null, options = TestOptions(name = "task не установлен")) {
          UpdateFacts(installed = null, versions = listOf(FIRST)).installed
      }

      shouldReturnTest(
          expected = UpdateFacts(installed = INSTALLED, versions = listOf(FIRST, SECOND)),
          options = TestOptions(name = "copy заменяет версии"),
      ) {
          UpdateFacts(installed = INSTALLED, versions = listOf(FIRST)).copy(versions = listOf(FIRST, SECOND))
      }
  })
  ```
  В `FactSource.kt` — `ReleaseFactSource` после `BoardSetupFactSource` (запятая у предыдущей строки):
  ```kotlin
      BoardSetupFactSource,
      ReleaseFactSource
  ```
  ```kotlin
  // adapters: task/fact/PackageReleaseFacts.kt
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.ReleaseFactSource
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.install.Download
  import io.github.nakulov.standards.task.install.GitHubToken
  import io.github.nakulov.standards.task.install.TaskInstallation
  import io.github.nakulov.standards.task.update.UpdateFacts
  import jakarta.inject.Inject

  private const val REPOSITORY = "https://maven.pkg.github.com/Nakulov/engineering-standards"
  private const val NO_RELEASES = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"
  private val VERSION_TAG = Regex(pattern = "<version>([^<]+)</version>")

  /**
   * Версии task: опубликованные — из `maven-metadata.xml` GitHub Packages с токеном [GitHubToken], установленная — из
   * [TaskInstallation]. Нет токена, ответа или ни одной версии — сбой: решать по неполным фактам нельзя.
   */
  class PackageReleaseFacts
  @Inject constructor(
      private val token: GitHubToken,
      private val download: Download,
      private val installation: TaskInstallation,
  ) : ReleaseFactSource {

      companion object {

          const val PACKAGES = "$REPOSITORY/io/github/nakulov/standards/task"
      }

      override fun getUpdateFacts(): UpdateFacts {
          val key = token.find()
          val metadata = download.read(url = "$PACKAGES/maven-metadata.xml", token = key)
              ?: throw TaskError.Failure(message = NO_RELEASES)
          val versions = VERSION_TAG.findAll(metadata.decodeToString())
              .map { match -> match.groupValues[1] }
              .toList()
          if (versions.isEmpty()) throw TaskError.Failure(message = NO_RELEASES)
          return UpdateFacts(installed = installation.readVersion(), versions = versions)
      }
  }
  ```
  Ещё один параметр сверх шести упёрся бы в `LongParameterList`, поэтому зависимости настройки репозитория группирует новый адаптер:
  ```kotlin
  // adapters: task/fact/RepositoryFacts.kt
  /** Факты о настройке репозитория: начальная ветка, установка, доска. */
  class RepositoryFacts
  @Inject constructor(
      initialBranch: RepositoryBranchFacts,
      setup: SetupFacts,
  ) : InitialBranchFactSource by initialBranch,
      RepositorySetupFactSource by setup,
      BoardSetupFactSource by setup
  ```
  `AdapterFactSource.kt` — параметры `repository: RepositoryFacts` (вместо `initialBranch` и `setup`) и `release: PackageReleaseFacts`; `InitialBranchFactSource`, `RepositorySetupFactSource`, `BoardSetupFactSource` — `by repository`, плюс `ReleaseFactSource by release` (импорт `ReleaseFactSource`). `AdapterFactSourceSpec` мокает `RepositoryFacts` вместо `RepositoryBranchFacts` и `SetupFacts`; `RepositoryFactsSpec` проверяет делегирование четырёх методов. `PortModule` и Dagger-проводка не меняются: `RepositoryFacts` строится через `@Inject`.
- [x] 4. Запустить `./gradlew :adapters:test --tests '*PackageReleaseFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:compileKotlin` — `BUILD SUCCESSFUL`. `:app` собирается: Dagger находит `RepositoryFacts` и `PackageReleaseFacts` через `@Inject`.
- [x] 6. Коммит.

### Приёмка
- [x] Что даёт этот PR — проверено: `FactSource.getUpdateFacts()` отдаёт установленную версию и список версий; команда `update` по-прежнему старая
- [x] Крайние случаи обработаны: task не установлен, нет метаданных, нет ни одной версии
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 7: архив task ставится действием
**Объём:** `scripts/core/…/action/ReleaseAction.kt`, спека и данные; `scripts/adapters/…/action/ReleaseActionHandler.kt`, `AdapterActionExecutor.kt`, спеки и данные; ≈ 8 файлов

### Задача 9: действие `InstallRelease`, обработчик, исполнитель
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/ReleaseAction.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/ReleaseActionSpec.kt`, `ReleaseActionSpecData.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/ReleaseActionHandler.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/ReleaseActionHandlerSpec.kt`, `ReleaseActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:17-47`, `…/test/…/action/AdapterActionExecutorSpec.kt:18-32`, `AdapterActionExecutorSpecData.kt`

Одним коммитом: тип действия без маршрута в исполнителе — `AdapterActionExecutor` бросит «нет обработчика» только в рантайме, но спека исполнителя требует обработчик в конструкторе.

- [x] 1. Падающий тест:
  ```kotlin
  // ReleaseActionSpecData.kt (core)
  package io.github.nakulov.standards.action

  const val RELEASE_VERSION = "1.0.7"
  const val RELEASE_PREVIOUS = "1.0.5"
  const val RELEASE_DESCRIBE = "поставить task 1.0.7"
  const val RELEASE_REPORT_UPDATED = "task обновлён: 1.0.5 → 1.0.7"
  const val RELEASE_REPORT_NEW = "task обновлён: не установлен → 1.0.7"

  fun makeInstallRelease(): ReleaseAction.InstallRelease {
      return ReleaseAction.InstallRelease(version = RELEASE_VERSION, previous = RELEASE_PREVIOUS)
  }

  fun makeFirstInstallRelease(): ReleaseAction.InstallRelease {
      return ReleaseAction.InstallRelease(version = RELEASE_VERSION, previous = null)
  }
  ```
  ```kotlin
  // ReleaseActionSpec.kt (core)
  package io.github.nakulov.standards.action

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class ReleaseActionSpec : BehaviorSpec({
      shouldReturnTest(expected = RELEASE_DESCRIBE, options = TestOptions(name = "строка вместо выполнения")) {
          makeInstallRelease().describe()
      }

      shouldReturnTest(expected = false, options = TestOptions(name = "установка не удаляет")) {
          makeInstallRelease().isDestructive
      }

      withGivens(
          nameFn = { case -> "строка после выполнения: ${case.arg1}" },
          case(
              arg1 = "прежняя версия есть",
              arg2 = makeInstallRelease(),
              arg3 = RELEASE_REPORT_UPDATED,
          ),
          case(
              arg1 = "task не был установлен",
              arg2 = makeFirstInstallRelease(),
              arg3 = RELEASE_REPORT_NEW,
          ),
      ) { name, action, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              action.report()
          }
      }
  })
  ```
  ```kotlin
  // ReleaseActionHandlerSpecData.kt (adapters)
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.ReleaseAction

  const val RELEASE_HANDLER_TOKEN = "ghp_release"
  const val RELEASE_HANDLER_VERSION = "1.0.7"
  const val RELEASE_ARCHIVE_URL =
      "https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task/1.0.7/task-1.0.7.zip"
  const val NO_ARCHIVE_MESSAGE = "нет архива task 1.0.7 в GitHub Packages"

  fun makeHandlerInstallRelease(): ReleaseAction.InstallRelease {
      return ReleaseAction.InstallRelease(version = RELEASE_HANDLER_VERSION, previous = null)
  }

  fun makeReleaseArchive(): ByteArray {
      return "archive".toByteArray()
  }
  ```
  ```kotlin
  // ReleaseActionHandlerSpec.kt (adapters)
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.install.Download
  import io.github.nakulov.standards.task.install.GitHubToken
  import io.github.nakulov.standards.task.install.TaskInstallation
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class ReleaseActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val token = mockk<GitHubToken> {
          every { find() } returns RELEASE_HANDLER_TOKEN
      }
      val download = mockk<Download>()
      val installation = mockk<TaskInstallation>()
      val handler = ReleaseActionHandler(
          token,
          download,
          installation,
      )

      given(name = "архив есть") {
          every { download.read(url = RELEASE_ARCHIVE_URL, token = RELEASE_HANDLER_TOKEN) } returns makeReleaseArchive()
          justRun { installation.install(makeReleaseArchive()) }
          `when` {
              handler.perform(makeHandlerInstallRelease())
              then {
                  verifySequence {
                      token.find()
                      download.read(url = RELEASE_ARCHIVE_URL, token = RELEASE_HANDLER_TOKEN)
                      installation.install(makeReleaseArchive())
                  }
              }
          }
      }

      given(name = "архива нет") {
          every { download.read(url = RELEASE_ARCHIVE_URL, token = RELEASE_HANDLER_TOKEN) } returns null
          shouldThrowWithMessageTest<TaskError.Failure>(message = NO_ARCHIVE_MESSAGE) {
              handler.perform(makeHandlerInstallRelease())
          }
      }
  })
  ```
  `AdapterActionExecutorSpec.kt`: рядом с остальными моками `val release = mockk<ReleaseActionHandler>()`, в конструктор `release = release`, новый `given` после «действие области проверок»:
  ```kotlin
  given(name = "действие области релизов") {
      justRun { release.perform(makeExecutorRelease()) }
      `when` {
          executor.perform(makeExecutorRelease())
          then {
              verifySequence { release.perform(makeExecutorRelease()) }
          }
      }
  }
  ```
  `AdapterActionExecutorSpecData.kt` (импорт `ReleaseAction`):
  ```kotlin
  fun makeExecutorRelease(): ReleaseAction.InstallRelease {
      return ReleaseAction.InstallRelease(version = "1.0.7", previous = null)
  }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*ReleaseActionSpec*'` — падает: `Unresolved reference: ReleaseAction`. Затем `./gradlew :adapters:test --tests '*ReleaseActionHandlerSpec*' --tests '*AdapterActionExecutorSpec*'` — падает: `Unresolved reference: ReleaseAction` (в `:core` типа ещё нет).
- [x] 3. Минимальный код.
  ```kotlin
  // core: action/ReleaseAction.kt
  package io.github.nakulov.standards.action

  /** Действия области релизов task: обновление установленной копии. */
  sealed interface ReleaseAction : Action {

      /** Скачать архив версии [version] из GitHub Packages и поставить вместо прежней [previous]; `null` — не была. */
      data class InstallRelease(
          val version: String,
          val previous: String?,
      ) : ReleaseAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "поставить task $version"
          }

          override fun report(): String {
              return "task обновлён: ${previous ?: "не установлен"} → $version"
          }
      }
  }
  ```
  ```kotlin
  // adapters: task/action/ReleaseActionHandler.kt
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.ReleaseAction
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.fact.PackageReleaseFacts
  import io.github.nakulov.standards.task.install.Download
  import io.github.nakulov.standards.task.install.GitHubToken
  import io.github.nakulov.standards.task.install.TaskInstallation
  import jakarta.inject.Inject

  /**
   * Выполнение действий области релизов. Новый тип [ReleaseAction] — ветка здесь и случай в спеке. Токен читается
   * заново: факты и выполнение — разные вызовы, и токен не хранится между ними.
   */
  class ReleaseActionHandler
  @Inject constructor(
      private val token: GitHubToken,
      private val download: Download,
      private val installation: TaskInstallation,
  ) {

      fun perform(action: ReleaseAction) {
          when (action) {
              is ReleaseAction.InstallRelease -> install(action)
          }
      }

      private fun install(action: ReleaseAction.InstallRelease) {
          val key = token.find()
          val version = action.version
          val archive = download.read(url = "${PackageReleaseFacts.PACKAGES}/$version/task-$version.zip", token = key)
              ?: throw TaskError.Failure(message = "нет архива task $version в GitHub Packages")
          installation.install(archive)
      }
  }
  ```
  `AdapterActionExecutor.kt`: параметр `private val release: ReleaseActionHandler`, ветка `is ReleaseAction -> release.perform(action)` после `is CheckAction`, импорт `ReleaseAction`.
- [x] 4. Запустить `./gradlew :core:test --tests '*ReleaseActionSpec*'` и `./gradlew :adapters:test --tests '*ReleaseActionHandlerSpec*' --tests '*AdapterActionExecutorSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:compileKotlin` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит.

### Приёмка
- [x] Что даёт этот PR — проверено: `ReleaseAction.InstallRelease` выполняется исполнителем: скачивает архив и ставит; команда `update` по-прежнему старая
- [x] Крайние случаи обработаны: нет архива; task не был установлен
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 8: команда `task update` по схеме ядра
**Объём:** `scripts/core/…/task/update/UpdateFacts.kt`, спека и данные; `scripts/app/…/cli/UpdateCommand.kt`, спека и данные; `CliModule.kt`, `WorkspaceComponent.kt`, спека графа; ≈ 10 файлов

### Задача 10: решение `decideUpdate`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/update/UpdateFacts.kt`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/update/UpdateFactsSpec.kt` (три прежних теста data-класса остаются, тесты решения добавляются)
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/update/UpdateFactsSpecData.kt`

- [x] 1. Падающий тест — дополняет существующий `UpdateFactsSpec.kt`: прежние три теста (`установленная версия`, `task не установлен`, `copy заменяет версии`) сохраняются, их данные — в `UpdateFactsSpecData.kt`:
  ```kotlin
  // UpdateFactsSpecData.kt
  package io.github.nakulov.standards.task.update

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.ReleaseAction

  fun makeInstalledFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.0.5", versions = listOf(element = "1.0.9"))
  }

  fun makeCopiedFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.0.5", versions = listOf("1.0.9", "1.0.10"))
  }

  fun makeOlderInstalledFacts(): UpdateFacts {
      return UpdateFacts(
          installed = "1.0.9",
          versions = listOf(
              "1.0.9",
              "1.0.10",
              "1.0.8",
          ),
      )
  }

  fun makeNotInstalledFacts(): UpdateFacts {
      return UpdateFacts(installed = null, versions = listOf("1.0.9", "1.0.10"))
  }

  fun makeLocalBuildFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.0.0", versions = listOf(element = "1.0.3"))
  }

  fun makeCurrentFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.0.10", versions = listOf("1.0.9", "1.0.10"))
  }

  fun makeAheadFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.0.12", versions = listOf("1.0.9", "1.0.10"))
  }

  fun makeUpdateFromNineProceed(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = "1.0.10", previous = "1.0.9")))
  }

  fun makeFirstInstallProceed(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = "1.0.10", previous = null)))
  }

  fun makeLocalBuildProceed(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = "1.0.3", previous = "1.0.0")))
  }

  fun makeCurrentNote(): Decision.Proceed {
      return Decision.Proceed(actions = emptyList(), notes = listOf(element = "task 1.0.10 — последняя версия"))
  }

  fun makeAheadNote(): Decision.Proceed {
      return Decision.Proceed(actions = emptyList(), notes = listOf(element = "task 1.0.12 — последняя версия"))
  }
  ```
  ```kotlin
  // UpdateFactsSpec.kt
  package io.github.nakulov.standards.task.update

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class UpdateFactsSpec : BehaviorSpec({
      shouldReturnTest(expected = "1.0.5", options = TestOptions(name = "установленная версия")) {
          makeInstalledFacts().installed
      }

      shouldReturnTest(expected = null, options = TestOptions(name = "task не установлен")) {
          makeNotInstalledFacts().installed
      }

      shouldReturnTest(expected = makeCopiedFacts(), options = TestOptions(name = "copy заменяет версии")) {
          makeInstalledFacts().copy(versions = listOf("1.0.9", "1.0.10"))
      }

      withGivens(
          nameFn = { case -> "решение: ${case.arg1}" },
          case(
              arg1 = "установлена старше — 1.0.10 новее 1.0.9",
              arg2 = makeOlderInstalledFacts(),
              arg3 = makeUpdateFromNineProceed(),
          ),
          case(
              arg1 = "task не установлен",
              arg2 = makeNotInstalledFacts(),
              arg3 = makeFirstInstallProceed(),
          ),
          case(
              arg1 = "локальная сборка 1.0.0",
              arg2 = makeLocalBuildFacts(),
              arg3 = makeLocalBuildProceed(),
          ),
          case(
              arg1 = "установлена последняя",
              arg2 = makeCurrentFacts(),
              arg3 = makeCurrentNote(),
          ),
          case(
              arg1 = "установлена новее опубликованной",
              arg2 = makeAheadFacts(),
              arg3 = makeAheadNote(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideUpdate()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*UpdateFactsSpec*'` — падает: `Unresolved reference: decideUpdate`.
- [x] 3. Минимальный код — в `UpdateFacts.kt` (импорты `Decision`, `ReleaseAction`):
  ```kotlin
  /**
   * Решение `task update`. Версии сравниваются по номеру выпуска. Установлена последняя или новее — заметка без
   * действий; иначе — поставить последнюю.
   */
  fun UpdateFacts.decideUpdate(): Decision {
      val latest = versions.maxBy { version -> toReleaseNumber(version) }
      val current = installed
      if (current != null && toReleaseNumber(current) >= toReleaseNumber(latest)) {
          val latestNote = "task $current — последняя версия"
          return Decision.Proceed(actions = emptyList(), notes = listOf(latestNote))
      }
      return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = latest, previous = current)))
  }

  // Номер выпуска — последняя часть версии; локальная сборка 1.0.0 — младше любого выпуска.
  private fun toReleaseNumber(version: String): Int {
      return version.substringAfterLast(delimiter = '.')
          .toIntOrNull() ?: 0
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*UpdateFactsSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог 100).
- [x] 6. Коммит.

### Задача 11: Clikt-команда `update`, проводка, удаление обёртки прежних команд
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/UpdateCommand.kt`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` (`provideUpdate`), `WorkspaceComponent.kt:13-31`, `TaskComponent.kt:11`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`
- Удалить: `scripts/app/src/main/…/cli/LegacyCommand.kt`, `scripts/app/src/test/…/cli/LegacyCommandSpec.kt`, `…/graph/LegacyCliModule.kt`, `…/graph/ToolCommandModule.kt`, `scripts/src/main/…/install/UpdateCommand.kt`, `scripts/src/test/…/install/UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`; копии данных, оставленные PR 4 и PR 5: `scripts/src/test/…/install/GitHubTokenSpecData.kt`, `TaskInstallationSpecData.kt`, ресурсы `scripts/src/test/resources/install/` (два `.zip`) и `scripts/src/test/resources/update/` (`maven-metadata.xml`, `maven-metadata-later.xml` — их читал только `UpdateCommandSpecData.kt`)

- [ ] 1. Падающий тест:
  ```kotlin
  // UpdateCommandSpecData.kt
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.action.ReleaseAction
  import io.github.nakulov.standards.task.update.UpdateFacts

  const val UPDATE_COMMAND_REPORT = "task обновлён: 1.0.9 → 1.0.10"
  const val UPDATE_COMMAND_NOTE = "task 1.0.10 — последняя версия"

  fun makeNewerUpdateCommandFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.0.9", versions = listOf("1.0.9", "1.0.10"))
  }

  fun makeCurrentUpdateCommandFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.0.10", versions = listOf("1.0.9", "1.0.10"))
  }

  fun makeUpdateCommandInstall(): ReleaseAction.InstallRelease {
      return ReleaseAction.InstallRelease(version = "1.0.10", previous = "1.0.9")
  }

  fun makeExtraUpdateArgs(): List<String> {
      return listOf("x")
  }
  ```
  ```kotlin
  // UpdateCommandSpec.kt
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.context
  import com.github.ajalt.clikt.core.obj
  import com.github.ajalt.clikt.core.parse
  import io.github.nakulov.kotestkit.shouldThrowTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceComponent
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class UpdateCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      val source = mockk<FactSource> {
          every { getUpdateFacts() } returns makeNewerUpdateCommandFacts()
      }
      val executor = mockk<ActionExecutor>()
      val console = mockk<Console>(relaxUnitFun = true)
      val workspace = mockk<WorkspaceComponent> {
          every { getFactSource() } returns source
          every { getActionExecutor() } returns executor
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val command = UpdateCommand(component, console)
      command.context { obj = directory }

      given(name = "версия новее установленной: действие и отчёт") {
          every { executor.perform(makeUpdateCommandInstall()) } returns null
          `when` {
              command.parse(emptyList())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getUpdateFacts()
                      workspace.getActionExecutor()
                      executor.perform(makeUpdateCommandInstall())
                      console.line(UPDATE_COMMAND_REPORT)
                  }
              }
          }
      }

      given(name = "установлена последняя: заметка без действий") {
          every { source.getUpdateFacts() } returns makeCurrentUpdateCommandFacts()
          `when` {
              command.parse(emptyList())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getUpdateFacts()
                      workspace.getActionExecutor()
                      console.line(UPDATE_COMMAND_NOTE)
                  }
              }
          }
      }

      // Наследник UsageError: TaskLauncher переводит его в одну строку stderr и код 2.
      shouldThrowTest<UsageError> {
          command.parse(makeExtraUpdateArgs())
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :app:test --tests '*UpdateCommandSpec*'` — падает: `Unresolved reference: UpdateCommand`.
- [ ] 3. Минимальный код:
  ```kotlin
  // UpdateCommand.kt
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.requireObject
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.update.decideUpdate
  import java.nio.file.Path

  private const val UPDATE_HELP = "— поставить последнюю версию task из GitHub Packages"

  /**
   * `update`: последняя версия task из GitHub Packages, если она новее установленной или task не установлен. Лишний
   * аргумент — ошибка Clikt (код 2); решение — в ядре, выполнение — [runDecision].
   */
  class UpdateCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "update") {

      private val directory: Path by requireObject()

      override fun help(context: Context): String {
          return UPDATE_HELP
      }

      override fun run() {
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = workspace.getFactSource()
              .getUpdateFacts()
              .decideUpdate()
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }
  }
  ```
  `CliModule.kt` — после `provideStage` (после PR 3 в `CliModule` остались `provideTaskCommand`, `provideSetup`, `provideGroomed`, `provideNew`, `providePlan`, `provideStage`, `provideLauncher` — с `provideUpdate` восемь функций, предел 11 не превышен; `WorkflowCliModule` не трогать; порядок значения не имеет):
  ```kotlin
  @Provides
  @IntoSet
  fun provideUpdate(component: TaskComponent, console: Console): CoreCliktCommand {
      return UpdateCommand(component, console)
  }
  ```
  `WorkspaceComponent.kt` — убрать `ToolCommandModule::class` из `modules`, функцию `getCommands()` и импорт `Command`; KDoc: «Прежние команды — по имени…» заменить на «Рабочий граф папки `-C`: адаптеры с этой папкой и порты ядра». Удалить (`git rm`): `LegacyCommand.kt`, `LegacyCommandSpec.kt`, `LegacyCliModule.kt`, `ToolCommandModule.kt`, старые `UpdateCommand.kt`, `UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt` в `:scripts`. `TaskComponent.kt:11` — `@Component(modules = [LaunchModule::class, CliModule::class, WorkflowCliModule::class])`. Остальные упоминания найти командой `grep -rn "LegacyCliModule\|ToolCommandModule\|getCommands\|LEGACY_USAGES" scripts --include='*.kt'` — остаться должны только `WorkspaceComponentSpecData.kt` (чистится в блоке 9). `WorkspaceComponentSpec.kt` — удалить три теста про `getCommands()` и справку обёрток и импорты `TestOptions`, `case`, `withGivens`, `UPDATE_COMMAND`, `LEGACY_USAGES`, которые стали лишними. `WorkspaceComponentSpecData.kt` в этом блоке не правится: его чистка (`UPDATE_COMMAND`, `makeLegacyCommandNames()`, комментарий про `StageCommand`) — в блоке 9, задача 12.
- [ ] 4. Запустить `./gradlew :app:test --tests '*UpdateCommandSpec*' --tests '*WorkspaceComponentSpec*' --tests '*TaskComponentSpec*'` — `BUILD SUCCESSFUL`.
- [ ] 5. Запустить `./gradlew :app:check :scripts:check :core:check :adapters:check` — `BUILD SUCCESSFUL`.
- [ ] 6. Коммит.

### Приёмка
- [ ] Что даёт этот PR — проверено: `task update` идёт через ядро, обёртки прежних команд нет; `./gradlew :app:test --tests '*TaskComponentSpec*'` (строка `update` в `TASK_HELP`) зелёный
- [ ] Крайние случаи обработаны: 1.0.10 против 1.0.9, task не установлен, локальная сборка 1.0.0, установлена новее опубликованной
- [ ] Полный набор тестов зелёный: `./gradlew build`

## PR 9: старый разбор удалён, порог и бейзлайны обновлены
**Объём:** `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`, `scripts/app/build.gradle.kts`, `scripts/ARCHITECTURE.md`, `WorkspaceComponentSpecData.kt`, `scripts/repo-checks/…/StageTemplateSpec.kt`, `ReadStageTemplate.kt`, `scripts/repo-checks/build.gradle.kts`; ≈ 8 файлов (плюс удаления)

### Задача 12: удаление `Task`, `Command`, `WorkingDirectory`, `Options`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpecData.kt:8,11,27-32` — данные прежних команд
- Удалить: `scripts/src/main/…/cli/Task.kt`, `Command.kt`, `WorkingDirectory.kt`, `scripts/src/main/…/command/Options.kt`; `scripts/src/test/…/cli/TaskSpec.kt`, `TaskSpecData.kt`, `WorkingDirectorySpec.kt`, `WorkingDirectorySpecData.kt`, `scripts/src/test/…/command/OptionsSpec.kt`, `OptionsSpecData.kt`, `CommandSpecData.kt`

Тест не нужен: код не вызывается и не имеет поведения — «тест: не применим — удаление мёртвого кода»; проверка — сборка.

- [ ] 1. Убедиться, что удаляемое мертво: `grep -rnE "\bTask\b|\bCommand\b|WorkingDirectory|Options\.(parse|readFile)" scripts --include='*.kt' --exclude-dir=build` — совпадения только в удаляемых файлах (`Command` как часть имени, например `CoreCliktCommand`, словом не считается). Совпадение в другом файле — остановиться и сообщить пользователю.
- [ ] 2. `git rm` перечисленных файлов. В `WorkspaceComponentSpecData.kt` удалить `UPDATE_COMMAND`, `makeLegacyCommandNames()` и комментарий над `makeWorkDirectory()` про `StageCommand` (причина — прежние команды, которым нужна папка на диске, — ушла); `makeWorkDirectory()` и `makeLaunch()` остаются.
- [ ] 3. Запустить `./gradlew :scripts:test :app:test` — `BUILD SUCCESSFUL`.
- [ ] 4. Запустить `./gradlew :scripts:check :app:check` — `BUILD SUCCESSFUL`.
- [ ] 5. Коммит.

### Задача 13: сверка шаблона этапа в `:repo-checks`
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/ReadStageTemplate.kt`, `StageTemplateSpec.kt`
- Изменить: `scripts/repo-checks/build.gradle.kts:22-29` — шаблон этапа в `inputs.files`

Прежняя `StageBodySpec` читала настоящий шаблон и ловила расхождение шаблона и `StageBody`; в `:core` это читать нельзя, проверка переезжает в `:repo-checks` — по образцу `PullRequestTemplateSpec`.

- [ ] 1. Падающий тест:
  ```kotlin
  // StageTemplateSpec.kt
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.standards.task.github.StageBody
  import io.kotest.core.spec.style.BehaviorSpec

  class StageTemplateSpec : BehaviorSpec({
      // Шаблон пуст по построению: все разделы без текста. Правка шаблона этапа, которая добавляет, убирает или
      // переименовывает раздел, видна в диффе ожидания — и в проверке описания, которую делает task stage create.
      shouldReturnTest(
          expected = listOf(
              "Цель",
              "Критерий завершения",
              "Не входит",
              "Эпики и порядок",
          ),
          options = TestOptions(name = "разделы шаблона этапа репозитория"),
      ) {
          val template = readStageTemplate()
          StageBody.emptySections(template = template, text = "")
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :repo-checks:test --tests '*StageTemplateSpec*'` — падает: `Unresolved reference: readStageTemplate`.
- [ ] 3. Минимальный код:
  ```kotlin
  // ReadStageTemplate.kt
  package io.github.nakulov.standards.repochecks

  import kotlin.io.path.readText

  private const val TEMPLATE = "templates/github/stage.md"

  // Вне стандарта: функция читает шаблон этапа репозитория прямо в тесте, без интерфейса — проверяется файл, а не код.
  fun readStageTemplate(): String {
      return RepoRoot.path
          .resolve(TEMPLATE)
          .readText()
  }
  ```
  `scripts/repo-checks/build.gradle.kts:22` — спеки читают файлы через `task.repoRoot`, и без входа задачи правка шаблона оставляет тест `UP-TO-DATE` (комментарий там же). Добавить в `inputs.files(` строку рядом с шаблоном PR:
  ```kotlin
          rootProject.file(/* path = */ "templates/github/pull_request_template.md"),
          rootProject.file(/* path = */ "templates/github/stage.md"),
  ```
- [ ] 4. Запустить `./gradlew :repo-checks:test --tests '*StageTemplateSpec*'` — `BUILD SUCCESSFUL`.
- [ ] 5. Проверить, что вход работает: дописать в `templates/github/stage.md` пустую строку, запустить `./gradlew :repo-checks:test --tests '*StageTemplateSpec*'` — задача выполняется заново, а не `UP-TO-DATE`; откатить правку `git checkout templates/github/stage.md`.
- [ ] 6. Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`.
- [ ] 7. Коммит.

### Задача 14: бейзлайны, порог `:app`, `ARCHITECTURE.md`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`, `scripts/app/build.gradle.kts:99`, `scripts/ARCHITECTURE.md:35-37`

Без логики — «тест: не применим — конфиги и документ»; проверка формата — `./gradlew check` и `FindArchitectureErrorsSpec`.

- [ ] 1. Убрать записи удалённых файлов: `grep -nE "StageBody|StageCommand|UpdateCommand|Options|Task\.kt|Command\.kt|WorkingDirectory|TaskSpec|OptionsSpec|CommandSpecData" scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — удалить каждую найденную строку `<ID>…</ID>` (Edit). Строка с совпадением вне перечня (например, `TestOptions` в `TemplatesSpec`) — оставить: проверять по имени файла в записи.
- [ ] 2. Запустить `./gradlew check` — `BUILD SUCCESSFUL`: detekt не ругается ни на лишнее в бейзлайне, ни на новое.
- [ ] 3. Замерить покрытие `:app`: `./gradlew :app:test :app:koverHtmlReport`, значение «Total» — в `scripts/app/build/reports/kover/html/index.html`.
- [ ] 4. Порог — замер с округлением вниз, не ниже прежних 74: `scripts/app/build.gradle.kts:99` `coverageMinBound = <замер>`; в `scripts/ARCHITECTURE.md:36-37` строку про `:app` заменить на `:app` — `<замер>`, замер после перевода `stage` и `update`; поднимается переводом команд.
- [ ] 5. Запустить `./gradlew :app:check :repo-checks:check` — `BUILD SUCCESSFUL`: `FindArchitectureErrorsSpec` и `koverVerify` зелёные.
- [ ] 6. Коммит.

### Приёмка
- [ ] Что даёт этот PR — проверено: в `:scripts` нет `Task`, `Command`, `WorkingDirectory`, `Options`; в бейзлайнах нет записей файлов `stage`, `update`, удалённого разбора
- [ ] Крайние случаи обработаны: порог не ниже прежнего
- [ ] Полный набор тестов зелёный: `./gradlew build`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам (тест набора команд, бейзлайны, `./gradlew :app:check`)
- [ ] Документация: `docs/commands/stage.md` обновлён в PR 3; `docs/commands/update.md` не меняется — аргументы и вывод те же (текст ошибки использования в документе не приведён: `grep -n 'без аргументов' docs/commands/update.md` пуст)

## Открыто
- Замена `TaskError.Refusal` на `Decision.Refused` или результат в адаптерах — отдельная задача — пользователь (`task new`, сказать явно, входит ли в эпик #107) — после слияния итоговой ветки.
- `UpdateRequest` и `collectUpdateFacts` не заводятся (у команды нет аргументов) — отклонение от формы #211 п. 1 — пользователь — утверждение плана.

## После завершения
- Ручная проверка `task stage create`: на тестовом репозитории `task stage create --title "Этап тест" --body-file <файл по templates/github/stage.md> --due 2026-12-31` — две строки: «веха «Этап тест» создана» и ссылка; повтор с пустым разделом — отказ «в описании этапа пусты разделы: …» и код 1 (`echo $?`); веху удалить вручную на GitHub.
- Ручная проверка `task update`: при установленной последней версии — «task <версия> — последняя версия»; с устаревшей (`~/.local/share/engineering-standards/task/VERSION` поправить вручную) — «task обновлён: <старая> → <последняя>».
