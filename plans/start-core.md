# Команда start работает по схеме ядра

**Цель:** перевести `task start` с `StartCommand` из `:scripts` на схему ядра: Clikt-разбор → `collectStartFacts` → `decideStart` → `runDecision`.
**Архитектура:** решение `start` — чистая функция `:core` над фактами (задача, рабочая папка, ветка, ветка `--from`, копия, файлы `.worktreeinclude`); факты копии — в порту `GitFactSource`, новые действия — область `BranchAction` со своим обработчиком и `FileAction.CopyFiles`; Clikt-команда в `:app` только разбирает аргументы, вызывает решение и печатает путь копии последней строкой.
**Стек:** Kotlin, Clikt, Dagger 2, Kotest + KotestKit, mockk, Jimfs, detekt, Kover.

---

## Ограничения
- Не трогать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/LegacyCommand.kt` и старый разбор других команд — их удаление — подзадача «Команды stage и update по схеме ядра, старый разбор удалён».
- `:core` — без `File`, процессов и диска (`scripts/ARCHITECTURE.md`); покрытие `:core` — 100, `:adapters` — не ниже 98, `:app` — не ниже 51 (KT-TEST-7).
- Бейзлайны detekt только уменьшаются; `@Suppress` — нет.
- Тесты — только `mockk` своих интерфейсов и Jimfs: без `System.*`, создания файлов на диске и процессов (правило эпика #107).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: `task start <N> <slug> [--long | --from long/<M>-…] [--worktree]` по схеме ядра; старая `StartCommand`, `WorktreeFiles` и их спеки удаляются.
- Какую проблему решает, что даёт: логика `start` (готовность задачи, ветка, копия, статус) проверяется данными в `:core`, а не моками `Git`/`Issues`/`Board`; неверные аргументы — ошибка Clikt (код 2); файлы `start` уходят из бейзлайнов `:scripts`.
- Как встраивается: как `groomed` и `plan` — Clikt-команда в наборе `@IntoSet` `CliModule`, факты — `FactSource`, действия — `AdapterActionExecutor`.
- Критерии цели:
  - тест набора команд против `task --help` (`TaskComponentSpec`) зелёный;
  - в бейзлайнах `:scripts` нет записей файлов `start` (`StartCommand*`, `WorktreeFiles*`);
  - `task start` на тестовой задаче: новая ветка, повтор, `--worktree`, `--long` — по документу `docs/commands/start.md`.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/StartCommand.kt` — старая команда (293 строки): образец поведения и текстов отказов;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/WorktreeFiles.kt` — копирование файлов `.worktreeinclude`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/plan/PlanRequest.kt`, `PlanFacts.kt` — образец формы решения;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/PlanCommand.kt`, `RunDecision.kt` — образец Clikt-команды и оболочки;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycle.kt:72` — `decideOnStart`: Groomed → `MoveCard`, In progress → заметка, Backlog/In review/Done — отказ «сначала груминг»;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt` — `findFirstRefusal`, `findUncommittedRefusal`, `findClosedRefusal`, `findEpicRefusal`, `findDivergedRefusal`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/` — `GitBranches.createBranch/switchTo` (`GitBranches.kt:28,33`), `GitWorktrees.openedAt/addBranchWorktree/addWorktreeOn/copyPath/includedPaths/worktrees/switchIn` (`GitWorktrees.kt:21–87`), `GitRemote.fastForward/fastForwardIn` (`GitRemote.kt:40,45`), `GitBranchBase.setBase` (`GitBranchBase.kt:16`), `GitCommits.hasChanges` — всё, что нужно действиям и фактам, уже есть;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt` — маршрутизатор: «новая область — свой sealed-интерфейс в `:core`, свой обработчик и ветка здесь» (KDoc класса).
- Паттерны: решение — расширение `<Команда>Facts.decide<Команда>(request)` в файле класса фактов, сбор — расширение `<Команда>Request.collect<Команда>Facts(source)` в файле запроса (KT-NAME-3 разрешает расширения рядом с классом); действие — тип в sealed-интерфейсе области + ветка в обработчике области + случай в спеке, в одном коммите; новая область — sealed-интерфейс, обработчик и ветка в `AdapterActionExecutor`.
- Зависимости: блок 4 (решение) — после блоков 1–3 (типы фактов задачи и действий); блок 5 — после 4 (`StartRequest`, `StartFacts`); блок 6 — после 5; блок 7 — после 6.

## Структура файлов
Задача знает, что она исследование:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/TaskFacts.kt` — поле `isResearch`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:37` — `isResearch` из метки `type:research`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitHubFactsSpec.kt:35`, `GitHubFactsSpecData.kt` — случай исследования
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpecData.kt:101`, `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/plan/PlanFactsSpecData.kt:335`, `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/groomed/GroomedFactsSpecData.kt:73`, `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/GroomedCommandSpecData.kt:40`, `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/PlanCommandSpecData.kt` (`makePlanCommandTask`) — `isResearch = false` в данных

Исполнитель ведёт ветку задачи:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/BranchAction.kt` — область действий ветки задачи: `CreateBranch`, `SwitchBranch`, `FastForward`, `AddCopy`, `SwitchCopy`, `SetBase`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/BranchActionSpec.kt`, `BranchActionSpecData.kt` — строки описания и отчёта
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BranchActionHandler.kt` — выполнение действий ветки; вход `perform(action: BranchAction)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/BranchActionHandlerSpec.kt`, `BranchActionHandlerSpecData.kt` — вызовы git на каждый тип
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt` — ветка области `BranchAction`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt` — маршрут области

Исполнитель копирует файлы в копию:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt` — `CopyFiles(paths, from, to)`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpec.kt`, `FileActionSpecData.kt` — строки описания и отчёта
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt:31` — копирование
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpec.kt`, `FileActionHandlerSpecData.kt` — копирование на Jimfs

Ядро решает, что делает start:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/WorktreeCopy.kt` — папка копии задачи как факт
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/IncludedFiles.kt` — файлы `.worktreeinclude` как факт
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartRequest.kt` — аргументы `start` (в блоке 5 — и сбор фактов `collectStartFacts`)
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt` — факты и решение `decideStart`; вход `fun StartFacts.decideStart(request: StartRequest): Decision`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartBranchDecision.kt` — действия ветки и копии; вход `decideHere(facts, request): Decision`, `decideCopy(facts, request, copy): Decision`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpec.kt`, `StartFactsSpecData.kt` — отказы, исследование, статус
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartBranchDecisionSpec.kt`, `StartBranchDecisionSpecData.kt` — ветка здесь и в копии

Ядро читает факты копии:
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/WorktreeFacts.kt` — факты копий репозитория: список копий, где открыта ветка, копия задачи, файлы `.worktreeinclude`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/WorktreeFactsSpec.kt`, `WorktreeFactsSpecData.kt` — факты на Jimfs и моках git
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt` — `getCopy(slug: String): WorktreeCopy`, `getIncludedFiles(): IncludedFiles`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:22` — вход `WorktreeFacts` вместо `GitWorktrees`, два новых факта
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt` — мок `WorktreeFacts`, факты копии
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование новых фактов
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartRequest.kt` — `collectStartFacts`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartRequestSpec.kt` — порядок чтения фактов

Команда start в наборе:
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/StartCommand.kt` — Clikt-разбор и путь копии
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/StartCommandSpec.kt`, `StartCommandSpecData.kt` — разбор, путь копии, неверные аргументы
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `provideStart` `@IntoSet`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/FlowCommandModule.kt:26` — убрать `provideStart`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt:23` — убрать строку `start`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt:42`, `WorkspaceComponentSpecData.kt:14` — `start` больше не прежняя команда
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи `StartCommand*`, `WorktreeFiles*` уходят
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/CommandSpecData.kt` — общие помощники спек остающихся команд (`makeTaskInfo`, `makeClosedInfo`, `makeGroomedItem`, `makeInProgressItem`, `makeBacklogItem`, `makeDoneItem`, константа `DIRTY_MESSAGE`), перенесены из `StartCommandSpecData.kt`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/StartCommand.kt`, `WorktreeFiles.kt`; `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/StartCommandSpec.kt`, `StartCommandSpecData.kt`, `WorktreeFilesSpec.kt`, `WorktreeFilesSpecData.kt`

Документ и порог:
- Изменить: `docs/commands/start.md` — разбор, вывод
- Изменить: `scripts/app/build.gradle.kts:99`, `scripts/ARCHITECTURE.md:36` — порог покрытия `:app` по замеру

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: форма команды из груминга #164 — `StartRequest`, `StartFacts`, `collectStartFacts`, `decideStart` в `:core/task/start/`; в `:app` — Clikt-команда, она заменяет `LegacyCommand` `start`.
- Решения:
  - `TaskFacts.isResearch` — обязательное поле, рядом с `isEpic` — выбор пользователя при плане: компилятор не даст забыть его в новом источнике фактов; цена — строка в пяти файлах тестовых данных.
  - Действия ветки — отдельной частью решения `StartBranchDecision` (`internal object`): в одном файле с `decideStart` функций было бы 15 — порог detekt `TooManyFunctions` (11 на файл).
  - Действия ветки задачи — своя область `BranchAction` со своим обработчиком (выбор пользователя после ревью плана): в `GitActionHandler` конструктор вырос бы до 7 параметров (`LongParameterList`), а его спека (276 строк) — выше `LargeClass` (250); маршрутизатор `AdapterActionExecutor` для новой области получает ветку — так задумано его KDoc. `PushBranch` остаётся в `GitAction`.
  - Факты копии — в порту `GitFactSource` (выбор пользователя после ревью плана): отдельный порт добавил бы седьмой параметр делегатору `AdapterFactSource` (`LongParameterList`). Чтение копии — класс `WorktreeFacts` (ему нужны `FileFacts` и `FileSystem`, в `GitFacts` вышло бы 8 параметров); `GitFacts` берёт его вместо `GitWorktrees` и спрашивает у него список копий и где открыта ветка.
  - Путь копии печатает Clikt-команда после `runDecision`: `runDecision` печатает заметки до действий, а скилл `worktree` берёт путь из последней строки вывода; менять порядок печати `runDecision` — менять вывод `groomed`, `plan` и `setup`.
  - Файлы `.worktreeinclude` — факт (`IncludedFiles`: что копировать и каких строк-путей нет), копирование — действие `FileAction.CopyFiles`: отчёт действия называет скопированные файлы, строки «нет в основной папке, пропущено» — заметки решения. Список читается через `FileFacts.findFileText` — сбой чтения там уже переведён в `TaskError`.
  - Факты собираются до решения: ветка `--from` читается отдельным `getBranch` (второй `git fetch`) — цена схемы ядра, `start` запускается раз на задачу.
  - Пути сравниваются строками, без `canonicalPath` старой команды: опыт при плане — репозиторий и копия открыты через символьную ссылку (`…/link/repo` → `…/real/repo`), `git rev-parse --show-toplevel`, `--git-common-dir` и `git worktree list --porcelain` отдали пути без ссылки (`…/real/repo`, `…/real/repo/.worktrees/s`); путь копии строится от `mainRoot` того же git.
  - Блоки PR — 7 вместо 5 из этапа 2: признак исследования — своим блоком (выбор пользователя), документ и порог — своим блоком, как в #205 (#302) (оба изменения согласованы с пользователем при плане).
- Как вписывается в систему: факты копии — два метода порта `GitFactSource`, `AdapterFactSource` не меняется (делегирует `GitFacts` целиком); область `BranchAction` — ветка в `AdapterActionExecutor`, `CopyFiles` — в существующей области `FileAction`.
- Обратная совместимость: тексты отказов — как в `docs/commands/start.md`; строки после действий — отчёты действий (`ветка … от …`, `переключился на …`, `#<N> → In progress`), с `--worktree` последняя строка — путь копии, как раньше. Неверные аргументы — ошибка Clikt (код 2) вместо строки «использование: …» — решение 2 задачи.
- Запасной: нет — подход из груминга единственный, отклонённые — ниже.
- Отклонено:
  - обобщённый `TaskCommand<R, F>` — абстракция ради одной строки, не ложится на многошаговые `pr`/`final` (груминг);
  - сбор фактов в Clikt-команде — логика с ветвлениями в `:app`, тесты снова через граф и моки (груминг);
  - сквозная спека команды через подменённый граф — каждый случай решения второй раз и на моках (груминг);
  - `isResearch: Boolean = false` — новый адаптер фактов задачи может молча не заполнить поле (план);
  - отдельный метод порта `isResearch(number)` — второй запрос `gh issue view`, тип задачи в двух фактах (план);
  - действия ветки в `GitAction` с поднятым порогом `LongParameterList` и разделённой спекой — расходится с KT-TEST-1, одна спека на файл (ревью плана);
  - отдельный порт `WorktreeFactSource` с исключением `LongParameterList` для `AdapterFactSource` — правка конфигурации detekt ради одного класса (ревью плана).

## Технические детали
- Структуры данных и изменения:
  - `TaskFacts(number, isOpen, isEpic, isResearch, openBlockers, status)`;
  - `WorktreeCopy(path, isPresent, isRegistered, hasChanges)`; `IncludedFiles(paths, missing)`;
  - `StartRequest(branch: BranchName, isWorktree: Boolean, from: String? = null)`;
  - `StartFacts(workspace, task, branch, fromBranch: BranchFacts? = null, copy: WorktreeCopy? = null, included: IncludedFiles? = null)`;
  - `BranchAction.CreateBranch(branch, base, copy: String? = null)`, `SwitchBranch(branch)`, `FastForward(branch, copy: String? = null)`, `AddCopy(copy, branch)`, `SwitchCopy(copy, branch)`, `SetBase(branch, base)`; `FileAction.CopyFiles(paths, from, to)`;
  - `GitFactSource.getCopy(slug)`, `getIncludedFiles()`.
- Параметры и форматы: `--from` — имя long-ветки (`BranchName.parse(…)?.long == true`), с `--long` не сочетается — `UsageError`; `--worktree` — флаг.
- Поток обработки:
  1. Clikt разбирает аргументы → `StartRequest`.
  2. `collectStartFacts`: `getWorkspace`, `getTask(N)`, `getBranch(ветка)`; с `--from` — `getBranch(from)`; с `--worktree` — `getCopy(slug)`, `getIncludedFiles()`.
  3. `decideStart`: отказы по порядку — правки в папке (без `--worktree`), закрыта, эпик, статус по таблице `start`, блокеры; затем исследование (с `--worktree` — отказ) или `StartBranchDecision.decideCopy`/`decideHere`; к действиям ветки добавляются действие и заметки статуса.
  4. `runDecision`: отказ — stderr, код 1; иначе заметки, затем действия с отчётами.
  5. С `--worktree` команда печатает путь копии последней строкой.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: задача знает, что она исследование
  - [x] Задача 1: признак исследования в фактах задачи
  - [x] Приёмка
- PR 2: исполнитель ведёт ветку задачи
  - [x] Задача 2: область действий ветки задачи
  - [x] Приёмка
- PR 3: исполнитель копирует файлы `.worktreeinclude`
  - [x] Задача 3: действие копирования файлов
  - [x] Приёмка
- PR 4: ядро решает, что делает start
  - [x] Задача 4: действия ветки и копии для start
  - [x] Задача 5: решение start — отказы, исследование, статус
  - [x] Приёмка
- PR 5: ядро читает факты копии задачи
  - [x] Задача 6: факты копий в адаптере
  - [x] Задача 7: сбор фактов start
  - [x] Приёмка
- PR 6: `task start` работает по схеме ядра
  - [x] Задача 8: Clikt-команда start вместо прежней
  - [x] Приёмка
- PR 7: документ start и порог покрытия `:app`
  - [x] Задача 9: документ и порог по замеру
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task start` на тестовой задаче: новая ветка, повтор, `--worktree`, `--long`.

## PR 1: задача знает, что она исследование
**Объём:** `TaskFacts` и `GitHubFacts` — признак; данные тестов, где создаётся `TaskFacts`; ≈ 9 файлов

### Задача 1: признак исследования в фактах задачи
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/TaskFacts.kt` — поле `isResearch`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:15,37` — константа и заполнение
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitHubFactsSpec.kt:35`, `GitHubFactsSpecData.kt` — случай исследования
- Изменить: `RulesSpecData.kt:101`, `PlanFactsSpecData.kt:335`, `GroomedFactsSpecData.kt:73`, `GroomedCommandSpecData.kt:40`, `PlanCommandSpecData.kt` (`makePlanCommandTask`) — `isResearch = false`

- [x] 1. Падающий тест: задача с меткой `type:research` — `isResearch = true`. В `GitHubFactsSpec.kt` в первый `withGivens` (строки 34–44) третьей строкой:
  ```kotlin
          case(
              arg1 = makeOpenResearchFacts(),
              arg2 = makeOpenResearchInfo(),
              arg3 = GROOMED,
          ),
  ```
  (KT-FMT-11: три аргумента — каждый с новой строки; соседние случаи `GitHubFactsSpec.kt:36` в одну строку нарушают правило — пишем по банку, их не трогаем.)
  В `GitHubFactsSpecData.kt` — после `const val DONE = "Done"`:
  ```kotlin
  const val GROOMED = "Groomed"
  ```
  после `makeClosedEpicInfo()`:
  ```kotlin
  fun makeOpenResearchInfo(): IssueInfo {
      return IssueInfo(
          number = ISSUE,
          open = true,
          type = "type:research",
          openBlockers = emptyList(),
      )
  }
  ```
  после `makeClosedEpicFacts()`:
  ```kotlin
  fun makeOpenResearchFacts(): TaskFacts {
      return TaskFacts(
          number = ISSUE,
          isOpen = true,
          isEpic = false,
          isResearch = true,
          openBlockers = emptyList(),
          status = Status.GROOMED,
      )
  }
  ```
  и в `makeOpenTaskFacts()`, `makeClosedEpicFacts()` после строки `isEpic = …,` — `isResearch = false,`.
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubFactsSpec*'` — падает: `No parameter with name 'isResearch' found`.
- [x] 3. Минимальный код. `TaskFacts.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.fact

  import io.github.nakulov.standards.lifecycle.Status

  /**
   * Задача [number]: открыта ли, эпик ли, исследование ли, номера открытых блокеров и статус на доске.
   */
  data class TaskFacts(
      val number: Int,
      val isOpen: Boolean,
      val isEpic: Boolean,
      val isResearch: Boolean,
      val openBlockers: List<Int>,
      val status: Status,
  )
  ```
  `GitHubFacts.kt` — после `private const val EPIC = "type:epic"`:
  ```kotlin
  private const val RESEARCH = "type:research"
  ```
  в `getTask` после `isEpic = info.type == EPIC,`:
  ```kotlin
              isResearch = info.type == RESEARCH,
  ```
  В данных тестов, где `TaskFacts` создаётся, после строки `isEpic = …,` — строка `isResearch = false,`:
  - `scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpecData.kt:101`;
  - `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/plan/PlanFactsSpecData.kt:335`;
  - `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/groomed/GroomedFactsSpecData.kt:73`;
  - `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/GroomedCommandSpecData.kt:40`;
  - `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/PlanCommandSpecData.kt:88` — в `makePlanCommandTask()`.
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubFactsSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — тест и код вместе.

### Приёмка
- [x] Задача с меткой `type:research` — `isResearch = true`, остальные — `false`
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 2: исполнитель ведёт ветку задачи
**Объём:** область `BranchAction` — типы, обработчик, ветка в маршрутизаторе; спеки и данные; ≈ 9 файлов

### Задача 2: область действий ветки задачи
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/BranchAction.kt` — шесть типов
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/BranchActionSpec.kt`, `BranchActionSpecData.kt` — строки
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BranchActionHandler.kt` — вызовы git
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/BranchActionHandlerSpec.kt`, `BranchActionHandlerSpecData.kt` — вызовы git на каждый тип
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt` — ветка области
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt` — маршрут области

- [x] 1. Падающие тесты.
  `BranchActionSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  const val TASK_BRANCH_NAME = "task/13-task-scripts"
  const val TASK_BRANCH_DEV = "origin/dev"
  const val TASK_BRANCH_COPY = "/repo/.worktrees/task-scripts"
  const val TASK_BRANCH_LONG = "long/5-big"
  const val TASK_BRANCH_CREATE_DESCRIPTION = "создать task/13-task-scripts от origin/dev"
  const val TASK_BRANCH_CREATE_REPORT = "ветка task/13-task-scripts от origin/dev"
  const val TASK_BRANCH_CREATE_COPY_DESCRIPTION = "создать task/13-task-scripts от origin/dev в копии " +
      "/repo/.worktrees/task-scripts"
  const val TASK_BRANCH_CREATE_COPY_REPORT = "ветка task/13-task-scripts от origin/dev — копия " +
      "/repo/.worktrees/task-scripts"
  const val TASK_BRANCH_SWITCH_DESCRIPTION = "переключиться на task/13-task-scripts"
  const val TASK_BRANCH_SWITCH_REPORT = "переключился на task/13-task-scripts"
  const val TASK_BRANCH_FAST_FORWARD_DESCRIPTION = "перемотать task/13-task-scripts до origin/task/13-task-scripts"
  const val TASK_BRANCH_FAST_FORWARD_REPORT = "task/13-task-scripts перемотана до origin/task/13-task-scripts"
  const val TASK_BRANCH_FAST_FORWARD_COPY_DESCRIPTION = "перемотать task/13-task-scripts до " +
      "origin/task/13-task-scripts в копии /repo/.worktrees/task-scripts"
  const val TASK_BRANCH_FAST_FORWARD_COPY_REPORT = "task/13-task-scripts перемотана до " +
      "origin/task/13-task-scripts в копии /repo/.worktrees/task-scripts"
  const val TASK_BRANCH_ADD_COPY_DESCRIPTION = "открыть task/13-task-scripts в копии /repo/.worktrees/task-scripts"
  const val TASK_BRANCH_ADD_COPY_REPORT = "ветка task/13-task-scripts — копия /repo/.worktrees/task-scripts"
  const val TASK_BRANCH_SWITCH_COPY_DESCRIPTION = "переключить копию /repo/.worktrees/task-scripts на " +
      "task/13-task-scripts"
  const val TASK_BRANCH_SWITCH_COPY_REPORT = "копия /repo/.worktrees/task-scripts переключена на task/13-task-scripts"
  const val TASK_BRANCH_SET_BASE_DESCRIPTION = "записать базу task/13-task-scripts: long/5-big"
  const val TASK_BRANCH_SET_BASE_REPORT = "база task/13-task-scripts — long/5-big: PR пойдёт в неё"

  fun makeTaskBranchCreate(): BranchAction.CreateBranch {
      return BranchAction.CreateBranch(branch = TASK_BRANCH_NAME, base = TASK_BRANCH_DEV)
  }

  fun makeCopyBranchCreate(): BranchAction.CreateBranch {
      return BranchAction.CreateBranch(
          branch = TASK_BRANCH_NAME,
          base = TASK_BRANCH_DEV,
          copy = TASK_BRANCH_COPY,
      )
  }

  fun makeTaskBranchSwitch(): BranchAction.SwitchBranch {
      return BranchAction.SwitchBranch(branch = TASK_BRANCH_NAME)
  }

  fun makeTaskFastForward(): BranchAction.FastForward {
      return BranchAction.FastForward(branch = TASK_BRANCH_NAME)
  }

  fun makeCopyFastForward(): BranchAction.FastForward {
      return BranchAction.FastForward(branch = TASK_BRANCH_NAME, copy = TASK_BRANCH_COPY)
  }

  fun makeTaskCopyAdd(): BranchAction.AddCopy {
      return BranchAction.AddCopy(copy = TASK_BRANCH_COPY, branch = TASK_BRANCH_NAME)
  }

  fun makeTaskCopySwitch(): BranchAction.SwitchCopy {
      return BranchAction.SwitchCopy(copy = TASK_BRANCH_COPY, branch = TASK_BRANCH_NAME)
  }

  fun makeTaskBaseSet(): BranchAction.SetBase {
      return BranchAction.SetBase(branch = TASK_BRANCH_NAME, base = TASK_BRANCH_LONG)
  }
  ```
  `BranchActionSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class BranchActionSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
          case(arg1 = makeTaskBranchCreate(), arg2 = TASK_BRANCH_CREATE_DESCRIPTION),
          case(arg1 = makeCopyBranchCreate(), arg2 = TASK_BRANCH_CREATE_COPY_DESCRIPTION),
          case(arg1 = makeTaskBranchSwitch(), arg2 = TASK_BRANCH_SWITCH_DESCRIPTION),
          case(arg1 = makeTaskFastForward(), arg2 = TASK_BRANCH_FAST_FORWARD_DESCRIPTION),
          case(arg1 = makeCopyFastForward(), arg2 = TASK_BRANCH_FAST_FORWARD_COPY_DESCRIPTION),
          case(arg1 = makeTaskCopyAdd(), arg2 = TASK_BRANCH_ADD_COPY_DESCRIPTION),
          case(arg1 = makeTaskCopySwitch(), arg2 = TASK_BRANCH_SWITCH_COPY_DESCRIPTION),
          case(arg1 = makeTaskBaseSet(), arg2 = TASK_BRANCH_SET_BASE_DESCRIPTION),
      ) { action, expected ->
          shouldReturnTest(expected) {
              action.describe()
          }
      }

      withGivens(
          nameFn = { case -> "строка после выполнения: ${case.arg1}" },
          case(arg1 = makeTaskBranchCreate(), arg2 = TASK_BRANCH_CREATE_REPORT),
          case(arg1 = makeCopyBranchCreate(), arg2 = TASK_BRANCH_CREATE_COPY_REPORT),
          case(arg1 = makeTaskBranchSwitch(), arg2 = TASK_BRANCH_SWITCH_REPORT),
          case(arg1 = makeTaskFastForward(), arg2 = TASK_BRANCH_FAST_FORWARD_REPORT),
          case(arg1 = makeCopyFastForward(), arg2 = TASK_BRANCH_FAST_FORWARD_COPY_REPORT),
          case(arg1 = makeTaskCopyAdd(), arg2 = TASK_BRANCH_ADD_COPY_REPORT),
          case(arg1 = makeTaskCopySwitch(), arg2 = TASK_BRANCH_SWITCH_COPY_REPORT),
          case(arg1 = makeTaskBaseSet(), arg2 = TASK_BRANCH_SET_BASE_REPORT),
      ) { action, expected ->
          shouldReturnTest(expected) {
              action.report()
          }
      }

      withGivens(
          nameFn = { case -> "удаляющее: ${case.arg1}" },
          case(arg1 = makeTaskBranchCreate(), arg2 = false),
          case(arg1 = makeTaskBranchSwitch(), arg2 = false),
          case(arg1 = makeTaskFastForward(), arg2 = false),
          case(arg1 = makeTaskCopyAdd(), arg2 = false),
          case(arg1 = makeTaskCopySwitch(), arg2 = false),
          case(arg1 = makeTaskBaseSet(), arg2 = false),
      ) { action, expected ->
          shouldReturnTest(expected) {
              action.isDestructive
          }
      }
  })
  ```
  `BranchActionHandlerSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.BranchAction

  const val START_HANDLER_BRANCH = "task/13-task-scripts"
  const val START_HANDLER_BASE = "origin/dev"
  const val START_HANDLER_COPY = "/repo/.worktrees/task-scripts"
  const val START_HANDLER_LONG = "long/5-big"

  fun makeHandlerBranchCreate(): BranchAction.CreateBranch {
      return BranchAction.CreateBranch(branch = START_HANDLER_BRANCH, base = START_HANDLER_BASE)
  }

  fun makeHandlerCopyBranchCreate(): BranchAction.CreateBranch {
      return BranchAction.CreateBranch(
          branch = START_HANDLER_BRANCH,
          base = START_HANDLER_BASE,
          copy = START_HANDLER_COPY,
      )
  }

  fun makeHandlerBranchSwitch(): BranchAction.SwitchBranch {
      return BranchAction.SwitchBranch(branch = START_HANDLER_BRANCH)
  }

  fun makeHandlerFastForward(): BranchAction.FastForward {
      return BranchAction.FastForward(branch = START_HANDLER_BRANCH)
  }

  fun makeHandlerCopyFastForward(): BranchAction.FastForward {
      return BranchAction.FastForward(branch = START_HANDLER_BRANCH, copy = START_HANDLER_COPY)
  }

  fun makeHandlerCopyAdd(): BranchAction.AddCopy {
      return BranchAction.AddCopy(copy = START_HANDLER_COPY, branch = START_HANDLER_BRANCH)
  }

  fun makeHandlerCopySwitch(): BranchAction.SwitchCopy {
      return BranchAction.SwitchCopy(copy = START_HANDLER_COPY, branch = START_HANDLER_BRANCH)
  }

  fun makeHandlerBaseSet(): BranchAction.SetBase {
      return BranchAction.SetBase(branch = START_HANDLER_BRANCH, base = START_HANDLER_LONG)
  }
  ```
  `BranchActionHandlerSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.git.GitBranchBase
  import io.github.nakulov.standards.task.git.GitBranches
  import io.github.nakulov.standards.task.git.GitRemote
  import io.github.nakulov.standards.task.git.GitWorktrees
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class BranchActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val branches = mockk<GitBranches>()
      val worktrees = mockk<GitWorktrees>()
      val remote = mockk<GitRemote>()
      val branchBase = mockk<GitBranchBase>()
      val handler = BranchActionHandler(
          branches = branches,
          worktrees = worktrees,
          remote = remote,
          branchBase = branchBase,
      )

      given(name = "новая ветка здесь") {
          justRun { branches.createBranch(START_HANDLER_BRANCH, START_HANDLER_BASE) }
          `when` {
              handler.perform(makeHandlerBranchCreate())
              then {
                  verifySequence { branches.createBranch(START_HANDLER_BRANCH, START_HANDLER_BASE) }
              }
          }
      }

      given(name = "новая ветка сразу в копии") {
          justRun {
              worktrees.addBranchWorktree(
                  START_HANDLER_COPY,
                  START_HANDLER_BRANCH,
                  START_HANDLER_BASE,
              )
          }
          `when` {
              handler.perform(makeHandlerCopyBranchCreate())
              then {
                  verifySequence {
                      worktrees.addBranchWorktree(
                          START_HANDLER_COPY,
                          START_HANDLER_BRANCH,
                          START_HANDLER_BASE,
                      )
                  }
              }
          }
      }

      given(name = "переключение на ветку") {
          justRun { branches.switchTo(START_HANDLER_BRANCH) }
          `when` {
              handler.perform(makeHandlerBranchSwitch())
              then {
                  verifySequence { branches.switchTo(START_HANDLER_BRANCH) }
              }
          }
      }

      given(name = "перемотка здесь") {
          justRun { remote.fastForward(START_HANDLER_BRANCH) }
          `when` {
              handler.perform(makeHandlerFastForward())
              then {
                  verifySequence { remote.fastForward(START_HANDLER_BRANCH) }
              }
          }
      }

      given(name = "перемотка в копии") {
          justRun { remote.fastForwardIn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
          `when` {
              handler.perform(makeHandlerCopyFastForward())
              then {
                  verifySequence { remote.fastForwardIn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
              }
          }
      }

      given(name = "копия на существующей ветке") {
          justRun { worktrees.addWorktreeOn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
          `when` {
              handler.perform(makeHandlerCopyAdd())
              then {
                  verifySequence { worktrees.addWorktreeOn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
              }
          }
      }

      given(name = "своя копия — на ветку") {
          justRun { worktrees.switchIn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
          `when` {
              handler.perform(makeHandlerCopySwitch())
              then {
                  verifySequence { worktrees.switchIn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
              }
          }
      }

      given(name = "база ветки") {
          justRun { branchBase.setBase(START_HANDLER_BRANCH, START_HANDLER_LONG) }
          `when` {
              handler.perform(makeHandlerBaseSet())
              then {
                  verifySequence { branchBase.setBase(START_HANDLER_BRANCH, START_HANDLER_LONG) }
              }
          }
      }
  })
  ```
  `AdapterActionExecutorSpecData.kt` — импорт `io.github.nakulov.standards.action.BranchAction`; в конец:
  ```kotlin

  fun makeExecutorSwitch(): BranchAction.SwitchBranch {
      return BranchAction.SwitchBranch(branch = "task/13-task-scripts")
  }
  ```
  `AdapterActionExecutorSpec.kt` — после `val git = mockk<GitActionHandler>()`:
  ```kotlin
      val branch = mockk<BranchActionHandler>()
  ```
  создание исполнителя:
  ```kotlin
      val executor = AdapterActionExecutor(
          gitHub = gitHub,
          git = git,
          branch = branch,
          file = file,
      )
  ```
  после случая «действие области git»:
  ```kotlin

      given(name = "действие области ветки задачи") {
          justRun { branch.perform(makeExecutorSwitch()) }
          `when` {
              executor.perform(makeExecutorSwitch())
              then {
                  verifySequence { branch.perform(makeExecutorSwitch()) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*BranchActionSpec*'` — падает: `Unresolved reference 'BranchAction'`. Запустить `./gradlew :adapters:test --tests '*BranchActionHandlerSpec*'` — падает: `Unresolved reference 'BranchAction'` (данные спеки обработчика).
- [x] 3. Минимальный код.
  `BranchAction.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  /**
   * Действия области ветки задачи в локальном git: создать, переключить, перемотать, открыть в копии, записать базу.
   * Выполняет `BranchActionHandler` в `:adapters`.
   */
  sealed interface BranchAction : Action {

      /** Новая ветка [branch] от [base] без отслеживания — здесь или, с [copy], сразу в копии [copy]. */
      data class CreateBranch(
          val branch: String,
          val base: String,
          val copy: String? = null,
      ) : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return if (copy == null) "создать $branch от $base" else "создать $branch от $base в копии $copy"
          }

          override fun report(): String {
              return if (copy == null) "ветка $branch от $base" else "ветка $branch от $base — копия $copy"
          }
      }

      /** Переключиться на существующую ветку [branch]; есть только в `origin` — локальная с отслеживанием. */
      data class SwitchBranch(
          val branch: String,
      ) : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "переключиться на $branch"
          }

          override fun report(): String {
              return "переключился на $branch"
          }
      }

      /** Перемотать отставшую ветку [branch] до `origin` — здесь или в копии [copy], где она открыта. */
      data class FastForward(
          val branch: String,
          val copy: String? = null,
      ) : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "перемотать $branch до origin/$branch${findPlace()}"
          }

          override fun report(): String {
              return "$branch перемотана до origin/$branch${findPlace()}"
          }

          private fun findPlace(): String {
              return if (copy == null) "" else " в копии $copy"
          }
      }

      /** Открыть существующую ветку [branch] в новой копии [copy]. */
      data class AddCopy(
          val copy: String,
          val branch: String,
      ) : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "открыть $branch в копии $copy"
          }

          override fun report(): String {
              return "ветка $branch — копия $copy"
          }
      }

      /** Свою копию [copy] без ветки — копию long-ветки после `task done` ветки блока — на ветку [branch]. */
      data class SwitchCopy(
          val copy: String,
          val branch: String,
      ) : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "переключить копию $copy на $branch"
          }

          override fun report(): String {
              return "копия $copy переключена на $branch"
          }
      }

      /** Записать базу ветки [branch] — long-ветку [base], от которой она начата: PR ветки пойдёт в неё. */
      data class SetBase(
          val branch: String,
          val base: String,
      ) : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "записать базу $branch: $base"
          }

          override fun report(): String {
              return "база $branch — $base: PR пойдёт в неё"
          }
      }
  }
  ```
  `BranchActionHandler.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.task.git.GitBranchBase
  import io.github.nakulov.standards.task.git.GitBranches
  import io.github.nakulov.standards.task.git.GitRemote
  import io.github.nakulov.standards.task.git.GitWorktrees
  import jakarta.inject.Inject

  /**
   * Обработчик области ветки задачи: каждое действие — свой вызов git, с копией — тот же вызов в копии.
   * Сбой git идёт дальше без обёртки.
   */
  class BranchActionHandler
  @Inject constructor(
      private val branches: GitBranches,
      private val worktrees: GitWorktrees,
      private val remote: GitRemote,
      private val branchBase: GitBranchBase,
  ) {

      fun perform(action: BranchAction) {
          when (action) {
              is BranchAction.CreateBranch -> addBranch(action)
              is BranchAction.SwitchBranch -> branches.switchTo(action.branch)
              is BranchAction.FastForward -> fastForward(action)
              is BranchAction.AddCopy -> worktrees.addWorktreeOn(action.copy, action.branch)
              is BranchAction.SwitchCopy -> worktrees.switchIn(action.copy, action.branch)
              is BranchAction.SetBase -> branchBase.setBase(action.branch, action.base)
          }
      }

      private fun addBranch(action: BranchAction.CreateBranch) {
          val copy = action.copy
          if (copy == null) {
              branches.createBranch(action.branch, action.base)
          } else {
              worktrees.addBranchWorktree(
                  copy,
                  action.branch,
                  action.base,
              )
          }
      }

      private fun fastForward(action: BranchAction.FastForward) {
          val copy = action.copy
          if (copy == null) {
              remote.fastForward(action.branch)
          } else {
              remote.fastForwardIn(copy, action.branch)
          }
      }
  }
  ```
  `AdapterActionExecutor.kt` — импорт `io.github.nakulov.standards.action.BranchAction`; в конструктор после `private val git: GitActionHandler,` — `private val branch: BranchActionHandler,`; в `when` после `is GitAction -> git.perform(action)`:
  ```kotlin

              is BranchAction -> branch.perform(action)
  ```
  `scripts/app/build.gradle.kts` — в блок `kover { reports { filters { excludes { … } } } }` после `classes("io.github.nakulov.standards.task.cli.MainKt")` добавить (дополнено по одобрению пользователя):
  ```kotlin
                  classes("*_Factory")
  ```
  Причина: сгенерированные Dagger-фабрики `*_Factory` граф не вызывает — `DaggerTaskComponent` создаёт классы напрямую, — поэтому они всегда 0% и новая `BranchActionHandler_Factory` опускает покрытие `:app` ниже порога.
- [x] 4. Запустить `./gradlew :core:test --tests '*BranchActionSpec*'`, `./gradlew :adapters:test --tests '*BranchActionHandlerSpec*'` и `./gradlew :adapters:test --tests '*AdapterActionExecutorSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (граф Dagger собирает `AdapterActionExecutor` с новым обработчиком).
- [x] 6. Коммит — тест и код вместе.

### Приёмка
- [x] Каждый тип действия ветки выполняется своим вызовом git — спека обработчика
- [x] Действие области ветки доходит до своего обработчика — спека маршрутизатора
- [x] Отчёт создания и перемотки в копии называет копию
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 3: исполнитель копирует файлы `.worktreeinclude`
**Объём:** `FileAction.CopyFiles` и его выполнение; спеки и данные; ≈ 6 файлов

### Задача 3: действие копирования файлов
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt` — `CopyFiles`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpec.kt`, `FileActionSpecData.kt` — строки
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt` — `copyFiles`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpec.kt`, `FileActionHandlerSpecData.kt` — копирование на Jimfs

- [x] 1. Падающие тесты.
  `FileActionSpecData.kt` — в конец:
  ```kotlin
  const val COPY_FILES_DESCRIPTION = ".worktreeinclude: скопировать в /repo/.worktrees/task-scripts: " +
      "local.properties, .idea/x.xml"
  const val COPY_FILES_REPORT = "из .worktreeinclude скопировано: local.properties, .idea/x.xml"

  fun makeIncludedCopy(): FileAction.CopyFiles {
      return FileAction.CopyFiles(
          paths = listOf("local.properties", ".idea/x.xml"),
          from = "/repo",
          to = "/repo/.worktrees/task-scripts",
      )
  }
  ```
  `FileActionSpec.kt` — в `withGivens` «строка вместо выполнения» после случая `makePlanDelete()`:
  ```kotlin
          case(arg1 = makeIncludedCopy(), arg2 = COPY_FILES_DESCRIPTION),
  ```
  в «строка после выполнения» после `case(arg1 = makePlanDelete(), arg2 = FILE_DELETE_REPORT),`:
  ```kotlin
          case(arg1 = makeIncludedCopy(), arg2 = COPY_FILES_REPORT),
  ```
  в «удаляющее» после `case(arg1 = makePlanDelete(), arg2 = false),`:
  ```kotlin
          case(arg1 = makeIncludedCopy(), arg2 = false),
  ```
  `FileActionHandlerSpecData.kt` — в конец:
  ```kotlin
  const val HANDLER_PROPERTIES = "local.properties"
  const val HANDLER_IDEA = ".idea/x.xml"
  const val HANDLER_COPY_ROOT = "/repo/.worktrees/task-scripts"
  const val HANDLER_PROPERTIES_PATH = "/repo/local.properties"
  const val HANDLER_IDEA_PATH = "/repo/.idea/x.xml"
  const val HANDLER_COPY_PROPERTIES_PATH = "/repo/.worktrees/task-scripts/local.properties"
  const val HANDLER_COPY_IDEA_PATH = "/repo/.worktrees/task-scripts/.idea/x.xml"
  const val HANDLER_PROPERTIES_TEXT = "sdk.dir=/sdk\n"
  const val HANDLER_IDEA_TEXT = "<x/>\n"
  const val INCLUDED_NOT_COPIED_MESSAGE = "/repo/local.properties: не скопирован в /repo/.worktrees/task-scripts"

  fun makeHandlerIncludedCopy(): FileAction.CopyFiles {
      return FileAction.CopyFiles(
          paths = listOf(HANDLER_PROPERTIES, HANDLER_IDEA),
          from = HANDLER_ROOT,
          to = HANDLER_COPY_ROOT,
      )
  }

  fun makeHandlerPropertiesCopy(): FileAction.CopyFiles {
      return FileAction.CopyFiles(
          paths = listOf(HANDLER_PROPERTIES),
          from = HANDLER_ROOT,
          to = HANDLER_COPY_ROOT,
      )
  }
  ```
  `FileActionHandlerSpec.kt` — перед закрывающей `})`:
  ```kotlin
      given(name = "файлы .worktreeinclude — в новую копию") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_PROPERTIES_PATH,
              text = HANDLER_PROPERTIES_TEXT,
          )
          makeHandlerFile(
              fileSystem,
              path = HANDLER_IDEA_PATH,
              text = HANDLER_IDEA_TEXT,
          )
          `when` {
              handler.perform(makeHandlerIncludedCopy())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_COPY_PROPERTIES_PATH).readText() shouldBe
                      HANDLER_PROPERTIES_TEXT
                  makeHandlerPath(fileSystem, path = HANDLER_COPY_IDEA_PATH).readText() shouldBe HANDLER_IDEA_TEXT
              }
          }
      }

      given(name = "файл в копии уже есть — заменён файлом основной папки") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_PROPERTIES_PATH,
              text = HANDLER_PROPERTIES_TEXT,
          )
          makeHandlerFile(
              fileSystem,
              path = HANDLER_COPY_PROPERTIES_PATH,
              text = HANDLER_OLD_CONTENT,
          )
          `when` {
              handler.perform(makeHandlerPropertiesCopy())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_COPY_PROPERTIES_PATH).readText() shouldBe
                      HANDLER_PROPERTIES_TEXT
              }
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = INCLUDED_NOT_COPIED_MESSAGE) {
          handler.perform(makeHandlerPropertiesCopy())
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` — падает: `Unresolved reference 'CopyFiles'`. Запустить `./gradlew :adapters:test --tests '*FileActionHandlerSpec*'` — падает: `Unresolved reference 'CopyFiles'` (данные спеки обработчика).
- [x] 3. Минимальный код.
  `FileAction.kt` — после `private const val COMMIT = "закоммитьте через задачу"`:
  ```kotlin
  private const val WORKTREE_INCLUDE = ".worktreeinclude"
  ```
  KDoc интерфейса:
  ```kotlin
  /**
   * Действия области файлов: файл проекта, подключение плагина в `.claude/settings.json`, ссылка на машине и файлы
   * основной папки в копию задачи. Выполняет `FileActionHandler` в `:adapters`.
   */
  ```
  перед последней `}` файла:
  ```kotlin

      /**
       * Скопировать файлы [paths] — пути от корня основной папки [from] — в копию задачи [to]: файлы
       * `.worktreeinclude`, без которых копию не собрать (`local.properties`).
       */
      data class CopyFiles(
          val paths: List<String>,
          val from: String,
          val to: String,
      ) : FileAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "$WORKTREE_INCLUDE: скопировать в $to: ${paths.joinToString()}"
          }

          override fun report(): String {
              return "из $WORKTREE_INCLUDE скопировано: ${paths.joinToString()}"
          }
      }
  ```
  `FileActionHandler.kt`: импорт `kotlin.io.path.copyTo`; в `when` `perform` после `is FileAction.DeleteFile -> deleteFile(action)`:
  ```kotlin
              is FileAction.CopyFiles -> copyFiles(action)
  ```
  после `deleteFile`:
  ```kotlin
      // Файл в копии заменяется: копия новая, файл из ветки — не тот, что нужен этой машине.
      private fun copyFiles(action: FileAction.CopyFiles) {
          action.paths.forEach { path ->
              val source = fileSystem.getPath(action.from, path)
              val target = fileSystem.getPath(action.to, path)
              try {
                  target.parent
                      .createDirectories()
                  source.copyTo(target, overwrite = true)
              } catch (error: IOException) {
                  throw TaskError.Failure(message = "$source: не скопирован в ${action.to}", cause = error)
              }
          }
      }
  ```
  Одна функция, а не две: в классе станет 10 функций — ниже порога `TooManyFunctions` (11).
- [x] 4. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` и `./gradlew :adapters:test --tests '*FileActionHandlerSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — тест и код вместе.

### Приёмка
- [x] Файлы копируются с папками над ними; файл в копии заменяется; нет источника — сбой с путём
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 4: ядро решает, что делает start
**Объём:** `:core/task/start/` — запрос, факты, решение; факты копии — данные; спеки и данные; ≈ 9 файлов

### Задача 4: действия ветки и копии для start
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/WorktreeCopy.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/IncludedFiles.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartRequest.kt` — только данные
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt` — только данные (решение — задача 5)
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartBranchDecision.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpecData.kt` — общие данные (запросы, задача, папка, ветка, копия)
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartBranchDecisionSpec.kt`, `StartBranchDecisionSpecData.kt`

- [x] 1. Падающий тест.
  `StartFactsSpecData.kt` (в этой задаче — общие данные; случаи `decideStart` добавит задача 5):
  ```kotlin
  package io.github.nakulov.standards.task.start

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.IncludedFiles
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.fact.WorktreeCopy
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.git.BranchName

  const val START_ISSUE = 13
  const val START_SLUG = "task-scripts"
  const val START_BRANCH = "task/13-task-scripts"
  const val START_DEV = "origin/dev"
  const val START_ROOT = "/repo"
  const val START_COPY = "/repo/.worktrees/task-scripts"

  fun makeHereStartRequest(): StartRequest {
      return StartRequest(
          branch = BranchName(
              issue = START_ISSUE,
              slug = START_SLUG,
              long = false,
          ),
          isWorktree = false,
      )
  }

  fun makeCopyStartRequest(): StartRequest {
      return StartRequest(
          branch = BranchName(
              issue = START_ISSUE,
              slug = START_SLUG,
              long = false,
          ),
          isWorktree = true,
      )
  }

  fun makeCleanStartWorkspace(): Workspace {
      return Workspace(
          root = START_ROOT,
          mainRoot = START_ROOT,
          commonDir = "/repo/.git",
          isWorktree = false,
          isClean = true,
          changes = emptyList(),
          currentBranch = "dev",
          worktrees = listOf(START_ROOT),
      )
  }

  fun makeGroomedStartTask(): TaskFacts {
      return TaskFacts(
          number = START_ISSUE,
          isOpen = true,
          isEpic = false,
          isResearch = false,
          openBlockers = emptyList(),
          status = Status.GROOMED,
      )
  }

  fun makeAbsentStartBranch(): BranchFacts {
      return BranchFacts(
          name = START_BRANCH,
          hasLocal = false,
          hasRemote = false,
      )
  }

  fun makeAbsentStartCopy(): WorktreeCopy {
      return WorktreeCopy(
          path = START_COPY,
          isPresent = false,
          isRegistered = false,
          hasChanges = false,
      )
  }

  fun makeNoStartIncluded(): IncludedFiles {
      return IncludedFiles(paths = emptyList(), missing = emptyList())
  }

  fun makeStartRefusal(text: String): Decision.Refused {
      return Decision.Refused(text = text)
  }
  ```
  `StartBranchDecisionSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.start

  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.FileAction
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.IncludedFiles
  import io.github.nakulov.standards.fact.Sync
  import io.github.nakulov.standards.fact.WorktreeCopy
  import io.github.nakulov.standards.task.git.BranchName

  const val START_FROM = "long/5-big"
  const val START_FROM_BASE = "origin/long/5-big"
  const val START_LONG_BRANCH = "long/13-task-scripts"
  const val START_OTHER_FOLDER = "/repo-other"
  const val START_INCLUDED_FILE = "local.properties"
  const val START_MISSING_LINE = "keys.txt"
  const val START_OPENED_TEXT = "ветка task/13-task-scripts открыта в /repo-other — работайте там"
  const val START_OPENED_MAIN_TEXT = "ветка task/13-task-scripts открыта в /repo — работайте там"
  const val START_DIVERGED_TEXT = "локальная task/13-task-scripts расходится с origin/task/13-task-scripts — " +
      "сведите вручную"
  const val START_NO_FROM_TEXT = "нет ветки origin/long/5-big — сначала task start <N> <slug> --long"
  const val START_OCCUPIED_TEXT = "папка /repo/.worktrees/task-scripts занята — работайте там или удалите её"
  const val START_COPY_EXISTS_NOTE = "копия уже есть: /repo/.worktrees/task-scripts"
  const val START_MISSING_NOTE = ".worktreeinclude: keys.txt — нет в основной папке, пропущено"

  fun makeLongStartRequest(): StartRequest {
      return StartRequest(
          branch = BranchName(
              issue = START_ISSUE,
              slug = START_SLUG,
              long = true,
          ),
          isWorktree = false,
      )
  }

  fun makeFromStartRequest(): StartRequest {
      return StartRequest(
          branch = BranchName(
              issue = START_ISSUE,
              slug = START_SLUG,
              long = false,
          ),
          isWorktree = false,
          from = START_FROM,
      )
  }

  fun makePushedFromBranch(): BranchFacts {
      return BranchFacts(
          name = START_FROM,
          hasLocal = false,
          hasRemote = true,
      )
  }

  fun makeOwnStartCopy(): WorktreeCopy {
      return makeStartCopy(isRegistered = true, hasChanges = false)
  }

  fun makeForeignStartCopy(): WorktreeCopy {
      return makeStartCopy(isRegistered = false, hasChanges = false)
  }

  fun makeChangedStartCopy(): WorktreeCopy {
      return makeStartCopy(isRegistered = true, hasChanges = true)
  }

  // Ветка здесь: открыта в другой папке.
  fun makeOpenedElsewhereFacts(): StartFacts {
      return makeHereBranchFacts(branch = makeExistingStartBranch(sync = Sync.SAME, openedAt = START_OTHER_FOLDER))
  }

  fun makeDivergedFacts(): StartFacts {
      return makeHereBranchFacts(branch = makeExistingStartBranch(sync = Sync.DIVERGED, openedAt = null))
  }

  fun makeAbsentFacts(): StartFacts {
      return makeHereBranchFacts(branch = makeAbsentStartBranch())
  }

  fun makeBehindFacts(): StartFacts {
      return makeHereBranchFacts(branch = makeExistingStartBranch(sync = Sync.BEHIND, openedAt = null))
  }

  fun makeRemoteOnlyFacts(): StartFacts {
      return makeHereBranchFacts(branch = makeRemoteOnlyStartBranch())
  }

  // Ветка уже открыта в этой папке — повторный запуск.
  fun makeOpenedMainFacts(): StartFacts {
      return makeHereBranchFacts(branch = makeExistingStartBranch(sync = Sync.SAME, openedAt = START_ROOT))
  }

  fun makeAbsentLongFacts(): StartFacts {
      return StartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeGroomedStartTask(),
          branch = BranchFacts(
              name = START_LONG_BRANCH,
              hasLocal = false,
              hasRemote = false,
          ),
      )
  }

  fun makePushedFromFacts(): StartFacts {
      return makeFromBranchFacts(fromBranch = makePushedFromBranch())
  }

  fun makeMissingFromFacts(): StartFacts {
      return makeFromBranchFacts(
          fromBranch = BranchFacts(
              name = START_FROM,
              hasLocal = false,
              hasRemote = false,
          ),
      )
  }

  // Ветка в копии: открыта в своей копии и отстала от origin — повторный запуск после слияния PR блока.
  fun makeOpenedCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeExistingStartBranch(sync = Sync.BEHIND, openedAt = START_COPY),
          copy = makeOwnStartCopy(),
          included = makeNoStartIncluded(),
      )
  }

  fun makeOpenedMainCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeExistingStartBranch(sync = Sync.SAME, openedAt = START_ROOT),
          copy = makeAbsentStartCopy(),
          included = makeNoStartIncluded(),
      )
  }

  fun makeDivergedCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeExistingStartBranch(sync = Sync.DIVERGED, openedAt = null),
          copy = makeAbsentStartCopy(),
          included = makeNoStartIncluded(),
      )
  }

  fun makeRemoteOnlyCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeRemoteOnlyStartBranch(),
          copy = makeAbsentStartCopy(),
          included = makeListedStartIncluded(),
      )
  }

  fun makeBehindOwnCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeExistingStartBranch(sync = Sync.BEHIND, openedAt = null),
          copy = makeOwnStartCopy(),
          included = makeListedStartIncluded(),
      )
  }

  fun makeForeignCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeRemoteOnlyStartBranch(),
          copy = makeForeignStartCopy(),
          included = makeNoStartIncluded(),
      )
  }

  fun makeChangedCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeRemoteOnlyStartBranch(),
          copy = makeChangedStartCopy(),
          included = makeNoStartIncluded(),
      )
  }

  fun makeOccupiedNewCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeAbsentStartBranch(),
          copy = makeForeignStartCopy(),
          included = makeNoStartIncluded(),
      )
  }

  fun makeNewCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeAbsentStartBranch(),
          copy = makeAbsentStartCopy(),
          included = makeListedStartIncluded(),
      )
  }

  fun makeNewEmptyCopyFacts(): StartFacts {
      return makeCopyBranchFacts(
          branch = makeAbsentStartBranch(),
          copy = makeAbsentStartCopy(),
          included = makeNoStartIncluded(),
      )
  }

  fun makeAbsentBranchDecision(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(BranchAction.CreateBranch(branch = START_BRANCH, base = START_DEV)))
  }

  fun makeBehindBranchDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.SwitchBranch(branch = START_BRANCH),
              BranchAction.FastForward(branch = START_BRANCH),
          ),
      )
  }

  fun makeSwitchBranchDecision(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(BranchAction.SwitchBranch(branch = START_BRANCH)))
  }

  fun makeLongBranchDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.CreateBranch(branch = START_LONG_BRANCH, base = START_DEV),
              GitAction.PushBranch(branch = START_LONG_BRANCH),
          ),
      )
  }

  fun makeFromBranchDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.CreateBranch(branch = START_BRANCH, base = START_FROM_BASE),
              BranchAction.SetBase(branch = START_BRANCH, base = START_FROM),
          ),
      )
  }

  fun makeOpenedCopyDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(BranchAction.FastForward(branch = START_BRANCH, copy = START_COPY)),
          notes = listOf(START_COPY_EXISTS_NOTE),
      )
  }

  fun makeAddCopyDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.AddCopy(copy = START_COPY, branch = START_BRANCH),
              makeIncludedStartCopy(),
          ),
          notes = listOf(START_MISSING_NOTE),
      )
  }

  fun makeSwitchCopyDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.SwitchCopy(copy = START_COPY, branch = START_BRANCH),
              BranchAction.FastForward(branch = START_BRANCH, copy = START_COPY),
          ),
      )
  }

  fun makeNewCopyDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.CreateBranch(
                  branch = START_BRANCH,
                  base = START_DEV,
                  copy = START_COPY,
              ),
              makeIncludedStartCopy(),
          ),
          notes = listOf(START_MISSING_NOTE),
      )
  }

  fun makeNewEmptyCopyDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.CreateBranch(
                  branch = START_BRANCH,
                  base = START_DEV,
                  copy = START_COPY,
              ),
          ),
      )
  }

  private fun makeExistingStartBranch(sync: Sync, openedAt: String?): BranchFacts {
      return BranchFacts(
          name = START_BRANCH,
          hasLocal = true,
          hasRemote = true,
          sync = sync,
          openedAt = openedAt,
      )
  }

  private fun makeRemoteOnlyStartBranch(): BranchFacts {
      return BranchFacts(
          name = START_BRANCH,
          hasLocal = false,
          hasRemote = true,
      )
  }

  private fun makeStartCopy(isRegistered: Boolean, hasChanges: Boolean): WorktreeCopy {
      return WorktreeCopy(
          path = START_COPY,
          isPresent = true,
          isRegistered = isRegistered,
          hasChanges = hasChanges,
      )
  }

  private fun makeListedStartIncluded(): IncludedFiles {
      return IncludedFiles(paths = listOf(START_INCLUDED_FILE), missing = listOf(START_MISSING_LINE))
  }

  private fun makeIncludedStartCopy(): FileAction.CopyFiles {
      return FileAction.CopyFiles(
          paths = listOf(START_INCLUDED_FILE),
          from = START_ROOT,
          to = START_COPY,
      )
  }

  private fun makeHereBranchFacts(branch: BranchFacts): StartFacts {
      return StartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeGroomedStartTask(),
          branch = branch,
      )
  }

  private fun makeFromBranchFacts(fromBranch: BranchFacts): StartFacts {
      return StartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeGroomedStartTask(),
          branch = makeAbsentStartBranch(),
          fromBranch = fromBranch,
      )
  }

  private fun makeCopyBranchFacts(
      branch: BranchFacts,
      copy: WorktreeCopy,
      included: IncludedFiles,
  ): StartFacts {
      return StartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeGroomedStartTask(),
          branch = branch,
          copy = copy,
          included = included,
      )
  }
  ```
  `StartBranchDecisionSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.start

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class StartBranchDecisionSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "ветка здесь: ${case.arg1}" },
          case(
              arg1 = "открыта в другой папке",
              arg2 = makeOpenedElsewhereFacts(),
              arg3 = makeStartRefusal(START_OPENED_TEXT),
          ),
          case(
              arg1 = "разошлась с origin",
              arg2 = makeDivergedFacts(),
              arg3 = makeStartRefusal(START_DIVERGED_TEXT),
          ),
          case(
              arg1 = "ветки нет",
              arg2 = makeAbsentFacts(),
              arg3 = makeAbsentBranchDecision(),
          ),
          case(
              arg1 = "отстала от origin",
              arg2 = makeBehindFacts(),
              arg3 = makeBehindBranchDecision(),
          ),
          case(
              arg1 = "только в origin",
              arg2 = makeRemoteOnlyFacts(),
              arg3 = makeSwitchBranchDecision(),
          ),
          case(
              arg1 = "уже открыта здесь",
              arg2 = makeOpenedMainFacts(),
              arg3 = makeSwitchBranchDecision(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              StartBranchDecision.decideHere(facts, makeHereStartRequest())
          }
      }

      shouldReturnTest(expected = makeLongBranchDecision(), options = TestOptions(name = "новая long-ветка — в origin")) {
          StartBranchDecision.decideHere(makeAbsentLongFacts(), makeLongStartRequest())
      }

      withGivens(
          nameFn = { case -> "ветка от long-ветки: ${case.arg1}" },
          case(
              arg1 = "long-ветка в origin",
              arg2 = makePushedFromFacts(),
              arg3 = makeFromBranchDecision(),
          ),
          case(
              arg1 = "long-ветки нет в origin",
              arg2 = makeMissingFromFacts(),
              arg3 = makeStartRefusal(START_NO_FROM_TEXT),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              StartBranchDecision.decideHere(facts, makeFromStartRequest())
          }
      }

      withGivens(
          nameFn = { case -> "ветка в копии: ${case.arg1}" },
          case(
              arg1 = "открыта в своей копии, отстала",
              arg2 = makeOpenedCopyFacts(),
              arg3 = makeOwnStartCopy(),
              arg4 = makeOpenedCopyDecision(),
          ),
          case(
              arg1 = "открыта в основной папке",
              arg2 = makeOpenedMainCopyFacts(),
              arg3 = makeAbsentStartCopy(),
              arg4 = makeStartRefusal(START_OPENED_MAIN_TEXT),
          ),
          case(
              arg1 = "разошлась с origin",
              arg2 = makeDivergedCopyFacts(),
              arg3 = makeAbsentStartCopy(),
              arg4 = makeStartRefusal(START_DIVERGED_TEXT),
          ),
          case(
              arg1 = "ветка есть, копии нет",
              arg2 = makeRemoteOnlyCopyFacts(),
              arg3 = makeAbsentStartCopy(),
              arg4 = makeAddCopyDecision(),
          ),
          case(
              arg1 = "своя чистая копия, ветка отстала",
              arg2 = makeBehindOwnCopyFacts(),
              arg3 = makeOwnStartCopy(),
              arg4 = makeSwitchCopyDecision(),
          ),
          case(
              arg1 = "ветка есть, папка — не копия",
              arg2 = makeForeignCopyFacts(),
              arg3 = makeForeignStartCopy(),
              arg4 = makeStartRefusal(START_OCCUPIED_TEXT),
          ),
          case(
              arg1 = "ветка есть, в копии правки",
              arg2 = makeChangedCopyFacts(),
              arg3 = makeChangedStartCopy(),
              arg4 = makeStartRefusal(START_OCCUPIED_TEXT),
          ),
          case(
              arg1 = "ветки нет, папка занята",
              arg2 = makeOccupiedNewCopyFacts(),
              arg3 = makeForeignStartCopy(),
              arg4 = makeStartRefusal(START_OCCUPIED_TEXT),
          ),
          case(
              arg1 = "ветки нет",
              arg2 = makeNewCopyFacts(),
              arg3 = makeAbsentStartCopy(),
              arg4 = makeNewCopyDecision(),
          ),
          case(
              arg1 = "ветки нет, файлов .worktreeinclude нет",
              arg2 = makeNewEmptyCopyFacts(),
              arg3 = makeAbsentStartCopy(),
              arg4 = makeNewEmptyCopyDecision(),
          ),
      ) { name, facts, copy, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              StartBranchDecision.decideCopy(facts, makeCopyStartRequest(), copy)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*StartBranchDecisionSpec*'` — падает: `Unresolved reference 'StartBranchDecision'`.
- [x] 3. Минимальный код.
  `WorktreeCopy.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  /**
   * Копия задачи [path] — `.worktrees/<slug>` основной папки: [isPresent] — папка есть, [isRegistered] — она копия
   * этого репозитория, [hasChanges] — в копии незакоммиченные правки.
   */
  data class WorktreeCopy(
      val path: String,
      val isPresent: Boolean,
      val isRegistered: Boolean,
      val hasChanges: Boolean,
  )
  ```
  `IncludedFiles.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  /**
   * Файлы основной папки для новой копии по `.worktreeinclude`: [paths] — от корня основной папки, [missing] —
   * строки-пути списка без шаблона, которых в основной папке нет.
   */
  data class IncludedFiles(
      val paths: List<String>,
      val missing: List<String>,
  )
  ```
  `StartRequest.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.start

  import io.github.nakulov.standards.task.git.BranchName

  /**
   * Аргументы `task start`: ветка задачи [branch], [isWorktree] — ветка в копии `.worktrees/<slug>`, [from] —
   * long-ветка, от которой начинается ветка задачи (`--from`); `null` — от `origin/dev`.
   */
  data class StartRequest(
      val branch: BranchName,
      val isWorktree: Boolean,
      val from: String? = null,
  )
  ```
  `StartFacts.kt` (в этой задаче — только данные):
  ```kotlin
  package io.github.nakulov.standards.task.start

  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.IncludedFiles
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.fact.WorktreeCopy

  /**
   * Факты `task start`: [workspace] — рабочая папка, [task] — задача, [branch] — ветка задачи после `git fetch`;
   * [fromBranch] — long-ветка `--from`, [copy] и [included] — копия и файлы `.worktreeinclude` при `--worktree`;
   * не нужны — `null`.
   */
  data class StartFacts(
      val workspace: Workspace,
      val task: TaskFacts,
      val branch: BranchFacts,
      val fromBranch: BranchFacts? = null,
      val copy: WorktreeCopy? = null,
      val included: IncludedFiles? = null,
  )
  ```
  `StartBranchDecision.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.start

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.FileAction
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.fact.Sync
  import io.github.nakulov.standards.fact.WorktreeCopy
  import io.github.nakulov.standards.rules.Rules

  private const val DEV = "origin/dev"
  private const val ORIGIN = "origin/"
  private const val INCLUDE_LIST = ".worktreeinclude"

  /**
   * Ветка задачи для `task start`: новая — от `origin/dev` или long-ветки `--from`, существующая — переключение и
   * перемотка отставшей; с `--worktree` — то же в копии `.worktrees/<slug>`. Отказ: ветка открыта в другой папке или
   * разошлась с `origin`; нет long-ветки `--from` в `origin`; папка копии занята.
   */
  internal object StartBranchDecision {

      fun decideHere(facts: StartFacts, request: StartRequest): Decision {
          val refusal = Rules.findFirstRefusal(
              { findOpenedRefusal(facts, place = facts.workspace.root) },
              { Rules.findDivergedRefusal(facts.branch) },
          )
          val isExisting = facts.branch.hasLocal || facts.branch.hasRemote
          return when {
              refusal != null -> refusal

              isExisting -> {
                  val switch = BranchAction.SwitchBranch(branch = facts.branch.name)
                  Decision.Proceed(actions = listOf(switch) + createFastForward(facts, copy = null))
              }

              else -> createBranch(
                  facts,
                  request,
                  copy = null,
              )
          }
      }

      fun decideCopy(
          facts: StartFacts,
          request: StartRequest,
          copy: WorktreeCopy,
      ): Decision {
          val refusal = Rules.findFirstRefusal(
              { findOpenedRefusal(facts, place = copy.path) },
              { Rules.findDivergedRefusal(facts.branch) },
          )
          val isExisting = facts.branch.hasLocal || facts.branch.hasRemote
          val existsNote = "копия уже есть: ${copy.path}"
          return when {
              refusal != null -> refusal

              facts.branch.openedAt != null -> Decision.Proceed(
                  actions = createFastForward(facts, copy = copy.path),
                  notes = listOf(existsNote),
              )

              isExisting -> openCopy(facts, copy)

              copy.isPresent -> createOccupiedRefusal(copy)

              else -> createBranch(
                  facts,
                  request,
                  copy = copy.path,
              )
          }
      }

      // Своя чистая копия — копия long-ветки после task done ветки блока — переключается; чужая папка или правки — отказ.
      private fun openCopy(facts: StartFacts, copy: WorktreeCopy): Decision {
          val name = facts.branch.name
          val fastForward = createFastForward(facts, copy = copy.path)
          return when {
              !copy.isPresent -> Decision.Proceed(
                  actions = listOf<Action>(BranchAction.AddCopy(copy = copy.path, branch = name)) + fastForward +
                      listOfNotNull(createCopyFiles(facts, copy = copy.path)),
                  notes = findMissingNotes(facts),
              )

              copy.isRegistered && !copy.hasChanges -> Decision.Proceed(
                  actions = listOf<Action>(BranchAction.SwitchCopy(copy = copy.path, branch = name)) + fastForward,
              )

              else -> createOccupiedRefusal(copy)
          }
      }

      private fun createBranch(
          facts: StartFacts,
          request: StartRequest,
          copy: String?,
      ): Decision {
          val longBase = request.from
          if (longBase != null && facts.fromBranch?.hasRemote != true) {
              return Decision.Refused(text = "нет ветки $ORIGIN$longBase — сначала task start <N> <slug> --long")
          }
          val name = facts.branch.name
          val base = if (longBase == null) DEV else "$ORIGIN$longBase"
          val actions = listOfNotNull<Action>(
              BranchAction.CreateBranch(
                  branch = name,
                  base = base,
                  copy = copy,
              ),
              longBase?.let { long -> BranchAction.SetBase(branch = name, base = long) },
              copy?.let { path -> createCopyFiles(facts, copy = path) },
              if (request.branch.long) GitAction.PushBranch(branch = name) else null,
          )
          return Decision.Proceed(actions = actions, notes = findMissingNotes(facts))
      }

      private fun createCopyFiles(facts: StartFacts, copy: String): FileAction.CopyFiles? {
          val paths = facts.included
              ?.paths
              .orEmpty()
          if (paths.isEmpty()) return null
          return FileAction.CopyFiles(
              paths = paths,
              from = facts.workspace.mainRoot,
              to = copy,
          )
      }

      // Строку-путь без шаблона git молча пропускает, если файла нет, — без заметки этого не узнать.
      private fun findMissingNotes(facts: StartFacts): List<String> {
          return facts.included
              ?.missing
              .orEmpty()
              .map { line -> "$INCLUDE_LIST: $line — нет в основной папке, пропущено" }
      }

      private fun createFastForward(facts: StartFacts, copy: String?): List<BranchAction> {
          if (facts.branch.sync != Sync.BEHIND) return emptyList()
          return listOf(BranchAction.FastForward(branch = facts.branch.name, copy = copy))
      }

      private fun findOpenedRefusal(facts: StartFacts, place: String): Decision.Refused? {
          val openedAt = facts.branch.openedAt
          if (openedAt == null || openedAt == place) return null
          return Decision.Refused(text = "ветка ${facts.branch.name} открыта в $openedAt — работайте там")
      }

      private fun createOccupiedRefusal(copy: WorktreeCopy): Decision.Refused {
          return Decision.Refused(text = "папка ${copy.path} занята — работайте там или удалите её")
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*StartBranchDecisionSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`, покрытие `:core` — 100.
- [x] 6. Коммит — тест и код вместе.

### Задача 5: решение start — отказы, исследование, статус
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt` — `decideStart`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpecData.kt` — случаи
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpec.kt`

- [x] 1. Падающий тест.
  `StartFactsSpecData.kt` — импорты `io.github.nakulov.standards.action.BranchAction`, `io.github.nakulov.standards.action.GitHubAction`; после констант:
  ```kotlin
  const val START_BLOCKER = 3
  const val START_OTHER_BLOCKER = 4
  const val START_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
  const val START_CLOSED_TEXT = "#13 закрыта"
  const val START_EPIC_TEXT = "#13 — эпик: в работу берутся его подзадачи"
  const val START_BACKLOG_TEXT = "#13 в статусе «Backlog» — сначала груминг"
  const val START_BLOCKED_TEXT = "#13 заблокирована: #3, #4 открыты"
  const val START_RESEARCH_NOTE = "#13 — исследование: ветка не нужна"
  const val START_RESEARCH_COPY_TEXT = "#13 — исследование: ветка и копия не нужны"
  const val START_ALREADY_NOTE = "#13 уже In progress"
  ```
  в конец файла:
  ```kotlin
  fun makeDirtyStartFacts(): StartFacts {
      return makeHereStartFacts(workspace = makeDirtyStartWorkspace(), task = makeGroomedStartTask())
  }

  // Две причины сразу: отказ — первая по порядку.
  fun makeDirtyClosedStartFacts(): StartFacts {
      return makeHereStartFacts(workspace = makeDirtyStartWorkspace(), task = makeClosedStartTask())
  }

  fun makeClosedStartFacts(): StartFacts {
      return makeHereStartFacts(workspace = makeCleanStartWorkspace(), task = makeClosedStartTask())
  }

  fun makeEpicStartFacts(): StartFacts {
      return makeHereStartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeStartTask(
              isOpen = true,
              isEpic = true,
              isResearch = false,
              openBlockers = emptyList(),
              status = Status.GROOMED,
          ),
      )
  }

  fun makeBacklogStartFacts(): StartFacts {
      return makeHereStartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeStartTask(
              isOpen = true,
              isEpic = false,
              isResearch = false,
              openBlockers = emptyList(),
              status = Status.BACKLOG,
          ),
      )
  }

  fun makeBlockedStartFacts(): StartFacts {
      return makeHereStartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeStartTask(
              isOpen = true,
              isEpic = false,
              isResearch = false,
              openBlockers = listOf(START_BLOCKER, START_OTHER_BLOCKER),
              status = Status.GROOMED,
          ),
      )
  }

  fun makeResearchStartFacts(): StartFacts {
      return makeHereStartFacts(workspace = makeCleanStartWorkspace(), task = makeResearchStartTask())
  }

  fun makeNewStartFacts(): StartFacts {
      return makeHereStartFacts(workspace = makeCleanStartWorkspace(), task = makeGroomedStartTask())
  }

  fun makeInProgressStartFacts(): StartFacts {
      return makeHereStartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeStartTask(
              isOpen = true,
              isEpic = false,
              isResearch = false,
              openBlockers = emptyList(),
              status = Status.IN_PROGRESS,
          ),
      )
  }

  fun makeCopyResearchStartFacts(): StartFacts {
      return makeCopyStartFacts(workspace = makeCleanStartWorkspace(), task = makeResearchStartTask())
  }

  // С --worktree правки основной папки не мешают.
  fun makeDirtyCopyStartFacts(): StartFacts {
      return makeCopyStartFacts(workspace = makeDirtyStartWorkspace(), task = makeGroomedStartTask())
  }

  fun makeNewStartDecision(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(makeStartBranchCreate(), makeStartMove()))
  }

  fun makeInProgressStartDecision(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(makeStartBranchCreate()), notes = listOf(START_ALREADY_NOTE))
  }

  fun makeResearchStartDecision(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(makeStartMove()), notes = listOf(START_RESEARCH_NOTE))
  }

  fun makeDirtyCopyStartDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.CreateBranch(
                  branch = START_BRANCH,
                  base = START_DEV,
                  copy = START_COPY,
              ),
              makeStartMove(),
          ),
      )
  }

  private fun makeDirtyStartWorkspace(): Workspace {
      val change = "README.md"
      return Workspace(
          root = START_ROOT,
          mainRoot = START_ROOT,
          commonDir = "/repo/.git",
          isWorktree = false,
          isClean = false,
          changes = listOf(change),
          currentBranch = "dev",
          worktrees = listOf(START_ROOT),
      )
  }

  private fun makeClosedStartTask(): TaskFacts {
      return makeStartTask(
          isOpen = false,
          isEpic = false,
          isResearch = false,
          openBlockers = emptyList(),
          status = Status.GROOMED,
      )
  }

  private fun makeResearchStartTask(): TaskFacts {
      return makeStartTask(
          isOpen = true,
          isEpic = false,
          isResearch = true,
          openBlockers = emptyList(),
          status = Status.GROOMED,
      )
  }

  private fun makeStartTask(
      isOpen: Boolean,
      isEpic: Boolean,
      isResearch: Boolean,
      openBlockers: List<Int>,
      status: Status,
  ): TaskFacts {
      return TaskFacts(
          number = START_ISSUE,
          isOpen = isOpen,
          isEpic = isEpic,
          isResearch = isResearch,
          openBlockers = openBlockers,
          status = status,
      )
  }

  private fun makeHereStartFacts(workspace: Workspace, task: TaskFacts): StartFacts {
      return StartFacts(
          workspace = workspace,
          task = task,
          branch = makeAbsentStartBranch(),
      )
  }

  private fun makeCopyStartFacts(workspace: Workspace, task: TaskFacts): StartFacts {
      return StartFacts(
          workspace = workspace,
          task = task,
          branch = makeAbsentStartBranch(),
          copy = makeAbsentStartCopy(),
          included = makeNoStartIncluded(),
      )
  }

  private fun makeStartBranchCreate(): BranchAction.CreateBranch {
      return BranchAction.CreateBranch(branch = START_BRANCH, base = START_DEV)
  }

  private fun makeStartMove(): GitHubAction.MoveCard {
      return GitHubAction.MoveCard(issue = START_ISSUE, status = Status.IN_PROGRESS)
  }
  ```
  `StartFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.start

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class StartFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "start: ${case.arg1}" },
          case(
              arg1 = "правки в рабочей папке",
              arg2 = makeDirtyStartFacts(),
              arg3 = makeStartRefusal(START_DIRTY_TEXT),
          ),
          case(
              arg1 = "правки и задача закрыта",
              arg2 = makeDirtyClosedStartFacts(),
              arg3 = makeStartRefusal(START_DIRTY_TEXT),
          ),
          case(
              arg1 = "задача закрыта",
              arg2 = makeClosedStartFacts(),
              arg3 = makeStartRefusal(START_CLOSED_TEXT),
          ),
          case(
              arg1 = "эпик",
              arg2 = makeEpicStartFacts(),
              arg3 = makeStartRefusal(START_EPIC_TEXT),
          ),
          case(
              arg1 = "задача в Backlog",
              arg2 = makeBacklogStartFacts(),
              arg3 = makeStartRefusal(START_BACKLOG_TEXT),
          ),
          case(
              arg1 = "открыты блокеры",
              arg2 = makeBlockedStartFacts(),
              arg3 = makeStartRefusal(START_BLOCKED_TEXT),
          ),
          case(
              arg1 = "исследование",
              arg2 = makeResearchStartFacts(),
              arg3 = makeResearchStartDecision(),
          ),
          case(
              arg1 = "ветки нет, задача в Groomed",
              arg2 = makeNewStartFacts(),
              arg3 = makeNewStartDecision(),
          ),
          case(
              arg1 = "ветки нет, задача уже In progress",
              arg2 = makeInProgressStartFacts(),
              arg3 = makeInProgressStartDecision(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideStart(makeHereStartRequest())
          }
      }

      withGivens(
          nameFn = { case -> "start --worktree: ${case.arg1}" },
          case(
              arg1 = "исследование",
              arg2 = makeCopyResearchStartFacts(),
              arg3 = makeStartRefusal(START_RESEARCH_COPY_TEXT),
          ),
          case(
              arg1 = "правки в основной папке",
              arg2 = makeDirtyCopyStartFacts(),
              arg3 = makeDirtyCopyStartDecision(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideStart(makeCopyStartRequest())
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*StartFactsSpec*'` — падает: `Unresolved reference 'decideStart'`.
- [x] 3. Минимальный код. `StartFacts.kt` — импорты `io.github.nakulov.standards.action.Decision`, `io.github.nakulov.standards.lifecycle.TaskLifecycle`, `io.github.nakulov.standards.rules.Rules`; над KDoc класса:
  ```kotlin
  private const val EPIC_HINT = "в работу берутся его подзадачи"
  ```
  после класса:
  ```kotlin

  /**
   * Задача в работу: ветка — по [StartBranchDecision], затем статус по таблице `start`; исследование — без ветки.
   * Отказ: правки в рабочей папке без `--worktree`; задача закрыта, эпик, не в Groomed или In progress, заблокирована;
   * исследование с `--worktree`; отказы ветки и копии — [StartBranchDecision].
   */
  fun StartFacts.decideStart(request: StartRequest): Decision {
      val status = TaskLifecycle.decideOnStart(task.number, task.status)
      val refusal = Rules.findFirstRefusal(
          { findUncommittedRefusal(request) },
          { Rules.findClosedRefusal(task) },
          { Rules.findEpicRefusal(task, hint = EPIC_HINT) },
          { status as? Decision.Refused },
          { findBlockedRefusal() },
      )
      if (refusal != null) return refusal
      val worktreeCopy = copy
      val work = when {
          task.isResearch -> decideResearch(request)
          worktreeCopy != null -> StartBranchDecision.decideCopy(this, request, worktreeCopy)
          else -> StartBranchDecision.decideHere(this, request)
      }
      // Отказ таблицы start вернулся выше: здесь статус — перевод или заметка.
      return createStartDecision(work, status as Decision.Proceed)
  }

  // С --worktree основная папка не переключается: правки в ней не мешают.
  private fun StartFacts.findUncommittedRefusal(request: StartRequest): Decision.Refused? {
      if (request.isWorktree) return null
      return Rules.findUncommittedRefusal(workspace)
  }

  private fun StartFacts.findBlockedRefusal(): Decision.Refused? {
      if (task.openBlockers.isEmpty()) return null
      val blockers = task.openBlockers.joinToString { blocker -> "#$blocker" }
      return Decision.Refused(text = "#${task.number} заблокирована: $blockers открыты")
  }

  private fun StartFacts.decideResearch(request: StartRequest): Decision {
      if (request.isWorktree) return Decision.Refused(text = "#${task.number} — исследование: ветка и копия не нужны")
      val researchNote = "#${task.number} — исследование: ветка не нужна"
      return Decision.Proceed(actions = emptyList(), notes = listOf(researchNote))
  }

  // Действия ветки — до статуса: сбой git останавливает выполнение раньше, чем задача уйдёт в In progress.
  private fun createStartDecision(work: Decision, status: Decision.Proceed): Decision {
      if (work !is Decision.Proceed) return work
      return Decision.Proceed(actions = work.actions + status.actions, notes = work.notes + status.notes)
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*StartFactsSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`, покрытие `:core` — 100.
- [x] 6. Коммит — тест и код вместе.

### Приёмка
- [x] Отказы — в порядке и с текстами `docs/commands/start.md`; при двух причинах — первая
- [x] Исследование — без ветки; с `--worktree` — отказ
- [x] Действия ветки — до статуса; заметка «уже In progress» — без перевода
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 5: ядро читает факты копии задачи
**Объём:** адаптер `WorktreeFacts`, факты копии в порту `GitFactSource` и `GitFacts`, `collectStartFacts`; ≈ 9 файлов

### Задача 6: факты копий в адаптере
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/WorktreeFacts.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/WorktreeFactsSpec.kt`, `WorktreeFactsSpecData.kt`

- [x] 1. Падающий тест.
  `WorktreeFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import io.github.nakulov.standards.fact.IncludedFiles
  import io.github.nakulov.standards.fact.WorktreeCopy
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val WORKTREE_MAIN = "/repo"
  const val WORKTREE_SLUG = "task-scripts"
  const val WORKTREE_COPY = "/repo/.worktrees/task-scripts"
  const val WORKTREE_LIST = "/repo/.worktreeinclude"
  const val WORKTREE_PROPERTIES = "/repo/local.properties"
  const val WORKTREE_IDEA = "/repo/.idea"
  const val WORKTREE_PROPERTIES_TEXT = "sdk.dir=/sdk\n"
  const val WORKTREE_MISSING = "keys.txt"

  // Файл, папка, шаблон, комментарий, исключение и путь, которого нет в основной папке.
  const val WORKTREE_LIST_TEXT = "local.properties\n.idea/\n*.jks\n# ключи\n!.idea/workspace.xml\nkeys.txt\n"
  const val WORKTREE_BRANCH = "task/13-task-scripts"

  fun makeWorktreeFileSystem(): FileSystem {
      return Jimfs.newFileSystem(Configuration.unix())
  }

  // Папка — состояние диска до чтения фактов.
  fun makeWorktreeFolder(fileSystem: FileSystem, path: String): Path {
      return fileSystem.getPath(path)
          .createDirectories()
  }

  // Файл с текстом и папками над ним — состояние диска до чтения фактов.
  fun makeWorktreeFile(
      fileSystem: FileSystem,
      path: String,
      text: String,
  ): Path {
      val file = fileSystem.getPath(path)
      file.parent
          .createDirectories()
      file.writeText(text)
      return file
  }

  fun makeMainOnlyWorktrees(): List<String> {
      return listOf(WORKTREE_MAIN)
  }

  fun makeCopyWorktrees(): List<String> {
      return listOf(WORKTREE_MAIN, WORKTREE_COPY)
  }

  fun makeAbsentCopy(): WorktreeCopy {
      return WorktreeCopy(
          path = WORKTREE_COPY,
          isPresent = false,
          isRegistered = false,
          hasChanges = false,
      )
  }

  fun makeForeignCopy(): WorktreeCopy {
      return makePresentCopy(isRegistered = false, hasChanges = false)
  }

  fun makeCleanCopy(): WorktreeCopy {
      return makePresentCopy(isRegistered = true, hasChanges = false)
  }

  fun makeChangedCopy(): WorktreeCopy {
      return makePresentCopy(isRegistered = true, hasChanges = true)
  }

  fun makeWorktreeIncludedPaths(): List<String> {
      return listOf("local.properties", ".idea/x.xml")
  }

  fun makeNoIncludedFiles(): IncludedFiles {
      return IncludedFiles(paths = emptyList(), missing = emptyList())
  }

  fun makeListedIncludedFiles(): IncludedFiles {
      return IncludedFiles(paths = makeWorktreeIncludedPaths(), missing = listOf(WORKTREE_MISSING))
  }

  private fun makePresentCopy(isRegistered: Boolean, hasChanges: Boolean): WorktreeCopy {
      return WorktreeCopy(
          path = WORKTREE_COPY,
          isPresent = true,
          isRegistered = isRegistered,
          hasChanges = hasChanges,
      )
  }
  ```
  `WorktreeFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.git.GitCommits
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.git.GitWorktrees
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class WorktreeFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeWorktreeFileSystem()
      val repository = mockk<GitRepository> {
          every { mainRoot() } returns WORKTREE_MAIN
      }
      val worktrees = mockk<GitWorktrees> {
          every { copyPath(WORKTREE_SLUG) } returns WORKTREE_COPY
          every { openedAt(WORKTREE_BRANCH) } returns WORKTREE_COPY
      }
      val commits = mockk<GitCommits>()
      val files = mockk<FileFacts>()
      val facts = WorktreeFacts(
          repository = repository,
          worktrees = worktrees,
          commits = commits,
          files = files,
          fileSystem = fileSystem,
      )

      shouldReturnTest(expected = makeAbsentCopy(), options = TestOptions(name = "папки копии нет")) {
          facts.getCopy(WORKTREE_SLUG)
      }

      withGivens(
          nameFn = { case -> "папка копии есть, копии репозитория: ${case.arg2}, правки: ${case.arg3}" },
          case(
              arg1 = makeForeignCopy(),
              arg2 = makeMainOnlyWorktrees(),
              arg3 = false,
          ),
          case(
              arg1 = makeCleanCopy(),
              arg2 = makeCopyWorktrees(),
              arg3 = false,
          ),
          case(
              arg1 = makeChangedCopy(),
              arg2 = makeCopyWorktrees(),
              arg3 = true,
          ),
      ) { expected, paths, hasChanges ->
          makeWorktreeFolder(fileSystem, path = WORKTREE_COPY)
          every { worktrees.worktrees() } returns paths
          every { commits.hasChanges(WORKTREE_COPY) } returns hasChanges
          shouldReturnTest(expected) {
              facts.getCopy(WORKTREE_SLUG)
          }
      }

      shouldReturnTest(expected = makeNoIncludedFiles(), options = TestOptions(name = "нет .worktreeinclude")) {
          every { files.findFileText(WORKTREE_LIST) } returns null
          facts.getIncludedFiles()
      }

      given(name = "список .worktreeinclude: файл, папка, шаблон, комментарий, исключение и путь, которого нет") {
          makeWorktreeFile(
              fileSystem,
              path = WORKTREE_PROPERTIES,
              text = WORKTREE_PROPERTIES_TEXT,
          )
          makeWorktreeFolder(fileSystem, path = WORKTREE_IDEA)
          every { files.findFileText(WORKTREE_LIST) } returns WORKTREE_LIST_TEXT
          every { worktrees.includedPaths(WORKTREE_MAIN, WORKTREE_LIST) } returns makeWorktreeIncludedPaths()
          shouldReturnTest(expected = makeListedIncludedFiles()) {
              facts.getIncludedFiles()
          }
      }

      shouldReturnTest(expected = makeCopyWorktrees()) {
          every { worktrees.worktrees() } returns makeCopyWorktrees()
          facts.getWorktrees()
      }

      shouldReturnTest(expected = WORKTREE_COPY, input = WORKTREE_BRANCH) { branch ->
          facts.findOpenedAt(branch)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*WorktreeFactsSpec*'` — падает: `Unresolved reference 'WorktreeFacts'`.
- [x] 3. Минимальный код.
  `WorktreeFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.IncludedFiles
  import io.github.nakulov.standards.fact.WorktreeCopy
  import io.github.nakulov.standards.task.git.GitCommits
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.git.GitWorktrees
  import jakarta.inject.Inject
  import java.nio.file.FileSystem
  import kotlin.io.path.exists
  import kotlin.io.path.notExists

  private const val INCLUDE_LIST = ".worktreeinclude"
  private const val SPECIAL_STARTS = "#!"
  private const val PATTERN_CHARS = "*?["

  /**
   * Факты копий репозитория для [GitFacts]: список копий, где открыта ветка, папка `.worktrees/<slug>` основной папки
   * и файлы для новой копии по `.worktreeinclude` — так их отбирает Claude Code; шаблоны разбирает git. Список читает
   * [FileFacts]: сбой чтения там уже переведён в сбой `task`.
   */
  class WorktreeFacts
  @Inject constructor(
      private val repository: GitRepository,
      private val worktrees: GitWorktrees,
      private val commits: GitCommits,
      private val files: FileFacts,
      private val fileSystem: FileSystem,
  ) {

      fun getWorktrees(): List<String> {
          return worktrees.worktrees()
      }

      /** Папка, где открыта ветка [branch]; нигде — `null`. */
      fun findOpenedAt(branch: String): String? {
          return worktrees.openedAt(branch)
      }

      // Правки ищутся только в своей копии: в чужой папке git status — не про этот репозиторий.
      fun getCopy(slug: String): WorktreeCopy {
          val path = worktrees.copyPath(slug)
          val isPresent = fileSystem.getPath(path)
              .exists()
          val isRegistered = isPresent && path in worktrees.worktrees()
          return WorktreeCopy(
              path = path,
              isPresent = isPresent,
              isRegistered = isRegistered,
              hasChanges = isRegistered && commits.hasChanges(path),
          )
      }

      fun getIncludedFiles(): IncludedFiles {
          val main = repository.mainRoot()
          val list = fileSystem.getPath(main, INCLUDE_LIST)
              .toString()
          val text = files.findFileText(list) ?: return IncludedFiles(paths = emptyList(), missing = emptyList())
          return IncludedFiles(
              paths = worktrees.includedPaths(main, list),
              missing = findMissing(main, text),
          )
      }

      // Строку-путь без шаблона git молча пропускает, если файла нет, — без заметки этого не узнать.
      private fun findMissing(main: String, text: String): List<String> {
          return text.lines()
              .map { line -> line.trim() }
              .filter { line -> isPlainPath(line) }
              .filter { line ->
                  fileSystem.getPath(main, line.removeSuffix(suffix = "/"))
                      .notExists()
              }
      }

      private fun isPlainPath(line: String): Boolean {
          return line.isNotEmpty() && line.first() !in SPECIAL_STARTS && line.none { char -> char in PATTERN_CHARS }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*WorktreeFactsSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — тест и код вместе.

### Задача 7: сбор фактов start
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt` — два факта копии
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt` — вход `WorktreeFacts` вместо `GitWorktrees`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt` — мок `WorktreeFacts`, факты копии
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartRequest.kt` — `collectStartFacts`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartRequestSpec.kt`

- [x] 1. Падающие тесты.
  `GitFactsSpec.kt` — импорт `io.github.nakulov.standards.task.git.GitWorktrees` убрать; мок `worktrees` заменить на:
  ```kotlin
      val worktree = mockk<WorktreeFacts> {
          every { getWorktrees() } returns makeWorktreePaths()
          every { findOpenedAt(BRANCH) } returns WORKTREE
          every { getCopy(WORKTREE_SLUG) } returns makeCleanCopy()
          every { getIncludedFiles() } returns makeListedIncludedFiles()
      }
  ```
  в создании `GitFacts` строку `worktrees = worktrees,` — на `worktree = worktree,`; в `verifySequence` случая «ветка есть локально и в origin» последнюю строку `worktrees.openedAt(BRANCH)` — на `worktree.findOpenedAt(BRANCH)`; перед закрывающей `})`:
  ```kotlin

      shouldReturnTest(expected = makeCleanCopy(), input = WORKTREE_SLUG) { slug ->
          git.getCopy(slug)
      }

      shouldReturnTest(expected = makeListedIncludedFiles()) {
          git.getIncludedFiles()
      }
  ```
  `AdapterFactSourceSpec.kt` — в мок `git` после `every { getBranch(BRANCH) } returns makeBranch(Sync.SAME)`:
  ```kotlin
          every { getCopy(WORKTREE_SLUG) } returns makeCleanCopy()
          every { getIncludedFiles() } returns makeListedIncludedFiles()
  ```
  перед закрывающей `})`:
  ```kotlin

      shouldReturnTest(expected = makeCleanCopy(), input = WORKTREE_SLUG) { slug ->
          source.getCopy(slug)
      }

      shouldReturnTest(expected = makeListedIncludedFiles()) {
          source.getIncludedFiles()
      }
  ```
  Данные — из `WorktreeFactsSpecData.kt` задачи 6 (тот же пакет). `StartRequestSpec.kt` — запросы и факты из `StartFactsSpecData.kt` и `StartBranchDecisionSpecData.kt` задач 4–5:
  ```kotlin
  package io.github.nakulov.standards.task.start

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class StartRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { getWorkspace() } returns makeCleanStartWorkspace()
          every { getTask(START_ISSUE) } returns makeGroomedStartTask()
          every { getBranch(START_BRANCH) } returns makeAbsentStartBranch()
          every { getBranch(START_FROM) } returns makePushedFromBranch()
          every { getCopy(START_SLUG) } returns makeAbsentStartCopy()
          every { getIncludedFiles() } returns makeNoStartIncluded()
      }

      given(name = "ветка здесь: ни ветки --from, ни копии") {
          `when` {
              val facts = makeHereStartRequest().collectStartFacts(source)
              then {
                  facts shouldBe makeNewStartFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.getTask(START_ISSUE)
                      source.getBranch(START_BRANCH)
                  }
              }
          }
      }

      given(name = "ветка от long-ветки") {
          `when` {
              val facts = makeFromStartRequest().collectStartFacts(source)
              then {
                  facts shouldBe makePushedFromFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.getTask(START_ISSUE)
                      source.getBranch(START_BRANCH)
                      source.getBranch(START_FROM)
                  }
              }
          }
      }

      given(name = "ветка в копии") {
          `when` {
              val facts = makeCopyStartRequest().collectStartFacts(source)
              then {
                  facts shouldBe makeNewEmptyCopyFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.getTask(START_ISSUE)
                      source.getBranch(START_BRANCH)
                      source.getCopy(START_SLUG)
                      source.getIncludedFiles()
                  }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*StartRequestSpec*'` — падает: `Unresolved reference 'getCopy'` (в `FactSource` нет). Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — падает: `No parameter with name 'worktree' found`.
- [x] 3. Минимальный код.
  `GitFactSource.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.fact

  /** Факты git для решения команды — только чтение; реализация — в `:adapters`. */
  interface GitFactSource {

      fun getWorkspace(): Workspace

      /** Ветка [name]; `git fetch` — внутри: расхождение с origin считается по свежему origin. */
      fun getBranch(name: String): BranchFacts

      /** Копия задачи со [slug] — `.worktrees/<slug>` основной папки. */
      fun getCopy(slug: String): WorktreeCopy

      /** Файлы основной папки для новой копии по `.worktreeinclude`; списка нет — пусто. */
      fun getIncludedFiles(): IncludedFiles
  }
  ```
  `GitFacts.kt`: импорт `io.github.nakulov.standards.task.git.GitWorktrees` — на `io.github.nakulov.standards.fact.IncludedFiles` и `io.github.nakulov.standards.fact.WorktreeCopy`; KDoc класса — `/** Факты git: рабочая папка, ветка и копия задачи. */`; в конструкторе `private val worktrees: GitWorktrees,` — на `private val worktree: WorktreeFacts,`; в `getWorkspace` `worktrees = worktrees.worktrees(),` — на `worktrees = worktree.getWorktrees(),`; в `getBranch` `openedAt = worktrees.openedAt(name),` — на `openedAt = worktree.findOpenedAt(name),`; после `getBranch`:
  ```kotlin

      override fun getCopy(slug: String): WorktreeCopy {
          return worktree.getCopy(slug)
      }

      override fun getIncludedFiles(): IncludedFiles {
          return worktree.getIncludedFiles()
      }
  ```
  `AdapterFactSource.kt` не меняется: `GitFactSource by git` делегирует и новые факты.
  `StartRequest.kt` — импорт `io.github.nakulov.standards.fact.FactSource`; после класса:
  ```kotlin

  /**
   * Факты решения [decideStart]. Ветка `--from`, копия и файлы `.worktreeinclude` читаются, только когда нужны:
   * у каждого чтения — свой `git`.
   */
  fun StartRequest.collectStartFacts(source: FactSource): StartFacts {
      return StartFacts(
          workspace = source.getWorkspace(),
          task = source.getTask(branch.issue),
          branch = source.getBranch(branch.toString()),
          fromBranch = from?.let { name -> source.getBranch(name) },
          copy = if (isWorktree) source.getCopy(branch.slug) else null,
          included = if (isWorktree) source.getIncludedFiles() else null,
      )
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*StartRequestSpec*'`, `./gradlew :adapters:test --tests '*GitFactsSpec*'` и `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (граф Dagger собирает `GitFacts` с `WorktreeFacts`).
- [x] 6. Коммит — тест и код вместе.

### Приёмка
- [x] Копия: нет папки / чужая / своя чистая / своя с правками — факты различаются; правки ищутся только в своей копии
- [x] `.worktreeinclude`: нет списка — пусто; строки-пути, которых нет, — в `missing`; шаблоны, комментарии, исключения — нет
- [x] Факты копии — в порту `GitFactSource`; параметров конструктора у `GitFacts` и `AdapterFactSource` не прибавилось
- [x] Сбор фактов: здесь — три чтения; с `--from` — четыре; с `--worktree` — пять
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 6: `task start` работает по схеме ядра
**Объём:** Clikt-команда `start`, регистрация, удаление прежней, бейзлайны; ≈ 10 файлов (+ 6 удалённых)

### Задача 8: Clikt-команда start вместо прежней
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/StartCommand.kt`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/StartCommandSpec.kt`, `StartCommandSpecData.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `provideStart`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/FlowCommandModule.kt` — без `provideStart`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt` — без строки `start`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — без `start`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — без записей `start`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/StartCommand.kt`, `WorktreeFiles.kt`; `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/StartCommandSpec.kt`, `StartCommandSpecData.kt`, `WorktreeFilesSpec.kt`, `WorktreeFilesSpecData.kt`

- [x] 1. Падающий тест.
  `StartCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.IncludedFiles
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.fact.WorktreeCopy
  import io.github.nakulov.standards.lifecycle.Status

  const val START_COMMAND_ISSUE = 13
  const val START_COMMAND_SLUG = "task-scripts"
  const val START_COMMAND_BRANCH = "task/13-task-scripts"
  const val START_COMMAND_LONG_BRANCH = "long/13-task-scripts"
  const val START_COMMAND_FROM = "long/5-big"
  const val START_COMMAND_ROOT = "/work"
  const val START_COMMAND_COPY = "/work/.worktrees/task-scripts"
  const val START_COMMAND_CLOSED_TEXT = "#13 закрыта"
  const val START_COMMAND_CREATE_REPORT = "ветка task/13-task-scripts от origin/dev — копия /work/.worktrees/task-scripts"
  const val START_COMMAND_MOVE_REPORT = "#13 → In progress"

  fun makeHereStartArgs(): List<String> {
      return listOf("13", "task-scripts")
  }

  fun makeLongStartArgs(): List<String> {
      return listOf(
          "13",
          "task-scripts",
          "--long",
      )
  }

  fun makeFromStartArgs(): List<String> {
      return listOf(
          "13",
          "task-scripts",
          "--from",
          START_COMMAND_FROM,
      )
  }

  fun makeWorktreeStartArgs(): List<String> {
      return listOf(
          "13",
          "task-scripts",
          "--worktree",
      )
  }

  fun makeNoStartArgs(): List<String> {
      return emptyList()
  }

  fun makeWordIssueStartArgs(): List<String> {
      return listOf("abc", "task-scripts")
  }

  fun makeExtraStartArgs(): List<String> {
      return listOf(
          "13",
          "task-scripts",
          "extra",
      )
  }

  // --from — не long-ветка.
  fun makeTaskFromStartArgs(): List<String> {
      return listOf(
          "13",
          "task-scripts",
          "--from",
          "task/5-x",
      )
  }

  fun makeLongFromStartArgs(): List<String> {
      return listOf(
          "13",
          "task-scripts",
          "--long",
          "--from",
          START_COMMAND_FROM,
      )
  }

  fun makeBadSlugStartArgs(): List<String> {
      return listOf("13", "Bad_Slug")
  }

  fun makeStartCommandWorkspace(): Workspace {
      return Workspace(
          root = START_COMMAND_ROOT,
          mainRoot = START_COMMAND_ROOT,
          commonDir = "/work/.git",
          isWorktree = false,
          isClean = true,
          changes = emptyList(),
          currentBranch = "dev",
          worktrees = listOf(START_COMMAND_ROOT),
      )
  }

  fun makeClosedStartCommandTask(): TaskFacts {
      return makeStartCommandTask(isOpen = false)
  }

  fun makeGroomedStartCommandTask(): TaskFacts {
      return makeStartCommandTask(isOpen = true)
  }

  fun makeAbsentStartCommandBranch(): BranchFacts {
      return BranchFacts(
          name = START_COMMAND_BRANCH,
          hasLocal = false,
          hasRemote = false,
      )
  }

  fun makeAbsentLongStartCommandBranch(): BranchFacts {
      return BranchFacts(
          name = START_COMMAND_LONG_BRANCH,
          hasLocal = false,
          hasRemote = false,
      )
  }

  fun makePushedFromStartCommandBranch(): BranchFacts {
      return BranchFacts(
          name = START_COMMAND_FROM,
          hasLocal = false,
          hasRemote = true,
      )
  }

  fun makeAbsentStartCommandCopy(): WorktreeCopy {
      return WorktreeCopy(
          path = START_COMMAND_COPY,
          isPresent = false,
          isRegistered = false,
          hasChanges = false,
      )
  }

  fun makeNoStartCommandIncluded(): IncludedFiles {
      return IncludedFiles(paths = emptyList(), missing = emptyList())
  }

  fun makeStartCommandCopyBranch(): BranchAction.CreateBranch {
      return BranchAction.CreateBranch(
          branch = START_COMMAND_BRANCH,
          base = "origin/dev",
          copy = START_COMMAND_COPY,
      )
  }

  fun makeStartCommandMove(): GitHubAction.MoveCard {
      return GitHubAction.MoveCard(issue = START_COMMAND_ISSUE, status = Status.IN_PROGRESS)
  }

  private fun makeStartCommandTask(isOpen: Boolean): TaskFacts {
      return TaskFacts(
          number = START_COMMAND_ISSUE,
          isOpen = isOpen,
          isEpic = false,
          isResearch = false,
          openBlockers = emptyList(),
          status = Status.GROOMED,
      )
  }
  ```
  `StartCommandSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.ProgramResult
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.context
  import com.github.ajalt.clikt.core.obj
  import com.github.ajalt.clikt.core.parse
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldThrowExactlyTest
  import io.github.nakulov.kotestkit.shouldThrowTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceComponent
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class StartCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      // Задача закрыта — решение отказывает: проверяется разбор в запрос, а не решение.
      val source = mockk<FactSource> {
          every { getWorkspace() } returns makeStartCommandWorkspace()
          every { getTask(START_COMMAND_ISSUE) } returns makeClosedStartCommandTask()
          every { getBranch(START_COMMAND_BRANCH) } returns makeAbsentStartCommandBranch()
          every { getBranch(START_COMMAND_LONG_BRANCH) } returns makeAbsentLongStartCommandBranch()
          every { getBranch(START_COMMAND_FROM) } returns makePushedFromStartCommandBranch()
          every { getCopy(START_COMMAND_SLUG) } returns makeAbsentStartCommandCopy()
          every { getIncludedFiles() } returns makeNoStartCommandIncluded()
      }
      val executor = mockk<ActionExecutor>(relaxUnitFun = true)
      val console = mockk<Console>(relaxUnitFun = true)
      val workspace = mockk<WorkspaceComponent> {
          every { getFactSource() } returns source
          every { getActionExecutor() } returns executor
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val command = StartCommand(component, console)
      command.context { obj = directory }

      withGivens(
          nameFn = { case -> "ветка ${case.arg2} здесь" },
          case(arg1 = makeHereStartArgs(), arg2 = START_COMMAND_BRANCH),
          case(arg1 = makeLongStartArgs(), arg2 = START_COMMAND_LONG_BRANCH),
      ) { args, branch ->
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(args)
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.getTask(START_COMMAND_ISSUE)
                      source.getBranch(branch)
                      workspace.getActionExecutor()
                      console.error(START_COMMAND_CLOSED_TEXT)
                  }
              }
          }
      }

      given(name = "--from long-ветка") {
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(makeFromStartArgs())
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.getTask(START_COMMAND_ISSUE)
                      source.getBranch(START_COMMAND_BRANCH)
                      source.getBranch(START_COMMAND_FROM)
                      workspace.getActionExecutor()
                      console.error(START_COMMAND_CLOSED_TEXT)
                  }
              }
          }
      }

      given(name = "--worktree, задача закрыта: путь копии не печатается") {
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(makeWorktreeStartArgs())
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.getTask(START_COMMAND_ISSUE)
                      source.getBranch(START_COMMAND_BRANCH)
                      source.getCopy(START_COMMAND_SLUG)
                      source.getIncludedFiles()
                      workspace.getActionExecutor()
                      console.error(START_COMMAND_CLOSED_TEXT)
                  }
              }
          }
      }

      given(name = "--worktree, задача в Groomed: путь копии — последней строкой") {
          every { source.getTask(START_COMMAND_ISSUE) } returns makeGroomedStartCommandTask()
          `when` {
              command.parse(makeWorktreeStartArgs())
              then {
                  verifySequence {
                      executor.perform(makeStartCommandCopyBranch())
                      console.line(START_COMMAND_CREATE_REPORT)
                      executor.perform(makeStartCommandMove())
                      console.line(START_COMMAND_MOVE_REPORT)
                      console.line(START_COMMAND_COPY)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы start: ${case.arg1}" },
          case(arg1 = makeNoStartArgs()),
          case(arg1 = makeWordIssueStartArgs()),
          case(arg1 = makeExtraStartArgs()),
          case(arg1 = makeTaskFromStartArgs()),
          case(arg1 = makeLongFromStartArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }

      // Slug не по правилам веток — сбой BranchName (код 2).
      shouldThrowExactlyTest<TaskError.Failure> {
          command.parse(makeBadSlugStartArgs())
      }
  })
  ```
  `makeCommandDirectory()` — `GroomedCommandSpecData.kt:14` (Jimfs); папка в фактах не участвует — путь копии приходит из факта `getCopy`.
  `WorkspaceComponentSpec.kt` — убрать строку `case(arg1 = START_COMMAND),`; `WorkspaceComponentSpecData.kt` — убрать `const val START_COMMAND = "start"` и строку `START_COMMAND,` из `makeLegacyCommandNames()`.
- [x] 2. Запустить `./gradlew :app:test --tests '*StartCommandSpec*'` — падает: `Unresolved reference 'StartCommand'`.
- [x] 3. Минимальный код.
  `StartCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.arguments.argument
  import com.github.ajalt.clikt.parameters.options.flag
  import com.github.ajalt.clikt.parameters.options.option
  import com.github.ajalt.clikt.parameters.options.validate
  import com.github.ajalt.clikt.parameters.types.int
  import io.github.nakulov.standards.task.git.BranchName
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.start.StartRequest
  import io.github.nakulov.standards.task.start.collectStartFacts
  import io.github.nakulov.standards.task.start.decideStart
  import java.nio.file.Path

  private const val START_HELP = "<N> <slug> [--long | --from long/<M>-…] [--worktree] — ветка task/<N>-<slug> от " +
      "origin/dev, статус In progress; --worktree — в копии .worktrees/<slug>"

  /**
   * `start <N> <slug> [--long | --from long/<M>-…] [--worktree]`: задача в работу — ветка задачи, статус In progress.
   * Аргументы — в [StartRequest], решение — в ядре, выполнение — [runDecision]; с `--worktree` последняя строка —
   * путь копии. Неверные аргументы — ошибка Clikt (код 2), slug не по правилам веток — сбой [BranchName] (код 2).
   */
  class StartCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "start") {

      private val directory: Path by requireObject()
      private val issue: Int by argument(name = "<N>").int()
      private val slug: String by argument(name = "<slug>")
      private val isLong: Boolean by option("--long", help = "ветка long/<N>-<slug>").flag()
      private val from: String? by option(
          "--from",
          metavar = "long/<M>-…",
          help = "ветка задачи — от long-ветки, PR — в неё",
      ).validate { name ->
          require(BranchName.parse(name)?.long == true) { "--from — long-ветка: long/<M>-<slug>" }
      }
      private val isWorktree: Boolean by option("--worktree", help = "ветка в копии .worktrees/<slug>").flag()

      override fun help(context: Context): String {
          return START_HELP
      }

      override fun run() {
          if (isLong && from != null) throw UsageError(message = "--from не сочетается с --long")
          val request = StartRequest(
              branch = BranchName.of(
                  issue = issue,
                  slug = slug,
                  long = isLong,
              ),
              isWorktree = isWorktree,
              from = from,
          )
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val facts = request.collectStartFacts(workspace.getFactSource())
          runDecision(
              facts.decideStart(request),
              workspace.getActionExecutor(),
              console,
          )
          // Путь копии — последней строкой: по ней скилл worktree переходит в копию. Отказ сюда не доходит.
          val copy = facts.copy
          if (copy != null) {
              console.line(copy.path)
          }
      }
  }
  ```
  `CliModule.kt` — импорт `io.github.nakulov.standards.task.cli.StartCommand`; после `providePlan`:
  ```kotlin

      @Provides
      @IntoSet
      fun provideStart(component: TaskComponent, console: Console): CoreCliktCommand {
          return StartCommand(component, console)
      }
  ```
  `FlowCommandModule.kt` — убрать функцию `provideStart` (строки 26–40) и импорты `io.github.nakulov.standards.task.command.StartCommand`, `io.github.nakulov.standards.task.command.WorktreeFiles`; KDoc модуля:
  ```kotlin
  /** Прежние команды цикла задачи — pr, done, final — по имени в рабочем графе. */
  ```
  `LegacyCliModule.kt` — убрать две строки (23–24) `"start" to "<N> <slug> [--long | --from long/<M>-…] [--worktree] — ветка task/<N>-<slug> от origin/dev, статус " + "In progress; --worktree — в копии .worktrees/<slug>",`.
  Удалить файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/StartCommand.kt`
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/WorktreeFiles.kt`
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/StartCommandSpec.kt`
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/StartCommandSpecData.kt`
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/WorktreeFilesSpec.kt`
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/WorktreeFilesSpecData.kt`

  Перед удалением `StartCommandSpecData.kt` перенести из него общие помощники, которые используют спеки остающихся команд (`DoneCommandSpec`, `FinalCommandSpec`, `NewCommandSpec`, `PrCommandSpec`, `PublisherSpec`), в новый `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/CommandSpecData.kt` (пакет `io.github.nakulov.standards.task.command`; подходящего общего файла в пакете не было): `makeTaskInfo`, `makeClosedInfo`, `makeGroomedItem`, `makeInProgressItem`, `makeBacklogItem`, `makeDoneItem` и приватный `makeItem` — тела без изменений (`git show HEAD:…/StartCommandSpecData.kt`); `makeDirtyMessage()` становится `const val DIRTY_MESSAGE` (detekt `FunctionOnlyReturningConstant` без записи в бейзлайне), вызовы в `PublisherSpec` и `DoneCommandSpec` заменяются на `DIRTY_MESSAGE`. Остальные помощники (`makeResearchInfo`, `makeEpicInfo`, `makeBlockedInfo`, `makeUsageMessage`, `makeNoLongBranchMessage`, `makeFastForwardLine`, `makeDivergedMessage`, `makeCopyPath`, `makeOpenedMessage`, `makeOccupiedMessage`, `makeExistingCopy`) использовала только спека start — удаляются вместе с файлом (проверено `grep` по `scripts/src/test` и `scripts/app/src/test`).

  Бейзлайны — Edit, по одной записи: в `scripts/detekt-baseline-main.xml` убрать все строки `<ID>…</ID>` с `StartCommand.kt:` или `WorktreeFiles.kt:` (сейчас строки 7, 25–32, 34–36, 41, 52); в `scripts/detekt-baseline-test.xml` — все строки с `StartCommandSpec.kt:`, `StartCommandSpecData.kt:`, `WorktreeFilesSpec.kt:`, `WorktreeFilesSpecData.kt:`. Строки `TaskSpecData.kt` (`makeStartUsage`, `makeStartHelpLine`) остаются — это другой файл.
- [x] 4. Запустить `./gradlew :app:test --tests '*StartCommandSpec*'`, `./gradlew :app:test --tests '*TaskComponentSpec*'`, `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — `BUILD SUCCESSFUL`; `grep -c -E 'StartCommand|WorktreeFiles' scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `0` у обоих.
- [x] 5. Запустить `./gradlew check` — `BUILD SUCCESSFUL` (`:scripts` без удалённых файлов, `:app` — порог 51).
- [x] 6. Коммит — тест и код вместе.

### Приёмка
- [x] `task --help` — строка `start` прежняя (`TaskComponentSpec`)
- [x] Неверные аргументы — `UsageError` (код 2); slug — сбой `BranchName`
- [x] С `--worktree` путь копии — последняя строка; при отказе — не печатается
- [x] В бейзлайнах `:scripts` нет записей `start`
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 7: документ start и порог покрытия `:app`
**Объём:** `docs/commands/start.md` — поведение после перевода; порог `:app` по замеру; ≈ 3 файла

### Задача 9: документ и порог по замеру
- Изменить: `docs/commands/start.md` — «Что проверяет», вывод
- Изменить: `scripts/app/build.gradle.kts:99` — `coverageMinBound`
- Изменить: `scripts/ARCHITECTURE.md:36` — порог `:app`

- [x] 1. Тест: не применим — документ и число порога без логики; проверка порога — `koverVerify` в `./gradlew :app:check`.
- [x] 2. Замер: `./gradlew :app:koverLog` — строка `application line coverage: NN.NNNN%`. Ниже 51 — ⚠️ стоп, вопрос пользователю: порог не снижается (KT-TEST-7).
- [x] 3. Правки.
  `docs/commands/start.md`, пункт 1 «Что проверяет» — заменить на:
  ```markdown
  1. Аргументы: номер задачи и `<slug>`; `--from` — long-ветка и без `--long`. Иначе — одна строка ошибки, код 2; slug не по правилам веток — тоже код 2.
  ```
  после абзаца «Ветка уже есть — …» (раздел «Когда звать») добавить:
  ```markdown
  Вывод: сначала заметки — «#<N> — исследование: ветка не нужна», «#<N> уже In progress», «копия уже есть: <копия>», «.worktreeinclude: <строка> — нет в основной папке, пропущено»; затем строка на каждое сделанное: `ветка <ветка> от <база>` (с `— копия <копия>`), `переключился на <ветка>`, `<ветка> перемотана до origin/<ветка>`, `ветка <ветка> — копия <копия>`, `копия <копия> переключена на <ветка>`, `база <ветка> — <long-ветка>: PR пойдёт в неё`, `из .worktreeinclude скопировано: …`, `<ветка> отправлена в origin`, `#<N> → In progress`. С `--worktree` последняя строка — путь копии.
  ```
  `scripts/app/build.gradle.kts:99` — `coverageMinBound = <замер, округлённый вниз>`.
  `scripts/ARCHITECTURE.md:36` — `` `:app` — 51, замер после перевода `groomed` и `plan`; `` → `` `:app` — <число>, замер после перевода `start`; ``.
- [x] 4. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`.
- [x] 5. Проверки языка — `./gradlew check` — `BUILD SUCCESSFUL` (`FindArchitectureErrorsSpec` сверяет таблицу `ARCHITECTURE.md`).
- [x] 6. Коммит.

### Приёмка
- [x] Документ описывает разбор и вывод после перевода
- [x] Порог `:app` — замер, округлённый вниз, не ниже 51
- [x] Последний блок: критерии цели из «Обзора» — по пунктам
- [x] Полный набор тестов зелёный: `./gradlew check`

## Открыто
- нет

## После завершения
- Ручная проверка на тестовой задаче в Groomed:
  1. `task start <N> <slug>` — `ветка task/<N>-<slug> от origin/dev`, `#<N> → In progress`;
  2. повтор — `переключился на task/<N>-<slug>`, `#<N> уже In progress`;
  3. `task start <N> <slug> --worktree` в основной папке на `dev` — `… — копия <папка>/.worktrees/<slug>`, последняя строка — путь копии; повтор — `копия уже есть: …` и путь;
  4. `task start <M> <slug> --long` — `ветка long/<M>-<slug> от origin/dev`, `long/<M>-<slug> отправлена в origin`.
