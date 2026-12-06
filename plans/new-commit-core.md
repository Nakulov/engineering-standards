# Команды new и commit работают по схеме ядра

**Цель:** `task new` и `task commit` работают по схеме ядра: запрос, факты и решение — в `:core`, разбор аргументов — Clikt-командой в `:app`.
**Архитектура:** `<Команда>Request.collect<Команда>Facts(source)` читает факты, `<Команда>Facts.decide<Команда>(request)` возвращает `Decision`, Clikt-команда передаёт его в `runDecision` (`scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/RunDecision.kt:14`). Изменения мира — новые действия `GitAction.CommitPaths` и `GitHubAction.CreateTask` с ветками в обработчиках `:adapters`. Старые команды `:scripts` и их спеки удаляются.
**Стек:** Kotlin, Clikt (`clikt-core`), Dagger 2, Kotest `BehaviorSpec` + KotestKit, mockk, Jimfs, Gradle.

---

## Ограничения
- Не трогать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/LegacyCommand.kt`, `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/Options.kt` — старый разбор удаляет другая подзадача (#209, «Не входит»)
- Бейзлайны detekt только уменьшаются; `@Suppress` без согласия пользователя не пишется
- Порог покрытия: `:core` — 100, `:app` — не ниже 74, `:scripts` — 97; пороги не снижаются
- Тесты: моки только своих интерфейсов и Jimfs; без `System.*`, создания файлов на диске и процессов
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: перевод `task new` и `task commit` по схеме команды `pr`.
- Какую проблему решает, что даёт: решения команд — чистые функции ядра под порогом 100 %, без моков `Git`, `Issues`, `Board`; записи файлов обеих команд уходят из бейзлайнов `:scripts`.
- Как встраивается: Clikt-команды регистрируются `@IntoSet` в `CliModule` вместо обёрток `LegacyCommand`.
- Критерии цели:
  - тест набора команд против `task --help` (`TaskComponentSpec`) зелёный без правки `TASK_HELP`
  - в `scripts/detekt-baseline-main.xml` и `scripts/detekt-baseline-test.xml` нет записей файлов `NewCommand*`, `CommitCommand*`, `CommitMessage*`, `IssueTemplate*`
  - `./gradlew build` — `BUILD SUCCESSFUL`
  - вручную: `task new task …` с `--parent` и `--blocked-by` и `task commit --message-file …` на тестовой ветке

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/NewCommand.kt`, `CommitCommand.kt`, `CommitMessage.kt` — старые команды и разбор сообщения
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/IssueTemplate.kt` — метка типа из шаблона задачи
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt`, `ToolCommandModule.kt`, `LegacyCliModule.kt` — регистрация команд
- Паттерны: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PrRequest.kt`, `PrFacts.kt`, `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/PrCommand.kt`; спеки команд — с `mockk<TaskComponent>` и папкой `makeCommandDirectory()` (`scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/GroomedCommandSpecData.kt:14`)
- Переиспользуется: `FileFactSource.findFileText`, `GitFactSource.getAddedPaths` и `getWorkspace().changes`, `PlanFile.isPlanPath`, `BranchAction.DEV_BASE`, `Rules.findFirstRefusal`, `GitCommits.commitPaths`, `Issues.create`/`databaseId`/`nodeId`, `Board.add`/`move`
- Зависимости: новых нет

## Структура файлов

`<core>` = `scripts/core/src/main/kotlin/io/github/nakulov/standards`, `<coreTest>` = `scripts/core/src/test/kotlin/io/github/nakulov/standards`; так же `<adapters>`, `<adaptersTest>`, `<app>`, `<appTest>`. `<scripts>` = `scripts/src/main/kotlin/io/github/nakulov/standards`, `<scriptsTest>` = `scripts/src/test/kotlin/io/github/nakulov/standards`.

Действие коммита:
- Изменить: `<core>/action/GitAction.kt` — тип `CommitPaths`
- Изменить: `<coreTest>/action/GitActionSpec.kt`, `GitActionSpecData.kt` — строки действия
- Изменить: `<adapters>/task/action/GitActionHandler.kt` — выполняет `CommitPaths`
- Изменить: `<adaptersTest>/task/action/GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt` — случай коммита

Решение commit:
- Создать: `<core>/task/commit/CommitMessage.kt` — разбирает текст сообщения; вход: `CommitMessage.parse(text): CommitMessage`
- Создать: `<coreTest>/task/commit/CommitMessageSpec.kt`, `CommitMessageSpecData.kt`
- Создать: `<core>/task/commit/CommitRequest.kt` — читает факты запроса; вход: `CommitRequest.collectCommitFacts(source: FactSource): CommitFacts`
- Создать: `<coreTest>/task/commit/CommitRequestSpec.kt`, `CommitRequestSpecData.kt`
- Создать: `<core>/task/commit/CommitFacts.kt` — решает по фактам; вход: `CommitFacts.decideCommit(request): Decision`
- Создать: `<coreTest>/task/commit/CommitFactsSpec.kt`, `CommitFactsSpecData.kt`
- Изменить: `docs/commands/commit.md` — коды отказов

Команда commit:
- Создать: `<app>/task/cli/CommitCommand.kt` — разбирает аргументы в `CommitRequest`
- Создать: `<appTest>/task/cli/CommitCommandSpec.kt`, `CommitCommandSpecData.kt`
- Изменить: `<app>/task/graph/CliModule.kt`, `ToolCommandModule.kt`, `LegacyCliModule.kt` — регистрация
- Изменить: `<appTest>/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — набор прежних команд
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — убрать записи
- Удалить: `<scripts>/task/command/CommitCommand.kt`, `CommitMessage.kt`; `<scriptsTest>/task/command/CommitCommandSpec.kt`, `CommitCommandSpecData.kt`, `CommitMessageSpec.kt`, `CommitMessageSpecData.kt`

Действие новой задачи:
- Изменить: `<core>/action/GitHubAction.kt` — тип `CreateTask`
- Изменить: `<core>/action/ActionExecutor.kt` — KDoc итога
- Изменить: `<coreTest>/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — строки действия
- Изменить: `<adapters>/task/action/GitHubActionHandler.kt` — выполняет `CreateTask`
- Изменить: `<adaptersTest>/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt` — случаи новой задачи
- Изменить: `docs/commands/new.md` — вывод, коды отказов и сбоев

Метка типа:
- Создать: `<core>/task/newtask/IssueTemplate.kt` — ищет метку типа; вход: `IssueTemplate.findTypeLabel(text): String?`
- Создать: `<coreTest>/task/newtask/IssueTemplateSpec.kt`, `IssueTemplateSpecData.kt`
- Изменить: `<scripts>/task/command/NewCommand.kt` — берёт метку из ядра
- Изменить: `<scriptsTest>/task/TemplatesSpec.kt`, `TemplatesSpecData.kt` — метки настоящих шаблонов
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`
- Удалить: `<scripts>/task/github/IssueTemplate.kt`; `<scriptsTest>/task/github/IssueTemplateSpec.kt`, `IssueTemplateSpecData.kt`

Факт типов шаблонов:
- Изменить: `<core>/fact/FileFactSource.kt` — факт «типы шаблонов задач»
- Изменить: `<adapters>/task/fact/FileFacts.kt` — читает типы шаблонов
- Создать: `<adapters>/task/fact/ListFileNames.kt` — имена файлов папки; вход: `listFileNames(folder: Path): List<String>`
- Изменить: `<adaptersTest>/task/fact/FileFactsSpec.kt`, `FileFactsSpecData.kt`

Решение new:
- Создать: `<core>/task/newtask/NewRequest.kt` — читает факты запроса; вход: `NewRequest.collectNewFacts(source: FactSource): NewFacts`
- Создать: `<coreTest>/task/newtask/NewRequestSpec.kt`, `NewRequestSpecData.kt`
- Создать: `<core>/task/newtask/NewFacts.kt` — решает по фактам; вход: `NewFacts.decideNew(request): Decision`
- Создать: `<coreTest>/task/newtask/NewFactsSpec.kt`, `NewFactsSpecData.kt`

Команда new:
- Создать: `<app>/task/cli/NewCommand.kt` — разбирает аргументы в `NewRequest`
- Создать: `<appTest>/task/cli/NewCommandSpec.kt`, `NewCommandSpecData.kt`
- Изменить: `<app>/task/graph/CliModule.kt`, `ToolCommandModule.kt`, `LegacyCliModule.kt`
- Изменить: `<appTest>/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`
- Удалить: `<scripts>/task/command/NewCommand.kt`; `<scriptsTest>/task/command/NewCommandSpec.kt`, `NewCommandSpecData.kt`

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — форма команды #164, образец `pr`.
- Решения:
  - Пакет команды `new` — `task/newtask/` (изменено при плане): `new` — ключевое слово Java.
  - Факт «изменённые пути» уже есть — `getWorkspace().changes`; новый метод порта нужен только для типов шаблонов.
  - `CommitMessage.parse` не бросает: чего не хватает в сообщении, решает `decideCommit` — разбор без `throw` проходит `ThrowsCount` без бейзлайна.
  - «Нет файла сообщения», «нет шаблона типа», «нет метки типа», «нет файла тела» — отказы (код 1) вместо сбоев (код 2): в решении сбоев нет; «нет метки типа» согласовано с пользователем.
  - `CreateTask` — одно действие; `report()` — «задача создана: <метка>[, подзадача #P]» без номера, итог — «#N создана → Backlog»: по подстроке «#N создана» `/groom` переименовывает журнал (`skills/groom/SKILL.md:35`), она есть и в сбое после создания.
  - Документы команд меняются вместе с решением (PR 2) и действием (PR 4), раньше переключения команды: все блоки идут в long-ветку, в `dev` код и документы попадают вместе; в PR переключения места в лимите 10 файлов нет.
  - Покрытие `:scripts` после удалений замерено на черновом удалении: 98.87 % сейчас, 98.75 % после PR 3, 98.47 % после PR 5, 98.58 % после PR 8 — порог 97 проходит.
  - Проверка меток настоящих шаблонов `.github/ISSUE_TEMPLATE/` переезжает в `TemplatesSpec`: читает файлы репозитория, как соседние проверки этой спеки.
  - Сбой доски после создания задачи — `TaskError.Failure` (код 2) с номером созданной задачи, в том числе для прежних отказов доски (код 1): задача уже создана, повтор команды завёл бы вторую.
  - Неиспользуемые после переноса методы фасада `Git` из `:scripts` не удаляются — фасад уходит вместе с модулем.
- Как вписывается в систему: `AdapterActionExecutor` не меняется — обе области уже есть.
- Обратная совместимость: аргументы и справка команд не меняются; `--parent` и `--blocked-by` по-прежнему принимают `#13` и `13`.
- Запасной: нет — подход выбран на груминге.
- Отклонено: обобщённый `TaskCommand<R, F>` — абстракция ради одной строки; сбор фактов в Clikt-команде — логика в `:app`; решение в два шага для `new` — номер нужен только обработчику; сквозная спека через граф — повтор случаев решения на моках; свой метод порта «изменённые пути» — дубль `getWorkspace().changes`.

## Технические детали
- Структуры данных: `CommitRequest(messagePath)`, `CommitFacts(changes, addedPaths, message?)`, `CommitMessage(title, files, planTask?)`, `NewRequest(type, title, bodyPath, blockedBy, parent?)`, `NewFacts(templateTypes, template?, body?)`.
- Параметры и форматы: пути `--message-file` и `--body-file` Clikt-команда разрешает от папки `-C` в абсолютные; шаблон типа — `.github/ISSUE_TEMPLATE/<тип>.md` от корня репозитория.
- Поток обработки: Clikt → запрос → `collect…Facts(FactSource)` → `decide…` → `runDecision` → `ActionExecutor`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: действие коммита путей выполняется
  - [x] Задача 1: `GitAction.CommitPaths`
  - [x] Приёмка
- PR 2: ядро решает `task commit`
  - [x] Задача 2: разбор сообщения
  - [x] Задача 3: факты запроса
  - [x] Задача 4: решение
  - [ ] Приёмка
- PR 3: `task commit` работает по схеме ядра
  - [ ] Задача 5: Clikt-команда вместо старой
  - [ ] Приёмка
- PR 4: действие новой задачи выполняется
  - [ ] Задача 6: `GitHubAction.CreateTask`
  - [ ] Приёмка
- PR 5: метка типа шаблона разбирается в ядре
  - [ ] Задача 7: `IssueTemplate` переезжает в ядро
  - [ ] Приёмка
- PR 6: факт «типы шаблонов задач» читается
  - [ ] Задача 8: факт «типы шаблонов задач»
  - [ ] Приёмка
- PR 7: ядро решает `task new`
  - [ ] Задача 9: факты запроса
  - [ ] Задача 10: решение
  - [ ] Приёмка
- PR 8: `task new` работает по схеме ядра
  - [ ] Задача 11: Clikt-команда вместо старой
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task new` и `task commit` на тестовой ветке

## PR 1: действие коммита путей выполняется
**Объём:** действие в `:core`, ветка обработчика в `:adapters`; ≈ 6 файлов

### Задача 1: `GitAction.CommitPaths`
- Изменить: `<core>/action/GitAction.kt`, `<adapters>/task/action/GitActionHandler.kt`
- Изменить: `<coreTest>/action/GitActionSpec.kt`, `GitActionSpecData.kt`, `<adaptersTest>/task/action/GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt`

- [x] 1. Падающий тест. В `GitActionSpecData.kt` добавить:
  ```kotlin
  const val GIT_ACTION_PATHS_TITLE = "Добавить task commit"
  const val GIT_ACTION_PATHS_DESCRIPTION = "закоммитить «$GIT_ACTION_PATHS_TITLE»: scripts/a.kt, scripts/b.kt"
  const val GIT_ACTION_PATHS_REPORT = "коммит: $GIT_ACTION_PATHS_TITLE"

  fun makeTaskCommit(): GitAction.CommitPaths {
      return GitAction.CommitPaths(
          title = GIT_ACTION_PATHS_TITLE,
          paths = listOf("scripts/a.kt", "scripts/b.kt"),
          messageFile = "/work/message.txt",
      )
  }
  ```
  В `GitActionSpec.kt` — по строке `case` в каждый из трёх наборов, после случая `makePrCoreArchive()`:
  ```kotlin
          case(arg1 = makeTaskCommit(), arg2 = GIT_ACTION_PATHS_DESCRIPTION),
  ```
  ```kotlin
          case(arg1 = makeTaskCommit(), arg2 = GIT_ACTION_PATHS_REPORT),
  ```
  ```kotlin
          case(arg1 = makeTaskCommit(), arg2 = false),
  ```
  В `GitActionHandlerSpecData.kt` добавить:
  ```kotlin
  const val GIT_HANDLER_COMMIT_TITLE = "Добавить task commit"
  const val GIT_HANDLER_MESSAGE_FILE = "/work/message.txt"

  fun makeGitHandlerCommit(): GitAction.CommitPaths {
      return GitAction.CommitPaths(
          title = GIT_HANDLER_COMMIT_TITLE,
          paths = makeGitHandlerPaths(),
          messageFile = GIT_HANDLER_MESSAGE_FILE,
      )
  }
  ```
  В `GitActionHandlerSpec.kt` после `given(name = "отправка ветки")`:
  ```kotlin
      given(name = "коммит путей") {
          justRun { commits.commitPaths(makeGitHandlerPaths(), GIT_HANDLER_MESSAGE_FILE) }
          `when` {
              handler.perform(makeGitHandlerCommit())
              then {
                  verifySequence { commits.commitPaths(makeGitHandlerPaths(), GIT_HANDLER_MESSAGE_FILE) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitActionSpec*' :adapters:test --tests '*GitActionHandlerSpec*' --continue` — падают обе задачи: `Unresolved reference 'CommitPaths'`
- [x] 3. Минимальный код. В `GitAction.kt` после `PushBranch`:
  ```kotlin
      /** Коммит только [paths] — пути от корня репозитория — с сообщением из [messageFile]; [title] — для строк. */
      data class CommitPaths(
          val title: String,
          val paths: List<String>,
          val messageFile: String,
      ) : GitAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "закоммитить «$title»: ${paths.joinToString()}"
          }

          override fun report(): String {
              return "коммит: $title"
          }
      }
  ```
  В `GitActionHandler.kt` в `when` после ветки `PushBranch`:
  ```kotlin
              is GitAction.CommitPaths -> commits.commitPaths(action.paths, action.messageFile)
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitActionSpec*' :adapters:test --tests '*GitActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] `GitAction.CommitPaths` выполняется обработчиком — спека зелёная
- [x] Полный набор: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 2: ядро решает `task commit`
**Объём:** пакет `<core>/task/commit/` со спеками, `docs/commands/commit.md`; ≈ 10 файлов

### Задача 2: разбор сообщения
- Создать: `<core>/task/commit/CommitMessage.kt` — разбор текста сообщения
- Создать: `<coreTest>/task/commit/CommitMessageSpec.kt`, `CommitMessageSpecData.kt`

- [x] 1. Падающий тест. `CommitMessageSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  const val COMMIT_TITLE = "Добавить task commit"
  const val COMMIT_PLAN_TASK = "Задача 3: команда task commit"
  const val COMMIT_FIRST_FILE = "scripts/a.kt"
  const val COMMIT_SECOND_FILE = "scripts/b.kt"
  const val COMMIT_TEXT = "Добавить task commit\n\nЗадача плана: Задача 3: команда task commit\nФайлы:\n" +
      "- `scripts/a.kt` — команда\n- `scripts/b.kt` — тест\n"
  const val COMMIT_NO_PLAN_TASK_TEXT = "Добавить task commit\n\nФайлы:\n- `scripts/a.kt` — команда\n"
  const val COMMIT_BLANK_PLAN_TASK_TEXT = "Добавить task commit\n\nЗадача плана:  \nФайлы:\n- `scripts/a.kt` — команда\n"
  const val COMMIT_NO_TITLE_TEXT = "\nФайлы:\n- `scripts/a.kt` — команда\n"
  const val COMMIT_NO_FILES_TEXT = "Добавить task commit\n\n- `scripts/a.kt` — строка вне раздела\n"
  const val COMMIT_EMPTY_FILES_TEXT = "Добавить task commit\n\nФайлы:\nscripts/a.kt\n"

  fun makeFullCommitMessage(): CommitMessage {
      return CommitMessage(
          title = COMMIT_TITLE,
          files = listOf(COMMIT_FIRST_FILE, COMMIT_SECOND_FILE),
          planTask = COMMIT_PLAN_TASK,
      )
  }

  fun makeNoPlanTaskCommitMessage(): CommitMessage {
      return CommitMessage(title = COMMIT_TITLE, files = listOf(element = COMMIT_FIRST_FILE))
  }

  fun makeNoTitleCommitMessage(): CommitMessage {
      return CommitMessage(title = "", files = listOf(element = COMMIT_FIRST_FILE))
  }

  fun makeNoFilesCommitMessage(): CommitMessage {
      return CommitMessage(title = COMMIT_TITLE, files = emptyList())
  }
  ```
  `CommitMessageSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class CommitMessageSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "сообщение: ${case.arg1}" },
          case(
              arg1 = "по шаблону",
              arg2 = COMMIT_TEXT,
              arg3 = makeFullCommitMessage(),
          ),
          case(
              arg1 = "без задачи плана",
              arg2 = COMMIT_NO_PLAN_TASK_TEXT,
              arg3 = makeNoPlanTaskCommitMessage(),
          ),
          case(
              arg1 = "задача плана пустая",
              arg2 = COMMIT_BLANK_PLAN_TASK_TEXT,
              arg3 = makeNoPlanTaskCommitMessage(),
          ),
          case(
              arg1 = "первая строка пуста",
              arg2 = COMMIT_NO_TITLE_TEXT,
              arg3 = makeNoTitleCommitMessage(),
          ),
          case(
              arg1 = "нет раздела «Файлы:»",
              arg2 = COMMIT_NO_FILES_TEXT,
              arg3 = makeNoFilesCommitMessage(),
          ),
          case(
              arg1 = "в разделе нет строк с путями",
              arg2 = COMMIT_EMPTY_FILES_TEXT,
              arg3 = makeNoFilesCommitMessage(),
          ),
      ) { _, text, expected ->
          shouldReturnTest(expected) {
              CommitMessage.parse(text)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*CommitMessageSpec*'` — падает: `Unresolved reference 'CommitMessage'`
- [x] 3. Минимальный код. `CommitMessage.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  private const val PLAN_TASK = "Задача плана:"
  private const val FILES = "Файлы:"
  private val FILE_LINE = Regex(pattern = "^- `([^`]+)` — .+$")

  /**
   * Сообщение `task commit` по шаблону задачи плана: [title] — первая строка, [files] — пути из раздела «Файлы:»,
   * [planTask] — из строки «Задача плана: …», `null` — строки нет или она пустая. Разбор не отказывает: чего не
   * хватает, решает [decideCommit].
   */
  data class CommitMessage(
      val title: String,
      val files: List<String>,
      val planTask: String? = null,
  ) {

      companion object {

          fun parse(text: String): CommitMessage {
              val lines = text.lines()
              val title = lines.first()
                  .trim()
              return CommitMessage(
                  title = title,
                  files = parseFiles(lines),
                  planTask = findPlanTask(lines),
              )
          }

          private fun parseFiles(lines: List<String>): List<String> {
              return lines.dropWhile { line -> line.trim() != FILES }
                  .drop(n = 1)
                  .mapNotNull { line -> findPath(line) }
          }

          private fun findPath(line: String): String? {
              return FILE_LINE.matchEntire(line.trim())
                  ?.groupValues
                  ?.get(index = 1)
          }

          private fun findPlanTask(lines: List<String>): String? {
              return lines.firstOrNull { line -> line.startsWith(PLAN_TASK) }
                  ?.removePrefix(PLAN_TASK)
                  ?.trim()
                  ?.takeIf { task -> task.isNotEmpty() }
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*CommitMessageSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 3: факты запроса
- Создать: `<core>/task/commit/CommitRequest.kt`, `CommitFacts.kt` (data-класс фактов; решение — задача 4)
- Создать: `<coreTest>/task/commit/CommitRequestSpec.kt`, `CommitRequestSpecData.kt`

- [x] 1. Падающий тест. `CommitRequestSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  import io.github.nakulov.standards.fact.Workspace

  const val COMMIT_MESSAGE_PATH = "/work/message.txt"
  const val COMMIT_ADDED_BASE = "origin/dev"
  const val COMMIT_PLAN_PATH = "plans/commit-commands.md"
  const val COMMIT_ROOT = "/work"

  fun makeCommitRequest(): CommitRequest {
      return CommitRequest(messagePath = COMMIT_MESSAGE_PATH)
  }

  fun makeCommitAddedPaths(): List<String> {
      return listOf(COMMIT_PLAN_PATH, COMMIT_FIRST_FILE)
  }

  fun makeCommitChanges(): List<String> {
      return listOf(COMMIT_FIRST_FILE, COMMIT_SECOND_FILE)
  }

  fun makeCommitWorkspace(): Workspace {
      return Workspace(
          root = COMMIT_ROOT,
          mainRoot = COMMIT_ROOT,
          commonDir = "/work/.git",
          isWorktree = false,
          isClean = false,
          changes = makeCommitChanges(),
          currentBranch = "task/209-new-commit-core",
          worktrees = listOf(element = COMMIT_ROOT),
      )
  }

  fun makeCollectedCommitFacts(): CommitFacts {
      return CommitFacts(
          changes = makeCommitChanges(),
          addedPaths = makeCommitAddedPaths(),
          message = COMMIT_TEXT,
      )
  }

  fun makeNoMessageCommitFacts(): CommitFacts {
      return CommitFacts()
  }
  ```
  `CommitRequestSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class CommitRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { findFileText(COMMIT_MESSAGE_PATH) } returns COMMIT_TEXT
          every { getAddedPaths(COMMIT_ADDED_BASE) } returns makeCommitAddedPaths()
          every { getWorkspace() } returns makeCommitWorkspace()
      }

      given(name = "файл сообщения есть: план ветки и изменённые пути") {
          `when` {
              val facts = makeCommitRequest().collectCommitFacts(source)
              then {
                  facts shouldBe makeCollectedCommitFacts()
                  verifySequence {
                      source.findFileText(COMMIT_MESSAGE_PATH)
                      source.getAddedPaths(COMMIT_ADDED_BASE)
                      source.getWorkspace()
                  }
              }
          }
      }

      given(name = "файла сообщения нет: других чтений нет") {
          every { source.findFileText(COMMIT_MESSAGE_PATH) } returns null
          `when` {
              val facts = makeCommitRequest().collectCommitFacts(source)
              then {
                  facts shouldBe makeNoMessageCommitFacts()
                  verifySequence { source.findFileText(COMMIT_MESSAGE_PATH) }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*CommitRequestSpec*'` — падает: `Unresolved reference 'CommitRequest'`
- [x] 3. Минимальный код. `CommitRequest.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.fact.FactSource

  /** Аргументы `task commit`: [messagePath] — файл сообщения, абсолютный путь. */
  data class CommitRequest(
      val messagePath: String,
  )

  /** Факты решения [decideCommit]. Файла сообщения нет — других чтений нет: решение откажет. */
  fun CommitRequest.collectCommitFacts(source: FactSource): CommitFacts {
      val message = source.findFileText(messagePath) ?: return CommitFacts()
      val addedPaths = source.getAddedPaths(BranchAction.DEV_BASE)
      val workspace = source.getWorkspace()
      return CommitFacts(
          changes = workspace.changes,
          addedPaths = addedPaths,
          message = message,
      )
  }
  ```
  `CommitFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  /**
   * Факты `task commit`: [changes] — изменённые пути рабочей папки, [addedPaths] — добавленные в ветке относительно
   * `origin/dev`, [message] — текст файла сообщения, `null` — файла нет.
   */
  data class CommitFacts(
      val changes: List<String> = emptyList(),
      val addedPaths: List<String> = emptyList(),
      val message: String? = null,
  )
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*CommitRequestSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 4: решение
- Изменить: `<core>/task/commit/CommitFacts.kt` — `decideCommit`
- Создать: `<coreTest>/task/commit/CommitFactsSpec.kt`, `CommitFactsSpecData.kt`
- Изменить: `docs/commands/commit.md`

- [x] 1. Падающий тест. `CommitFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction

  const val COMMIT_OTHER_FILE = "other.txt"
  const val COMMIT_DONE_PLAN = "plans/done/old.md"
  const val COMMIT_NO_MESSAGE_REFUSAL = "нет файла сообщения /work/message.txt — сначала запишите сообщение по " +
      "шаблону задачи плана"
  const val COMMIT_NO_TITLE_REFUSAL = "первая строка сообщения пуста — напишите, что сделано"
  const val COMMIT_NO_PLAN_TASK_REFUSAL = "в ветке план `plans/commit-commands.md` — нет строки «Задача плана: …», " +
      "добавьте заголовок задачи плана"
  const val COMMIT_NO_FILES_REFUSAL = "раздел «Файлы:» пуст — перечислите файлы строками «- `путь` — что изменено»"
  const val COMMIT_UNCHANGED_REFUSAL = "`scripts/b.kt` не изменён или не существует — уберите из «Файлов»"

  // Изменён и план: он идёт в коммит сам; чужой файл — нет.
  fun makePlannedCommitFacts(): CommitFacts {
      return CommitFacts(
          changes = listOf(
              COMMIT_FIRST_FILE,
              COMMIT_SECOND_FILE,
              COMMIT_PLAN_PATH,
              COMMIT_OTHER_FILE,
          ),
          addedPaths = listOf(element = COMMIT_PLAN_PATH),
          message = COMMIT_TEXT,
      )
  }

  // В plans/done — архив, не план ветки: «Задача плана» не нужна.
  fun makeUnplannedCommitFacts(): CommitFacts {
      return CommitFacts(
          changes = listOf(element = COMMIT_FIRST_FILE),
          addedPaths = listOf(element = COMMIT_DONE_PLAN),
          message = COMMIT_NO_PLAN_TASK_TEXT,
      )
  }

  fun makeNoTitleCommitFacts(): CommitFacts {
      return CommitFacts(message = COMMIT_NO_TITLE_TEXT)
  }

  fun makeMissingPlanTaskCommitFacts(): CommitFacts {
      return CommitFacts(addedPaths = listOf(element = COMMIT_PLAN_PATH), message = COMMIT_NO_PLAN_TASK_TEXT)
  }

  fun makeEmptyFilesCommitFacts(): CommitFacts {
      return CommitFacts(message = COMMIT_EMPTY_FILES_TEXT)
  }

  fun makeUnchangedCommitFacts(): CommitFacts {
      return CommitFacts(changes = listOf(element = COMMIT_FIRST_FILE), message = COMMIT_TEXT)
  }

  fun makePlannedCommitDecision(): Decision {
      val commit = GitAction.CommitPaths(
          title = COMMIT_TITLE,
          paths = listOf(
              COMMIT_FIRST_FILE,
              COMMIT_SECOND_FILE,
              COMMIT_PLAN_PATH,
          ),
          messageFile = COMMIT_MESSAGE_PATH,
      )
      return Decision.Proceed(actions = listOf(element = commit))
  }

  fun makeUnplannedCommitDecision(): Decision {
      val commit = GitAction.CommitPaths(
          title = COMMIT_TITLE,
          paths = listOf(element = COMMIT_FIRST_FILE),
          messageFile = COMMIT_MESSAGE_PATH,
      )
      return Decision.Proceed(actions = listOf(element = commit))
  }

  fun makeCommitRefusal(text: String): Decision {
      return Decision.Refused(text = text)
  }
  ```
  `CommitFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class CommitFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "commit: ${case.arg1}" },
          case(
              arg1 = "файлы изменены, план отмечен",
              arg2 = makePlannedCommitFacts(),
              arg3 = makePlannedCommitDecision(),
          ),
          case(
              arg1 = "в ветке нет плана",
              arg2 = makeUnplannedCommitFacts(),
              arg3 = makeUnplannedCommitDecision(),
          ),
          case(
              arg1 = "нет файла сообщения",
              arg2 = makeNoMessageCommitFacts(),
              arg3 = makeCommitRefusal(COMMIT_NO_MESSAGE_REFUSAL),
          ),
          case(
              arg1 = "первая строка пуста",
              arg2 = makeNoTitleCommitFacts(),
              arg3 = makeCommitRefusal(COMMIT_NO_TITLE_REFUSAL),
          ),
          case(
              arg1 = "в ветке план, а задачи плана нет",
              arg2 = makeMissingPlanTaskCommitFacts(),
              arg3 = makeCommitRefusal(COMMIT_NO_PLAN_TASK_REFUSAL),
          ),
          case(
              arg1 = "раздел «Файлы:» пуст",
              arg2 = makeEmptyFilesCommitFacts(),
              arg3 = makeCommitRefusal(COMMIT_NO_FILES_REFUSAL),
          ),
          case(
              arg1 = "файл не изменён",
              arg2 = makeUnchangedCommitFacts(),
              arg3 = makeCommitRefusal(COMMIT_UNCHANGED_REFUSAL),
          ),
      ) { _, facts, expected ->
          shouldReturnTest(expected) {
              facts.decideCommit(makeCommitRequest())
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*CommitFactsSpec*'` — падает: `Unresolved reference 'decideCommit'`
- [x] 3. Минимальный код. `CommitFacts.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.commit

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.rules.Rules
  import io.github.nakulov.standards.task.pr.PlanFile

  private const val NO_MESSAGE_HINT = "сначала запишите сообщение по шаблону задачи плана"
  private const val NO_TITLE = "первая строка сообщения пуста — напишите, что сделано"
  private const val NO_PLAN_TASK = "нет строки «Задача плана: …», добавьте заголовок задачи плана"
  private const val NO_FILES = "раздел «Файлы:» пуст — перечислите файлы строками «- `путь` — что изменено»"

  /**
   * Факты `task commit`: [changes] — изменённые пути рабочей папки, [addedPaths] — добавленные в ветке относительно
   * `origin/dev`, [message] — текст файла сообщения, `null` — файла нет.
   */
  data class CommitFacts(
      val changes: List<String> = emptyList(),
      val addedPaths: List<String> = emptyList(),
      val message: String? = null,
  )

  /**
   * Решение `task commit`: коммит путей из «Файлов:» и изменённых планов. Отказ: нет файла сообщения, пустая первая
   * строка, в ветке план, а строки «Задача плана» нет, пустой раздел «Файлы:», путь из него не изменён.
   */
  fun CommitFacts.decideCommit(request: CommitRequest): Decision {
      val text = message
          ?: return Decision.Refused(text = "нет файла сообщения ${request.messagePath} — $NO_MESSAGE_HINT")
      val parsed = CommitMessage.parse(text)
      val refusal = Rules.findFirstRefusal(
          { findEmptyTitleRefusal(parsed) },
          { findMissingPlanTaskRefusal(parsed) },
          { findEmptyFilesRefusal(parsed) },
          { findUnchangedFileRefusal(parsed) },
      )
      if (refusal != null) return refusal
      return decideCommitPaths(request, parsed)
  }

  private fun CommitFacts.findEmptyTitleRefusal(message: CommitMessage): Decision.Refused? {
      if (message.title.isNotEmpty()) return null
      return Decision.Refused(text = NO_TITLE)
  }

  // «Задача плана» обязательна, только если в ветке есть план.
  private fun CommitFacts.findMissingPlanTaskRefusal(message: CommitMessage): Decision.Refused? {
      if (message.planTask != null) return null
      val plan = addedPaths.firstOrNull { path -> PlanFile.isPlanPath(path) } ?: return null
      return Decision.Refused(text = "в ветке план `$plan` — $NO_PLAN_TASK")
  }

  private fun CommitFacts.findEmptyFilesRefusal(message: CommitMessage): Decision.Refused? {
      if (message.files.isNotEmpty()) return null
      return Decision.Refused(text = NO_FILES)
  }

  private fun CommitFacts.findUnchangedFileRefusal(message: CommitMessage): Decision.Refused? {
      val unchanged = message.files.firstOrNull { path -> path !in changes } ?: return null
      return Decision.Refused(text = "`$unchanged` не изменён или не существует — уберите из «Файлов»")
  }

  // Изменённый план идёт в коммит сам: отметки `[x]` не требуют строки в «Файлах».
  private fun CommitFacts.decideCommitPaths(request: CommitRequest, message: CommitMessage): Decision {
      val plans = changes.filter { path -> PlanFile.isPlanPath(path) && path !in message.files }
      val commit = GitAction.CommitPaths(
          title = message.title,
          paths = message.files + plans,
          messageFile = request.messagePath,
      )
      return Decision.Proceed(actions = listOf(element = commit))
  }
  ```
  `docs/commands/commit.md`, «Что проверяет», пункты 1–2 — было:
  ```
  1. Заданы ровно `--message-file <файл>`. Иначе сбой (код 2) со строкой использования.
  2. Файл сообщения существует. Иначе сбой (код 2).
  ```
  стало:
  ```
  1. Задан `--message-file <файл>`, других аргументов нет. Иначе сбой (код 2) — ошибка разбора аргументов.
  2. Файл сообщения существует.
  ```
  В таблицу «Отказы» первой строкой:
  ```
  | `нет файла сообщения <файл> — сначала запишите сообщение по шаблону задачи плана` | файла нет | записать сообщение в файл |
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*CommitFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :repo-checks:test` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест, код и документ вместе

### Приёмка
- [ ] Все отказы старой команды есть в `CommitFactsSpec`
- [ ] Полный набор: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 3: `task commit` работает по схеме ядра
**Объём:** Clikt-команда со спекой, граф, бейзлайны, удаление старой; ≈ 10 файлов

### Задача 5: Clikt-команда вместо старой
- Создать: `<app>/task/cli/CommitCommand.kt`; `<appTest>/task/cli/CommitCommandSpec.kt`, `CommitCommandSpecData.kt`
- Изменить: `<app>/task/graph/CliModule.kt`, `ToolCommandModule.kt`, `LegacyCliModule.kt`; `<appTest>/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt`; бейзлайны
- Удалить: шесть файлов `commit` из `:scripts` («Структура файлов»)

- [ ] 1. Падающий тест. `CommitCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.fact.Workspace

  const val COMMIT_COMMAND_PATH = "/work/message.txt"
  const val COMMIT_COMMAND_RELATIVE_PATH = "message.txt"
  const val COMMIT_COMMAND_ADDED_BASE = "origin/dev"
  const val COMMIT_COMMAND_FILE = "scripts/a.kt"
  const val COMMIT_COMMAND_OPTION = "--message-file"
  const val COMMIT_COMMAND_TITLE = "Поправить опечатку"
  const val COMMIT_COMMAND_TEXT = "$COMMIT_COMMAND_TITLE\n\nФайлы:\n- `scripts/a.kt` — опечатка\n"
  const val COMMIT_COMMAND_REPORT = "коммит: $COMMIT_COMMAND_TITLE"

  fun makeCommitCommandArgs(): List<String> {
      return listOf(COMMIT_COMMAND_OPTION, COMMIT_COMMAND_PATH)
  }

  // Файл сообщения от папки -C (COMMAND_DIRECTORY): тот же /work/message.txt.
  fun makeRelativeCommitCommandArgs(): List<String> {
      return listOf(COMMIT_COMMAND_OPTION, COMMIT_COMMAND_RELATIVE_PATH)
  }

  fun makeNoCommitCommandArgs(): List<String> {
      return emptyList()
  }

  fun makeValuelessCommitCommandArgs(): List<String> {
      return listOf(element = COMMIT_COMMAND_OPTION)
  }

  fun makeExtraCommitCommandArgs(): List<String> {
      return listOf(
          COMMIT_COMMAND_OPTION,
          COMMIT_COMMAND_PATH,
          "extra",
      )
  }

  fun makeCommitCommandWorkspace(): Workspace {
      return Workspace(
          root = COMMAND_DIRECTORY,
          mainRoot = COMMAND_DIRECTORY,
          commonDir = "/work/.git",
          isWorktree = false,
          isClean = false,
          changes = listOf(element = COMMIT_COMMAND_FILE),
          currentBranch = "task/209-new-commit-core",
          worktrees = listOf(element = COMMAND_DIRECTORY),
      )
  }

  fun makeCommitCommandAction(): GitAction.CommitPaths {
      return GitAction.CommitPaths(
          title = COMMIT_COMMAND_TITLE,
          paths = listOf(element = COMMIT_COMMAND_FILE),
          messageFile = COMMIT_COMMAND_PATH,
      )
  }
  ```
  `CommitCommandSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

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
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class CommitCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      val source = mockk<FactSource> {
          every { findFileText(COMMIT_COMMAND_PATH) } returns COMMIT_COMMAND_TEXT
          every { getAddedPaths(COMMIT_COMMAND_ADDED_BASE) } returns emptyList()
          every { getWorkspace() } returns makeCommitCommandWorkspace()
      }
      val executor = mockk<ActionExecutor> {
          every { perform(any()) } returns null
      }
      val console = mockk<Console>(relaxUnitFun = true)
      val workspace = mockk<WorkspaceComponent> {
          every { getFactSource() } returns source
          every { getActionExecutor() } returns executor
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val command = CommitCommand(component, console)
      command.context { obj = directory }

      withGivens(
          nameFn = { case -> "коммит: ${case.arg1}" },
          case(arg1 = makeCommitCommandArgs()),
          case(arg1 = makeRelativeCommitCommandArgs()),
      ) { args ->
          `when` {
              command.parse(args)
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.findFileText(COMMIT_COMMAND_PATH)
                      source.getAddedPaths(COMMIT_COMMAND_ADDED_BASE)
                      source.getWorkspace()
                      workspace.getActionExecutor()
                      executor.perform(makeCommitCommandAction())
                      console.line(COMMIT_COMMAND_REPORT)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы commit: ${case.arg1}" },
          case(arg1 = makeNoCommitCommandArgs()),
          case(arg1 = makeValuelessCommitCommandArgs()),
          case(arg1 = makeExtraCommitCommandArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :app:test --tests '*CommitCommandSpec*'` — падает: `Unresolved reference 'CommitCommand'`
- [ ] 3. Минимальный код. `CommitCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.options.option
  import com.github.ajalt.clikt.parameters.options.required
  import io.github.nakulov.standards.task.commit.CommitRequest
  import io.github.nakulov.standards.task.commit.collectCommitFacts
  import io.github.nakulov.standards.task.commit.decideCommit
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import java.nio.file.Path

  private const val COMMIT_HELP = "--message-file <файл> — коммит по шаблону задачи плана: файлы — из раздела «Файлы:»"

  /**
   * `commit --message-file <файл>`: коммит по шаблону задачи плана. Файл сообщения — от папки `-C`. Неверные
   * аргументы — ошибка Clikt (код 2); решение — в ядре, выполнение — [runDecision].
   */
  class CommitCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "commit") {

      private val directory: Path by requireObject()
      private val messageFile: String by option(
          "--message-file",
          metavar = "<файл>",
          help = "сообщение по шаблону задачи плана",
      ).required()

      override fun help(context: Context): String {
          return COMMIT_HELP
      }

      override fun run() {
          val path = directory.resolve(messageFile)
              .toString()
          val request = CommitRequest(messagePath = path)
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = request.collectCommitFacts(workspace.getFactSource())
              .decideCommit(request)
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }
  }
  ```
  `CliModule.kt` — импорт `io.github.nakulov.standards.task.cli.CommitCommand` и после `provideSetup`:
  ```kotlin
      @Provides
      @IntoSet
      fun provideCommit(component: TaskComponent, console: Console): CoreCliktCommand {
          return CommitCommand(component, console)
      }
  ```
  `ToolCommandModule.kt` — удалить метод `provideCommit` целиком и импорты `...task.command.CommitCommand`, `...task.shell.TaskDirectory`, `java.nio.file.Path`; KDoc было «Прежние служебные команды — задачи, вехи, коммиты, обновление — по имени в рабочем графе.» → стало «Прежние служебные команды — задачи, вехи, обновление — по имени в рабочем графе.».
  `LegacyCliModule.kt` — удалить из `LEGACY_USAGES` строку с ключом `"commit"`.
  `WorkspaceComponentSpec.kt` — удалить `case(arg1 = COMMIT_COMMAND),`. `WorkspaceComponentSpecData.kt` — удалить `const val COMMIT_COMMAND = "commit"` и `COMMIT_COMMAND,` из `makeLegacyCommandNames`; комментарий над `makeWorkDirectory` стало: `// Папка на диске, а не Jimfs: прежние команды переводят пути в File (StageCommand).`
  Удалить шесть файлов `commit` из `:scripts`. Из обоих бейзлайнов удалить все строки `<ID>` с `CommitCommand` или `CommitMessage`.
- [ ] 4. Запустить `./gradlew :app:test --tests '*CommitCommandSpec*' --tests '*TaskComponentSpec*' --tests '*WorkspaceComponentSpec*'` — `BUILD SUCCESSFUL`; `grep -cE "CommitCommand|CommitMessage" scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — по `0`
- [ ] 5. Запустить `./gradlew :app:check :scripts:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] `TASK_HELP` не менялся, `TaskComponentSpec` зелёный
- [ ] `./gradlew :app:installDist`, затем `task commit --help` показывает `--message-file`
- [ ] Полный набор: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 4: действие новой задачи выполняется
**Объём:** действие в `:core`, ветка обработчика в `:adapters`, `docs/commands/new.md`; ≈ 8 файлов

### Задача 6: `GitHubAction.CreateTask`
- Изменить: `<core>/action/GitHubAction.kt`, `ActionExecutor.kt`, `<adapters>/task/action/GitHubActionHandler.kt`, `docs/commands/new.md`
- Изменить: `<coreTest>/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt`, `<adaptersTest>/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt`

- [ ] 1. Падающий тест. В `GitHubActionSpecData.kt` добавить:
  ```kotlin
  const val TASK_ACTION_LABEL = "type:task"
  const val TASK_ACTION_TITLE = "Новая задача"
  const val TASK_ACTION_BODY = "## Проблема\n"
  const val TASK_ACTION_DESCRIPTION = "создать задачу «$TASK_ACTION_TITLE»: $TASK_ACTION_LABEL"
  const val SUBTASK_ACTION_DESCRIPTION = "создать задачу «$TASK_ACTION_TITLE»: $TASK_ACTION_LABEL, подзадача #14"
  const val TASK_ACTION_REPORT = "задача создана: $TASK_ACTION_LABEL"
  const val SUBTASK_ACTION_REPORT = "задача создана: $TASK_ACTION_LABEL, подзадача #14"
  const val TASK_ACTION_PARENT = 14

  fun makeTaskCreate(): GitHubAction.CreateTask {
      return GitHubAction.CreateTask(
          label = TASK_ACTION_LABEL,
          title = TASK_ACTION_TITLE,
          body = TASK_ACTION_BODY,
          blockedBy = emptyList(),
      )
  }

  fun makeSubtaskCreate(): GitHubAction.CreateTask {
      return GitHubAction.CreateTask(
          label = TASK_ACTION_LABEL,
          title = TASK_ACTION_TITLE,
          body = TASK_ACTION_BODY,
          blockedBy = emptyList(),
          parent = TASK_ACTION_PARENT,
      )
  }
  ```
  В `GitHubActionSpec.kt`: в набор «строка вместо выполнения» —
  ```kotlin
          case(arg1 = makeTaskCreate(), arg2 = TASK_ACTION_DESCRIPTION),
          case(arg1 = makeSubtaskCreate(), arg2 = SUBTASK_ACTION_DESCRIPTION),
  ```
  в набор «строка после выполнения» —
  ```kotlin
          case(arg1 = makeTaskCreate(), arg2 = TASK_ACTION_REPORT),
          case(arg1 = makeSubtaskCreate(), arg2 = SUBTASK_ACTION_REPORT),
  ```
  в набор «удаляющее» —
  ```kotlin
          case(arg1 = makeTaskCreate(), arg2 = false),
  ```
  В `GitHubActionHandlerSpecData.kt` добавить:
  ```kotlin
  const val CREATED_ISSUE = 40
  const val CREATED_DATABASE_ID = "9040"
  const val CREATED_NODE_ID = "I_40"
  const val CREATED_TITLE = "Новая задача"
  const val CREATED_BODY = "## Проблема\n"
  const val CREATED_LABEL = "type:task"
  const val CREATED_PARENT = 14
  const val CREATED_BLOCKER = 13
  const val CREATED_RESULT = "#40 создана → Backlog"
  const val BACKLOG = "Backlog"
  const val NO_BOARD_REFUSAL = "у репозитория нет связанной доски — свяжите с репозиторием одну доску"
  const val NOT_IN_BACKLOG_MESSAGE = "#40 создана, но не в Backlog: у репозитория нет связанной доски — свяжите с " +
      "репозиторием одну доску; поставьте на доску вручную, команду не повторяйте"

  fun makeHandlerTaskCreate(): GitHubAction.CreateTask {
      return GitHubAction.CreateTask(
          label = CREATED_LABEL,
          title = CREATED_TITLE,
          body = CREATED_BODY,
          blockedBy = emptyList(),
      )
  }

  fun makeHandlerSubtaskCreate(): GitHubAction.CreateTask {
      return GitHubAction.CreateTask(
          label = CREATED_LABEL,
          title = CREATED_TITLE,
          body = CREATED_BODY,
          blockedBy = listOf(element = CREATED_BLOCKER),
          parent = CREATED_PARENT,
      )
  }

  fun makeCreatedBacklogItem(): BoardItem {
      return makeCreatedItem(status = BACKLOG)
  }

  fun makeCreatedGroomedItem(): BoardItem {
      return makeCreatedItem(status = "Groomed")
  }

  private fun makeCreatedItem(status: String): BoardItem {
      return BoardItem(
          id = "PVTI_40",
          projectId = "PVT_10",
          fieldId = "PVTSSF_status",
          status = status,
          options = mapOf(BACKLOG to "p0"),
      )
  }
  ```
  В `GitHubActionHandlerSpec.kt` (импорты `io.github.nakulov.kotestkit.shouldThrowWithMessageTest`, `io.github.nakulov.standards.task.cli.TaskError`):
  ```kotlin
      given(name = "новая задача сразу в Backlog") {
          every {
              issues.create(
                  title = CREATED_TITLE,
                  body = CREATED_BODY,
                  label = CREATED_LABEL,
                  parent = null,
                  blockedBy = emptyList(),
              )
          } returns CREATED_ISSUE
          every { issues.databaseId(CREATED_ISSUE) } returns CREATED_DATABASE_ID
          every { issues.nodeId(CREATED_ISSUE) } returns CREATED_NODE_ID
          every {
              board.add(
                  issue = CREATED_ISSUE,
                  databaseId = CREATED_DATABASE_ID,
                  nodeId = CREATED_NODE_ID,
              )
          } returns makeCreatedBacklogItem()
          `when` {
              val result = handler.perform(makeHandlerTaskCreate())
              then {
                  result shouldBe CREATED_RESULT
                  verifySequence {
                      issues.create(
                          title = CREATED_TITLE,
                          body = CREATED_BODY,
                          label = CREATED_LABEL,
                          parent = null,
                          blockedBy = emptyList(),
                      )
                      issues.databaseId(CREATED_ISSUE)
                      issues.nodeId(CREATED_ISSUE)
                      board.add(
                          issue = CREATED_ISSUE,
                          databaseId = CREATED_DATABASE_ID,
                          nodeId = CREATED_NODE_ID,
                      )
                  }
              }
          }
      }

      given(name = "подзадача с блокером: статус переводится в Backlog") {
          every {
              issues.create(
                  title = CREATED_TITLE,
                  body = CREATED_BODY,
                  label = CREATED_LABEL,
                  parent = CREATED_PARENT,
                  blockedBy = listOf(element = CREATED_BLOCKER),
              )
          } returns CREATED_ISSUE
          every { issues.databaseId(CREATED_ISSUE) } returns CREATED_DATABASE_ID
          every { issues.nodeId(CREATED_ISSUE) } returns CREATED_NODE_ID
          every {
              board.add(
                  issue = CREATED_ISSUE,
                  databaseId = CREATED_DATABASE_ID,
                  nodeId = CREATED_NODE_ID,
              )
          } returns makeCreatedGroomedItem()
          justRun { board.move(makeCreatedGroomedItem(), status = BACKLOG) }
          `when` {
              handler.perform(makeHandlerSubtaskCreate())
              then {
                  verifySequence {
                      issues.create(
                          title = CREATED_TITLE,
                          body = CREATED_BODY,
                          label = CREATED_LABEL,
                          parent = CREATED_PARENT,
                          blockedBy = listOf(element = CREATED_BLOCKER),
                      )
                      issues.databaseId(CREATED_ISSUE)
                      issues.nodeId(CREATED_ISSUE)
                      board.add(
                          issue = CREATED_ISSUE,
                          databaseId = CREATED_DATABASE_ID,
                          nodeId = CREATED_NODE_ID,
                      )
                      board.move(makeCreatedGroomedItem(), status = BACKLOG)
                  }
              }
          }
      }

      given(name = "задача создана, доски нет") {
          every {
              issues.create(
                  title = CREATED_TITLE,
                  body = CREATED_BODY,
                  label = CREATED_LABEL,
                  parent = null,
                  blockedBy = emptyList(),
              )
          } returns CREATED_ISSUE
          every { issues.databaseId(CREATED_ISSUE) } returns CREATED_DATABASE_ID
          every { issues.nodeId(CREATED_ISSUE) } returns CREATED_NODE_ID
          every {
              board.add(
                  issue = CREATED_ISSUE,
                  databaseId = CREATED_DATABASE_ID,
                  nodeId = CREATED_NODE_ID,
              )
          } throws TaskError.Refusal(message = NO_BOARD_REFUSAL)
          shouldThrowWithMessageTest<TaskError.Failure>(message = NOT_IN_BACKLOG_MESSAGE) {
              handler.perform(makeHandlerTaskCreate())
          }
      }
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*' :adapters:test --tests '*GitHubActionHandlerSpec*' --continue` — падают обе задачи: `Unresolved reference 'CreateTask'`
- [ ] 3. Минимальный код. `GitHubAction.kt` — после `EditIssueBody`:
  ```kotlin
      /**
       * Создать задачу с меткой типа [label], заголовком [title], телом [body], связями «blocked by» [blockedBy] и
       * «подзадача» [parent], добавить на доску репозитория и поставить Backlog. Одно действие: номер задачи известен
       * только обработчику — он даёт его итогом.
       */
      data class CreateTask(
          val label: String,
          val title: String,
          val body: String,
          val blockedBy: List<Int>,
          val parent: Int? = null,
      ) : GitHubAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "создать задачу «$title»: ${formatKind()}"
          }

          override fun report(): String {
              return "задача создана: ${formatKind()}"
          }

          private fun formatKind(): String {
              if (parent == null) return label
              return "$label, подзадача #$parent"
          }
      }
  ```
  В KDoc `PullRequestAction` было «только у них есть итог, ссылка на PR от `gh`» → стало «их итог — ссылка на PR от `gh`».
  `GitHubActionHandler.kt` — импорты `io.github.nakulov.standards.lifecycle.Status`, `io.github.nakulov.standards.task.cli.TaskError`; `perform` с KDoc:
  ```kotlin
      /** Итог — ссылка на PR у действий над PR и «#N создана → Backlog» у новой задачи; у остальных — `null`. */
      fun perform(action: GitHubAction): String? {
          var result: String? = null
          when (action) {
              is GitHubAction.PullRequestAction -> result = pullRequest.perform(action)
              is GitHubAction.CreateTask -> result = createTask(action)
              is GitHubAction.MoveCard -> moveCard(action)
              is GitHubAction.CreateBranch -> createBranch(action)
              is GitHubAction.SetDefaultBranch -> setDefaultBranch(action)
              is GitHubAction.DeleteBranch -> deleteBranch(action)
              is GitHubAction.EditIssueBody -> issues.editBody(action.issue, action.body)
              is GitHubAction.RepositorySetupAction -> repositorySetup.perform(action)
              is GitHubAction.BoardAction -> boardSetup.perform(action)
          }
          return result
      }

      // Задача уже создана: сбой доски называет её номер — повтор команды завёл бы вторую.
      private fun createTask(action: GitHubAction.CreateTask): String {
          val issue = issues.create(
              title = action.title,
              body = action.body,
              label = action.label,
              parent = action.parent,
              blockedBy = action.blockedBy,
          )
          try {
              addToBacklog(issue)
          } catch (error: TaskError) {
              throw TaskError.Failure(
                  message = "#$issue создана, но не в ${Status.BACKLOG.title}: ${error.message}; поставьте на доску " +
                      "вручную, команду не повторяйте",
                  cause = error,
              )
          }
          return "#$issue создана → ${Status.BACKLOG.title}"
      }

      private fun addToBacklog(issue: Int) {
          val item = board.add(
              issue = issue,
              databaseId = issues.databaseId(issue),
              nodeId = issues.nodeId(issue),
          )
          if (item.status != Status.BACKLOG.title) {
              board.move(item, status = Status.BACKLOG.title)
          }
      }
  ```
  `ActionExecutor.kt`, KDoc `perform`: было «Итог — строка, которую внешний мир даёт только после выполнения (ссылка на новый PR); нет — `null`.» → стало «Итог — строка, которую внешний мир даёт только после выполнения (ссылка на новый PR, номер новой задачи); нет — `null`.».
  `docs/commands/new.md`: строка «Вывод» — стало «Вывод: «задача создана: <метка>» (и «, подзадача #<P>»), затем «#<N> создана → Backlog».». Пункты «Что проверяет» 1–4 — стало:
  ```
  1. Тип задан; `--title` и `--body-file` заданы. Иначе сбой (код 2) — ошибка разбора аргументов.
  2. `--parent` и `--blocked-by` — номера задач. Иначе сбой (код 2).
  3. Есть шаблон `.github/ISSUE_TEMPLATE/<тип>.md` с меткой типа.
  4. Файл `--body-file` есть.
  ```
  Раздел «Отказы» — таблицу заменить и добавить раздел «Сбои после создания»:
  ```
  | Текст | Причина | Что делать |
  |-------|---------|------------|
  | `нет шаблона .github/ISSUE_TEMPLATE/<тип>.md — типы: <типы>` | типа нет | выбрать тип из списка |
  | `в заголовке .github/ISSUE_TEMPLATE/<тип>.md нет метки типа — нужна строка labels: [type:…]` | шаблон без метки | добавить метку в шаблон |
  | `нет файла <файл> — сначала запишите тело задачи по шаблону` | файла тела нет | записать тело в файл |

  ## Сбои после создания
  Код выхода 2: задача уже создана, команду не повторяйте.

  `#<N> создана, но не в Backlog: <причина>; поставьте на доску вручную, команду не повторяйте` — нет связанной доски или их несколько, задача не на доске, на нескольких досках или не видна в списке.
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*' :adapters:test --tests '*GitHubActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check :repo-checks:test` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест, код и документ вместе

### Приёмка
- [ ] Сбой доски после создания называет номер задачи — случай спеки зелёный
- [ ] Полный набор: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 5: метка типа шаблона разбирается в ядре
**Объём:** перенос `IssueTemplate` в `:core`; ≈ 8 файлов

### Задача 7: `IssueTemplate` переезжает в ядро
- Создать: `<core>/task/newtask/IssueTemplate.kt`; `<coreTest>/task/newtask/IssueTemplateSpec.kt`, `IssueTemplateSpecData.kt`
- Изменить: `<scripts>/task/command/NewCommand.kt`, `<scriptsTest>/task/TemplatesSpec.kt`, `TemplatesSpecData.kt`, бейзлайны
- Удалить: `<scripts>/task/github/IssueTemplate.kt`; `<scriptsTest>/task/github/IssueTemplateSpec.kt`, `IssueTemplateSpecData.kt`

Спека ядра файлов не читает; проверка меток настоящих шаблонов `.github/ISSUE_TEMPLATE/` из удаляемой `IssueTemplateSpec` переезжает в `TemplatesSpec`.

- [ ] 1. Падающий тест. `IssueTemplateSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  const val TASK_TEMPLATE_TEXT = "---\nname: Задача\nlabels: [type:task]\n---\nтекст"
  const val TWO_LABELS_TEMPLATE_TEXT = "---\nname: Задача\nlabels: [process, type:task]\n---\nтекст"
  const val FOREIGN_LABEL_TEMPLATE_TEXT = "---\nname: Задача\nlabels: [process]\n---\n"
  const val LATE_LABEL_TEMPLATE_TEXT = "---\nname: Задача\n---\nlabels: [type:task]\n"
  const val NO_HEADER_TEMPLATE_TEXT = "name: Задача\nlabels: [type:task]\n"
  const val TASK_LABEL = "type:task"
  ```
  `IssueTemplateSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class IssueTemplateSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "шаблон: ${case.arg1}" },
          case(
              arg1 = "метка типа",
              arg2 = TASK_TEMPLATE_TEXT,
              arg3 = TASK_LABEL,
          ),
          case(
              arg1 = "метка типа не первая",
              arg2 = TWO_LABELS_TEMPLATE_TEXT,
              arg3 = TASK_LABEL,
          ),
          case(
              arg1 = "только чужая метка",
              arg2 = FOREIGN_LABEL_TEMPLATE_TEXT,
              arg3 = null,
          ),
          case(
              arg1 = "метка после заголовка",
              arg2 = LATE_LABEL_TEMPLATE_TEXT,
              arg3 = null,
          ),
          case(
              arg1 = "нет заголовка",
              arg2 = NO_HEADER_TEMPLATE_TEXT,
              arg3 = null,
          ),
      ) { _, text, expected ->
          shouldReturnTest(expected) {
              IssueTemplate.findTypeLabel(text)
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*IssueTemplateSpec*'` — падает: `Unresolved reference 'IssueTemplate'`
- [ ] 3. Минимальный код. `IssueTemplate.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  private const val FENCE = "---"
  private const val TYPE_PREFIX = "type:"
  private const val SEPARATOR = ","
  private val LABELS = Regex(pattern = "^labels:\\s*\\[(.*)]\\s*$")

  /** Шаблон задачи: метка типа из заголовка `labels: [type:task]` между строками `---`. */
  object IssueTemplate {

      /** Папка шаблонов задач проекта — путь от корня репозитория. */
      const val FOLDER = ".github/ISSUE_TEMPLATE"

      /** Метка типа шаблона с текстом [text]; нет заголовка или метки `type:` в нём — `null`. */
      fun findTypeLabel(text: String): String? {
          if (!text.startsWith(FENCE)) return null
          return text.lines()
              .drop(n = 1)
              .takeWhile { line -> line.trim() != FENCE }
              .firstNotNullOfOrNull { line -> LABELS.matchEntire(line.trim()) }
              ?.groupValues
              ?.get(index = 1)
              ?.split(SEPARATOR)
              ?.map { label -> label.trim() }
              ?.firstOrNull { label -> label.startsWith(TYPE_PREFIX) }
      }
  }
  ```
  `NewCommand.kt` (`:scripts`): импорт `...task.github.IssueTemplate` заменить на `io.github.nakulov.standards.task.newtask.IssueTemplate`; строку `val label = IssueTemplate.typeLabel(...)` заменить на:
  ```kotlin
          val file = "$TEMPLATES/$type.md"
          val label = IssueTemplate.findTypeLabel(readTemplate(type = type))
              ?: throw TaskError.Failure(message = "в заголовке $file нет метки типа — нужна строка labels: [type:…]")
  ```
  `TemplatesSpecData.kt`: тот же импорт; строка фильтра:
  ```kotlin
      return templates.filter { file -> IssueTemplate.findTypeLabel(file.readText()) !in names }
  ```
  и в конец файла:
  ```kotlin
  private const val REPOSITORY_ROOT = "task.repoRoot"

  /** Настоящий шаблон задачи типа [type] этого репозитория. */
  fun makeProjectTemplateText(type: String): String {
      val root = System.getProperty(REPOSITORY_ROOT)
      val path = "${IssueTemplate.FOLDER}/$type.md"
      return File(root, path).readText()
  }
  ```
  `TemplatesSpec.kt`: импорты `io.github.nakulov.kotestkit.case`, `io.github.nakulov.kotestkit.withGivens`, `io.github.nakulov.standards.task.newtask.IssueTemplate`; после второго теста:
  ```kotlin
          // Настоящие шаблоны репозитория: у каждого типа — своя метка.
          withGivens(
              nameFn = { case -> "метка шаблона проекта: ${case.arg2}" },
              case(arg1 = "type:task", arg2 = "task"),
              case(arg1 = "type:bug", arg2 = "bug"),
              case(arg1 = "type:epic", arg2 = "epic"),
              case(arg1 = "type:research", arg2 = "research"),
          ) { expected, type ->
              shouldReturnTest(expected) {
                  IssueTemplate.findTypeLabel(makeProjectTemplateText(type))
              }
          }
  ```
  Удалить три старых файла; из обоих бейзлайнов удалить все строки `<ID>` с `IssueTemplate`.
- [ ] 4. Запустить `./gradlew :core:test --tests '*IssueTemplateSpec*' :scripts:test --tests '*TemplatesSpec*' --tests '*NewCommandSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :scripts:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] `grep -c IssueTemplate scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — по `0`
- [ ] Полный набор: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 6: факт «типы шаблонов задач» читается
**Объём:** метод порта фактов и его реализация; ≈ 5 файлов

### Задача 8: факт «типы шаблонов задач»
- Изменить: `<core>/fact/FileFactSource.kt`, `<adapters>/task/fact/FileFacts.kt`
- Создать: `<adapters>/task/fact/ListFileNames.kt` — имена файлов папки
- Изменить: `<adaptersTest>/task/fact/FileFactsSpec.kt`, `FileFactsSpecData.kt`

- [ ] 1. Падающий тест. В `FileFactsSpecData.kt` добавить:
  ```kotlin
  fun makeIssueTypeProject(fileSystem: FileSystem): Path {
      makeFactsFile(
          fileSystem,
          path = "/repo/.github/ISSUE_TEMPLATE/task.md",
          text = FACTS_TEMPLATE,
      )
      makeFactsFile(
          fileSystem,
          path = "/repo/.github/ISSUE_TEMPLATE/bug.md",
          text = FACTS_TEMPLATE,
      )
      return makeFactsFile(
          fileSystem,
          path = "/repo/.github/ISSUE_TEMPLATE/config.yml",
          text = FACTS_TEMPLATE,
      )
  }

  fun makeIssueTypes(): List<String> {
      return listOf("bug", "task")
  }
  ```
  В `FileFactsSpec.kt`:
  ```kotlin
      given(name = "шаблоны задач в проекте") {
          makeIssueTypeProject(fileSystem)
          shouldReturnTest(expected = makeIssueTypes()) {
              facts.getIssueTemplateTypes()
          }
      }

      shouldReturnTest(expected = emptyList<String>(), options = TestOptions(name = "шаблонов задач нет")) {
          facts.getIssueTemplateTypes()
      }
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*'` — падает: `Unresolved reference 'getIssueTemplateTypes'`
- [ ] 3. Минимальный код. `FileFactSource.kt` перед `findFileText`:
  ```kotlin
      /** Типы задач проекта — имена шаблонов `.github/ISSUE_TEMPLATE/<тип>.md` по алфавиту; шаблонов нет — пусто. */
      fun getIssueTemplateTypes(): List<String>
  ```
  `FileFacts.kt` — константа `private const val MARKDOWN = ".md"`; метод после `getTaskLink`:
  ```kotlin
      override fun getIssueTemplateTypes(): List<String> {
          val folder = getRoot()
              .resolve(ISSUE_TEMPLATES)
          return listFileNames(folder)
              .filter { name -> name.endsWith(MARKDOWN) }
              .map { name -> name.removeSuffix(MARKDOWN) }
      }
  ```
  Приватный метод `listFileNames` убрать из класса — иначе в классе 12 функций (`TooManyFunctions`) — в новый файл `ListFileNames.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import java.nio.file.Path
  import kotlin.io.path.isDirectory
  import kotlin.io.path.isRegularFile
  import kotlin.io.path.listDirectoryEntries
  import kotlin.io.path.name

  /** Имена файлов папки [folder] по алфавиту; папки нет — пусто. */
  internal fun listFileNames(folder: Path): List<String> {
      if (!folder.isDirectory()) return emptyList()
      return folder.listDirectoryEntries()
          .filter { file -> file.isRegularFile() }
          .map { file -> file.name }
          .sorted()
  }
  ```
  В `FileFacts.kt` удалить импорты `kotlin.io.path.listDirectoryEntries`, `kotlin.io.path.name`; строку константы `ISSUE_TEMPLATES` заменить на `private const val ISSUE_TEMPLATES = IssueTemplate.FOLDER` (импорт `io.github.nakulov.standards.task.newtask.IssueTemplate`).
  Комментарий над классом стало: `// Ссылку собирает LinkFacts, список файлов папки — listFileNames: в классе 11 функций — порог TooManyFunctions` / `// (allowedFunctionsPerClass).`
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Типы шаблонов читаются по алфавиту, не-`.md` пропускаются — спека зелёная
- [ ] Полный набор: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 7: ядро решает `task new`
**Объём:** запрос и решение со спеками; ≈ 6 файлов

### Задача 9: факты запроса
- Создать: `<core>/task/newtask/NewRequest.kt`, `NewFacts.kt` (data-класс фактов; решение — задача 10)
- Создать: `<coreTest>/task/newtask/NewRequestSpec.kt`, `NewRequestSpecData.kt`

- [ ] 1. Падающий тест. `NewRequestSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  const val NEW_TYPE = "task"
  const val NEW_TITLE = "Новая задача"
  const val NEW_BODY_PATH = "/work/body.md"
  const val NEW_BODY = "## Проблема\n"
  const val NEW_TEMPLATE_PATH = ".github/ISSUE_TEMPLATE/task.md"

  fun makeNewRequest(): NewRequest {
      return NewRequest(
          type = NEW_TYPE,
          title = NEW_TITLE,
          bodyPath = NEW_BODY_PATH,
          blockedBy = emptyList(),
      )
  }

  fun makeNewTypes(): List<String> {
      return listOf("bug", "epic")
  }

  fun makeCollectedNewFacts(): NewFacts {
      return NewFacts(template = TASK_TEMPLATE_TEXT, body = NEW_BODY)
  }

  fun makeNoTemplateNewFacts(): NewFacts {
      return NewFacts(templateTypes = makeNewTypes())
  }
  ```
  `NewRequestSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class NewRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { findFileText(NEW_TEMPLATE_PATH) } returns TASK_TEMPLATE_TEXT
          every { findFileText(NEW_BODY_PATH) } returns NEW_BODY
          every { getIssueTemplateTypes() } returns makeNewTypes()
      }

      given(name = "шаблон типа есть: шаблон и тело") {
          `when` {
              val facts = makeNewRequest().collectNewFacts(source)
              then {
                  facts shouldBe makeCollectedNewFacts()
                  verifySequence {
                      source.findFileText(NEW_TEMPLATE_PATH)
                      source.findFileText(NEW_BODY_PATH)
                  }
              }
          }
      }

      given(name = "шаблона типа нет: список типов") {
          every { source.findFileText(NEW_TEMPLATE_PATH) } returns null
          `when` {
              val facts = makeNewRequest().collectNewFacts(source)
              then {
                  facts shouldBe makeNoTemplateNewFacts()
                  verifySequence {
                      source.findFileText(NEW_TEMPLATE_PATH)
                      source.getIssueTemplateTypes()
                  }
              }
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*NewRequestSpec*'` — падает: `Unresolved reference 'NewRequest'`
- [ ] 3. Минимальный код. `NewRequest.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  import io.github.nakulov.standards.fact.FactSource

  /**
   * Аргументы `task new`: [type] — тип задачи, [title] — заголовок, [bodyPath] — файл тела, абсолютный путь;
   * [blockedBy] — задачи-блокеры, [parent] — родитель подзадачи.
   */
  data class NewRequest(
      val type: String,
      val title: String,
      val bodyPath: String,
      val blockedBy: List<Int>,
      val parent: Int? = null,
  ) {

      /** Шаблон типа — путь от корня репозитория. */
      val templatePath: String
          get() = "${IssueTemplate.FOLDER}/$type.md"
  }

  /** Факты решения [decideNew]. Шаблона типа нет — вместо тела читается список типов: решение откажет. */
  fun NewRequest.collectNewFacts(source: FactSource): NewFacts {
      val template = source.findFileText(templatePath)
          ?: return NewFacts(templateTypes = source.getIssueTemplateTypes())
      return NewFacts(template = template, body = source.findFileText(bodyPath))
  }
  ```
  `NewFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  /**
   * Факты `task new`: [template] — текст шаблона типа, `null` — шаблона нет; [templateTypes] — типы проекта, только
   * без шаблона; [body] — текст файла тела, `null` — файла нет.
   */
  data class NewFacts(
      val templateTypes: List<String> = emptyList(),
      val template: String? = null,
      val body: String? = null,
  )
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*NewRequestSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 10: решение
- Изменить: `<core>/task/newtask/NewFacts.kt` — `decideNew`
- Создать: `<coreTest>/task/newtask/NewFactsSpec.kt`, `NewFactsSpecData.kt`

- [ ] 1. Падающий тест. `NewFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitHubAction

  const val NEW_PARENT = 14
  const val NEW_BLOCKER = 13
  const val NEW_UNKNOWN_TYPE_REFUSAL = "нет шаблона .github/ISSUE_TEMPLATE/task.md — типы: bug, epic"
  const val NEW_NO_TYPES_REFUSAL = "нет шаблона .github/ISSUE_TEMPLATE/task.md — типы: нет шаблонов"
  const val NEW_NO_LABEL_REFUSAL = "в заголовке .github/ISSUE_TEMPLATE/task.md нет метки типа — нужна строка " +
      "labels: [type:…]"
  const val NEW_NO_BODY_REFUSAL = "нет файла /work/body.md — сначала запишите тело задачи по шаблону"

  fun makeLinkedNewRequest(): NewRequest {
      return NewRequest(
          type = NEW_TYPE,
          title = NEW_TITLE,
          bodyPath = NEW_BODY_PATH,
          blockedBy = listOf(element = NEW_BLOCKER),
          parent = NEW_PARENT,
      )
  }

  fun makeNoTypesNewFacts(): NewFacts {
      return NewFacts()
  }

  fun makeNoLabelNewFacts(): NewFacts {
      return NewFacts(template = FOREIGN_LABEL_TEMPLATE_TEXT, body = NEW_BODY)
  }

  fun makeNoBodyNewFacts(): NewFacts {
      return NewFacts(template = TASK_TEMPLATE_TEXT)
  }

  fun makeNewDecision(): Decision {
      val create = GitHubAction.CreateTask(
          label = TASK_LABEL,
          title = NEW_TITLE,
          body = NEW_BODY,
          blockedBy = emptyList(),
      )
      return Decision.Proceed(actions = listOf(element = create))
  }

  fun makeLinkedNewDecision(): Decision {
      val create = GitHubAction.CreateTask(
          label = TASK_LABEL,
          title = NEW_TITLE,
          body = NEW_BODY,
          blockedBy = listOf(element = NEW_BLOCKER),
          parent = NEW_PARENT,
      )
      return Decision.Proceed(actions = listOf(element = create))
  }

  fun makeNewRefusal(text: String): Decision {
      return Decision.Refused(text = text)
  }
  ```
  `NewFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class NewFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "new: ${case.arg1}" },
          case(
              arg1 = "задача без связей",
              arg2 = makeCollectedNewFacts(),
              arg3 = makeNewRequest(),
              arg4 = makeNewDecision(),
          ),
          case(
              arg1 = "подзадача с блокером",
              arg2 = makeCollectedNewFacts(),
              arg3 = makeLinkedNewRequest(),
              arg4 = makeLinkedNewDecision(),
          ),
          case(
              arg1 = "нет шаблона типа",
              arg2 = makeNoTemplateNewFacts(),
              arg3 = makeNewRequest(),
              arg4 = makeNewRefusal(NEW_UNKNOWN_TYPE_REFUSAL),
          ),
          case(
              arg1 = "шаблонов нет совсем",
              arg2 = makeNoTypesNewFacts(),
              arg3 = makeNewRequest(),
              arg4 = makeNewRefusal(NEW_NO_TYPES_REFUSAL),
          ),
          case(
              arg1 = "шаблон без метки типа",
              arg2 = makeNoLabelNewFacts(),
              arg3 = makeNewRequest(),
              arg4 = makeNewRefusal(NEW_NO_LABEL_REFUSAL),
          ),
          case(
              arg1 = "нет файла тела",
              arg2 = makeNoBodyNewFacts(),
              arg3 = makeNewRequest(),
              arg4 = makeNewRefusal(NEW_NO_BODY_REFUSAL),
          ),
      ) { _, facts, request, expected ->
          shouldReturnTest(expected) {
              facts.decideNew(request)
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*NewFactsSpec*'` — падает: `Unresolved reference 'decideNew'`
- [ ] 3. Минимальный код. `NewFacts.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.newtask

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.rules.Rules

  private const val NO_TEMPLATES = "нет шаблонов"
  private const val NO_LABEL = "нет метки типа — нужна строка labels: [type:…]"
  private const val NO_BODY_HINT = "сначала запишите тело задачи по шаблону"

  /**
   * Факты `task new`: [template] — текст шаблона типа, `null` — шаблона нет; [templateTypes] — типы проекта, только
   * без шаблона; [body] — текст файла тела, `null` — файла нет.
   */
  data class NewFacts(
      val templateTypes: List<String> = emptyList(),
      val template: String? = null,
      val body: String? = null,
  )

  /** Решение `task new`: создать задачу с меткой типа. Отказ: нет шаблона типа, в нём нет метки типа, нет файла тела. */
  fun NewFacts.decideNew(request: NewRequest): Decision {
      val refusal = Rules.findFirstRefusal(
          { findUnknownTypeRefusal(request) },
          { findMissingLabelRefusal(request) },
          { findMissingBodyRefusal(request) },
      )
      if (refusal != null) return refusal
      // Отказы вернулись выше: шаблон, метка типа и тело здесь есть.
      val create = GitHubAction.CreateTask(
          label = checkNotNull(IssueTemplate.findTypeLabel(checkNotNull(template))),
          title = request.title,
          body = checkNotNull(body),
          blockedBy = request.blockedBy,
          parent = request.parent,
      )
      return Decision.Proceed(actions = listOf(element = create))
  }

  private fun NewFacts.findUnknownTypeRefusal(request: NewRequest): Decision.Refused? {
      if (template != null) return null
      val known = templateTypes.joinToString()
          .ifEmpty { NO_TEMPLATES }
      return Decision.Refused(text = "нет шаблона ${request.templatePath} — типы: $known")
  }

  private fun NewFacts.findMissingLabelRefusal(request: NewRequest): Decision.Refused? {
      val text = template ?: return null
      if (IssueTemplate.findTypeLabel(text) != null) return null
      return Decision.Refused(text = "в заголовке ${request.templatePath} $NO_LABEL")
  }

  private fun NewFacts.findMissingBodyRefusal(request: NewRequest): Decision.Refused? {
      if (body != null) return null
      return Decision.Refused(text = "нет файла ${request.bodyPath} — $NO_BODY_HINT")
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*NewFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Тексты отказов совпадают с таблицей `docs/commands/new.md`
- [ ] Полный набор: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 8: `task new` работает по схеме ядра
**Объём:** Clikt-команда со спекой, граф, бейзлайны, удаление старой; ≈ 10 файлов

### Задача 11: Clikt-команда вместо старой
- Создать: `<app>/task/cli/NewCommand.kt`; `<appTest>/task/cli/NewCommandSpec.kt`, `NewCommandSpecData.kt`
- Изменить: `<app>/task/graph/CliModule.kt`, `ToolCommandModule.kt`, `LegacyCliModule.kt`; `<appTest>/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt`; бейзлайны
- Удалить: `<scripts>/task/command/NewCommand.kt`; `<scriptsTest>/task/command/NewCommandSpec.kt`, `NewCommandSpecData.kt`

- [ ] 1. Падающий тест. `NewCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.action.GitHubAction

  const val NEW_COMMAND_TYPE = "task"
  const val NEW_COMMAND_TITLE_OPTION = "--title"
  const val NEW_COMMAND_BODY_OPTION = "--body-file"
  const val NEW_COMMAND_PARENT_OPTION = "--parent"
  const val NEW_COMMAND_BLOCKED_OPTION = "--blocked-by"
  const val NEW_COMMAND_LABEL = "type:task"
  const val NEW_COMMAND_TITLE = "Новая задача"
  const val NEW_COMMAND_BODY_PATH = "/work/body.md"
  const val NEW_COMMAND_RELATIVE_BODY = "body.md"
  const val NEW_COMMAND_BODY = "## Проблема\n"
  const val NEW_COMMAND_TEMPLATE_PATH = ".github/ISSUE_TEMPLATE/task.md"
  const val NEW_COMMAND_TEMPLATE = "---\nlabels: [$NEW_COMMAND_LABEL]\n---\n"
  const val NEW_COMMAND_REPORT = "задача создана: $NEW_COMMAND_LABEL"
  const val NEW_COMMAND_LINKED_REPORT = "задача создана: $NEW_COMMAND_LABEL, подзадача #14"
  const val NEW_COMMAND_RESULT = "#40 создана → Backlog"
  const val NEW_COMMAND_PARENT = 14
  const val NEW_COMMAND_FIRST_BLOCKER = 13
  const val NEW_COMMAND_SECOND_BLOCKER = 8

  fun makeNewCommandArgs(): List<String> {
      return listOf(
          NEW_COMMAND_TYPE,
          NEW_COMMAND_TITLE_OPTION,
          NEW_COMMAND_TITLE,
          NEW_COMMAND_BODY_OPTION,
          NEW_COMMAND_BODY_PATH,
      )
  }

  // Связи с решёткой и без; файл тела от папки -C (COMMAND_DIRECTORY).
  fun makeLinkedNewCommandArgs(): List<String> {
      return listOf(
          NEW_COMMAND_TYPE,
          NEW_COMMAND_TITLE_OPTION,
          NEW_COMMAND_TITLE,
          NEW_COMMAND_BODY_OPTION,
          NEW_COMMAND_RELATIVE_BODY,
          NEW_COMMAND_PARENT_OPTION,
          "#14",
          NEW_COMMAND_BLOCKED_OPTION,
          "#13, 8",
      )
  }

  fun makeNewCommandAction(): GitHubAction.CreateTask {
      return GitHubAction.CreateTask(
          label = NEW_COMMAND_LABEL,
          title = NEW_COMMAND_TITLE,
          body = NEW_COMMAND_BODY,
          blockedBy = emptyList(),
      )
  }

  fun makeLinkedNewCommandAction(): GitHubAction.CreateTask {
      return GitHubAction.CreateTask(
          label = NEW_COMMAND_LABEL,
          title = NEW_COMMAND_TITLE,
          body = NEW_COMMAND_BODY,
          blockedBy = listOf(NEW_COMMAND_FIRST_BLOCKER, NEW_COMMAND_SECOND_BLOCKER),
          parent = NEW_COMMAND_PARENT,
      )
  }

  fun makeNoNewCommandArgs(): List<String> {
      return emptyList()
  }

  fun makeUntitledNewCommandArgs(): List<String> {
      return listOf(
          NEW_COMMAND_TYPE,
          NEW_COMMAND_BODY_OPTION,
          NEW_COMMAND_BODY_PATH,
      )
  }

  fun makeNoBodyNewCommandArgs(): List<String> {
      return listOf(
          NEW_COMMAND_TYPE,
          NEW_COMMAND_TITLE_OPTION,
          NEW_COMMAND_TITLE,
      )
  }

  fun makeWordParentNewCommandArgs(): List<String> {
      return listOf(
          NEW_COMMAND_TYPE,
          NEW_COMMAND_TITLE_OPTION,
          NEW_COMMAND_TITLE,
          NEW_COMMAND_BODY_OPTION,
          NEW_COMMAND_BODY_PATH,
          NEW_COMMAND_PARENT_OPTION,
          "abc",
      )
  }

  fun makeWordBlockerNewCommandArgs(): List<String> {
      return listOf(
          NEW_COMMAND_TYPE,
          NEW_COMMAND_TITLE_OPTION,
          NEW_COMMAND_TITLE,
          NEW_COMMAND_BODY_OPTION,
          NEW_COMMAND_BODY_PATH,
          NEW_COMMAND_BLOCKED_OPTION,
          "13,x",
      )
  }
  ```
  `NewCommandSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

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
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class NewCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      val source = mockk<FactSource> {
          every { findFileText(NEW_COMMAND_TEMPLATE_PATH) } returns NEW_COMMAND_TEMPLATE
          every { findFileText(NEW_COMMAND_BODY_PATH) } returns NEW_COMMAND_BODY
      }
      val executor = mockk<ActionExecutor> {
          every { perform(any()) } returns NEW_COMMAND_RESULT
      }
      val console = mockk<Console>(relaxUnitFun = true)
      val workspace = mockk<WorkspaceComponent> {
          every { getFactSource() } returns source
          every { getActionExecutor() } returns executor
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val command = NewCommand(component, console)
      command.context { obj = directory }

      withGivens(
          nameFn = { case -> "новая задача: ${case.arg1}" },
          case(
              arg1 = makeNewCommandArgs(),
              arg2 = makeNewCommandAction(),
              arg3 = NEW_COMMAND_REPORT,
          ),
          case(
              arg1 = makeLinkedNewCommandArgs(),
              arg2 = makeLinkedNewCommandAction(),
              arg3 = NEW_COMMAND_LINKED_REPORT,
          ),
      ) { args, action, report ->
          `when` {
              command.parse(args)
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.findFileText(NEW_COMMAND_TEMPLATE_PATH)
                      source.findFileText(NEW_COMMAND_BODY_PATH)
                      workspace.getActionExecutor()
                      executor.perform(action)
                      console.line(report)
                      console.line(NEW_COMMAND_RESULT)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы new: ${case.arg1}" },
          case(arg1 = makeNoNewCommandArgs()),
          case(arg1 = makeUntitledNewCommandArgs()),
          case(arg1 = makeNoBodyNewCommandArgs()),
          case(arg1 = makeWordParentNewCommandArgs()),
          case(arg1 = makeWordBlockerNewCommandArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :app:test --tests '*NewCommandSpec*'` — падает: `Unresolved reference 'NewCommand'`
- [ ] 3. Минимальный код. `NewCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.arguments.argument
  import com.github.ajalt.clikt.parameters.options.convert
  import com.github.ajalt.clikt.parameters.options.default
  import com.github.ajalt.clikt.parameters.options.option
  import com.github.ajalt.clikt.parameters.options.required
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.newtask.NewRequest
  import io.github.nakulov.standards.task.newtask.collectNewFacts
  import io.github.nakulov.standards.task.newtask.decideNew
  import java.nio.file.Path

  private const val NEW_HELP = "<тип> --title «…» --body-file <файл> [--parent N] [--blocked-by N,N] — " +
      "задача по шаблону типа в Backlog"
  private const val NOT_NUMBER = "не номер задачи"
  private const val NUMBER_SIGN = "#"
  private const val SEPARATOR = ","

  /**
   * `new <тип> --title «…» --body-file <файл> [--parent N] [--blocked-by N,N]`: задача по шаблону типа в Backlog.
   * Файл тела — от папки `-C`. Неверные аргументы — ошибка Clikt (код 2); решение — в ядре, выполнение —
   * [runDecision].
   */
  class NewCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "new") {

      private val directory: Path by requireObject()
      private val type: String by argument(name = "<тип>")
      private val title: String by option(
          "--title",
          metavar = "«…»",
          help = "заголовок задачи",
      ).required()
      private val bodyFile: String by option(
          "--body-file",
          metavar = "<файл>",
          help = "тело задачи по шаблону типа",
      ).required()
      private val parent: Int? by option(
          "--parent",
          metavar = "N",
          help = "подзадача #N",
      ).convert { value -> parseNumber(value) ?: fail(message = "«$value» — $NOT_NUMBER") }
      private val blockedBy: List<Int> by option(
          "--blocked-by",
          metavar = "N,N",
          help = "задачи-блокеры через запятую",
      ).convert { value ->
          value.split(SEPARATOR)
              .map { part -> parseNumber(part) ?: fail(message = "«$part» — $NOT_NUMBER") }
      }
          .default(value = emptyList())

      override fun help(context: Context): String {
          return NEW_HELP
      }

      override fun run() {
          val bodyPath = directory.resolve(bodyFile)
              .toString()
          val request = NewRequest(
              type = type,
              title = title,
              bodyPath = bodyPath,
              blockedBy = blockedBy,
              parent = parent,
          )
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = request.collectNewFacts(workspace.getFactSource())
              .decideNew(request)
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }

      // «#13» и «13» — один номер.
      private fun parseNumber(value: String): Int? {
          return value.trim()
              .removePrefix(NUMBER_SIGN)
              .toIntOrNull()
      }
  }
  ```
  `CliModule.kt` — импорт `io.github.nakulov.standards.task.cli.NewCommand` и после `provideGroomed`:
  ```kotlin
      @Provides
      @IntoSet
      fun provideNew(component: TaskComponent, console: Console): CoreCliktCommand {
          return NewCommand(component, console)
      }
  ```
  `ToolCommandModule.kt` — удалить метод `provideNew` и импорты `...task.board.Board`, `...task.command.NewCommand`, `...task.git.Git`, `...task.github.Issues`; KDoc стало «Прежние служебные команды — вехи, обновление — по имени в рабочем графе.».
  `LegacyCliModule.kt` — удалить из `LEGACY_USAGES` пару с ключом `"new"` (обе строки).
  `WorkspaceComponentSpec.kt` — удалить `case(arg1 = NEW_COMMAND),`. `WorkspaceComponentSpecData.kt` — удалить `const val NEW_COMMAND = "new"` и `NEW_COMMAND,` из `makeLegacyCommandNames`.
  Удалить три старых файла; из обоих бейзлайнов удалить все строки `<ID>` с `NewCommand`.
- [ ] 4. Запустить `./gradlew :app:test --tests '*NewCommandSpec*' --tests '*TaskComponentSpec*' --tests '*WorkspaceComponentSpec*'` — `BUILD SUCCESSFUL`; `grep -c NewCommand scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — по `0`
- [ ] 5. Запустить `./gradlew :app:check :scripts:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] `TASK_HELP` не менялся, `TaskComponentSpec` зелёный
- [ ] `./gradlew :app:installDist`, затем `task new --help` показывает пять аргументов команды
- [ ] Критерии цели из «Обзора» — по пунктам
- [ ] Полный набор: `./gradlew build` — `BUILD SUCCESSFUL`

## Открыто
- Порог `:scripts` (97) на черновом удалении проходит; всё же не прошёл в задаче 5, 7 или 11 — остановиться, порог не снижать — решает пользователь — до коммита задачи
- Поднять ли порог `:app` (74) по новому замеру — решает пользователь — после PR 8

## После завершения
- Ручная проверка на тестовой ветке: `task commit --message-file <файл>` — «коммит: <первая строка>», в коммите файлы из «Файлов» и изменённый план.
- Ручная проверка: `task new task --title «Проверка» --body-file <файл> --parent <N> --blocked-by <N>` — «задача создана: type:task, подзадача #<N>» и «#<M> создана → Backlog», задача на доске в Backlog со связями.
