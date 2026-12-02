# Факты и действия

**Цель:** реализовать в `:adapters` порты ядра `FactSource` и `ActionExecutor` (с обработчиком `MoveCard`), а в `:core` заменить `BranchFacts.isDiverged`/`isMerged` на `sync: Sync?`.
**Архитектура:** факты git (рабочая папка, ветка) собирает `GitFacts` из шести адаптеров git; `AdapterFactSource` реализует `FactSource`: git — через `GitFacts`, задачу и PR — из `Issues`, `PullRequests`, `Board`. `AdapterActionExecutor` реализует `ActionExecutor`: `when` по `sealed interface Action`, печать через `Console`. Ошибки адаптеров идут дальше без обёртки.
**Стек:** Kotlin, Kotest + KotestKit, mockk, detekt, Kover.

---

## Ограничения
- Не трогать: `scripts/app/` и команды `scripts/src/.../task/command/*` (`StartCommand`, `PlanCommand`) — подключение и переход команд на ядро — #164.
- Без аннотаций Dagger: обычные конструкторы; `@Inject`, `@Binds`, `@Component` — #164 (груминг #186 п. 5, решение #162).
- Новых типов `Action`, кроме `MoveCard`, нет — тип пишется в PR решения, которое его создаёт (#164, #165; `Action.kt:7`).
- Пороги покрытия не снижаются: `:adapters` — 99, `:core` — 100 (`scripts/ARCHITECTURE.md`, KT-TEST-7).
- Типы `TaskFacts`, `Workspace`, `PullRequestFacts` не меняются (груминг #186 п. 3).
- Подавлять detekt нельзя (KT-DOC-7): `LongParameterList` (порог конструктора — 7 по умолчанию, в конфигах проекта не переопределён) решается выделением `GitFacts`.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: сборщик фактов `AdapterFactSource` (+ `GitFacts`) и исполнитель `AdapterActionExecutor` с обработчиком `MoveCard`; в `:core` — перечисление `Sync` вместо `BranchFacts.isDiverged`, поле `BranchFacts.isMerged` убрано.
- Какую проблему решает, что даёт: ядро (#163, #201) решает по фактам и возвращает действия, но факты никто не собирает и действия никто не выполняет — без этого #164 и #165 не переходят на схему ядра.
- Как встраивается: адаптеры → куски фактов → решение `:core` → `Action` → исполнитель → адаптеры; подключение Dagger и вызов из команд — #164.
- Критерии цели:
  - `AdapterFactSource` реализует `FactSource`: `getWorkspace`, `getTask`, `getBranch`, `findPullRequest` — каждое поле из своего адаптера;
  - `BranchFacts.sync`: `SAME`/`AHEAD`/`BEHIND`/`DIVERGED` по двум `isAncestor`; `null` без локальной или без удалённой копии — без вызова `isAncestor`; `git fetch` — до чтения веток;
  - статус на доске не по стандарту или не задан → `TaskError.Failure` «на доске у #N статус «X» — статусы по стандарту: …»; `Refusal` из `Board.item` и `Failure` из `gh` идут дальше без обёртки;
  - `AdapterActionExecutor`: `MoveCard` → `nodeId` → `item` → `move` → `report()`; `isDryRun` — только `describe()`, ноль вызовов адаптеров; сбой — остановка на первом, `report()` выполненных напечатан, ошибка наружу тем же объектом; пустой список — ничего;
  - `Rules.findDivergedRefusal` отказывает только при `sync == DIVERGED`;
  - `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`.

## Контекст
- Задействованные файлы:
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/BranchFacts.kt` — кусок фактов ветки, сейчас `isMerged`, `isDiverged`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt` — порт сбора фактов;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/ActionExecutor.kt`, `Action.kt` — порт исполнителя и `MoveCard` с `describe()`/`report()`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt:42` — `findDivergedRefusal`;
  - `scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpec.kt:73`, `RulesSpecData.kt:60` — случаи расхождения;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/` — `GitRepository`, `GitCommits.changedPaths()`, `GitWorktrees.worktrees()/openedAt()`, `GitRemote.fetch()`, `GitBranches.hasLocalBranch()/hasRemoteBranch()`, `GitBranchBase.base()/isAncestor()`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/Issues.kt:17` (`info`), `:64` (`nodeId`), `:78` (`pullRequest`); `PullRequests.kt:40` (`link`);
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board/Board.kt:37` (`STATUSES`), `:41` (`item`, `Refusal`), `:87` (`move`);
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/cli/Console.kt:8` — `line(text)`.
- Паттерны: адаптер — класс с зависимостями в конструкторе; спека — `BehaviorSpec` + `mockk`, данные в `*SpecData` (`GitBranchesSpec.kt:15`); исключение + проверка вызовов — `shouldThrow` в `when`, проверки в `then` (`GitHubSpec.kt:54`); положение ветки — два `isAncestor` с `origin/<имя>` (`StartCommand.kt:223`); `Closes` — `link(head).startsWith("Closes")` (`PrCommand.kt:68`).
- Зависимости: новых нет — `:adapters` уже зависит от `:core`.

## Структура файлов
Отвечает за положение ветки (`:core`):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/Sync.kt` — положение локальной ветки относительно origin
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/BranchFacts.kt:7` — `isMerged`, `isDiverged` → `sync: Sync? = null`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt:43` — отказ по `sync == Sync.DIVERGED`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpec.kt:73`, `RulesSpecData.kt:60` — случаи по `Sync` и `null`

Отвечает за факты git (`:adapters`, пакет `task.fact`):
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt` — `Workspace` и `BranchFacts` из адаптеров git; вход: `getWorkspace(): Workspace`, `getBranch(name: String): BranchFacts`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt`, `GitFactsSpecData.kt` — поля, `Sync` по `isAncestor`, порядок `fetch`

Отвечает за сбор фактов для решений (`:adapters`, пакет `task.fact`):
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt` — реализация `FactSource`; вход: `AdapterFactSource(git: GitFacts, issues: Issues, pullRequests: PullRequests, board: Board)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt`, `AdapterFactSourceSpecData.kt` — задача, статус, PR, ошибки насквозь

Отвечает за выполнение действий (`:adapters`, пакет `task.action`):
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt` — реализация `ActionExecutor`; вход: `AdapterActionExecutor(issues: Issues, board: Board, console: Console)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt` — `MoveCard`, `--dry-run`, сбой, пустой список

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — каркас исполнителя с одним обработчиком `MoveCard`, `Sync` вместо флага расхождения, ошибки адаптеров насквозь (груминг #186 пп. 1–5).
- Решения:
  - `GitFacts` — отдельный класс фактов git (изменено при плане): `AdapterFactSource` с девятью адаптерами нарушает detekt `LongParameterList` (порог 7), подавление запрещено KT-DOC-7; граница по источнику — git против `gh`;
  - имена реализаций — `AdapterFactSource`, `AdapterActionExecutor`: реализация порта ядра через адаптеры; пакеты `task.fact`, `task.action` — как остальные пакеты `:adapters` (`task.git`, `task.github`);
  - `Workspace.isClean` = `changes.isEmpty()`: один `git status` вместо двух, расхождение двух полей невозможно;
  - `isAncestor` — по именам `<имя>` и `origin/<имя>`, как `StartCommand.kt:223`;
  - статус — `Status.entries` по `title`, текст ошибки — как у `Board.move` (`Board.kt:88`), список статусов — `Board.STATUSES`;
  - исполнитель печатает только `describe()`/`report()` через `Console.line`, без заголовка (п. 4).
- Как вписывается в систему: реализации лежат в `:adapters`, до #164 не вызываются — как ядро после #163.
- Обратная совместимость: не нужна — `BranchFacts` читают только `Rules` и `RulesSpec*` (`grep` по `scripts/`), команды на ядро ещё не перешли.
- Запасной: факты по кускам — `WorkspaceFacts`, `BranchFacts`-читатель, `TaskFacts`-читатель, `PullRequestFacts`-читатель за фасадом — переходим, если `GitFacts` или `AdapterFactSource` упрётся в `LargeClass`/`LongParameterList` при росте в #164.
- Отклонено:
  - все ≈ 25 типов `Action` и обработчиков заранее — противоречит #163, поля угадываются без решений, мёртвый код под порогом 99 (п. 1);
  - порт как есть, `isDiverged` = «ни одна не предок» — #164 вернётся в `BranchFacts` и `getBranch` (п. 2);
  - `isMerged` ветки = слит PR ветки — дубль `findPullRequest`, `BranchFacts` зависит от GitHub (п. 2);
  - `status: Status?` / `BoardPlacement` и правило `findBoardRefusal` — каждое решение должно не забыть правило, «поля-`null`» отклонены в #107 и #163 (п. 3);
  - `NONE`, `LOCAL_ONLY`, `REMOTE_ONLY` в `Sync` — смешивает «где есть» и «как соотносятся» (п. 3);
  - заголовок «план (--dry-run):» и «план пуст» — свой текст исполнителя, двойное сообщение рядом с `notes` (п. 4);
  - `@Inject` на два новых класса сейчас — без `@Inject` на остальных адаптерах Dagger не соберёт (п. 5);
  - `@Suppress("LongParameterList")` на `AdapterFactSource` — нарушение исправимо по смыслу кода (KT-DOC-7);
  - один PR на 14 файлов, три блока в лимите — решение пользователя на плане: два блока.

## Технические детали
- Структуры данных и изменения: `enum class Sync { SAME, AHEAD, BEHIND, DIVERGED }`; `BranchFacts(name, hasLocal, hasRemote, sync: Sync? = null, base: String? = null, openedAt: String? = null)`.
- Параметры и форматы:
  - `Sync` по двум вызовам: `isAncestor(origin/<имя>, <имя>)` — origin позади или равна, `isAncestor(<имя>, origin/<имя>)` — локальная позади или равна; оба — `SAME`, только первый — `AHEAD`, только второй — `BEHIND`, ни одного — `DIVERGED`;
  - `isEpic` — метка `type:epic` (`IssueInfo.type`); `isClosingIssue` — `PullRequests.link(head)` начинается с `Closes`.
- Поток обработки:
  - `getBranch`: `fetch` → `hasLocalBranch` → `hasRemoteBranch` → (обе есть) два `isAncestor` → `base` → `openedAt`;
  - `getTask`: `info` → `nodeId` → `Board.item` → статус по `title`;
  - `execute`: по порядку; `isDryRun` — `describe()` каждого; иначе обработчик → `report()`; исключение обработчика прерывает цикл.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: факты для решений команд
  - [x] Задача 1: положение ветки `Sync` в `:core`
  - [x] Задача 2: факты git — `GitFacts`
  - [x] Задача 3: сборщик фактов — `AdapterFactSource`
  - [x] Приёмка
- PR 2: выполнение действий решения
  - [ ] Задача 4: исполнитель — `AdapterActionExecutor` с `MoveCard`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручной проверки нет: реализации не вызываются до #164 — проверка вживую там, при подключении к командам.

## PR 1: факты для решений команд
**Объём:** `:core` — `Sync.kt`, `BranchFacts.kt`, `Rules.kt`, `RulesSpec.kt`, `RulesSpecData.kt`; `:adapters` — `GitFacts.kt`, `GitFactsSpec.kt`, `GitFactsSpecData.kt`, `AdapterFactSource.kt`, `AdapterFactSourceSpec.kt`, `AdapterFactSourceSpecData.kt`; ≈ 11 файлов (лимит 10 превышен на 1 — согласовано с пользователем)

### Задача 1: положение ветки `Sync` в `:core`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/Sync.kt` — положение локальной ветки относительно origin
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/BranchFacts.kt:7` — `sync` вместо `isMerged`, `isDiverged`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt:43` — отказ по `DIVERGED`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpec.kt:73`, `RulesSpecData.kt:60-86` — случаи по `Sync` и `null`

- [x] 1. Падающий тест: отказ только при `DIVERGED`; `SAME`, `AHEAD`, `BEHIND` и `null` — не отказ.
  `RulesSpecData.kt` — добавить импорт `io.github.nakulov.standards.fact.Sync` (по алфавиту, после `PullRequestFacts`), заменить `makeDivergedBranch`, `makeSyncedBranch` и приватный `makeBranch(isDiverged)` (строки 60–66 и 76–86) на:
  ```kotlin
  fun makeBranch(sync: Sync): BranchFacts {
      return BranchFacts(
          name = BRANCH,
          hasLocal = true,
          hasRemote = true,
          sync = sync,
          base = DEV,
          openedAt = ROOT,
      )
  }

  fun makeRemoteOnlyBranch(): BranchFacts {
      return BranchFacts(
          name = BRANCH,
          hasLocal = false,
          hasRemote = true,
          base = DEV,
      )
  }
  ```
  `RulesSpec.kt` — добавить импорт `io.github.nakulov.standards.fact.Sync` (после `io.github.nakulov.standards.action.Decision`), заменить `withGivens` строк 73–86 на:
  ```kotlin
      withGivens(
          nameFn = { case -> "положение ветки относительно origin: ${case.arg2.sync}" },
          case(
              arg1 = Decision.Refused(
                  text = "локальная task/163-core-library расходится с origin/task/163-core-library — сведите вручную",
              ),
              arg2 = makeBranch(Sync.DIVERGED),
          ),
          case(arg1 = null, arg2 = makeBranch(Sync.SAME)),
          case(arg1 = null, arg2 = makeBranch(Sync.AHEAD)),
          case(arg1 = null, arg2 = makeBranch(Sync.BEHIND)),
          case(arg1 = null, arg2 = makeRemoteOnlyBranch()),
      ) { expected, branch ->
          shouldReturnTest(expected) {
              Rules.findDivergedRefusal(branch)
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — падает: `Unresolved reference 'Sync'`
- [x] 3. Минимальный код.
  `Sync.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  /**
   * Положение локальной ветки относительно origin: [SAME] — один коммит, [AHEAD] — у локальной есть свои коммиты,
   * [BEHIND] — у origin есть свои, [DIVERGED] — свои у обеих.
   */
  enum class Sync {
      SAME,
      AHEAD,
      BEHIND,
      DIVERGED,
  }
  ```
  `BranchFacts.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.fact

  /**
   * Ветка [name] после `git fetch`: есть ли локальная и в origin; [sync] — положение локальной относительно origin,
   * `null` — сравнивать не с чем: одной из копий нет; [base] — ветка, от которой начата; [openedAt] — папка копии,
   * где ветка открыта.
   */
  data class BranchFacts(
      val name: String,
      val hasLocal: Boolean,
      val hasRemote: Boolean,
      val sync: Sync? = null,
      val base: String? = null,
      val openedAt: String? = null,
  )
  ```
  `Rules.kt` — добавить импорт `io.github.nakulov.standards.fact.Sync` (после `io.github.nakulov.standards.fact.PullRequestFacts`), строку 43 заменить:
  ```kotlin
          if (branch.sync != Sync.DIVERGED) return null
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (покрытие 100)
- [x] 6. Коммит — тест и код вместе: «Положение ветки относительно origin — перечисление Sync»

### Задача 2: факты git — `GitFacts`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt` — `Workspace` и `BranchFacts` из адаптеров git
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt` — поля, `Sync`, порядок вызовов
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpecData.kt` — данные

- [x] 1. Падающий тест: поля `Workspace` из своих адаптеров, чистая и грязная папка; `Sync` — четыре значения по двум `isAncestor`; без локальной или без удалённой — `sync = null` без вызова `isAncestor` (мок без заглушки упадёт на вызове); `fetch` — первым.
  `GitFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.Sync
  import io.github.nakulov.standards.fact.Workspace

  const val ROOT = "/repo"
  const val COMMON_DIR = "/repo/.git"
  const val WORKTREE = "/repo-7-x"
  const val BRANCH = "task/7-x"
  const val ORIGIN_BRANCH = "origin/task/7-x"
  const val BASE_BRANCH = "long/5-big"
  const val CHANGED_FILE = "README.md"

  fun makeWorktreePaths(): List<String> {
      return listOf(ROOT, WORKTREE)
  }

  fun makeChangedPaths(): List<String> {
      return listOf(CHANGED_FILE)
  }

  fun makeCleanWorkspace(): Workspace {
      return makeWorkspace(isClean = true, changes = emptyList())
  }

  fun makeDirtyWorkspace(): Workspace {
      return makeWorkspace(isClean = false, changes = makeChangedPaths())
  }

  fun makeBranch(sync: Sync): BranchFacts {
      return makeBranchCopies(hasLocal = true, hasRemote = true, sync = sync)
  }

  fun makeRemoteOnlyBranch(): BranchFacts {
      return makeBranchCopies(hasLocal = false, hasRemote = true, sync = null)
  }

  fun makeLocalOnlyBranch(): BranchFacts {
      return makeBranchCopies(hasLocal = true, hasRemote = false, sync = null)
  }

  private fun makeWorkspace(isClean: Boolean, changes: List<String>): Workspace {
      return Workspace(
          root = ROOT,
          mainRoot = ROOT,
          commonDir = COMMON_DIR,
          isWorktree = false,
          isClean = isClean,
          changes = changes,
          currentBranch = BRANCH,
          worktrees = makeWorktreePaths(),
      )
  }

  private fun makeBranchCopies(
      hasLocal: Boolean,
      hasRemote: Boolean,
      sync: Sync?,
  ): BranchFacts {
      return BranchFacts(
          name = BRANCH,
          hasLocal = hasLocal,
          hasRemote = hasRemote,
          sync = sync,
          base = BASE_BRANCH,
          openedAt = WORKTREE,
      )
  }
  ```
  `GitFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.fact.Sync
  import io.github.nakulov.standards.task.git.GitBranchBase
  import io.github.nakulov.standards.task.git.GitBranches
  import io.github.nakulov.standards.task.git.GitCommits
  import io.github.nakulov.standards.task.git.GitRemote
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.git.GitWorktrees
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GitFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val repository = mockk<GitRepository> {
          every { root() } returns ROOT
          every { mainRoot() } returns ROOT
          every { commonDir() } returns COMMON_DIR
          every { isWorktree() } returns false
          every { currentBranch() } returns BRANCH
      }
      val commits = mockk<GitCommits>()
      val worktrees = mockk<GitWorktrees> {
          every { worktrees() } returns makeWorktreePaths()
          every { openedAt(BRANCH) } returns WORKTREE
      }
      val remote = mockk<GitRemote> {
          justRun { fetch() }
      }
      val branches = mockk<GitBranches>()
      val branchBase = mockk<GitBranchBase> {
          every { base(BRANCH) } returns BASE_BRANCH
      }
      val git = GitFacts(
          repository = repository,
          commits = commits,
          worktrees = worktrees,
          remote = remote,
          branches = branches,
          branchBase = branchBase,
      )

      withGivens(
          nameFn = { case -> "изменённые файлы: ${case.arg2}" },
          case(arg1 = makeCleanWorkspace(), arg2 = emptyList<String>()),
          case(arg1 = makeDirtyWorkspace(), arg2 = makeChangedPaths()),
      ) { expected, changes ->
          every { commits.changedPaths() } returns changes
          shouldReturnTest(expected) {
              git.getWorkspace()
          }
      }

      withGivens(
          nameFn = { case -> "origin — предок локальной: ${case.arg2}, локальная — предок origin: ${case.arg3}" },
          case(arg1 = makeBranch(Sync.SAME), arg2 = true, arg3 = true),
          case(arg1 = makeBranch(Sync.AHEAD), arg2 = true, arg3 = false),
          case(arg1 = makeBranch(Sync.BEHIND), arg2 = false, arg3 = true),
          case(arg1 = makeBranch(Sync.DIVERGED), arg2 = false, arg3 = false),
      ) { expected, isRemoteAncestor, isLocalAncestor ->
          every { branches.hasLocalBranch(BRANCH) } returns true
          every { branches.hasRemoteBranch(BRANCH) } returns true
          every { branchBase.isAncestor(ancestor = ORIGIN_BRANCH, descendant = BRANCH) } returns isRemoteAncestor
          every { branchBase.isAncestor(ancestor = BRANCH, descendant = ORIGIN_BRANCH) } returns isLocalAncestor
          shouldReturnTest(expected) {
              git.getBranch(BRANCH)
          }
      }

      withGivens(
          nameFn = { case -> "локальная есть: ${case.arg2}, в origin есть: ${case.arg3}" },
          case(arg1 = makeRemoteOnlyBranch(), arg2 = false, arg3 = true),
          case(arg1 = makeLocalOnlyBranch(), arg2 = true, arg3 = false),
      ) { expected, hasLocal, hasRemote ->
          every { branches.hasLocalBranch(BRANCH) } returns hasLocal
          every { branches.hasRemoteBranch(BRANCH) } returns hasRemote
          shouldReturnTest(expected) {
              git.getBranch(BRANCH)
          }
      }

      given(name = "ветка есть локально и в origin") {
          every { branches.hasLocalBranch(BRANCH) } returns true
          every { branches.hasRemoteBranch(BRANCH) } returns true
          every { branchBase.isAncestor(ancestor = ORIGIN_BRANCH, descendant = BRANCH) } returns true
          every { branchBase.isAncestor(ancestor = BRANCH, descendant = ORIGIN_BRANCH) } returns true
          `when` {
              git.getBranch(BRANCH)
              then {
                  verifySequence {
                      remote.fetch()
                      branches.hasLocalBranch(BRANCH)
                      branches.hasRemoteBranch(BRANCH)
                      branchBase.isAncestor(ancestor = ORIGIN_BRANCH, descendant = BRANCH)
                      branchBase.isAncestor(ancestor = BRANCH, descendant = ORIGIN_BRANCH)
                      branchBase.base(BRANCH)
                      worktrees.openedAt(BRANCH)
                  }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — падает: `Unresolved reference 'GitFacts'`
- [x] 3. Минимальный код — `GitFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.Sync
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.task.git.GitBranchBase
  import io.github.nakulov.standards.task.git.GitBranches
  import io.github.nakulov.standards.task.git.GitCommits
  import io.github.nakulov.standards.task.git.GitRemote
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.git.GitWorktrees

  private const val ORIGIN = "origin/"

  /**
   * Факты git для сборщика фактов: рабочая папка и ветка. Отдельно от фактов `gh` — у сборщика иначе девять
   * адаптеров в конструкторе.
   */
  class GitFacts(
      private val repository: GitRepository,
      private val commits: GitCommits,
      private val worktrees: GitWorktrees,
      private val remote: GitRemote,
      private val branches: GitBranches,
      private val branchBase: GitBranchBase,
  ) {

      fun getWorkspace(): Workspace {
          val changes = commits.changedPaths()
          return Workspace(
              root = repository.root(),
              mainRoot = repository.mainRoot(),
              commonDir = repository.commonDir(),
              isWorktree = repository.isWorktree(),
              isClean = changes.isEmpty(),
              changes = changes,
              currentBranch = repository.currentBranch(),
              worktrees = worktrees.worktrees(),
          )
      }

      /** `git fetch` — до чтения веток: положение считается по свежему origin. */
      fun getBranch(name: String): BranchFacts {
          remote.fetch()
          val hasLocal = branches.hasLocalBranch(name)
          val hasRemote = branches.hasRemoteBranch(name)
          val sync = if (hasLocal && hasRemote) findSync(name) else null
          return BranchFacts(
              name = name,
              hasLocal = hasLocal,
              hasRemote = hasRemote,
              sync = sync,
              base = branchBase.base(name),
              openedAt = worktrees.openedAt(name),
          )
      }

      private fun findSync(name: String): Sync {
          val remoteName = "$ORIGIN$name"
          val isRemoteAncestor = branchBase.isAncestor(ancestor = remoteName, descendant = name)
          val isLocalAncestor = branchBase.isAncestor(ancestor = name, descendant = remoteName)
          return when {
              isRemoteAncestor && isLocalAncestor -> Sync.SAME
              isRemoteAncestor -> Sync.AHEAD
              isLocalAncestor -> Sync.BEHIND
              else -> Sync.DIVERGED
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Факты git для сборщика фактов»

### Задача 3: сборщик фактов — `AdapterFactSource`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt` — реализация `FactSource`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — задача, статус, PR, ошибки насквозь
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpecData.kt` — данные; `BRANCH`, `makeCleanWorkspace`, `makeBranch` — из `GitFactsSpecData.kt` (тот же пакет)

- [x] 1. Падающий тест: рабочая папка и ветка — из `GitFacts`; задача — поля из `Issues.info`, `isEpic` по `type:epic`, статус по `title`; статус не по стандарту или пустой → `Failure` с текстом; `Refusal` из `Board.item` и `Failure` из `gh` — насквозь; PR нет → `null`; `isClosingIssue` по `Closes` / `Part of`.
  `AdapterFactSourceSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.board.BoardItem
  import io.github.nakulov.standards.task.github.IssueInfo
  import io.github.nakulov.standards.task.github.PullRequest

  const val ISSUE = 186
  const val BLOCKER = 164
  const val NODE_ID = "I_186"
  const val PULL_REQUEST = 210
  const val IN_PROGRESS = "In progress"
  const val DONE = "Done"
  const val NON_STANDARD_STATUS = "Ready"
  const val STANDARD_STATUSES = "Backlog, Groomed, In progress, In review, Done"
  const val NON_STANDARD_STATUS_MESSAGE = "на доске у #186 статус «Ready» — статусы по стандарту: $STANDARD_STATUSES"
  const val EMPTY_STATUS_MESSAGE = "на доске у #186 статус «» — статусы по стандарту: $STANDARD_STATUSES"
  const val NOT_ON_BOARD_MESSAGE = "#186 не на доске — добавьте её на доску проекта"
  const val GH_FAILURE_MESSAGE = "GraphQL: Could not resolve to an issue or pull request with the number of 186."
  const val CLOSES_LINK = "Closes #186"
  const val PART_OF_LINK = "Part of #186"

  fun makeOpenTaskInfo(): IssueInfo {
      return IssueInfo(
          number = ISSUE,
          open = true,
          type = "type:task",
          openBlockers = listOf(BLOCKER),
      )
  }

  fun makeClosedEpicInfo(): IssueInfo {
      return IssueInfo(
          number = ISSUE,
          open = false,
          type = "type:epic",
          openBlockers = emptyList(),
      )
  }

  fun makeOpenTaskFacts(): TaskFacts {
      return TaskFacts(
          number = ISSUE,
          isOpen = true,
          isEpic = false,
          openBlockers = listOf(BLOCKER),
          status = Status.IN_PROGRESS,
      )
  }

  fun makeClosedEpicFacts(): TaskFacts {
      return TaskFacts(
          number = ISSUE,
          isOpen = false,
          isEpic = true,
          openBlockers = emptyList(),
          status = Status.DONE,
      )
  }

  fun makeBoardItem(status: String): BoardItem {
      return BoardItem(
          id = "PVTI_186",
          projectId = "PVT_10",
          fieldId = "PVTSSF_status",
          status = status,
          options = emptyMap(),
      )
  }

  fun makeMergedPullRequest(): PullRequest {
      return PullRequest(number = PULL_REQUEST, merged = true)
  }

  fun makeOpenPullRequest(): PullRequest {
      return PullRequest(number = PULL_REQUEST, merged = false)
  }

  fun makeClosingPullRequestFacts(): PullRequestFacts {
      return PullRequestFacts(
          number = PULL_REQUEST,
          isMerged = true,
          isClosingIssue = true,
      )
  }

  fun makePartOfPullRequestFacts(): PullRequestFacts {
      return PullRequestFacts(
          number = PULL_REQUEST,
          isMerged = false,
          isClosingIssue = false,
      )
  }
  ```
  `AdapterFactSourceSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.fact.Sync
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.Issues
  import io.github.nakulov.standards.task.github.PullRequests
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
      val issues = mockk<Issues> {
          every { nodeId(ISSUE) } returns NODE_ID
      }
      val pullRequests = mockk<PullRequests>()
      val board = mockk<Board>()
      val source = AdapterFactSource(
          git = git,
          issues = issues,
          pullRequests = pullRequests,
          board = board,
      )

      shouldReturnTest(expected = makeCleanWorkspace()) {
          source.getWorkspace()
      }

      shouldReturnTest(expected = makeBranch(Sync.SAME), input = BRANCH) { name ->
          source.getBranch(name)
      }

      withGivens(
          nameFn = { case -> "задача: ${case.arg2}, статус на доске: ${case.arg3}" },
          case(arg1 = makeOpenTaskFacts(), arg2 = makeOpenTaskInfo(), arg3 = IN_PROGRESS),
          case(arg1 = makeClosedEpicFacts(), arg2 = makeClosedEpicInfo(), arg3 = DONE),
      ) { expected, info, status ->
          every { issues.info(ISSUE) } returns info
          every { board.item(issue = ISSUE, nodeId = NODE_ID) } returns makeBoardItem(status)
          shouldReturnTest(expected) {
              source.getTask(ISSUE)
          }
      }

      withGivens(
          nameFn = { case -> "статус на доске: «${case.arg2}»" },
          case(arg1 = NON_STANDARD_STATUS_MESSAGE, arg2 = NON_STANDARD_STATUS),
          case(arg1 = EMPTY_STATUS_MESSAGE, arg2 = ""),
      ) { message, status ->
          every { issues.info(ISSUE) } returns makeOpenTaskInfo()
          every { board.item(issue = ISSUE, nodeId = NODE_ID) } returns makeBoardItem(status)
          shouldThrowWithMessageTest<TaskError.Failure>(message) {
              source.getTask(ISSUE)
          }
      }

      given(name = "задачи нет на доске") {
          every { issues.info(ISSUE) } returns makeOpenTaskInfo()
          every { board.item(issue = ISSUE, nodeId = NODE_ID) } throws TaskError.Refusal(message = NOT_ON_BOARD_MESSAGE)
          shouldThrowWithMessageTest<TaskError.Refusal>(message = NOT_ON_BOARD_MESSAGE) {
              source.getTask(ISSUE)
          }
      }

      given(name = "gh упал при чтении задачи") {
          every { issues.info(ISSUE) } throws TaskError.Failure(message = GH_FAILURE_MESSAGE)
          shouldThrowWithMessageTest<TaskError.Failure>(message = GH_FAILURE_MESSAGE) {
              source.getTask(ISSUE)
          }
      }

      shouldReturnTest(expected = null, options = TestOptions(name = "у ветки нет PR")) {
          every { issues.pullRequest(BRANCH) } returns null
          source.findPullRequest(BRANCH)
      }

      withGivens(
          nameFn = { case -> "связь в теле PR: «${case.arg2}»" },
          case(arg1 = makeClosingPullRequestFacts(), arg2 = CLOSES_LINK, arg3 = makeMergedPullRequest()),
          case(arg1 = makePartOfPullRequestFacts(), arg2 = PART_OF_LINK, arg3 = makeOpenPullRequest()),
      ) { expected, link, pullRequest ->
          every { issues.pullRequest(BRANCH) } returns pullRequest
          every { pullRequests.link(head = BRANCH) } returns link
          shouldReturnTest(expected) {
              source.findPullRequest(BRANCH)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference 'AdapterFactSource'`
- [x] 3. Минимальный код — `AdapterFactSource.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.Issues
  import io.github.nakulov.standards.task.github.PullRequests

  private const val EPIC = "type:epic"
  private const val CLOSES = "Closes"

  /**
   * Сбор фактов для решений команд: git — через [GitFacts], задача и PR — из `gh` и доски. Ошибки адаптеров идут
   * дальше без обёртки: текст `gh` точнее пересказа.
   */
  class AdapterFactSource(
      private val git: GitFacts,
      private val issues: Issues,
      private val pullRequests: PullRequests,
      private val board: Board,
  ) : FactSource {

      override fun getWorkspace(): Workspace {
          return git.getWorkspace()
      }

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

      override fun getBranch(name: String): BranchFacts {
          return git.getBranch(name)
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
- [x] 4. Запустить `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL` (покрытие ≥ 99)
- [x] 6. Коммит — тест и код вместе: «Сборщик фактов для решений команд»

### Приёмка
- [x] Факты для решений собираются: `FactSource` реализован, `Sync` в `:core` — проверено спеками `RulesSpec`, `GitFactsSpec`, `AdapterFactSourceSpec`
- [x] Крайние случаи: нет локальной / удалённой копии, статус пустой и не по стандарту, задачи нет на доске, `gh` упал, PR нет
- [x] Полный набор тестов зелёный: `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`

## PR 2: выполнение действий решения
**Объём:** `:adapters` — `AdapterActionExecutor.kt`, `AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt`; ≈ 3 файла

### Задача 4: исполнитель — `AdapterActionExecutor` с `MoveCard`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt` — реализация `ActionExecutor`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt` — `MoveCard`, `--dry-run`, сбой, пустой список
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpecData.kt` — данные

- [ ] 1. Падающий тест: `MoveCard` → `nodeId` → `item` → `move` → `report()`; `isDryRun` — только `describe()` каждого, адаптеры не вызываются; второе действие упало — `report()` первого напечатан, ошибка наружу тем же объектом; пустой список — ничего.
  `AdapterActionExecutorSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.board.BoardItem
  import io.github.nakulov.standards.task.cli.TaskError

  const val ISSUE = 186
  const val NEXT_ISSUE = 164
  const val NODE_ID = "I_186"
  const val NEXT_NODE_ID = "I_164"
  const val IN_PROGRESS = "In progress"
  const val DONE = "Done"
  const val MOVED_REPORT = "#186 → In progress"
  const val MOVE_DESCRIPTION = "перевести #186 в «In progress»"
  const val NEXT_MOVE_DESCRIPTION = "перевести #164 в «Done»"
  const val MOVE_FAILURE_MESSAGE = "на доске нет статуса «Done» — статусы по стандарту: Backlog, Groomed"

  fun makeMoveToInProgress(): List<Action> {
      return listOf(Action.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS))
  }

  fun makeTwoMoves(): List<Action> {
      return listOf(
          Action.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS),
          Action.MoveCard(issue = NEXT_ISSUE, status = Status.DONE),
      )
  }

  fun makeItem(): BoardItem {
      return BoardItem(
          id = "PVTI_186",
          projectId = "PVT_10",
          fieldId = "PVTSSF_status",
          status = "Groomed",
          options = mapOf("In progress" to "p1"),
      )
  }

  fun makeNextItem(): BoardItem {
      return BoardItem(
          id = "PVTI_164",
          projectId = "PVT_10",
          fieldId = "PVTSSF_status",
          status = "In review",
          options = emptyMap(),
      )
  }

  fun makeMoveFailure(): TaskError.Failure {
      return TaskError.Failure(message = MOVE_FAILURE_MESSAGE)
  }
  ```
  `AdapterActionExecutorSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.Issues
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

      val issues = mockk<Issues> {
          every { nodeId(ISSUE) } returns NODE_ID
          every { nodeId(NEXT_ISSUE) } returns NEXT_NODE_ID
      }
      val board = mockk<Board> {
          every { item(issue = ISSUE, nodeId = NODE_ID) } returns makeItem()
          every { item(issue = NEXT_ISSUE, nodeId = NEXT_NODE_ID) } returns makeNextItem()
      }
      val console = mockk<Console>(relaxUnitFun = true)
      val executor = AdapterActionExecutor(
          issues,
          board,
          console,
      )

      given(name = "перевод карточки") {
          justRun { board.move(makeItem(), status = IN_PROGRESS) }
          `when` {
              executor.execute(actions = makeMoveToInProgress(), isDryRun = false)
              then {
                  verifySequence {
                      issues.nodeId(ISSUE)
                      board.item(issue = ISSUE, nodeId = NODE_ID)
                      board.move(makeItem(), status = IN_PROGRESS)
                      console.line(MOVED_REPORT)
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
                  confirmVerified(issues, board)
              }
          }
      }

      given(name = "второе действие упало") {
          val failure = makeMoveFailure()
          justRun { board.move(makeItem(), status = IN_PROGRESS) }
          every { board.move(makeNextItem(), status = DONE) } throws failure
          `when` {
              val error = shouldThrow<TaskError.Failure> {
                  executor.execute(actions = makeTwoMoves(), isDryRun = false)
              }
              then {
                  error shouldBeSameInstanceAs failure
                  verifySequence {
                      issues.nodeId(ISSUE)
                      board.item(issue = ISSUE, nodeId = NODE_ID)
                      board.move(makeItem(), status = IN_PROGRESS)
                      console.line(MOVED_REPORT)
                      issues.nodeId(NEXT_ISSUE)
                      board.item(issue = NEXT_ISSUE, nodeId = NEXT_NODE_ID)
                      board.move(makeNextItem(), status = DONE)
                  }
              }
          }
      }

      given(name = "пустой список действий") {
          `when` {
              executor.execute(actions = emptyList(), isDryRun = false)
              then {
                  confirmVerified(issues, board, console)
              }
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*AdapterActionExecutorSpec*'` — падает: `Unresolved reference 'AdapterActionExecutor'`
- [ ] 3. Минимальный код — `AdapterActionExecutor.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.github.Issues

  /**
   * Исполнитель действий решения через адаптеры. Сбой останавливает выполнение на первом действии: ошибка адаптера
   * идёт дальше без обёртки, отката нет — повтор команды заново читает факты. Тип [Action] получает обработчик в PR
   * решения, которое его создаёт.
   */
  class AdapterActionExecutor(
      private val issues: Issues,
      private val board: Board,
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

      private fun perform(action: Action) {
          when (action) {
              is Action.MoveCard -> moveCard(action)
          }
      }

      private fun moveCard(action: Action.MoveCard) {
          val item = board.item(issue = action.issue, nodeId = issues.nodeId(action.issue))
          board.move(item, status = action.status.title)
      }
  }
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*AdapterActionExecutorSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL` (покрытие ≥ 99)
- [ ] 6. Коммит — тест и код вместе: «Исполнитель действий решения»

### Приёмка
- [ ] Действия решения выполняются: `MoveCard` переводит карточку и печатает `report()` — проверено спекой
- [ ] Крайние случаи: `--dry-run` без вызовов адаптеров, сбой второго действия, пустой список
- [ ] Полный набор тестов зелёный: `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам

## Открыто
- нет
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка: нет — реализации не вызываются до #164; проверка вживую — при подключении к командам в #164.
