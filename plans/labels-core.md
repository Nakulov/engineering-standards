# Метки по схеме ядра

**Цель:** шаг `setup` «метки» работает по схеме ядра «спросить → решить → выполнить»: факты меток — сборщиком, решение — чистой `decideLabels()`, изменения — действиями `CreateLabel`, `UpdateLabel`, `DeleteLabel`; старый шаг `Labels` удалён.
**Архитектура:** факты меток добавляются в существующий порт `RepositorySetupFactSource` и его сборщик `RepositorySetupFacts`; решение и разбор `labels.yml` — `LabelFacts.kt` в `:core`; действия — `sealed interface LabelAction` внутри `RepositorySetupAction` со своим обработчиком `LabelActionHandler`, как `RepositorySetupAction` вынесен из `GitHubActionHandler`.
**Стек:** Kotlin, kotlinx.serialization, Kotest + KotestKit, mockk, Jimfs, Dagger (`:app`).

---

## Ограничения
- Не трогать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/BoardSetup.kt` — шаг доски переводит отдельная задача; `Setup.Step`, `Finding`, `scratch` в `SetupModule` остаются ради него.
- `GitHub.listRest` остаётся — его используют `Board.kt` и `Issues.kt`.
- Новых кодов выхода нет; `@Suppress` не добавляется.
- В PR 2 разбор `labels.yml` временно в двух местах: `LabelFacts.parseLabels` и `Labels.parse`; `Labels.parse` уходит в PR 3 вместе со старым шагом.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: шаг «метки» по схеме ядра; старый шаг `Labels` с `gh api`, табуляциями и решением по режиму в одной функции удаляется.
- Какую проблему решает, что даёт: решение о метках проверяется чистой спекой без моков; режим (`--check`, применение, `--confirm`) решает общий исполнитель, а не шаг; ответ `gh api` разбирается DTO, а не табуляциями.
- Как встраивается: `SetupModule` — `SetupEntry.Legacy(Labels(…))` → `createLabelsEntry()` на том же месте; `labels.yml` читает сборщик фактов из папки установки, а не сборка графа.
- Критерии цели:
  - спеки `decideLabels` и `parseLabels` зелёные, без моков;
  - спеки обработчика действий, сборщика фактов и DTO зелёные;
  - старый шаг `Labels.kt` и его спеки удалены;
  - `task setup --check` в настроенном репозитории: `[ok] метки`;
  - метка `bug` на задаче: без `--confirm` — «нужен --confirm», метка на месте.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Labels.kt` — старый шаг: тексты строк, `GITHUB_DEFAULTS`, `parse`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/RepositorySetupFactSource.kt` — порт фактов репозитория GitHub;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt` — `RepositorySetupAction` с четырьмя действиями;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt`, `RepositorySettingsFacts.kt` — образцы фактов и `decide…()`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt` — сборщик фактов;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt:134` — образец чтения шаблона из `launch.pluginRoot`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt` — обработчик, 9 функций;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:86` — `readPages(path)` (`--paginate --slurp`), `:77` — `write(args, input)`;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:59,70` — разбор `labels.yml` и `Legacy(Labels…)`;
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/TemplatesSpecData.kt:24` — `Labels.parse`.
- Паттерны: факты → `decide…(): StepResult` (`RulesetFacts.kt`); сообщения — `StepMessage(MessageKind.NOTE, …)`; `[ok] <область>` печатает исполнитель, когда за все проходы нет строк (`StepResult.toOkLine()`); сборщик — `GitHubJson.decode` по DTO, ошибки дальше без обёртки; спеки ядра — `withGivens` + `shouldReturnTest`; спеки адаптеров — мок `GitHub`, Jimfs для папки установки (`makeFactsFileSystem`, `makeFactsLaunch`, `makeFactsFile` из `FileFactsSpecData.kt`).
- Зависимости: `:scripts` видит `:core` (`scripts/build.gradle.kts:8`) — `TemplatesSpecData` вызывает `LabelFacts.parseLabels`; `Launch` уже в графе (его берёт `FileFacts`); detekt `TooManyFunctions` — порог по умолчанию 11 (`gradle-plugin/conventions/src/main/resources/standards/detekt.yml:15`, порог не задан).

## Структура файлов
PR 1 — действия над метками выполняются:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Label.kt` — модель метки
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt` — `sealed interface LabelAction` с тремя действиями внутри `RepositorySetupAction`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — `describe()`, `report()`, `isDestructive` трёх действий
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/LabelActionHandler.kt` — аргументы `gh api` для действий над метками; вход: `perform(action: LabelAction)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/LabelActionHandlerSpec.kt`, `LabelActionHandlerSpecData.kt` — аргументы по действиям, кодирование имени в пути
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt:27,31` — ветка `is LabelAction -> labels.perform(action)`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandlerSpec.kt` — конструктор и случай маршрута

PR 2 — ядро решает, что делать с метками:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LabelFacts.kt` — факты меток, `decideLabels()`, `LabelFacts.parseLabels(text, file)`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/LabelFactsSpec.kt`, `LabelFactsSpecData.kt` — решения и разбор
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/TemplatesSpecData.kt:3,24` — `LabelFacts.parseLabels` вместо `Labels.parse`

PR 3 — setup сверяет метки по схеме ядра:
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/LabelDto.kt` — метка в ответе списка
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/LabelDtoSpec.kt`, `scripts/adapters/src/test/resources/dto/github/label.json` — DTO по образцу ответа
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/RepositorySetupFactSource.kt` — `getLabels(): LabelFacts`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt` — `getLabels()`, `Launch` в конструкторе
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpec.kt`, `RepositorySetupFactsSpecData.kt` — случаи меток
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `createLabelsEntry()`, разбор `labels.yml` уходит
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt:6–7` — комментарий: `LabelsSpec` → `BoardSetupSpec`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Labels.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/LabelsSpec.kt`, `LabelsSpecData.kt` — старый шаг (в лимит не считаются)

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга #225 — один порт фактов на область «репозиторий GitHub», действие на метку, разбор `labels.yml` — чистая функция ядра, эталон читает сборщик фактов из папки установки.
- Решения:
  - `LabelAction` — свой `sealed interface` и свой `LabelActionHandler` — почему: в `RepositorySetupActionHandler` 9 функций, три ветки меток и кодирование имени дали бы 13 при пороге `TooManyFunctions` 11; тот же приём уже вынес `RepositorySetupAction` из `GitHubActionHandler` (изменено при плане, согласовано с пользователем 2026-12-04: PR 1 — 9 файлов вместо 6).
  - `Label` — в пакете `action`, рядом с `Ruleset` и `SettingChange`: модель нужна и действиям, и фактам.
  - `parseLabels` — в `companion object` `LabelFacts`, а не верхнеуровневой функцией — почему: KT-NAME-3, одна верхнеуровневая декларация на файл; `GITHUB_DEFAULTS` — там же, публичной константой: её берёт сборщик (как `RulesetFacts.STANDARD_NAMES`).
  - Строки после выполнения — в прошедшем времени («создана метка …», «метка … исправлена»), как у ruleset'ов; строки вместо выполнения и тексты удаления — из `Labels.kt`.
  - «Стоит ли метка на задачах» — ответ `issues?…&per_page=1` разбирается деревом `JsonArray`: поля задачи не нужны, только пуст ли массив; отдельный DTO ради длины массива — лишний файл.
  - Кодирование имени метки (`URLEncoder` + `+` → `%20`) — в двух местах: путь в `LabelActionHandler` и запрос в `RepositorySetupFacts`; дублирование двух строк проще общей функции в `GitHub.kt`, которая добавила бы ещё два файла в PR 3.
  - `labels.yml` нет в установке — `TaskError.Failure` «templates/github/labels.yml: нет в установке task — переустановите»; не читается (папка на месте файла, нет прав) — `Failure` «<путь>: не прочитан — проверьте права» с причиной; оба — как `FileFacts.readTemplate`/`readOrNull`; эталон читается до запросов к GitHub.
- Как вписывается в систему: шаг стоит на том же месте списка; исполнитель шагов выполняет действия по режиму: `--check` — строки `describe()`, применение — неудаляющие, `--confirm` — и удаляющие.
- Обратная совместимость: не нужна — внутренний код; меняется вывод: `[ok] метки` вместо «метки типа соответствуют стандарту» и только когда строк нет (раньше `[ok]` печатался и при удалении стандартных меток, `Labels.kt:43`).
- Запасной: нет — подход груминга без альтернатив, отклонённых нет.
- Отклонено: нет.

## Технические детали
- Структуры данных:
  - `Label(name, color, description)` — `color` шесть цифр hex без `#`; `description` из ответа `null` → `""`.
  - `LabelFacts(standard: List<Label>, actual: List<Label>, usedDefaults: Set<String>)`.
  - `LabelAction.CreateLabel(label)`, `UpdateLabel(label)` — неудаляющие; `DeleteLabel(name, isDestructive)` — удаляющее, когда метка стоит на задачах.
- Параметры и форматы `gh api`:
  - создать: `api --method POST repos/{owner}/{repo}/labels -f name=<имя> -f color=<цвет> -f description=<описание>`;
  - обновить: `api --method PATCH repos/{owner}/{repo}/labels/<имя в кодировке> -f color=… -f description=…`;
  - удалить: `api --method DELETE repos/{owner}/{repo}/labels/<имя в кодировке>`;
  - список: `readPages("repos/{owner}/{repo}/labels")` → `[[{…},…],…]`;
  - используется: `api repos/{owner}/{repo}/issues?state=all&per_page=1&labels=<имя в кодировке>` → `[]` или `[{…}]`.
- Поток обработки: `getLabels()` — 1) `labels.yml` из `launch.pluginRoot` → `parseLabels` (сломан — `Failure`, код 2); 2) все страницы меток → `actual`; 3) для имён из `actual`, что входят в `GITHUB_DEFAULTS`, — запрос «используется» → `usedDefaults`. `decideLabels()` — для каждой метки эталона: нет → `CreateLabel`; цвет без учёта регистра или описание отличаются → `UpdateLabel`; затем для каждой стандартной метки GitHub из `actual` по порядку ответа — `DeleteLabel(name, isDestructive = name in usedDefaults)`; прочие имена по алфавиту — одна `NOTE`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: действия над метками выполняются
  - [x] Задача 1: Действия над метками в ядре
  - [x] Задача 2: Обработчик действий над метками
  - [x] Приёмка
- PR 2: ядро решает, что делать с метками
  - [x] Задача 3: Решение о метках
  - [x] Задача 4: Разбор `labels.yml` в ядре
  - [x] Приёмка
- PR 3: setup сверяет метки по схеме ядра
  - [ ] Задача 5: DTO метки
  - [ ] Задача 6: Сборщик фактов меток
  - [ ] Задача 7: Шаг «метки» в графе, старый шаг удалён
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task setup` в настроенном репозитории — раздел «После завершения».

## PR 1: действия над метками выполняются
**Объём:** `action/Label.kt`, `action/GitHubAction.kt` и спека с данными — действия; `LabelActionHandler.kt` и спека с данными — выполнение; `RepositorySetupActionHandler.kt` и спека — маршрут; ≈ 9 файлов

### Задача 1: Действия над метками в ядре
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Label.kt` — модель метки
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt` — `LabelAction` внутри `RepositorySetupAction`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — случаи трёх действий

- [x] 1. Падающий тест: строки и `isDestructive` трёх действий.
  В конец `GitHubActionSpecData.kt`:
  ```kotlin
  const val LABEL_ACTION_CREATE_DESCRIPTION = "нет метки type:task"
  const val LABEL_ACTION_CREATE_REPORT = "создана метка type:task"
  const val LABEL_ACTION_UPDATE_DESCRIPTION = "type:task отличается цветом или описанием"
  const val LABEL_ACTION_UPDATE_REPORT = "метка type:task исправлена"
  const val LABEL_ACTION_DELETE_USED_DESCRIPTION = "удалит стандартную метку GitHub bug (стоит на задачах)"
  const val LABEL_ACTION_DELETE_USED_REPORT = "стандартная метка GitHub bug удалена (стоит на задачах)"
  const val LABEL_ACTION_DELETE_UNUSED_DESCRIPTION = "удалит стандартную метку GitHub wontfix (не используется)"
  const val LABEL_ACTION_DELETE_UNUSED_REPORT = "стандартная метка GitHub wontfix удалена (не используется)"

  fun makeTaskLabelCreate(): GitHubAction.RepositorySetupAction.LabelAction.CreateLabel {
      return GitHubAction.RepositorySetupAction.LabelAction.CreateLabel(label = makeTaskLabel())
  }

  fun makeTaskLabelUpdate(): GitHubAction.RepositorySetupAction.LabelAction.UpdateLabel {
      return GitHubAction.RepositorySetupAction.LabelAction.UpdateLabel(label = makeTaskLabel())
  }

  fun makeUsedBugLabelDelete(): GitHubAction.RepositorySetupAction.LabelAction.DeleteLabel {
      return GitHubAction.RepositorySetupAction.LabelAction.DeleteLabel(name = "bug", isDestructive = true)
  }

  fun makeUnusedWontfixLabelDelete(): GitHubAction.RepositorySetupAction.LabelAction.DeleteLabel {
      return GitHubAction.RepositorySetupAction.LabelAction.DeleteLabel(name = "wontfix", isDestructive = false)
  }

  private fun makeTaskLabel(): Label {
      return Label(
          name = "type:task",
          color = "0E8A16",
          description = "Тип: задача — изменение с решением и PR",
      )
  }
  ```
  В `GitHubActionSpec.kt` — строки в три существующих `withGivens`, после случая `makeDevProtectionDelete()`:
  ```kotlin
  // «строка вместо выполнения»
  case(arg1 = makeTaskLabelCreate(), arg2 = LABEL_ACTION_CREATE_DESCRIPTION),
  case(arg1 = makeTaskLabelUpdate(), arg2 = LABEL_ACTION_UPDATE_DESCRIPTION),
  case(arg1 = makeUsedBugLabelDelete(), arg2 = LABEL_ACTION_DELETE_USED_DESCRIPTION),
  case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = LABEL_ACTION_DELETE_UNUSED_DESCRIPTION),

  // «строка после выполнения»
  case(arg1 = makeTaskLabelCreate(), arg2 = LABEL_ACTION_CREATE_REPORT),
  case(arg1 = makeTaskLabelUpdate(), arg2 = LABEL_ACTION_UPDATE_REPORT),
  case(arg1 = makeUsedBugLabelDelete(), arg2 = LABEL_ACTION_DELETE_USED_REPORT),
  case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = LABEL_ACTION_DELETE_UNUSED_REPORT),

  // «удаляющее»
  case(arg1 = makeTaskLabelCreate(), arg2 = false),
  case(arg1 = makeTaskLabelUpdate(), arg2 = false),
  case(arg1 = makeUsedBugLabelDelete(), arg2 = true),
  case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = false),
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Unresolved reference: Label` / `LabelAction`
- [x] 3. Минимальный код.
  `Label.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  /** Метка репозитория GitHub: [color] — шесть цифр hex без `#`, как их отдаёт и принимает GitHub. */
  data class Label(
      val name: String,
      val color: String,
      val description: String,
  )
  ```
  В `GitHubAction.kt` — внутри `RepositorySetupAction`, после `DeleteBranchProtection` (перед закрывающей `}` интерфейса `RepositorySetupAction`):
  ```kotlin

          /**
           * Действия над метками репозитория — свой обработчик: обработчик шагов `setup` над репозиторием не
           * перерастает порог `TooManyFunctions`.
           */
          sealed interface LabelAction : RepositorySetupAction {

              /** Создать метку [label] — её нет в репозитории. */
              data class CreateLabel(
                  val label: Label,
              ) : LabelAction {

                  override val isDestructive: Boolean = false

                  override fun describe(): String {
                      return "нет метки ${label.name}"
                  }

                  override fun report(): String {
                      return "создана метка ${label.name}"
                  }
              }

              /** Перезаписать цвет и описание метки эталоном [label]. */
              data class UpdateLabel(
                  val label: Label,
              ) : LabelAction {

                  override val isDestructive: Boolean = false

                  override fun describe(): String {
                      return "${label.name} отличается цветом или описанием"
                  }

                  override fun report(): String {
                      return "метка ${label.name} исправлена"
                  }
              }

              /**
               * Удалить стандартную метку GitHub [name]. Стоит на задачах — удаляющее: удаление снимет её с задач.
               */
              data class DeleteLabel(
                  val name: String,
                  override val isDestructive: Boolean,
              ) : LabelAction {

                  override fun describe(): String {
                      return "удалит стандартную метку GitHub $name (${formatUsage()})"
                  }

                  override fun report(): String {
                      return "стандартная метка GitHub $name удалена (${formatUsage()})"
                  }

                  private fun formatUsage(): String {
                      return if (isDestructive) {
                          "стоит на задачах"
                      } else {
                          "не используется"
                      }
                  }
              }
          }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`. `:adapters` здесь не собирается: `when` в `RepositorySetupActionHandler.perform` не разбирает `LabelAction` — его закрывает задача 2 того же PR
- [x] 6. Коммит — тест и код вместе

### Задача 2: Обработчик действий над метками
Обработчик и маршрут к нему — одна задача: после задачи 1 `:adapters` не компилируется, пока `when` в `RepositorySetupActionHandler.perform` не разбирает `LabelAction`.
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/LabelActionHandler.kt` — аргументы `gh api`; вход: `perform(action: LabelAction)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/LabelActionHandlerSpec.kt`, `LabelActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt:25–36` — конструктор и ветка `LabelAction`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandlerSpec.kt:15–16` — мок обработчика меток, случай маршрута

- [x] 1. Падающий тест: аргументы трёх действий; «:» и пробел в имени кодируются в пути; действие над меткой уходит обработчику меток.
  В `RepositorySetupActionHandlerSpec.kt`: импорт `io.mockk.justRun`; строки 15–16 →
  ```kotlin
      val gitHub = mockk<GitHub>()
      val labels = mockk<LabelActionHandler>()
      val handler = RepositorySetupActionHandler(gitHub, labels)
  ```
  и в конец спеки:
  ```kotlin
      given(name = "действие над меткой — обработчику меток") {
          justRun { labels.perform(makeGoodFirstIssueDelete()) }
          `when` {
              handler.perform(makeGoodFirstIssueDelete())
              then {
                  verifySequence { labels.perform(makeGoodFirstIssueDelete()) }
              }
          }
      }
  ```
  `LabelActionHandlerSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
  import io.github.nakulov.standards.action.Label

  const val LABEL_WRITE_RESPONSE = "{\"name\":\"type:task\"}"
  const val TASK_LABEL_DESCRIPTION = "Тип: задача — изменение с решением и PR"

  fun makeTaskLabelCreate(): LabelAction.CreateLabel {
      return LabelAction.CreateLabel(label = makeTaskLabel())
  }

  fun makeTaskLabelUpdate(): LabelAction.UpdateLabel {
      return LabelAction.UpdateLabel(label = makeTaskLabel())
  }

  fun makeGoodFirstIssueDelete(): LabelAction.DeleteLabel {
      return LabelAction.DeleteLabel(name = "good first issue", isDestructive = true)
  }

  fun makeLabelCreateArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "POST",
          "repos/{owner}/{repo}/labels",
          "-f",
          "name=type:task",
          "-f",
          "color=0E8A16",
          "-f",
          "description=$TASK_LABEL_DESCRIPTION",
      )
  }

  fun makeLabelUpdateArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "PATCH",
          "repos/{owner}/{repo}/labels/type%3Atask",
          "-f",
          "color=0E8A16",
          "-f",
          "description=$TASK_LABEL_DESCRIPTION",
      )
  }

  fun makeLabelDeleteArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "DELETE",
          "repos/{owner}/{repo}/labels/good%20first%20issue",
      )
  }

  private fun makeTaskLabel(): Label {
      return Label(
          name = "type:task",
          color = "0E8A16",
          description = TASK_LABEL_DESCRIPTION,
      )
  }
  ```
  `LabelActionHandlerSpec.kt`:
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

  class LabelActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub>()
      val handler = LabelActionHandler(gitHub)

      given(name = "создать метку: имя, цвет, описание") {
          every { gitHub.write(makeLabelCreateArgs()) } returns LABEL_WRITE_RESPONSE
          `when` {
              handler.perform(makeTaskLabelCreate())
              then {
                  verifySequence { gitHub.write(makeLabelCreateArgs()) }
              }
          }
      }

      given(name = "обновить метку: «:» в имени кодируется в пути") {
          every { gitHub.write(makeLabelUpdateArgs()) } returns LABEL_WRITE_RESPONSE
          `when` {
              handler.perform(makeTaskLabelUpdate())
              then {
                  verifySequence { gitHub.write(makeLabelUpdateArgs()) }
              }
          }
      }

      given(name = "удалить метку: пробел в имени — %20") {
          every { gitHub.write(makeLabelDeleteArgs()) } returns ""
          `when` {
              handler.perform(makeGoodFirstIssueDelete())
              then {
                  verifySequence { gitHub.write(makeLabelDeleteArgs()) }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*LabelActionHandlerSpec*' --tests '*RepositorySetupActionHandlerSpec*'` — падает: `Unresolved reference: LabelActionHandler` и `'when' expression must be exhaustive` в `RepositorySetupActionHandler.kt`
- [x] 3. Минимальный код — `LabelActionHandler.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
  import io.github.nakulov.standards.action.Label
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.GitHub.Companion.API
  import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
  import jakarta.inject.Inject
  import java.net.URLEncoder

  private const val LABELS = "$REPOSITORY/labels"
  private const val METHOD = "--method"
  private const val FIELD = "-f"

  /** Выполнение действий над метками репозитория. Новый тип [LabelAction] — ветка здесь. */
  class LabelActionHandler
  @Inject constructor(
      private val gitHub: GitHub,
  ) {

      fun perform(action: LabelAction) {
          when (action) {
              is LabelAction.CreateLabel -> createLabel(action.label)
              is LabelAction.UpdateLabel -> updateLabel(action.label)
              is LabelAction.DeleteLabel -> deleteLabel(action.name)
          }
      }

      private fun createLabel(label: Label) {
          val post = listOf(
              API,
              METHOD,
              "POST",
              LABELS,
              FIELD,
              "name=${label.name}",
          )
          gitHub.write(post + toFields(label))
      }

      private fun updateLabel(label: Label) {
          val patch = listOf(
              API,
              METHOD,
              "PATCH",
              toPath(label.name),
          )
          gitHub.write(patch + toFields(label))
      }

      private fun deleteLabel(name: String) {
          val delete = listOf(
              API,
              METHOD,
              "DELETE",
              toPath(name),
          )
          gitHub.write(delete)
      }

      private fun toFields(label: Label): List<String> {
          return listOf(
              FIELD,
              "color=${label.color}",
              FIELD,
              "description=${label.description}",
          )
      }

      // Имя метки — сегмент пути: «:» и пробел кодируются; URLEncoder пишет пробел «+», а GitHub в пути ждёт %20.
      private fun toPath(name: String): String {
          val encoded = URLEncoder.encode(name, Charsets.UTF_8)
              .replace(oldValue = "+", newValue = "%20")
          return "$LABELS/$encoded"
      }
  }
  ```
  Маршрут в `RepositorySetupActionHandler.kt` — конструктор:
  ```kotlin
  class RepositorySetupActionHandler
  @Inject constructor(
      private val gitHub: GitHub,
      private val labels: LabelActionHandler,
  ) {
  ```
  и ветка в `perform` после `DeleteBranchProtection`:
  ```kotlin
              is RepositorySetupAction.LabelAction -> labels.perform(action)
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*LabelActionHandlerSpec*' --tests '*RepositorySetupActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: три действия над метками описывают себя и выполняются `gh api` с закодированным именем
- [x] Крайние случаи обработаны: «:» → `%3A`, пробел → `%20`; `DeleteLabel` удаляющее только при `isDestructive = true`
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 2: ядро решает, что делать с метками
**Объём:** `setup/LabelFacts.kt` и спека с данными — решение и разбор; `TemplatesSpecData.kt` — разбор из ядра; ≈ 4 файла

### Задача 3: Решение о метках
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LabelFacts.kt` — факты меток и `decideLabels()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/LabelFactsSpec.kt`, `LabelFactsSpecData.kt`

- [x] 1. Падающий тест.
  `LabelFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
  import io.github.nakulov.standards.action.Label

  const val LABELS_AREA = "метки"
  const val TASK_LABEL_NAME = "type:task"
  const val TASK_LABEL_COLOR = "0E8A16"
  const val TASK_LABEL_DESCRIPTION = "Тип: задача — изменение с решением и PR"
  const val BUG_LABEL_DESCRIPTION = "Тип: баг — работает не так, как должно"
  const val LABELS_FOREIGN = "вне стандарта: epic, priority — тип задачи только type:*, перенос старой метки — " +
      "вручную: gh label edit <старая> --name type:…"

  fun makeLowercaseColorLabelFacts(): LabelFacts {
      return LabelFacts(
          standard = makeStandardLabels(),
          actual = listOf(
              Label(
                  name = TASK_LABEL_NAME,
                  color = "0e8a16",
                  description = TASK_LABEL_DESCRIPTION,
              ),
              makeBugLabel(),
          ),
          usedDefaults = emptySet(),
      )
  }

  fun makeOkLabelsResult(): StepResult {
      return makeLabelsResult(actions = emptyList(), messages = emptyList())
  }

  fun makeOtherDescriptionLabelFacts(): LabelFacts {
      return LabelFacts(
          standard = makeStandardLabels(),
          actual = listOf(
              Label(
                  name = TASK_LABEL_NAME,
                  color = TASK_LABEL_COLOR,
                  description = "Задача",
              ),
              makeBugLabel(),
          ),
          usedDefaults = emptySet(),
      )
  }

  fun makeOtherColorLabelFacts(): LabelFacts {
      return LabelFacts(
          standard = makeStandardLabels(),
          actual = listOf(
              Label(
                  name = TASK_LABEL_NAME,
                  color = "FFFFFF",
                  description = TASK_LABEL_DESCRIPTION,
              ),
              makeBugLabel(),
          ),
          usedDefaults = emptySet(),
      )
  }

  fun makeUpdateTaskLabelResult(): StepResult {
      return makeLabelsResult(
          actions = listOf(LabelAction.UpdateLabel(label = makeTaskLabel())),
          messages = emptyList(),
      )
  }

  fun makeEmptyRepositoryLabelFacts(): LabelFacts {
      return LabelFacts(
          standard = makeStandardLabels(),
          actual = emptyList(),
          usedDefaults = emptySet(),
      )
  }

  fun makeCreateAllLabelsResult(): StepResult {
      return makeLabelsResult(
          actions = listOf(
              LabelAction.CreateLabel(label = makeTaskLabel()),
              LabelAction.CreateLabel(label = makeBugLabel()),
          ),
          messages = emptyList(),
      )
  }

  fun makeDefaultsLabelFacts(): LabelFacts {
      return LabelFacts(
          standard = makeStandardLabels(),
          actual = listOf(
              makeTaskLabel(),
              Label(
                  name = "bug",
                  color = "d73a4a",
                  description = "Something isn't working",
              ),
              makeBugLabel(),
              Label(
                  name = "wontfix",
                  color = "ffffff",
                  description = "This will not be worked on",
              ),
          ),
          usedDefaults = setOf(element = "bug"),
      )
  }

  fun makeDeleteDefaultsResult(): StepResult {
      return makeLabelsResult(
          actions = listOf(
              LabelAction.DeleteLabel(name = "bug", isDestructive = true),
              LabelAction.DeleteLabel(name = "wontfix", isDestructive = false),
          ),
          messages = emptyList(),
      )
  }

  fun makeForeignLabelFacts(): LabelFacts {
      return LabelFacts(
          standard = makeStandardLabels(),
          actual = listOf(
              Label(
                  name = "priority",
                  color = "fbca04",
                  description = "",
              ),
              makeTaskLabel(),
              Label(
                  name = "epic",
                  color = "3e4b9e",
                  description = "",
              ),
              makeBugLabel(),
          ),
          usedDefaults = emptySet(),
      )
  }

  fun makeForeignLabelsResult(): StepResult {
      return makeLabelsResult(
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.NOTE, text = LABELS_FOREIGN)),
      )
  }

  fun makeStandardLabels(): List<Label> {
      return listOf(makeTaskLabel(), makeBugLabel())
  }

  private fun makeTaskLabel(): Label {
      return Label(
          name = TASK_LABEL_NAME,
          color = TASK_LABEL_COLOR,
          description = TASK_LABEL_DESCRIPTION,
      )
  }

  private fun makeBugLabel(): Label {
      return Label(
          name = "type:bug",
          color = "D73A4A",
          description = BUG_LABEL_DESCRIPTION,
      )
  }

  private fun makeLabelsResult(actions: List<Action>, messages: List<StepMessage>): StepResult {
      return StepResult(
          area = LABELS_AREA,
          actions = actions,
          messages = messages,
      )
  }
  ```
  `LabelFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class LabelFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "метки: ${case.arg1}" },
          case(
              arg1 = "по стандарту, цвет в другом регистре",
              arg2 = makeLowercaseColorLabelFacts(),
              arg3 = makeOkLabelsResult(),
          ),
          case(
              arg1 = "другое описание",
              arg2 = makeOtherDescriptionLabelFacts(),
              arg3 = makeUpdateTaskLabelResult(),
          ),
          case(
              arg1 = "другой цвет",
              arg2 = makeOtherColorLabelFacts(),
              arg3 = makeUpdateTaskLabelResult(),
          ),
          case(
              arg1 = "репозиторий без меток",
              arg2 = makeEmptyRepositoryLabelFacts(),
              arg3 = makeCreateAllLabelsResult(),
          ),
          case(
              arg1 = "стандартные метки GitHub: bug на задачах, wontfix нет",
              arg2 = makeDefaultsLabelFacts(),
              arg3 = makeDeleteDefaultsResult(),
          ),
          case(
              arg1 = "чужие метки — одна заметка по алфавиту",
              arg2 = makeForeignLabelFacts(),
              arg3 = makeForeignLabelsResult(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideLabels()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*LabelFactsSpec*'` — падает: `Unresolved reference: LabelFacts`
- [x] 3. Минимальный код — `LabelFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
  import io.github.nakulov.standards.action.Label

  private const val AREA = "метки"
  private const val FOREIGN_HINT = "тип задачи только type:*, перенос старой метки — вручную: " +
      "gh label edit <старая> --name type:…"

  /**
   * Метки типа задачи — на них держатся `task new` и `task start`: [standard] — эталон из `labels.yml`, [actual] —
   * метки репозитория, [usedDefaults] — стандартные метки GitHub из [actual], которые стоят на задачах.
   */
  data class LabelFacts(
      val standard: List<Label>,
      val actual: List<Label>,
      val usedDefaults: Set<String>,
  ) {

      companion object {

          /** Метки, которые GitHub создаёт в каждом новом репозитории: сборщик спрашивает, стоят ли они на задачах. */
          val GITHUB_DEFAULTS: Set<String> = setOf(
              "bug",
              "documentation",
              "duplicate",
              "enhancement",
              "good first issue",
              "help wanted",
              "invalid",
              "question",
              "wontfix",
              "accessibility",
          )
      }
  }

  /**
   * Метки типа: нет — создать, цвет (без учёта регистра) или описание отличаются — перезаписать. Стандартные метки
   * GitHub удаляются; стоят на задачах — удаляющим действием. Прочие метки не угадываются и не переносятся — одна
   * заметка: какая метка проекта значит эпик, по имени не узнать.
   */
  fun LabelFacts.decideLabels(): StepResult {
      val actualByName = actual.associateBy { label -> label.name }
      val syncActions = standard.mapNotNull { label ->
          decideLabel(standard = label, actual = actualByName[label.name])
      }
      val deleteActions = actual.filter { label -> label.name in LabelFacts.GITHUB_DEFAULTS }
          .map { label -> LabelAction.DeleteLabel(name = label.name, isDestructive = label.name in usedDefaults) }
      return StepResult(
          area = AREA,
          actions = syncActions + deleteActions,
          messages = listOfNotNull(decideForeign()),
      )
  }

  private fun decideLabel(standard: Label, actual: Label?): LabelAction? {
      if (actual == null) return LabelAction.CreateLabel(label = standard)
      val isSame = actual.color
          .equals(standard.color, ignoreCase = true) && actual.description == standard.description
      return if (isSame) {
          null
      } else {
          LabelAction.UpdateLabel(label = standard)
      }
  }

  private fun LabelFacts.decideForeign(): StepMessage? {
      val known = standard.map { label -> label.name }
          .toSet() + LabelFacts.GITHUB_DEFAULTS
      val foreign = actual.map { label -> label.name }
          .filter { name -> name !in known }
          .sorted()
      if (foreign.isEmpty()) return null
      return StepMessage(
          kind = MessageKind.NOTE,
          text = "вне стандарта: ${foreign.joinToString(separator = ", ")} — $FOREIGN_HINT",
      )
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*LabelFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`, покрытие `:core` 100
- [x] 6. Коммит — тест и код вместе

### Задача 4: Разбор `labels.yml` в ядре
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LabelFacts.kt` — `parseLabels` в `companion object`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/LabelFactsSpec.kt`, `LabelFactsSpecData.kt` — случаи разбора (перенесены из `LabelsSpec`, плюс метка без имени и `\"` в кавычках)
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/TemplatesSpecData.kt:3,24` — `LabelFacts.parseLabels`

- [x] 1. Падающий тест.
  В `LabelFactsSpecData.kt` — константы:
  ```kotlin
  const val LABELS_FILE = "labels.yml"

  /** `labels.yml` с комментарием и пустой строкой — их разбор пропускает. */
  const val LABELS_TEXT = "# Метки типа задачи\n\n" +
      "- name: type:task\n  color: 0E8A16\n  description: \"Тип: задача — изменение с решением и PR\"\n" +
      "- name: type:bug\n  color: D73A4A\n  description: \"Тип: баг — работает не так, как должно\"\n"
  const val LABELS_BAD_LINE_TEXT = "color: 0E8A16"
  const val LABELS_BAD_LINE_MESSAGE = "labels.yml: «color: 0E8A16» — ожидается «- name: …» или «  ключ: значение»"
  const val LABELS_MISSING_FIELD_TEXT = "- name: type:task\n  color: 0E8A16"
  const val LABELS_MISSING_FIELD_MESSAGE = "labels.yml: у метки type:task нужны name, color и description"
  const val LABELS_NAMELESS_TEXT = "- color: 0E8A16"
  const val LABELS_NAMELESS_MESSAGE = "labels.yml: у метки без имени нужны name, color и description"

  /** Описание с «: » без кавычек — невалидный YAML. */
  const val LABELS_UNQUOTED_TEXT = "- name: type:task\n  color: 0E8A16\n  description: Тип: задача"
  const val LABELS_UNQUOTED_MESSAGE = "labels.yml: «  description: Тип: задача» — значение с «: » или «#» — " +
      "в кавычках, без \" и \\"
  const val LABELS_ESCAPED_TEXT = "- name: type:task\n  color: 0E8A16\n  description: \"Тип \\\" задача\""
  const val LABELS_ESCAPED_MESSAGE = "labels.yml: «  description: \"Тип \\\" задача\"» — значение с «: » или «#» — " +
      "в кавычках, без \" и \\"
  ```
  В `LabelFactsSpec.kt` — импорты `io.github.nakulov.kotestkit.shouldThrowWithMessageTest`, `io.github.nakulov.standards.task.cli.TaskError`; в конец спеки:
  ```kotlin
      shouldReturnTest(
          expected = makeStandardLabels(),
          options = TestOptions(name = "labels.yml: комментарий и пустая строка пропускаются"),
      ) {
          LabelFacts.parseLabels(text = LABELS_TEXT, file = LABELS_FILE)
      }

      withGivens(
          nameFn = { case -> "сломанный labels.yml: ${case.arg1}" },
          case(arg1 = LABELS_BAD_LINE_MESSAGE, arg2 = LABELS_BAD_LINE_TEXT),
          case(arg1 = LABELS_MISSING_FIELD_MESSAGE, arg2 = LABELS_MISSING_FIELD_TEXT),
          case(arg1 = LABELS_NAMELESS_MESSAGE, arg2 = LABELS_NAMELESS_TEXT),
          case(arg1 = LABELS_UNQUOTED_MESSAGE, arg2 = LABELS_UNQUOTED_TEXT),
          case(arg1 = LABELS_ESCAPED_MESSAGE, arg2 = LABELS_ESCAPED_TEXT),
      ) { message, text ->
          shouldThrowWithMessageTest<TaskError.Failure>(message) {
              LabelFacts.parseLabels(text, file = LABELS_FILE)
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*LabelFactsSpec*'` — падает: `Unresolved reference: parseLabels`
- [x] 3. Минимальный код в `LabelFacts.kt`: импорт `io.github.nakulov.standards.task.cli.TaskError`; константы под `FOREIGN_HINT`:
  ```kotlin
  private const val ITEM = "- "
  private const val SEPARATOR = ": "
  private const val QUOTE = "\""
  private const val COMMENT = "#"
  ```
  в `companion object` после `GITHUB_DEFAULTS`:
  ```kotlin

          /**
           * Метки из `labels.yml` [text]; [file] — имя файла в сообщении. Элемент начинается с `- name: …`, следом
           * строки `  ключ: значение`; `#` — комментарий. Формат читается без библиотеки YAML — у ядра нет
           * зависимостей, — но остаётся валидным YAML: значение с `: ` или `#` — в двойных кавычках, без экранирования
           * внутри. Сломанный эталон — [TaskError.Failure], код 2.
           */
          fun parseLabels(text: String, file: String): List<Label> {
              val items = mutableListOf<MutableMap<String, String>>()
              text.lines()
                  .filter { line -> line.isNotBlank() }
                  .filterNot { line ->
                      line.trimStart()
                          .startsWith(prefix = COMMENT)
                  }
                  .forEach { line -> addLine(items, line, file) }
              return items.map { item -> toLabel(item, file) }
          }
  ```
  и в конец файла:
  ```kotlin
  // `- ключ: значение` открывает новую метку, `  ключ: значение` дописывает поле в последнюю.
  private fun addLine(
      items: MutableList<MutableMap<String, String>>,
      line: String,
      file: String,
  ) {
      if (line.startsWith(prefix = ITEM)) {
          items += mutableMapOf()
      }
      val pair = line.removePrefix(prefix = ITEM)
          .trim()
      val current = items.lastOrNull()
      if (current == null || SEPARATOR !in pair) {
          throw TaskError.Failure(message = "$file: «$line» — ожидается «- name: …» или «  ключ: значение»")
      }
      current[pair.substringBefore(delimiter = SEPARATOR)] = parseValue(
          raw = pair.substringAfter(delimiter = SEPARATOR),
          line = line,
          file = file,
      )
  }

  private fun toLabel(item: Map<String, String>, file: String): Label {
      val name = item["name"]
      val color = item["color"]
      val description = item["description"]
      if (name == null || color == null || description == null) {
          throw TaskError.Failure(message = "$file: у метки ${name ?: "без имени"} нужны name, color и description")
      }
      return Label(
          name = name,
          color = color,
          description = description,
      )
  }

  private fun parseValue(
      raw: String,
      line: String,
      file: String,
  ): String {
      val isQuoted = raw.length >= 2 && raw.startsWith(prefix = QUOTE) && raw.endsWith(suffix = QUOTE)
      val inner = if (isQuoted) raw.substring(startIndex = 1, endIndex = raw.length - 1) else raw
      val isBroken = if (isQuoted) QUOTE in inner || "\\" in inner else SEPARATOR in raw || " $COMMENT" in raw
      if (isBroken) {
          throw TaskError.Failure(message = "$file: «$line» — значение с «: » или «#» — в кавычках, без \" и \\")
      }
      return inner
  }
  ```
  В `TemplatesSpecData.kt`: импорт `io.github.nakulov.standards.setup.Labels` → `io.github.nakulov.standards.setup.LabelFacts`; строка 24 →
  ```kotlin
      val labels = LabelFacts.parseLabels(text = File(github, "labels.yml").readText(), file = "labels.yml")
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*LabelFactsSpec*'` и `./gradlew :scripts:test --tests '*TemplatesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :scripts:check` — `BUILD SUCCESSFUL`, покрытие `:core` 100
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: `decideLabels` и `parseLabels` покрыты чистыми спеками без моков
- [x] Крайние случаи обработаны: цвет в другом регистре — без действия; стандартная метка используется / нет; чужие — одна заметка по алфавиту; сломанный эталон — точный текст сбоя
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 3: setup сверяет метки по схеме ядра
**Объём:** `LabelDto.kt`, спека и образец — разбор ответа; порт и `RepositorySetupFacts.kt` со спекой и данными — факты; `SetupModule.kt` — подключение; `SetupSpecData.kt` — комментарий; удаление `Labels.kt`, `LabelsSpec.kt`, `LabelsSpecData.kt` в лимит не считается; ≈ 9 файлов

### Задача 5: DTO метки
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/LabelDto.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/LabelDtoSpec.kt`, `scripts/adapters/src/test/resources/dto/github/label.json`

- [ ] 1. Падающий тест.
  `label.json`:
  ```json
  {
    "id": 208045946,
    "node_id": "MDU6TGFiZWwyMDgwNDU5NDY=",
    "url": "https://api.github.com/repos/owner/repo/labels/bug",
    "name": "bug",
    "description": null,
    "color": "f29513",
    "default": true
  }
  ```
  `LabelDtoSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class LabelDtoSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(resource = "dto/github/label.json", expected = LabelDto(name = "bug", color = "f29513"))
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*LabelDtoSpec*'` — падает: `Unresolved reference: LabelDto`
- [ ] 3. Минимальный код — `LabelDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Метка в списке меток репозитория; описания нет — GitHub присылает `null`. */
  @Serializable
  data class LabelDto(
      val name: String,
      val color: String,
      val description: String? = null,
  )
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*LabelDtoSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 6: Сборщик фактов меток
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/RepositorySetupFactSource.kt` — `getLabels()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt` — `Launch` в конструкторе, `getLabels()`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpec.kt`, `RepositorySetupFactsSpecData.kt`

- [ ] 1. Падающий тест.
  В конец `RepositorySetupFactsSpecData.kt` (импорты `io.github.nakulov.standards.action.Label`, `io.github.nakulov.standards.setup.LabelFacts`):
  ```kotlin
  const val SETUP_FACTS_LABELS_PATH = "repos/{owner}/{repo}/labels"
  const val SETUP_FACTS_LABELS_TEMPLATE = "/install/templates/github/labels.yml"
  const val SETUP_FACTS_LABELS_YML = "- name: type:task\n  color: 0E8A16\n" +
      "  description: \"Тип: задача — изменение с решением и PR\"\n"
  const val SETUP_FACTS_LABEL_PAGES = "[[{\"name\":\"type:task\",\"color\":\"0e8a16\",\"description\":\"Задача\"}," +
      "{\"name\":\"bug\",\"color\":\"d73a4a\",\"description\":null}]," +
      "[{\"name\":\"good first issue\",\"color\":\"7057ff\",\"description\":\"Good for newcomers\"}," +
      "{\"name\":\"epic\",\"color\":\"3e4b9e\"}]]"
  const val SETUP_FACTS_ONE_ISSUE = "[{\"number\":12}]"
  const val SETUP_FACTS_NO_ISSUES = "[]"
  const val SETUP_FACTS_BROKEN_LABELS = "[[{\"name\":\"bug\"}]]"
  const val SETUP_FACTS_NO_LABELS_MESSAGE = "templates/github/labels.yml: нет в установке task — переустановите"
  const val SETUP_FACTS_UNREADABLE_LABELS_MESSAGE = "/install/templates/github/labels.yml: не прочитан — проверьте права"

  fun makeBugUsageArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/issues?state=all&per_page=1&labels=bug")
  }

  fun makeGoodFirstIssueUsageArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/issues?state=all&per_page=1&labels=good%20first%20issue")
  }

  fun makeRepositoryLabelFacts(): LabelFacts {
      return LabelFacts(
          standard = listOf(
              Label(
                  name = "type:task",
                  color = "0E8A16",
                  description = "Тип: задача — изменение с решением и PR",
              ),
          ),
          actual = listOf(
              Label(
                  name = "type:task",
                  color = "0e8a16",
                  description = "Задача",
              ),
              Label(
                  name = "bug",
                  color = "d73a4a",
                  description = "",
              ),
              Label(
                  name = "good first issue",
                  color = "7057ff",
                  description = "Good for newcomers",
              ),
              Label(
                  name = "epic",
                  color = "3e4b9e",
                  description = "",
              ),
          ),
          usedDefaults = setOf(element = "bug"),
      )
  }
  ```
  В `RepositorySetupFactsSpec.kt` — импорт `io.github.nakulov.kotestkit.shouldThrowWithMessageTest`; строки 19–20 →
  ```kotlin
      val gitHub = mockk<GitHub>()
      val fileSystem = makeFactsFileSystem()
      val facts = RepositorySetupFacts(gitHub, launch = makeFactsLaunch(fileSystem))
  ```
  и в конец спеки:
  ```kotlin
      given(name = "метки: две страницы, «используется» — только для стандартных GitHub, bug на задачах") {
          makeFactsFile(fileSystem, path = SETUP_FACTS_LABELS_TEMPLATE, text = SETUP_FACTS_LABELS_YML)
          every { gitHub.readPages(SETUP_FACTS_LABELS_PATH) } returns SETUP_FACTS_LABEL_PAGES
          every { gitHub.read(makeBugUsageArgs()) } returns SETUP_FACTS_ONE_ISSUE
          every { gitHub.read(makeGoodFirstIssueUsageArgs()) } returns SETUP_FACTS_NO_ISSUES
          shouldReturnTest(makeRepositoryLabelFacts()) {
              facts.getLabels()
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = SETUP_FACTS_NO_LABELS_MESSAGE) {
          facts.getLabels()
      }

      given(name = "метки: папка на месте labels.yml — не читается") {
          makeFactsFolder(fileSystem, path = SETUP_FACTS_LABELS_TEMPLATE)
          shouldThrowWithMessageTest<TaskError.Failure>(message = SETUP_FACTS_UNREADABLE_LABELS_MESSAGE) {
              facts.getLabels()
          }
      }

      given(name = "метки: ответ не по DTO") {
          makeFactsFile(fileSystem, path = SETUP_FACTS_LABELS_TEMPLATE, text = SETUP_FACTS_LABELS_YML)
          every { gitHub.readPages(SETUP_FACTS_LABELS_PATH) } returns SETUP_FACTS_BROKEN_LABELS
          shouldThrowExactlyTest<TaskError.Failure> {
              facts.getLabels()
          }
      }
  ```
  «epic» — не стандартная метка GitHub: запроса «используется» для неё нет — мок без заглушки упал бы. Нет `labels.yml` — запросов к GitHub нет: мок без заглушек.
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*RepositorySetupFactsSpec*'` — падает: `Unresolved reference: getLabels` и `Too many arguments for public constructor RepositorySetupFacts(gitHub: GitHub)`
- [ ] 3. Минимальный код.
  `RepositorySetupFactSource.kt` — импорт `io.github.nakulov.standards.setup.LabelFacts` и в конец интерфейса:
  ```kotlin

      /** Метки репозитория, эталон из `labels.yml` и стандартные метки GitHub, которые стоят на задачах. */
      fun getLabels(): LabelFacts
  ```
  `RepositorySetupFacts.kt` — импорты:
  ```kotlin
  import io.github.nakulov.standards.action.Label
  import io.github.nakulov.standards.setup.LabelFacts
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.LabelDto
  import kotlinx.serialization.json.JsonArray
  import java.io.IOException
  import java.net.URLEncoder
  import kotlin.io.path.notExists
  import kotlin.io.path.readText
  ```
  константы под `SUMMARY_PAGES`:
  ```kotlin
  private const val LABELS = "$REPOSITORY/labels"
  private const val LABELS_TEMPLATE = "templates/github/labels.yml"
  private const val NOT_INSTALLED = "нет в установке task — переустановите"
  private val LABEL_PAGES = ListSerializer(ListSerializer(LabelDto.serializer()))
  ```
  конструктор:
  ```kotlin
  class RepositorySetupFacts
  @Inject constructor(
      private val gitHub: GitHub,
      private val launch: Launch,
  ) : RepositorySetupFactSource {
  ```
  после `getRulesets()`:
  ```kotlin

      // Эталон — до запросов к GitHub: сломанная установка падает сразу, без лишних вызовов `gh`.
      override fun getLabels(): LabelFacts {
          val standard = LabelFacts.parseLabels(text = readLabelsTemplate(), file = LABELS_TEMPLATE)
          val actual = GitHubJson.decode(LABEL_PAGES, gitHub.readPages(LABELS))
              .flatten()
              .map { label -> toLabel(label) }
          val usedDefaults = actual.map { label -> label.name }
              .filter { name -> name in LabelFacts.GITHUB_DEFAULTS && isLabelUsed(name) }
              .toSet()
          return LabelFacts(
              standard = standard,
              actual = actual,
              usedDefaults = usedDefaults,
          )
      }
  ```
  в конец класса:
  ```kotlin

      // Нет эталона в установке — установка неполная, не читается — сбой с причиной, как в FileFacts: решать по
      // неполным фактам нельзя.
      private fun readLabelsTemplate(): String {
          val file = launch.pluginRoot
              .resolve(LABELS_TEMPLATE)
          if (file.notExists()) throw TaskError.Failure(message = "$LABELS_TEMPLATE: $NOT_INSTALLED")
          return try {
              file.readText()
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$file: не прочитан — проверьте права", cause = error)
          }
      }

      // Описания нет — GitHub присылает null; эталон без описания не бывает, а пустая строка сравнивается как раньше.
      private fun toLabel(label: LabelDto): Label {
          return Label(
              name = label.name,
              color = label.color,
              description = label.description
                  .orEmpty(),
          )
      }

      // Хватает одной задачи (per_page=1); поля задачи не нужны — массив разбирается деревом, без DTO.
      private fun isLabelUsed(name: String): Boolean {
          val encoded = URLEncoder.encode(name, Charsets.UTF_8)
              .replace(oldValue = "+", newValue = "%20")
          val path = "$REPOSITORY/issues?state=all&per_page=1&labels=$encoded"
          return GitHubJson.decode(JsonArray.serializer(), gitHub.read(listOf(API, path)))
              .isNotEmpty()
      }
  ```
  Функций в классе — 10, порог `TooManyFunctions` — 11.
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*RepositorySetupFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 7: Шаг «метки» в графе, старый шаг удалён
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `createLabelsEntry()`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt:6–7` — комментарий
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Labels.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/LabelsSpec.kt`, `LabelsSpecData.kt`

- [ ] 1. Тест: не применим — замена подключения и удаление; поведение покрыто спеками задач 3–6, проверка — компиляция `:app` и полный набор тестов
- [ ] 2. —
- [ ] 3. Код. `SetupModule.kt`:
  - удалить импорт `io.github.nakulov.standards.setup.Labels`, добавить `io.github.nakulov.standards.setup.decideLabels`;
  - удалить `private const val LABELS = "templates/github/labels.yml"`;
  - удалить строку `val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)`;
  - `SetupEntry.Legacy(Labels(gitHub, standard = labels)),` → `createLabelsEntry(),`;
  - после `createRulesetsEntry()`:
  ```kotlin
  private fun createLabelsEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getLabels()
                  .decideLabels()
          },
      )
  }
  ```
  `SetupSpecData.kt:6–7`:
  ```kotlin
  // Общие данные спек старых шагов setup и проверок плагина: режимы, папку проекта и строку сбоя берут их спеки
  // (BoardSetupSpec, FindRuffOutput и другие); своей спеки у Setup больше нет.
  ```
  Удалить `Labels.kt`, `LabelsSpec.kt`, `LabelsSpecData.kt` (`git rm`).
- [ ] 4. Запустить `./gradlew check` — `BUILD SUCCESSFUL`; `Unresolved reference: Labels` — осталась ссылка на старый шаг
- [ ] 5. Проверки языка — тот же `./gradlew check` (detekt, покрытие всех модулей)
- [ ] 6. Коммит — подключение и удаление вместе

### Приёмка
- [ ] Что даёт этот PR — проверено: шаг «метки» идёт через `getLabels()` → `decideLabels()`; `Labels.kt` и его спеки удалены
- [ ] Крайние случаи обработаны: нет `labels.yml` или он не читается — сбой с кодом 2 до запросов; ответ не по DTO — `Failure`; «используется» — только для стандартных меток GitHub, что есть в репозитории
- [ ] Полный набор тестов зелёный: `./gradlew check`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам (ручные — в «После завершения»)

## Открыто
Нет.

## После завершения
- Ручная проверка в настроенном репозитории: `task setup --check` → строка `[ok] метки`.
- Ручная проверка: поставить метку `bug` на задачу; `task setup` без `--confirm` → `[нужен --confirm] метки: удалит стандартную метку GitHub bug (стоит на задачах)`, метка на месте; с `--confirm` — метка удалена.
