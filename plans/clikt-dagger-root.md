# Корень task на Clikt и граф Dagger

**Цель:** `task` разбирает аргументы корнем Clikt с `-C`, команды и адаптеры собирает Dagger, порты ядра `FactSource` и `ActionExecutor` доступны командам из рабочего графа папки `-C`.
**Архитектура:** два графа Dagger: общий `TaskComponent` (`Launch`, `FileSystem`, `Console`, набор Clikt-команд) и рабочий `WorkspaceComponent` от папки `-C` (адаптеры, прежние команды, порты ядра). Прежние команды живут в обёртках `LegacyCommand`/`LegacySetupCommand` до перевода подзадачами эпика #107. Действия, исполнитель и порт фактов делятся по областям.
**Стек:** Kotlin 2.4.21, Dagger 2.60.1 (KSP 2.3.14), `jakarta.inject`, Clikt `clikt-core` 5.2.1 (без `mordant`), Kotest + KotestKit 2.2.0, MockK, Kover.

---

## Ограничения
- Не трогать (не удалять): `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Task.kt`, `Command.kt`, `WorkingDirectory.kt`, `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/Options.kt` — их удаляет последняя подзадача перевода команд (#107).
- Не переводить команды на факты → решение → исполнитель — подзадачи эпика #107.
- Не трогать шаги `setup` — #165.
- Без `--dry-run`: `runDecision` вызывает исполнитель с `isDryRun = false` (журнал груминга, п. 3).
- Dagger — только в `:app`; `:core` без аннотаций; `:adapters` — только `jakarta.inject` (`scripts/ARCHITECTURE.md`).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: корень `task` на Clikt с `-C`; граф Dagger вместо ручной сборки в `Main.kt`; прежние команды и `setup` — в обёртках набора `@IntoSet`; деление действий, исполнителя и порта фактов по областям; порты ядра и `runDecision` в рабочем графе.
- Какую проблему решает: забытую регистрацию команды ловит тест справки; ошибки разбора корня — код 2 и одна строка; подзадачам эпика есть откуда взять `FactSource` и `ActionExecutor`.
- Как встраивается: подзадача перевода команды заменяет имя в таблице `LEGACY_USAGES` своей Clikt-командой `@IntoSet`, берёт порты из `WorkspaceComponent`, решение отдаёт в `runDecision`.
- Критерии цели:
  - тест набора команд против `task --help` (`TaskComponentSpec`) зелёный;
  - неверный аргумент корня (`-C` без папки, несуществующая папка, неизвестная команда) — код 2, одна строка в stderr (текст ошибки — `TaskCommandSpec`, код и строка — `TaskLauncherSpec`);
  - `task --help`, `task -C <папка> start …`, `task setup --check` работают после каждого слияния;
  - порог покрытия `:app` поставлен по замеру с округлением вниз.

## Контекст
- Задействованные файлы:
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — точка входа: `-C` через `WorkingDirectory`, `setup` в обход таблицы, граф руками (`makeCommands`, `makeFlowCommands`, `runSetup`, `makeSteps`).
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Task.kt` — прежний диспетчер: коды 0/1/2, «сбой скрипта» при `RuntimeException`.
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Setup.kt:29` — `run(args): Int`, свои коды.
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Action.kt` — `sealed interface Action` с `MoveCard`.
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TransitionRow.kt:37` — создаёт `Action.MoveCard`.
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt` — порт фактов, 4 функции.
  - `scripts/adapters/.../task/action/AdapterActionExecutor.kt`, `.../task/fact/AdapterFactSource.kt`, `.../task/fact/GitFacts.kt` — реализации #186.
  - `scripts/app/build.gradle.kts` — Dagger и KSP подключены, тестов нет, `coverageMinBound = 0`.
- Паттерны: адаптер — `@Inject constructor` + `@Binds` к интерфейсу в `:app`; классы `:core` и `:scripts` — `@Provides`, кроме фасада `Git` — `@Inject constructor`, как адаптер (задача 13а); спеки — `BehaviorSpec`, `mockk`, `verifySequence`, данные в `<Имя>SpecData.kt`; папка на диске в тестах — `createTempDirectory` (как `ProcessShellSpecData.kt`).
- Зависимости: Clikt API сверен по исходникам `clikt-core-jvm` 5.2.1: `CoreCliktCommand`, `parse(argv)`, `PrintHelpMessage`, `UsageError`, `ProgramResult`, `getFormattedHelp(error)` («Usage…», пустая строка, «Error: …»), `treatUnknownOptionsAsArgs`, `requireObject`, `context { obj = … }` (`context` и `obj` — расширения: импорт `com.github.ajalt.clikt.core.context`, `…core.obj`). `CoreNoOpCliktCommand(name)` — команда без действий для подкоманд в `TaskCommandSpec`; `getFormattedHelp(error: CliktError? = null): String?` — `final` у `BaseCliktCommand`: закрывает одноимённую функцию интерфейса `RootCommand` без кода в `TaskCommand` (проверено компиляцией 2026-12-02).

## Структура файлов
PR 1 — адаптеры готовы к графу:
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/TaskDirectory.kt` — квалификатор папки `-C`.
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/ProcessShell.kt:12` — `@Inject constructor(@TaskDirectory directory)`.
- Изменить: `.../task/pause/ThreadPause.kt:6`, `.../task/install/UrlDownload.kt:19`, `.../task/git/GitCommand.kt:13`, `GitRepository.kt:8`, `GitBranches.kt:12`, `GitBranchBase.kt:9`, `GitRemote.kt:9`, `GitCommits.kt:17`, `GitWorktrees.kt:12`, `.../task/github/GitHub.kt:20`, `Issues.kt:13`, `PullRequests.kt:9`, `.../task/board/Board.kt:30` — `@Inject constructor`.

PR 2 — прежние команды собирает Dagger (`scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/`):
- Создать: `TaskComponent.kt` — общий граф; вход: `createWorkspace(module: WorkspaceModule): WorkspaceComponent`.
- Создать: `LaunchModule.kt` — `Launch`, `FileSystem`, `Console` общего графа.
- Создать: `WorkspaceComponent.kt` — рабочий граф; вход: `getCommands(): Map<String, Command>`, `getSetup(): Setup`.
- Создать: `WorkspaceModule.kt` — папка `-C` в графе.
- Создать: `AdapterModule.kt` — `@Binds` адаптеров к интерфейсам.
- Создать: `LegacyGitModule.kt` — фасад `Git` из `:scripts` (удалён в задаче 13а: `Git` — `@Inject constructor`).
- Создать: `FlowCommandModule.kt` — прежние команды цикла задачи `@IntoMap`.
- Создать: `ToolCommandModule.kt` — прежние служебные команды `@IntoMap`.
- Создать: `SetupModule.kt` — `Setup` со шагами.
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — граф вместо ручной сборки.
- Изменить: `scripts/app/build.gradle.kts:73` — тестовые зависимости, JUnit Platform.
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — набор прежних команд рабочего графа.

PR 3 — корень Clikt:
- Изменить: `gradle/libs.versions.toml` — `clikt`, `clikt-core`.
- Изменить: `scripts/app/build.gradle.kts` — `implementation(libs.clikt.core)`.
- Изменить: `scripts/ARCHITECTURE.md` — `libs.clikt.core` в строке `:app`.
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/LegacyCommand.kt` — обёртка прежней команды; вход: `LegacyCommand(name, usage, component, console)`.
- Создать: `.../task/cli/LegacySetupCommand.kt` — обёртка `setup` со своим кодом выхода; вход: `LegacySetupCommand(component)`.
- Создать: `.../task/cli/RootCommand.kt` — свой интерфейс корня для запуска; вход: `execute(args: List<String>)`, `getFormattedHelp(error: CliktError?): String?`.
- Создать: `.../task/cli/TaskCommand.kt` — корень `task` с `-C`, реализует `RootCommand`; вход: `TaskCommand(launch, commands)`.
- Создать: `.../task/cli/TaskLauncher.kt` — разбор и ошибки → код выхода; вход: `TaskLauncher(root: RootCommand, console, isDebug)`, `run(args: List<String>): Int`.
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — корень и запуск в графе.
- Создать: `.../task/graph/LegacyCliModule.kt` — обёртки прежних команд `@IntoSet`.
- Изменить: `.../task/graph/TaskComponent.kt` — `getTaskCommand()`, `getLauncher()`.
- Изменить: `.../task/cli/Main.kt` — запуск через `TaskLauncher`.
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/LegacyCommandSpec.kt`, `LegacyCommandSpecData.kt`, `LegacySetupCommandSpec.kt`, `LegacySetupCommandSpecData.kt` — обёртки.
- Создать: `.../task/cli/TaskCommandSpec.kt`, `TaskCommandSpecData.kt` — разбор настоящим корнем Clikt: `-C`, ошибки разбора, справка.
- Создать: `.../task/cli/TaskLauncherSpec.kt`, `TaskLauncherSpecData.kt` — коды выхода и строки консоли на моке `RootCommand`.
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/TaskComponentSpec.kt`, `TaskComponentSpecData.kt` — набор команд против `task --help`.

PR 4 — действия по областям:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Action.kt` — обычный интерфейс.
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt` — действия области GitHub и доски, `MoveCard`.
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TransitionRow.kt:37` — `GitHubAction.MoveCard`.
- Переименовать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/ActionSpec.kt` → `GitHubActionSpec.kt`.
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycleSpecData.kt:9` — `GitHubAction.MoveCard`.
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt` — выполнение действий области GitHub; вход: `perform(action: GitHubAction)`.
- Изменить: `.../task/action/AdapterActionExecutor.kt` — маршрутизатор по областям.
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt` — перевод карточки.
- Изменить: `.../task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt` — маршрутизация, `--dry-run`, остановка на сбое.

PR 5 — порт фактов по областям:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt`, `GitHubFactSource.kt` — порты фактов областей.
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt` — объединение портов областей.
- Изменить: `scripts/adapters/.../task/fact/GitFacts.kt:19` — реализует `GitFactSource`, `@Inject`.
- Создать: `scripts/adapters/.../task/fact/GitHubFacts.kt` — факты задачи и PR (из `AdapterFactSource`).
- Изменить: `scripts/adapters/.../task/fact/AdapterFactSource.kt` — делегирование областям.
- Переименовать: `scripts/adapters/src/test/.../task/fact/AdapterFactSourceSpecData.kt` → `GitHubFactsSpecData.kt`.
- Создать: `scripts/adapters/src/test/.../task/fact/GitHubFactsSpec.kt` — случаи `getTask`, `findPullRequest`.
- Изменить: `scripts/adapters/src/test/.../task/fact/AdapterFactSourceSpec.kt` — только делегирование.

PR 6 — порты ядра в рабочем графе:
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/PortModule.kt` — `@Binds` портов ядра.
- Изменить: `.../task/graph/WorkspaceComponent.kt` — `getFactSource()`, `getActionExecutor()`.
- Изменить: `scripts/app/src/test/.../task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — порты из графа.
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/RunDecision.kt` — оболочка решения; вход: `runDecision(decision: Decision, executor: ActionExecutor, console: Console)`.
- Создать: `scripts/app/src/test/.../task/cli/RunDecisionSpec.kt`, `RunDecisionSpecData.kt` — отказ, действия, заметки.
- Изменить: `scripts/app/build.gradle.kts:87-91` — порог по замеру.
- Изменить: `scripts/ARCHITECTURE.md` — порог `:app` в «Правилах».
- Изменить: `scripts/app/src/test/.../task/cli/TaskCommandSpec.kt`, `TaskCommandSpecData.kt` — справка подкоманды (13а).
- Изменить: `.../task/graph/LegacyCliModule.kt` — `LEGACY_USAGES` `internal`; `scripts/app/src/test/.../task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — сверка с `Command.usage` (13а).
- Удалить: `scripts/app/detekt-baseline-main.xml`, `.../task/graph/LegacyGitModule.kt`; изменить: `.../task/graph/WorkspaceComponent.kt` — без `LegacyGitModule` (13а).
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/git/Git.kt` — `@Inject constructor`; `scripts/build.gradle.kts` — `jakarta.inject`; `scripts/ARCHITECTURE.md` — строка `:scripts` (13а).
- Изменить: `scripts/app/src/test/.../task/graph/TaskComponentSpec.kt` — `getLauncher()` (13а).

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подходы: из груминга — «корень Clikt сразу, старые команды в обёртке» (п. 1) и «два графа Dagger» (п. 2).
- Решения:
  - Общий граф получает `Launch` экземпляром модуля `LaunchModule(launch)`, а не `@BindsInstance` — изменено при плане: `@BindsInstance` требует вложенный `@Component.Factory`, это нарушение KT-CLASS-9 (то же, что решение 5 для рабочего графа).
  - Прежние команды в рабочем графе — `@IntoMap @StringKey` (PR 2); обёртки корня — одна `@ElementsIntoSet` по таблице `LEGACY_USAGES` и `@IntoSet` для `setup` (PR 3): справка прежних команд строится без рабочего графа, подзадача перевода убирает строку таблицы и добавляет свою команду `@IntoSet`.
  - Справка прежних команд — строки `usage` скопированы в `LEGACY_USAGES`: `Command.usage` — свойство экземпляра, экземпляр есть только в рабочем графе; `Command` удаляется последней подзадачей перевода — дубль временный; совпадение имён и строк с `Command.usage` рабочего графа сверяет `WorkspaceComponentSpec` (задача 13а, ревью PR 6).
  - Фасад `Git` из `:scripts` — `@Inject constructor`, а не `@Provides` на шесть параметров (`LongParameterList`): бейзлайн для нового кода не пополняется, новый модуль — без бейзлайна (`scripts/ARCHITECTURE.md`); `:scripts` берёт `jakarta.inject` — изменено после ревью PR 6 (решение пользователя 2026-12-02). Удаление покрытого `LegacyGitModule` опустило замер `:app` до 44,16% — непокрытый `provideLauncher` получил случай в `TaskComponentSpec` (45,35%).
  - Обёртка получает `TaskComponent` (Dagger отдаёт компонент как зависимость) и строит рабочий граф в `run()` от папки из контекста Clikt.
  - Подкоманды в справке — по имени (`sortedBy`): порядок набора Dagger не гарантирован.
  - Ошибка разбора — последняя строка `getFormattedHelp(error)` («Error: …») в stderr, код 2; `PrintHelpMessage` — справка в stdout, его `statusCode` — 0 и для `task --help`, и для `task` без аргументов (как прежний `Task.kt:28`; `TaskCommandSpec`); `ProgramResult` — его код.
  - `@Suppress("TooGenericExceptionCaught")` в `TaskLauncher.run` — граница CLI, как в `Task.kt:19` (KT-DOC-7: согласовано пользователем 2026-12-02). Других подавлений в плане нет.
  - Запуск зависит от своего интерфейса корня `RootCommand` (`execute`, `getFormattedHelp`), а не от `TaskCommand` — изменено после ревью PR #214 (решение пользователя 2026-12-02): `TaskLauncherSpec` проверяет только запуск на моке корня, разбор — `TaskCommandSpec` на настоящем Clikt. Реализует интерфейс сам `TaskCommand`: `execute` — `parse(args)`, `getFormattedHelp` — унаследованная функция Clikt; обёртка дала бы лишний класс и спеку. Имя `execute`, а не `parse`: результата нет (KT-NAME-10), и член `parse` перекрыл бы расширение Clikt. `mockkStatic` расширения `parse` не нужен. Граф не меняется: `CliModule` передаёт `TaskCommand` как `RootCommand`.
  - Задачи 8 и 9 — один коммит: смена `Action` ломает компиляцию `:adapters` до маршрутизатора.
  - Деление по областям — только существующие: `GitHubAction` с `MoveCard`, `GitHubActionHandler`, `GitFactSource`/`GitHubFactSource`; области git и «файлы» заводит первая подзадача с таким действием по тому же образцу — изменено при плане (решение пользователя 2026-12-02): пустые области — заглушка (KT-DOC-6). Зачем сейчас, при одном действии и четырёх функциях порта: параллельные подзадачи перевода команд добавляют типы и функции в файлы своей области, а не в общий `when` и общий порт, — до порогов KT-CLASS-10 и `TooManyFunctions` они дошли бы вместе.
  - Маршрутизатор — `if`/`else` с отказом-сбоем для действия без области (KT-FMT-9: одна область); вторая область превращает его в `when`.
  - Классы графа — `public`: Dagger генерирует Java-код, который их вызывает.
- Как вписывается: `Main.kt` — только `readLaunch()` и запуск `TaskLauncher`; команды и адаптеры — из графа.
- Обратная совместимость: нужна — `task` рабочий после каждого слияния (эпик #107); прежние команды получают аргументы как есть. Меняется: `task <команда> --help` и `task setup --help` показывают справку Clikt; сообщения разбора корня — на английском (решение 3).
- Запасной: нет — подходы выбраны на груминге, пп. 1–2.
- Отклонено: см. «Результаты обсуждения» #164; при плане — «все три области сразу» (пустые типы и обработчики — заглушка, KT-DOC-6); «три блока PR» (каждый 19–28 файлов); после ревью PR 6 — класс-держатель шести частей `Git` с `@Inject constructor` в `:app` (лишний класс ради порога detekt). Шесть блоков — решение пользователя 2026-12-02; PR 1 (≈ 15, один механический приём), PR 2 (≈ 13), PR 3 (≈ 25), PR 4 (≈ 11) — сверх лимита 10 файлов по его согласию.

## Технические детали
- Структуры данных: `WorkspaceModule(directory: Path)`, `LaunchModule(launch: Launch)` — модули с конструктором; `DaggerTaskComponent.builder().launchModule(…).build()`.
- Параметры и форматы: `-C <папка>` — относительный путь от `Launch.directory`; не папка — `Error: invalid value for -C: нет такой папки — проверьте путь`; без значения — `Error: option -C requires a value`; неизвестная команда — `Error: no such subcommand <имя>`.
- Поток: `main` → `TaskLauncher.run(args)` → `RootCommand.execute` (`TaskCommand`: Clikt `parse`) → `run()` кладёт папку в `currentContext.obj` → подкоманда `requireObject<Path>()` → `component.createWorkspace(WorkspaceModule(папка))` → прежняя команда / `Setup` / (подзадачи) порты ядра → `runDecision`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: адаптеры готовы к графу Dagger
  - [x] Задача 1: квалификатор папки и `@Inject` на адаптерах
  - [x] Приёмка
- PR 2: прежние команды собирает Dagger
  - [x] Задача 2: рабочий граф прежних команд
  - [x] Задача 3: `setup` и точка входа из графа
  - [x] Приёмка
- PR 3: корень `task` на Clikt
  - [x] Задача 4: Clikt в сборке
  - [x] Задача 5: обёртки прежних команд
  - [x] Задача 6: корень `task` с `-C` и запуск
  - [x] Задача 7: корень в графе и тест справки
  - [x] ➕ Задача 6а: тесты корня по слоям
  - [x] Приёмка
- PR 4: действия по областям
  - [x] Задача 8: действия области GitHub в ядре
  - [x] Задача 9: исполнитель-маршрутизатор
  - [x] Приёмка
- PR 5: порт фактов по областям
  - [x] Задача 10: порт фактов по областям
  - [x] Приёмка
- PR 6: порты ядра в рабочем графе
  - [x] Задача 11: порты ядра в рабочем графе
  - [x] Задача 12: оболочка решения `runDecision`
  - [x] Задача 13: порог покрытия `:app`
  - [x] ➕ Задача 13а: правки по ревью
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка установленного `task` после каждого слияния: `task --help`, `task -C <папка> start …`, `task setup --check`.

## PR 1: адаптеры готовы к графу Dagger
**Объём:** `scripts/adapters/src/main/kotlin/…` — `@Inject` и квалификатор; ≈ 15 файлов

### Задача 1: квалификатор папки и `@Inject` на адаптерах
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/TaskDirectory.kt`
- Изменить: `ProcessShell.kt:12`, `ThreadPause.kt:6`, `UrlDownload.kt:19`, `GitCommand.kt:13`, `GitRepository.kt:8`, `GitBranches.kt:12`, `GitBranchBase.kt:9`, `GitRemote.kt:9`, `GitCommits.kt:17`, `GitWorktrees.kt:12`, `GitHub.kt:20`, `Issues.kt:13`, `PullRequests.kt:9`, `Board.kt:30`

- [x] 1. Тест: не применим — аннотации без поведения; граф, который их проверяет (`[Dagger/MissingBinding]` на `kspKotlin`), появляется в задаче 2.
- [x] 2. Квалификатор:
  ```kotlin
  package io.github.nakulov.standards.task.shell

  import jakarta.inject.Qualifier

  /**
   * Папка, в которой работает `task`: текущая или из `-C <папка>`. В графе несколько `Path` (`Launch.directory`,
   * `Launch.home`) — квалификатор выбирает папку команды.
   */
  @Qualifier
  @Retention(AnnotationRetention.RUNTIME)
  annotation class TaskDirectory
  ```
- [x] 3. `ProcessShell.kt` — импорт `jakarta.inject.Inject`, конструктор:
  ```kotlin
  class ProcessShell
  @Inject constructor(
      @TaskDirectory
      private val directory: Path,
  ) : Shell {
  ```
  Классы без параметров (`ThreadPause.kt`, `UrlDownload.kt`):
  ```kotlin
  class ThreadPause
  @Inject constructor() : Pause {
  ```
  ```kotlin
  class UrlDownload
  @Inject constructor() : Download {
  ```
  Остальные — импорт `jakarta.inject.Inject` и `@Inject constructor` с новой строки (KT-FMT-1), параметры без изменений; образец — `GitCommand.kt`:
  ```kotlin
  class GitCommand
  @Inject constructor(
      private val shell: Shell,
  ) {
  ```
  Так же: `GitRepository`, `GitBranches`, `GitBranchBase`, `GitRemote`, `GitCommits`, `GitWorktrees`, `GitHub`, `Issues`, `PullRequests`, `Board`.
- [x] 4. Запустить `./gradlew :adapters:test` — `BUILD SUCCESSFUL`: спеки создают адаптеры прежними конструкторами.
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`; падение `AnnotationOnSeparateLine` или `ClassSignature` — перенос `@Inject constructor` не по KT-FMT-1.
- [x] 6. Коммит — квалификатор и аннотации вместе.

### Приёмка
- [x] Все 14 адаптеров с `@Inject constructor`, `ProcessShell` — с `@TaskDirectory`
- [x] `./gradlew build` — зелёный

## PR 2: прежние команды собирает Dagger
**Объём:** `scripts/app/` — компоненты, модули, `Main.kt`, спека; ≈ 13 файлов

### Задача 2: рабочий граф прежних команд
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/TaskComponent.kt`, `LaunchModule.kt`, `WorkspaceComponent.kt`, `WorkspaceModule.kt`, `AdapterModule.kt`, `LegacyGitModule.kt`, `FlowCommandModule.kt`, `ToolCommandModule.kt`
- Изменить: `scripts/app/build.gradle.kts:73-80`, `:87-91`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt`

- [x] 1. Сборка — тестовые зависимости и JUnit Platform (`scripts/app/build.gradle.kts`, блок `dependencies` и после него):
  ```kotlin
  dependencies {
      implementation(projects.core)
      implementation(projects.adapters)
      // Прежний код до переноса по слоям: команды и setup, которые собирает граф Dagger.
      implementation(projects.scripts)
      implementation(libs.dagger)
      ksp(libs.dagger.compiler)
      testImplementation(libs.kotestkit)
      testImplementation(libs.mockk)
  }

  // Kotest — на JUnit Platform: плагин standards.kotlin его не включает, без строки Gradle не найдёт спеки.
  tasks.test {
      useJUnitPlatform()
  }
  ```
  Комментарий порога (`:87-88`): «Порог — 0 до замера: замер ставит последний блок #164 (KT-TEST-7).»
  Падающий тест — `WorkspaceComponentSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import io.github.nakulov.standards.task.cli.Launch
  import java.nio.file.Path
  import kotlin.io.path.createTempDirectory

  const val WORK_DIRECTORY_PREFIX = "workspace-component-spec"

  // Папка на диске, а не Jimfs: прежние команды переводят пути в File (StageCommand, CommitCommand, PlanCommand).
  fun makeWorkDirectory(): Path {
      return createTempDirectory(prefix = WORK_DIRECTORY_PREFIX)
  }

  fun makeLaunch(directory: Path): Launch {
      return Launch(
          directory = directory,
          debug = false,
          home = directory,
          path = "",
          tempDirectory = directory,
          pluginRoot = directory,
      )
  }

  fun makeLegacyCommandNames(): Set<String> {
      return setOf(
          "commit",
          "done",
          "final",
          "groomed",
          "new",
          "plan",
          "pr",
          "stage",
          "start",
          "update",
      )
  }
  ```
  `WorkspaceComponentSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  class WorkspaceComponentSpec : BehaviorSpec({
      val directory = makeWorkDirectory()
      val workspace = DaggerTaskComponent.builder()
          .launchModule(LaunchModule(makeLaunch(directory)))
          .build()
          .createWorkspace(WorkspaceModule(directory))

      shouldReturnTest(expected = makeLegacyCommandNames()) {
          workspace.getCommands()
              .keys
      }
  })
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — падает: `Unresolved reference 'DaggerTaskComponent'`.
- [x] 3. Минимальный код (`scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/`).
  `TaskComponent.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Component

  /**
   * Общий граф `task`: окружение запуска и всё, что не зависит от папки `-C`. Рабочий граф папки —
   * [createWorkspace]: папка известна только после разбора корня.
   */
  @Component(modules = [LaunchModule::class])
  interface TaskComponent {

      fun createWorkspace(module: WorkspaceModule): WorkspaceComponent
  }
  ```
  `LaunchModule.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Module
  import dagger.Provides
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.cli.SystemConsole
  import java.nio.file.FileSystem

  /**
   * Окружение запуска в общем графе. [launch] — экземпляром модуля, а не `@BindsInstance`: тот требует вложенный
   * `@Component.Factory` (KT-CLASS-9).
   */
  @Module
  class LaunchModule(
      private val launch: Launch,
  ) {

      @Provides
      fun provideLaunch(): Launch {
          return launch
      }

      @Provides
      fun provideFileSystem(): FileSystem {
          return launch.directory
              .fileSystem
      }

      @Provides
      fun provideConsole(): Console {
          return SystemConsole(out = System.out, err = System.err)
      }
  }
  ```
  `WorkspaceModule.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Module
  import dagger.Provides
  import io.github.nakulov.standards.task.shell.TaskDirectory
  import java.nio.file.Path

  /** Папка `-C` (или текущая) в рабочем графе. */
  @Module
  class WorkspaceModule(
      val directory: Path,
  ) {

      @Provides
      @TaskDirectory
      fun provideDirectory(): Path {
          return directory
      }
  }
  ```
  `WorkspaceComponent.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Subcomponent
  import io.github.nakulov.standards.task.cli.Command

  /**
   * Рабочий граф папки `-C`: адаптеры с этой папкой и команды над ними. Прежние команды — по имени, пока их не
   * перевели подзадачи эпика #107.
   */
  @Subcomponent(
      modules = [
          WorkspaceModule::class,
          AdapterModule::class,
          LegacyGitModule::class,
          FlowCommandModule::class,
          ToolCommandModule::class,
      ],
  )
  interface WorkspaceComponent {

      fun getCommands(): Map<String, Command>
  }
  ```
  `AdapterModule.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Binds
  import dagger.Module
  import io.github.nakulov.standards.task.install.Download
  import io.github.nakulov.standards.task.install.UrlDownload
  import io.github.nakulov.standards.task.pause.Pause
  import io.github.nakulov.standards.task.pause.ThreadPause
  import io.github.nakulov.standards.task.shell.ProcessShell
  import io.github.nakulov.standards.task.shell.Shell

  /** Адаптеры к своим интерфейсам: команды и адаптеры зависят от интерфейса, граф выбирает реализацию. */
  @Module
  interface AdapterModule {

      @Binds
      fun bindShell(shell: ProcessShell): Shell

      @Binds
      fun bindPause(pause: ThreadPause): Pause

      @Binds
      fun bindDownload(download: UrlDownload): Download
  }
  ```
  `LegacyGitModule.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Module
  import dagger.Provides
  import io.github.nakulov.standards.task.git.Git
  import io.github.nakulov.standards.task.git.GitBranchBase
  import io.github.nakulov.standards.task.git.GitBranches
  import io.github.nakulov.standards.task.git.GitCommits
  import io.github.nakulov.standards.task.git.GitRemote
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.git.GitWorktrees

  /** Фасад `Git` из `:scripts` над частями `:adapters`, пока прежние команды не переведены на факты и действия. */
  @Module
  object LegacyGitModule {

      @Provides
      fun provideGit(
          repository: GitRepository,
          branches: GitBranches,
          branchBase: GitBranchBase,
          remote: GitRemote,
          commits: GitCommits,
          worktrees: GitWorktrees,
      ): Git {
          return Git(
              repository = repository,
              branches = branches,
              branchBase = branchBase,
              remote = remote,
              commits = commits,
              worktrees = worktrees,
          )
      }
  }
  ```
  `FlowCommandModule.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Module
  import dagger.Provides
  import dagger.multibindings.IntoMap
  import dagger.multibindings.StringKey
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.cli.Command
  import io.github.nakulov.standards.task.command.CheckRunner
  import io.github.nakulov.standards.task.command.DoneCommand
  import io.github.nakulov.standards.task.command.FinalCommand
  import io.github.nakulov.standards.task.command.GroomedCommand
  import io.github.nakulov.standards.task.command.PlanArchive
  import io.github.nakulov.standards.task.command.PlanCommand
  import io.github.nakulov.standards.task.command.PrCommand
  import io.github.nakulov.standards.task.command.Publisher
  import io.github.nakulov.standards.task.command.StartCommand
  import io.github.nakulov.standards.task.command.WorktreeFiles
  import io.github.nakulov.standards.task.git.Git
  import io.github.nakulov.standards.task.github.Issues
  import io.github.nakulov.standards.task.github.PullRequests
  import io.github.nakulov.standards.task.shell.Shell
  import io.github.nakulov.standards.task.shell.TaskDirectory
  import java.nio.file.Path

  /** Прежние команды цикла задачи — от groomed до final — по имени в рабочем графе. */
  @Module
  object FlowCommandModule {

      @Provides
      @IntoMap
      @StringKey("groomed")
      fun provideGroomed(issues: Issues, board: Board): Command {
          return GroomedCommand(issues, board)
      }

      @Provides
      @IntoMap
      @StringKey("plan")
      fun providePlan(
          git: Git,
          issues: Issues,
          board: Board,
          @TaskDirectory directory: Path,
      ): Command {
          return PlanCommand(
              git = git,
              issues = issues,
              board = board,
              directory = directory.toFile(),
          )
      }

      @Provides
      @IntoMap
      @StringKey("start")
      fun provideStart(
          git: Git,
          issues: Issues,
          board: Board,
      ): Command {
          return StartCommand(
              git = git,
              issues = issues,
              board = board,
              files = WorktreeFiles(git),
          )
      }

      @Provides
      @IntoMap
      @StringKey("pr")
      fun providePr(
          git: Git,
          issues: Issues,
          board: Board,
          pullRequests: PullRequests,
          publisher: Publisher,
      ): Command {
          return PrCommand(
              git = git,
              issues = issues,
              board = board,
              pullRequests = pullRequests,
              publisher = publisher,
          )
      }

      @Provides
      @IntoMap
      @StringKey("done")
      fun provideDone(
          git: Git,
          issues: Issues,
          board: Board,
      ): Command {
          return DoneCommand(
              git = git,
              issues = issues,
              board = board,
          )
      }

      @Provides
      @IntoMap
      @StringKey("final")
      fun provideFinal(
          git: Git,
          issues: Issues,
          board: Board,
          publisher: Publisher,
      ): Command {
          return FinalCommand(
              git = git,
              issues = issues,
              board = board,
              publisher = publisher,
          )
      }

      @Provides
      fun providePublisher(
          shell: Shell,
          git: Git,
          issues: Issues,
          pullRequests: PullRequests,
      ): Publisher {
          return Publisher(
              git = git,
              issues = issues,
              pullRequests = pullRequests,
              checks = CheckRunner(shell),
              archive = PlanArchive(git),
          )
      }
  }
  ```
  `ToolCommandModule.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Module
  import dagger.Provides
  import dagger.multibindings.IntoMap
  import dagger.multibindings.StringKey
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.cli.Command
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.command.CommitCommand
  import io.github.nakulov.standards.task.command.NewCommand
  import io.github.nakulov.standards.task.command.StageCommand
  import io.github.nakulov.standards.task.git.Git
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.Issues
  import io.github.nakulov.standards.task.install.Download
  import io.github.nakulov.standards.task.install.GitHubToken
  import io.github.nakulov.standards.task.install.TaskInstallation
  import io.github.nakulov.standards.task.install.UpdateCommand
  import io.github.nakulov.standards.task.shell.Shell
  import io.github.nakulov.standards.task.shell.TaskDirectory
  import java.nio.file.Path

  private const val STAGE_TEMPLATE = "templates/github/stage.md"

  /** Прежние служебные команды — задачи, вехи, коммиты, обновление — по имени в рабочем графе. */
  @Module
  object ToolCommandModule {

      @Provides
      @IntoMap
      @StringKey("new")
      fun provideNew(
          git: Git,
          issues: Issues,
          board: Board,
      ): Command {
          return NewCommand(
              git = git,
              issues = issues,
              board = board,
          )
      }

      @Provides
      @IntoMap
      @StringKey("commit")
      fun provideCommit(git: Git, @TaskDirectory directory: Path): Command {
          return CommitCommand(git, directory.toFile())
      }

      @Provides
      @IntoMap
      @StringKey("stage")
      fun provideStage(gitHub: GitHub, launch: Launch): Command {
          val template = launch.pluginRoot
              .resolve(STAGE_TEMPLATE)
              .toFile()
          return StageCommand(gitHub, template)
      }

      @Provides
      @IntoMap
      @StringKey("update")
      fun provideUpdate(
          shell: Shell,
          launch: Launch,
          download: Download,
      ): Command {
          return UpdateCommand(
              installation = TaskInstallation(launch.home.resolve(TaskInstallation.DIRECTORY)),
              token = GitHubToken(launch.home, shell),
              download = download,
          )
      }
  }
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — зелёный; `[Dagger/MissingBinding]` на `kspKotlin` — адаптер без `@Inject` или интерфейс без `@Binds`.
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`.
  Решено в работе: `LongParameterList` на `LegacyGitModule.provideGit` — в бейзлайне detekt `:app`, разбор позже. Разобрано в задаче 13а: бейзлайн удалён, `Git` — `@Inject constructor`, модуль удалён.
- [x] 6. Коммит — граф, сборка и спека вместе.

### Задача 3: `setup` и точка входа из графа
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt`
- Изменить: `.../task/graph/WorkspaceComponent.kt` — `getSetup()`, модуль `SetupModule`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — граф вместо `makeCommands`, `runSetup`, `makeSteps`, `makeGit`

- [x] 1. Тест: не применим — шаги `setup` читают шаблоны плагина с диска при создании (`Labels.parse`, `BoardSetup.parse`), подготовка их в тесте — логика (KT-TEST-6); граф проверяет `kspKotlin`, поведение — ручная проверка `task setup --check` в приёмке. Непокрытые строки `SetupModule` учитывает замер порога (задача 13).
- [x] 2. Запуск до кода: не применим — теста нет (шаг 1).
- [x] 3. Код. `SetupModule.kt` — перенос `runSetup`/`makeSteps`/`readTemplate` из `Main.kt:115-200`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Module
  import dagger.Provides
  import io.github.nakulov.standards.setup.BoardSetup
  import io.github.nakulov.standards.setup.Environment
  import io.github.nakulov.standards.setup.GitignoreBlock
  import io.github.nakulov.standards.setup.InitialBranch
  import io.github.nakulov.standards.setup.Labels
  import io.github.nakulov.standards.setup.PluginSettings
  import io.github.nakulov.standards.setup.PythonConfig
  import io.github.nakulov.standards.setup.RepositorySettings
  import io.github.nakulov.standards.setup.Rulesets
  import io.github.nakulov.standards.setup.Setup
  import io.github.nakulov.standards.setup.StandardFiles
  import io.github.nakulov.standards.setup.TaskLink
  import io.github.nakulov.standards.setup.findStandardRepository
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.git.Git
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.shell.TaskDirectory
  import java.nio.file.Path
  import kotlin.io.path.readText

  private const val LABELS = "templates/github/labels.yml"
  private const val BOARD = "templates/github/board.yml"
  private const val GITIGNORE = "templates/project/gitignore"

  /** `setup` со шагами стандарта в рабочем графе: шаблоны — от папки установки, репозиторий — папка `-C`. */
  @Module
  object SetupModule {

      @Provides
      fun provideSetup(
          gitHub: GitHub,
          steps: List<@JvmSuppressWildcards Setup.Step>,
          console: Console,
          launch: Launch,
      ): Setup {
          return Setup(
              environment = Environment(gitHub),
              steps = steps,
              console = console,
              debug = launch.debug,
          )
      }

      @Provides
      fun provideSteps(
          gitHub: GitHub,
          git: Git,
          launch: Launch,
          @TaskDirectory directory: Path,
      ): List<@JvmSuppressWildcards Setup.Step> {
          val pluginRoot = launch.pluginRoot
              .toFile()
          val scratch = launch.getScratchDirectory()
              .toFile()
          val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)
          val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
          // В репозитории стандарта плагин сессии — сам репозиторий (claude --plugin-dir .): PluginSettings узнаёт его
          // по совпадению корня плагина с корнем репозитория, а шаблоны установленного task лежат в папке установки.
          val sessionPlugin = findStandardRepository(directory)?.toFile() ?: pluginRoot
          return listOf(
              StandardFiles(git, pluginRoot),
              PythonConfig(git, pluginRoot),
              GitignoreBlock(git, block = readTemplate(launch, path = GITIGNORE)),
              PluginSettings(git, pluginRoot = sessionPlugin),
              InitialBranch(
                  gitHub,
                  git,
                  files = listOf(".github", ".gitignore", ".editorconfig", ".claude/settings.json"),
              ),
              RepositorySettings(gitHub),
              Rulesets(gitHub, scratch),
              Labels(gitHub, standard = labels),
              BoardSetup(
                  gitHub,
                  template = board,
                  scratch,
              ),
              TaskLink(home = launch.home, path = launch.path),
          )
      }

      private fun readTemplate(launch: Launch, path: String): String {
          return launch.pluginRoot
              .resolve(path)
              .readText()
      }
  }
  ```
  `WorkspaceComponent.kt` — `SetupModule::class` в `modules` и:
  ```kotlin
      fun getSetup(): Setup
  ```
  `Main.kt` целиком (точка входа без ручной сборки; `WorkingDirectory` и `Task` — до PR 3):
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.task.graph.DaggerTaskComponent
  import io.github.nakulov.standards.task.graph.LaunchModule
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import java.nio.file.Path
  import kotlin.system.exitProcess

  private const val SETUP = "setup"
  private const val DEBUG_ON = "1"

  /**
   * Точка входа `task`. Шаблоны плагина — от папки установки ([findPluginRoot]); `setup` — подкоманда со своими кодами
   * выхода. Команды работают в текущей папке или в папке из `-C <папка>` ([WorkingDirectory]); объекты — из графа Dagger.
   */
  fun main(args: Array<String>) {
      val launch = readLaunch()
      val invocation = try {
          WorkingDirectory(current = launch.directory.toFile()).split(args.toList())
      } catch (error: TaskError) {
          val message = error.message
              .orEmpty()
          SystemConsole(out = System.out, err = System.err).error(message)
          exitProcess(error.exitCode)
      }
      val workspace = DaggerTaskComponent.builder()
          .launchModule(LaunchModule(launch))
          .build()
          .createWorkspace(WorkspaceModule(invocation.directory.toPath()))
      // setup — подкоманда до таблицы команд: у неё свои коды выхода (--check — 1 при отклонениях), Task их не знает.
      if (invocation.args.firstOrNull() == SETUP) {
          val code = workspace.getSetup()
              .run(invocation.args.drop(n = 1))
          exitProcess(code)
      }
      val task = Task(
          commands = workspace.getCommands(),
          console = SystemConsole(out = System.out, err = System.err),
          debug = launch.debug,
      )
      exitProcess(task.run(invocation.args))
  }
  ```
  `readLaunch()` (`Main.kt:95-113`) — без изменений, ниже `main`.
- [x] 4. Запустить `./gradlew :app:test` — зелёный.
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — модуль `setup` и точка входа вместе.

### Приёмка
- [x] `./gradlew build` — зелёный
- [x] `./gradlew :app:installDist`, затем `task --help`, `task -C <папка> start …` (на тестовой задаче), `task setup --check` — как до PR — ✋ вручную: нужны установка и живой GitHub, проверяет человек
- [x] В `Main.kt` нет ручной сборки адаптеров и команд

## PR 3: корень `task` на Clikt
**Объём:** `gradle/libs.versions.toml`, `scripts/app/`, `scripts/ARCHITECTURE.md`; ≈ 22 файла

### Задача 4: Clikt в сборке
- Изменить: `gradle/libs.versions.toml:10-20`, `scripts/app/build.gradle.kts`, `scripts/ARCHITECTURE.md:12`

- [x] 1. Тест — `FindArchitectureErrorsSpec` (`:repo-checks`): зависимость без строки в таблице роняет сборку. Сначала зависимость. `libs.versions.toml`: в `[versions]` — `clikt = "5.2.1"`; в `[libraries]` — `clikt-core = { module = "com.github.ajalt.clikt:clikt-core", version.ref = "clikt" }`. `scripts/app/build.gradle.kts` в `dependencies` после `implementation(projects.scripts)`:
  ```kotlin
      // Разбор аргументов: только clikt-core — без mordant и цветного вывода (#164, решение 2).
      implementation(libs.clikt.core)
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — падает: у `:app` библиотека `libs.clikt.core` без строки в таблице.
- [x] 3. `scripts/ARCHITECTURE.md:12` — строка `:app`:
  ```
  | `:app` | команды, точка входа `task` с подкомандой `setup`, сборка объектов; установка и публикация архива | `:core`, `:adapters`, `:scripts` | `libs.dagger`, `libs.dagger.compiler`, `libs.clikt.core` |
  ```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — зелёный.
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL` (`clikt-core` скачан, `mordant` в `./gradlew :app:dependencies --configuration runtimeClasspath` нет).
- [x] 6. Коммит — зависимость и таблица вместе.

### Задача 5: обёртки прежних команд
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/LegacyCommand.kt`, `LegacySetupCommand.kt`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/LegacyCommandSpec.kt`, `LegacyCommandSpecData.kt`, `LegacySetupCommandSpec.kt`, `LegacySetupCommandSpecData.kt`

- [x] 1. Падающий тест. `LegacyCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.nio.file.Path
  import kotlin.io.path.createTempDirectory

  // Общие данные спек пакета cli: makeWorkDirectory берут и LegacySetupCommandSpec, TaskLauncherSpec;
  // START, START_USAGE, makeStartArgs — и TaskLauncherSpec.
  const val START = "start"
  const val START_USAGE = "<N> <slug> — ветка задачи"
  const val WORK_DIRECTORY_PREFIX = "legacy-command-spec"

  fun makeWorkDirectory(): Path {
      return createTempDirectory(prefix = WORK_DIRECTORY_PREFIX)
  }

  fun makeStartArgs(): List<String> {
      return listOf("164", "clikt-dagger-root", "--long")
  }
  ```
  `LegacySetupCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  const val SETUP_FAILING = 1

  fun makeSetupArgs(): List<String> {
      return listOf(element = "--check")
  }
  ```
  `LegacyCommandSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.context
  import com.github.ajalt.clikt.core.obj
  import com.github.ajalt.clikt.core.parse
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceComponent
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class LegacyCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeWorkDirectory()
      val start = mockk<Command>()
      val workspace = mockk<WorkspaceComponent> {
          every { getCommands() } returns mapOf(START to start)
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val console = mockk<Console>()
      val command = LegacyCommand(
          name = START,
          usage = START_USAGE,
          component = component,
          console = console,
      )
      command.context { obj = directory }

      given(name = "аргументы с опциями прежней команды") {
          justRun { start.run(args = makeStartArgs(), console = console) }
          `when` {
              command.parse(makeStartArgs())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getCommands()
                      start.run(args = makeStartArgs(), console = console)
                  }
              }
          }
      }
  })
  ```
  `LegacySetupCommandSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.ProgramResult
  import com.github.ajalt.clikt.core.context
  import com.github.ajalt.clikt.core.obj
  import com.github.ajalt.clikt.core.parse
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.setup.Setup
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceComponent
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class LegacySetupCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeWorkDirectory()
      val setup = mockk<Setup> {
          every { run(makeSetupArgs()) } returns SETUP_FAILING
      }
      val workspace = mockk<WorkspaceComponent> {
          every { getSetup() } returns setup
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val command = LegacySetupCommand(component)
      command.context { obj = directory }

      given(name = "setup --check с отклонениями") {
          `when` {
              val result = shouldThrow<ProgramResult> {
                  command.parse(makeSetupArgs())
              }
              then {
                  result.statusCode shouldBe SETUP_FAILING
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getSetup()
                      setup.run(makeSetupArgs())
                  }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*Legacy*Spec*'` — падает: `Unresolved reference 'LegacyCommand'`.
- [x] 3. Минимальный код. `LegacyCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.arguments.argument
  import com.github.ajalt.clikt.parameters.arguments.multiple
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import java.nio.file.Path

  /**
   * Прежняя команда `task` под корнем Clikt, пока её не перевела подзадача эпика #107: аргументы — как есть, команда —
   * из рабочего графа папки `-C`. Справка [usage] — без рабочего графа.
   */
  class LegacyCommand(
      name: String,
      private val usage: String,
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name) {

      override val treatUnknownOptionsAsArgs: Boolean = true

      private val directory: Path by requireObject()
      private val args: List<String> by argument(name = "<аргументы>").multiple()

      override fun help(context: Context): String {
          return usage
      }

      override fun run() {
          component.createWorkspace(WorkspaceModule(directory)).getCommands()
              .getValue(commandName)
              .run(args, console)
      }
  }
  ```
  `LegacySetupCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.ProgramResult
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.arguments.argument
  import com.github.ajalt.clikt.parameters.arguments.multiple
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import java.nio.file.Path

  private const val SETUP_HELP =
      "[--check | --confirm] — настройка репозитория по стандарту; --check — только сверить: " +
          "0 — соответствует, 1 — отклонения"

  /**
   * Прежний `setup` под корнем Clikt до #165: аргументы — как есть, код выхода `Setup` — через [ProgramResult]
   * (1 — отклонения или нужен `--confirm`).
   */
  class LegacySetupCommand(
      private val component: TaskComponent,
  ) : CoreCliktCommand(name = "setup") {

      override val treatUnknownOptionsAsArgs: Boolean = true

      private val directory: Path by requireObject()
      private val args: List<String> by argument(name = "<аргументы>").multiple()

      override fun help(context: Context): String {
          return SETUP_HELP
      }

      override fun run() {
          val code = component.createWorkspace(WorkspaceModule(directory)).getSetup()
              .run(args)
          throw ProgramResult(statusCode = code)
      }
  }
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*Legacy*Spec*'` — зелёный.
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — обёртки и спеки вместе.

### Задача 6: корень `task` с `-C` и запуск
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/TaskCommand.kt`, `TaskLauncher.kt`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/TaskLauncherSpec.kt`, `TaskLauncherSpecData.kt`

- [x] 1. Падающий тест. `TaskLauncherSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.nio.file.Path

  const val CHILD_DIRECTORY = "child"
  const val MISSING_DIRECTORY = "missing"
  const val NO_DIRECTORY_LINE = "Error: option -C requires a value"
  const val MISSING_DIRECTORY_LINE = "Error: invalid value for -C: нет такой папки — проверьте путь"
  const val UNKNOWN_COMMAND_LINE = "Error: no such subcommand nope"
  const val REFUSAL_MESSAGE = "#164 не в Groomed — сначала task groomed 164"
  const val FAILURE_LINE = "сбой скрипта: java.lang.IllegalStateException: сломалось — подробности: TASK_DEBUG=1"
  const val FAILURE_MESSAGE = "сломалось"

  // Справка корня с одной подкомандой start: её печатают и `task` без аргументов, и `task --help`.
  const val ROOT_HELP = """Usage: task [<options>] <command> [<args>]...

    механика процесса: ветки, PR, доска

  Options:
    -C=<папка>  работать в указанной папке, как git -C
    -h, --help  Show this message and exit

  Commands:
    start  <N> <slug> — ветка задачи"""

  fun makeNoArgs(): List<String> {
      return emptyList()
  }

  fun makeHelpArgs(): List<String> {
      return listOf(element = "--help")
  }

  fun makeLaunch(directory: Path): Launch {
      return Launch(
          directory = directory,
          debug = false,
          home = directory,
          path = "",
          tempDirectory = directory,
          pluginRoot = directory,
      )
  }

  fun makeNoDirectoryArgs(): List<String> {
      return listOf(element = "-C")
  }

  fun makeMissingDirectoryArgs(): List<String> {
      return listOf("-C", MISSING_DIRECTORY, START)
  }

  fun makeUnknownCommandArgs(): List<String> {
      return listOf(element = "nope")
  }

  fun makeChildStartArgs(): List<String> {
      return listOf("-C", CHILD_DIRECTORY, START) + makeStartArgs()
  }

  fun makeStartCommandArgs(): List<String> {
      return listOf(START) + makeStartArgs()
  }
  ```
  `TaskLauncherSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceComponent
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence
  import kotlin.io.path.createDirectory

  class TaskLauncherSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeWorkDirectory()
      val start = mockk<Command>()
      val workspace = mockk<WorkspaceComponent> {
          every { getCommands() } returns mapOf(START to start)
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val console = mockk<Console>(relaxUnitFun = true)
      val legacyStart = LegacyCommand(
          name = START,
          usage = START_USAGE,
          component = component,
          console = console,
      )
      val root = TaskCommand(launch = makeLaunch(directory), commands = setOf(legacyStart))
      val launcher = TaskLauncher(
          root,
          console,
          isDebug = false,
      )

      withGivens(
          nameFn = { case -> "аргументы корня: ${case.arg1}" },
          case(arg1 = makeNoDirectoryArgs(), arg2 = NO_DIRECTORY_LINE),
          case(arg1 = makeMissingDirectoryArgs(), arg2 = MISSING_DIRECTORY_LINE),
          case(arg1 = makeUnknownCommandArgs(), arg2 = UNKNOWN_COMMAND_LINE),
      ) { args, line ->
          `when` {
              val code = launcher.run(args)
              then {
                  code shouldBe 2
                  verifySequence { console.error(line) }
              }
          }
      }

      withGivens(
          nameFn = { case -> "справка: ${case.arg1}" },
          case(arg1 = makeNoArgs()),
          case(arg1 = makeHelpArgs()),
      ) { args ->
          `when` {
              val code = launcher.run(args)
              then {
                  code shouldBe 0
                  verifySequence { console.line(ROOT_HELP) }
              }
          }
      }

      given(name = "-C с относительной папкой") {
          val child = directory.resolve(CHILD_DIRECTORY)
              .createDirectory()
          justRun { start.run(args = makeStartArgs(), console = console) }
          `when` {
              val code = launcher.run(makeChildStartArgs())
              then {
                  code shouldBe 0
                  verifySequence {
                      component.createWorkspace(match { module -> module.directory == child })
                      workspace.getCommands()
                      start.run(args = makeStartArgs(), console = console)
                  }
              }
          }
      }

      given(name = "прежняя команда отказала") {
          every {
              start.run(args = makeStartArgs(), console = console)
          } throws TaskError.Refusal(message = REFUSAL_MESSAGE)
          `when` {
              val code = launcher.run(makeStartCommandArgs())
              then {
                  code shouldBe 1
                  verifySequence { console.error(REFUSAL_MESSAGE) }
              }
          }
      }

      given(name = "сбой скрипта") {
          every { start.run(args = makeStartArgs(), console = console) } throws IllegalStateException(FAILURE_MESSAGE)
          `when` {
              val code = launcher.run(makeStartCommandArgs())
              then {
                  code shouldBe 2
                  verifySequence { console.error(FAILURE_LINE) }
              }
          }
      }
  })
  ```
  `ROOT_HELP` — как `TASK_HELP` в задаче 7: отступы от первой колонки файла; расхождение только в раскладке Clikt — поправить константу по фактическому выводу. `task` без аргументов: Clikt бросает `PrintHelpMessage(error = true)` со `statusCode` 0 (`CommandLineParser.kt:165`, `exceptions.kt:46`) — код 0, как у прежнего `Task.kt:28`.
  Подготовка папки `child` — единственная файловая операция теста: `-C` проверяет папку на диске (KT-TEST-6, зависимость от файлов; принято планом).
- [x] 2. Запустить `./gradlew :app:test --tests '*TaskLauncherSpec*'` — падает: `Unresolved reference 'TaskCommand'`. (красный прогон не наблюдался: файлы тестов и кода записаны до запуска)
- [x] 3. Минимальный код. `TaskCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.obj
  import com.github.ajalt.clikt.core.subcommands
  import com.github.ajalt.clikt.parameters.options.check
  import com.github.ajalt.clikt.parameters.options.convert
  import com.github.ajalt.clikt.parameters.options.default
  import com.github.ajalt.clikt.parameters.options.option
  import java.nio.file.Path
  import kotlin.io.path.isDirectory

  private const val HELP = "механика процесса: ветки, PR, доска"

  /**
   * Корень `task`: опция `-C <папка>`, как у `git -C`, и подкоманды из графа. Папка — в контексте Clikt: подкоманда
   * берёт её `requireObject` и строит от неё рабочий граф.
   */
  class TaskCommand(
      launch: Launch,
      commands: Set<CoreCliktCommand>,
  ) : CoreCliktCommand(name = "task") {

      private val directory: Path by option(
          "-C",
          metavar = "<папка>",
          help = "работать в указанной папке, как git -C",
      ).convert { value -> launch.directory.resolve(value) }
          .default(launch.directory)
          .check(message = "нет такой папки — проверьте путь") { path -> path.isDirectory() }

      init {
          // Порядок набора Dagger не гарантирован — справка по имени.
          subcommands(commands.sortedBy { command -> command.commandName })
      }

      override fun help(context: Context): String {
          return HELP
      }

      override fun run() {
          currentContext.obj = directory
      }
  }
  ```
  `TaskLauncher.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.PrintHelpMessage
  import com.github.ajalt.clikt.core.ProgramResult
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.parse

  /**
   * Запуск `task`: разбор корнем Clikt, ошибки — в код выхода (0 — сделано, 1 — отказ, 2 — сбой). Ошибка разбора —
   * одна строка в stderr; стектрейс сбоя — только при [isDebug] (`TASK_DEBUG=1`).
   */
  class TaskLauncher(
      private val root: TaskCommand,
      private val console: Console,
      private val isDebug: Boolean,
  ) {

      fun run(args: List<String>): Int {
          return try {
              root.parse(args)
              0
          } catch (error: PrintHelpMessage) {
              console.line(root.getFormattedHelp(error).orEmpty())
              error.statusCode
          } catch (error: UsageError) {
              console.error(toLine(error))
              2
          } catch (error: ProgramResult) {
              error.statusCode
          } catch (error: TaskError) {
              report(message = error.message.orEmpty(), error = error)
              error.exitCode
          } catch (@Suppress("TooGenericExceptionCaught") error: RuntimeException) {
              // Граница CLI: любой сбой — в код 2 и одну строку, стектрейс только при TASK_DEBUG=1.
              report(message = "сбой скрипта: $error — подробности: TASK_DEBUG=1", error = error)
              2
          }
      }

      // Справка Clikt с ошибкой — «Usage: …», пустая строка, «Error: …»: в stderr — одна строка ошибки.
      private fun toLine(error: UsageError): String {
          return root.getFormattedHelp(error).orEmpty()
              .lines()
              .last()
      }

      private fun report(message: String, error: Exception) {
          console.error(message)
          if (isDebug) {
              console.error(error.stackTraceToString())
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*TaskLauncherSpec*'` — зелёный.
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`; `ReturnCount` или `LongMethod` у `run` — вынести ветку в приватную функцию с именем по смыслу.
- [x] 6. Коммит — корень, запуск и спека вместе.

### Задача 7: корень в графе и тест справки
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt`, `LegacyCliModule.kt`
- Изменить: `.../task/graph/TaskComponent.kt` — модули, `getTaskCommand()`, `getLauncher()`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — запуск через `TaskLauncher`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/TaskComponentSpec.kt`, `TaskComponentSpecData.kt`

- [x] 1. Падающий тест. `TaskComponentSpecData.kt` (рядом с `WorkspaceComponentSpecData.kt` того же пакета: `makeWorkDirectory`, `makeLaunch` — оттуда):
  ```kotlin
  package io.github.nakulov.standards.task.graph

  // Полная справка task: команда без регистрации в графе или лишняя — расхождение со строкой Commands.
  const val TASK_HELP = """Usage: task [<options>] <command> [<args>]...

    механика процесса: ветки, PR, доска

  Options:
    -C=<папка>  работать в указанной папке, как git -C
    -h, --help  Show this message and exit

  Commands:
    commit   --message-file <файл> — коммит по шаблону задачи плана: файлы — из раздела «Файлы:»
    done     — после слияния PR: свежий dev, ветка удалена, статус Done
    final    <N> --title «…» --body-file <файл> [--check «команда»]… — итоговый PR task/<N>-final → dev из long/<N>-…
    groomed  <N> — задача из Backlog в Groomed: груминг закончен
    new      <тип> --title «…» --body-file <файл> [--parent N] [--blocked-by N,N] — задача по шаблону типа в Backlog
    plan     <N> <slug> [--long] --issue-parts <файл> — план plans/<slug>.md в ветку задачи; задача из Backlog — в Groomed
    pr       --title «…» --body-file <файл> [--check «команда»]… [--part] | --ready — черновик PR по шаблону; --ready — к ревью
    setup    [--check | --confirm] — настройка репозитория по стандарту; --check — только сверить: 0 — соответствует, 1 — отклонения
    stage    create --title «…» --body-file <файл> [--due ГГГГ-ММ-ДД] — веха этапа по шаблону
    start    <N> <slug> [--long | --from long/<M>-…] [--worktree] — ветка task/<N>-<slug> от origin/dev, статус In progress; --worktree — в копии .worktrees/<slug>
    update   — поставить последнюю версию task из GitHub Packages"""
  ```
  Отступы строк константы — от первой колонки файла (без отступа блока плана). Строки справки длиннее 120 символов — внутри raw-строки: `MaxLineLength` их не считает (`excludeRawStrings`, по умолчанию). Если detekt всё же упал по длине строки на константе — ⚠️ ошибка в плане, `@Suppress` не ставить. Раскладку колонок задаёт Clikt (`PlaintextHelpFormatter`): если тест упал только на пробелах или на виде `-C=<папка>`, а набор и тексты команд совпали — поправить константу по фактическому выводу, код не менять.
  `TaskComponentSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  class TaskComponentSpec : BehaviorSpec({
      val component = DaggerTaskComponent.builder()
          .launchModule(LaunchModule(makeLaunch(makeWorkDirectory())))
          .build()

      shouldReturnTest(expected = TASK_HELP) {
          component.getTaskCommand()
              .getFormattedHelp()
      }
  })
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*TaskComponentSpec*'` — падает: `Unresolved reference 'getTaskCommand'`.
- [x] 3. Минимальный код. `LegacyCliModule.kt` (строки — из `override val usage` прежних команд, `scripts/src/main/kotlin/…/command/*Command.kt`, `install/UpdateCommand.kt:22`):
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import com.github.ajalt.clikt.core.CoreCliktCommand
  import dagger.Module
  import dagger.Provides
  import dagger.multibindings.ElementsIntoSet
  import dagger.multibindings.IntoSet
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.LegacyCommand
  import io.github.nakulov.standards.task.cli.LegacySetupCommand

  // Справка прежних команд без рабочего графа: Command.usage — свойство экземпляра. Подзадача перевода команды убирает
  // её строку и добавляет свою Clikt-команду @IntoSet.
  private val LEGACY_USAGES = mapOf(
      "commit" to "--message-file <файл> — коммит по шаблону задачи плана: файлы — из раздела «Файлы:»",
      "done" to "— после слияния PR: свежий dev, ветка удалена, статус Done",
      "final" to "<N> --title «…» --body-file <файл> [--check «команда»]… — итоговый PR task/<N>-final → dev из " +
          "long/<N>-…",
      "groomed" to "<N> — задача из Backlog в Groomed: груминг закончен",
      "new" to "<тип> --title «…» --body-file <файл> [--parent N] [--blocked-by N,N] — задача по шаблону типа в " +
          "Backlog",
      "plan" to "<N> <slug> [--long] --issue-parts <файл> — план plans/<slug>.md в ветку задачи; задача из Backlog — " +
          "в Groomed",
      "pr" to "--title «…» --body-file <файл> [--check «команда»]… [--part] | --ready — черновик PR по шаблону; " +
          "--ready — к ревью",
      "stage" to "create --title «…» --body-file <файл> [--due ГГГГ-ММ-ДД] — веха этапа по шаблону",
      "start" to "<N> <slug> [--long | --from long/<M>-…] [--worktree] — ветка task/<N>-<slug> от origin/dev, статус " +
          "In progress; --worktree — в копии .worktrees/<slug>",
      "update" to "— поставить последнюю версию task из GitHub Packages",
  )

  /** Прежние команды и `setup` в наборе подкоманд корня — обёртками, пока их не перевели подзадачи эпика #107. */
  @Module
  object LegacyCliModule {

      @Provides
      @ElementsIntoSet
      fun provideLegacyCommands(component: TaskComponent, console: Console): Set<CoreCliktCommand> {
          return LEGACY_USAGES.map { (name, usage) ->
              LegacyCommand(
                  name = name,
                  usage = usage,
                  component = component,
                  console = console,
              )
          }
              .toSet()
      }

      @Provides
      @IntoSet
      fun provideSetup(component: TaskComponent): CoreCliktCommand {
          return LegacySetupCommand(component)
      }
  }
  ```
  `CliModule.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import com.github.ajalt.clikt.core.CoreCliktCommand
  import dagger.Module
  import dagger.Provides
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.cli.TaskCommand
  import io.github.nakulov.standards.task.cli.TaskLauncher

  /** Корень `task` над набором подкоманд и его запуск. */
  @Module
  object CliModule {

      @Provides
      fun provideTaskCommand(launch: Launch, commands: Set<@JvmSuppressWildcards CoreCliktCommand>): TaskCommand {
          return TaskCommand(launch, commands)
      }

      @Provides
      fun provideLauncher(
          root: TaskCommand,
          console: Console,
          launch: Launch,
      ): TaskLauncher {
          return TaskLauncher(
              root,
              console,
              isDebug = launch.debug,
          )
      }
  }
  ```
  `TaskComponent.kt`:
  ```kotlin
  @Component(modules = [LaunchModule::class, CliModule::class, LegacyCliModule::class])
  interface TaskComponent {

      fun getTaskCommand(): TaskCommand

      fun getLauncher(): TaskLauncher

      fun createWorkspace(module: WorkspaceModule): WorkspaceComponent
  }
  ```
  (импорты `io.github.nakulov.standards.task.cli.TaskCommand`, `TaskLauncher`; KDoc — как в задаче 2, плюс «и набор подкоманд корня».)
  `Main.kt` — `main` и импорты; `readLaunch()` — `TaskLauncher::class.java` вместо `Task::class.java` (`Main.kt:98`):
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.task.graph.DaggerTaskComponent
  import io.github.nakulov.standards.task.graph.LaunchModule
  import java.nio.file.Path
  import kotlin.system.exitProcess

  private const val DEBUG_ON = "1"

  /**
   * Точка входа `task`: окружение — [readLaunch], разбор, команды и коды выхода — [TaskLauncher] из графа Dagger.
   * Шаблоны плагина — от папки установки ([findPluginRoot]).
   */
  fun main(args: Array<String>) {
      val component = DaggerTaskComponent.builder()
          .launchModule(LaunchModule(readLaunch()))
          .build()
      exitProcess(component.getLauncher().run(args.toList()))
  }
  ```
- [x] 4. Запустить `./gradlew :app:test` — зелёный.
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — модули корня, `Main.kt` и спека вместе.

### Задача 6а: тесты корня по слоям
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/RootCommand.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/TaskCommand.kt` — реализует `RootCommand`, `execute`
- Изменить: `.../task/cli/TaskLauncher.kt` — корень — `RootCommand`, вызов `execute`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/TaskCommandSpec.kt`, `TaskCommandSpecData.kt`
- Изменить: `.../task/cli/TaskLauncherSpec.kt`, `TaskLauncherSpecData.kt` — моки корня и консоли
- Изменить: `.../task/cli/LegacyCommandSpec.kt` — папка из контекста в `WorkspaceModule`; `LegacyCommandSpecData.kt` — комментарий об общих данных
- Граф (`CliModule.kt`, `TaskComponent.kt`), `Main.kt`, `TaskComponentSpec` — без изменений: `provideLauncher(root: TaskCommand, …)` передаёт `TaskCommand` как `RootCommand`, новой привязки Dagger не нужно.

Задача 6 закрыта как есть; 6а — правка по ревью PR #214: запуск (`TaskLauncher`) проверяется на моках, разбор (`TaskCommand`) — на настоящем Clikt. Случаи прежней `TaskLauncherSpec` переходят без потерь; новые — `ProgramResult`, `TaskError.Failure`, `TASK_DEBUG=1`, «без `-C`», порядок подкоманд в справке.

- [x] 1. Падающие тесты. `TaskLauncherSpecData.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.PrintHelpMessage
  import com.github.ajalt.clikt.core.ProgramResult
  import com.github.ajalt.clikt.core.UsageError

  const val PRINTED_HELP = "Usage: task start [<options>]"
  const val USAGE_LINE = "Error: got unexpected extra argument (x)"
  const val PROGRAM_RESULT_CODE = 1
  const val REFUSAL_MESSAGE = "#164 не в Groomed — сначала task groomed 164"
  const val COMMAND_FAILURE_MESSAGE = "gh не ответил — проверьте сеть"
  const val FAILURE_MESSAGE = "сломалось"
  const val FAILURE_LINE = "сбой скрипта: java.lang.IllegalStateException: сломалось — подробности: TASK_DEBUG=1"

  // Текст стектрейса исключения без кадров стека (см. makeScriptFailure): «класс: сообщение» и перевод строки.
  const val FAILURE_TRACE = "java.lang.IllegalStateException: сломалось\n"

  // Справка Clikt с ошибкой разбора — «Usage: …», пустая строка, «Error: …»: в stderr идёт только последняя строка.
  const val USAGE_HELP = """Usage: task start [<options>]

  Error: got unexpected extra argument (x)"""

  fun makeTaskArgs(): List<String> {
      return listOf("start", "x")
  }

  fun makeHelpMessage(): PrintHelpMessage {
      return PrintHelpMessage(context = null)
  }

  fun makeUsageError(): UsageError {
      return UsageError(message = "got unexpected extra argument (x)")
  }

  fun makeProgramResult(): ProgramResult {
      return ProgramResult(statusCode = PROGRAM_RESULT_CODE)
  }

  fun makeRefusal(): TaskError {
      return TaskError.Refusal(message = REFUSAL_MESSAGE)
  }

  fun makeCommandFailure(): TaskError {
      return TaskError.Failure(message = COMMAND_FAILURE_MESSAGE)
  }

  // Без кадров стека: текст стектрейса не зависит от места создания исключения и сверяется с FAILURE_TRACE.
  fun makeScriptFailure(): IllegalStateException {
      val failure = IllegalStateException(FAILURE_MESSAGE)
      failure.stackTrace = emptyArray()
      return failure
  }
  ```
  `TaskLauncherSpec.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.confirmVerified
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class TaskLauncherSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val root = mockk<RootCommand>()
      val console = mockk<Console>(relaxUnitFun = true)
      val launcher = TaskLauncher(
          root,
          console,
          isDebug = false,
      )

      given(name = "команда выполнена") {
          justRun { root.execute(makeTaskArgs()) }
          `when` {
              val code = launcher.run(makeTaskArgs())
              then {
                  code shouldBe 0
                  verifySequence { root.execute(makeTaskArgs()) }
                  confirmVerified(console)
              }
          }
      }

      given(name = "справка") {
          val error = makeHelpMessage()
          every { root.execute(makeTaskArgs()) } throws error
          every { root.getFormattedHelp(error) } returns PRINTED_HELP
          `when` {
              val code = launcher.run(makeTaskArgs())
              then {
                  code shouldBe 0
                  verifySequence { console.line(PRINTED_HELP) }
              }
          }
      }

      given(name = "ошибка разбора") {
          val error = makeUsageError()
          every { root.execute(makeTaskArgs()) } throws error
          every { root.getFormattedHelp(error) } returns USAGE_HELP
          `when` {
              val code = launcher.run(makeTaskArgs())
              then {
                  code shouldBe 2
                  verifySequence { console.error(USAGE_LINE) }
              }
          }
      }

      given(name = "команда вернула свой код") {
          every { root.execute(makeTaskArgs()) } throws makeProgramResult()
          `when` {
              val code = launcher.run(makeTaskArgs())
              then {
                  code shouldBe PROGRAM_RESULT_CODE
                  confirmVerified(console)
              }
          }
      }

      withGivens(
          nameFn = { case -> "ошибка команды: ${case.arg2}" },
          case(arg1 = makeRefusal(), arg2 = REFUSAL_MESSAGE, arg3 = 1),
          case(arg1 = makeCommandFailure(), arg2 = COMMAND_FAILURE_MESSAGE, arg3 = 2),
      ) { error, line, expected ->
          every { root.execute(makeTaskArgs()) } throws error
          `when` {
              val code = launcher.run(makeTaskArgs())
              then {
                  code shouldBe expected
                  verifySequence { console.error(line) }
              }
          }
      }

      given(name = "сбой скрипта") {
          every { root.execute(makeTaskArgs()) } throws makeScriptFailure()
          `when` {
              val code = launcher.run(makeTaskArgs())
              then {
                  code shouldBe 2
                  verifySequence { console.error(FAILURE_LINE) }
              }
          }
      }

      given(name = "сбой скрипта при TASK_DEBUG=1") {
          val debugLauncher = TaskLauncher(
              root,
              console,
              isDebug = true,
          )
          every { root.execute(makeTaskArgs()) } throws makeScriptFailure()
          `when` {
              val code = debugLauncher.run(makeTaskArgs())
              then {
                  code shouldBe 2
                  verifySequence {
                      console.error(FAILURE_LINE)
                      console.error(FAILURE_TRACE)
                  }
              }
          }
      }
  })
  ```
  `TaskCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.CoreNoOpCliktCommand
  import java.nio.file.Path

  const val UPDATE = "update"
  const val CHILD_DIRECTORY = "child"
  const val MISSING_DIRECTORY = "missing"

  // Справка Clikt с ошибкой разбора корня — «Usage: …», пустая строка, «Error: …»; запуск печатает последнюю строку.
  const val NO_DIRECTORY_HELP = """Usage: task [<options>] <command> [<args>]...

  Error: option -C requires a value"""
  const val MISSING_DIRECTORY_HELP = """Usage: task [<options>] <command> [<args>]...

  Error: invalid value for -C: нет такой папки — проверьте путь"""
  const val UNKNOWN_COMMAND_HELP = """Usage: task [<options>] <command> [<args>]...

  Error: no such subcommand nope"""

  // Справка корня с подкомандами без описаний: её печатают и `task` без аргументов, и `task --help`; команды — по имени.
  const val ROOT_HELP = """Usage: task [<options>] <command> [<args>]...

    механика процесса: ветки, PR, доска

  Options:
    -C=<папка>  работать в указанной папке, как git -C
    -h, --help  Show this message and exit

  Commands:
    start
    update"""

  fun makeLaunch(directory: Path): Launch {
      return Launch(
          directory = directory,
          debug = false,
          home = directory,
          path = "",
          tempDirectory = directory,
          pluginRoot = directory,
      )
  }

  // Подкоманды — настоящие команды Clikt без действий: спека проверяет корень, а не подкоманду.
  fun makeUpdateCommand(): CoreCliktCommand {
      return CoreNoOpCliktCommand(name = UPDATE)
  }

  fun makeStartCommand(): CoreCliktCommand {
      return CoreNoOpCliktCommand(name = START)
  }

  fun makeNoArgs(): List<String> {
      return emptyList()
  }

  fun makeHelpArgs(): List<String> {
      return listOf(element = "--help")
  }

  fun makeNoDirectoryArgs(): List<String> {
      return listOf(element = "-C")
  }

  fun makeMissingDirectoryArgs(): List<String> {
      return listOf("-C", MISSING_DIRECTORY, START)
  }

  fun makeUnknownCommandArgs(): List<String> {
      return listOf(element = "nope")
  }

  fun makeChildStartArgs(): List<String> {
      return listOf("-C", CHILD_DIRECTORY, START)
  }

  fun makeStartCommandArgs(): List<String> {
      return listOf(element = START)
  }
  ```
  Отступы строк raw-констант (`USAGE_HELP`, `*_HELP`, `ROOT_HELP`) — от первой колонки файла (без отступа блока плана). Тексты справки сверены запуском Clikt 5.2.1: подкоманда без описания — строка `  start` без хвостовых пробелов.
  `TaskCommandSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.PrintHelpMessage
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.obj
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import kotlin.io.path.createDirectory

  class TaskCommandSpec : BehaviorSpec({
      // Корень Clikt хранит контекст разбора, а случай с -C создаёт папку: каждому случаю — свой корень и своя папка.
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeWorkDirectory()
      // update раньше start: справка ставит команды по имени, а не по порядку набора.
      val root = TaskCommand(
          launch = makeLaunch(directory),
          commands = setOf(makeUpdateCommand(), makeStartCommand()),
      )

      withGivens(
          nameFn = { case -> "аргументы корня: ${case.arg1}" },
          case(arg1 = makeNoDirectoryArgs(), arg2 = NO_DIRECTORY_HELP),
          case(arg1 = makeMissingDirectoryArgs(), arg2 = MISSING_DIRECTORY_HELP),
          case(arg1 = makeUnknownCommandArgs(), arg2 = UNKNOWN_COMMAND_HELP),
      ) { args, help ->
          `when` {
              val error = shouldThrow<UsageError> {
                  root.execute(args)
              }
              then {
                  root.getFormattedHelp(error) shouldBe help
              }
          }
      }

      withGivens(
          nameFn = { case -> "справка: ${case.arg1}" },
          case(arg1 = makeNoArgs()),
          case(arg1 = makeHelpArgs()),
      ) { args ->
          `when` {
              val error = shouldThrow<PrintHelpMessage> {
                  root.execute(args)
              }
              then {
                  error.statusCode shouldBe 0
                  root.getFormattedHelp(error) shouldBe ROOT_HELP
              }
          }
      }

      given(name = "-C с относительной папкой") {
          val child = directory.resolve(CHILD_DIRECTORY)
              .createDirectory()
          `when` {
              root.execute(makeChildStartArgs())
              then {
                  root.currentContext.obj shouldBe child
              }
          }
      }

      given(name = "без -C") {
          `when` {
              root.execute(makeStartCommandArgs())
              then {
                  root.currentContext.obj shouldBe directory
              }
          }
      }
  })
  ```
  `LegacyCommandSpecData.kt:6-7` — комментарий об общих данных:
  ```kotlin
  // Общие данные спек пакета cli: makeWorkDirectory берут и LegacySetupCommandSpec, TaskCommandSpec; START — и
  // TaskCommandSpec.
  ```
  `LegacyCommandSpec.kt:43` — проверка папки, которую раньше давала `TaskLauncherSpec` («-C с относительной папкой» → `createWorkspace`): `component.createWorkspace(any())` в `verifySequence` заменить на
  ```kotlin
                      component.createWorkspace(match { module -> module.directory == directory })
  ```
  (заглушка `every { createWorkspace(any()) }` в моке остаётся). Этот случай зелёный и до кода — он ужесточает проверку, а не требует нового кода.
- [x] 2. Запустить `./gradlew :app:test --tests '*TaskLauncherSpec*' --tests '*TaskCommandSpec*'` — падает компиляция тестов: `Unresolved reference 'RootCommand'` (`TaskLauncherSpec`), `Unresolved reference 'execute' on receiver of type 'TaskCommand'` (`TaskCommandSpec`).
- [x] 3. Код. `RootCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.CliktError

  /**
   * Корень разбора `task` для [TaskLauncher]: выполнить аргументы и дать справку по ошибке Clikt. Свой интерфейс, а не
   * класс Clikt: запуск проверяется моком корня, разбор — спекой [TaskCommand]. [getFormattedHelp] — с сигнатурой
   * `BaseCliktCommand.getFormattedHelp`: [TaskCommand] реализует её унаследованной функцией Clikt.
   */
  interface RootCommand {

      fun execute(args: List<String>)

      fun getFormattedHelp(error: CliktError?): String?
  }
  ```
  `TaskCommand.kt` — целиком (новое: импорт `parse`, супертип `RootCommand`, KDoc про `execute`, `override fun execute`):
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.obj
  import com.github.ajalt.clikt.core.parse
  import com.github.ajalt.clikt.core.subcommands
  import com.github.ajalt.clikt.parameters.options.check
  import com.github.ajalt.clikt.parameters.options.convert
  import com.github.ajalt.clikt.parameters.options.default
  import com.github.ajalt.clikt.parameters.options.option
  import java.nio.file.Path
  import kotlin.io.path.isDirectory

  private const val HELP = "механика процесса: ветки, PR, доска"

  /**
   * Корень `task`: опция `-C <папка>`, как у `git -C`, и подкоманды из графа. Папка — в контексте Clikt: подкоманда
   * берёт её `requireObject` и строит от неё рабочий граф. [execute] — разбор Clikt `parse`.
   */
  class TaskCommand(
      launch: Launch,
      commands: Set<CoreCliktCommand>,
  ) : CoreCliktCommand(name = "task"),
      RootCommand {

      private val directory: Path by option(
          "-C",
          metavar = "<папка>",
          help = "работать в указанной папке, как git -C",
      ).convert { value -> launch.directory.resolve(value) }
          .default(launch.directory)
          .check(message = "нет такой папки — проверьте путь") { path -> path.isDirectory() }

      init {
          // Порядок набора Dagger не гарантирован — справка по имени.
          subcommands(commands.sortedBy { command -> command.commandName })
      }

      override fun help(context: Context): String {
          return HELP
      }

      override fun run() {
          currentContext.obj = directory
      }

      override fun execute(args: List<String>) {
          parse(args)
      }
  }
  ```
  `TaskLauncher.kt` — убрать импорт `com.github.ajalt.clikt.core.parse`; в KDoc «разбор корнем Clikt» → «разбор корнем [root]»; конструктор и первая строка `try`:
  ```kotlin
  class TaskLauncher(
      private val root: RootCommand,
      private val console: Console,
      private val isDebug: Boolean,
  ) {

      fun run(args: List<String>): Int {
          return try {
              root.execute(args)
              0
  ```
  Остальное в `TaskLauncher.kt` — без изменений, `@Suppress("TooGenericExceptionCaught")` остаётся единственным подавлением.
- [x] 4. Запустить `./gradlew :app:test --tests '*TaskLauncherSpec*' --tests '*TaskCommandSpec*' --tests '*LegacyCommandSpec*'` — зелёный (8 + 7 + 1 случай).
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL` (`kspKotlin` собирает граф с прежним `CliModule`; падение `ClassSignature` у `TaskCommand` — супертипы не по ktlint_official: `) : CoreCliktCommand(name = "task"),` и `RootCommand {` с новой строки).
- [x] 6. Коммит — интерфейс корня, `TaskCommand`, `TaskLauncher` и спеки вместе.

### Приёмка
- [x] Корень Clikt: `task --help` — справка со всеми командами; `task -C` — `Error: option -C requires a value`, код 2; `task -C /нет start` — код 2, одна строка
- [x] `task -C <папка> start …`, `task setup --check` (код 0/1) — как до PR
- [x] Набор команд против справки — `TaskComponentSpec` зелёный
- [x] Запуск — на моке корня (`TaskLauncherSpec`: все ветки `run`, вкл. `ProgramResult` и `TASK_DEBUG=1`), разбор — на настоящем Clikt (`TaskCommandSpec`); случаи прежней `TaskLauncherSpec` — без потерь
- [x] `./gradlew build` — зелёный

## PR 4: действия по областям
**Объём:** `scripts/core/`, `scripts/adapters/` — действия и исполнитель; ≈ 11 файлов

### Задача 8: действия области GitHub в ядре
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Action.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TransitionRow.kt:37`, `scripts/core/src/test/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycleSpecData.kt:9`
- Переименовать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/ActionSpec.kt` → `GitHubActionSpec.kt`

- [x] 1. Тест под новую сигнатуру (рефакторинг): `git mv` `ActionSpec.kt` → `GitHubActionSpec.kt`, класс `GitHubActionSpec`, `Action.MoveCard` → `GitHubAction.MoveCard`; проверки прежние:
  ```kotlin
  class GitHubActionSpec : BehaviorSpec({
      val moveCard = GitHubAction.MoveCard(issue = 163, status = Status.IN_REVIEW)
      // три shouldReturnTest — без изменений
  })
  ```
  `TaskLifecycleSpecData.kt:9` — `GitHubAction.MoveCard(issue = TASK_NUMBER, status = status)`, импорт `io.github.nakulov.standards.action.GitHubAction`.
- [x] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Unresolved reference 'GitHubAction'`.
- [x] 3. Код. `Action.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  /**
   * Действие команды — данные: что изменить во внешнем мире. Выполняет [ActionExecutor]: после успеха печатает
   * [report], при `--dry-run` — только [describe]. Типы — в sealed-интерфейсе своей области ([GitHubAction]), каждая
   * область — своим файлом и своим обработчиком исполнителя: новый тип не правит общий `when`.
   */
  interface Action {

      /** Удаляющее действие — режимы setup спрашивают подтверждение. */
      val isDestructive: Boolean

      /** Что будет сделано — строка `--dry-run`. */
      fun describe(): String

      /** Что сделано — строка после выполнения. */
      fun report(): String
  }
  ```
  `GitHubAction.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  import io.github.nakulov.standards.lifecycle.Status

  /** Действия области GitHub и доски проекта: задачи, PR, карточки. */
  sealed interface GitHubAction : Action {

      /** Перевести карточку задачи [issue] в [status]. */
      data class MoveCard(
          val issue: Int,
          val status: Status,
          override val isDestructive: Boolean = false,
      ) : GitHubAction {

          override fun describe(): String {
              return "перевести #$issue в «${status.title}»"
          }

          override fun report(): String {
              return "#$issue → ${status.title}"
          }
      }
  }
  ```
  `TransitionRow.kt:37` — `GitHubAction.MoveCard(issue = issue, status = to)`, импорт `GitHubAction` вместо `Action`, если `Action` в файле больше не нужен.
- [x] 4. Запустить `./gradlew :core:test` — зелёный.
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог 100).
- [x] 6. Коммит — `:adapters` после этой задачи не компилируется до задачи 9: задачи 8 и 9 — один коммит (рефакторинг одной сигнатуры через модули); отметить оба пункта.

### Задача 9: исполнитель-маршрутизатор
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt`
- Изменить: `.../task/action/AdapterActionExecutor.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt`
- Изменить: `.../task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt`

- [x] 1. Падающие тесты. `GitHubActionHandlerSpecData.kt` — перенос из `AdapterActionExecutorSpecData.kt`: `ISSUE`, `NODE_ID`, `IN_PROGRESS`, `makeItem()`; новое:
  ```kotlin
  fun makeMoveToInProgress(): GitHubAction.MoveCard {
      return GitHubAction.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS)
  }
  ```
  `GitHubActionHandlerSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.github.Issues
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GitHubActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val issues = mockk<Issues> {
          every { nodeId(ISSUE) } returns NODE_ID
      }
      val board = mockk<Board> {
          every { item(issue = ISSUE, nodeId = NODE_ID) } returns makeItem()
      }
      val handler = GitHubActionHandler(issues, board)

      given(name = "перевод карточки") {
          justRun { board.move(makeItem(), status = IN_PROGRESS) }
          `when` {
              handler.perform(makeMoveToInProgress())
              then {
                  verifySequence {
                      issues.nodeId(ISSUE)
                      board.item(issue = ISSUE, nodeId = NODE_ID)
                      board.move(makeItem(), status = IN_PROGRESS)
                  }
              }
          }
      }
  })
  ```
  `AdapterActionExecutorSpecData.kt` — константы `ISSUE`, `NODE_ID`, `IN_PROGRESS`, `makeItem()`, `makeNextItem()`, `NEXT_NODE_ID` уходят (часть — в данные обработчика); остаются и меняются:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.cli.TaskError

  const val NEXT_ISSUE = 164
  const val MOVED_REPORT = "#186 → In progress"
  const val NEXT_MOVED_REPORT = "#164 → Done"
  const val MOVE_DESCRIPTION = "перевести #186 в «In progress»"
  const val NEXT_MOVE_DESCRIPTION = "перевести #164 в «Done»"
  const val MOVE_FAILURE_MESSAGE = "на доске нет статуса «Done» — статусы по стандарту: Backlog, Groomed"
  const val UNKNOWN_AREA_MESSAGE = "нет обработчика действия «удалить всё» — область без обработчика в " +
      "AdapterActionExecutor"
  const val UNKNOWN_DESCRIPTION = "удалить всё"

  fun makeMove(): GitHubAction.MoveCard {
      return GitHubAction.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS)
  }

  fun makeNextMove(): GitHubAction.MoveCard {
      return GitHubAction.MoveCard(issue = NEXT_ISSUE, status = Status.DONE)
  }

  fun makeTwoMoves(): List<Action> {
      return listOf(makeMove(), makeNextMove())
  }

  fun makeMoveFailure(): TaskError.Failure {
      return TaskError.Failure(message = MOVE_FAILURE_MESSAGE)
  }
  ```
  `AdapterActionExecutorSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.types.shouldBeSameInstanceAs
  import io.mockk.confirmVerified
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class AdapterActionExecutorSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHubActionHandler>()
      val console = mockk<Console>(relaxUnitFun = true)
      val executor = AdapterActionExecutor(gitHub, console)

      given(name = "два действия области GitHub") {
          justRun { gitHub.perform(makeMove()) }
          justRun { gitHub.perform(makeNextMove()) }
          `when` {
              executor.execute(actions = makeTwoMoves(), isDryRun = false)
              then {
                  verifySequence {
                      gitHub.perform(makeMove())
                      console.line(MOVED_REPORT)
                      gitHub.perform(makeNextMove())
                      console.line(NEXT_MOVED_REPORT)
                  }
              }
          }
      }

      given(name = "--dry-run") {
          `when` {
              executor.execute(actions = makeTwoMoves(), isDryRun = true)
              then {
                  verifySequence {
                      console.line(MOVE_DESCRIPTION)
                      console.line(NEXT_MOVE_DESCRIPTION)
                  }
                  confirmVerified(gitHub)
              }
          }
      }

      given(name = "второе действие упало") {
          val failure = makeMoveFailure()
          justRun { gitHub.perform(makeMove()) }
          every { gitHub.perform(makeNextMove()) } throws failure
          `when` {
              val error = shouldThrow<TaskError.Failure> {
                  executor.execute(actions = makeTwoMoves(), isDryRun = false)
              }
              then {
                  error shouldBeSameInstanceAs failure
                  verifySequence {
                      gitHub.perform(makeMove())
                      console.line(MOVED_REPORT)
                      gitHub.perform(makeNextMove())
                  }
              }
          }
      }

      given(name = "действие области без обработчика") {
          val action = mockk<Action> {
              every { describe() } returns UNKNOWN_DESCRIPTION
          }
          shouldThrowWithMessageTest<TaskError.Failure>(message = UNKNOWN_AREA_MESSAGE) {
              executor.execute(actions = listOf(action), isDryRun = false)
          }
      }

      given(name = "пустой список действий") {
          `when` {
              executor.execute(actions = emptyList(), isDryRun = false)
              then {
                  confirmVerified(gitHub, console)
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*ActionHandlerSpec*' --tests '*AdapterActionExecutorSpec*'` — падает: `Unresolved reference 'GitHubActionHandler'`.
- [x] 3. Код. `GitHubActionHandler.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.github.Issues
  import jakarta.inject.Inject

  /** Выполнение действий области GitHub и доски. Новый тип [GitHubAction] — ветка здесь и случай в спеке. */
  class GitHubActionHandler
  @Inject constructor(
      private val issues: Issues,
      private val board: Board,
  ) {

      fun perform(action: GitHubAction) {
          when (action) {
              is GitHubAction.MoveCard -> moveCard(action)
          }
      }

      private fun moveCard(action: GitHubAction.MoveCard) {
          val item = board.item(issue = action.issue, nodeId = issues.nodeId(action.issue))
          board.move(item, status = action.status.title)
      }
  }
  ```
  `AdapterActionExecutor.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.TaskError
  import jakarta.inject.Inject

  /**
   * Исполнитель действий решения: маршрутизатор по обработчикам областей. Сбой останавливает выполнение на первом
   * действии: ошибка адаптера идёт дальше без обёртки, отката нет — повтор команды заново читает факты. Новая область —
   * свой sealed-интерфейс в `:core`, свой обработчик и ветка здесь.
   */
  class AdapterActionExecutor
  @Inject constructor(
      private val gitHub: GitHubActionHandler,
      private val console: Console,
  ) : ActionExecutor {

      override fun execute(actions: List<Action>, isDryRun: Boolean) {
          for (action in actions) {
              if (isDryRun) {
                  console.line(action.describe())
              } else {
                  perform(action)
                  console.line(action.report())
              }
          }
      }

      // Action — не sealed (области в своих файлах, KT-NAME-3): тип без обработчика ловится здесь, а не компилятором.
      private fun perform(action: Action) {
          if (action is GitHubAction) {
              gitHub.perform(action)
          } else {
              throw TaskError.Failure(
                  message = "нет обработчика действия «${action.describe()}» — область без обработчика в " +
                      "AdapterActionExecutor",
              )
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test` — зелёный.
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL` (порог `:adapters` — 99).
- [x] 6. Коммит — задачи 8 и 9 вместе (см. задачу 8, шаг 6).

### Приёмка
- [x] `Action` — обычный интерфейс; `MoveCard` — в `GitHubAction`; исполнитель — маршрутизатор с `GitHubActionHandler`
- [x] Крайние случаи: действие без области — сбой с текстом; сбой второго действия останавливает выполнение
- [x] `./gradlew build` — зелёный

## PR 5: порт фактов по областям
**Объём:** `scripts/core/`, `scripts/adapters/` — порт фактов и его адаптеры; ≈ 9 файлов

### Задача 10: порт фактов по областям
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt`, `GitHubFactSource.kt`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:19`, `AdapterFactSource.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt`
- Переименовать: `scripts/adapters/src/test/.../task/fact/AdapterFactSourceSpecData.kt` → `GitHubFactsSpecData.kt`
- Создать: `scripts/adapters/src/test/.../task/fact/GitHubFactsSpec.kt`
- Изменить: `scripts/adapters/src/test/.../task/fact/AdapterFactSourceSpec.kt`

- [x] 1. Падающие тесты. `git mv AdapterFactSourceSpecData.kt GitHubFactsSpecData.kt` — содержимое без изменений. `GitHubFactsSpec.kt` — перенос случаев `getTask` и `findPullRequest` из `AdapterFactSourceSpec.kt:45-117` как есть, объект проверки — `facts`:
  ```kotlin
  class GitHubFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val issues = mockk<Issues> {
          every { nodeId(ISSUE) } returns NODE_ID
      }
      val pullRequests = mockk<PullRequests>()
      val board = mockk<Board>()
      val facts = GitHubFacts(
          issues,
          pullRequests,
          board,
      )

      // withGivens getTask, withGivens статуса не по стандарту, given «задачи нет на доске», given «gh упал при
      // чтении задачи», shouldReturnTest «у ветки нет PR», withGivens связи в теле PR — из AdapterFactSourceSpec.kt:45-117,
      // source.getTask / source.findPullRequest → facts.getTask / facts.findPullRequest
  })
  ```
  `AdapterFactSourceSpec.kt` — только делегирование:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.standards.fact.Sync
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class AdapterFactSourceSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val git = mockk<GitFacts> {
          every { getWorkspace() } returns makeCleanWorkspace()
          every { getBranch(BRANCH) } returns makeBranch(Sync.SAME)
      }
      val gitHub = mockk<GitHubFacts> {
          every { getTask(ISSUE) } returns makeOpenTaskFacts()
          every { findPullRequest(BRANCH) } returns makeOpenClosingPullRequestFacts()
      }
      val source = AdapterFactSource(git, gitHub)

      shouldReturnTest(expected = makeCleanWorkspace()) {
          source.getWorkspace()
      }

      shouldReturnTest(expected = makeBranch(Sync.SAME), input = BRANCH) { name ->
          source.getBranch(name)
      }

      shouldReturnTest(expected = makeOpenTaskFacts(), input = ISSUE) { number ->
          source.getTask(number)
      }

      shouldReturnTest(expected = makeOpenClosingPullRequestFacts(), input = BRANCH) { branch ->
          source.findPullRequest(branch)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*FactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference 'GitHubFacts'`.
- [x] 3. Код. `GitFactSource.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  /** Факты git для решения команды — только чтение; реализация — в `:adapters`. */
  interface GitFactSource {

      fun getWorkspace(): Workspace

      /** Ветка [name]; `git fetch` — внутри: расхождение с origin считается по свежему origin. */
      fun getBranch(name: String): BranchFacts
  }
  ```
  `GitHubFactSource.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  /** Факты GitHub и доски для решения команды — только чтение; реализация — в `:adapters`. */
  interface GitHubFactSource {

      fun getTask(number: Int): TaskFacts

      /** PR, открытый из ветки [branch], или `null`. */
      fun findPullRequest(branch: String): PullRequestFacts?
  }
  ```
  `FactSource.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  /**
   * Сбор фактов для решения команды — порты областей вместе; реализация — в `:adapters`. Кусок собирается целиком,
   * оболочка команды берёт нужные куски. Новая область — свой порт и строка здесь: порт одной области не растёт до
   * порога `TooManyFunctions`.
   */
  interface FactSource : GitFactSource, GitHubFactSource
  ```
  `GitFacts.kt:19` — `@Inject constructor`, реализует порт:
  ```kotlin
  class GitFacts
  @Inject constructor(
      private val repository: GitRepository,
      private val commits: GitCommits,
      private val worktrees: GitWorktrees,
      private val remote: GitRemote,
      private val branches: GitBranches,
      private val branchBase: GitBranchBase,
  ) : GitFactSource {

      override fun getWorkspace(): Workspace {
  ```
  и `override fun getBranch(name: String): BranchFacts` (KDoc ветки — в порте, у `override` убрать); импорты `io.github.nakulov.standards.fact.GitFactSource`, `jakarta.inject.Inject`. KDoc класса: «Факты git: рабочая папка и ветка.»
  `GitHubFacts.kt` — код из `AdapterFactSource.kt:13-71` под новым классом:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.GitHubFactSource
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.Issues
  import io.github.nakulov.standards.task.github.PullRequests
  import jakarta.inject.Inject

  private const val EPIC = "type:epic"
  private const val CLOSES = "Closes"

  /**
   * Факты GitHub и доски: задача и PR из `gh` и доски. Ошибки адаптеров идут дальше без обёртки: текст `gh` точнее
   * пересказа.
   */
  class GitHubFacts
  @Inject constructor(
      private val issues: Issues,
      private val pullRequests: PullRequests,
      private val board: Board,
  ) : GitHubFactSource {

      override fun getTask(number: Int): TaskFacts {
          val info = issues.info(number)
          val item = board.item(issue = number, nodeId = issues.nodeId(number))
          return TaskFacts(
              number = number,
              isOpen = info.open,
              isEpic = info.type == EPIC,
              openBlockers = info.openBlockers,
              status = toStatus(issue = number, title = item.status),
          )
      }

      override fun findPullRequest(branch: String): PullRequestFacts? {
          val pullRequest = issues.pullRequest(branch) ?: return null
          return PullRequestFacts(
              number = pullRequest.number,
              isMerged = pullRequest.merged,
              isClosingIssue = pullRequests.link(head = branch)
                  .startsWith(prefix = CLOSES),
          )
      }

      // Статус не по стандарту — поломка настройки доски, а не ветка решения: одно сообщение на все команды.
      private fun toStatus(issue: Int, title: String): Status {
          val status = Status.entries
              .firstOrNull { entry -> entry.title == title }
          if (status != null) return status
          val standard = Board.STATUSES
              .joinToString(separator = ", ")
          throw TaskError.Failure(message = "на доске у #$issue статус «$title» — статусы по стандарту: $standard")
      }
  }
  ```
  `AdapterFactSource.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.fact.GitFactSource
  import io.github.nakulov.standards.fact.GitHubFactSource
  import jakarta.inject.Inject

  /** Сбор фактов для решений команд: каждая область — своим адаптером, здесь только делегирование. */
  class AdapterFactSource
  @Inject constructor(
      git: GitFacts,
      gitHub: GitHubFacts,
  ) : FactSource,
      GitFactSource by git,
      GitHubFactSource by gitHub
  ```
- [x] 4. Запустить `./gradlew :adapters:test` — зелёный.
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — порты, адаптеры и спеки вместе.

### Приёмка
- [x] `FactSource` — объединение `GitFactSource` и `GitHubFactSource`; случаи `getTask`/`findPullRequest` — в `GitHubFactsSpec` без потерь
- [x] `./gradlew build` — зелёный

## PR 6: порты ядра в рабочем графе
**Объём:** `scripts/app/`, `scripts/ARCHITECTURE.md`; ≈ 9 файлов

### Задача 11: порты ядра в рабочем графе
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/PortModule.kt`
- Изменить: `.../task/graph/WorkspaceComponent.kt`
- Изменить: `scripts/app/src/test/.../task/graph/WorkspaceComponentSpec.kt`

- [x] 1. Падающий тест — в `WorkspaceComponentSpec.kt` после `shouldReturnTest` набора:
  ```kotlin
      shouldReturnTest(expected = AdapterFactSource::class) {
          workspace.getFactSource()::class
      }

      shouldReturnTest(expected = AdapterActionExecutor::class) {
          workspace.getActionExecutor()::class
      }
  ```
  импорты `io.github.nakulov.standards.task.action.AdapterActionExecutor`, `io.github.nakulov.standards.task.fact.AdapterFactSource`.
- [x] 2. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — падает: `Unresolved reference 'getFactSource'`.
- [x] 3. Код. `PortModule.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Binds
  import dagger.Module
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.task.action.AdapterActionExecutor
  import io.github.nakulov.standards.task.fact.AdapterFactSource

  /** Порты ядра к реализациям `:adapters`: команды получают факты и исполнитель папки `-C`. */
  @Module
  interface PortModule {

      @Binds
      fun bindFactSource(source: AdapterFactSource): FactSource

      @Binds
      fun bindActionExecutor(executor: AdapterActionExecutor): ActionExecutor
  }
  ```
  `WorkspaceComponent.kt` — `PortModule::class` в `modules`, KDoc: «… адаптеры с этой папкой, порты ядра и команды над ними …», и:
  ```kotlin
      fun getFactSource(): FactSource

      fun getActionExecutor(): ActionExecutor
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — зелёный.
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — модуль портов, компонент и спека вместе.

### Задача 12: оболочка решения `runDecision`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/RunDecision.kt`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/RunDecisionSpec.kt`, `RunDecisionSpecData.kt`

- [x] 1. Падающий тест. `RunDecisionSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.lifecycle.Status

  const val REFUSED_TEXT = "#164 закрыта — откройте задачу или возьмите другую"
  const val NOTE = "#164 уже в «In progress» — статус остаётся"
  const val DECISION_ISSUE = 164

  fun makeRefused(): Decision {
      return Decision.Refused(text = REFUSED_TEXT)
  }

  fun makeProceedWithNote(): Decision {
      return Decision.Proceed(actions = makeActions(), notes = listOf(NOTE))
  }

  fun makeActions(): List<Action> {
      return listOf(GitHubAction.MoveCard(issue = DECISION_ISSUE, status = Status.IN_PROGRESS))
  }
  ```
  `RunDecisionSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.ProgramResult
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.action.ActionExecutor
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.confirmVerified
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class RunDecisionSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val executor = mockk<ActionExecutor>()
      val console = mockk<Console>(relaxUnitFun = true)

      given(name = "отказ") {
          `when` {
              val result = shouldThrow<ProgramResult> {
                  runDecision(
                      makeRefused(),
                      executor,
                      console,
                  )
              }
              then {
                  result.statusCode shouldBe 1
                  verifySequence { console.error(REFUSED_TEXT) }
                  confirmVerified(executor)
              }
          }
      }

      given(name = "действия с заметкой") {
          justRun { executor.execute(actions = makeActions(), isDryRun = false) }
          `when` {
              runDecision(
                  makeProceedWithNote(),
                  executor,
                  console,
              )
              then {
                  verifySequence {
                      console.line(NOTE)
                      executor.execute(actions = makeActions(), isDryRun = false)
                  }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*RunDecisionSpec*'` — падает: `Unresolved reference 'runDecision'`.
- [x] 3. Код. `RunDecision.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.ProgramResult
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.action.Decision

  /**
   * Общая оболочка решения команды: отказ — строка в stderr и код 1 ([ProgramResult]); иначе — заметки и действия
   * исполнителем. Сбой (код 2) бросают адаптеры, его ловит [TaskLauncher].
   */
  fun runDecision(
      decision: Decision,
      executor: ActionExecutor,
      console: Console,
  ) {
      when (decision) {
          is Decision.Refused -> {
              console.error(decision.text)
              throw ProgramResult(statusCode = 1)
          }

          is Decision.Proceed -> {
              decision.notes.forEach { note -> console.line(note) }
              executor.execute(actions = decision.actions, isDryRun = false)
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*RunDecisionSpec*'` — зелёный.
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — оболочка и спека вместе.

### Задача 13: порог покрытия `:app`
- Изменить: `scripts/app/build.gradle.kts:87-91`, `scripts/ARCHITECTURE.md` (раздел «Правила», строка «Порог покрытия»)

- [x] 1. Тест: проверка формата — `koverVerify` с новым порогом (входит в `:app:check`).
- [x] 2. Запустить `./gradlew :app:koverLog` — строка `application line coverage: <N>%`; записать N.
- [x] 3. `scripts/app/build.gradle.kts`:
  ```kotlin
  // Порог — замер после корня Clikt и графа Dagger с округлением вниз (KT-TEST-7). Поднимается, не снижается.
  standards {
      coverageMinBound = <N, округлённое вниз>
  }
  ```
  `scripts/ARCHITECTURE.md` — в строке порогов: «`:app` — <N>, замер после корня Clikt; поднимается переводом команд».
- [x] 4. Запустить `./gradlew :app:koverVerify` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :app:check :repo-checks:test` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — порог и документ вместе.

### Задача 13а: правки по ревью
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/TaskCommandSpec.kt`, `TaskCommandSpecData.kt` — справка подкоманды
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt` — `LEGACY_USAGES` `internal`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — сверка `LEGACY_USAGES` с `Command.usage`
- Удалить: `scripts/app/detekt-baseline-main.xml`, `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyGitModule.kt`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/git/Git.kt` — `@Inject constructor`
- Изменить: `scripts/build.gradle.kts` — `implementation(libs.jakarta.inject)`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponent.kt` — без `LegacyGitModule`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/TaskComponentSpec.kt` — запуск из графа
- Изменить: `scripts/ARCHITECTURE.md` — `jakarta.inject` у `:scripts`
- `TaskLauncher.kt`, `RootCommand.kt`, `TaskCommand.kt`, `TaskLauncherSpec` — без изменений: Clikt 5.2.1 строит справку у команды из контекста ошибки (`BaseCliktCommand.getFormattedHelp`: `error.context.command`), справка `task start --help` — справка `start`.

Задача 13 закрыта как есть; 13а — правки по ревью PR 6 (решение пользователя 2026-12-02): справка подкоманды закреплена тестом; копию `LEGACY_USAGES` сверяет тест с `Command.usage` рабочего графа; бейзлайн detekt `:app` удалён — новый модуль без бейзлайна (`scripts/ARCHITECTURE.md`), фасад `Git` собирается своим `@Inject constructor`, как адаптеры, без `@Provides` на шесть параметров.

- [x] 1. Тест справки подкоманды. `TaskCommandSpecData.kt` — константа после `MISSING_DIRECTORY`:
  ```kotlin
  const val HELP_OPTION = "--help"
  ```
  после `ROOT_HELP`:
  ```kotlin

  // Справка подкоманды, а не корня: Clikt берёт её у команды из контекста ошибки — `task start --help`.
  const val START_HELP = """Usage: task start [<options>]

  Options:
    -h, --help  Show this message and exit"""
  ```
  `makeHelpArgs` и новая функция после неё:
  ```kotlin
  fun makeHelpArgs(): List<String> {
      return listOf(element = HELP_OPTION)
  }

  fun makeStartHelpArgs(): List<String> {
      return listOf(START, HELP_OPTION)
  }
  ```
  `TaskCommandSpec.kt` — набор «справка» с ожидаемой справкой в случае:
  ```kotlin
      withGivens(
          nameFn = { case -> "справка: ${case.arg1}" },
          case(arg1 = makeNoArgs(), arg2 = ROOT_HELP),
          case(arg1 = makeHelpArgs(), arg2 = ROOT_HELP),
          case(arg1 = makeStartHelpArgs(), arg2 = START_HELP),
      ) { args, help ->
          `when` {
              val error = shouldThrow<PrintHelpMessage> {
                  root.execute(args)
              }
              then {
                  error.statusCode shouldBe 0
                  root.getFormattedHelp(error) shouldBe help
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*TaskCommandSpec*'` — зелёный сразу: находка ревью не подтвердилась (Clikt 5.2.1, `BaseCliktCommand.kt:286-287` — справка у `error.context.command`); тест закрепляет поведение, которым пользуется `TaskLauncher` (`root.getFormattedHelp(error)`).
- [x] 3. Падающий тест сверки справки прежних команд. `WorkspaceComponentSpecData.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import io.github.nakulov.standards.task.cli.Launch
  import java.nio.file.Path
  import kotlin.io.path.createTempDirectory

  const val WORK_DIRECTORY_PREFIX = "workspace-component-spec"
  const val COMMIT_COMMAND = "commit"
  const val DONE_COMMAND = "done"
  const val FINAL_COMMAND = "final"
  const val GROOMED_COMMAND = "groomed"
  const val NEW_COMMAND = "new"
  const val PLAN_COMMAND = "plan"
  const val PR_COMMAND = "pr"
  const val STAGE_COMMAND = "stage"
  const val START_COMMAND = "start"
  const val UPDATE_COMMAND = "update"

  // Папка на диске, а не Jimfs: прежние команды переводят пути в File (StageCommand, CommitCommand, PlanCommand).
  fun makeWorkDirectory(): Path {
      return createTempDirectory(prefix = WORK_DIRECTORY_PREFIX)
  }

  fun makeLaunch(directory: Path): Launch {
      return Launch(
          directory = directory,
          debug = false,
          home = directory,
          path = "",
          tempDirectory = directory,
          pluginRoot = directory,
      )
  }

  fun makeLegacyCommandNames(): Set<String> {
      return setOf(
          COMMIT_COMMAND,
          DONE_COMMAND,
          FINAL_COMMAND,
          GROOMED_COMMAND,
          NEW_COMMAND,
          PLAN_COMMAND,
          PR_COMMAND,
          STAGE_COMMAND,
          START_COMMAND,
          UPDATE_COMMAND,
      )
  }
  ```
  `WorkspaceComponentSpec.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.action.AdapterActionExecutor
  import io.github.nakulov.standards.task.fact.AdapterFactSource
  import io.kotest.core.spec.style.BehaviorSpec

  class WorkspaceComponentSpec : BehaviorSpec({
      val directory = makeWorkDirectory()
      val workspace = DaggerTaskComponent.builder()
          .launchModule(LaunchModule(makeLaunch(directory)))
          .build()
          .createWorkspace(WorkspaceModule(directory))

      shouldReturnTest(expected = makeLegacyCommandNames()) {
          workspace.getCommands()
              .keys
      }

      // Справка обёрток корня (LEGACY_USAGES) — копия Command.usage без рабочего графа: имена и строки сверяются с
      // командами графа.
      shouldReturnTest(
          expected = LEGACY_USAGES.keys,
          options = TestOptions(name = "справка обёрток — для тех же команд, что в графе"),
      ) {
          workspace.getCommands()
              .keys
      }

      withGivens(
          nameFn = { case -> "справка прежней команды: ${case.arg1}" },
          case(arg1 = COMMIT_COMMAND),
          case(arg1 = DONE_COMMAND),
          case(arg1 = FINAL_COMMAND),
          case(arg1 = GROOMED_COMMAND),
          case(arg1 = NEW_COMMAND),
          case(arg1 = PLAN_COMMAND),
          case(arg1 = PR_COMMAND),
          case(arg1 = STAGE_COMMAND),
          case(arg1 = START_COMMAND),
          case(arg1 = UPDATE_COMMAND),
      ) { name ->
          shouldReturnTest(expected = LEGACY_USAGES.getValue(name)) {
              workspace.getCommands()
                  .getValue(name)
                  .usage
          }
      }

      shouldReturnTest(expected = AdapterFactSource::class) {
          workspace.getFactSource()::class
      }

      shouldReturnTest(expected = AdapterActionExecutor::class) {
          workspace.getActionExecutor()::class
      }
  })
  ```
  Ожидаемое — сама копия `LEGACY_USAGES`, а не литерал: тест сверяет две копии кода, третья копия в тесте разошлась бы так же. Подзадача перевода команды убирает имя и из `LEGACY_USAGES`, и из графа — и свой `case`.
- [x] 4. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — падает компиляция: `Cannot access 'val LEGACY_USAGES: Map<String, String>': it is private in file`.
- [x] 5. Код. `LegacyCliModule.kt` — комментарий и видимость таблицы:
  ```kotlin
  // Справка прежних команд без рабочего графа: Command.usage — свойство экземпляра. Подзадача перевода команды убирает
  // её строку и добавляет свою Clikt-команду @IntoSet. Копию с Command.usage сверяет WorkspaceComponentSpec — отсюда
  // internal.
  internal val LEGACY_USAGES = mapOf(
  ```
- [x] 6. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — зелёный.
- [x] 7. Бейзлайн. Удалить `scripts/app/detekt-baseline-main.xml`. Запустить `./gradlew :app:detektMain` — падает: `LegacyGitModule.kt:18:19 The function provideGit(…) has too many parameters. The current maximum allowed parameters are 5. [LongParameterList]`.
- [x] 8. Код. `scripts/src/main/kotlin/io/github/nakulov/standards/task/git/Git.kt` — импорт и объявление:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import jakarta.inject.Inject

  /**
   * Операции `git` для команд и setup `:scripts`: фасад частей из `:adapters` с прежними методами — команды не меняются,
   * пока их не переведут на факты и действия. Уходит вместе с `:scripts`.
   */
  class Git
  @Inject constructor(
      private val repository: GitRepository,
      private val branches: GitBranches,
      private val branchBase: GitBranchBase,
      private val remote: GitRemote,
      private val commits: GitCommits,
      private val worktrees: GitWorktrees,
  ) {
  ```
  `scripts/build.gradle.kts` — после `implementation(projects.adapters)`:
  ```kotlin
      // Фасад Git — @Inject constructor, как адаптеры: граф :app собирает его без @Provides на шесть параметров.
      implementation(libs.jakarta.inject)
  ```
  Удалить `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyGitModule.kt`. `WorkspaceComponent.kt` — список модулей:
  ```kotlin
  @Subcomponent(
      modules = [
          WorkspaceModule::class,
          AdapterModule::class,
          PortModule::class,
          FlowCommandModule::class,
          ToolCommandModule::class,
          SetupModule::class,
      ],
  )
  ```
  `scripts/ARCHITECTURE.md` — строка `:scripts` таблицы «Модули»:
  ```markdown
  | `:scripts` | прежний код до переноса по слоям; уходит, когда код перенесён | `:core`, `:adapters` | `libs.jakarta.inject` |
  ```
  и в «Правилах» после строки «…классы `:core` — без аннотаций, через `@Provides`; команды — `@IntoSet`.»:
  ```markdown
    Фасад `Git` из `:scripts` — тоже `@Inject constructor`, как адаптер: ради него `:scripts` берёт `jakarta.inject`.
  ```
- [x] 9. Запустить `./gradlew :app:check` — падает `koverVerify`: `lines covered percentage is 44.158400, but expected minimum is 45`. Ушли покрытые строки `LegacyGitModule`, пришёл сгенерированный `Git_Factory`, который граф не вызывает. Порог не снижается (KT-TEST-7): непокрытый `CliModule.provideLauncher` получает свой случай.
- [x] 10. Тест запуска из графа. `TaskComponentSpec.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.standards.task.cli.TaskLauncher
  import io.kotest.core.spec.style.BehaviorSpec

  class TaskComponentSpec : BehaviorSpec({
      val component = DaggerTaskComponent.builder()
          .launchModule(LaunchModule(makeLaunch(makeWorkDirectory())))
          .build()

      shouldReturnTest(expected = TASK_HELP) {
          component.getTaskCommand()
              .getFormattedHelp()
      }

      shouldReturnTest(expected = TaskLauncher::class) {
          component.getLauncher()::class
      }
  })
  ```
- [x] 11. Запустить `./gradlew :app:koverLog` — `application line coverage: 45.3465%` (не ниже 45).
- [x] 12. Запустить `./gradlew :app:check :scripts:check :repo-checks:test` — `BUILD SUCCESSFUL` (`FindArchitectureErrorsSpec` сверяет новую зависимость `:scripts` с таблицей).
- [x] 13. Коммит — тесты, фасад `Git`, удалённые бейзлайн и модуль, сборка и документ вместе.

### Приёмка
- [x] `FactSource` и `ActionExecutor` из рабочего графа — `WorkspaceComponentSpec` зелёный
- [x] `runDecision`: отказ — код 1 и строка; действия — после заметок
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Последний блок: критерии цели из «Обзора» — по пунктам (тест справки; код 2 и одна строка; ручная проверка `task`; порог `:app`)
- [x] Правки по ревью: справка подкоманды — `TaskCommandSpec`; `LEGACY_USAGES` совпадает с `Command.usage` — `WorkspaceComponentSpec`; бейзлайна detekt у `:app` нет
- [x] Документация: `scripts/ARCHITECTURE.md` — Clikt в таблице (PR 3), порог `:app`, `jakarta.inject` у `:scripts` (13а)

## Открыто
- нет

## После завершения
- Ручная проверка после каждого слияния (`./gradlew :app:installDist`): `task --help` — справка со всеми командами; `task -C <папка репозитория> start <N> <slug>` на тестовой задаче — ветка и статус как раньше; `task setup --check` — код 0 на настроенном репозитории; `task -C` — `Error: option -C requires a value`, код 2.
