# Команда final по схеме ядра

**Цель:** перевести `task final <N>` на схему ядра: решение — в `:core` (`FinalRequest`, `FinalFacts`, `collectFinalFacts`, `decideFinal`), в `:app` — тонкая Clikt-команда с `runDecision`; старую `FinalCommand`, её спеки и бейзлайн-записи удалить.
**Архитектура:** схема `pr` (#325): запрос → `collect…Facts(source)` → `decide…` → `runDecision`. Ветка final готовится действиями `CreateBranch`/`SwitchBranch`/`MergeInto` (конфликт — отказ обработчика, код 1), публикация — общей функцией ядра, вынесенной из `decidePr`; PR открывается не черновиком (`isDraft = false`); статус — `TaskLifecycle.decideOnFinal`.
**Стек:** Kotlin, Gradle-модули `:core`, `:adapters`, `:app`; Kotest `BehaviorSpec` + KotestKit, mockk; Clikt, Dagger.

---

## Ограничения
- Не трогать: `LegacyCommand` и старый разбор — их удаляет подзадача «Команды stage и update по схеме ядра, старый разбор удалён» (из задачи #210, «Не входит в задачу»).
- Без `@Suppress`; в тестах — только моки своих интерфейсов и Jimfs, без `System.*`, создания файлов и процессов (правило эпика #107, KT-KIT-3).
- Бейзлайны `:scripts` только уменьшаются; переезжает только чистый код (KT-FMT-10, KT-KIT-13).
- `PrFactsSpec` и `PrRequestSpec` остаются зелёными без правок: вынос общей цепочки не меняет поведение `task pr`.
- Тексты отказов `task pr` не меняются.

## Обзор
- Что реализуется: `task final` на схеме ядра; два новых типа действий (`BranchAction.MergeInto`, флаг `isDraft` у `CreatePullRequest`), новый метод порта фактов `getBranchAddedPaths`, общая функция публикации PR для `pr` и `final`.
- Какую проблему решает, что даёт: цепочка чтения фактов и решения `final` тестируется в ядре под порогом 100 %, а не моками `Git`/`Issues`/`Board`/`Publisher`; файлы команды уходят из бейзлайнов `:scripts`.
- Как встраивается: Clikt-команда `final` в `CliModule` (`@IntoSet`) заменяет обёртку `LegacyCommand`; строка `"final"` уходит из `LEGACY_USAGES`.
- Критерии цели:
  - тест набора команд против `task --help` (`TaskComponentSpec`, `WorkspaceComponentSpec`) зелёный;
  - в `scripts/detekt-baseline-main.xml` и `scripts/detekt-baseline-test.xml` нет записей файлов `final` (и удалённых вместе с ним `Publisher`, `CheckRunner`, `PlanArchive`, `PullRequestDraft`);
  - вручную: `task final` на тестовой задаче с long-веткой — первый запуск и повтор из `task/<N>-final`.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/FinalCommand.kt` — старая команда (удаляется); `Publisher.kt`, `CheckRunner.kt`, `PlanArchive.kt`, `PullRequestDraft.kt` рядом — после неё без пользователей;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PrFacts.kt:87-143` — `decideBody`, `createArchive`, `createPublish`: переезжают в общую функцию;
  - `scripts/core/.../task/pr/PrRequest.kt` — образец `collect…Facts`;
  - `scripts/core/.../action/BranchAction.kt`, `GitHubAction.kt:130` — действия;
  - `scripts/adapters/.../action/BranchActionHandler.kt`, `PullRequestActionHandler.kt:24-32` — обработчики;
  - `scripts/core/.../fact/GitFactSource.kt`, `scripts/adapters/.../fact/GitFacts.kt`, `.../git/GitRepository.kt:54` — порт и адаптер фактов git;
  - `scripts/app/.../cli/PrCommand.kt` — образец Clikt-команды; `graph/CliModule.kt`, `LegacyCliModule.kt`, `FlowCommandModule.kt`, `WorkspaceComponent.kt:18` — подключение;
  - `docs/commands/final.md` — документ команды.
- Паттерны: расширения `Request.collectXFacts(source)` и `XFacts.decideX(request)` (`PrRequest.kt`, `PrFacts.kt`); отказы — `Rules.findFirstRefusal`; отказ обработчика — `TaskError.Refusal` (`CheckActionHandler.kt`); Clikt-спека — табличная, `command.parse(args)` + `verifySequence` (`PrCommandSpec.kt`).
- Зависимости: груминг #164 пп. 3–5; #186 (деление действий по областям); #325 (`pr` на ядре).
- Образец `PrRequest.kt:52` (KDoc на `internal`-функции) нарушает KT-DOC-2, пишем по банку: на `internal`-декларациях — обычный комментарий «почему».
- Отклонение от текста задачи: форма `collect…Facts(source, request)` / `decide…(request, facts)` в задаче записана приблизительно; пишем как у `pr`/`start` — расширения `FinalRequest.collectFinalFacts(source)` и `FinalFacts.decideFinal(request)`.
- Пакет ядра — `task/finalpr` (по образцу `task/newtask`), а не `task/final`: слово `final` — модификатор Kotlin, в имени пакета путает читателя.

## Структура файлов
Группы по ответственности (подробно — в блоках PR):
- Действия: `BranchAction.kt` (+`MergeInto`), `GitHubAction.kt` (+`isDraft`), обработчики и их спеки.
- Факты: `GitFactSource.kt` (+`getBranchAddedPaths`), `GitFacts.kt`, `GitRepository.kt` (+`addedPathsIn`) и спеки.
- Ядро: `task/pr/PullRequestPublication.kt` (общая публикация), `task/finalpr/FinalRequest.kt` (запрос и сбор фактов), `task/finalpr/FinalFacts.kt` (факты и решение), спеки и данные.
- Оболочка: `app/.../cli/FinalCommand.kt` и спека; `CliModule.kt`, `LegacyCliModule.kt`, `WorkspaceComponent.kt`; удаляются `FlowCommandModule.kt`, `FinalCommand.kt`, `Publisher.kt`, `CheckRunner.kt`, `PlanArchive.kt`, `PullRequestDraft.kt` в `:scripts` и их спеки; `final.md`.

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — схема `pr` (#164 п. 3–4, #325); подходы не пересматривались.
- Решения:
  - `MergeInto` — в `BranchAction` (ветки задачи в локальном git): обработчик уже держит `GitBranches`, где есть `merge(ref): Boolean`; `GitActionHandler` не растёт.
  - Конфликт слияния — `TaskError.Refusal` в обработчике (код 1), текст «… затем повторите команду»: обработчик не знает номер задачи, прежний текст с `task final <N>` в нём невозможен.
  - Итоговый PR — `CreatePullRequest(isDraft = false)`: `final.md` — «сразу к ревью, не черновиком»; значение по умолчанию `true` — `pr` не меняется.
  - Планы ветки читаются из ссылки на final (метод `getBranchAddedPaths(branch, base)`), а не из `HEAD`: на повторе из long первый запуск уже убрал план из final, а `HEAD` — long, где план есть; `ArchivePlans` упал бы на отсутствующем файле. Final ещё нет — читается `origin/<long>`: от неё final создаётся.
  - Общая цепочка «шаблон тела → проверки → архив плана → push → PR» — одна функция `PullRequestPublication.decidePublication()` для `pr` и `final` (решение пользователя: абстракция, не дублирование).
  - «PR уже слит» проверяется до действий (как в `pr`): раньше `final` отказывал после push — поведение меняется (груминг #164 п. 4).
  - Дублирование осознанное: отказ «нет файла PR» (4 строки) есть и в `PrFacts`, и в `FinalFacts` — вынос в `Rules` ради двух однострочников не окупается.
  - Дублирование осознанное: slug `"final"` — приватная константа и в `FinalRequest.kt`, и в `DoneRequest.kt:7` (по ней `task done` узнаёт итоговую ветку). Общая константа потребовала бы править `DoneRequest` и его спеки — другую команду, вне объёма #210. Общая константа — отдельной задачей с согласия пользователя.
- Как вписывается в систему: `FinalCommand` (app) → `collectFinalFacts` (core, порт `FactSource`) → `decideFinal` → `runDecision` → `AdapterActionExecutor`.
- Обратная совместимость: не нужна для внутренних API; для пользователя команда та же (`task final <N> --title … --body-file … [--check …]`); меняются: неверный аргумент — ошибка Clikt (код 2), слитый PR — отказ до push, текст конфликта слияния — «затем повторите команду»; порядок отказов — «нет long-ветки» теперь после «правки в папке» (раньше до неё); повторной проверки «рабочая папка чистая» перед публикацией (была в `Publisher`) больше нет — папку читает один раз сбор фактов, а слияние с конфликтом отказывает в обработчике.
- Запасной: нет.
- Отклонено (из груминга): обобщённый `TaskCommand<R, F>` — абстракция ради одной строки, не ложится на многошаговые `pr`/`final`; сбор фактов в Clikt-команде — логика с ветвлениями в `:app`, тесты снова через граф и моки; решение в два шага — провал слияния всё равно в адаптере, второй режим запуска, двойное чтение фактов; сквозная спека команды через подменённый граф — каждый случай решения второй раз и на моках.
- Известное ограничение: на повторе из long новые планы, добавленные в long уже после первого запуска, не видны (читается final) — случай не ожидается: планы блоков уходят из long раньше.

## Технические детали
- Новые типы:
  - `BranchAction.MergeInto(branch: String, ref: String)` — влить `ref` в текущую ветку `branch`;
  - `PullRequestAction.CreatePullRequest.isDraft: Boolean = true`;
  - `GitFactSource.getBranchAddedPaths(branch: String, base: String): List<String>`; `GitRepository.addedPathsIn(branch, base)` — `git diff --name-only --diff-filter=A <base>...<branch>`;
  - `PullRequestPublication` (internal) и `decidePublication(): Decision`;
  - `FinalRequest(issue, title, bodyPath, checks)`, `FinalFacts(workspace, longBranch, finalBranch, pullRequest, task, plans, body)`.
- Поток `final` (первый запуск из long): `CreateBranch(task/N-final, origin/long/N-…)` → `ArchivePlans` (если есть план) → `RunCheck…` → `PushBranch(task/N-final)` → `CreatePullRequest(base = dev, isDraft = false)` → `MoveCard(In review)`. Повтор: `[SwitchBranch]` → `MergeInto(task/N-final, origin/long/N-…)` → … → `UpdatePullRequest` → `MoveCard`.
- Порядок чтения фактов (`verifySequence`): `getWorkspace`, `findLongBranch(N)`, `getBranch(final)`, `findPullRequest(final)`, `getTask(N)`, `getBranchAddedPaths(ссылка, origin/dev)`, `findFileText` по планам, `findFileText(файл PR)`. Запуск не из long/final этой задачи — только `getWorkspace`; нет long-ветки — `getWorkspace`, `findLongBranch`.
- Отказы `decideFinal` по порядку: не та ветка → правки в папке → нет long-ветки → PR слит → нет файла PR; затем отказ шаблона тела (`PrBody`) из общей публикации.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: Действие `MergeInto` — влить long-ветку в текущую
  - [x] Задача 1: `BranchAction.MergeInto`
  - [x] Задача 2: обработчик `MergeInto` с отказом при конфликте
  - [x] Приёмка
- PR 2: PR открывается не черновиком по флагу `isDraft`
  - [ ] Задача 3: `isDraft` в `CreatePullRequest`
  - [ ] Задача 4: обработчик передаёт `isDraft` в `gh`
  - [ ] Приёмка
- PR 3: Порт читает файлы, добавленные в произвольной ветке
  - [ ] Задача 5: `GitRepository.addedPathsIn`
  - [ ] Задача 6: `getBranchAddedPaths` в порту и `GitFacts`
  - [ ] Приёмка
- PR 4: Решение `final` в ядре на общей публикации PR
  - [ ] Задача 7: `PullRequestPublication` вынесена из `decidePr`
  - [ ] Задача 8: `FinalRequest` и `collectFinalFacts`
  - [ ] Задача 9: `FinalFacts` и `decideFinal`
  - [ ] Приёмка
- PR 5: Команда `final` на Clikt заменяет старую
  - [ ] Задача 10: Clikt-команда `FinalCommand`
  - [ ] Задача 11: подключение и удаление старой команды, `Publisher` и бейзлайнов
  - [ ] Задача 12: `final.md`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- [ ] Ручная проверка `task final` на тестовой задаче с long-веткой: первый запуск и повтор из `task/<N>-final`.
- [ ] Обновить задачу #210 на GitHub (критерии готовности).

---

## PR 1: Действие `MergeInto` — влить long-ветку в текущую
**Объём:** `core/.../action/BranchAction.kt`, `BranchActionSpec.kt`, `BranchActionSpecData.kt`; `adapters/.../action/BranchActionHandler.kt`, `BranchActionHandlerSpec.kt`, `BranchActionHandlerSpecData.kt`; ≈ 6 файлов. Долгая ветка: `:adapters` не собирается между коммитами задач 1 и 2 (исчерпывающий `when` обработчика) — проверки задачи 1 только для `:core`, после задачи 2 — оба модуля.

Пути ниже: `core` = `scripts/core/src/{main,test}/kotlin/io/github/nakulov/standards/action/`; `adapters` = `scripts/adapters/src/{main,test}/kotlin/io/github/nakulov/standards/task/action/`.

### Задача 1: `BranchAction.MergeInto`
- Изменить: `core/main/BranchAction.kt` — после `SwitchBranch` (строка ≈ 46) новое действие.
- Изменить: `core/test/BranchActionSpec.kt`, `BranchActionSpecData.kt` — случаи описания, отчёта, «удаляющее».

- [x] 1. Падающий тест. В `BranchActionSpecData.kt` после `TASK_BRANCH_SWITCH_REPORT` добавить константы и фабрику, в `BranchActionSpec.kt` — по случаю в три `withGivens` сразу после случая `makeTaskBranchSwitch()`:
  ```kotlin
  // BranchActionSpecData.kt
  const val TASK_BRANCH_MERGE_REF = "origin/long/5-big"
  const val TASK_BRANCH_MERGE_DESCRIPTION = "влить origin/long/5-big в task/13-task-scripts"
  const val TASK_BRANCH_MERGE_REPORT = "origin/long/5-big влита в task/13-task-scripts"

  fun makeTaskMerge(): BranchAction.MergeInto {
      return BranchAction.MergeInto(branch = TASK_BRANCH_NAME, ref = TASK_BRANCH_MERGE_REF)
  }
  ```
  ```kotlin
  // BranchActionSpec.kt — в «строка вместо выполнения»
  case(arg1 = makeTaskMerge(), arg2 = TASK_BRANCH_MERGE_DESCRIPTION),
  // в «строка после выполнения»
  case(arg1 = makeTaskMerge(), arg2 = TASK_BRANCH_MERGE_REPORT),
  // в «удаляющее»
  case(arg1 = makeTaskMerge(), arg2 = false),
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*BranchActionSpec*'` — падает: `Unresolved reference: MergeInto`.
- [x] 3. Минимальный код. В `BranchAction.kt` после `SwitchBranch`:
  ```kotlin
      /**
       * Влить [ref] в текущую ветку [branch]. Конфликт слияния — отказ обработчика; незавершённое слияние остаётся
       * пользователю.
       */
      data class MergeInto(
          val branch: String,
          val ref: String,
      ) : BranchAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "влить $ref в $branch"
          }

          override fun report(): String {
              return "$ref влита в $branch"
          }
      }
  ```
  В KDoc интерфейса (строки 3-7) после слов «переключить» добавить «влить»: «создать, переключить, влить, перемотать, …».
- [x] 4. Запустить `./gradlew :core:test --tests '*BranchActionSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (detekt, покрытие 100 %).
- [x] 6. Коммит — `task commit` с файлами `BranchAction.kt`, `BranchActionSpec.kt`, `BranchActionSpecData.kt`.

### Задача 2: обработчик `MergeInto` с отказом при конфликте
- Изменить: `adapters/main/BranchActionHandler.kt:23-37` — ветка `when` и приватная функция.
- Изменить: `adapters/test/BranchActionHandlerSpec.kt`, `BranchActionHandlerSpecData.kt`.

- [x] 1. Падающий тест. В `BranchActionHandlerSpecData.kt`:
  ```kotlin
  const val MERGE_HANDLER_REF = "origin/long/5-big"
  const val MERGE_HANDLER_REFUSAL = "слияние origin/long/5-big в task/13-task-scripts не прошло — разрешите " +
      "конфликт и закоммитьте или проверьте, что origin/long/5-big существует; затем повторите команду"

  fun makeHandlerMerge(): BranchAction.MergeInto {
      return BranchAction.MergeInto(branch = START_HANDLER_BRANCH, ref = MERGE_HANDLER_REF)
  }
  ```
  В `BranchActionHandlerSpec.kt` добавить импорты `io.github.nakulov.kotestkit.shouldThrowWithMessageTest`, `io.github.nakulov.standards.task.cli.TaskError`, `io.mockk.every` и после given «переключение на ветку»:
  ```kotlin
      given(name = "слияние long-ветки прошло") {
          every { branches.merge(MERGE_HANDLER_REF) } returns true
          `when` {
              handler.perform(makeHandlerMerge())
              then {
                  verifySequence { branches.merge(MERGE_HANDLER_REF) }
              }
          }
      }

      shouldThrowWithMessageTest<TaskError.Refusal>(message = MERGE_HANDLER_REFUSAL) {
          every { branches.merge(MERGE_HANDLER_REF) } returns false
          handler.perform(makeHandlerMerge())
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*BranchActionHandlerSpec*'` — падает: компиляция, `'when' expression must be exhaustive, add necessary 'is MergeInto' branch`.
- [x] 3. Минимальный код. В `BranchActionHandler.kt` импорт `io.github.nakulov.standards.task.cli.TaskError`, в `when` после `SwitchBranch`:
  ```kotlin
              is BranchAction.MergeInto -> mergeInto(action)
  ```
  и приватная функция после `addBranch`:
  ```kotlin
      // Конфликт — отказ (код 1): процесс не пускает, программа не сломалась; слияние остаётся пользователю.
      private fun mergeInto(action: BranchAction.MergeInto) {
          if (branches.merge(action.ref)) return
          throw TaskError.Refusal(
              message = "слияние ${action.ref} в ${action.branch} не прошло — разрешите конфликт и закоммитьте " +
                  "или проверьте, что ${action.ref} существует; затем повторите команду",
          )
      }
  ```
  В KDoc класса (строки 11-15) в перечень действий добавить «влить», а последнюю строку «Сбой git идёт дальше без обёртки.» заменить на «Сбой git идёт дальше без обёртки, кроме конфликта слияния — это отказ.».
- [x] 4. Запустить `./gradlew :adapters:test --tests '*BranchActionHandlerSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :adapters:check :core:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `BranchActionHandler.kt`, `BranchActionHandlerSpec.kt`, `BranchActionHandlerSpecData.kt`.

### Приёмка
- [x] Что даёт этот PR — проверено: `MergeInto` выполняется обработчиком, конфликт — `Refusal` с кодом 1.
- [x] Крайние случаи обработаны: слияние не прошло — отказ; прошло — без вывода.
- [x] Полный набор тестов зелёный: `./gradlew build`.

---

## PR 2: PR открывается не черновиком по флагу `isDraft`
**Объём:** `core/.../action/GitHubAction.kt`, `GitHubActionSpec.kt`, `GitHubActionSpecData.kt`; `adapters/.../action/PullRequestActionHandler.kt`, `PullRequestActionHandlerSpec.kt`, `PullRequestActionHandlerSpecData.kt`; ≈ 6 файлов.

### Задача 3: `isDraft` в `CreatePullRequest`
- Изменить: `core/main/GitHubAction.kt:130-147` — поле и строки.
- Изменить: `core/test/GitHubActionSpec.kt`, `GitHubActionSpecData.kt:193-211`.

- [ ] 1. Падающий тест. В `GitHubActionSpecData.kt` после `PULL_REQUEST_ACTION_READY_REPORT`:
  ```kotlin
  const val PULL_REQUEST_ACTION_CREATE_READY_DESCRIPTION = "открыть PR из task/208-pr-core в dev"
  const val PULL_REQUEST_ACTION_CREATE_READY_REPORT = "PR из task/208-pr-core в dev открыт"
  ```
  и после `makePrCoreCreate()`:
  ```kotlin
  fun makePrCoreCreateReady(): GitHubAction.PullRequestAction.CreatePullRequest {
      return GitHubAction.PullRequestAction.CreatePullRequest(
          base = "dev",
          head = PULL_REQUEST_ACTION_HEAD,
          title = PULL_REQUEST_ACTION_TITLE,
          body = PULL_REQUEST_ACTION_BODY,
          isDraft = false,
      )
  }
  ```
  В `GitHubActionSpec.kt` — по случаю сразу после случая `makePrCoreCreate()` в «строка вместо выполнения» (стр. 42), «строка после выполнения» (стр. 70) и «удаляющее» (стр. 99):
  ```kotlin
  case(arg1 = makePrCoreCreateReady(), arg2 = PULL_REQUEST_ACTION_CREATE_READY_DESCRIPTION),
  case(arg1 = makePrCoreCreateReady(), arg2 = PULL_REQUEST_ACTION_CREATE_READY_REPORT),
  case(arg1 = makePrCoreCreateReady(), arg2 = false),
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Cannot find a parameter with this name: isDraft`.
- [ ] 3. Минимальный код. В `GitHubAction.kt` заменить блок `CreatePullRequest`:
  ```kotlin
          /**
           * Открыть PR из [head] в [base] с заголовком [title] и телом [body]: [isDraft] — черновик, иначе сразу к
           * ревью.
           */
          data class CreatePullRequest(
              val base: String,
              val head: String,
              val title: String,
              val body: String,
              val isDraft: Boolean = true,
          ) : PullRequestAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return if (isDraft) "открыть черновик PR из $head в $base" else "открыть PR из $head в $base"
              }

              override fun report(): String {
                  return if (isDraft) "PR (черновик) из $head в $base открыт" else "PR из $head в $base открыт"
              }
          }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — зелёный.
- [ ] 5. Запустить `./gradlew :core:check` — зелёный.
- [ ] 6. Коммит — `GitHubAction.kt`, `GitHubActionSpec.kt`, `GitHubActionSpecData.kt`.

### Задача 4: обработчик передаёт `isDraft` в `gh`
- Изменить: `adapters/main/PullRequestActionHandler.kt:24-32` — `draft = action.isDraft`.
- Изменить: `adapters/test/PullRequestActionHandlerSpec.kt`, `PullRequestActionHandlerSpecData.kt`.

- [ ] 1. Падающий тест. В `PullRequestActionHandlerSpecData.kt`:
  ```kotlin
  fun makeHandlerCreateReady(): PullRequestAction.CreatePullRequest {
      return PullRequestAction.CreatePullRequest(
          base = PR_HANDLER_BASE,
          head = PR_HANDLER_HEAD,
          title = PR_HANDLER_TITLE,
          body = PR_HANDLER_BODY,
          isDraft = false,
      )
  }
  ```
  В `PullRequestActionHandlerSpec.kt` после given «открыть черновик PR…»:
  ```kotlin
      given(name = "открыть PR сразу к ревью: итог — ссылка из gh") {
          every {
              pullRequests.create(
                  base = PR_HANDLER_BASE,
                  head = PR_HANDLER_HEAD,
                  title = PR_HANDLER_TITLE,
                  body = PR_HANDLER_BODY,
                  draft = false,
              )
          } returns PR_HANDLER_URL
          `when` {
              val result = handler.perform(makeHandlerCreateReady())
              then {
                  result shouldBe PR_HANDLER_URL
                  verifySequence {
                      pullRequests.create(
                          base = PR_HANDLER_BASE,
                          head = PR_HANDLER_HEAD,
                          title = PR_HANDLER_TITLE,
                          body = PR_HANDLER_BODY,
                          draft = false,
                      )
                  }
              }
          }
      }
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*PullRequestActionHandlerSpec*'` — падает: мок `pullRequests.create(… draft = false)` не вызывался, вызван с `draft = true` (`verifySequence` / `no answer found`).
- [ ] 3. Минимальный код. В `PullRequestActionHandler.kt` заменить `draft = true,` на `draft = action.isDraft,`.
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*PullRequestActionHandlerSpec*'` — зелёный.
- [ ] 5. Запустить `./gradlew :adapters:check :core:check` — зелёный.
- [ ] 6. Коммит — `PullRequestActionHandler.kt`, `PullRequestActionHandlerSpec.kt`, `PullRequestActionHandlerSpecData.kt`.

### Приёмка
- [ ] Что даёт этот PR — проверено: `task pr` по-прежнему открывает черновик (значение по умолчанию), `isDraft = false` доходит до `gh`.
- [ ] Крайние случаи обработаны: `PrFactsSpec` и `PrCommandSpec` зелёные без правок.
- [ ] Полный набор тестов зелёный: `./gradlew build`.

---

## PR 3: Порт читает файлы, добавленные в произвольной ветке
**Объём:** `core/.../fact/GitFactSource.kt`; `adapters/.../git/GitRepository.kt`, `GitRepositorySpec.kt`; `adapters/.../fact/GitFacts.kt`, `GitFactsSpec.kt`, `GitFactsSpecData.kt`; 6 файлов. Порт и реализация `GitFacts` добавляются одним коммитом (задача 6), поэтому `:adapters` собирается после каждого коммита.

### Задача 5: `GitRepository.addedPathsIn`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitRepository.kt:53-56`.
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/git/GitRepositorySpec.kt:71`.

- [ ] 1. Падающий тест. В `GitRepositorySpec.kt` после теста `addedPaths` (стр. 70-75) — имя задаётся явно: ожидаемое значение совпадает с соседним тестом, Kotest не допускает одинаковые имена:
  ```kotlin
      shouldReturnTest(
          expected = listOf(element = "plans/p.md"),
          options = TestOptions(name = "добавленные файлы ветки: origin/task/13-final"),
      ) {
          every {
              command.readLines(
                  args = listOf(
                      "diff",
                      "--name-only",
                      "--diff-filter=A",
                      "origin/dev...origin/task/13-final",
                  ),
              )
          } returns listOf(element = "plans/p.md")
          repository.addedPathsIn(branch = "origin/task/13-final", base = "origin/dev")
      }
  ```
  Добавить импорт `io.github.nakulov.kotestkit.TestOptions`, если его нет.
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*GitRepositorySpec*'` — падает: `Unresolved reference: addedPathsIn`.
- [ ] 3. Минимальный код. В `GitRepository.kt` над классом (константы в файле нет; литерал `"HEAD"` сейчас в `hasCommits()`, стр. 50, — заменить на константу, чтобы значение не жило в двух местах, KT-CLASS-3):
  ```kotlin
  private const val HEAD = "HEAD"
  ```
  в `hasCommits()`: `return command.hasRef(ref = HEAD)`; и заменить `addedPaths`:
  ```kotlin
      /** Файлы, добавленные в ветке относительно общего предка с [base]. */
      fun addedPaths(base: String): List<String> {
          return addedPathsIn(branch = HEAD, base = base)
      }

      /** Файлы, добавленные в [branch] — любой ссылке git — относительно общего предка с [base]. */
      fun addedPathsIn(branch: String, base: String): List<String> {
          return command.readLines(args = listOf("diff", "--name-only", "--diff-filter=A", "$base...$branch"))
      }
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*GitRepositorySpec*'` — зелёный (старый тест `addedPaths` проходит: та же команда `origin/dev...HEAD`).
- [ ] 5. Запустить `./gradlew :adapters:check` — зелёный.
- [ ] 6. Коммит — `GitRepository.kt`, `GitRepositorySpec.kt`.

### Задача 6: `getBranchAddedPaths` в порту и `GitFacts`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt:24` — метод порта.
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:71-73` — реализация.
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt:122-125`, `GitFactsSpecData.kt:16`.

- [ ] 1. Падающий тест. В `GitFactsSpecData.kt` после `ADDED_BASE`:
  ```kotlin
  const val ADDED_BRANCH = "origin/task/13-final"
  ```
  В `GitFactsSpec.kt` после теста `getAddedPaths` (стр. 122-125):
  ```kotlin
      shouldReturnTest(
          expected = makeAddedPaths(),
          options = TestOptions(name = "файлы, добавленные в ветке: $ADDED_BRANCH"),
      ) {
          every { repository.addedPathsIn(ADDED_BRANCH, ADDED_BASE) } returns makeAddedPaths()
          git.getBranchAddedPaths(ADDED_BRANCH, ADDED_BASE)
      }
  ```
  Импорт `io.github.nakulov.kotestkit.TestOptions`, если его нет.
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — падает: `Unresolved reference: getBranchAddedPaths`.
- [ ] 3. Минимальный код. В `GitFactSource.kt` после `getAddedPaths`:
  ```kotlin

      /**
       * Файлы, добавленные в [branch] — локальной ветке или `origin/…` — относительно общего предка с [base]: планы
       * ветки, которой нет в рабочей папке, например итоговой ветки `task final`.
       */
      fun getBranchAddedPaths(branch: String, base: String): List<String>
  ```
  В `GitFacts.kt` после `getAddedPaths`:
  ```kotlin
      override fun getBranchAddedPaths(branch: String, base: String): List<String> {
          return repository.addedPathsIn(branch, base)
      }
  ```
  `AdapterFactSource` делегирует `GitFactSource by git` — правок не нужно.
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — зелёный.
- [ ] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — зелёный (`TooManyFunctions` для `GitFacts` — не превышен; если превысит — остановиться: новый порт области, не рост существующего).
- [ ] 6. Коммит — `GitFactSource.kt`, `GitFacts.kt`, `GitFactsSpec.kt`, `GitFactsSpecData.kt`.

### Приёмка
- [ ] Что даёт этот PR — проверено: порт читает добавленные файлы произвольной ссылки, `getAddedPaths` не изменился.
- [ ] Крайние случаи обработаны: `PrRequestSpec` и `GitRepositorySpec` (старый тест) зелёные.
- [ ] Полный набор тестов зелёный: `./gradlew build`.

---

## PR 4: Решение `final` в ядре на общей публикации PR
**Объём:** `core/.../task/pr/PullRequestPublication.kt`, `PullRequestPublicationSpec.kt`, `PullRequestPublicationSpecData.kt`, `PrFacts.kt`; `core/.../task/finalpr/FinalRequest.kt`, `FinalRequestSpec.kt`, `FinalRequestSpecData.kt`, `FinalFacts.kt`, `FinalFactsSpec.kt`, `FinalFactsSpecData.kt`; 10 файлов. Блок не подключён к команде: решение готово и покрыто, команда — в PR 5.

Пути: `main` = `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/`, `test` = `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/`.

### Задача 7: `PullRequestPublication` вынесена из `decidePr`
- Создать: `main/pr/PullRequestPublication.kt` — общая публикация: тело по шаблону, уборка планов, проверки, push, PR; вход `PullRequestPublication.decidePublication(): Decision`.
- Изменить: `main/pr/PrFacts.kt:17-20,86-143` — `decideBody` собирает `PullRequestPublication`; `createArchive`, `createPublish` и константы `DONE_FOLDER`, `TITLE_SEPARATOR` переезжают.
- Создать: `test/pr/PullRequestPublicationSpec.kt`, `PullRequestPublicationSpecData.kt`.

- [ ] 1. Падающий тест. `PullRequestPublicationSpecData.kt` (формат тела — как у `PR_TEXT`/`PR_CLOSES_BODY` в `PrFactsSpecData.kt`):
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
  import io.github.nakulov.standards.fact.PullRequestFacts

  const val PUBLICATION_HEAD = "task/13-final"
  const val PUBLICATION_BASE = "dev"
  const val PUBLICATION_TITLE = "Итоговый PR"
  const val PUBLICATION_LINK = "Closes #13"
  const val PUBLICATION_CHECK = "./gradlew build"
  const val PUBLICATION_MAIN_ROOT = "/repo"
  const val PUBLICATION_DONE_FOLDER = "/repo/plans/done"
  const val PUBLICATION_PLAN_PATH = "plans/big.md"
  const val PUBLICATION_PLAN_TEXT = "# Большая задача\n"
  const val PUBLICATION_ARCHIVE_MESSAGE = "Убрать план: Большая задача"
  const val PUBLICATION_PR_NUMBER = 321
  const val PUBLICATION_TEXT = "Closes #\n\n## Проверки\n**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"
  const val PUBLICATION_BODY = "Closes #13\n\n## Проверки\n**Автоматически:**\n- `./gradlew build` — прошла\n" +
      "**Вручную:**\n- [ ] Нет.\n"
  const val PUBLICATION_NO_AUTOMATIC_TEXT = "## Проверки\n**Вручную:**\n- [ ] Нет.\n"
  const val PUBLICATION_NO_AUTOMATIC_REFUSAL = "в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR"

  // internal: PullRequestPublication — internal-тип, публичная функция не может его вернуть; класс не открываем —
  // он нужен только ядру.
  internal fun makeNewDraftPublication(): PullRequestPublication {
      return makePublication(
          text = PUBLICATION_TEXT,
          plans = emptyList(),
          pullRequest = null,
          isDraft = true,
      )
  }

  internal fun makeNewReadyPublication(): PullRequestPublication {
      return makePublication(
          text = PUBLICATION_TEXT,
          plans = listOf(makePublicationPlan()),
          pullRequest = null,
          isDraft = false,
      )
  }

  internal fun makeOpenPublication(): PullRequestPublication {
      return makePublication(
          text = PUBLICATION_TEXT,
          plans = emptyList(),
          pullRequest = makePublicationPullRequest(),
          isDraft = false,
      )
  }

  internal fun makeNoAutomaticPublication(): PullRequestPublication {
      return makePublication(
          text = PUBLICATION_NO_AUTOMATIC_TEXT,
          plans = emptyList(),
          pullRequest = null,
          isDraft = true,
      )
  }

  fun makeNewDraftPublicationDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              makePublicationCheck(),
              makePublicationPush(),
              PullRequestAction.CreatePullRequest(
                  base = PUBLICATION_BASE,
                  head = PUBLICATION_HEAD,
                  title = PUBLICATION_TITLE,
                  body = PUBLICATION_BODY,
              ),
          ),
      )
  }

  fun makeNewReadyPublicationDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              GitAction.ArchivePlans(
                  paths = listOf(PUBLICATION_PLAN_PATH),
                  doneFolder = PUBLICATION_DONE_FOLDER,
                  message = PUBLICATION_ARCHIVE_MESSAGE,
              ),
              makePublicationCheck(),
              makePublicationPush(),
              PullRequestAction.CreatePullRequest(
                  base = PUBLICATION_BASE,
                  head = PUBLICATION_HEAD,
                  title = PUBLICATION_TITLE,
                  body = PUBLICATION_BODY,
                  isDraft = false,
              ),
          ),
      )
  }

  fun makeOpenPublicationDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              makePublicationCheck(),
              makePublicationPush(),
              PullRequestAction.UpdatePullRequest(
                  number = PUBLICATION_PR_NUMBER,
                  head = PUBLICATION_HEAD,
                  title = PUBLICATION_TITLE,
                  body = PUBLICATION_BODY,
              ),
          ),
      )
  }

  fun makeNoAutomaticPublicationDecision(): Decision {
      return Decision.Refused(text = PUBLICATION_NO_AUTOMATIC_REFUSAL)
  }

  private fun makePublication(
      text: String,
      plans: List<PlanFile>,
      pullRequest: PullRequestFacts?,
      isDraft: Boolean,
  ): PullRequestPublication {
      return PullRequestPublication(
          head = PUBLICATION_HEAD,
          base = PUBLICATION_BASE,
          title = PUBLICATION_TITLE,
          text = text,
          link = PUBLICATION_LINK,
          checks = listOf(PUBLICATION_CHECK),
          plans = plans,
          pullRequest = pullRequest,
          mainRoot = PUBLICATION_MAIN_ROOT,
          isDraft = isDraft,
      )
  }

  private fun makePublicationPlan(): PlanFile {
      return PlanFile(path = PUBLICATION_PLAN_PATH, text = PUBLICATION_PLAN_TEXT)
  }

  private fun makePublicationPullRequest(): PullRequestFacts {
      return PullRequestFacts(
          number = PUBLICATION_PR_NUMBER,
          isMerged = false,
          isClosingIssue = true,
      )
  }

  private fun makePublicationCheck(): Action {
      return CheckAction.RunCheck(command = PUBLICATION_CHECK)
  }

  private fun makePublicationPush(): Action {
      return GitAction.PushBranch(branch = PUBLICATION_HEAD)
  }
  ```
  `PullRequestPublicationSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class PullRequestPublicationSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "публикация: ${case.arg1}" },
          case(
              arg1 = "новый черновик без планов: проверка, отправка, PR",
              arg2 = makeNewDraftPublication(),
              arg3 = makeNewDraftPublicationDecision(),
          ),
          case(
              arg1 = "новый PR к ревью с планом: план убран первым, isDraft = false",
              arg2 = makeNewReadyPublication(),
              arg3 = makeNewReadyPublicationDecision(),
          ),
          case(
              arg1 = "открытый PR: обновление",
              arg2 = makeOpenPublication(),
              arg3 = makeOpenPublicationDecision(),
          ),
          case(
              arg1 = "текст без строки «Автоматически»: отказ шаблона",
              arg2 = makeNoAutomaticPublication(),
              arg3 = makeNoAutomaticPublicationDecision(),
          ),
      ) { name, publication, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              publication.decidePublication()
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*PullRequestPublicationSpec*'` — падает: `Unresolved reference: PullRequestPublication`.
- [ ] 3. Минимальный код. Создать `PullRequestPublication.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.PrBody

  private const val DONE_FOLDER = "plans/done"
  private const val TITLE_SEPARATOR = "; "

  // Что публикуем — общее у `task pr` и `task final`: head — ветка PR, base — её база, text — текст файла PR, link —
  // «Closes #N» или «Part of #N»; plans — планы ветки, их нужно убрать до PR; pullRequest — открытый PR ветки;
  // mainRoot — основная папка проекта, в ней копии планов; isDraft — PR открывается черновиком. Не KDoc: класс
  // internal (KT-DOC-2).
  internal data class PullRequestPublication(
      val head: String,
      val base: String,
      val title: String,
      val text: String,
      val link: String,
      val checks: List<String>,
      val plans: List<PlanFile>,
      val pullRequest: PullRequestFacts?,
      val mainRoot: String,
      val isDraft: Boolean,
  )

  // Отказ — текст не по шаблону PR: строка «что не так — что делать» уже в нём. Иначе действия по порядку: уборка
  // планов, проверки, отправка ветки, PR — новый или обновление открытого.
  internal fun PullRequestPublication.decidePublication(): Decision {
      val composed = try {
          PrBody.compose(
              text = text,
              link = link,
              checks = checks,
          )
      } catch (error: TaskError.Refusal) {
          return Decision.Refused(text = error.message.orEmpty())
      }
      val runChecks = checks.map { command -> CheckAction.RunCheck(command = command) }
      val push = GitAction.PushBranch(branch = head)
      val actions = listOfNotNull<Action>(createArchive()) + runChecks + listOf(push, createPublish(composed))
      return Decision.Proceed(actions = actions)
  }

  private fun PullRequestPublication.createArchive(): GitAction.ArchivePlans? {
      if (plans.isEmpty()) return null
      val titles = plans.joinToString(separator = TITLE_SEPARATOR) { plan -> plan.findTitle() }
      return GitAction.ArchivePlans(
          paths = plans.map { plan -> plan.path },
          doneFolder = "$mainRoot/$DONE_FOLDER",
          message = "Убрать план: $titles",
      )
  }

  private fun PullRequestPublication.createPublish(composed: String): PullRequestAction {
      val existing = pullRequest ?: return PullRequestAction.CreatePullRequest(
          base = base,
          head = head,
          title = title,
          body = composed,
          isDraft = isDraft,
      )
      return PullRequestAction.UpdatePullRequest(
          number = existing.number,
          head = head,
          title = title,
          body = composed,
      )
  }
  ```
  В `PrFacts.kt`: заменить функцию `decideBody` на
  ```kotlin
  // Текст не по шаблону — отказ публикации: строка «что не так — что делать» уже в нём.
  private fun PrFacts.decideBody(
      request: PrRequest.Publish,
      text: String,
      prBase: String,
  ): Decision {
      val issue = parseBranch().issue
      val link = if (request.isClosingIssue(prBase)) "Closes #$issue" else "Part of #$issue"
      return PullRequestPublication(
          head = workspace.currentBranch,
          base = prBase,
          title = request.title,
          text = text,
          link = link,
          checks = request.checks,
          plans = plans,
          pullRequest = pullRequest,
          mainRoot = workspace.mainRoot,
          isDraft = true,
      ).decidePublication()
  }
  ```
  удалить из файла функции `createArchive`, `createPublish`, константы `DONE_FOLDER`, `TITLE_SEPARATOR` и ставшие неиспользуемыми импорты (`CheckAction`, `GitAction`, `PrBody`, `TaskError`, при необходимости `PullRequestAction` остаётся — используется в `decideReady`).
- [ ] 4. Запустить `./gradlew :core:test --tests '*PullRequestPublicationSpec*' --tests '*PrFactsSpec*' --tests '*PrRequestSpec*'` — зелёный (поведение `pr` не изменилось).
- [ ] 5. Запустить `./gradlew :core:check` — зелёный (покрытие 100 %, `UnusedImports`).
- [ ] 6. Коммит — `PullRequestPublication.kt`, `PullRequestPublicationSpec.kt`, `PullRequestPublicationSpecData.kt`, `PrFacts.kt`.

### Задача 8: `FinalRequest` и `collectFinalFacts`
- Создать: `main/finalpr/FinalRequest.kt` — запрос и сбор фактов; вход: `FinalRequest.collectFinalFacts(source: FactSource): FinalFacts`.
- Создать: `test/finalpr/FinalRequestSpec.kt`, `FinalRequestSpecData.kt` (использует фикстуры `FinalFactsSpecData.kt` из задачи 9 — тот же пакет).
- Порядок: `FinalFacts` нужен для компиляции `FinalRequest.kt`, поэтому в этой задаче сначала создаётся только класс данных `FinalFacts` (без `decideFinal`) — шаг 3; `decideFinal` и его спека — задача 9.

- [ ] 1. Падающий тест. `FinalFactsSpecData.kt` — фикстуры для обеих спек (создаётся в этой задаче, дополняется в задаче 9):
  ```kotlin
  package io.github.nakulov.standards.task.finalpr

  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.pr.PlanFile

  const val FINAL_ISSUE = 13
  const val FINAL_ROOT = "/repo/.worktrees/big"
  const val FINAL_MAIN_ROOT = "/repo"
  const val FINAL_COMMON_DIR = "/repo/.git"
  const val FINAL_DEV = "dev"
  const val FINAL_LONG = "long/13-big"
  const val FINAL_LONG_REF = "origin/long/13-big"
  const val FINAL_BRANCH = "task/13-final"
  const val FINAL_REMOTE_BRANCH = "origin/task/13-final"
  const val FINAL_ADDED_BASE = "origin/dev"
  const val FINAL_BODY_PATH = "/work/final.md"
  const val FINAL_TITLE = "Итоговый PR"
  const val FINAL_CHECK = "./gradlew build"
  const val FINAL_PR_NUMBER = 321
  const val FINAL_PLAN_PATH = "plans/big.md"
  const val FINAL_PLAN_TEXT = "# Большая задача\n"
  const val FINAL_TEXT = "Closes #\n\n## Проверки\n**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"

  fun makeLongWorkspace(): Workspace {
      return makeFinalWorkspace(branch = FINAL_LONG, isClean = true)
  }

  fun makeFinalWorkspaceOnFinal(): Workspace {
      return makeFinalWorkspace(branch = FINAL_BRANCH, isClean = true)
  }

  fun makeFinalTask(): TaskFacts {
      return TaskFacts(
          number = FINAL_ISSUE,
          isOpen = true,
          isEpic = false,
          isResearch = false,
          openBlockers = emptyList(),
          status = Status.IN_PROGRESS,
      )
  }

  fun makeFinalLongBranch(): BranchFacts {
      return BranchFacts(name = FINAL_LONG, hasLocal = true, hasRemote = true)
  }

  fun makeNewFinalBranch(): BranchFacts {
      return BranchFacts(name = FINAL_BRANCH, hasLocal = false, hasRemote = false)
  }

  fun makeLocalFinalBranch(): BranchFacts {
      return BranchFacts(name = FINAL_BRANCH, hasLocal = true, hasRemote = true)
  }

  fun makeRemoteFinalBranch(): BranchFacts {
      return BranchFacts(name = FINAL_BRANCH, hasLocal = false, hasRemote = true)
  }

  fun makeOpenFinalPullRequest(): PullRequestFacts {
      return PullRequestFacts(number = FINAL_PR_NUMBER, isMerged = false, isClosingIssue = true)
  }

  fun makeFinalPlan(): PlanFile {
      return PlanFile(path = FINAL_PLAN_PATH, text = FINAL_PLAN_TEXT)
  }

  // Первый запуск из long: final ещё нет, план — в long, файл PR есть.
  fun makeFirstFinalFacts(): FinalFacts {
      return FinalFacts(
          workspace = makeLongWorkspace(),
          longBranch = makeFinalLongBranch(),
          finalBranch = makeNewFinalBranch(),
          task = makeFinalTask(),
          plans = listOf(makeFinalPlan()),
          body = FINAL_TEXT,
      )
  }

  // Повтор из final: план первый запуск уже убрал, PR открыт.
  fun makeRepeatFinalFacts(): FinalFacts {
      return FinalFacts(
          workspace = makeFinalWorkspaceOnFinal(),
          longBranch = makeFinalLongBranch(),
          finalBranch = makeLocalFinalBranch(),
          pullRequest = makeOpenFinalPullRequest(),
          task = makeFinalTask(),
          body = FINAL_TEXT,
      )
  }

  private fun makeFinalWorkspace(branch: String, isClean: Boolean): Workspace {
      return Workspace(
          root = FINAL_ROOT,
          mainRoot = FINAL_MAIN_ROOT,
          commonDir = FINAL_COMMON_DIR,
          isWorktree = false,
          isClean = isClean,
          changes = emptyList(),
          currentBranch = branch,
          worktrees = listOf(element = FINAL_ROOT),
      )
  }
  ```
  `FinalRequestSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.finalpr

  import io.github.nakulov.standards.fact.Workspace

  fun makeFinalRequest(): FinalRequest {
      return FinalRequest(
          issue = FINAL_ISSUE,
          title = FINAL_TITLE,
          bodyPath = FINAL_BODY_PATH,
          checks = listOf(FINAL_CHECK),
      )
  }

  fun makeDevWorkspace(): Workspace {
      return Workspace(
          root = FINAL_ROOT,
          mainRoot = FINAL_MAIN_ROOT,
          commonDir = FINAL_COMMON_DIR,
          isWorktree = false,
          isClean = true,
          changes = emptyList(),
          currentBranch = FINAL_DEV,
          worktrees = listOf(element = FINAL_ROOT),
      )
  }

  fun makeDevFinalFacts(): FinalFacts {
      return FinalFacts(workspace = makeDevWorkspace())
  }

  fun makeNoLongFinalFacts(): FinalFacts {
      return FinalFacts(workspace = makeFinalWorkspaceOnFinal())
  }

  // Final только в origin: планы читаются из origin/task/13-final.
  fun makeRemoteFinalFacts(): FinalFacts {
      return FinalFacts(
          workspace = makeLongWorkspace(),
          longBranch = makeFinalLongBranch(),
          finalBranch = makeRemoteFinalBranch(),
          task = makeFinalTask(),
          body = FINAL_TEXT,
      )
  }
  ```
  `FinalRequestSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.finalpr

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class FinalRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { getWorkspace() } returns makeLongWorkspace()
          every { findLongBranch(FINAL_ISSUE) } returns makeFinalLongBranch()
          every { getBranch(FINAL_BRANCH) } returns makeNewFinalBranch()
          every { findPullRequest(FINAL_BRANCH) } returns null
          every { getTask(FINAL_ISSUE) } returns makeFinalTask()
          every { getBranchAddedPaths(FINAL_LONG_REF, FINAL_ADDED_BASE) } returns listOf(FINAL_PLAN_PATH, "README.md")
          every { findFileText(FINAL_PLAN_PATH) } returns FINAL_PLAN_TEXT
          every { findFileText(FINAL_BODY_PATH) } returns FINAL_TEXT
      }

      given(name = "запуск не из long и не из final: только рабочая папка") {
          every { source.getWorkspace() } returns makeDevWorkspace()
          `when` {
              val facts = makeFinalRequest().collectFinalFacts(source)
              then {
                  facts shouldBe makeDevFinalFacts()
                  verifySequence { source.getWorkspace() }
              }
          }
      }

      given(name = "из final нет long-ветки: рабочая папка и поиск long") {
          every { source.getWorkspace() } returns makeFinalWorkspaceOnFinal()
          every { source.findLongBranch(FINAL_ISSUE) } returns null
          `when` {
              val facts = makeFinalRequest().collectFinalFacts(source)
              then {
                  facts shouldBe makeNoLongFinalFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findLongBranch(FINAL_ISSUE)
                  }
              }
          }
      }

      given(name = "первый запуск из long: final нет, планы — из origin/long, только файлы plans/") {
          `when` {
              val facts = makeFinalRequest().collectFinalFacts(source)
              then {
                  facts shouldBe makeFirstFinalFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findLongBranch(FINAL_ISSUE)
                      source.getBranch(FINAL_BRANCH)
                      source.findPullRequest(FINAL_BRANCH)
                      source.getTask(FINAL_ISSUE)
                      source.getBranchAddedPaths(FINAL_LONG_REF, FINAL_ADDED_BASE)
                      source.findFileText(FINAL_PLAN_PATH)
                      source.findFileText(FINAL_BODY_PATH)
                  }
              }
          }
      }

      given(name = "повтор из final: планы — из локальной final, PR открыт") {
          every { source.getWorkspace() } returns makeFinalWorkspaceOnFinal()
          every { source.getBranch(FINAL_BRANCH) } returns makeLocalFinalBranch()
          every { source.findPullRequest(FINAL_BRANCH) } returns makeOpenFinalPullRequest()
          every { source.getBranchAddedPaths(FINAL_BRANCH, FINAL_ADDED_BASE) } returns emptyList()
          `when` {
              val facts = makeFinalRequest().collectFinalFacts(source)
              then {
                  facts shouldBe makeRepeatFinalFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findLongBranch(FINAL_ISSUE)
                      source.getBranch(FINAL_BRANCH)
                      source.findPullRequest(FINAL_BRANCH)
                      source.getTask(FINAL_ISSUE)
                      source.getBranchAddedPaths(FINAL_BRANCH, FINAL_ADDED_BASE)
                      source.findFileText(FINAL_BODY_PATH)
                  }
              }
          }
      }

      given(name = "из long, final только в origin: планы — из origin/task/13-final") {
          every { source.getBranch(FINAL_BRANCH) } returns makeRemoteFinalBranch()
          every { source.getBranchAddedPaths(FINAL_REMOTE_BRANCH, FINAL_ADDED_BASE) } returns emptyList()
          `when` {
              val facts = makeFinalRequest().collectFinalFacts(source)
              then {
                  facts shouldBe makeRemoteFinalFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findLongBranch(FINAL_ISSUE)
                      source.getBranch(FINAL_BRANCH)
                      source.findPullRequest(FINAL_BRANCH)
                      source.getTask(FINAL_ISSUE)
                      source.getBranchAddedPaths(FINAL_REMOTE_BRANCH, FINAL_ADDED_BASE)
                      source.findFileText(FINAL_BODY_PATH)
                  }
              }
          }
      }
  })
  ```
  Файл PR не найден — `findFileText(FINAL_BODY_PATH)` вернёт `null` в `FinalFacts.body`; случай покрывает спека решения (задача 9, «нет файла PR») и `null`-ветка не требует отдельного перехода в `collect`.
- [ ] 2. Запустить `./gradlew :core:test --tests '*FinalRequestSpec*'` — падает: `Unresolved reference: FinalRequest` (и `FinalFacts`).
- [ ] 3. Минимальный код. `FinalFacts.kt` (пока только данные; `decideFinal` — задача 9):
  ```kotlin
  package io.github.nakulov.standards.task.finalpr

  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.task.pr.PlanFile

  /**
   * Факты `task final`: [workspace] — рабочая папка; запуск не из long-ветки или final этой задачи — других фактов
   * нет. [longBranch] — long-ветка задачи, `null` — её нет; [finalBranch] — итоговая ветка (может не существовать);
   * [pullRequest] — PR итоговой ветки; [task] — задача, из неё берётся статус; [plans] — планы итоговой ветки, их
   * нужно убрать до PR; [body] — текст файла PR, `null` — файла нет.
   */
  data class FinalFacts(
      val workspace: Workspace,
      val longBranch: BranchFacts? = null,
      val finalBranch: BranchFacts? = null,
      val pullRequest: PullRequestFacts? = null,
      val task: TaskFacts? = null,
      val plans: List<PlanFile> = emptyList(),
      val body: String? = null,
  )
  ```
  `FinalRequest.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.finalpr

  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.task.git.BranchName
  import io.github.nakulov.standards.task.pr.PlanFile

  private const val FINAL_SLUG = "final"

  /**
   * Аргументы `task final`: [issue] — номер long-задачи, [title] — заголовок PR, [bodyPath] — файл текста PR,
   * абсолютный путь; [checks] — команды проверок по порядку.
   */
  data class FinalRequest(
      val issue: Int,
      val title: String,
      val bodyPath: String,
      val checks: List<String>,
  ) {

      /** Итоговая ветка `task/<N>-final`: по её slug `task done` узнаёт, что удалить вместе с long-веткой. */
      fun createFinalBranch(): String {
          return BranchName(issue = issue, slug = FINAL_SLUG, long = false).toString()
      }
  }

  // Команду зовут из long-ветки этой задачи или из её итоговой ветки.
  internal fun FinalRequest.isLaunchBranch(current: String): Boolean {
      if (current == createFinalBranch()) return true
      val branch = BranchName.parse(current) ?: return false
      return branch.long && branch.issue == issue
  }

  /**
   * Факты решения [decideFinal]. Запуск не из long-ветки или final этой задачи — только рабочая папка; нет long-ветки —
   * рабочая папка и поиск ветки.
   */
  fun FinalRequest.collectFinalFacts(source: FactSource): FinalFacts {
      val workspace = source.getWorkspace()
      if (!isLaunchBranch(workspace.currentBranch)) return FinalFacts(workspace = workspace)
      val longBranch = source.findLongBranch(issue) ?: return FinalFacts(workspace = workspace)
      val finalName = createFinalBranch()
      val finalBranch = source.getBranch(finalName)
      val pullRequest = source.findPullRequest(finalName)
      return FinalFacts(
          workspace = workspace,
          longBranch = longBranch,
          finalBranch = finalBranch,
          pullRequest = pullRequest,
          task = source.getTask(issue),
          plans = collectPlans(source, longBranch, finalBranch),
          body = source.findFileText(bodyPath),
      )
  }

  // Планы — из итоговой ветки: на повторе первый запуск уже убрал план из неё, а в long он остался, и уборка упала бы
  // на отсутствующем файле. Итоговой ветки нет — она создаётся от origin/long, оттуда и читаем.
  private fun collectPlans(
      source: FactSource,
      longBranch: BranchFacts,
      finalBranch: BranchFacts,
  ): List<PlanFile> {
      return source.getBranchAddedPaths(findPlansRef(longBranch, finalBranch), BranchAction.DEV_BASE)
          .filter { path -> PlanFile.isPlanPath(path) }
          .map { path -> PlanFile(path = path, text = source.findFileText(path)) }
  }

  private fun findPlansRef(longBranch: BranchFacts, finalBranch: BranchFacts): String {
      return when {
          finalBranch.hasLocal -> finalBranch.name
          finalBranch.hasRemote -> "origin/${finalBranch.name}"
          else -> "origin/${longBranch.name}"
      }
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*FinalRequestSpec*'` — зелёный.
- [ ] 5. Запустить `./gradlew :core:detekt` — зелёный. Порог покрытия (`:core:check`) здесь не проверяется: ветки `isLaunchBranch` «чужая long» и «ветка задачи, но не final» покрывает спека решения из задачи 9; `:core:check` — на шаге 5 задачи 9. Коммит задачи 8 без полного `:core:check` — осознанно: блок мёржится целиком, а проверка модуля на нём — в конце задачи 9.
- [ ] 6. Коммит — `FinalRequest.kt`, `FinalFacts.kt`, `FinalRequestSpec.kt`, `FinalRequestSpecData.kt`, `FinalFactsSpecData.kt`.

### Задача 9: `FinalFacts` и `decideFinal`
- Изменить: `main/finalpr/FinalFacts.kt` — добавить `decideFinal(request)` и приватные функции.
- Создать: `test/finalpr/FinalFactsSpec.kt`; дополнить `FinalFactsSpecData.kt`.

- [ ] 1. Падающий тест. В `FinalFactsSpecData.kt` к импортам добавить:
  ```kotlin
  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
  ```
  (`Status` уже импортирован в задаче 8) и в конец файла добавить (всё `const`/`make…`, без логики):
  ```kotlin
  const val FINAL_BODY = "Closes #13\n\n## Проверки\n**Автоматически:**\n- `./gradlew build` — прошла\n" +
      "**Вручную:**\n- [ ] Нет.\n"
  const val FINAL_DONE_FOLDER = "/repo/plans/done"
  const val FINAL_ARCHIVE_MESSAGE = "Убрать план: Большая задача"
  const val FINAL_WRONG_BRANCH_DEV = "task final 13 запускается из long/13-… или task/13-final, сейчас «dev»"
  const val FINAL_WRONG_BRANCH_DETACHED = "task final 13 запускается из long/13-… или task/13-final, " +
      "сейчас «HEAD отсоединён»"
  const val FINAL_WRONG_BRANCH_OTHER_LONG = "task final 13 запускается из long/13-… или task/13-final, " +
      "сейчас «long/14-other»"
  const val FINAL_WRONG_BRANCH_TASK = "task final 13 запускается из long/13-… или task/13-final, " +
      "сейчас «task/13-big»"
  const val FINAL_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
  const val FINAL_NO_LONG_TEXT = "у задачи #13 нет long-ветки — итоговый PR не из чего собрать"
  const val FINAL_MERGED_TEXT = "PR #321 уже слит — task done"
  const val FINAL_NO_BODY_TEXT = "нет файла /work/final.md — сначала запишите текст PR по шаблону"
  const val FINAL_NO_AUTOMATIC_TEXT = "## Проверки\n**Вручную:**\n- [ ] Нет.\n"
  const val FINAL_NO_AUTOMATIC_REFUSAL = "в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR"

  fun makeFinalRefusal(text: String): Decision {
      return Decision.Refused(text = text)
  }

  fun makeOtherBranchFinalFacts(branch: String): FinalFacts {
      return FinalFacts(workspace = makeFinalWorkspace(branch = branch, isClean = true))
  }

  fun makeDirtyFinalFacts(): FinalFacts {
      return makeFirstFinalFacts().copy(workspace = makeFinalWorkspace(branch = FINAL_LONG, isClean = false))
  }

  fun makeMergedFinalFacts(): FinalFacts {
      return makeRepeatFinalFacts().copy(
          pullRequest = makeOpenFinalPullRequest().copy(isMerged = true),
      )
  }

  fun makeNoBodyFinalFacts(): FinalFacts {
      return makeFirstFinalFacts().copy(body = null)
  }

  fun makeNoAutomaticFinalFacts(): FinalFacts {
      return makeFirstFinalFacts().copy(body = FINAL_NO_AUTOMATIC_TEXT)
  }

  fun makeRemoteSwitchFinalFacts(): FinalFacts {
      return makeFirstFinalFacts().copy(
          finalBranch = makeRemoteFinalBranch(),
          pullRequest = makeOpenFinalPullRequest(),
          plans = emptyList(),
      )
  }

  fun makeLocalSwitchFinalFacts(): FinalFacts {
      return makeRepeatFinalFacts().copy(workspace = makeLongWorkspace())
  }

  // Первый запуск: ветка создаётся от origin/long и сразу на неё; план убран первым.
  fun makeFirstFinalDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.CreateBranch(branch = FINAL_BRANCH, base = FINAL_LONG_REF),
              makeFinalArchive(),
              makeFinalCheck(),
              makeFinalPush(),
              PullRequestAction.CreatePullRequest(
                  base = FINAL_DEV,
                  head = FINAL_BRANCH,
                  title = FINAL_TITLE,
                  body = FINAL_BODY,
                  isDraft = false,
              ),
              makeFinalMove(),
          ),
      )
  }

  // Повтор из final: уже на ней — только слияние; PR обновляется.
  fun makeRepeatFinalDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              makeFinalMerge(),
              makeFinalCheck(),
              makeFinalPush(),
              makeFinalUpdate(),
              makeFinalMove(),
          ),
      )
  }

  // Повтор из long при локальной final: переключение, затем слияние.
  fun makeLocalSwitchFinalDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.SwitchBranch(branch = FINAL_BRANCH),
              makeFinalMerge(),
              makeFinalCheck(),
              makeFinalPush(),
              makeFinalUpdate(),
              makeFinalMove(),
          ),
      )
  }

  // Final только в origin: тот же SwitchBranch заводит локальную с отслеживанием.
  fun makeRemoteSwitchFinalDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              BranchAction.SwitchBranch(branch = FINAL_BRANCH),
              makeFinalMerge(),
              makeFinalCheck(),
              makeFinalPush(),
              makeFinalUpdate(),
              makeFinalMove(),
          ),
      )
  }

  private fun makeFinalArchive(): Action {
      return GitAction.ArchivePlans(
          paths = listOf(FINAL_PLAN_PATH),
          doneFolder = FINAL_DONE_FOLDER,
          message = FINAL_ARCHIVE_MESSAGE,
      )
  }

  private fun makeFinalMerge(): Action {
      return BranchAction.MergeInto(branch = FINAL_BRANCH, ref = FINAL_LONG_REF)
  }

  private fun makeFinalCheck(): Action {
      return CheckAction.RunCheck(command = FINAL_CHECK)
  }

  private fun makeFinalPush(): Action {
      return GitAction.PushBranch(branch = FINAL_BRANCH)
  }

  private fun makeFinalUpdate(): Action {
      return PullRequestAction.UpdatePullRequest(
          number = FINAL_PR_NUMBER,
          head = FINAL_BRANCH,
          title = FINAL_TITLE,
          body = FINAL_BODY,
      )
  }

  private fun makeFinalMove(): Action {
      return GitHubAction.MoveCard(issue = FINAL_ISSUE, status = Status.IN_REVIEW)
  }
  ```
  `makeFinalWorkspace` в задаче 8 был `private` в том же файле — в этой же файле остаётся доступным. `FinalFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.finalpr

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class FinalFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "final: ${case.arg1}" },
          case(
              arg1 = "запуск из dev",
              arg2 = makeDevFinalFacts(),
              arg3 = makeFinalRefusal(FINAL_WRONG_BRANCH_DEV),
          ),
          case(
              arg1 = "отсоединённый HEAD",
              arg2 = makeOtherBranchFinalFacts(branch = ""),
              arg3 = makeFinalRefusal(FINAL_WRONG_BRANCH_DETACHED),
          ),
          case(
              arg1 = "long-ветка другой задачи",
              arg2 = makeOtherBranchFinalFacts(branch = "long/14-other"),
              arg3 = makeFinalRefusal(FINAL_WRONG_BRANCH_OTHER_LONG),
          ),
          case(
              arg1 = "ветка задачи, но не final",
              arg2 = makeOtherBranchFinalFacts(branch = "task/13-big"),
              arg3 = makeFinalRefusal(FINAL_WRONG_BRANCH_TASK),
          ),
          case(
              arg1 = "правки в рабочей папке",
              arg2 = makeDirtyFinalFacts(),
              arg3 = makeFinalRefusal(FINAL_DIRTY_TEXT),
          ),
          case(
              arg1 = "из final нет long-ветки",
              arg2 = makeNoLongFinalFacts(),
              arg3 = makeFinalRefusal(FINAL_NO_LONG_TEXT),
          ),
          case(
              arg1 = "PR итоговой ветки уже слит: отказ до действий",
              arg2 = makeMergedFinalFacts(),
              arg3 = makeFinalRefusal(FINAL_MERGED_TEXT),
          ),
          case(
              arg1 = "нет файла PR",
              arg2 = makeNoBodyFinalFacts(),
              arg3 = makeFinalRefusal(FINAL_NO_BODY_TEXT),
          ),
          case(
              arg1 = "текст PR без строки «Автоматически»",
              arg2 = makeNoAutomaticFinalFacts(),
              arg3 = makeFinalRefusal(FINAL_NO_AUTOMATIC_REFUSAL),
          ),
          case(
              arg1 = "первый запуск из long: ветка, план, проверка, отправка, PR не черновик, In review",
              arg2 = makeFirstFinalFacts(),
              arg3 = makeFirstFinalDecision(),
          ),
          case(
              arg1 = "повтор из final: слияние, PR обновлён",
              arg2 = makeRepeatFinalFacts(),
              arg3 = makeRepeatFinalDecision(),
          ),
          case(
              arg1 = "повтор из long, final локальная: переключение и слияние",
              arg2 = makeLocalSwitchFinalFacts(),
              arg3 = makeLocalSwitchFinalDecision(),
          ),
          case(
              arg1 = "повтор из long, final только в origin: переключение и слияние",
              arg2 = makeRemoteSwitchFinalFacts(),
              arg3 = makeRemoteSwitchFinalDecision(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideFinal(makeFinalRequest())
          }
      }
  })
  ```
  Случай «final только в origin»: в `makeRemoteSwitchFinalFacts` PR открыт — решение `UpdatePullRequest`, как в `makeRemoteSwitchFinalDecision`.
- [ ] 2. Запустить `./gradlew :core:test --tests '*FinalFactsSpec*'` — падает: `Unresolved reference: decideFinal`.
- [ ] 3. Минимальный код. В `FinalFacts.kt`: приватную константу `DETACHED` — над `data class FinalFacts` (KT-CLASS-1); к существующим импортам добавить полные:
  ```kotlin
  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.lifecycle.TaskLifecycle
  import io.github.nakulov.standards.rules.Rules
  import io.github.nakulov.standards.setup.InitialBranchFacts
  import io.github.nakulov.standards.task.pr.PullRequestPublication
  import io.github.nakulov.standards.task.pr.decidePublication
  ```
  (`BranchFacts`, `PullRequestFacts`, `TaskFacts`, `Workspace`, `PlanFile` уже импортированы в задаче 8). Над классом:
  ```kotlin
  // Тот же текст, что у приватной константы Rules: она приватна, а общий текст ради одной строки не выносим.
  private const val DETACHED = "HEAD отсоединён"
  ```
  Функции — после класса:
  ```kotlin
  /**
   * Решение `task final`. Отказ: не long-ветка и не final этой задачи, правки в рабочей папке, нет long-ветки, PR
   * итоговой ветки уже слит, нет файла PR, текст не по шаблону. Иначе: итоговая ветка — новая от `origin/long` или
   * существующая со слитой свежей long; публикация — как у `task pr`, но PR не черновик; статус — In review.
   */
  fun FinalFacts.decideFinal(request: FinalRequest): Decision {
      val refusal = Rules.findFirstRefusal(
          { findWrongBranchRefusal(request) },
          { Rules.findUncommittedRefusal(workspace) },
          { findMissingLongRefusal(request) },
          { Rules.findMergedPullRequestRefusal(pullRequest) },
          { findMissingBodyRefusal(request) },
      )
      if (refusal != null) return refusal
      return decidePublish(request)
  }

  private fun FinalFacts.findWrongBranchRefusal(request: FinalRequest): Decision.Refused? {
      val current = workspace.currentBranch
      if (request.isLaunchBranch(current)) return null
      val shown = current.ifEmpty { DETACHED }
      val launch = "long/${request.issue}-… или ${request.createFinalBranch()}"
      return Decision.Refused(text = "task final ${request.issue} запускается из $launch, сейчас «$shown»")
  }

  private fun FinalFacts.findMissingLongRefusal(request: FinalRequest): Decision.Refused? {
      if (longBranch != null) return null
      return Decision.Refused(text = "у задачи #${request.issue} нет long-ветки — итоговый PR не из чего собрать")
  }

  private fun FinalFacts.findMissingBodyRefusal(request: FinalRequest): Decision.Refused? {
      if (body != null) return null
      return Decision.Refused(text = "нет файла ${request.bodyPath} — сначала запишите текст PR по шаблону")
  }

  // Отказы выше вернулись без long-ветки, итоговой ветки и файла PR; задачу при допущенной ветке читает сбор фактов.
  private fun FinalFacts.decidePublish(request: FinalRequest): Decision {
      val long = checkNotNull(longBranch)
      val target = checkNotNull(finalBranch)
      val publication = PullRequestPublication(
          head = target.name,
          base = InitialBranchFacts.DEV,
          title = request.title,
          text = checkNotNull(body),
          link = "Closes #${request.issue}",
          checks = request.checks,
          plans = plans,
          pullRequest = pullRequest,
          mainRoot = workspace.mainRoot,
          isDraft = false,
      ).decidePublication()
      if (publication !is Decision.Proceed) return publication
      // Таблица final: любой статус — In review, отказов нет.
      val status = TaskLifecycle.decideOnFinal(request.issue, checkNotNull(task).status) as Decision.Proceed
      return Decision.Proceed(
          actions = createBranchActions(long, target) + publication.actions + status.actions,
          notes = status.notes,
      )
  }

  // Итоговой ветки нет — от свежей origin/long; есть — перейти на неё и влить свежую long.
  private fun FinalFacts.createBranchActions(long: BranchFacts, target: BranchFacts): List<Action> {
      val longRef = "origin/${long.name}"
      val merge = BranchAction.MergeInto(branch = target.name, ref = longRef)
      return when {
          !target.hasLocal && !target.hasRemote -> listOf(
              BranchAction.CreateBranch(branch = target.name, base = longRef),
          )

          workspace.currentBranch == target.name -> listOf(merge)
          else -> listOf(BranchAction.SwitchBranch(branch = target.name), merge)
      }
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*FinalFactsSpec*' --tests '*FinalRequestSpec*' --tests '*PullRequestPublicationSpec*'` — зелёный.
- [ ] 5. Запустить `./gradlew :core:check` — зелёный (покрытие `:core` 100 %: все ветки `isLaunchBranch`, `findPlansRef`, `createBranchActions` покрыты спеками). Не хватает строки — добавить случай, не снижать порог (KT-TEST-7).
- [ ] 6. Коммит — `FinalFacts.kt`, `FinalFactsSpec.kt`, `FinalFactsSpecData.kt`.

### Приёмка
- [ ] Что даёт этот PR — проверено: `decideFinal` покрывает все ветки прежней `FinalCommand` (из long, из final, повтор, конфликт — на стороне обработчика), `decidePr` не изменился.
- [ ] Крайние случаи обработаны: отсоединённый HEAD, long другой задачи, final только в origin, слитый PR.
- [ ] Полный набор тестов зелёный: `./gradlew build`.

---

## PR 5: Команда `final` на Clikt заменяет старую
**Объём:** `app/.../cli/FinalCommand.kt`, `FinalCommandSpec.kt`, `FinalCommandSpecData.kt`; `graph/CliModule.kt`, `LegacyCliModule.kt`, `WorkspaceComponent.kt`; `app/test/.../graph/WorkspaceComponentSpecData.kt`, `WorkspaceComponentSpec.kt`; `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`; `docs/commands/final.md`; 11 файлов — на один выше лимита 10; пользователь оставил 5 блоков (решение при ревью плана: шестой блок ради одного файла не нужен) (удаления не считаются: `FlowCommandModule.kt`; в `:scripts` — `FinalCommand.kt`, `FinalCommandSpec.kt`, `FinalCommandSpecData.kt`, `Publisher.kt`, `PublisherSpec.kt`, `PublisherSpecData.kt`, `CheckRunner.kt`, `CheckRunnerSpec.kt`, `PlanArchive.kt`, `PlanArchiveSpec.kt`, `PullRequestDraft.kt`, `PullRequestDraftSpec.kt`, `PullRequestDraftSpecData.kt`).

Пути: `app/main` = `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/`, `app/test` = `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/`, `legacy` = `scripts/src/{main,test}/kotlin/io/github/nakulov/standards/task/command/`.

### Задача 10: Clikt-команда `FinalCommand`
- Создать: `app/main/cli/FinalCommand.kt` — разбор аргументов в `FinalRequest` и вызов `runDecision`; вход: `task final <N> --title «…» --body-file <файл> [--check «команда»]…`.
- Создать: `app/test/cli/FinalCommandSpec.kt`, `FinalCommandSpecData.kt`.

- [ ] 1. Падающий тест. `FinalCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.lifecycle.Status

  const val FINAL_COMMAND_ISSUE = 13
  const val FINAL_COMMAND_LONG = "long/13-big"
  const val FINAL_COMMAND_LONG_REF = "origin/long/13-big"
  const val FINAL_COMMAND_BRANCH = "task/13-final"
  const val FINAL_COMMAND_ADDED_BASE = "origin/dev"
  const val FINAL_COMMAND_BODY_PATH = "/work/final.md"
  const val FINAL_COMMAND_RELATIVE_BODY = "final.md"
  const val FINAL_COMMAND_TITLE = "Итоговый PR"
  const val FINAL_COMMAND_CHECK = "./gradlew build"
  const val FINAL_COMMAND_TEXT = "Closes #\n\n## Проверки\n**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"
  const val FINAL_COMMAND_BODY = "Closes #13\n\n## Проверки\n**Автоматически:**\n- `./gradlew build` — прошла\n" +
      "**Вручную:**\n- [ ] Нет.\n"
  const val FINAL_COMMAND_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
  const val FINAL_COMMAND_CREATE_REPORT = "ветка task/13-final от origin/long/13-big"
  const val FINAL_COMMAND_CHECK_REPORT = "проверка «./gradlew build» — прошла"
  const val FINAL_COMMAND_PUSH_REPORT = "task/13-final отправлена в origin"
  const val FINAL_COMMAND_PR_REPORT = "PR из task/13-final в dev открыт"
  const val FINAL_COMMAND_URL = "https://github.com/owner/repo/pull/321"
  const val FINAL_COMMAND_MOVE_REPORT = "#13 → In review"

  fun makeDirtyFinalCommandWorkspace(): Workspace {
      return makeFinalCommandWorkspace(isClean = false, changes = listOf(element = "README.md"))
  }

  fun makeCleanFinalCommandWorkspace(): Workspace {
      return makeFinalCommandWorkspace(isClean = true, changes = emptyList())
  }

  fun makeFinalCommandLong(): BranchFacts {
      return BranchFacts(name = FINAL_COMMAND_LONG, hasLocal = true, hasRemote = true)
  }

  fun makeFinalCommandBranch(): BranchFacts {
      return BranchFacts(name = FINAL_COMMAND_BRANCH, hasLocal = false, hasRemote = false)
  }

  fun makeFinalCommandTask(): TaskFacts {
      return TaskFacts(
          number = FINAL_COMMAND_ISSUE,
          isOpen = true,
          isEpic = false,
          isResearch = false,
          openBlockers = emptyList(),
          status = Status.IN_PROGRESS,
      )
  }

  fun makeFinalCommandArgs(): List<String> {
      return listOf(
          "13",
          "--title",
          FINAL_COMMAND_TITLE,
          "--body-file",
          FINAL_COMMAND_BODY_PATH,
          "--check",
          FINAL_COMMAND_CHECK,
      )
  }

  // Файл PR от папки -C (COMMAND_DIRECTORY): тот же /work/final.md.
  fun makeRelativeFinalCommandArgs(): List<String> {
      return listOf(
          "13",
          "--title",
          FINAL_COMMAND_TITLE,
          "--body-file",
          FINAL_COMMAND_RELATIVE_BODY,
          "--check",
          FINAL_COMMAND_CHECK,
      )
  }

  fun makeNoFinalCommandArgs(): List<String> {
      return emptyList()
  }

  fun makeNoTitleFinalCommandArgs(): List<String> {
      return listOf("13", "--body-file", FINAL_COMMAND_BODY_PATH)
  }

  fun makeNoBodyFinalCommandArgs(): List<String> {
      return listOf("13", "--title", FINAL_COMMAND_TITLE)
  }

  fun makeBlankTitleFinalCommandArgs(): List<String> {
      return listOf(
          "13",
          "--title",
          " ",
          "--body-file",
          FINAL_COMMAND_BODY_PATH,
      )
  }

  fun makeWordIssueFinalCommandArgs(): List<String> {
      return listOf(
          "abc",
          "--title",
          FINAL_COMMAND_TITLE,
          "--body-file",
          FINAL_COMMAND_BODY_PATH,
      )
  }

  fun makeExtraFinalCommandArgs(): List<String> {
      return listOf(
          "13",
          "extra",
          "--title",
          FINAL_COMMAND_TITLE,
          "--body-file",
          FINAL_COMMAND_BODY_PATH,
      )
  }

  fun makeFinalCommandCreate(): Action {
      return BranchAction.CreateBranch(branch = FINAL_COMMAND_BRANCH, base = FINAL_COMMAND_LONG_REF)
  }

  fun makeFinalCommandCheck(): Action {
      return CheckAction.RunCheck(command = FINAL_COMMAND_CHECK)
  }

  fun makeFinalCommandPush(): Action {
      return GitAction.PushBranch(branch = FINAL_COMMAND_BRANCH)
  }

  fun makeFinalCommandPullRequest(): Action {
      return PullRequestAction.CreatePullRequest(
          base = "dev",
          head = FINAL_COMMAND_BRANCH,
          title = FINAL_COMMAND_TITLE,
          body = FINAL_COMMAND_BODY,
          isDraft = false,
      )
  }

  fun makeFinalCommandMove(): Action {
      return GitHubAction.MoveCard(issue = FINAL_COMMAND_ISSUE, status = Status.IN_REVIEW)
  }

  private fun makeFinalCommandWorkspace(isClean: Boolean, changes: List<String>): Workspace {
      return Workspace(
          root = COMMAND_DIRECTORY,
          mainRoot = COMMAND_DIRECTORY,
          commonDir = "/work/.git",
          isWorktree = false,
          isClean = isClean,
          changes = changes,
          currentBranch = FINAL_COMMAND_LONG,
          worktrees = listOf(element = COMMAND_DIRECTORY),
      )
  }
  ```
  `FinalCommandSpec.kt` (по образцу `PrCommandSpec.kt`):
  ```kotlin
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
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class FinalCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      // Правки в папке — решение отказывает после сбора фактов: по чтениям видно, какой запрос собран.
      val source = mockk<FactSource> {
          every { getWorkspace() } returns makeDirtyFinalCommandWorkspace()
          every { findLongBranch(FINAL_COMMAND_ISSUE) } returns makeFinalCommandLong()
          every { getBranch(FINAL_COMMAND_BRANCH) } returns makeFinalCommandBranch()
          every { findPullRequest(FINAL_COMMAND_BRANCH) } returns null
          every { getTask(FINAL_COMMAND_ISSUE) } returns makeFinalCommandTask()
          every { getBranchAddedPaths(FINAL_COMMAND_LONG_REF, FINAL_COMMAND_ADDED_BASE) } returns emptyList()
          every { findFileText(FINAL_COMMAND_BODY_PATH) } returns FINAL_COMMAND_TEXT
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
      val command = FinalCommand(component, console)
      command.context { obj = directory }

      // Путь файла PR — абсолютный и от папки -C: в факты идёт один и тот же /work/final.md.
      withGivens(
          nameFn = { case -> "правки в папке: ${case.arg1}" },
          case(arg1 = makeFinalCommandArgs()),
          case(arg1 = makeRelativeFinalCommandArgs()),
      ) { args ->
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(args)
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.findLongBranch(FINAL_COMMAND_ISSUE)
                      source.getBranch(FINAL_COMMAND_BRANCH)
                      source.findPullRequest(FINAL_COMMAND_BRANCH)
                      source.getTask(FINAL_COMMAND_ISSUE)
                      source.getBranchAddedPaths(FINAL_COMMAND_LONG_REF, FINAL_COMMAND_ADDED_BASE)
                      source.findFileText(FINAL_COMMAND_BODY_PATH)
                      workspace.getActionExecutor()
                      console.error(FINAL_COMMAND_DIRTY_TEXT)
                  }
              }
          }
      }

      given(name = "чистая папка: ветка, проверка, отправка, PR не черновик, In review") {
          every { source.getWorkspace() } returns makeCleanFinalCommandWorkspace()
          every { executor.perform(makeFinalCommandCreate()) } returns null
          every { executor.perform(makeFinalCommandCheck()) } returns null
          every { executor.perform(makeFinalCommandPush()) } returns null
          every { executor.perform(makeFinalCommandPullRequest()) } returns FINAL_COMMAND_URL
          every { executor.perform(makeFinalCommandMove()) } returns null
          `when` {
              command.parse(makeFinalCommandArgs())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.findLongBranch(FINAL_COMMAND_ISSUE)
                      source.getBranch(FINAL_COMMAND_BRANCH)
                      source.findPullRequest(FINAL_COMMAND_BRANCH)
                      source.getTask(FINAL_COMMAND_ISSUE)
                      source.getBranchAddedPaths(FINAL_COMMAND_LONG_REF, FINAL_COMMAND_ADDED_BASE)
                      source.findFileText(FINAL_COMMAND_BODY_PATH)
                      workspace.getActionExecutor()
                      executor.perform(makeFinalCommandCreate())
                      console.line(FINAL_COMMAND_CREATE_REPORT)
                      executor.perform(makeFinalCommandCheck())
                      console.line(FINAL_COMMAND_CHECK_REPORT)
                      executor.perform(makeFinalCommandPush())
                      console.line(FINAL_COMMAND_PUSH_REPORT)
                      executor.perform(makeFinalCommandPullRequest())
                      console.line(FINAL_COMMAND_PR_REPORT)
                      console.line(FINAL_COMMAND_URL)
                      executor.perform(makeFinalCommandMove())
                      console.line(FINAL_COMMAND_MOVE_REPORT)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы final: ${case.arg1}" },
          case(arg1 = makeNoFinalCommandArgs()),
          case(arg1 = makeNoTitleFinalCommandArgs()),
          case(arg1 = makeNoBodyFinalCommandArgs()),
          case(arg1 = makeBlankTitleFinalCommandArgs()),
          case(arg1 = makeWordIssueFinalCommandArgs()),
          case(arg1 = makeExtraFinalCommandArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }
  })
  ```
  `makeCommandDirectory()` и `COMMAND_DIRECTORY` (= `"/work"`) уже есть в `PrCommandSpec`/`GroomedCommandSpecData.kt:9`.
- [ ] 2. Запустить `./gradlew :app:test --tests '*FinalCommandSpec*'` — падает: `Unresolved reference: FinalCommand`.
- [ ] 3. Минимальный код. `FinalCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.arguments.argument
  import com.github.ajalt.clikt.parameters.options.multiple
  import com.github.ajalt.clikt.parameters.options.option
  import com.github.ajalt.clikt.parameters.options.required
  import com.github.ajalt.clikt.parameters.types.int
  import io.github.nakulov.standards.task.finalpr.FinalRequest
  import io.github.nakulov.standards.task.finalpr.collectFinalFacts
  import io.github.nakulov.standards.task.finalpr.decideFinal
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import java.nio.file.Path

  private const val FINAL_HELP = "<N> --title «…» --body-file <файл> [--check «команда»]… — итоговый PR " +
      "task/<N>-final → dev из long/<N>-…"
  private const val EMPTY_TITLE = "--title не может быть пустым"

  /**
   * `final <N> --title «…» --body-file <файл> [--check «команда»]…`: итоговый PR `task/<N>-final` → `dev` из
   * long-ветки задачи, сразу к ревью. Файл PR — от папки `-C`. Неверные аргументы — ошибка Clikt (код 2); решение — в
   * ядре, выполнение — [runDecision].
   */
  class FinalCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "final") {

      private val directory: Path by requireObject()
      private val issue: Int by argument(name = "<N>").int()
      private val title: String by option(
          "--title",
          metavar = "«…»",
          help = "заголовок PR",
      ).required()
      private val bodyFile: String by option(
          "--body-file",
          metavar = "<файл>",
          help = "текст PR по шаблону",
      ).required()
      private val checks: List<String> by option(
          "--check",
          metavar = "«команда»",
          help = "проверка до публикации, sh -c; по порядку",
      ).multiple()

      override fun help(context: Context): String {
          return FINAL_HELP
      }

      override fun run() {
          if (title.isBlank()) throw UsageError(message = EMPTY_TITLE)
          val request = FinalRequest(
              issue = issue,
              title = title,
              bodyPath = directory.resolve(bodyFile)
                  .toString(),
              checks = checks,
          )
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = request.collectFinalFacts(workspace.getFactSource())
              .decideFinal(request)
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }
  }
  ```
  Лишний аргумент (`extra`) Clikt отвергает сам: у команды один `argument`, второй позиционный — `UsageError`.
- [ ] 4. Запустить `./gradlew :app:test --tests '*FinalCommandSpec*'` — зелёный.
- [ ] 5. Запустить `./gradlew :app:check` — зелёный. Команда ещё не в графе: `CliModule` — задача 11.
- [ ] 6. Коммит — `FinalCommand.kt`, `FinalCommandSpec.kt`, `FinalCommandSpecData.kt`.

### Задача 11: подключение и удаление старой команды, `Publisher` и бейзлайнов
- Изменить: `app/main/graph/CliModule.kt` — `provideFinal` в `@IntoSet`.
- Изменить: `app/main/graph/LegacyCliModule.kt:15-16` — убрать строку `"final"`.
- Изменить: `app/main/graph/WorkspaceComponent.kt:18` — убрать `FlowCommandModule::class,`.
- Изменить: `app/test/graph/WorkspaceComponentSpecData.kt:8,30` — убрать `FINAL_COMMAND` (константу и строку в `makeLegacyCommandNames()`).
- Изменить: `app/test/graph/WorkspaceComponentSpec.kt:36` — убрать `case(arg1 = FINAL_COMMAND),` из «справка прежней команды».
- Удалить: `app/main/graph/FlowCommandModule.kt`; `legacy/FinalCommand.kt`, `Publisher.kt`, `CheckRunner.kt`, `PlanArchive.kt`, `PullRequestDraft.kt` и их спеки с данными (`FinalCommandSpec.kt`, `FinalCommandSpecData.kt`, `PublisherSpec.kt`, `PublisherSpecData.kt`, `CheckRunnerSpec.kt`, `PlanArchiveSpec.kt`, `PullRequestDraftSpec.kt`, `PullRequestDraftSpecData.kt` — только те, что есть, проверить `ls`).
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — убрать записи удалённых файлов.
- Тест: набор команд против `task --help` — `TaskComponentSpec` и `WorkspaceComponentSpec` (уже есть); строка `final` в `TASK_HELP` (`TaskComponentSpecData.kt`) остаётся той же — текст `FINAL_HELP` совпадает с прежним `usage`.

- [ ] 1. Падающий тест: в `WorkspaceComponentSpecData.kt` убрать константу `const val FINAL_COMMAND = "final"` (стр. 8) и строку `FINAL_COMMAND,` в `makeLegacyCommandNames()` (стр. 30; останутся `STAGE_COMMAND`, `UPDATE_COMMAND`); в `WorkspaceComponentSpec.kt` убрать `case(arg1 = FINAL_COMMAND),` (стр. 36).
- [ ] 2. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*' --tests '*TaskComponentSpec*'` — падает: первый тест `WorkspaceComponentSpec` — набор команд графа `{final, stage, update}` не равен ожидаемому `{stage, update}` (`final` ещё в `LEGACY_USAGES` и в `FlowCommandModule`).
- [ ] 3. Минимальный код.
  - `CliModule.kt`: импорт `io.github.nakulov.standards.task.cli.FinalCommand` (по алфавиту после `DoneCommand`) и после `provideDone`:
    ```kotlin
        @Provides
        @IntoSet
        fun provideFinal(component: TaskComponent, console: Console): CoreCliktCommand {
            return FinalCommand(component, console)
        }
    ```
  - `LegacyCliModule.kt`: удалить из `LEGACY_USAGES` две строки `"final" to "<N> --title …" + "long/<N>-…",`.
  - `WorkspaceComponent.kt`: удалить `FlowCommandModule::class,`.
  - Удалить файлы (`git rm`): `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/FlowCommandModule.kt`; в `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/`: `FinalCommand.kt`, `Publisher.kt`, `CheckRunner.kt`, `PlanArchive.kt`, `PullRequestDraft.kt`; в `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/`: `FinalCommandSpec.kt`, `FinalCommandSpecData.kt`, `PublisherSpec.kt`, `PublisherSpecData.kt`, `CheckRunnerSpec.kt`, `PlanArchiveSpec.kt`, `PullRequestDraftSpec.kt`, `PullRequestDraftSpecData.kt`. Перед удалением — `grep -rln 'Publisher\|CheckRunner\|PlanArchive\|PullRequestDraft\|FinalCommand' scripts --include='*.kt'` (без `build/`): остаться должны только сами эти файлы и новая `FinalCommand` в `:app`; иначе остановиться и сообщить пользователю.
  - Бейзлайны: `grep -n 'FinalCommand\|Publisher\|CheckRunner\|PlanArchive\|PullRequestDraft' scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` (34 строки на старте) и удалить каждую найденную строку `<ID>…</ID>` Edit-ом (смежные строки — одним Edit). Повторный `grep` — пусто.
- [ ] 4. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*' --tests '*TaskComponentSpec*' --tests '*TaskCommandSpec*'` — зелёный (`task --help` содержит `final` с прежним текстом).
- [ ] 5. Запустить `./gradlew :scripts:check :app:check` — зелёный (detekt не жалуется на устаревшие записи; порог покрытия `:app` не ниже прежнего — не снижать).
- [ ] 6. Коммит — все изменённые и удалённые файлы задачи.

### Задача 12: `final.md`
- Изменить: `docs/commands/final.md` — тексты проверок и отказов по новой схеме.
- Тест: не применим — документ; проверка формата — `./gradlew :repo-checks:test`.

- [ ] 1. Тест: не применим — текст документа; есть проверка формата — она на шаге 4.
- [ ] 2. Пропускается — нет кода.
- [ ] 3. Правка текста. Раздел «Что проверяет» заменить на:
  ```markdown
  ## Что проверяет
  1. Аргументы: номер задачи, `--title`, `--body-file` (иначе ошибка разбора, код 2).
  2. Текущая ветка — `long/<N>-…` этой задачи или `task/<N>-final`; из `task/<N>-final` long-ветка ищется по номеру задачи.
  3. Рабочая папка чистая.
  4. У задачи есть long-ветка.
  5. У `task/<N>-final` нет уже слитого PR — проверяется до любых действий.
  6. Есть файл `--body-file`, текст написан по шаблону PR.
  7. Ветка `task/<N>-final` готова: новая от `origin/long/<N>-…` или существующая с влитой свежей long-веткой.
  8. Каждая `--check` проходит.
  9. Задача ровно на одной доске.
  ```
  В таблице «Отказы»: строку про конфликт слияния заменить текстом `слияние <long-ветка> в task/<N>-final не прошло — разрешите конфликт и закоммитьте или проверьте, что <long-ветка> существует; затем повторите команду`; добавить строки `нет файла <файл> — сначала запишите текст PR по шаблону` (причина — нет файла `--body-file`; что делать — записать текст по шаблону) и `в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR` (причина — текст не по шаблону PR). В описании «Когда звать» остаётся «сразу к ревью, не черновиком».
- [ ] 4. Запустить `./gradlew :repo-checks:test` — зелёный.
- [ ] 5. Проверки языка — не применимы (документ).
- [ ] 6. Коммит — `docs/commands/final.md`.

### Приёмка
- [ ] Что даёт этот PR — проверено: `task final` на Clikt и ядре; старый код и записи бейзлайнов удалены (`grep` по бейзлайнам — пусто).
- [ ] Крайние случаи обработаны: неверный аргумент — код 2, конфликт слияния — код 1.
- [ ] Полный набор тестов зелёный: `./gradlew build`.
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам: тест набора команд против `task --help` зелёный; в бейзлайнах нет записей `final`; ручной прогон — в «После завершения».
- [ ] Документация: `docs/commands/final.md` обновлён (задача 12); `scripts/ARCHITECTURE.md` — порог `:app` обновить, только если замер вырос (поднимается, не снижается).

## Открыто
- Нет.

## После завершения
- Ручная проверка: на тестовой задаче с long-веткой, влитыми блоками и планом в `plans/` — `task final <N> --title … --body-file … --check …` из `long/<N>-…`: создана `task/<N>-final`, план убран (копия в `plans/done/`), PR не черновик, `#<N> → In review`; повтор из `task/<N>-final` — слияние свежей long, PR обновлён; повтор из `long/<N>-…` — переключение на final, слияние, PR обновлён, архивация плана не падает.
