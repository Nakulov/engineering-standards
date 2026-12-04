# Старый setup удалён

**Цель:** убрать из `:scripts` прежний setup (`Setup.kt`, `Finding.kt`, их спеки и данные) и переходную обвязку `SetupEntry` из `:app` — у `setup` остаётся одна схема шагов ядра.
**Архитектура:** `SetupRunner` принимает `List<SetupStep>` и выполняет каждый шаг проходами, как сейчас ветка `Core`; `SetupModule` отдаёт список шагов ядра в прежнем порядке. Проверки плагина берут папку проекта у существующего `makeTempDir` пакета `plugin`, а `writeProjectFile` переезжает в пакет `plugin` теста `:scripts`, к единственным вызывающим. Из бейзлайнов detekt `:scripts` уходят записи файлов setup, которых нет на диске.
**Стек:** Kotlin, Dagger 2 (`:app`), Kotest + KotestKit + MockK, detekt, Kover.

---

## Ограничения
- Не трогать: `scripts/core/`, `scripts/adapters/` — пакет `setup` ядра остаётся, задача не о нём (груминг #227).
- Не трогать: `LegacyCommand`, `LegacyCliModule` и старый разбор команд — задача #211.
- Бейзлайны detekt только уменьшаются: новых записей нет (README кодстайла Kotlin, «Формат правила»).
- `@Suppress` не добавляется (KT-DOC-7); порог покрытия не снижается (KT-TEST-7).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: удаление прежних шагов setup и обвязки `Legacy`; перенос двух помощников проверок плагина; чистка бейзлайнов.
- Какую проблему решает, что даёт: в проекте две архитектуры setup, хотя все 10 шагов уже по схеме ядра; спеки на моках старых шагов и записи бейзлайнов несуществующих файлов держат долг.
- Как встраивается: путь `SetupCommand` → `SetupRunner` → шаги ядра не меняется; меняются только тип списка и имена функций сборки.
- Критерии цели:
  - в `scripts/src/main/kotlin/io/github/nakulov/standards/setup/` и `scripts/src/test/kotlin/io/github/nakulov/standards/setup/` нет файлов;
  - `SetupEntry` удалён, `SetupModule` отдаёт `List<SetupStep>`;
  - в бейзлайнах `:scripts` нет записей файлов, которых нет на диске;
  - `./gradlew build` — `BUILD SUCCESSFUL`;
  - `task setup --check` в настроенном репозитории — все шаги `[ok]`.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Setup.kt` — `Setup.Step`, `Setup.Mode`; оставшиеся вызывающие — `SetupEntry.Legacy` и `SetupRunner`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Finding.kt` — строка отчёта прежнего шага;
  - `scripts/src/test/kotlin/io/github/nakulov/standards/setup/FindingSpec.kt`, `FindingSpecData.kt` — спека `Finding`;
  - `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt` — `make…Mode`, `makeCrashMessage` без вызовов; `makeProjectRoot` — вызывают `plugin/FindRuffOutput.kt:19`, `plugin/FindPytestFailure.kt:24`;
  - `scripts/src/test/kotlin/io/github/nakulov/standards/setup/WriteProjectFile.kt` — `writeProjectFile`, вызывают те же две проверки;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupEntry.kt` — `Core` / `Legacy`;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupRunner.kt:28,48,52-57,59,118-131` — список элементов, ветка `Legacy`, `toLegacyMode`;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupStep.kt` — `fun interface SetupStep { fun decide(facts: FactSource): StepResult }`, не меняется;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:31-32,40,53-66,77-165` — KDoc про `Legacy`, `provideEntries`, 10 функций `create…Entry()`;
  - `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpec.kt:37-47,58,63-94` — мок `Setup.Step`, случаи `Legacy`;
  - `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpecData.kt:7,9,18,25,81-107` — `Finding`, `Setup`, `LEGACY_*`, `makeLegacy*`;
  - `scripts/detekt-baseline-main.xml:19-20`, `scripts/detekt-baseline-test.xml:23-24,29-33,38,54,103-105,111-113,300-308` — записи файлов setup.
- Паттерны: функция-помощник теста — свой файл по имени функции (`plugin/FindRuffOutput.kt`, `setup/WriteProjectFile.kt`); исключение KT-TEST-6 — комментарием над функцией.
- Готовые функции: `makeTempDir(prefix: String): File` — `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/SessionStartHookSpecData.kt:7`, пустая папка в `task.cache/plugin`; тело совпадает с `makeProjectRoot` — план вызывает её, а не переносит `makeProjectRoot`.
- Зависимости: `:app` зависит от `:scripts` (`scripts/ARCHITECTURE.md`) — обвязка `:app` удаляется раньше `Setup.kt`, иначе `:app` не компилируется.

## Структура файлов
Исполнитель setup — одна схема шагов:
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupRunner.kt:28` — `steps: List<SetupStep>` вместо `entries`; без `Legacy`; вход: `SetupRunner(facts, steps, executor, console)`
- Удалить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupEntry.kt` — переходная обвязка
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:53` — `provideSteps(): List<SetupStep>`, `create…Step()`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpec.kt`, `SetupRunnerSpecData.kt` — случаи без `Legacy`: удаляющее действие с `--confirm`, следующий шаг после отклонения

Помощники проверок плагина:
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/WriteProjectFile.kt` — файл образца в папке проекта
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/FindRuffOutput.kt:3-4,19`, `FindPytestFailure.kt:3-4,24` — без импортов из `setup`; папка проекта — `makeTempDir(prefix = "project")`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/WriteProjectFile.kt`

Прежний setup:
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Setup.kt`, `Finding.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/FindingSpec.kt`, `FindingSpecData.kt`, `SetupSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml:19-20`, `scripts/detekt-baseline-test.xml` — записи файлов, которых нет на диске

Счёт PR: 1 новый + 8 изменённых = 9 файлов; удаления не считаются.

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — удаление старого setup с переносом общих помощников проверок плагина и полной чисткой бейзлайнов от файлов setup, которых нет на диске.
- Решения:
  - `hasFailingAfterCore` → `hasFailingAfterStep` — противопоставления `Legacy` больше нет, элемент списка — шаг (открытый вопрос груминга);
  - `makeProjectRoot` не переносится: в пакете `plugin` уже есть `makeTempDir(prefix)` с тем же телом и подпапкой кеша `"plugin"` — проверки плагина вызывают `makeTempDir(prefix = "project")` (открытый вопрос груминга; изменено при плане: груминг 1/2 переносил `makeProjectRoot`, ревью плана нашло готовую функцию);
  - KDoc `SetupModule` про перевод `Legacy` переписывается: остаётся причина, почему `create…Step()` — функции файла, а не объекта;
  - `SetupRunnerSpec`: таблица режимов с `Legacy` заменена случаем «подтверждение: удаляющее действие выполняется» — режим в нём меняет результат (`statusOf`, `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/SetupMode.kt:13`); с существующими «сверка…» (`CHECK`) и «удаляющее действие без --confirm…» (`APPLY`) каждый режим покрыт случаем, где он влияет на вывод. Таблица на пустом шаге отклонена: без действий `statusOf` не вызывается, режимы неразличимы (ревью плана). Случай «прежний шаг с отклонением» заменён на «отклонение в первом шаге, следующий выполняется» — он держал поведение «все элементы до конца».
- Как вписывается в систему: порядок шагов прежний; вывод шагов ядра не меняется.
- Обратная совместимость: не нужна — `Setup.Step` и `Finding` вне `:scripts`/`:app` не используются (grep по `scripts/`).
- Запасной: нет — удаление без альтернатив по сути.
- Отклонено (из груминга):
  - встроить помощники в каждую проверку плагина — повтор ~10 строк и двойное обоснование исключения KT-TEST-6;
  - перенести `makeProjectRoot` в `plugin/MakeProjectRoot.kt` — копия существующей `makeTempDir` (ревью плана);
  - чистить в бейзлайнах только записи файлов этой задачи — критерий «нет записей файлов setup» пришлось бы переписать, а отдельная задача на ≈ 25 строк XML дороже правки.

## Технические детали
- Структуры данных и изменения: `SetupRunner.entries: List<SetupEntry>` → `steps: List<SetupStep>`; `sealed interface SetupEntry` удаляется.
- Параметры и форматы: бейзлайн detekt — `<ID>Правило:Файл.kt:Сигнатура</ID>`; удаляются 26 записей (main — 2, test — 24) файлов `Labels.kt`, `InitialBranchSpec.kt`, `InitialBranchSpecData.kt`, `LabelsSpec.kt`, `LabelsSpecData.kt`, `SetupSpecData.kt`. Сверка записей с файлами `scripts/src/{main,test}` на диске — других отсутствующих файлов нет; записей `Setup.kt`, `Finding.kt`, `FindingSpec*`, `WriteProjectFile.kt` в бейзлайнах нет.
- Поток обработки: `SetupCommand` → `SetupRunner.run(mode)` → окружение → для каждого `SetupStep` проходы до схождения — без изменений.
- Риск: порог покрытия `:scripts` — 97 (`scripts/build.gradle.kts:19`); удаление покрытого `Finding` может сдвинуть замер. Упал `koverVerify` — ⚠️ и вопрос пользователю, порог не снижается (KT-TEST-7).

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: у setup одна схема шагов ядра
  - [x] Задача 1: исполнитель setup принимает только шаги ядра
  - [x] Задача 2: помощники проверок плагина в пакете `plugin`
  - [ ] Задача 3: прежний setup и его записи в бейзлайнах удалены
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- `task setup --check` в настроенном репозитории — все шаги `[ok]`.

## PR 1: у setup одна схема шагов ядра
**Объём:** `scripts/app/.../task/setup/`, `task/graph/SetupModule.kt` — обвязка без `Legacy`; `scripts/src/test/.../plugin/` — помощники; `scripts/src/{main,test}/.../setup/` — удаление; бейзлайны `:scripts`; ≈ 9 файлов

### Задача 1: исполнитель setup принимает только шаги ядра
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpec.kt` — случаи без `Legacy`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpecData.kt` — без `LEGACY_*`, `makeLegacy*`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupRunner.kt` — `steps: List<SetupStep>`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `provideSteps`, `create…Step()`
- Удалить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupEntry.kt`

- [x] 1. Падающий тест: спека на `SetupRunner(steps = …)`; удаляющее действие с `--confirm`; следующий шаг после отклонения.
  `SetupRunnerSpec.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.setup

  import com.github.ajalt.clikt.core.ProgramResult
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.setup.SetupMode
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.confirmVerified
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class SetupRunnerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val facts = mockk<FactSource> {
          every { getEnvironment() } returns makeReadyEnvironment()
      }
      val executor = mockk<ActionExecutor> {
          justRun { perform(any()) }
      }
      val console = mockk<Console> {
          justRun { line(any()) }
          justRun { error(any()) }
      }
      val step = mockk<SetupStep>()
      val runner = SetupRunner(
          facts = facts,
          steps = listOf(step),
          executor = executor,
          console = console,
      )

      given(name = "нет прав администратора") {
          every { facts.getEnvironment() } returns makeNotAdminEnvironment()
          `when` {
              val result = shouldThrow<ProgramResult> {
                  runner.run(SetupMode.CHECK)
              }
              then {
                  result.statusCode shouldBe 1
                  verifySequence { console.error(NOT_ADMIN_MESSAGE) }
                  confirmVerified(step)
              }
          }
      }

      given(name = "подтверждение: удаляющее действие выполняется") {
          every { step.decide(facts) } returnsMany listOf(makeDestructiveActionResult(), makeEmptyResult())
          `when` {
              val code = runner.run(SetupMode.CONFIRM)
              then {
                  code shouldBe 0
                  verifySequence {
                      step.decide(facts)
                      executor.perform(makeDestructiveAction())
                      console.line(CONFIRMED_LINE)
                      step.decide(facts)
                  }
              }
          }
      }

      given(name = "отклонение в первом шаге: следующий шаг выполняется") {
          val next = mockk<SetupStep> {
              every { decide(facts) } returns makeEmptyResult()
          }
          // Порядок вывода — порядок шагов; отклонение не останавливает следующий шаг.
          val twoSteps = SetupRunner(
              facts = facts,
              steps = listOf(step, next),
              executor = executor,
              console = console,
          )
          every { step.decide(facts) } returns makeDeviationResult()
          `when` {
              val code = twoSteps.run(SetupMode.CHECK)
              then {
                  code shouldBe 1
                  verifySequence {
                      step.decide(facts)
                      console.line(DEVIATION_MESSAGE_LINE)
                      next.decide(facts)
                      console.line(OK_LINE)
                  }
              }
          }
      }

      given(name = "сверка: действие и заметка — один проход без выполнения") {
          every { step.decide(facts) } returns makeSafeActionResult()
          `when` {
              val code = runner.run(SetupMode.CHECK)
              then {
                  code shouldBe 1
                  verifySequence {
                      step.decide(facts)
                      console.line(DEVIATION_LINE)
                      console.line(NOTE_LINE)
                  }
                  confirmVerified(executor)
              }
          }
      }

      given(name = "применение: действие выполнено, второй проход пуст") {
          every { step.decide(facts) } returnsMany listOf(makeSafeActionResult(), makeEmptyResult())
          `when` {
              val code = runner.run(SetupMode.APPLY)
              then {
                  code shouldBe 0
                  verifySequence {
                      step.decide(facts)
                      executor.perform(makeSafeAction())
                      console.line(FIXED_LINE)
                      console.line(NOTE_LINE)
                      step.decide(facts)
                  }
              }
          }
      }

      given(name = "применение: удаляющее действие без --confirm не зацикливает") {
          every { step.decide(facts) } returns makeDestructiveActionResult()
          `when` {
              val code = runner.run(SetupMode.APPLY)
              then {
                  code shouldBe 1
                  verifySequence {
                      step.decide(facts)
                      console.line(NEEDS_CONFIRM_LINE)
                  }
                  confirmVerified(executor)
              }
          }
      }

      given(name = "применение: отклонение, которое исправляет человек") {
          every { step.decide(facts) } returns makeDeviationResult()
          `when` {
              val code = runner.run(SetupMode.APPLY)
              then {
                  code shouldBe 1
                  verifySequence {
                      step.decide(facts)
                      console.line(DEVIATION_MESSAGE_LINE)
                  }
              }
          }
      }

      given(name = "шаг не сходится за 3 прохода") {
          every { step.decide(facts) } returns makeSafeActionResult()
          `when` {
              val error = shouldThrow<TaskError.Failure> {
                  runner.run(SetupMode.APPLY)
              }
              then {
                  error.message shouldBe NOT_CONVERGED_MESSAGE
                  // Строки первого прохода в следующих не повторяются.
                  verifySequence {
                      step.decide(facts)
                      executor.perform(makeSafeAction())
                      console.line(FIXED_LINE)
                      console.line(NOTE_LINE)
                      step.decide(facts)
                      executor.perform(makeSafeAction())
                      step.decide(facts)
                      executor.perform(makeSafeAction())
                  }
              }
          }
      }
  })
  ```
  `SetupRunnerSpecData.kt` — удалить импорты `io.github.nakulov.standards.setup.Finding` (строка 7) и `io.github.nakulov.standards.setup.Setup` (строка 9), константы `LEGACY_AREA` (строка 18) и `LEGACY_LINE` (строка 25), функции `makeLegacyCheckMode`, `makeLegacyApplyMode`, `makeLegacyConfirmMode`, `makeLegacyFinding`, `makeLegacyDeviation` (строки 81-107). На место `LEGACY_LINE` (строка 25) — константа строки выполненного удаляющего действия, по образцу `FIXED_LINE` (строка 19):
  ```kotlin
  const val CONFIRMED_LINE = "[исправлено] настройки: #222 → Done"
  ```
  Остальное без изменений.
- [x] 2. Запустить `./gradlew :app:test --tests '*SetupRunnerSpec*'` — падает: `No parameter with name 'steps' found`
- [x] 3. Минимальный код: исполнитель по списку шагов, сборка шагов, удалить обвязку.
  `SetupRunner.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.setup

  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.setup.ActionStatus
  import io.github.nakulov.standards.setup.SetupMode
  import io.github.nakulov.standards.setup.StepResult
  import io.github.nakulov.standards.setup.findRefusal
  import io.github.nakulov.standards.setup.statusOf
  import io.github.nakulov.standards.setup.toActionLine
  import io.github.nakulov.standards.setup.toMessageLine
  import io.github.nakulov.standards.setup.toOkLine
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.cli.runDecision

  private const val MAX_PASSES = 3

  /**
   * Исполнитель `setup`: окружение, затем [steps] по порядку, каждый сходится до следующего. Шаг — проходы:
   * факты → решение → по действию `statusOf`: «исправлено» выполняется и печатает `report()`, остальное — `describe()`;
   * затем сообщения. Проход без выполненных действий — шаг сошёлся (`--check` не выполняет — один проход); повтор
   * строки шага не печатается, шаг без строк — `[ok] <область>`.
   */
  class SetupRunner(
      private val facts: FactSource,
      private val steps: List<SetupStep>,
      private val executor: ActionExecutor,
      private val console: Console,
  ) {

      /**
       * 0 — соответствует, 1 — отклонения или нужен `--confirm`. Отказ окружения — stderr и `ProgramResult(1)` до шагов;
       * шаг не сошёлся за 3 прохода и сбой действия — исключение для `TaskLauncher` (код 2).
       */
      fun run(mode: SetupMode): Int {
          val refusal = facts.getEnvironment()
              .findRefusal()
          if (refusal != null) {
              runDecision(
                  refusal,
                  executor,
                  console,
              )
          }
          // Все шаги — до конца, а не до первого отклонения: отчёт полный.
          val failing = steps.map { step -> hasFailingAfterStep(step, mode) }
          return if (true in failing) 1 else 0
      }

      private fun hasFailingAfterStep(step: SetupStep, mode: SetupMode): Boolean {
          // Строка → роняет ли она код; повтор строки в следующем проходе не печатается.
          val printed = mutableMapOf<String, Boolean>()
          var result = step.decide(facts)
          var pass = 1
          while (runPass(result, mode, printed) > 0) {
              if (pass == MAX_PASSES) {
                  throw TaskError.Failure(message = "setup не сошёлся за $MAX_PASSES прохода: ${result.area}")
              }
              pass++
              result = step.decide(facts)
          }
          if (printed.isEmpty()) {
              console.line(result.toOkLine())
          }
          return true in printed.values
      }

      // Выполненных действий в проходе: 0 — шаг сошёлся.
      private fun runPass(
          result: StepResult,
          mode: SetupMode,
          printed: MutableMap<String, Boolean>,
      ): Int {
          var performed = 0
          result.actions.forEach { action ->
              val status = mode.statusOf(action)
              val isPerformed = status == ActionStatus.FIXED
              if (isPerformed) {
                  executor.perform(action)
                  performed++
              }
              val text = if (isPerformed) action.report() else action.describe()
              printOnce(
                  line = result.toActionLine(status, text),
                  isFailing = status.isFailing,
                  printed = printed,
              )
          }
          result.messages.forEach { message ->
              printOnce(
                  line = result.toMessageLine(message),
                  isFailing = message.kind.isFailing,
                  printed = printed,
              )
          }
          return performed
      }

      private fun printOnce(
          line: String,
          isFailing: Boolean,
          printed: MutableMap<String, Boolean>,
      ) {
          if (line in printed) return
          printed[line] = isFailing
          console.line(line)
      }
  }
  ```
  `SetupModule.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Module
  import dagger.Provides
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.setup.decideBoardSetup
  import io.github.nakulov.standards.setup.decideGitignoreBlock
  import io.github.nakulov.standards.setup.decideInitialBranch
  import io.github.nakulov.standards.setup.decideLabels
  import io.github.nakulov.standards.setup.decidePluginSettings
  import io.github.nakulov.standards.setup.decidePythonConfig
  import io.github.nakulov.standards.setup.decideRepositorySettings
  import io.github.nakulov.standards.setup.decideRulesets
  import io.github.nakulov.standards.setup.decideStandardFiles
  import io.github.nakulov.standards.setup.decideTaskLink
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.fact.TaskProgram
  import io.github.nakulov.standards.task.install.TaskInstallation
  import io.github.nakulov.standards.task.setup.SetupRunner
  import io.github.nakulov.standards.task.setup.SetupStep
  import java.nio.file.Path

  private const val PROGRAM = "bin/task"

  /**
   * Исполнитель `setup` и шаги стандарта в рабочем графе: шаблоны — от папки установки, репозиторий — папка `-C`.
   * Порядок списка — порядок шагов. `create…Step()` — функции файла, не объекта: объект не перерастает порог
   * `TooManyFunctions`.
   */
  @Module
  object SetupModule {

      @Provides
      fun provideSetupRunner(
          facts: FactSource,
          steps: List<@JvmSuppressWildcards SetupStep>,
          executor: ActionExecutor,
          console: Console,
      ): SetupRunner {
          return SetupRunner(
              facts = facts,
              steps = steps,
              executor = executor,
              console = console,
          )
      }

      @Provides
      fun provideSteps(): List<@JvmSuppressWildcards SetupStep> {
          return listOf(
              createStandardFilesStep(),
              createPythonConfigStep(),
              createGitignoreStep(),
              createPluginSettingsStep(),
              createInitialBranchStep(),
              createRepositorySettingsStep(),
              createRulesetsStep(),
              createLabelsStep(),
              createBoardStep(),
              createTaskLinkStep(),
          )
      }

      @Provides
      @TaskProgram
      fun provideTaskProgram(launch: Launch): Path {
          return launch.home
              .resolve(TaskInstallation.DIRECTORY)
              .resolve(PROGRAM)
      }
  }

  private fun createStandardFilesStep(): SetupStep {
      return SetupStep { facts ->
          facts.getStandardFiles()
              .decideStandardFiles()
      }
  }

  private fun createPythonConfigStep(): SetupStep {
      return SetupStep { facts ->
          facts.getPythonConfig()
              .decidePythonConfig()
      }
  }

  private fun createGitignoreStep(): SetupStep {
      return SetupStep { facts ->
          facts.getGitignore()
              .decideGitignoreBlock()
      }
  }

  private fun createPluginSettingsStep(): SetupStep {
      return SetupStep { facts ->
          facts.getPluginSettings()
              .decidePluginSettings()
      }
  }

  private fun createInitialBranchStep(): SetupStep {
      return SetupStep { facts ->
          facts.getInitialBranch()
              .decideInitialBranch()
      }
  }

  private fun createRepositorySettingsStep(): SetupStep {
      return SetupStep { facts ->
          facts.getRepositorySettings()
              .decideRepositorySettings()
      }
  }

  private fun createRulesetsStep(): SetupStep {
      return SetupStep { facts ->
          facts.getRulesets()
              .decideRulesets()
      }
  }

  private fun createLabelsStep(): SetupStep {
      return SetupStep { facts ->
          facts.getLabels()
              .decideLabels()
      }
  }

  private fun createBoardStep(): SetupStep {
      return SetupStep { facts ->
          facts.getBoard()
              .decideBoardSetup()
      }
  }

  private fun createTaskLinkStep(): SetupStep {
      return SetupStep { facts ->
          facts.getTaskLink()
              .decideTaskLink()
      }
  }
  ```
  Удалить файл `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupEntry.kt`.
- [x] 4. Запустить `./gradlew :app:test --tests '*SetupRunnerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 2: помощники проверок плагина в пакете `plugin`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/WriteProjectFile.kt` — файл образца в папке проекта
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/FindRuffOutput.kt:3-4,19`, `FindPytestFailure.kt:3-4,24` — без импортов `setup`, папка проекта — `makeTempDir(prefix = "project")`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/WriteProjectFile.kt`

- [x] 1. Тест: рефакторинг без новой логики — тот же цикл с прежними проверками. Тест — `PythonTemplatesSpec` (единственный вызывающий `findRuffOutput` и `findPytestFailure`), не меняется. До правки — зелёный: `./gradlew :scripts:test --tests '*PythonTemplatesSpec*'` — `BUILD SUCCESSFUL`.
- [x] 2. Удалить старый `scripts/src/test/kotlin/io/github/nakulov/standards/setup/WriteProjectFile.kt` и запустить `./gradlew :scripts:test --tests '*PythonTemplatesSpec*'` — падает: `Unresolved reference: writeProjectFile` (импорт `io.github.nakulov.standards.setup.writeProjectFile` в `FindRuffOutput.kt:4`, `FindPytestFailure.kt:4`)
- [x] 3. Минимальный код: `writeProjectFile` в пакете `plugin`; проверки плагина — без импортов из `setup`, папка проекта — существующая `makeTempDir` (`makeProjectRoot` в `setup/SetupSpecData.kt` уходит вместе с файлом в задаче 3).
  В `FindRuffOutput.kt` и `FindPytestFailure.kt` удалить строки 3-4:
  ```kotlin
  import io.github.nakulov.standards.setup.makeProjectRoot
  import io.github.nakulov.standards.setup.writeProjectFile
  ```
  и заменить `val project = makeProjectRoot()` (`FindRuffOutput.kt:19`, `FindPytestFailure.kt:24`) на
  ```kotlin
      val project = makeTempDir(prefix = "project")
  ```
  `plugin/WriteProjectFile.kt`:
  ```kotlin
  package io.github.nakulov.standards.plugin

  import java.io.File

  // Исключение KT-TEST-6: проверки плагина FindRuffOutput и FindPytestFailure запускают настоящие ruff и pytest — им
  // нужен проект на диске, подменить его интерфейсом нельзя.
  fun writeProjectFile(
      root: File,
      path: String,
      text: String,
  ) {
      val file = File(root, path)
      file.parentFile
          .mkdirs()
      file.writeText(text)
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*PythonTemplatesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 3: прежний setup и его записи в бейзлайнах удалены
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Setup.kt`, `Finding.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/FindingSpec.kt`, `FindingSpecData.kt`, `SetupSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml:19-20`, `scripts/detekt-baseline-test.xml:23-24,29-33,38,54,103-105,111-113,300-308`

- [ ] 1. Тест: не применим — удаление без новой логики; проверка — сборка `:scripts` и `:app` и detekt на уменьшенных бейзлайнах. Перед удалением — ничего вне удаляемых файлов не ссылается на `Setup`, `Finding` и данные `SetupSpecData`:
  `grep -rnE "standards\.setup\.(Setup|Finding|makeCheckMode|makeApplyMode|makeConfirmedMode|makeCrashMessage|makeProjectRoot)\b" scripts --include='*.kt'` — пусто.
  Ссылка нашлась — ⚠️, вопрос пользователю.
- [ ] 2. Удалить пять файлов из списка выше. Папки `scripts/src/main/kotlin/io/github/nakulov/standards/setup/` и `scripts/src/test/kotlin/io/github/nakulov/standards/setup/` после этого пусты — git их не хранит.
- [ ] 3. Бейзлайны — удалить строки целиком.
  `scripts/detekt-baseline-main.xml`:
  ```xml
      <ID>FunctionSignature:Labels.kt:Labels$private fun removeDefault: Finding</ID>
      <ID>FunctionSignature:Labels.kt:Labels.Companion$fun parse: List&lt;Label&gt;</ID>
  ```
  `scripts/detekt-baseline-test.xml`:
  ```xml
      <ID>FunctionOnlyReturningConstant:InitialBranchSpecData.kt:fun makeBranchNotFound: String</ID>
      <ID>FunctionOnlyReturningConstant:InitialBranchSpecData.kt:fun makeFirstCommitMessage: String</ID>
      <ID>FunctionOnlyReturningConstant:LabelsSpecData.kt:fun makeBadLineMessage: String</ID>
      <ID>FunctionOnlyReturningConstant:LabelsSpecData.kt:fun makeLabelsJq: String</ID>
      <ID>FunctionOnlyReturningConstant:LabelsSpecData.kt:fun makeLabelsPath: String</ID>
      <ID>FunctionOnlyReturningConstant:LabelsSpecData.kt:fun makeUnquotedMessage: String</ID>
      <ID>FunctionOnlyReturningConstant:LabelsSpecData.kt:fun makeUnquotedText: String</ID>
      <ID>FunctionOnlyReturningConstant:SetupSpecData.kt:fun makeCrashMessage: String</ID>
      <ID>FunctionSignature:InitialBranchSpecData.kt:fun makeBranchFinding: Finding</ID>
      <ID>NamedLiteralArgument:InitialBranchSpec.kt:InitialBranchSpec$"main с историей"</ID>
      <ID>NamedLiteralArgument:InitialBranchSpec.kt:InitialBranchSpec$"main с одним коммитом и --confirm: dev от main, основная, main удалена"</ID>
      <ID>NamedLiteralArgument:InitialBranchSpec.kt:InitialBranchSpec$"пустой репозиторий: первый коммит делает setup"</ID>
      <ID>NamedLiteralArgument:LabelsSpec.kt:LabelsSpec$"labels.yml: у метки type:task нужны name, color и description"</ID>
      <ID>NamedLiteralArgument:LabelsSpec.kt:LabelsSpec$"применение без --confirm"</ID>
      <ID>NamedLiteralArgument:LabelsSpec.kt:LabelsSpec$"применение с --confirm: метка с задачами удаляется"</ID>
      <ID>StubsInMockBlock:InitialBranchSpec.kt:InitialBranchSpec$every { gitHub.read(args = makeBranchesArgs()) }</ID>
      <ID>StubsInMockBlock:InitialBranchSpec.kt:InitialBranchSpec$every { gitHub.read(args = makeCommitsArgs()) }</ID>
      <ID>StubsInMockBlock:InitialBranchSpec.kt:InitialBranchSpec$every { gitHub.read(args = makeDefaultBranchArgs()) }</ID>
      <ID>StubsInMockBlock:InitialBranchSpec.kt:InitialBranchSpec$every { gitHub.read(args = makeDevBranchArgs()) }</ID>
      <ID>StubsInMockBlock:InitialBranchSpec.kt:InitialBranchSpec$every { gitHub.read(args = makeMainShaArgs()) }</ID>
      <ID>StubsInMockBlock:InitialBranchSpec.kt:InitialBranchSpec$every { gitHub.write(args = any()) }</ID>
      <ID>StubsInMockBlock:LabelsSpec.kt:LabelsSpec$every { gitHub.read(args = makeUsageArgs(encoded = "bug")) }</ID>
      <ID>StubsInMockBlock:LabelsSpec.kt:LabelsSpec$every { gitHub.read(args = makeUsageArgs(encoded = "good%20first%20issue")) }</ID>
      <ID>StubsInMockBlock:LabelsSpec.kt:LabelsSpec$every { gitHub.write(args = any()) }</ID>
  ```
  Проверка: `grep -cE ":(Labels|InitialBranchSpec|InitialBranchSpecData|LabelsSpec|LabelsSpecData|SetupSpecData)\.kt:" scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `:0` у обоих файлов.
- [ ] 4. Запустить `./gradlew :scripts:check :app:check` — `BUILD SUCCESSFUL`; упал `koverVerify` `:scripts` (порог 97) — ⚠️, вопрос пользователю, порог не снижается
- [ ] 5. Проверки языка — те же `./gradlew :scripts:check :app:check` из шага 4
- [ ] 6. Коммит — удаление и бейзлайны вместе

### Приёмка
- [ ] Что даёт этот PR — у setup одна схема: `grep -rnE "SetupEntry|Setup\.Step|Legacy" scripts/app/src --include='*.kt'` находит только `LegacyCommand`/`LegacyCliModule` (#211)
- [ ] Крайние случаи: каждый режим — случаем `SetupRunnerSpec`, где режим меняет вывод (`CHECK` — «сверка…», `APPLY` — «удаляющее действие без --confirm…», `CONFIRM` — «подтверждение: удаляющее действие выполняется»); следующий шаг после отклонения — случаем «отклонение в первом шаге»
- [ ] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [ ] Критерии цели из «Обзора»:
  - `ls scripts/src/main/kotlin/io/github/nakulov/standards/setup scripts/src/test/kotlin/io/github/nakulov/standards/setup` — `No such file or directory` у обеих;
  - `SetupEntry.kt` нет, `SetupModule.provideSteps(): List<SetupStep>`;
  - записи бейзлайнов `:scripts` сверены с файлами на диске — отсутствующих нет;
  - `./gradlew build` — `BUILD SUCCESSFUL`;
  - `task setup --check` — в «После завершения».

## Открыто
- нет

## После завершения
- Ручная проверка: собрать и поставить `task` из ветки, в настроенном репозитории `task setup --check` — по каждому из 10 шагов строка `[ok] <область>`, код выхода 0.
