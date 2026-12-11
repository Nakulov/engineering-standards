# Подключение существующего репозитория без ручных шагов

**Цель:** файлы, которые `task setup` записал до задачи, уходят в ветку задачи одной командой `task start <N> <slug> --with-changes`, а подсказки setup ведут к ней и не обещают перенос меток.
**Архитектура:** признак `isCarryingChanges` в `StartRequest` снимает проверку чистой папки только у `start`; два новых отказа — в `StartFacts`, рядом с проверкой правок. Ветку создаёт прежний `git switch --create … origin/dev`: незакоммиченные правки git переносит сам. Подсказки — константы `FileAction` и `LabelFacts`.
**Стек:** Kotlin, Clikt (`:app`), Kotest + KotestKit, MockK.

---

## Ограничения
- Не трогать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt` — `findUncommittedRefusal` общий для `pr`, `done`, `final`: у них чистая папка остаётся обязательной.
- Не трогать: `README.md` — описание подключения существующего проекта — отдельная задача; шаг «Плагин» там уже есть.
- Свои метки проекта (`build`, `process`, `epic`…) setup не трогает: ни переноса типа, ни новых действий над метками.
- Без `@Suppress`.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: опция `task start --with-changes`; подсказки `task setup` о записанных файлах и о метках вне стандарта.
- Какую проблему решает, что даёт: на существующем репозитории setup пишет файлы на `dev` до задачи, а `task start` требует чистую папку — в пилоте файлы переносили вручную через `git stash`. Подсказка о метках советовала `gh label edit <старая> --name type:…`, а это не работает: `type:*` уже созданы.
- Как встраивается: новый отказ и пропуск проверки — в решении `decideStart`; Clikt-опция — в `StartCommand`; тексты — в константах ядра.
- Критерии цели:
  - `task start <N> <slug> --with-changes` при незакоммиченных правках создаёт ветку задачи от `origin/dev` с этими правками и переводит задачу в In progress;
  - `--with-changes` с `--worktree` — отказ «правки остаются в основной папке — --with-changes без --worktree»;
  - `--with-changes`, когда ветка задачи уже есть, — отказ «--with-changes только для новой ветки»;
  - `--with-changes` в чистой папке — как обычный `start`; у исследования — без отказа о правках, ветки нет;
  - без `--with-changes` правки по-прежнему дают отказ «в рабочей папке незакоммиченные изменения…»;
  - подсказки setup о записанных файлах и `.claude/settings.json` называют `task new` и `task start <N> <slug> --with-changes`;
  - заметка о метках вне стандарта — «setup их не трогает; тип задачи — только type:*», без `gh label edit`;
  - `docs/commands/start.md` описывает опцию и два отказа;
  - `./gradlew check` — `BUILD SUCCESSFUL`.

## Контекст
- Задействованные файлы:
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartRequest.kt:10` — аргументы `start`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt:33-61` — решение `decideStart`, проверка правок `findUncommittedRefusal`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartBranchDecision.kt:28,105` — ветка есть — переключение, нет — `CreateBranch` от `origin/dev`; не меняется;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitBranches.kt:28` — `git switch --quiet --create <ветка> --no-track <база>`; не меняется;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/StartCommand.kt:20,44,52` — справка, опции, запрос;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt:5,11` — `WRITTEN`, `COMMIT`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LabelFacts.kt:8-9,141-152` — `FOREIGN_HINT`, заметка о метках вне стандарта;
  - `docs/commands/start.md` — документ команды.
- Паттерны: признак запроса проверяется в правиле решения (`findUncommittedRefusal(request)` уже смотрит `request.isWorktree`); отказы собираются `Rules.findFirstRefusal` по порядку; спеки решений — `withGivens` + `shouldReturnTest`, данные — `make…` в `SpecData`.
- Зависимости: нет новых.

## Структура файлов
Отвечает за перенос правок в `start` (PR 1):
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartRequest.kt:10` — признак `isCarryingChanges: Boolean = false`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt:39,57` — отказ `findCarryRefusal`; `findUncommittedRefusal` пропускает проверку при признаке
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpec.kt` — случаи `--with-changes`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpecData.kt` — запросы с признаком, факты «ветка есть, правки», тексты отказов
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/StartCommand.kt:20,44,52` — опция `--with-changes`, справка, запрос
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/StartCommandSpec.kt` — флаг доходит до решения
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/StartCommandSpecData.kt` — аргументы с флагом, грязная папка
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/TaskComponentSpecData.kt:23` — строка справки `start`
- Изменить: `docs/commands/start.md` — опция, проверка, два отказа

Отвечает за подсказки setup (PR 2):
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt:5,11` — подсказка с `task new` и `task start … --with-changes`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpecData.kt:7,19-31` — ожидаемые отчёты
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LabelFacts.kt:8-9` — заметка без `gh label edit`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/LabelFactsSpecData.kt:12-13` — ожидаемая заметка

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — А, явная опция `task start <N> <slug> --with-changes`.
- Решения:
  - признак — `isCarryingChanges`, а не `withChanges` из груминга — KT-NAME-7 (булево — с префиксом `is`);
  - оба отказа — в `StartFacts`, а не в `StartBranchDecision`: факты ветки там уже есть, отказ аргументов идёт первым, до задачи и статуса;
  - отказы — решением ядра (код 1), а не `UsageError` Clikt: «ветка уже есть» знают только факты, оба отказа — в одном месте;
  - подсказка меняется и у `WRITTEN`, и у `COMMIT` — изменено при плане: `.claude/settings.json` setup тоже пишет до задачи.
- Как вписывается в систему: `findUncommittedRefusal` в `StartFacts` уже снимает проверку при `--worktree`; признак добавляет второе условие. `Rules.findUncommittedRefusal` не меняется.
- Обратная совместимость: нужна — без флага `start` ведёт себя как раньше; признак со значением по умолчанию `false`, прежние вызовы `StartRequest` не меняются.
- Запасной: Б — `start` сам узнаёт файлы setup — переходим, если явная опция окажется неудобной в пилотах (её забывают и делают `git stash`).
- Отклонено:
  - Б — `start` сам узнаёт файлы setup — связывает `start` со списком файлов setup, ручная правка молча уезжает в ветку;
  - В — setup сам заводит задачу, ветку и PR — setup перестаёт быть идемпотентной сверкой, берёт работу `new`, `start`, `commit`, `pr`, самый большой объём;
  - перенос типа старых меток по таблице или опцией `--label old=type:*` — костыль ради разовой операции;
  - заметка setup «плагин не установлен» по списку установленных плагинов — зависимость от внутреннего файла Claude Code, а клонировавший коллега setup не запускает; шаг «Плагин» уже описан в README.

## Технические детали
- Структуры данных: `StartRequest(branch, isWorktree, isCarryingChanges = false, from = null)` — `from` остаётся последним (KT-CLASS-7).
- Поток `decideStart`: `findCarryRefusal` → `findUncommittedRefusal` → закрыта → эпик → статус → блокеры → ветка. `findCarryRefusal`: нет признака — `null`; с `--worktree` — «правки остаются в основной папке — --with-changes без --worktree»; ветка есть локально или в `origin` — «--with-changes только для новой ветки». Исследование с флагом: отказа о правках нет (без флага он есть), ветка не создаётся — правки остаются в папке, вывод — заметка «#<N> — исследование: ветка не нужна».
- Git: `git switch --create <ветка> --no-track origin/dev` переносит незакоммиченные правки; новые файлы setup переносятся всегда. Если изменённый отслеживаемый файл отличается между `HEAD` и `origin/dev`, git отказывает («local changes would be overwritten») — это сбой `git` с его текстом, как и раньше для любого `git switch`.
- Тексты:
  - `FileAction`: `COMMIT = "закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes"`, `WRITTEN = "записан, $COMMIT"`;
  - `LabelFacts`: `FOREIGN_HINT = "setup их не трогает; тип задачи — только type:*"` → заметка «вне стандарта: epic, priority — setup их не трогает; тип задачи — только type:*».

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: `task start` переносит правки рабочей папки в новую ветку
  - [x] Задача 1: решение `start` с признаком `isCarryingChanges`
  - [x] Задача 2: опция `--with-changes` в `StartCommand`
  - [ ] Задача 3: `docs/commands/start.md` — опция и отказы
  - [ ] Приёмка
- PR 2: подсказки setup ведут только к работающим командам
  - [ ] Задача 4: подсказка о файлах setup ведёт к `--with-changes`
  - [ ] Задача 5: заметка о метках вне стандарта без `gh label edit`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- Ручная проверка на существующем репозитории-пилоте — сценарий в «После завершения».

## PR 1: `task start` переносит правки рабочей папки в новую ветку
**Объём:** `StartRequest.kt`, `StartFacts.kt`, `StartCommand.kt`, спеки и данные `StartFacts`, `StartCommand`, `TaskComponentSpecData.kt`, `docs/commands/start.md`; ≈ 9 файлов

### Задача 1: решение `start` с признаком `isCarryingChanges`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartRequest.kt:6-14` — признак и KDoc
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt:12,28-61` — отказ `findCarryRefusal`, пропуск проверки правок
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpec.kt` — случаи `--with-changes`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpecData.kt` — данные

Новый код: тест использует `isCarryingChanges`, без кода не компилируется.

- [x] 1. Тест: правки переносятся, чистая папка — как обычно, ветка есть — отказ, с `--worktree` — отказ.
  `StartFactsSpecData.kt` — константы после `START_REVIEW_NOTE` (строка 31):
  ```kotlin
  const val START_CARRY_COPY_TEXT = "правки остаются в основной папке — --with-changes без --worktree"
  const val START_CARRY_EXISTING_TEXT = "--with-changes только для новой ветки"
  ```
  функции после `makeCopyStartRequest` (строка 53):
  ```kotlin
  fun makeCarryStartRequest(): StartRequest {
      return StartRequest(
          branch = BranchName(
              issue = START_ISSUE,
              slug = START_SLUG,
              long = false,
          ),
          isWorktree = false,
          isCarryingChanges = true,
      )
  }

  fun makeCopyCarryStartRequest(): StartRequest {
      return StartRequest(
          branch = BranchName(
              issue = START_ISSUE,
              slug = START_SLUG,
              long = false,
          ),
          isWorktree = true,
          isCarryingChanges = true,
      )
  }
  ```
  после `makeDirtyCopyStartFacts` (строка 201):
  ```kotlin
  // Ветка задачи уже есть: правки переносятся только в новую.
  fun makeDirtyExistingStartFacts(): StartFacts {
      return StartFacts(
          workspace = makeDirtyStartWorkspace(),
          task = makeGroomedStartTask(),
          branch = BranchFacts(
              name = START_BRANCH,
              hasLocal = true,
              hasRemote = true,
          ),
      )
  }
  ```
  после `makeDirtyExistingStartFacts`:
  ```kotlin
  // Исследование без ветки: с --with-changes отказа о правках нет, правки остаются в папке.
  fun makeDirtyResearchStartFacts(): StartFacts {
      return makeHereStartFacts(workspace = makeDirtyStartWorkspace(), task = makeResearchStartTask())
  }
  ```
  `StartFactsSpec.kt` — в конец тела спеки, после второго `withGivens`; запрос — аргумент случая (KT-KIT-7), как в `StartBranchDecisionSpec.kt:144-174`:
  ```kotlin
      withGivens(
          nameFn = { case -> "start --with-changes: ${case.arg1}" },
          case(
              arg1 = "правки в рабочей папке",
              arg2 = makeDirtyStartFacts(),
              arg3 = makeCarryStartRequest(),
              arg4 = makeNewStartDecision(),
          ),
          case(
              arg1 = "чистая папка",
              arg2 = makeNewStartFacts(),
              arg3 = makeCarryStartRequest(),
              arg4 = makeNewStartDecision(),
          ),
          case(
              arg1 = "ветка уже есть",
              arg2 = makeDirtyExistingStartFacts(),
              arg3 = makeCarryStartRequest(),
              arg4 = makeStartRefusal(START_CARRY_EXISTING_TEXT),
          ),
          case(
              arg1 = "исследование, правки в рабочей папке",
              arg2 = makeDirtyResearchStartFacts(),
              arg3 = makeCarryStartRequest(),
              arg4 = makeResearchStartDecision(),
          ),
          case(
              arg1 = "с --worktree",
              arg2 = makeDirtyCopyStartFacts(),
              arg3 = makeCopyCarryStartRequest(),
              arg4 = makeStartRefusal(START_CARRY_COPY_TEXT),
          ),
      ) { name, facts, request, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideStart(request)
          }
      }
  ```
- [x] 2. Минимальный код.
  `StartRequest.kt:6-14`:
  ```kotlin
  /**
   * Аргументы `task start`: ветка задачи [branch], [isWorktree] — ветка в копии `.worktrees/<slug>`,
   * [isCarryingChanges] — незакоммиченные правки рабочей папки переходят в новую ветку (`--with-changes`), [from] —
   * long-ветка, от которой начинается ветка задачи (`--from`); `null` — от `origin/dev`.
   */
  data class StartRequest(
      val branch: BranchName,
      val isWorktree: Boolean,
      val isCarryingChanges: Boolean = false,
      val from: String? = null,
  )
  ```
  `StartFacts.kt` — константы после `EPIC_HINT` (строка 12):
  ```kotlin
  private const val CARRY_COPY_TEXT = "правки остаются в основной папке — --with-changes без --worktree"
  private const val CARRY_EXISTING_TEXT = "--with-changes только для новой ветки"
  ```
  KDoc `decideStart` (строки 28-32):
  ```kotlin
  /**
   * Задача в работу: ветка — по [StartBranchDecision], затем статус по таблице `start`; исследование — без ветки.
   * Отказ: `--with-changes` с `--worktree` или для ветки, которая уже есть; правки в рабочей папке без `--worktree` и
   * `--with-changes`; задача закрыта, эпик, не в Groomed или In progress (In review — без ветки в `origin`),
   * заблокирована; исследование с `--worktree`; отказы ветки и копии — [StartBranchDecision].
   */
  ```
  список проверок (строки 39-45):
  ```kotlin
      val refusal = Rules.findFirstRefusal(
          { findCarryRefusal(request) },
          { findUncommittedRefusal(request) },
          { Rules.findClosedRefusal(task) },
          { Rules.findEpicRefusal(task, hint = EPIC_HINT) },
          { status as? Decision.Refused },
          { findBlockedRefusal() },
      )
  ```
  строки 57-61 — вместо прежней `findUncommittedRefusal`:
  ```kotlin
  // Правки переходят только при создании ветки: копия их не получит, переключение на готовую ветку их не ждёт.
  private fun StartFacts.findCarryRefusal(request: StartRequest): Decision.Refused? {
      if (!request.isCarryingChanges) return null
      return when {
          request.isWorktree -> Decision.Refused(text = CARRY_COPY_TEXT)
          branch.hasLocal || branch.hasRemote -> Decision.Refused(text = CARRY_EXISTING_TEXT)
          else -> null
      }
  }

  // С --worktree основная папка не переключается: правки в ней не мешают; с --with-changes они уходят в новую ветку.
  private fun StartFacts.findUncommittedRefusal(request: StartRequest): Decision.Refused? {
      if (request.isWorktree || request.isCarryingChanges) return null
      return Rules.findUncommittedRefusal(workspace)
  }
  ```
- [x] 3. Запустить `./gradlew :core:test --tests '*StartFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 4. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 5. Коммит — тест и код вместе: «task start переносит правки в новую ветку по признаку»

### Задача 2: опция `--with-changes` в `StartCommand`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/StartCommand.kt:20-26,44,52-60` — справка, опция, запрос
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/StartCommandSpec.kt` — флаг доходит до решения
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/StartCommandSpecData.kt` — аргументы, грязная папка
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/TaskComponentSpecData.kt:23` — строка справки

Изменение поведения: тест компилируется на старом коде (аргументы — строки).

- [x] 1. Падающий тест: с `--with-changes` грязная папка не даёт отказа о правках — решение доходит до проверки задачи («#13 закрыта»); справка `start` называет опцию.
  `StartCommandSpecData.kt` — после `makeWorktreeStartArgs` (строка 50):
  ```kotlin
  fun makeCarryStartArgs(): List<String> {
      return listOf(
          "13",
          "task-scripts",
          "--with-changes",
      )
  }
  ```
  вместо `makeStartCommandWorkspace` (строки 92-103):
  ```kotlin
  fun makeStartCommandWorkspace(): Workspace {
      return makeWorkspaceWithChanges(isClean = true, changes = emptyList())
  }

  // Без --with-changes решение остановилось бы на отказе о правках, а не на закрытой задаче.
  fun makeDirtyStartCommandWorkspace(): Workspace {
      return makeWorkspaceWithChanges(isClean = false, changes = listOf(element = "README.md"))
  }
  ```
  в конец файла, после `makeStartCommandTask`:
  ```kotlin
  private fun makeWorkspaceWithChanges(isClean: Boolean, changes: List<String>): Workspace {
      return Workspace(
          root = START_COMMAND_ROOT,
          mainRoot = START_COMMAND_ROOT,
          commonDir = "/work/.git",
          isWorktree = false,
          isClean = isClean,
          changes = changes,
          currentBranch = "dev",
          worktrees = listOf(START_COMMAND_ROOT),
      )
  }
  ```
  `StartCommandSpec.kt` — после `given(name = "--worktree, задача в Groomed: …")` (строка 131):
  ```kotlin
      given(name = "--with-changes, правки в рабочей папке: решение проверяет задачу") {
          every { source.getWorkspace() } returns makeDirtyStartCommandWorkspace()
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(makeCarryStartArgs())
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.getTask(START_COMMAND_ISSUE)
                      source.getBranch(START_COMMAND_BRANCH)
                      workspace.getActionExecutor()
                      console.error(START_COMMAND_CLOSED_TEXT)
                  }
              }
          }
      }
  ```
  `TaskComponentSpecData.kt:23` — строка `start` целиком:
  ```text
    start    <N> <slug> [--long | --from long/<M>-…] [--worktree | --with-changes] — ветка task/<N>-<slug> от origin/dev, статус In progress; --worktree — в копии .worktrees/<slug>; --with-changes — с правками рабочей папки
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*StartCommandSpec*' --tests '*TaskComponentSpec*'` — падает: `Expected exception com.github.ajalt.clikt.core.ProgramResult but a NoSuchOption was thrown instead` (StartCommandSpec) и `expected:<"…[--worktree | --with-changes]…"> but was:<"…[--worktree]…">` (TaskComponentSpec)
- [x] 3. Минимальный код. `StartCommand.kt` — справка (строки 20-21):
  ```kotlin
  private const val START_HELP = "<N> <slug> [--long | --from long/<M>-…] [--worktree | --with-changes] — ветка " +
      "task/<N>-<slug> от origin/dev, статус In progress; --worktree — в копии .worktrees/<slug>; --with-changes — " +
      "с правками рабочей папки"
  ```
  KDoc класса (строки 23-27):
  ```kotlin
  /**
   * `start <N> <slug> [--long | --from long/<M>-…] [--worktree | --with-changes]`: задача в работу — ветка задачи,
   * статус In progress. Аргументы — в [StartRequest], решение — в ядре, выполнение — [runDecision]; с `--worktree`
   * последняя строка — путь копии. Неверные аргументы — ошибка Clikt (код 2), slug не по правилам веток — сбой
   * [BranchName] (код 2).
   */
  ```
  опция — после `isWorktree` (строка 44):
  ```kotlin
      private val isCarryingChanges: Boolean by option(
          "--with-changes",
          help = "незакоммиченные правки рабочей папки — в новую ветку задачи",
      ).flag()
  ```
  запрос (строки 52-60):
  ```kotlin
          val request = StartRequest(
              branch = BranchName.of(
                  issue = issue,
                  slug = slug,
                  long = isLong,
              ),
              isWorktree = isWorktree,
              isCarryingChanges = isCarryingChanges,
              from = from,
          )
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*StartCommandSpec*' --tests '*TaskComponentSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Опция --with-changes у task start»

### Задача 3: `docs/commands/start.md` — опция и отказы
- Изменить: `docs/commands/start.md` — строка вызова, пункт опции, «Что проверяет», «Отказы»

Тест: не применим — текст документа без логики; формат банка проверяет `./gradlew check` в приёмке.

- [ ] 1. Строка вызова (строка 4):
  ```
  task start <N> <slug> [--long | --from long/<M>-…] [--worktree | --with-changes]
  ```
- [ ] 2. Пункт после `--worktree` (строка 12):
  ```markdown
  - `--with-changes` — незакоммиченные правки рабочей папки переходят в новую ветку задачи: так в задачу попадают файлы, которые `task setup` записал до неё. Только для новой ветки и без `--worktree`; в чистой папке ничего не меняет.
  ```
- [ ] 3. «Что проверяет» — пункт 2 заменить двумя, нумерацию дальше сдвинуть (3 → 4 … 9 → 10):
  ```markdown
  2. `--with-changes` — без `--worktree`, ветки задачи ещё нет ни локально, ни в `origin`.
  3. Без `--worktree` и `--with-changes` — рабочая папка чистая.
  ```
- [ ] 4. «Отказы» — строку о правках заменить, после неё добавить две:
  ```markdown
  | `в рабочей папке незакоммиченные изменения — закоммитьте или уберите их` | `git status` не пуст | файлы, записанные до задачи (`task setup`), — `task start <N> <slug> --with-changes` |
  | `правки остаются в основной папке — --with-changes без --worktree` | `--with-changes` вместе с `--worktree` | без `--worktree` |
  | `--with-changes только для новой ветки` | ветка задачи уже есть локально или в `origin` | закоммитить или убрать правки, затем `task start` без `--with-changes` |
  ```
- [ ] 5. Коммит: «Документ task start: опция --with-changes»

### Приёмка
- [ ] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [ ] Что даёт этот PR — проверено: случаи `start --with-changes` в `StartFactsSpec` и `StartCommandSpec` зелёные
- [ ] Крайние случаи обработаны: чистая папка, ветка есть, `--worktree`, исследование, без флага — прежний отказ
- [ ] Документация: `docs/commands/start.md` — обновлено в задаче 3

## PR 2: подсказки setup ведут только к работающим командам
**Объём:** `FileAction.kt`, `FileActionSpecData.kt`, `LabelFacts.kt`, `LabelFactsSpecData.kt`; ≈ 4 файла

### Задача 4: подсказка о файлах setup ведёт к `--with-changes`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt:5,11` — `COMMIT` и `WRITTEN`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpecData.kt:7,19-31` — ожидаемые отчёты

Изменение поведения: меняются только ожидаемые строки.

- [ ] 1. Падающий тест: отчёты записи файла и правок `.claude/settings.json` называют `task new` и `task start <N> <slug> --with-changes`. `FileActionSpecData.kt`:
  ```kotlin
  const val WRITE_REPORT = ".editorconfig: отличается от стандарта — записан, закоммитьте через задачу: task new, " +
      "затем task start <N> <slug> --with-changes"
  ```
  ```kotlin
  const val ADD_MARKETPLACE_REPORT = ".claude/settings.json: маркетплейс engineering-standards добавлен — " +
      "закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes"
  ```
  ```kotlin
  const val REPLACE_MARKETPLACE_REPORT = ".claude/settings.json: источник маркетплейса engineering-standards заменён, " +
      "было: {\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}} — закоммитьте через задачу: " +
      "task new, затем task start <N> <slug> --with-changes"
  ```
  ```kotlin
  const val ENABLE_PLUGIN_REPORT = ".claude/settings.json: плагин engineering-standards@engineering-standards " +
      "включён — закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes"
  ```
  ```kotlin
  const val ADD_ALLOW_REPORT = ".claude/settings.json: разрешение Bash(task:*) добавлено — закоммитьте через " +
      "задачу: task new, затем task start <N> <slug> --with-changes"
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` — падает: `expected:<".editorconfig: отличается от стандарта — записан, закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes"> but was:<".editorconfig: отличается от стандарта — записан, закоммитьте через задачу">`
- [ ] 3. Минимальный код. `FileAction.kt` — строки 5-11: `WRITTEN` переходит под `COMMIT` и собирается из неё:
  ```kotlin
  private const val COMMIT = "закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes"
  private const val WRITTEN = "записан, $COMMIT"
  private const val NO_LINK = "ссылки нет — поставлю ссылку"
  private const val OLD_WRAPPER = "обёртка прошлой версии — заменю ссылкой"
  private const val LINKED = "ссылка поставлена"
  private const val WRAPPER_REPLACED = "обёртка заменена ссылкой"
  private const val MACHINE_RECORD = "запись вне репозитория, одна на машину"
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе: «Подсказка setup: файлы — в задачу через task start --with-changes»

### Задача 5: заметка о метках вне стандарта без `gh label edit`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LabelFacts.kt:8-9` — `FOREIGN_HINT`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/LabelFactsSpecData.kt:12-13` — `LABELS_FOREIGN`

Изменение поведения: меняется только ожидаемая строка.

- [ ] 1. Падающий тест: заметка говорит, что setup свои метки не трогает. `LabelFactsSpecData.kt:12-13`:
  ```kotlin
  const val LABELS_FOREIGN = "вне стандарта: epic, priority — setup их не трогает; тип задачи — только type:*"
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*LabelFactsSpec*'` — падает: `expected:<"вне стандарта: epic, priority — setup их не трогает; тип задачи — только type:*"> but was:<"вне стандарта: epic, priority — тип задачи только type:*, перенос старой метки — вручную: gh label edit <старая> --name type:…">`
- [ ] 3. Минимальный код. `LabelFacts.kt:8-9`:
  ```kotlin
  private const val FOREIGN_HINT = "setup их не трогает; тип задачи — только type:*"
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*LabelFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе: «Заметка setup о метках вне стандарта без gh label edit»

### Приёмка
- [ ] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [ ] Что даёт этот PR — проверено: `FileActionSpec` и `LabelFactsSpec` зелёные с новыми текстами
- [ ] Крайние случаи обработаны: прежние случаи `decideLabels` в `LabelFactsSpec` (без меток вне стандарта) — зелёные без изменений
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам

## Открыто
- —
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка на существующем репозитории-пилоте:
  1. `task setup --confirm` на `dev` — файлы записаны, вывод «… закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes»; свои метки проекта — заметка «вне стандарта: … — setup их не трогает; тип задачи — только type:*».
  2. `task new task --title «…» --body-file <файл>` — задача заведена.
  3. `task start <N> <slug> --with-changes` — «ветка task/<N>-<slug> от origin/dev», `git status` в ветке показывает файлы setup, без `git stash`.
  4. `task start <N> <slug> --with-changes --worktree` — отказ «правки остаются в основной папке — --with-changes без --worktree».
