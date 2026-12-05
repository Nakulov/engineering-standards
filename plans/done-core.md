# Команда done по схеме ядра

**Цель:** `task done` работает по схеме ядра: `DoneRequest.collectDoneFacts` → `decideDone` → `runDecision`; старая `DoneCommand` из `:scripts` удалена.
**Архитектура:** в `:core/task/done/` — запрос без аргументов, факты и решение; новые действия ухода с ветки и удаления — в `BranchAction` с ветками в `BranchActionHandler`; факт long-ветки задачи — метод порта `GitFactSource`; в `:app` Clikt-команда только вызывает ядро и `runDecision`.
**Стек:** Kotlin, Clikt, Dagger 2, Kotest + KotestKit, MockK, detekt, Kover.

---

## Ограничения
- Не трогать: `LegacyCommand`, `LegacyCliModule` кроме строки `done`, старый разбор — их удаляет подзадача «Команды stage и update по схеме ядра, старый разбор удалён».
- Не трогать: методы фасада `Git` (`scripts/src/main/kotlin/io/github/nakulov/standards/task/git/Git.kt`), которые после удаления `DoneCommand` никто не вызывает, — уборка фасада в той же подзадаче.
- Бейзлайн detekt только уменьшается; `@Suppress` не пишется (KT-DOC-7).
- В тестах — только моки своих интерфейсов и Jimfs: без `System.*`, файлов и процессов (эпик #107).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: `task done` по форме команды из груминга #164 — сбор фактов, чистое решение в ядре, действия выполняет `runDecision`.
- Какую проблему решает, что даёт: решение `done` проверяется `shouldReturnTest` без моков `Git`, `Issues`, `Board`; файлы `DoneCommand*` уходят из бейзлайнов `:scripts`; лишний аргумент — ошибка Clikt (код 2).
- Как встраивается: `DoneCommand` в `:app` — в наборе `@IntoSet` вместо `LegacyCommand("done")`; действия — через `AdapterActionExecutor` → `BranchActionHandler` и `GitHubActionHandler`.
- Критерии цели:
  - тест набора команд против `task --help` (`TaskComponentSpec`) зелёный;
  - в бейзлайнах `:scripts` нет записей файлов `done`: `grep -c DoneCommand scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `0` и `0`;
  - статус — `TaskLifecycle.decideOnDone`; «PR не слит», «нет PR», «не ветка задачи» — правила `Rules`; из `task/<N>-final` удаляется и long-ветка;
  - `task done` после слияния PR тестовой задачи работает в основной папке, в копии и из `task/<N>-final` (вручную).

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/DoneCommand.kt` — старая команда: чтение, решение и выполнение в одном `run`.
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycle.kt:105` — `decideOnDone(issue, status, isLastPart)`: строки `done` без отказа.
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt` — `findNotTaskBranchRefusal`, `findUncommittedRefusal`, `findMissingPullRequestRefusal`; «PR не слит» нет.
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/BranchAction.kt` — область действий ветки задачи (114 строк).
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BranchActionHandler.kt` — обработчик области; у него уже есть `GitBranches`, `GitWorktrees`, `GitRemote`.
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitBranches.kt` — `updateDev()`, `detach(ref)`, `deleteBranch(name)`, `longBranch(issue)`.
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitRemote.kt` — `fetch()` (`--prune`), `deleteRemoteBranch(name)`.
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitWorktrees.kt` — `removeWorktree(path)`.
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:41` — `getBranch(name)`: `fetch` внутри.
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt`, `FlowCommandModule.kt:43`, `LegacyCliModule.kt:15` — привязки команд.
- Паттерны: команда `start` (`task/start/StartRequest.kt`, `StartFacts.kt`, `cli/StartCommand.kt`), команда без запроса с полями — `groomed` (`cli/GroomedCommand.kt`); спеки — `StartRequestSpec` (`verifySequence` порта), `StartFactsSpec` (`withGivens` + `shouldReturnTest`), `GroomedCommandSpec` (Clikt-разбор).
- Зависимости: новых нет.

## Структура файлов
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/BranchAction.kt` — действия `UpdateDev`, `DetachCopy`, `DeleteBranch`, `DeleteRemoteBranch`, `RemoveCopy`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/BranchActionSpec.kt`, `BranchActionSpecData.kt` — строки и удаляющие у новых действий
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BranchActionHandler.kt:22` — ветки новых действий
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/BranchActionHandlerSpec.kt`, `BranchActionHandlerSpecData.kt` — вызовы git новых действий
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt` — порт: `findLongBranch(issue: Int): BranchFacts?`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:41` — реализация `findLongBranch`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt`, `GitFactsSpecData.kt` — long-ветка есть и нет
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt:58` — правило `findNotMergedPullRequestRefusal(pullRequest)`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpec.kt` — случаи правила
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/done/DoneFacts.kt` — факты и решение `decideDone()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/done/DoneFactsSpec.kt`, `DoneFactsSpecData.kt` — отказы и действия решения
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/done/DoneRequest.kt` — запрос без аргументов и `collectDoneFacts(source)`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/done/DoneRequestSpec.kt` — какие факты читаются и в каком порядке
- Изменить: `docs/commands/done.md:22`, `:34`, `:35` — доска читается всегда, не только у закрытой задачи
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/DoneCommand.kt` — Clikt-команда `done`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/DoneCommandSpec.kt`, `DoneCommandSpecData.kt` — разбор: без аргументов → ядро, лишний → код 2
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt:31` — `provideDone` `@IntoSet`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/FlowCommandModule.kt:43` — убрать `provideDone`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt:15` — убрать строку `done`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt:37`, `WorkspaceComponentSpecData.kt:9`, `:35` — `done` больше не прежняя команда
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/DoneCommand.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/DoneCommandSpec.kt`, `DoneCommandSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи `DoneCommand*` уходят

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: форма команды из груминга #164 (решение 1 задачи #207) — по образцу `start`. Подходы: из груминга — «форма команды в ядре», этап подходов пропущен.
- Решения:
  - `DoneRequest` — `data object`: аргументов нет, ветка задачи — из `Workspace.currentBranch`; форма `<Команда>Request` + `collect<Команда>Facts` сохраняется.
  - Факты: не ветка задачи — только `workspace`, решение откажет; long-ветка читается только из `task/<N>-final`, копия — только при запуске из копии (`workspace.isWorktree`).
  - `getTask` читается у любой ветки задачи — доска теперь читается и у открытой задачи (PR с `Part of`): задача по процессу всегда на доске, а условное чтение потребовало бы второго порта задачи. Изменение поведения согласовано с пользователем при ревью плана (2026-12-05). `docs/commands/done.md` меняется в PR 3 — вместе с решением, которое это вводит; до PR 4 команда старая, но всё лежит в long-ветке и в `dev` уходит одним итоговым PR.
  - Свежий `origin/dev`: `fetch` — в обработчике `UpdateDev` и `DetachCopy` (раньше — в начале команды): действие «до свежего `origin/dev`» само получает свежий `origin`; long-ветку `getBranch` читает после своего `fetch`.
  - Удаление long-ветки в `origin` — `BranchAction.DeleteRemoteBranch` (`git push --delete`, как старая команда).
  - Своя копия — сравнение строк `WorktreeCopy.path` и `Workspace.root`: оба пути — из git (`copyPath` от `mainRoot`), так же сравнивает `StartBranchDecision.kt:146`; старая команда сравнивала `canonicalPath`.
  - Константа `FINAL_SLUG = "final"` в `DoneRequest.kt` повторяет `FinalCommand.SLUG` из `:scripts`: ядро не видит `:scripts`; повтор уходит с переводом `final`.
  - `checkNotNull(task)` и `as Decision.Proceed` после отказов — по образцу `StartFacts.kt:50`: отказ «не ветка задачи» и отсутствие отказа в таблице `done` проверены выше.
  - Вывод меняется: заметки печатаются до действий (`runDecision`), удаление long-ветки — две строки отчёта (локально и в `origin`) вместо одной.
- Как вписывается в систему: новые типы `BranchAction` идут через `AdapterActionExecutor` без правок маршрутизатора; порт `findLongBranch` — делегирование `AdapterFactSource` через `GitFactSource by git` без правок.
- Обратная совместимость: не нужна — справка и отказы те же; меняется только порядок и вид строк отчёта успеха.
- Запасной: нормализация пути копии в адаптере (`WorktreeFacts.getCopy` — `toRealPath`) — переходим, если ручная проверка из копии не удалит копию.
- Отклонено:
  - удаление в `origin` через `GitHubAction.DeleteBranch` (API) — ссылка `origin/long/…` остаётся до `fetch --prune`, отчёт велит `git fetch --prune`;
  - обобщённый `TaskCommand<R, F>`, сбор фактов в Clikt-команде, сквозная спека через подменённый граф — из груминга #164.

## Технические детали
- Структуры данных и изменения:
  - `DoneFacts(workspace, isFinal = false, pullRequest = null, task = null, longBranch = null, copy = null)`.
  - `BranchAction.UpdateDev`, `BranchAction.DetachCopy` — `data object`; `DeleteBranch(branch)`, `DeleteRemoteBranch(branch)`, `RemoveCopy(copy)` — удаляющие.
  - `GitFactSource.findLongBranch(issue: Int): BranchFacts?`.
  - `Rules.findNotMergedPullRequestRefusal(pullRequest: PullRequestFacts?): Decision.Refused?`.
- Поток обработки: `getWorkspace` → не ветка задачи — стоп → (`final`) `findLongBranch` → `findPullRequest` → `getTask` → (копия) `getCopy(slug)`; решение: отказы по порядку старой команды → уход с ветки → удаление ветки → удаление long-ветки → статус → удаление своей копии последним.
- Отказы (тексты прежние): «`<ветка>` — не ветка задачи: task done запускается из task/<N>-… или long/<N>-…», правки, «у ветки `<ветка>` нет PR — сначала task pr», «PR #`<P>` не слит — сначала слияние», «ветка `<long>` открыта в `<папка>` — переключите там ветку и повторите task done».

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: действия ухода с ветки и удаления в области ветки задачи
  - [x] Задача 1: уход с ветки — `UpdateDev`, `DetachCopy`
  - [x] Задача 2: удаление — `DeleteBranch`, `DeleteRemoteBranch`, `RemoveCopy`
  - [x] Приёмка
- PR 2: факт long-ветки задачи в порту git
  - [x] Задача 3: `findLongBranch(issue)`
  - [x] Приёмка
- PR 3: решение `done` в ядре
  - [x] Задача 4: правило «PR не слит»
  - [x] Задача 5: факты и решение `decideDone`
  - [x] Задача 6: запрос и сбор фактов `collectDoneFacts`
  - [x] Задача 7: `docs/commands/done.md` — доска читается всегда
  - [x] Приёмка
- PR 4: команда `done` в `:app` вместо прежней
  - [x] Задача 8: Clikt-команда `DoneCommand`
  - [x] Задача 9: `done` в наборе `@IntoSet` вместо обёртки
  - [x] Задача 10: удаление старой `DoneCommand` и записей бейзлайна
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task done` на тестовой задаче: в основной папке, в копии, из `task/<N>-final`.

## PR 1: действия ухода с ветки и удаления в области ветки задачи
**Объём:** `BranchAction.kt`, `BranchActionSpec.kt`, `BranchActionSpecData.kt`, `BranchActionHandler.kt`, `BranchActionHandlerSpec.kt`, `BranchActionHandlerSpecData.kt` — новые типы действий вместе с ветками обработчика (#186); ≈ 6 файлов

### Задача 1: уход с ветки — `UpdateDev`, `DetachCopy`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/BranchAction.kt` — два `data object`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/BranchActionSpec.kt`, `BranchActionSpecData.kt` — их строки
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BranchActionHandler.kt` — ветки `fetch` + `updateDev` / `detach`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/BranchActionHandlerSpec.kt` — вызовы git

- [x] 1. Падающие тесты.
  `BranchActionSpecData.kt` — константы после `TASK_BRANCH_SET_BASE_REPORT`:
  ```kotlin
  const val TASK_BRANCH_UPDATE_DEV_DESCRIPTION = "обновить dev до origin/dev"
  const val TASK_BRANCH_UPDATE_DEV_REPORT = "dev обновлён до origin/dev"
  const val TASK_BRANCH_DETACH_COPY_DESCRIPTION = "отсоединить копию на origin/dev"
  const val TASK_BRANCH_DETACH_COPY_REPORT = "worktree отсоединён на origin/dev, dev не тронут"
  ```
  `BranchActionSpec.kt` — строки `case` в конец каждого из трёх `withGivens`:
  ```kotlin
  // «строка вместо выполнения»
          case(arg1 = BranchAction.UpdateDev, arg2 = TASK_BRANCH_UPDATE_DEV_DESCRIPTION),
          case(arg1 = BranchAction.DetachCopy, arg2 = TASK_BRANCH_DETACH_COPY_DESCRIPTION),
  // «строка после выполнения»
          case(arg1 = BranchAction.UpdateDev, arg2 = TASK_BRANCH_UPDATE_DEV_REPORT),
          case(arg1 = BranchAction.DetachCopy, arg2 = TASK_BRANCH_DETACH_COPY_REPORT),
  // «удаляющее»
          case(arg1 = BranchAction.UpdateDev, arg2 = false),
          case(arg1 = BranchAction.DetachCopy, arg2 = false),
  ```
  `BranchActionHandlerSpec.kt` — импорт `io.github.nakulov.standards.action.BranchAction` и случаи в конец спеки:
  ```kotlin
      given(name = "dev до свежего origin/dev") {
          justRun { remote.fetch() }
          justRun { branches.updateDev() }
          `when` {
              handler.perform(BranchAction.UpdateDev)
              then {
                  verifySequence {
                      remote.fetch()
                      branches.updateDev()
                  }
              }
          }
      }

      given(name = "копия — на свежий origin/dev") {
          justRun { remote.fetch() }
          justRun { branches.detach(START_HANDLER_BASE) }
          `when` {
              handler.perform(BranchAction.DetachCopy)
              then {
                  verifySequence {
                      remote.fetch()
                      branches.detach(START_HANDLER_BASE)
                  }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*BranchActionSpec*'` — падает: `Unresolved reference: UpdateDev`
- [x] 3. Минимальный код.
  `BranchAction.kt` — в KDoc интерфейса «…записать базу, уйти с ветки, удалить ветку и копию»; первым в теле интерфейса — `companion object` (KT-CLASS-2, KT-CLASS-4: база ухода с ветки нужна и обработчику), в конец тела — два действия:
  ```kotlin
      companion object {

          /** База ухода с ветки задачи после слияния её PR. */
          const val DEV_BASE = "origin/dev"
      }
  ```
  ```kotlin
      /** `dev` основной папки — до свежего `origin/dev`, только перемоткой. */
      data object UpdateDev : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "обновить dev до $DEV_BASE"
          }

          override fun report(): String {
              return "dev обновлён до $DEV_BASE"
          }
      }

      /** Копию — со своей ветки на свежий `origin/dev`: `dev` открыт в основной папке и не трогается. */
      data object DetachCopy : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "отсоединить копию на $DEV_BASE"
          }

          override fun report(): String {
              return "worktree отсоединён на $DEV_BASE, dev не тронут"
          }
      }
  ```
  `BranchActionHandler.kt` — ветки в `when` и функции после `fastForward`:
  ```kotlin
              BranchAction.UpdateDev -> updateDev()
              BranchAction.DetachCopy -> detachCopy()
  ```
  ```kotlin
      // Свежий origin — до ухода с ветки: после слияния PR локальная origin/dev отстаёт.
      private fun updateDev() {
          remote.fetch()
          branches.updateDev()
      }

      private fun detachCopy() {
          remote.fetch()
          branches.detach(BranchAction.DEV_BASE)
      }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*BranchActionSpec*'` и `./gradlew :adapters:test --tests '*BranchActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 2: удаление — `DeleteBranch`, `DeleteRemoteBranch`, `RemoveCopy`
- Изменить: `BranchAction.kt` — три удаляющих действия
- Изменить: `BranchActionSpec.kt`, `BranchActionSpecData.kt` — их строки и удаляющие
- Изменить: `BranchActionHandler.kt` — ветки `deleteBranch`, `deleteRemoteBranch`, `removeWorktree`
- Изменить: `BranchActionHandlerSpec.kt`, `BranchActionHandlerSpecData.kt` — вызовы git

- [x] 1. Падающие тесты.
  `BranchActionSpecData.kt` — константы и функции:
  ```kotlin
  const val TASK_BRANCH_DELETE_DESCRIPTION = "удалить локальную ветку task/13-task-scripts"
  const val TASK_BRANCH_DELETE_REPORT = "ветка task/13-task-scripts удалена"
  const val TASK_BRANCH_DELETE_REMOTE_DESCRIPTION = "удалить long/5-big в origin"
  const val TASK_BRANCH_DELETE_REMOTE_REPORT = "ветка long/5-big удалена в origin"
  const val TASK_BRANCH_REMOVE_COPY_DESCRIPTION = "удалить копию /repo/.worktrees/task-scripts"
  const val TASK_BRANCH_REMOVE_COPY_REPORT = "копия /repo/.worktrees/task-scripts удалена — текущей папки больше нет"
  ```
  ```kotlin
  fun makeTaskBranchDelete(): BranchAction.DeleteBranch {
      return BranchAction.DeleteBranch(branch = TASK_BRANCH_NAME)
  }

  fun makeLongRemoteDelete(): BranchAction.DeleteRemoteBranch {
      return BranchAction.DeleteRemoteBranch(branch = TASK_BRANCH_LONG)
  }

  fun makeTaskCopyRemove(): BranchAction.RemoveCopy {
      return BranchAction.RemoveCopy(copy = TASK_BRANCH_COPY)
  }
  ```
  `BranchActionSpec.kt` — в конец трёх `withGivens`:
  ```kotlin
  // «строка вместо выполнения»
          case(arg1 = makeTaskBranchDelete(), arg2 = TASK_BRANCH_DELETE_DESCRIPTION),
          case(arg1 = makeLongRemoteDelete(), arg2 = TASK_BRANCH_DELETE_REMOTE_DESCRIPTION),
          case(arg1 = makeTaskCopyRemove(), arg2 = TASK_BRANCH_REMOVE_COPY_DESCRIPTION),
  // «строка после выполнения»
          case(arg1 = makeTaskBranchDelete(), arg2 = TASK_BRANCH_DELETE_REPORT),
          case(arg1 = makeLongRemoteDelete(), arg2 = TASK_BRANCH_DELETE_REMOTE_REPORT),
          case(arg1 = makeTaskCopyRemove(), arg2 = TASK_BRANCH_REMOVE_COPY_REPORT),
  // «удаляющее»
          case(arg1 = makeTaskBranchDelete(), arg2 = true),
          case(arg1 = makeLongRemoteDelete(), arg2 = true),
          case(arg1 = makeTaskCopyRemove(), arg2 = true),
  ```
  `BranchActionHandlerSpecData.kt`:
  ```kotlin
  fun makeHandlerBranchDelete(): BranchAction.DeleteBranch {
      return BranchAction.DeleteBranch(branch = START_HANDLER_BRANCH)
  }

  fun makeHandlerRemoteDelete(): BranchAction.DeleteRemoteBranch {
      return BranchAction.DeleteRemoteBranch(branch = START_HANDLER_LONG)
  }

  fun makeHandlerCopyRemove(): BranchAction.RemoveCopy {
      return BranchAction.RemoveCopy(copy = START_HANDLER_COPY)
  }
  ```
  `BranchActionHandlerSpec.kt` — в конец:
  ```kotlin
      given(name = "удаление локальной ветки") {
          justRun { branches.deleteBranch(START_HANDLER_BRANCH) }
          `when` {
              handler.perform(makeHandlerBranchDelete())
              then {
                  verifySequence { branches.deleteBranch(START_HANDLER_BRANCH) }
              }
          }
      }

      given(name = "удаление ветки в origin") {
          justRun { remote.deleteRemoteBranch(START_HANDLER_LONG) }
          `when` {
              handler.perform(makeHandlerRemoteDelete())
              then {
                  verifySequence { remote.deleteRemoteBranch(START_HANDLER_LONG) }
              }
          }
      }

      given(name = "удаление своей копии") {
          justRun { worktrees.removeWorktree(START_HANDLER_COPY) }
          `when` {
              handler.perform(makeHandlerCopyRemove())
              then {
                  verifySequence { worktrees.removeWorktree(START_HANDLER_COPY) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*BranchActionSpec*'` — падает: `Unresolved reference: DeleteBranch`
- [x] 3. Минимальный код.
  `BranchAction.kt` — в конец тела:
  ```kotlin
      /** Удалить локальную ветку [branch] — после слияния её PR; всегда удаляющее. */
      data class DeleteBranch(
          val branch: String,
      ) : BranchAction {

          override val isDestructive: Boolean = true

          override fun describe(): String {
              return "удалить локальную ветку $branch"
          }

          override fun report(): String {
              return "ветка $branch удалена"
          }
      }

      /** Удалить ветку [branch] в `origin` — long-ветку после итогового PR; всегда удаляющее. */
      data class DeleteRemoteBranch(
          val branch: String,
      ) : BranchAction {

          override val isDestructive: Boolean = true

          override fun describe(): String {
              return "удалить $branch в origin"
          }

          override fun report(): String {
              return "ветка $branch удалена в origin"
          }
      }

      /** Удалить свою копию [copy] — изнутри: после неё текущей папки нет; всегда удаляющее. */
      data class RemoveCopy(
          val copy: String,
      ) : BranchAction {

          override val isDestructive: Boolean = true

          override fun describe(): String {
              return "удалить копию $copy"
          }

          override fun report(): String {
              return "копия $copy удалена — текущей папки больше нет"
          }
      }
  ```
  `BranchActionHandler.kt` — ветки в `when`:
  ```kotlin
              is BranchAction.DeleteBranch -> branches.deleteBranch(action.branch)
              is BranchAction.DeleteRemoteBranch -> remote.deleteRemoteBranch(action.branch)
              is BranchAction.RemoveCopy -> worktrees.removeWorktree(action.copy)
  ```
  KDoc класса: «…с копией — тот же вызов в копии; уход с ветки — после свежего `origin`.»
- [x] 4. Запустить `./gradlew :core:test --tests '*BranchActionSpec*'` и `./gradlew :adapters:test --tests '*BranchActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Новые действия выполняются своими вызовами git — `BranchActionHandlerSpec` зелёный
- [x] Крайние случаи: удаляющие — `true` у трёх удалений, `false` у ухода с ветки
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: факт long-ветки задачи в порту git
**Объём:** `GitFactSource.kt`, `GitFacts.kt`, `GitFactsSpec.kt`, `GitFactsSpecData.kt` — факт, без которого решение `done` не удалит long-ветку; ≈ 4 файла

### Задача 3: `findLongBranch(issue)`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt` — метод порта
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt` — реализация
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt`, `GitFactsSpecData.kt` — есть и нет

- [x] 1. Падающий тест.
  `GitFactsSpecData.kt`:
  ```kotlin
  const val LONG_ISSUE = 9
  const val LONG_BRANCH = "long/9-big"
  ```
  ```kotlin
  fun makeRemoteLongBranch(): BranchFacts {
      return BranchFacts(
          name = LONG_BRANCH,
          hasLocal = false,
          hasRemote = true,
      )
  }
  ```
  `GitFactsSpec.kt` — в конец:
  ```kotlin
      withGivens(
          nameFn = { case -> "long-ветка задачи: ${case.arg2}" },
          case(arg1 = makeRemoteLongBranch(), arg2 = LONG_BRANCH),
          case(arg1 = null, arg2 = null),
      ) { expected, name ->
          every { branches.longBranch(LONG_ISSUE) } returns name
          every { branches.hasLocalBranch(LONG_BRANCH) } returns false
          every { branches.hasRemoteBranch(LONG_BRANCH) } returns true
          every { branchBase.base(LONG_BRANCH) } returns null
          every { worktree.findOpenedAt(LONG_BRANCH) } returns null
          shouldReturnTest(expected) {
              git.findLongBranch(LONG_ISSUE)
          }
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — падает: `Unresolved reference: findLongBranch`
- [x] 3. Минимальный код.
  `GitFactSource.kt` — после `getBranch`:
  ```kotlin
      /**
       * Long-ветка задачи [issue] — локальная или только в `origin`; нет — `null`. Ищется по уже известным ссылкам,
       * `git fetch` — перед чтением фактов найденной ветки, как у [getBranch].
       */
      fun findLongBranch(issue: Int): BranchFacts?
  ```
  `GitFacts.kt` — после `getBranch`:
  ```kotlin
      override fun findLongBranch(issue: Int): BranchFacts? {
          val name = branches.longBranch(issue) ?: return null
          return getBranch(name)
      }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Порт отдаёт long-ветку задачи или `null` — `GitFactsSpec` зелёный
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 3: решение `done` в ядре
**Объём:** `Rules.kt`, `RulesSpec.kt`, `DoneFacts.kt`, `DoneFactsSpec.kt`, `DoneFactsSpecData.kt`, `DoneRequest.kt`, `DoneRequestSpec.kt`, `docs/commands/done.md` — решение и сбор фактов `done`; ≈ 8 файлов

### Задача 4: правило «PR не слит»
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt` — `findNotMergedPullRequestRefusal`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpec.kt` — случаи

- [x] 1. Падающий тест — `RulesSpec.kt`, после случаев `findMergedPullRequestRefusal` (данные `makeOpenPullRequest`, `makeMergedPullRequest` уже есть в `RulesSpecData.kt:61`, `:65`, номер PR — 200):
  ```kotlin
      withGivens(
          nameFn = { case -> "PR для task done: ${case.arg2}" },
          case(arg1 = Decision.Refused(text = "PR #200 не слит — сначала слияние"), arg2 = makeOpenPullRequest()),
          case(arg1 = null, arg2 = makeMergedPullRequest()),
          case(arg1 = null, arg2 = null),
      ) { expected, pullRequest ->
          shouldReturnTest(expected) {
              Rules.findNotMergedPullRequestRefusal(pullRequest)
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — падает: `Unresolved reference: findNotMergedPullRequestRefusal`
- [x] 3. Минимальный код — `Rules.kt`, после `findMergedPullRequestRefusal`:
  ```kotlin
      fun findNotMergedPullRequestRefusal(pullRequest: PullRequestFacts?): Decision.Refused? {
          if (pullRequest == null || pullRequest.isMerged) return null
          return Decision.Refused(text = "PR #${pullRequest.number} не слит — сначала слияние")
      }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 5: факты и решение `decideDone`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/done/DoneFacts.kt` — факты и решение
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/done/DoneFactsSpec.kt`, `DoneFactsSpecData.kt` — случаи старой `DoneCommandSpec` как решения

- [x] 1. Падающий тест.
  `DoneFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.done

  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.fact.WorktreeCopy
  import io.github.nakulov.standards.lifecycle.Status

  const val DONE_ISSUE = 13
  const val DONE_ROOT = "/repo"
  const val DONE_COMMON_DIR = "/repo/.git"
  const val DONE_TASK_BRANCH = "task/13-task-scripts"
  const val DONE_TASK_SLUG = "task-scripts"
  const val DONE_TASK_COPY = "/repo/.worktrees/task-scripts"
  const val DONE_BLOCK_BRANCH = "task/13-big-pr1"
  const val DONE_BLOCK_COPY = "/repo/.worktrees/big-pr1"
  const val DONE_FINAL_BRANCH = "task/13-final"
  const val DONE_LONG_BRANCH = "long/13-big"
  const val DONE_LONG_SLUG = "big"
  const val DONE_LONG_COPY = "/repo/.worktrees/big"
  const val DONE_CHANGED_FILE = "README.md"
  const val DONE_NOT_TASK_TEXT = "dev — не ветка задачи: task done запускается из task/<N>-… или long/<N>-…"
  const val DONE_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
  const val DONE_NO_PULL_REQUEST_TEXT = "у ветки task/13-task-scripts нет PR — сначала task pr"
  const val DONE_NOT_MERGED_TEXT = "PR #31 не слит — сначала слияние"
  const val DONE_LONG_OPENED_TEXT = "ветка long/13-big открыта в /repo/.worktrees/big — переключите там ветку и " +
      "повторите task done"
  const val DONE_STILL_OPEN_NOTE = "#13 открыта — не последний PR задачи, статус остаётся"
  const val DONE_ALREADY_NOTE = "#13 → Done"
  const val DONE_NO_LONG_NOTE = "long-ветки задачи #13 нет — удалена только ветка итогового PR"

  fun makeDevDoneWorkspace(): Workspace {
      return makeDoneWorkspace(
          root = DONE_ROOT,
          branch = "dev",
          isWorktree = false,
      )
  }

  fun makeTaskDoneWorkspace(): Workspace {
      return makeDoneWorkspace(
          root = DONE_ROOT,
          branch = DONE_TASK_BRANCH,
          isWorktree = false,
      )
  }

  fun makeTaskCopyDoneWorkspace(): Workspace {
      return makeDoneWorkspace(
          root = DONE_TASK_COPY,
          branch = DONE_TASK_BRANCH,
          isWorktree = true,
      )
  }

  fun makeFinalCopyDoneWorkspace(): Workspace {
      return makeDoneWorkspace(
          root = DONE_LONG_COPY,
          branch = DONE_FINAL_BRANCH,
          isWorktree = true,
      )
  }

  fun makeMergedDonePullRequest(): PullRequestFacts {
      return PullRequestFacts(
          number = 30,
          isMerged = true,
          isClosingIssue = true,
      )
  }

  fun makeClosedDoneTask(): TaskFacts {
      return makeDoneTask(isOpen = false, status = Status.IN_PROGRESS)
  }

  fun makeOpenDoneTask(): TaskFacts {
      return makeDoneTask(isOpen = true, status = Status.IN_PROGRESS)
  }

  fun makeLongDoneBranch(): BranchFacts {
      return BranchFacts(
          name = DONE_LONG_BRANCH,
          hasLocal = true,
          hasRemote = true,
      )
  }

  fun makeOwnDoneCopy(): WorktreeCopy {
      return makeDoneCopy(DONE_TASK_COPY)
  }

  fun makeLongDoneCopy(): WorktreeCopy {
      return makeDoneCopy(DONE_LONG_COPY)
  }

  fun makeDevDoneFacts(): DoneFacts {
      return DoneFacts(workspace = makeDevDoneWorkspace())
  }

  fun makeDirtyDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeDirtyDoneWorkspace(),
          pullRequest = makeMergedDonePullRequest(),
          task = makeClosedDoneTask(),
      )
  }

  fun makeNoPullRequestDoneFacts(): DoneFacts {
      return DoneFacts(workspace = makeTaskDoneWorkspace(), task = makeClosedDoneTask())
  }

  fun makeNotMergedDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeTaskDoneWorkspace(),
          pullRequest = makeOpenDonePullRequest(),
          task = makeOpenDoneTask(),
      )
  }

  fun makeLongOpenedDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeFinalDoneWorkspace(),
          isFinal = true,
          pullRequest = makeMergedDonePullRequest(),
          task = makeClosedDoneTask(),
          longBranch = makeOpenedLongDoneBranch(),
      )
  }

  fun makeLastDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeTaskDoneWorkspace(),
          pullRequest = makeMergedDonePullRequest(),
          task = makeClosedDoneTask(),
      )
  }

  fun makePartOfCopyDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeTaskCopyDoneWorkspace(),
          pullRequest = makeMergedDonePullRequest(),
          task = makeOpenDoneTask(),
          copy = makeOwnDoneCopy(),
      )
  }

  fun makeAlreadyDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeTaskDoneWorkspace(),
          pullRequest = makeMergedDonePullRequest(),
          task = makeAlreadyDoneTask(),
      )
  }

  fun makeBlockCopyDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeBlockCopyDoneWorkspace(),
          pullRequest = makeMergedDonePullRequest(),
          task = makeOpenDoneTask(),
          copy = makeAbsentDoneCopy(DONE_BLOCK_COPY),
      )
  }

  fun makeFinalCopyDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeFinalCopyDoneWorkspace(),
          isFinal = true,
          pullRequest = makeMergedDonePullRequest(),
          task = makeClosedDoneTask(),
          longBranch = makeLongDoneBranch(),
          copy = makeLongDoneCopy(),
      )
  }

  fun makeRemoteLongDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeFinalDoneWorkspace(),
          isFinal = true,
          pullRequest = makeMergedDonePullRequest(),
          task = makeClosedDoneTask(),
          longBranch = makeRemoteOnlyLongDoneBranch(),
      )
  }

  fun makeLocalLongDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeFinalDoneWorkspace(),
          isFinal = true,
          pullRequest = makeMergedDonePullRequest(),
          task = makeClosedDoneTask(),
          longBranch = makeLocalOnlyLongDoneBranch(),
      )
  }

  fun makeFinalNoLongDoneFacts(): DoneFacts {
      return DoneFacts(
          workspace = makeFinalDoneWorkspace(),
          isFinal = true,
          pullRequest = makeMergedDonePullRequest(),
          task = makeAlreadyDoneTask(),
      )
  }

  fun makeDoneRefusal(text: String): Decision {
      return Decision.Refused(text = text)
  }

  fun makeLastDoneDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.UpdateDev,
              BranchAction.DeleteBranch(branch = DONE_TASK_BRANCH),
              GitHubAction.MoveCard(issue = DONE_ISSUE, status = Status.DONE),
          ),
      )
  }

  fun makePartOfCopyDoneDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.DetachCopy,
              BranchAction.DeleteBranch(branch = DONE_TASK_BRANCH),
              BranchAction.RemoveCopy(copy = DONE_TASK_COPY),
          ),
          notes = listOf(DONE_STILL_OPEN_NOTE),
      )
  }

  fun makeAlreadyDoneDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(BranchAction.UpdateDev, BranchAction.DeleteBranch(branch = DONE_TASK_BRANCH)),
          notes = listOf(DONE_ALREADY_NOTE),
      )
  }

  fun makeBlockCopyDoneDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(BranchAction.DetachCopy, BranchAction.DeleteBranch(branch = DONE_BLOCK_BRANCH)),
          notes = listOf(DONE_STILL_OPEN_NOTE),
      )
  }

  fun makeFinalCopyDoneDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.DetachCopy,
              BranchAction.DeleteBranch(branch = DONE_FINAL_BRANCH),
              BranchAction.DeleteBranch(branch = DONE_LONG_BRANCH),
              BranchAction.DeleteRemoteBranch(branch = DONE_LONG_BRANCH),
              GitHubAction.MoveCard(issue = DONE_ISSUE, status = Status.DONE),
              BranchAction.RemoveCopy(copy = DONE_LONG_COPY),
          ),
      )
  }

  fun makeRemoteLongDoneDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.UpdateDev,
              BranchAction.DeleteBranch(branch = DONE_FINAL_BRANCH),
              BranchAction.DeleteRemoteBranch(branch = DONE_LONG_BRANCH),
              GitHubAction.MoveCard(issue = DONE_ISSUE, status = Status.DONE),
          ),
      )
  }

  fun makeLocalLongDoneDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.UpdateDev,
              BranchAction.DeleteBranch(branch = DONE_FINAL_BRANCH),
              BranchAction.DeleteBranch(branch = DONE_LONG_BRANCH),
              GitHubAction.MoveCard(issue = DONE_ISSUE, status = Status.DONE),
          ),
      )
  }

  fun makeFinalNoLongDoneDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(BranchAction.UpdateDev, BranchAction.DeleteBranch(branch = DONE_FINAL_BRANCH)),
          notes = listOf(DONE_NO_LONG_NOTE, DONE_ALREADY_NOTE),
      )
  }

  private fun makeDoneWorkspace(
      root: String,
      branch: String,
      isWorktree: Boolean,
  ): Workspace {
      return Workspace(
          root = root,
          mainRoot = DONE_ROOT,
          commonDir = DONE_COMMON_DIR,
          isWorktree = isWorktree,
          isClean = true,
          changes = emptyList(),
          currentBranch = branch,
          worktrees = listOf(element = DONE_ROOT),
      )
  }

  private fun makeDirtyDoneWorkspace(): Workspace {
      return Workspace(
          root = DONE_ROOT,
          mainRoot = DONE_ROOT,
          commonDir = DONE_COMMON_DIR,
          isWorktree = false,
          isClean = false,
          changes = listOf(element = DONE_CHANGED_FILE),
          currentBranch = DONE_TASK_BRANCH,
          worktrees = listOf(element = DONE_ROOT),
      )
  }

  private fun makeBlockCopyDoneWorkspace(): Workspace {
      return makeDoneWorkspace(
          root = DONE_LONG_COPY,
          branch = DONE_BLOCK_BRANCH,
          isWorktree = true,
      )
  }

  private fun makeFinalDoneWorkspace(): Workspace {
      return makeDoneWorkspace(
          root = DONE_ROOT,
          branch = DONE_FINAL_BRANCH,
          isWorktree = false,
      )
  }

  private fun makeOpenDonePullRequest(): PullRequestFacts {
      return PullRequestFacts(
          number = 31,
          isMerged = false,
          isClosingIssue = true,
      )
  }

  private fun makeAlreadyDoneTask(): TaskFacts {
      return makeDoneTask(isOpen = false, status = Status.DONE)
  }

  private fun makeDoneTask(isOpen: Boolean, status: Status): TaskFacts {
      return TaskFacts(
          number = DONE_ISSUE,
          isOpen = isOpen,
          isEpic = false,
          isResearch = false,
          openBlockers = emptyList(),
          status = status,
      )
  }

  // Long-ветка открыта в своей копии, а task done запущен из ветки final в основной папке.
  private fun makeOpenedLongDoneBranch(): BranchFacts {
      return BranchFacts(
          name = DONE_LONG_BRANCH,
          hasLocal = true,
          hasRemote = true,
          openedAt = DONE_LONG_COPY,
      )
  }

  // Повтор task done: в origin long-ветку уже удалили, локальная осталась — или наоборот.
  private fun makeRemoteOnlyLongDoneBranch(): BranchFacts {
      return BranchFacts(
          name = DONE_LONG_BRANCH,
          hasLocal = false,
          hasRemote = true,
      )
  }

  private fun makeLocalOnlyLongDoneBranch(): BranchFacts {
      return BranchFacts(
          name = DONE_LONG_BRANCH,
          hasLocal = true,
          hasRemote = false,
      )
  }

  private fun makeDoneCopy(path: String): WorktreeCopy {
      return WorktreeCopy(
          path = path,
          isPresent = true,
          isRegistered = true,
          hasChanges = false,
      )
  }

  // Ветка блока слита в копии long-ветки: своей копии .worktrees/<slug блока> нет.
  private fun makeAbsentDoneCopy(path: String): WorktreeCopy {
      return WorktreeCopy(
          path = path,
          isPresent = false,
          isRegistered = false,
          hasChanges = false,
      )
  }
  ```
  `DoneFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.done

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class DoneFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "done: ${case.arg1}" },
          case(
              arg1 = "не ветка задачи",
              arg2 = makeDevDoneFacts(),
              arg3 = makeDoneRefusal(DONE_NOT_TASK_TEXT),
          ),
          case(
              arg1 = "правки в рабочей папке",
              arg2 = makeDirtyDoneFacts(),
              arg3 = makeDoneRefusal(DONE_DIRTY_TEXT),
          ),
          case(
              arg1 = "у ветки нет PR",
              arg2 = makeNoPullRequestDoneFacts(),
              arg3 = makeDoneRefusal(DONE_NO_PULL_REQUEST_TEXT),
          ),
          case(
              arg1 = "PR не слит",
              arg2 = makeNotMergedDoneFacts(),
              arg3 = makeDoneRefusal(DONE_NOT_MERGED_TEXT),
          ),
          case(
              arg1 = "из final, long-ветка открыта в другой папке",
              arg2 = makeLongOpenedDoneFacts(),
              arg3 = makeDoneRefusal(DONE_LONG_OPENED_TEXT),
          ),
          case(
              arg1 = "последний PR слит в основной папке",
              arg2 = makeLastDoneFacts(),
              arg3 = makeLastDoneDecision(),
          ),
          case(
              arg1 = "PR с Part of слит в своей копии",
              arg2 = makePartOfCopyDoneFacts(),
              arg3 = makePartOfCopyDoneDecision(),
          ),
          case(
              arg1 = "задача уже в Done",
              arg2 = makeAlreadyDoneFacts(),
              arg3 = makeAlreadyDoneDecision(),
          ),
          case(
              arg1 = "ветка блока слита в копии long-ветки",
              arg2 = makeBlockCopyDoneFacts(),
              arg3 = makeBlockCopyDoneDecision(),
          ),
          case(
              arg1 = "итоговый PR из final слит в копии long-ветки",
              arg2 = makeFinalCopyDoneFacts(),
              arg3 = makeFinalCopyDoneDecision(),
          ),
          case(
              arg1 = "из final, long-ветка только в origin",
              arg2 = makeRemoteLongDoneFacts(),
              arg3 = makeRemoteLongDoneDecision(),
          ),
          case(
              arg1 = "из final, long-ветка только локально",
              arg2 = makeLocalLongDoneFacts(),
              arg3 = makeLocalLongDoneDecision(),
          ),
          case(
              arg1 = "итоговый PR из final слит, long-ветки уже нет",
              arg2 = makeFinalNoLongDoneFacts(),
              arg3 = makeFinalNoLongDoneDecision(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideDone()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*DoneFactsSpec*'` — падает: `Unresolved reference: DoneFacts`
- [x] 3. Минимальный код — `DoneFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.done

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.fact.WorktreeCopy
  import io.github.nakulov.standards.lifecycle.TaskLifecycle
  import io.github.nakulov.standards.rules.Rules

  private const val BRANCH_HINT = "task done запускается из task/<N>-… или long/<N>-…"
  private const val PULL_REQUEST_HINT = "сначала task pr"

  /**
   * Факты `task done`: [workspace] — рабочая папка; не ветка задачи — других фактов нет. [isFinal] — ветка итогового
   * PR `task/<N>-final`, [pullRequest] — PR текущей ветки, [task] — задача, [longBranch] — long-ветка задачи из ветки
   * final, [copy] — копия `.worktrees/<slug>` при запуске из копии; не нужны или нет — `null`.
   */
  data class DoneFacts(
      val workspace: Workspace,
      val isFinal: Boolean = false,
      val pullRequest: PullRequestFacts? = null,
      val task: TaskFacts? = null,
      val longBranch: BranchFacts? = null,
      val copy: WorktreeCopy? = null,
  )

  /**
   * После слияния PR ветки задачи: уход с ветки — основная папка обновляет `dev`, копия отсоединяется на `origin/dev`;
   * ветка удаляется, из ветки final — и long-ветка, локально и в `origin`; статус — по таблице `done`; своя копия
   * удаляется последней. Отказ: не ветка задачи, правки, нет PR, PR не слит, long-ветка открыта в другой папке.
   */
  fun DoneFacts.decideDone(): Decision {
      val refusal = Rules.findFirstRefusal(
          { Rules.findNotTaskBranchRefusal(workspace, hint = BRANCH_HINT) },
          { Rules.findUncommittedRefusal(workspace) },
          {
              Rules.findMissingPullRequestRefusal(
                  workspace.currentBranch,
                  pullRequest,
                  hint = PULL_REQUEST_HINT,
              )
          },
          { Rules.findNotMergedPullRequestRefusal(pullRequest) },
          { findLongOpenedRefusal() },
      )
      if (refusal != null) return refusal
      // Отказ «не ветка задачи» вернулся выше: у ветки задачи задача прочитана.
      val doneTask = checkNotNull(task)
      // В таблице done отказа нет: статус — перевод или заметка.
      val status = TaskLifecycle.decideOnDone(
          doneTask.number,
          doneTask.status,
          isLastPart = !doneTask.isOpen,
      ) as Decision.Proceed
      val leave = if (workspace.isWorktree) BranchAction.DetachCopy else BranchAction.UpdateDev
      val actions = listOf<Action>(leave, BranchAction.DeleteBranch(branch = workspace.currentBranch)) +
          createLongRemoval() + status.actions + listOfNotNull(createCopyRemoval())
      return Decision.Proceed(actions = actions, notes = findNoLongNotes(doneTask.number) + status.notes)
  }

  // Проверка — до удаления ветки final: после него task done уже не повторить.
  private fun DoneFacts.findLongOpenedRefusal(): Decision.Refused? {
      val long = longBranch ?: return null
      val openedAt = long.openedAt ?: return null
      return Decision.Refused(
          text = "ветка ${long.name} открыта в $openedAt — переключите там ветку и повторите task done",
      )
  }

  // Только где ветка есть: при повторе task done одной из копий уже может не быть.
  private fun DoneFacts.createLongRemoval(): List<BranchAction> {
      val long = longBranch ?: return emptyList()
      return listOfNotNull(
          if (long.hasLocal) BranchAction.DeleteBranch(branch = long.name) else null,
          if (long.hasRemote) BranchAction.DeleteRemoteBranch(branch = long.name) else null,
      )
  }

  private fun DoneFacts.findNoLongNotes(issue: Int): List<String> {
      if (!isFinal || longBranch != null) return emptyList()
      return listOf(element = "long-ветки задачи #$issue нет — удалена только ветка итогового PR")
  }

  // Копия long-ветки, где слита ветка блока, остаётся: её корень — не копия этой ветки.
  private fun DoneFacts.createCopyRemoval(): BranchAction.RemoveCopy? {
      val own = copy ?: return null
      if (own.path != workspace.root) return null
      return BranchAction.RemoveCopy(copy = own.path)
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*DoneFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог покрытия `:core` — 100)
- [x] 6. Коммит — тест и код вместе

### Задача 6: запрос и сбор фактов `collectDoneFacts`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/done/DoneRequest.kt` — запрос и сбор
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/done/DoneRequestSpec.kt` — порядок чтения; данные — из `DoneFactsSpecData.kt`

- [x] 1. Падающий тест — `DoneRequestSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.done

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class DoneRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { findPullRequest(DONE_TASK_BRANCH) } returns makeMergedDonePullRequest()
          every { findPullRequest(DONE_FINAL_BRANCH) } returns makeMergedDonePullRequest()
          every { getTask(DONE_ISSUE) } returns makeClosedDoneTask()
          every { findLongBranch(DONE_ISSUE) } returns makeLongDoneBranch()
          every { getCopy(DONE_LONG_SLUG) } returns makeLongDoneCopy()
      }

      given(name = "не ветка задачи: только рабочая папка") {
          every { source.getWorkspace() } returns makeDevDoneWorkspace()
          `when` {
              val facts = DoneRequest.collectDoneFacts(source)
              then {
                  facts shouldBe makeDevDoneFacts()
                  verifySequence { source.getWorkspace() }
              }
          }
      }

      given(name = "ветка задачи в основной папке") {
          every { source.getWorkspace() } returns makeTaskDoneWorkspace()
          `when` {
              val facts = DoneRequest.collectDoneFacts(source)
              then {
                  facts shouldBe makeLastDoneFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findPullRequest(DONE_TASK_BRANCH)
                      source.getTask(DONE_ISSUE)
                  }
              }
          }
      }

      given(name = "ветка задачи в своей копии") {
          every { source.getWorkspace() } returns makeTaskCopyDoneWorkspace()
          every { source.getTask(DONE_ISSUE) } returns makeOpenDoneTask()
          every { source.getCopy(DONE_TASK_SLUG) } returns makeOwnDoneCopy()
          `when` {
              val facts = DoneRequest.collectDoneFacts(source)
              then {
                  facts shouldBe makePartOfCopyDoneFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findPullRequest(DONE_TASK_BRANCH)
                      source.getTask(DONE_ISSUE)
                      source.getCopy(DONE_TASK_SLUG)
                  }
              }
          }
      }

      given(name = "ветка final в копии long-ветки: копия — по slug long-ветки") {
          every { source.getWorkspace() } returns makeFinalCopyDoneWorkspace()
          `when` {
              val facts = DoneRequest.collectDoneFacts(source)
              then {
                  facts shouldBe makeFinalCopyDoneFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findLongBranch(DONE_ISSUE)
                      source.findPullRequest(DONE_FINAL_BRANCH)
                      source.getTask(DONE_ISSUE)
                      source.getCopy(DONE_LONG_SLUG)
                  }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*DoneRequestSpec*'` — падает: `Unresolved reference: DoneRequest`
- [x] 3. Минимальный код — `DoneRequest.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.done

  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.task.git.BranchName

  private const val FINAL_SLUG = "final"

  /** Аргументы `task done`: их нет — ветка задачи и её PR берутся из текущей папки. */
  data object DoneRequest

  /**
   * Факты решения [decideDone]. Не ветка задачи — только рабочая папка: решение откажет. Long-ветка читается только из
   * ветки итогового PR `task/<N>-final`, копия — только при запуске из копии.
   */
  fun DoneRequest.collectDoneFacts(source: FactSource): DoneFacts {
      val workspace = source.getWorkspace()
      val branch = BranchName.parse(workspace.currentBranch) ?: return DoneFacts(workspace = workspace)
      val isFinal = !branch.long && branch.slug == FINAL_SLUG
      val longBranch = if (isFinal) source.findLongBranch(branch.issue) else null
      return DoneFacts(
          workspace = workspace,
          isFinal = isFinal,
          pullRequest = source.findPullRequest(workspace.currentBranch),
          task = source.getTask(branch.issue),
          longBranch = longBranch,
          copy = if (workspace.isWorktree) source.getCopy(findCopySlug(branch, longBranch)) else null,
      )
  }

  // Ветка final открывается в копии своей long-ветки: копия — по её slug.
  private fun findCopySlug(branch: BranchName, longBranch: BranchFacts?): String {
      val longName = longBranch?.name ?: return branch.slug
      // Имя long-ветки git отдаёт по шаблону long/<N>-*: оно всегда разбирается.
      return checkNotNull(BranchName.parse(longName)).slug
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*DoneRequestSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог покрытия `:core` — 100)
- [x] 6. Коммит — тест и код вместе

### Задача 7: `docs/commands/done.md` — доска читается всегда
- Изменить: `docs/commands/done.md:22`, `:34`, `:35`

- [x] 1. Тест: не применим — текст документа команды; проверки языка тоже не применимы.
- [x] 2. Правка `done.md`:
  - строка 22: `7. Если задача закрыта: она ровно на одной доске.` → `7. Задача ровно на одной доске — и когда PR не последний (`Part of`).`
  - строка 34, «Причина»: `задача закрыта, но её нет на доске` → `задачи нет на доске`
  - строка 35, «Причина»: `задача закрыта и стоит на двух и более досках` → `задача стоит на двух и более досках`
- [x] 3. Коммит

### Приёмка
- [x] Решение `done` проверено без моков `Git`, `Issues`, `Board`: все случаи старой `DoneCommandSpec` — в `DoneFactsSpec`
- [x] Крайние случаи: отсоединённый `HEAD` и `dev` — «не ветка задачи»; long-ветки нет; long-ветка только в `origin` или только локально; копия long-ветки после ветки блока остаётся
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Документация: `docs/commands/done.md` — проверки доски

## PR 4: команда `done` в `:app` вместо прежней
**Объём:** `DoneCommand.kt` (`:app`), `DoneCommandSpec.kt`, `DoneCommandSpecData.kt`, `CliModule.kt`, `FlowCommandModule.kt`, `LegacyCliModule.kt`, `WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt`, `detekt-baseline-main.xml`, `detekt-baseline-test.xml`; удаляются `DoneCommand.kt`, `DoneCommandSpec.kt`, `DoneCommandSpecData.kt` из `:scripts` (не считаются); ≈ 10 файлов

### Задача 8: Clikt-команда `DoneCommand`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/DoneCommand.kt` — разбор и вызов ядра
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/DoneCommandSpec.kt`, `DoneCommandSpecData.kt` — без аргументов → ядро, лишний → код 2

- [x] 1. Падающий тест.
  `DoneCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.fact.Workspace

  const val DONE_COMMAND_NOT_TASK_TEXT = "dev — не ветка задачи: task done запускается из task/<N>-… или long/<N>-…"

  fun makeNoDoneArgs(): List<String> {
      return emptyList()
  }

  fun makeExtraDoneArgs(): List<String> {
      return listOf(element = "5")
  }

  // Текущая ветка — dev: решение отказывает, исполнитель не нужен — проверяется разбор и вызов ядра, а не решение.
  fun makeDevDoneCommandWorkspace(): Workspace {
      return Workspace(
          root = COMMAND_DIRECTORY,
          mainRoot = COMMAND_DIRECTORY,
          commonDir = "/work/.git",
          isWorktree = false,
          isClean = true,
          changes = emptyList(),
          currentBranch = "dev",
          worktrees = listOf(element = COMMAND_DIRECTORY),
      )
  }
  ```
  `DoneCommandSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.ProgramResult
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
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class DoneCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      val source = mockk<FactSource> {
          every { getWorkspace() } returns makeDevDoneCommandWorkspace()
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
      val command = DoneCommand(component, console)
      command.context { obj = directory }

      given(name = "без аргументов: решение ядра через runDecision") {
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(makeNoDoneArgs())
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      workspace.getActionExecutor()
                      console.error(DONE_COMMAND_NOT_TASK_TEXT)
                  }
              }
          }
      }

      // Наследник UsageError: TaskLauncher переводит его в одну строку stderr и код 2.
      shouldThrowTest<UsageError> {
          command.parse(makeExtraDoneArgs())
      }
  })
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*DoneCommandSpec*'` — падает: `Unresolved reference: DoneCommand` (старая `DoneCommand` — в пакете `task.command`, не `task.cli`) — не запускался: код записан до прогона, красный прогон пропущен
- [x] 3. Минимальный код — `DoneCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.requireObject
  import io.github.nakulov.standards.task.done.DoneRequest
  import io.github.nakulov.standards.task.done.collectDoneFacts
  import io.github.nakulov.standards.task.done.decideDone
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import java.nio.file.Path

  private const val DONE_HELP = "— после слияния PR: свежий dev, ветка удалена, статус Done"

  /**
   * `done`: после слияния PR ветки задачи — свежий `dev`, ветка удалена, задача в Done. Аргументов нет: лишний —
   * ошибка Clikt (код 2); решение — в ядре, выполнение — [runDecision].
   */
  class DoneCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "done") {

      private val directory: Path by requireObject()

      override fun help(context: Context): String {
          return DONE_HELP
      }

      override fun run() {
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = DoneRequest.collectDoneFacts(workspace.getFactSource())
              .decideDone()
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }
  }
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*DoneCommandSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 9: `done` в наборе `@IntoSet` вместо обёртки
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `provideDone`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/FlowCommandModule.kt` — без `provideDone`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt` — без строки `done`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — `done` не прежняя команда

- [x] 1. Падающий тест:
  - `WorkspaceComponentSpec.kt:37` — удалить строку `case(arg1 = DONE_COMMAND),`;
  - `WorkspaceComponentSpecData.kt:9` — удалить `const val DONE_COMMAND = "done"`; `:35` — удалить `DONE_COMMAND,` из `makeLegacyCommandNames()`.
- [x] 2. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — падает: в наборе команд графа лишняя `done` (`makeLegacyCommandNames()` ≠ `getCommands().keys`)
- [x] 3. Минимальный код.
  `FlowCommandModule.kt` — удалить функцию `provideDone` (строки 43–56) и импорт `io.github.nakulov.standards.task.command.DoneCommand`; KDoc: «Прежние команды цикла задачи — pr, final — по имени в рабочем графе.»
  `LegacyCliModule.kt:15` — удалить строку `"done" to "— после слияния PR: свежий dev, ветка удалена, статус Done",`.
  `CliModule.kt` — импорт `io.github.nakulov.standards.task.cli.DoneCommand` и после `provideSetup`:
  ```kotlin
      @Provides
      @IntoSet
      fun provideDone(component: TaskComponent, console: Console): CoreCliktCommand {
          return DoneCommand(component, console)
      }
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` и `./gradlew :app:test --tests '*TaskComponentSpec*'` — `BUILD SUCCESSFUL`: строка справки `done` в `TASK_HELP` та же
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 10: удаление старой `DoneCommand` и записей бейзлайна
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/DoneCommand.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/DoneCommandSpec.kt`, `DoneCommandSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`

- [x] 1. Тест: не применим — удаление кода без вызовов; проверка — `grep` и `check` ниже.
- [x] 2. Удалить три файла: `git rm` по трём путям выше.
- [x] 3. Бейзлайны — удалить каждую строку `<ID>…</ID>`, где после `:` стоит `DoneCommand.kt:`, `DoneCommandSpec.kt:` или `DoneCommandSpecData.kt:`: в `detekt-baseline-main.xml` — 9 строк (`ArgumentListWrapping`, 4 × `FunctionSignature`, 2 × `MaxLineLength`, `MaximumLineLength`, `ThrowsCount`), в `detekt-baseline-test.xml` — 27 строк (5 × `FunctionOnlyReturningConstant`, 8 × `NamedLiteralArgument`, 14 × `StubsInMockBlock`); записи `FinalCommand*` не трогать.
- [x] 4. Запустить `grep -c DoneCommand scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `:0` у обоих; `grep -rn "task.command.DoneCommand" scripts --include='*.kt'` — пусто
- [x] 5. Запустить `./gradlew :scripts:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит

### Приёмка
- [x] `task done` — Clikt-команда графа: `TaskComponentSpec` зелёный против `task --help`
- [x] Крайний случай: `task done 5` — ошибка Clikt, код 2 (`DoneCommandSpec`)
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Последний блок, критерии цели из «Обзора»:
  - [x] тест набора команд против `task --help` зелёный
  - [x] в бейзлайнах `:scripts` нет записей `DoneCommand`
  - [x] статус — `TaskLifecycle.decideOnDone`, отказы — `Rules`, из `task/<N>-final` удаляется long-ветка — `DoneFactsSpec`
  - [x] ручная проверка — «После завершения» — ✋ вручную: не автоматизируется, проверяет человек

## Открыто
- Нет

## После завершения
- Ручная проверка на тестовой задаче после слияния её PR:
  - основная папка, PR с `Closes`: `task done` → строки `dev обновлён до origin/dev`, `ветка task/<N>-<slug> удалена`, `#<N> → Done`; ветки локально нет, карточка в Done;
  - своя копия `.worktrees/<slug>`, PR с `Part of`: заметка `#<N> открыта — не последний PR задачи, статус остаётся`, `worktree отсоединён на origin/dev, dev не тронут`, последней — `копия … удалена — текущей папки больше нет`; папки копии нет;
  - из `task/<N>-final` в копии long-ветки: удалены `task/<N>-final`, `long/<N>-…` локально и в `origin` (`git ls-remote --heads origin 'long/<N>-*'` — пусто), задача в Done, копия удалена.
