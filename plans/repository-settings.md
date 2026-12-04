# Настройки репозитория по схеме ядра

**Цель:** шаг `setup` «настройки» работает по схеме ядра «спросить → решить → выполнить»: факты собирает адаптер, решение — чистая функция `:core`, изменение — одно действие одним PATCH.
**Архитектура:** порт области `RepositorySetupFactSource` в `:core` со сборщиком `RepositorySetupFacts` в `:adapters`; факты `RepositorySettingsFacts` с эталоном и `decideRepositorySettings()` в `:core`; действие `RepositorySetupAction.UpdateRepositorySettings` внутри `GitHubAction` с обработчиком `RepositorySetupActionHandler`. Старый шаг `RepositorySettings` уходит, на его месте в `SetupModule` — шаг ядра.
**Стек:** Kotlin, kotlinx.serialization (DTO ответа `gh api`), Dagger (`:app`), Kotest + KotestKit + MockK.

---

## Ограничения
- Не трогать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Rulesets.kt`, `Labels.kt`, `BoardSetup.kt` и их строки `SetupEntry.Legacy(…)` в `SetupModule.kt` — соседние подзадачи эпика #165.
- `:core` — только Kotlin, без библиотек (`scripts/ARCHITECTURE.md`, «Правила»).
- Бейзлайн detekt не пополняется; строка удалённой `RepositorySettingsSpec` из `scripts/detekt-baseline-test.xml` уходит.
- Без `@Suppress`.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: шаг «настройки» на схеме ядра — факты 12 полей репозитория, решение, одно действие PATCH.
- Какую проблему решает, что даёт: старый шаг сам вызывает `gh api`, разбирает `--jq` табуляциями и решает в одной функции, тесты — на моках `GitHub`; теперь решение — чистая спека без моков, разбор — DTO, правило squash-пары — в решении.
- Как встраивается: строка порта в `FactSource`, делегат в `AdapterFactSource`, ветка `is GitHubAction.RepositorySetupAction` в `GitHubActionHandler`, `create…Entry()` на месте `Legacy(RepositorySettings…)`.
- Критерии цели:
  - спека `decideRepositorySettings` зелёная, без моков;
  - спеки обработчика действия, сборщика фактов и DTO зелёные;
  - старый шаг `RepositorySettings` и его спеки удалены;
  - `task setup --check` в настроенном репозитории: `[ok] настройки`.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/RepositorySettings.kt` — старый шаг: эталон 12 полей, squash-пара, PATCH с `-F`/`-f`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/InitialBranchFacts.kt` — образец фактов с решением-расширением;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositoryBranchFacts.kt` — образец сборщика фактов на `GitHub` + `GitHubJson`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RepositoryResponse.kt` — образец DTO ответа;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:25` — `when` по `GitHubAction`;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:67` — `SetupEntry.Legacy(RepositorySettings(gitHub))`.
- Паттерны: решение — расширение `Facts.decide…(): StepResult` в файле фактов; строка отчёта `[ok] <область>` — `StepResult.toOkLine()` (`StepResult.kt:25`), если строк нет; действие — `describe()` до выполнения, `report()` после.
- Зависимости: `GitHub.read`/`write` (`GitHub.kt:39`, `GitHub.kt:77`), `GitHubJson.decode` (`GitHubJson.kt:17`) — сбой разбора → `TaskError.Failure`.

## Структура файлов

Действие настроек и его выполнение (PR 1):
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:76` — sealed `RepositorySetupAction` с `UpdateRepositorySettings(changes)`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/SettingChange.kt` — изменение одного поля: имя, было, стало
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — тексты и `isDestructive` действия настроек
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt` — выполнение действий шагов над репозиторием; вход: `perform(action: GitHubAction.RepositorySetupAction)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandlerSpec.kt`, `RepositorySetupActionHandlerSpecData.kt` — аргументы PATCH
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:18` — ветка `is GitHubAction.RepositorySetupAction`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt` — случай ветки

Факты настроек и решение по ним (PR 2):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RepositorySettingsFacts.kt` — факты 12 полей, эталон, `decideRepositorySettings()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RepositorySettingsFactsSpec.kt`, `RepositorySettingsFactsSpecData.kt` — решение
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RepositorySettingsResponse.kt` — DTO настроек из ответа `gh api repos/{owner}/{repo}`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RepositorySettingsResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/repository_settings.json`, `repository_settings_without_admin.json` — соответствие DTO формату

Шаг настроек на ядре (PR 3):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/RepositorySetupFactSource.kt` — порт области «репозиторий GitHub»; вход: `getRepositorySettings(): RepositorySettingsFacts`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:13` — строка порта
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt` — сборщик фактов области
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpec.kt`, `RepositorySetupFactsSpecData.kt` — разбор ответа в факты
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:12` — делегат порта
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — случай делегата
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:67` — `createRepositorySettingsEntry()` вместо `Legacy`
- Изменить: `scripts/detekt-baseline-test.xml:202` — убрать строку удалённой спеки
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/RepositorySettings.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/RepositorySettingsSpec.kt`, `RepositorySettingsSpecData.kt`

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга (#225, решения 1 и 5; #259, решения 1–4) — порт на область, факты с эталоном в `:core`, одно действие на все поля, DTO вместо `--jq`.
- Решения:
  - значения полей сравниваются строками (`toString()`), `null` → `"null"`: поле, которое GitHub не прислал (нет прав администратора), отличается от эталона, как в старом шаге (`jq tostring`); `SettingChange` — без nullable-полей;
  - squash-пара: отличается заголовок или тело — в `changes` оба, у неотличающегося `from == to`; строка `describe()`/`report()` показывает только отличающиеся (`from != to`), PATCH несёт оба;
  - текст строки — из старого шага: `<поле>: <было> → <стало>`, поля через `, ` — одна строка на шаг;
  - эталон — `private val STANDARD` над функцией решения, как `FIRST_COMMIT_PATHS` в `InitialBranchFacts.kt:14`: нужен только решению; спека задаёт ожидаемое литералами;
  - `RepositorySettingsResponse` — отдельный DTO, не поля в `RepositoryResponse`: у того `defaultBranch` обязательный, другая задача и своя спека;
  - перевод DTO → факты — в сборщике (`RepositorySetupFacts`), не в DTO: модель сети не знает модель ядра; покрыт спекой сборщика;
  - `RepositorySetupAction` вложен в `GitHubAction` (наследники sealed — внутри него, KT-NAME-3), обработчик свой — иначе `GitHubActionHandler` перейдёт порог `TooManyFunctions`, когда добавятся rulesets и метки.
- Как вписывается в систему: шаг стоит на том же месте списка; `gitHub` в `provideEntries` остаётся для `Rulesets`, `Labels`, `BoardSetup`.
- Обратная совместимость: не нужна — внутренний код; меняется только вывод: `[ok] настройки` вместо `[ok] настройки: соответствуют стандарту`, отличия — одной строкой вместо строки на поле.
- Запасной: нет — альтернатива одна и отклонена на груминге.
- Отклонено:
  - порт на шаг — против правила `FactSource.kt:3–5`, `FactSource` до 8 родителей;
  - действие на поле — N запросов, пара squash ломается.

## Технические детали
- Структуры данных: `RepositorySettingsFacts` — 12 nullable-полей (`Boolean?`, `String?`, `= null`); `SettingChange(name: String, from: String, to: String)`; `GitHubAction.RepositorySetupAction.UpdateRepositorySettings(changes: List<SettingChange>)`, `isDestructive = false`.
- Параметры и форматы: PATCH `gh api --method PATCH repos/{owner}/{repo}`, на поле — `-F name=value` для `true`/`false` (JSON-булево), `-f name=value` для строк.
- Поток обработки: `RepositorySetupFacts.getRepositorySettings()` → `gh api repos/{owner}/{repo}` → `RepositorySettingsResponse` → `RepositorySettingsFacts` → `decideRepositorySettings()` → `StepResult(area = "настройки", actions = [UpdateRepositorySettings] или пусто)` → `GitHubActionHandler` → `RepositorySetupActionHandler` → один PATCH. Второй проход сходится: после PATCH факты равны эталону.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: настройки применяются одним действием
  - [x] Задача 1: действие `UpdateRepositorySettings`
  - [x] Задача 2: обработчик действий шагов над репозиторием
  - [x] Приёмка
- PR 2: решение по фактам настроек
  - [x] Задача 3: факты настроек и `decideRepositorySettings`
  - [x] Задача 4: DTO ответа настроек
  - [x] Приёмка
- PR 3: шаг настроек работает на ядре
  - [x] Задача 5: порт и сборщик фактов области «репозиторий GitHub»
  - [x] Задача 6: шаг ядра вместо старого
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task setup --check` в настроенном репозитории и в репозитории с отличием (раздел «После завершения»)

## PR 1: настройки применяются одним действием
**Объём:** `:core` — действие и `SettingChange`; `:adapters` — обработчик и ветка; ≈ 9 файлов

### Задача 1: действие `UpdateRepositorySettings` — одна строка отчёта на все поля
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:76` — `RepositorySetupAction`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/SettingChange.kt`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt`

- [x] 1. Падающий тест: тексты и `isDestructive` действия настроек; неотличающееся поле squash-пары в строку не попадает.
  В `GitHubActionSpecData.kt` — в конец файла:
  ```kotlin
  const val SETTINGS_ACTION_TEXT = "squash_merge_commit_message: COMMIT_MESSAGES → PR_BODY, has_wiki: true → false"

  fun makeSquashWikiSettingsUpdate(): GitHubAction.RepositorySetupAction.UpdateRepositorySettings {
      return GitHubAction.RepositorySetupAction.UpdateRepositorySettings(
          changes = listOf(
              SettingChange(
                  name = "squash_merge_commit_title",
                  from = "PR_TITLE",
                  to = "PR_TITLE",
              ),
              SettingChange(
                  name = "squash_merge_commit_message",
                  from = "COMMIT_MESSAGES",
                  to = "PR_BODY",
              ),
              SettingChange(
                  name = "has_wiki",
                  from = "true",
                  to = "false",
              ),
          ),
      )
  }
  ```
  В `GitHubActionSpec.kt` — по случаю в каждый из трёх `withGivens`:
  ```kotlin
  withGivens(
      nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
      case(arg1 = makeReplacingDevCreate(), arg2 = BRANCH_ACTION_CREATE_DESCRIPTION),
      case(arg1 = makeReplacingDevDefault(), arg2 = BRANCH_ACTION_DEFAULT_DESCRIPTION),
      case(arg1 = makeMainDelete(), arg2 = BRANCH_ACTION_DELETE_DESCRIPTION),
      case(arg1 = makeSquashWikiSettingsUpdate(), arg2 = SETTINGS_ACTION_TEXT),
  ) { action, expected ->
      shouldReturnTest(expected) {
          action.describe()
      }
  }

  withGivens(
      nameFn = { case -> "строка после выполнения: ${case.arg1}" },
      case(arg1 = makeReplacingDevCreate(), arg2 = BRANCH_ACTION_CREATE_REPORT),
      case(arg1 = makeReplacingDevDefault(), arg2 = BRANCH_ACTION_DEFAULT_REPORT),
      case(arg1 = makeMainDelete(), arg2 = BRANCH_ACTION_DELETE_REPORT),
      case(arg1 = makeSquashWikiSettingsUpdate(), arg2 = SETTINGS_ACTION_TEXT),
  ) { action, expected ->
      shouldReturnTest(expected) {
          action.report()
      }
  }

  withGivens(
      nameFn = { case -> "удаляющее: ${case.arg1}" },
      case(arg1 = makeReplacingDevCreate(), arg2 = true),
      case(arg1 = makeEmptyRepositoryDevDefault(), arg2 = false),
      case(arg1 = makeReplacingDevDefault(), arg2 = true),
      case(arg1 = makeMainDelete(), arg2 = true),
      case(arg1 = makeSquashWikiSettingsUpdate(), arg2 = false),
  ) { action, expected ->
      shouldReturnTest(expected) {
          action.isDestructive
      }
  }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Unresolved reference: RepositorySetupAction`
- [x] 3. Минимальный код.
  `SettingChange.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  /** Поле настроек [name] меняется с [from] на [to]; значения — строками, как их передаёт `gh api`. */
  data class SettingChange(
      val name: String,
      val from: String,
      val to: String,
  )
  ```
  В `GitHubAction.kt` — после `DeleteBranch`, внутри `GitHubAction`:
  ```kotlin
      /**
       * Действия шагов `setup` над репозиторием GitHub — свой обработчик: обработчик области GitHub не перерастает
       * порог `TooManyFunctions`.
       */
      sealed interface RepositorySetupAction : GitHubAction {

          /**
           * Изменить настройки репозитория одним запросом. В [changes] бывают поля с `from == to` — партнёр
           * squash-пары: GitHub меняет заголовок и тело только вместе; в строку отчёта они не попадают.
           */
          data class UpdateRepositorySettings(
              val changes: List<SettingChange>,
          ) : RepositorySetupAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return formatChanges()
              }

              override fun report(): String {
                  return formatChanges()
              }

              private fun formatChanges(): String {
                  return changes.filter { change -> change.from != change.to }
                      .joinToString(separator = ", ") { change -> "${change.name}: ${change.from} → ${change.to}" }
              }
          }
      }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`; `:adapters` пока не собирается: `when` в `GitHubActionHandler` не исчерпывающий — чинит задача 2 того же PR
- [x] 6. Коммит — тест и код вместе

### Задача 2: обработчик действий шагов над репозиторием — один PATCH
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandlerSpec.kt`, `RepositorySetupActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:18` — параметр и ветка
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt` — случай ветки

- [x] 1. Падающий тест: PATCH с `-f` для строк, `-F` для булевых, оба поля squash-пары; `GitHubActionHandler` передаёт действие обработчику.
  `RepositorySetupActionHandlerSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
  import io.github.nakulov.standards.action.SettingChange

  fun makeRepositorySettingsUpdate(): RepositorySetupAction.UpdateRepositorySettings {
      return RepositorySetupAction.UpdateRepositorySettings(
          changes = listOf(
              SettingChange(
                  name = "squash_merge_commit_title",
                  from = "PR_TITLE",
                  to = "PR_TITLE",
              ),
              SettingChange(
                  name = "squash_merge_commit_message",
                  from = "COMMIT_MESSAGES",
                  to = "PR_BODY",
              ),
              SettingChange(
                  name = "has_wiki",
                  from = "true",
                  to = "false",
              ),
          ),
      )
  }

  fun makeRepositorySettingsPatchArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "PATCH",
          "repos/{owner}/{repo}",
          "-f",
          "squash_merge_commit_title=PR_TITLE",
          "-f",
          "squash_merge_commit_message=PR_BODY",
          "-F",
          "has_wiki=false",
      )
  }
  ```
  `RepositorySetupActionHandlerSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.github.GitHub
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class RepositorySetupActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub>()
      val handler = RepositorySetupActionHandler(gitHub)

      given(name = "настройки: строки, булево и squash-пара") {
          every { gitHub.write(makeRepositorySettingsPatchArgs()) } returns ""
          `when` {
              handler.perform(makeRepositorySettingsUpdate())
              then {
                  verifySequence { gitHub.write(makeRepositorySettingsPatchArgs()) }
              }
          }
      }
  })
  ```
  В `GitHubActionHandlerSpec.kt` — мок обработчика, четвёртый аргумент конструктора и случай в конец спеки:
  ```kotlin
      val gitHub = mockk<GitHub>()
      val repositorySetup = mockk<RepositorySetupActionHandler>()
      val handler = GitHubActionHandler(
          issues,
          board,
          gitHub,
          repositorySetup,
      )
  ```
  ```kotlin
      given(name = "действие шага над репозиторием") {
          justRun { repositorySetup.perform(makeRepositorySettingsUpdate()) }
          `when` {
              handler.perform(makeRepositorySettingsUpdate())
              then {
                  verifySequence { repositorySetup.perform(makeRepositorySettingsUpdate()) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RepositorySetupActionHandlerSpec*'` — падает: `Unresolved reference: RepositorySetupActionHandler`
- [x] 3. Минимальный код.
  `RepositorySetupActionHandler.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.GitHub.Companion.API
  import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
  import jakarta.inject.Inject

  private const val BOOLEAN_FIELD = "-F"
  private const val STRING_FIELD = "-f"

  /** Выполнение действий шагов `setup` над репозиторием GitHub. Новый тип [RepositorySetupAction] — ветка здесь. */
  class RepositorySetupActionHandler
  @Inject constructor(
      private val gitHub: GitHub,
  ) {

      fun perform(action: RepositorySetupAction) {
          when (action) {
              is RepositorySetupAction.UpdateRepositorySettings -> updateSettings(action)
          }
      }

      private fun updateSettings(action: RepositorySetupAction.UpdateRepositorySettings) {
          val fields = action.changes
              .flatMap { change -> listOf(toFieldFlag(change.to), "${change.name}=${change.to}") }
          val patch = listOf(
              API,
              "--method",
              "PATCH",
              REPOSITORY,
          )
          gitHub.write(patch + fields)
      }

      // -F передаёт true/false JSON-булевым, -f — строкой: булево поле GitHub строку "true" не принимает.
      private fun toFieldFlag(value: String): String {
          return if (value == "true" || value == "false") BOOLEAN_FIELD else STRING_FIELD
      }
  }
  ```
  В `GitHubActionHandler.kt` — KDoc, параметр и ветка:
  ```kotlin
  /**
   * Выполнение действий области GitHub и доски. Новый тип [GitHubAction] — ветка здесь и случай в спеке; действия шагов
   * над репозиторием — в [RepositorySetupActionHandler].
   */
  class GitHubActionHandler
  @Inject constructor(
      private val issues: Issues,
      private val board: Board,
      private val gitHub: GitHub,
      private val repositorySetup: RepositorySetupActionHandler,
  ) {

      fun perform(action: GitHubAction) {
          when (action) {
              is GitHubAction.MoveCard -> moveCard(action)
              is GitHubAction.CreateBranch -> createBranch(action)
              is GitHubAction.SetDefaultBranch -> setDefaultBranch(action)
              is GitHubAction.DeleteBranch -> deleteBranch(action)
              is GitHubAction.RepositorySetupAction -> repositorySetup.perform(action)
          }
      }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RepositorySetupActionHandlerSpec*'` и `./gradlew :adapters:test --tests '*GitHubActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: действие даёт одну строку на все поля, обработчик — один PATCH
- [x] Крайние случаи обработаны: неотличающееся поле пары не в строке, но в PATCH; булево — `-F`, строка — `-f`
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 2: решение по фактам настроек
**Объём:** `:core` — факты с решением; `:adapters` — DTO ответа; ≈ 7 файлов

### Задача 3: факты настроек и `decideRepositorySettings` — отличия одним действием
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RepositorySettingsFacts.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RepositorySettingsFactsSpec.kt`, `RepositorySettingsFactsSpecData.kt`

- [x] 1. Падающий тест: совпадает → без действий; отличаются тело squash и wiki → одно действие с парой; отличается только заголовок squash → пара; поле не пришло (`null`) → отличие `null → false`.
  `RepositorySettingsFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
  import io.github.nakulov.standards.action.SettingChange

  const val SETTINGS_AREA = "настройки"

  fun makeStandardSettingsFacts(): RepositorySettingsFacts {
      return makeSettingsFacts(
          title = "PR_TITLE",
          message = "PR_BODY",
          hasWiki = false,
      )
  }

  fun makeSquashMessageWikiFacts(): RepositorySettingsFacts {
      return makeSettingsFacts(
          title = "PR_TITLE",
          message = "COMMIT_MESSAGES",
          hasWiki = true,
      )
  }

  fun makeSquashTitleFacts(): RepositorySettingsFacts {
      return makeSettingsFacts(
          title = "COMMIT_OR_PR_TITLE",
          message = "PR_BODY",
          hasWiki = false,
      )
  }

  fun makeNoWikiFieldFacts(): RepositorySettingsFacts {
      return makeSettingsFacts(
          title = "PR_TITLE",
          message = "PR_BODY",
          hasWiki = null,
      )
  }

  fun makeSettingsOkResult(): StepResult {
      return StepResult(
          area = SETTINGS_AREA,
          actions = emptyList(),
          messages = emptyList(),
      )
  }

  fun makeSquashMessageWikiResult(): StepResult {
      return makeSettingsUpdateResult(
          changes = listOf(
              SettingChange(
                  name = "squash_merge_commit_title",
                  from = "PR_TITLE",
                  to = "PR_TITLE",
              ),
              SettingChange(
                  name = "squash_merge_commit_message",
                  from = "COMMIT_MESSAGES",
                  to = "PR_BODY",
              ),
              SettingChange(
                  name = "has_wiki",
                  from = "true",
                  to = "false",
              ),
          ),
      )
  }

  fun makeSquashTitleResult(): StepResult {
      return makeSettingsUpdateResult(
          changes = listOf(
              SettingChange(
                  name = "squash_merge_commit_title",
                  from = "COMMIT_OR_PR_TITLE",
                  to = "PR_TITLE",
              ),
              SettingChange(
                  name = "squash_merge_commit_message",
                  from = "PR_BODY",
                  to = "PR_BODY",
              ),
          ),
      )
  }

  fun makeNoWikiFieldResult(): StepResult {
      return makeSettingsUpdateResult(
          changes = listOf(
              SettingChange(
                  name = "has_wiki",
                  from = "null",
                  to = "false",
              ),
          ),
      )
  }

  private fun makeSettingsFacts(
      title: String,
      message: String,
      hasWiki: Boolean?,
  ): RepositorySettingsFacts {
      return RepositorySettingsFacts(
          canSquashMerge = true,
          canMergeCommit = false,
          canRebaseMerge = false,
          squashMergeCommitTitle = title,
          squashMergeCommitMessage = message,
          shouldDeleteBranchOnMerge = true,
          canUpdateBranch = true,
          canAutoMerge = false,
          hasIssues = true,
          hasProjects = true,
          hasWiki = hasWiki,
          hasDiscussions = false,
      )
  }

  private fun makeSettingsUpdateResult(changes: List<SettingChange>): StepResult {
      return StepResult(
          area = SETTINGS_AREA,
          actions = listOf(RepositorySetupAction.UpdateRepositorySettings(changes = changes)),
          messages = emptyList(),
      )
  }
  ```
  `RepositorySettingsFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class RepositorySettingsFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "настройки: ${case.arg1}" },
          case(
              arg1 = "по стандарту",
              arg2 = makeStandardSettingsFacts(),
              arg3 = makeSettingsOkResult(),
          ),
          case(
              arg1 = "тело squash и wiki",
              arg2 = makeSquashMessageWikiFacts(),
              arg3 = makeSquashMessageWikiResult(),
          ),
          case(
              arg1 = "только заголовок squash",
              arg2 = makeSquashTitleFacts(),
              arg3 = makeSquashTitleResult(),
          ),
          case(
              arg1 = "wiki не пришла",
              arg2 = makeNoWikiFieldFacts(),
              arg3 = makeNoWikiFieldResult(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideRepositorySettings()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*RepositorySettingsFactsSpec*'` — падает: `Unresolved reference: RepositorySettingsFacts`
- [x] 3. Минимальный код — `RepositorySettingsFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
  import io.github.nakulov.standards.action.SettingChange

  private const val AREA = "настройки"
  private const val SQUASH_TITLE = "squash_merge_commit_title"
  private const val SQUASH_MESSAGE = "squash_merge_commit_message"
  private val SQUASH_PAIR = setOf(SQUASH_TITLE, SQUASH_MESSAGE)

  // Только squash с заголовком и описанием PR, автоудаление веток, кнопка «Update branch», wiki и discussions
  // выключены, auto-merge выключен — сливает человек.
  private val STANDARD = RepositorySettingsFacts(
      canSquashMerge = true,
      canMergeCommit = false,
      canRebaseMerge = false,
      squashMergeCommitTitle = "PR_TITLE",
      squashMergeCommitMessage = "PR_BODY",
      shouldDeleteBranchOnMerge = true,
      canUpdateBranch = true,
      canAutoMerge = false,
      hasIssues = true,
      hasProjects = true,
      hasWiki = false,
      hasDiscussions = false,
  )

  /**
   * Настройки репозитория GitHub, которые сверяет стандарт. `null` — GitHub поле не прислал (нет прав администратора):
   * такое поле отличается от эталона.
   */
  data class RepositorySettingsFacts(
      val canSquashMerge: Boolean? = null,
      val canMergeCommit: Boolean? = null,
      val canRebaseMerge: Boolean? = null,
      val squashMergeCommitTitle: String? = null,
      val squashMergeCommitMessage: String? = null,
      val shouldDeleteBranchOnMerge: Boolean? = null,
      val canUpdateBranch: Boolean? = null,
      val canAutoMerge: Boolean? = null,
      val hasIssues: Boolean? = null,
      val hasProjects: Boolean? = null,
      val hasWiki: Boolean? = null,
      val hasDiscussions: Boolean? = null,
  )

  /**
   * Отличия от эталона — одним действием: GitHub меняет поля одним PATCH. Заголовок и тело squash-коммита GitHub
   * принимает только парой — отличается одно, в действие идут оба.
   */
  fun RepositorySettingsFacts.decideRepositorySettings(): StepResult {
      val actual = toValues()
      val standard = STANDARD.toValues()
      val differing = standard.keys
          .filter { name -> actual[name] != standard[name] }
      val isSquashChanging = differing.any { name -> name in SQUASH_PAIR }
      val changes = standard.filterKeys { name -> name in differing || (isSquashChanging && name in SQUASH_PAIR) }
          .map { (name, value) ->
              SettingChange(
                  name = name,
                  from = actual.getValue(name),
                  to = value,
              )
          }
      val actions = if (changes.isEmpty()) {
          emptyList()
      } else {
          listOf(RepositorySetupAction.UpdateRepositorySettings(changes = changes))
      }
      return StepResult(
          area = AREA,
          actions = actions,
          messages = emptyList(),
      )
  }

  // Имена — поля `gh api`, значения — строками, как их передаёт `-f`/`-F`; `null` → "null", как `tostring` старого шага.
  private fun RepositorySettingsFacts.toValues(): Map<String, String> {
      return mapOf(
          "allow_squash_merge" to canSquashMerge.toString(),
          "allow_merge_commit" to canMergeCommit.toString(),
          "allow_rebase_merge" to canRebaseMerge.toString(),
          SQUASH_TITLE to squashMergeCommitTitle.toString(),
          SQUASH_MESSAGE to squashMergeCommitMessage.toString(),
          "delete_branch_on_merge" to shouldDeleteBranchOnMerge.toString(),
          "allow_update_branch" to canUpdateBranch.toString(),
          "allow_auto_merge" to canAutoMerge.toString(),
          "has_issues" to hasIssues.toString(),
          "has_projects" to hasProjects.toString(),
          "has_wiki" to hasWiki.toString(),
          "has_discussions" to hasDiscussions.toString(),
      )
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*RepositorySettingsFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (покрытие `:core` — 100)
- [x] 6. Коммит — тест и код вместе

### Задача 4: DTO ответа настроек — разбор без `--jq`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RepositorySettingsResponse.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RepositorySettingsResponseSpec.kt`
- Создать: `scripts/adapters/src/test/resources/dto/github/repository_settings.json`, `repository_settings_without_admin.json`

- [x] 1. Падающий тест: полный ответ ↔ DTO; ответ без полей администратора → `null`.
  `repository_settings.json`:
  ```json
  {
    "allow_squash_merge": true,
    "allow_merge_commit": false,
    "allow_rebase_merge": false,
    "squash_merge_commit_title": "PR_TITLE",
    "squash_merge_commit_message": "COMMIT_MESSAGES",
    "delete_branch_on_merge": true,
    "allow_update_branch": true,
    "allow_auto_merge": false,
    "has_issues": true,
    "has_projects": true,
    "has_wiki": true,
    "has_discussions": false
  }
  ```
  `repository_settings_without_admin.json`:
  ```json
  {
    "id": 1296269,
    "has_issues": true,
    "has_projects": true,
    "has_wiki": false,
    "has_discussions": false
  }
  ```
  `RepositorySettingsResponseSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class RepositorySettingsResponseSpec : BehaviorSpec({
      val response = RepositorySettingsResponse(
          canSquashMerge = true,
          canMergeCommit = false,
          canRebaseMerge = false,
          squashMergeCommitTitle = "PR_TITLE",
          squashMergeCommitMessage = "COMMIT_MESSAGES",
          shouldDeleteBranchOnMerge = true,
          canUpdateBranch = true,
          canAutoMerge = false,
          hasIssues = true,
          hasProjects = true,
          hasWiki = true,
          hasDiscussions = false,
      )

      withJson(json = GitHubJson.format) {
          shouldDecodeTest(resource = "dto/github/repository_settings.json", expected = response)
          shouldEncodeTest(value = response, resource = "dto/github/repository_settings.json")
          shouldDecodeTest(
              resource = "dto/github/repository_settings_without_admin.json",
              expected = RepositorySettingsResponse(
                  hasIssues = true,
                  hasProjects = true,
                  hasWiki = false,
                  hasDiscussions = false,
              ),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RepositorySettingsResponseSpec*'` — падает: `Unresolved reference: RepositorySettingsResponse`
- [x] 3. Минимальный код — `RepositorySettingsResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /**
   * Ответ `gh api repos/{owner}/{repo}`: настройки, которые сверяет стандарт. Поля слияния GitHub присылает только
   * администратору — без прав они `null`.
   */
  @Serializable
  data class RepositorySettingsResponse(
      @SerialName("allow_squash_merge")
      val canSquashMerge: Boolean? = null,
      @SerialName("allow_merge_commit")
      val canMergeCommit: Boolean? = null,
      @SerialName("allow_rebase_merge")
      val canRebaseMerge: Boolean? = null,
      @SerialName("squash_merge_commit_title")
      val squashMergeCommitTitle: String? = null,
      @SerialName("squash_merge_commit_message")
      val squashMergeCommitMessage: String? = null,
      @SerialName("delete_branch_on_merge")
      val shouldDeleteBranchOnMerge: Boolean? = null,
      @SerialName("allow_update_branch")
      val canUpdateBranch: Boolean? = null,
      @SerialName("allow_auto_merge")
      val canAutoMerge: Boolean? = null,
      @SerialName("has_issues")
      val hasIssues: Boolean? = null,
      @SerialName("has_projects")
      val hasProjects: Boolean? = null,
      @SerialName("has_wiki")
      val hasWiki: Boolean? = null,
      @SerialName("has_discussions")
      val hasDiscussions: Boolean? = null,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RepositorySettingsResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: решение по фактам — без моков, DTO читает ответ GitHub
- [x] Крайние случаи обработаны: только заголовок squash → пара; поле `null` → отличие; ответ без прав администратора → `null`
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 3: шаг настроек работает на ядре
**Объём:** `:core` — порт; `:adapters` — сборщик и делегат; `:app` — шаг в списке; удаление старого шага; ≈ 9 файлов (удаления не считаются)

### Задача 5: порт и сборщик фактов области «репозиторий GitHub»
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/RepositorySetupFactSource.kt`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:13`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpec.kt`, `RepositorySetupFactsSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:12`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt`

- [x] 1. Падающий тест: все поля → факты; без прав администратора → `null`; ответ не по DTO → `TaskError.Failure`; `AdapterFactSource` делегирует.
  `RepositorySetupFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.setup.RepositorySettingsFacts

  const val SETUP_FACTS_SETTINGS = "{\"id\":1296269,\"allow_squash_merge\":true,\"allow_merge_commit\":false," +
      "\"allow_rebase_merge\":false,\"squash_merge_commit_title\":\"PR_TITLE\"," +
      "\"squash_merge_commit_message\":\"COMMIT_MESSAGES\",\"delete_branch_on_merge\":true," +
      "\"allow_update_branch\":true,\"allow_auto_merge\":false,\"has_issues\":true,\"has_projects\":true," +
      "\"has_wiki\":true,\"has_discussions\":false}"
  const val SETUP_FACTS_WITHOUT_ADMIN = "{\"id\":1296269,\"has_issues\":true,\"has_projects\":true," +
      "\"has_wiki\":false,\"has_discussions\":false}"
  const val SETUP_FACTS_BROKEN = "{\"has_wiki\":\"maybe\"}"

  fun makeCommitMessagesSettingsFacts(): RepositorySettingsFacts {
      return RepositorySettingsFacts(
          canSquashMerge = true,
          canMergeCommit = false,
          canRebaseMerge = false,
          squashMergeCommitTitle = "PR_TITLE",
          squashMergeCommitMessage = "COMMIT_MESSAGES",
          shouldDeleteBranchOnMerge = true,
          canUpdateBranch = true,
          canAutoMerge = false,
          hasIssues = true,
          hasProjects = true,
          hasWiki = true,
          hasDiscussions = false,
      )
  }

  fun makeWithoutAdminSettingsFacts(): RepositorySettingsFacts {
      return RepositorySettingsFacts(
          hasIssues = true,
          hasProjects = true,
          hasWiki = false,
          hasDiscussions = false,
      )
  }
  ```
  `RepositorySetupFactsSpec.kt` (аргументы `gh api repos/{owner}/{repo}` — `makeRepositoryArgs()` из `RepositoryBranchFactsSpecData.kt` того же пакета):
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowExactlyTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.GitHub
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class RepositorySetupFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub>()
      val facts = RepositorySetupFacts(gitHub)

      withGivens(
          nameFn = { case -> "настройки: ${case.arg1}" },
          case(
              arg1 = "все поля",
              arg2 = SETUP_FACTS_SETTINGS,
              arg3 = makeCommitMessagesSettingsFacts(),
          ),
          case(
              arg1 = "без прав администратора",
              arg2 = SETUP_FACTS_WITHOUT_ADMIN,
              arg3 = makeWithoutAdminSettingsFacts(),
          ),
      ) { name, response, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              every { gitHub.read(makeRepositoryArgs()) } returns response
              facts.getRepositorySettings()
          }
      }

      given(name = "ответ настроек не по DTO") {
          every { gitHub.read(makeRepositoryArgs()) } returns SETUP_FACTS_BROKEN
          shouldThrowExactlyTest<TaskError.Failure> {
              facts.getRepositorySettings()
          }
      }
  })
  ```
  В `AdapterFactSourceSpec.kt` — мок, аргумент конструктора и случай в конец спеки:
  ```kotlin
      val repositorySetup = mockk<RepositorySetupFacts> {
          every { getRepositorySettings() } returns makeCommitMessagesSettingsFacts()
      }
      val source = AdapterFactSource(
          git = git,
          gitHub = gitHub,
          file = file,
          settings = settings,
          initialBranch = initialBranch,
          repositorySetup = repositorySetup,
      )
  ```
  ```kotlin
      shouldReturnTest(expected = makeCommitMessagesSettingsFacts()) {
          source.getRepositorySettings()
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RepositorySetupFactsSpec*'` — падает: `Unresolved reference: RepositorySetupFacts` (красный прогон пропущен: код записан до запуска)
- [x] 3. Минимальный код.
  `RepositorySetupFactSource.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  import io.github.nakulov.standards.setup.RepositorySettingsFacts

  /** Факты шагов `setup` над репозиторием GitHub — только чтение; реализация — `:adapters`. */
  interface RepositorySetupFactSource {

      /** Настройки репозитория, которые сверяет стандарт. */
      fun getRepositorySettings(): RepositorySettingsFacts
  }
  ```
  `FactSource.kt` — последняя строка списка родителей:
  ```kotlin
  interface FactSource :
      GitFactSource,
      GitHubFactSource,
      FileFactSource,
      SettingsFactSource,
      InitialBranchFactSource,
      RepositorySetupFactSource
  ```
  `RepositorySetupFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.RepositorySetupFactSource
  import io.github.nakulov.standards.setup.RepositorySettingsFacts
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.GitHub.Companion.API
  import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
  import io.github.nakulov.standards.task.github.GitHubJson
  import io.github.nakulov.standards.task.github.RepositorySettingsResponse
  import jakarta.inject.Inject

  /**
   * Факты шагов `setup` над репозиторием GitHub: `gh api` с разбором по DTO. Ошибки `gh` и ответ не по DTO идут дальше
   * без обёртки, как в [RepositoryBranchFacts].
   */
  class RepositorySetupFacts
  @Inject constructor(
      private val gitHub: GitHub,
  ) : RepositorySetupFactSource {

      override fun getRepositorySettings(): RepositorySettingsFacts {
          val response = GitHubJson.decode(RepositorySettingsResponse.serializer(), gitHub.read(listOf(API, REPOSITORY)))
          return RepositorySettingsFacts(
              canSquashMerge = response.canSquashMerge,
              canMergeCommit = response.canMergeCommit,
              canRebaseMerge = response.canRebaseMerge,
              squashMergeCommitTitle = response.squashMergeCommitTitle,
              squashMergeCommitMessage = response.squashMergeCommitMessage,
              shouldDeleteBranchOnMerge = response.shouldDeleteBranchOnMerge,
              canUpdateBranch = response.canUpdateBranch,
              canAutoMerge = response.canAutoMerge,
              hasIssues = response.hasIssues,
              hasProjects = response.hasProjects,
              hasWiki = response.hasWiki,
              hasDiscussions = response.hasDiscussions,
          )
      }
  }
  ```
  `AdapterFactSource.kt` — импорт `io.github.nakulov.standards.fact.RepositorySetupFactSource`, параметр и делегат:
  ```kotlin
  class AdapterFactSource
  @Inject constructor(
      git: GitFacts,
      gitHub: GitHubFacts,
      file: FileFacts,
      settings: SettingsFacts,
      initialBranch: RepositoryBranchFacts,
      repositorySetup: RepositorySetupFacts,
  ) : FactSource,
      GitFactSource by git,
      GitHubFactSource by gitHub,
      FileFactSource by file,
      SettingsFactSource by settings,
      InitialBranchFactSource by initialBranch,
      RepositorySetupFactSource by repositorySetup
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RepositorySetupFactsSpec*'` и `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 6: шаг ядра вместо старого шага настроек
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:67`
- Изменить: `scripts/detekt-baseline-test.xml:202`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/RepositorySettings.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/RepositorySettingsSpec.kt`, `RepositorySettingsSpecData.kt`

Тест: не применим — `SetupModule` без спеки (сборка графа Dagger, как у прежних переводов шагов); поведение шага покрыто спеками задач 3 и 5, проверка — сборка и ручной запуск.

- [x] 1. `SetupModule.kt` — импорт `io.github.nakulov.standards.setup.RepositorySettings` заменить на `io.github.nakulov.standards.setup.decideRepositorySettings` (по алфавиту — после `decidePythonConfig`), строку списка — на вызов:
  ```kotlin
              createInitialBranchEntry(),
              createRepositorySettingsEntry(),
              SetupEntry.Legacy(Rulesets(gitHub, scratch)),
  ```
  и функцию после `createInitialBranchEntry()`:
  ```kotlin
      private fun createRepositorySettingsEntry(): SetupEntry {
          return SetupEntry.Core(
              step = SetupStep { facts ->
                  facts.getRepositorySettings()
                      .decideRepositorySettings()
              },
          )
      }
  ```
- [x] 2. Удалить `RepositorySettings.kt`, `RepositorySettingsSpec.kt`, `RepositorySettingsSpecData.kt`; в `scripts/detekt-baseline-test.xml` удалить строку `<ID>NamedLiteralArgument:RepositorySettingsSpec.kt:RepositorySettingsSpec$"применение: тело squash-коммита отличается — заголовок уходит парой"</ID>`
- [x] 3. Запустить `./gradlew :scripts:check :app:check` — `BUILD SUCCESSFUL`; падение `Unresolved reference: RepositorySettings` — осталась ссылка на старый шаг
- [x] 4. Запустить `./gradlew build` — `BUILD SUCCESSFUL`
- [x] 5. Коммит

### Приёмка
- [ ] Что даёт этот PR — проверено: шаг «настройки» собирает факты адаптером и решает ядром
- [ ] Крайние случаи обработаны: ответ не по DTO → `TaskError.Failure`, код 2
- [ ] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам: спека `decideRepositorySettings` без моков; спеки обработчика, сборщика и DTO; старый шаг удалён; `task setup --check` → `[ok] настройки`

## Открыто
- нет

## После завершения
- Ручная проверка:
  - `task setup --check` в настроенном репозитории — строка `[ok] настройки`, код 0;
  - в тестовом репозитории включить wiki → `task setup --check` — одна строка шага «настройки» с `has_wiki: true → false`; `task setup` — PATCH, повторный `task setup --check` — `[ok] настройки`.
