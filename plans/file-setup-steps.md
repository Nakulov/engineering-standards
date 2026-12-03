# Файловые шаги setup по схеме ядра

**Цель:** перевести шаги `setup` `StandardFiles`, `PythonConfig`, `GitignoreBlock` и `TaskLink` на схему ядра «факты → `decide…` → действия» и удалить старые шаги.
**Архитектура:** факты файлов несут содержимое (проект и эталон из папки установки), чистые `decide…` в `:core/setup` сравнивают и возвращают `StepResult` с действиями новой области `FileAction` (`WriteFile`, `LinkFile`). Сборщик `FileFacts` и обработчик `FileActionHandler` — в `:adapters`; `SetupModule` в `:app` меняет `Legacy(…)` на `Core(…)` на тех же местах списка.
**Стек:** Kotlin, Gradle (`:core`, `:adapters`, `:app`, `:scripts`), Kotest + KotestKit, mockk, Jimfs, Dagger 2.

---

## Ограничения
- Не трогать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupRunner.kt` — исполнитель `setup` готов (#221), шаги встают в него как есть.
- Не трогать: `PluginSettings`, `InitialBranch` и шаги GitHub в `SetupModule` — другие подзадачи эпика #165.
- `:core` — без диска, процессов и git (BANK-9, `scripts/ARCHITECTURE.md`): файлы читает только `:adapters`.
- `@Suppress` — только с согласия пользователя; нарушение detekt исправляется в коде.
- Бейзлайн detekt только уменьшается; порог покрытия `:core` — 100, `:adapters` — 99, не снижается.
- PR — не больше 10 файлов, считая тесты, данные и удалённые файлы.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: четыре файловых шага `setup` — «спросить» (`FileFacts` в `:adapters`) и «решить» (`decide…` в `:core/setup`); запись и ссылка — действия `FileAction`, их выполняет `FileActionHandler`.
- Какую проблему решает, что даёт: шаги сейчас в одной функции читают файлы, решают по режиму и пишут, тесты — на моках `Git`. После — чистые спеки решений без моков, запись — одна спека обработчика на Jimfs, режим решает исполнитель (`statusOf`).
- Как встраивается: `SetupRunner` (#221) проходит `Core(шаг)` своим циклом — факты → решение → `statusOf` → `perform`; порядок шагов задаёт только список `SetupModule`.
- Критерии цели:
  - спеки `decide…` четырёх шагов зелёные, без моков;
  - спека `FileActionHandler` на Jimfs зелёная;
  - старые файлы четырёх шагов, `StandardCopies` и их спеки удалены;
  - `task setup` в репозитории без блока `.gitignore`: `[исправлено]`, повторный запуск — `[ok]`.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/StandardFiles.kt`, `PythonConfig.kt`, `GitignoreBlock.kt`, `TaskLink.kt`, `StandardCopies.kt` — старые шаги и общий помощник копий;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StepResult.kt:9` — решение шага (`area`, `actions`, `messages`);
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StepMessage.kt`, `MessageKind.kt` — сообщения без действия;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Action.kt` — интерфейс действия; `GitHubAction.kt` — образец области;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt` — порты областей вместе; `GitHubFactSource.kt` — образец порта;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:20` — маршрутизатор по областям;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt` — делегирование портов;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitRepository.kt:28,59` — `root()`, `trackedPaths(pattern)`;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:55` — список шагов;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupStep.kt` — `fun interface SetupStep { fun decide(facts: FactSource): StepResult }`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/TaskInstallation.kt:39` — `TaskInstallation.DIRECTORY` (виден только `:app` и `:scripts`);
  - `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/HasRuffSeedExtend.kt:3` — импорт `EXTEND_LINE`.
- Паттерны: `EnvironmentFacts.findRefusal()` — решение ядра расширением типа фактов; `GitHubAction` + `GitHubActionHandler` — область действий со своим обработчиком; `GitHubFacts` — сборщик фактов; Jimfs в спеках — `TaskLinkSpecData.kt`, `GitRepositorySpec.kt`.
- Зависимости: Jimfs уже в `testImplementation` у `:adapters` (`scripts/adapters/build.gradle.kts`); новых зависимостей нет.

## Структура файлов

Область действий «файлы»:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt` — действия области файлов; вход: `WriteFile(path, content, state)`, `LinkFile(link, target, replacesWrapper)`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpec.kt`, `FileActionSpecData.kt` — тексты `describe()`/`report()`, `isDestructive`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt` — выполнение `FileAction`; вход: `perform(action: FileAction)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpec.kt`, `FileActionHandlerSpecData.kt` — запись, ссылка, сбой на Jimfs
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:20` — ветка `FileAction`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt` — случай области файлов

Решения шагов в ядре:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/FileCopy.kt` — копия стандарта и общая сверка; вход: `List<FileCopy>.toWrites(): List<FileAction.WriteFile>`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/FileCopySpec.kt`, `FileCopySpecData.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StandardFilesFacts.kt` — решение копий стандарта; вход: `StandardFilesFacts.decideStandardFiles(): StepResult`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/StandardFilesFactsSpec.kt`, `StandardFilesFactsSpecData.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreFacts.kt` — решение блока `.gitignore`; вход: `GitignoreFacts.decideGitignoreBlock(): StepResult`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/GitignoreFactsSpec.kt`, `GitignoreFactsSpecData.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PythonConfigFacts.kt` — решение конфигов Python, `EXTEND_LINE`; вход: `PythonConfigFacts.decidePythonConfig(): StepResult`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/PythonConfigFactsSpec.kt`, `PythonConfigFactsSpecData.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LinkState.kt` — что на месте ссылки `task`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/TaskLinkFacts.kt` — решение ссылки `task`; вход: `TaskLinkFacts.decideTaskLink(): StepResult`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/TaskLinkFactsSpec.kt`, `TaskLinkFactsSpecData.kt`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/HasRuffSeedExtend.kt:3` — `PythonConfigFacts.EXTEND_LINE`

Факты файлов:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FileFactSource.kt` — порт фактов файлов; вход: `getGitignore()`, `getStandardFiles()`, `getPythonConfig()`, `getTaskLink()`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:8` — строка `FileFactSource`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt` — сборщик фактов файлов проекта и эталона
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/FileFactsSpec.kt`, `FileFactsSpecData.kt` — на Jimfs + мок `GitRepository`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/LinkFacts.kt` — факты ссылки `~/.local/bin/task`; вход: `getTaskLink(): TaskLinkFacts`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/TaskProgram.kt` — квалификатор пути программы `task`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/LinkFactsSpec.kt`, `LinkFactsSpecData.kt` — на Jimfs
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:10` — `FileFactSource by file`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование фактов файлов

Склейка:
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:72,73,74,91` — 4 замены `Legacy(…)` → `Core(…)`, `@TaskProgram`

Удаление:
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/StandardFiles.kt`, `GitignoreBlock.kt`, `PythonConfig.kt`, `StandardCopies.kt`, `TaskLink.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/{StandardFiles,GitignoreBlock,PythonConfig,StandardCopies,TaskLink}Spec.kt` и их `…SpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml:79`, `scripts/detekt-baseline-test.xml` — записи удалённых файлов
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt:3` — `makeProjectRoot` из `GitignoreBlockSpecData.kt`, комментарий называет уцелевшие спеки
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/WriteProjectFile.kt` — `writeProjectFile` из `StandardFilesSpecData.kt` для `plugin/FindRuffOutput.kt`, `plugin/FindPytestFailure.kt`

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга #222 (журнал `plans/journal/groom-222.md`) — «спросить» и «решить» двумя функциями шага, область действий `FileAction`; этап подходов пропущен.
- Решения:
  - факт несёт содержимое, сравнивает `decide` — спеки сравнения чистые; `WriteFile` берёт текст эталона из факта (груминг, п. 1);
  - общая сверка копий — `List<FileCopy>.toWrites()` рядом с `FileCopy`, её зовут `decideStandardFiles` и `decidePythonConfig`; заменяет `StandardCopies` (п. 2);
  - `WriteFile(path, content, state)`, `LinkFile(link, target, replacesWrapper)`; состояние — строкой от `decide`, `isDestructive = false` (п. 3);
  - `TaskLink` в `--check` без ссылки — `[отклонение]`, код 1 (было `[заметка]`, код 0) (п. 4);
  - `FileActionHandler` ловит `IOException` → `TaskError.Failure` код 2: `IOException` — не `RuntimeException`, мимо `TaskLauncher` шла бы со стектрейсом (п. 5);
  - `FileFacts`: нет файла проекта — `null`; нет шаблона в установке — `Failure` «<шаблон>: нет в установке task — переустановите»; файл есть, но не читается — `Failure` «<путь>: не прочитан — проверьте права» (груминг, «Обработка ошибок»);
  - решения — расширения типа фактов (`facts.decideGitignoreBlock()`), как `EnvironmentFacts.findRefusal()`: одна декларация на файл (KT-NAME-3) — изменено при плане (в теле #222 — `decide<Шаг>(facts, standard)`);
  - путь программы `task` собирает `:app` (`@TaskProgram` в `SetupModule`): `TaskInstallation.DIRECTORY` лежит в `:scripts`, `:adapters` его не видит — решение этапа 2;
  - `EXTEND_LINE` — `PythonConfigFacts.EXTEND_LINE`, публичная константа в `companion object` (KT-CLASS-2) — решение этапа 2;
  - факты ссылки — отдельный адаптер `LinkFacts`, `FileFacts.getTaskLink()` делегирует ему: порт один (`FileFactSource`, груминг), а в `FileFacts` без ссылки уже 10 функций — `TooManyFunctions` (порог 11) упал бы;
  - строки ссылки `task` — с абсолютным путём ссылки (`/Users/…/.local/bin/task: ссылка поставлена — …`), как строки `WriteFile` с путём файла: путь берётся из факта, `~` ядро не знает;
  - удаление старых шагов — тремя последними блоками: в блоки перевода оно не влезает по лимиту в 10 файлов, а помощники удаляемых файлов данных (`makeProjectRoot`, `writeProjectFile`) нужны уцелевшим спекам и переезжают — изменено после ревью плана (было 7 блоков на этапе 2, затем 8);
  - нечитаемый файл на месте ссылки — `Failure` «<путь>: не прочитан — проверьте права», как в `FileFacts`; теста нет: Jimfs права не проверяет, каталог на месте ссылки отсекает `isRegularFile` — `catch` в `LinkFacts` не покрыт (решение после ревью плана).
- Как вписывается в систему: `SetupRunner` (#221) уже проходит `SetupEntry.Core` — факты → решение → `statusOf` → `perform` → проход 2 со свежими фактами → сошёлся; файловый шаг сходится за 2 прохода, `--check` — один проход без `perform`.
- Обратная совместимость: не нужна — вывод `setup` меняется по решениям груминга: `[ok] файлы` / `[ok] python` без подробностей, формула строк `WriteFile`, отклонение ссылки в `--check`.
- Запасной: нет — подход груминга подтверждён, альтернативы отклонены там.
- Отклонено (груминг #222):
  - сборщик отдаёт готовое состояние (`MISSING | DIFFERENT | SAME`) + `CopyFile(source, target)` — сравнение в адаптере без чистой спеки, путь установки в действии ядра;
  - дублирование сверки копий в каждом `decide` — правило и спека крайних случаев ×2, могут разойтись;
  - тип действия на смысл (`WriteCopy`, `CreateSeed`, `WriteGitignoreBlock`) — 4 типа при одинаковой записи;
  - признак `isMachineLocal` + `ActionStatus.NOTE` для ссылки — правка ядра #221 ради одного действия;
  - ловить `IOException` только в `LinkFile` — стектрейс у трёх шагов;
  - область `.gitignore` для `GitignoreBlock` — двойной путь в строке `[отклонение] .gitignore: .gitignore: …`.

## Технические детали
- Структуры данных и изменения:
  - `FileCopy(target, standard, current: String? = null)` — путь от корня репозитория, текст эталона, текст проекта;
  - `StandardFilesFacts(copies, issueTemplates)`, `GitignoreFacts(block, current: String? = null)`, `PythonConfigFacts(hasPythonFiles, copies, seeds, hasRuffDotfile, ruffConfig: String? = null, pyproject: String? = null)`, `TaskLinkFacts(linkPath, program, link: LinkState, isInstalled, isBinInPath)`;
  - `LinkState { MISSING, TO_PROGRAM, OLD_WRAPPER, FOREIGN }`.
- Параметры и форматы — строки отчёта (`[статус] область: текст` собирает `StepResult`):
  - `WriteFile.describe()` = `"<path>: <state>"`, `report()` = `"<path>: <state> — записан, закоммитьте через задачу"`;
  - `state`: копия — «нет» / «отличается от стандарта»; заготовка — «нет, заготовка — дальше его ведёт проект»; `.gitignore` — «нет общего блока» / «общий блок отличается от стандарта» / «общий блок не в начале файла»;
  - `LinkFile.describe()` = `"<link>: ссылки нет — поставлю ссылку"` / `"<link>: обёртка прошлой версии — заменю ссылкой"`; `report()` = `"<link>: ссылка поставлена — запись вне репозитория, одна на машину"` / `"<link>: обёртка заменена ссылкой — …"`;
  - сбой записи: `"<абсолютный путь>: не записан — проверьте права на <папка>"`.
- Поток обработки: `SetupRunner` → `SetupEntry.Core(step)` → `facts.get…()` → `FileFacts` читает проект (корень `git rev-parse --show-toplevel` папки `-C`) и эталон (`Launch.pluginRoot`) → `decide…()` → `statusOf` → `AdapterActionExecutor` → `FileActionHandler` пишет от корня репозитория / ставит ссылку → проход 2 видит записанное → пусто → `[ok]`, если строк не было.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: шаги setup пишут файлы действием
  - [x] Задача 1: действия `WriteFile` и `LinkFile`
  - [x] Задача 2: обработчик `FileActionHandler`
  - [x] Задача 3: ветка `FileAction` в `AdapterActionExecutor`
  - [x] Приёмка
- PR 2: решения копий стандарта и блока `.gitignore` в ядре
  - [x] Задача 4: `FileCopy` и общая сверка копий
  - [x] Задача 5: решение копий стандарта
  - [x] Задача 6: решение блока `.gitignore`
  - [x] Приёмка
- PR 3: решения конфигов Python и ссылки `task` в ядре
  - [x] Задача 7: решение конфигов Python
  - [x] Задача 8: решение ссылки `task`
  - [x] Приёмка
- PR 4: блок `.gitignore` по схеме ядра
  - [x] Задача 9: порт и сборщик фактов `.gitignore`
  - [x] Задача 10: шаг `.gitignore` в списке `setup`
  - [x] Приёмка
- PR 5: копии стандарта и конфиги Python по схеме ядра
  - [x] Задача 11: факты копий стандарта
  - [x] Задача 12: факты конфигов Python
  - [x] Задача 13: шаги копий и Python в списке `setup`
  - [x] Приёмка
- PR 6: ссылка `task` по схеме ядра
  - [x] Задача 14: факты ссылки `LinkFacts`
  - [x] Задача 15: ссылка в порте фактов файлов
  - [x] Задача 16: шаг ссылки в списке `setup`
  - [x] Приёмка
- PR 7: старые шаги `.gitignore` и ссылки удалены
  - [x] Задача 17: удалить `GitignoreBlock` и `TaskLink`
  - [x] Приёмка
- PR 8: старый шаг Python удалён
  - [x] Задача 18: удалить `PythonConfig`
  - [x] Приёмка
- PR 9: старый шаг копий стандарта удалён
  - [x] Задача 19: удалить `StandardFiles` и `StandardCopies`
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task setup` в репозитории без блока `.gitignore` (раздел «После завершения»).

## PR 1: шаги setup пишут файлы действием
**Объём:** `FileAction` + спека и данные, `FileActionHandler` + спека и данные, `AdapterActionExecutor` + спека и данные; ≈ 9 файлов

### Задача 1: действия `WriteFile` и `LinkFile`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt` — действия области файлов
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpec.kt`, `FileActionSpecData.kt` — тексты и `isDestructive`

- [x] 1. Падающий тест: тексты `describe()`/`report()` обоих типов, оба не удаляют

  `FileActionSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  const val WRITE_PATH = ".editorconfig"
  const val WRITE_CONTENT = "root = true\n"
  const val WRITE_STATE = "отличается от стандарта"
  const val WRITE_DESCRIPTION = ".editorconfig: отличается от стандарта"
  const val WRITE_REPORT = ".editorconfig: отличается от стандарта — записан, закоммитьте через задачу"
  const val LINK_PATH = "/home/u/.local/bin/task"
  const val LINK_TARGET = "/home/u/.local/share/engineering-standards/task/bin/task"
  const val NEW_LINK_DESCRIPTION = "/home/u/.local/bin/task: ссылки нет — поставлю ссылку"
  const val NEW_LINK_REPORT = "/home/u/.local/bin/task: ссылка поставлена — запись вне репозитория, одна на машину"
  const val WRAPPER_LINK_DESCRIPTION = "/home/u/.local/bin/task: обёртка прошлой версии — заменю ссылкой"
  const val WRAPPER_LINK_REPORT = "/home/u/.local/bin/task: обёртка заменена ссылкой — запись вне репозитория, " +
      "одна на машину"

  fun makeEditorconfigWrite(): FileAction.WriteFile {
      return FileAction.WriteFile(
          path = WRITE_PATH,
          content = WRITE_CONTENT,
          state = WRITE_STATE,
      )
  }

  fun makeNewLink(): FileAction.LinkFile {
      return FileAction.LinkFile(
          link = LINK_PATH,
          target = LINK_TARGET,
          replacesWrapper = false,
      )
  }

  fun makeWrapperLink(): FileAction.LinkFile {
      return FileAction.LinkFile(
          link = LINK_PATH,
          target = LINK_TARGET,
          replacesWrapper = true,
      )
  }
  ```

  `FileActionSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class FileActionSpec : BehaviorSpec({
      shouldReturnTest(expected = WRITE_DESCRIPTION) {
          makeEditorconfigWrite().describe()
      }

      shouldReturnTest(expected = WRITE_REPORT) {
          makeEditorconfigWrite().report()
      }

      withGivens(
          nameFn = { case -> "ссылка, на месте обёртка: ${case.arg1.replacesWrapper}" },
          case(arg1 = makeNewLink(), arg2 = NEW_LINK_DESCRIPTION),
          case(arg1 = makeWrapperLink(), arg2 = WRAPPER_LINK_DESCRIPTION),
      ) { link, expected ->
          shouldReturnTest(expected) {
              link.describe()
          }
      }

      withGivens(
          nameFn = { case -> "ссылка поставлена, на месте была обёртка: ${case.arg1.replacesWrapper}" },
          case(arg1 = makeNewLink(), arg2 = NEW_LINK_REPORT),
          case(arg1 = makeWrapperLink(), arg2 = WRAPPER_LINK_REPORT),
      ) { link, expected ->
          shouldReturnTest(expected) {
              link.report()
          }
      }

      shouldReturnTest(expected = false, options = TestOptions(name = "запись файла не удаляет")) {
          makeEditorconfigWrite().isDestructive
      }

      shouldReturnTest(expected = false, options = TestOptions(name = "ссылка не удаляет")) {
          makeWrapperLink().isDestructive
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` — падает: `Unresolved reference: FileAction` — не запускался отдельно: тест и код записаны вместе, падение до кода очевидно
- [x] 3. Минимальный код: `FileAction.kt`
  ```kotlin
  package io.github.nakulov.standards.action

  private const val WRITTEN = "записан, закоммитьте через задачу"
  private const val NO_LINK = "ссылки нет — поставлю ссылку"
  private const val OLD_WRAPPER = "обёртка прошлой версии — заменю ссылкой"
  private const val LINKED = "ссылка поставлена"
  private const val WRAPPER_REPLACED = "обёртка заменена ссылкой"
  private const val MACHINE_RECORD = "запись вне репозитория, одна на машину"

  /** Действия области файлов: файл проекта и ссылка на машине. Выполняет `FileActionHandler` в `:adapters`. */
  sealed interface FileAction : Action {

      /**
       * Записать [content] в [path] от корня репозитория. [state] — что с файлом сейчас («нет», «отличается от
       * стандарта»): его знает решение шага, действие только вставляет в строку.
       */
      data class WriteFile(
          val path: String,
          val content: String,
          val state: String,
          override val isDestructive: Boolean = false,
      ) : FileAction {

          override fun describe(): String {
              return "$path: $state"
          }

          override fun report(): String {
              return "$path: $state — $WRITTEN"
          }
      }

      /**
       * Поставить символьную ссылку [link] на [target] — абсолютные пути; [replacesWrapper] — на месте ссылки обёртка
       * прошлой версии, она заменяется.
       */
      data class LinkFile(
          val link: String,
          val target: String,
          val replacesWrapper: Boolean,
          override val isDestructive: Boolean = false,
      ) : FileAction {

          override fun describe(): String {
              val state = if (replacesWrapper) OLD_WRAPPER else NO_LINK
              return "$link: $state"
          }

          override fun report(): String {
              val done = if (replacesWrapper) WRAPPER_REPLACED else LINKED
              return "$link: $done — $MACHINE_RECORD"
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Действия записи файла и ссылки»

### Задача 2: обработчик `FileActionHandler`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt` — запись от корня репозитория, ссылка, сбой → `Failure`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpec.kt`, `FileActionHandlerSpecData.kt` — на Jimfs

- [x] 1. Падающий тест: папки создаются, файл перезаписывается, ссылка ставится и заменяет обёртку, сбой записи — `Failure`

  `FileActionHandlerSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import io.github.nakulov.standards.action.FileAction
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val HANDLER_ROOT = "/repo"
  const val HANDLER_TEMPLATE = ".github/ISSUE_TEMPLATE/bug.md"
  const val HANDLER_TEMPLATE_PATH = "/repo/.github/ISSUE_TEMPLATE/bug.md"
  const val HANDLER_GITHUB_PATH = "/repo/.github"
  const val HANDLER_GITIGNORE = ".gitignore"
  const val HANDLER_GITIGNORE_PATH = "/repo/.gitignore"
  const val HANDLER_CONTENT = "build/\n"
  const val HANDLER_OLD_CONTENT = "*.log\n"
  const val HANDLER_LINK = "/home/u/.local/bin/task"
  const val HANDLER_BIN = "/home/u/.local/bin"
  const val HANDLER_TARGET = "/home/u/.local/share/engineering-standards/task/bin/task"
  const val HANDLER_OLD_WRAPPER = "#!/bin/bash\n# engineering-standards task-wrapper\nexec true\n"
  const val TEMPLATE_NOT_WRITTEN_MESSAGE = "/repo/.github/ISSUE_TEMPLATE/bug.md: не записан — проверьте права на " +
      "/repo/.github/ISSUE_TEMPLATE"
  const val LINK_NOT_WRITTEN_MESSAGE = "/home/u/.local/bin/task: не записан — проверьте права на /home/u/.local/bin"

  fun makeHandlerFileSystem(): FileSystem {
      return Jimfs.newFileSystem(Configuration.unix())
  }

  // Файл с текстом и папками над ним — состояние диска до действия.
  fun makeHandlerFile(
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

  fun makeHandlerPath(fileSystem: FileSystem, path: String): Path {
      return fileSystem.getPath(path)
  }

  fun makeTemplateWrite(): FileAction.WriteFile {
      return FileAction.WriteFile(
          path = HANDLER_TEMPLATE,
          content = HANDLER_CONTENT,
          state = "нет",
      )
  }

  fun makeGitignoreWrite(): FileAction.WriteFile {
      return FileAction.WriteFile(
          path = HANDLER_GITIGNORE,
          content = HANDLER_CONTENT,
          state = "общий блок отличается от стандарта",
      )
  }

  fun makeHandlerNewLink(): FileAction.LinkFile {
      return FileAction.LinkFile(
          link = HANDLER_LINK,
          target = HANDLER_TARGET,
          replacesWrapper = false,
      )
  }

  fun makeHandlerWrapperLink(): FileAction.LinkFile {
      return FileAction.LinkFile(
          link = HANDLER_LINK,
          target = HANDLER_TARGET,
          replacesWrapper = true,
      )
  }
  ```

  `FileActionHandlerSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import kotlin.io.path.readSymbolicLink
  import kotlin.io.path.readText

  class FileActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeHandlerFileSystem()
      val repository = mockk<GitRepository> {
          every { root() } returns HANDLER_ROOT
      }
      val handler = FileActionHandler(repository, fileSystem)

      given(name = "файла и папок над ним нет") {
          `when` {
              handler.perform(makeTemplateWrite())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_TEMPLATE_PATH).readText() shouldBe HANDLER_CONTENT
              }
          }
      }

      given(name = "файл есть") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_GITIGNORE_PATH,
              text = HANDLER_OLD_CONTENT,
          )
          `when` {
              handler.perform(makeGitignoreWrite())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_GITIGNORE_PATH).readText() shouldBe HANDLER_CONTENT
              }
          }
      }

      given(name = "ссылки нет") {
          `when` {
              handler.perform(makeHandlerNewLink())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_LINK).readSymbolicLink() shouldBe
                      makeHandlerPath(fileSystem, path = HANDLER_TARGET)
              }
          }
      }

      given(name = "на месте ссылки обёртка прошлой версии") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_LINK,
              text = HANDLER_OLD_WRAPPER,
          )
          `when` {
              handler.perform(makeHandlerWrapperLink())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_LINK).readSymbolicLink() shouldBe
                      makeHandlerPath(fileSystem, path = HANDLER_TARGET)
              }
          }
      }

      given(name = ".github — файл: папку шаблонов не создать") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_GITHUB_PATH,
              text = HANDLER_OLD_CONTENT,
          )
          shouldThrowWithMessageTest<TaskError.Failure>(message = TEMPLATE_NOT_WRITTEN_MESSAGE) {
              handler.perform(makeTemplateWrite())
          }
      }

      given(name = "~/.local/bin — файл: ссылку не поставить") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_BIN,
              text = HANDLER_OLD_CONTENT,
          )
          shouldThrowWithMessageTest<TaskError.Failure>(message = LINK_NOT_WRITTEN_MESSAGE) {
              handler.perform(makeHandlerNewLink())
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*FileActionHandlerSpec*'` — падает: `Unresolved reference: FileActionHandler` — не запускался отдельно: тест и код записаны вместе
- [x] 3. Минимальный код: `FileActionHandler.kt`
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.FileAction
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import jakarta.inject.Inject
  import java.io.IOException
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.createSymbolicLinkPointingTo
  import kotlin.io.path.deleteIfExists
  import kotlin.io.path.writeText

  /**
   * Выполнение действий области файлов: запись от корня репозитория папки `-C` и ссылка на машине. Сбой записи —
   * [TaskError.Failure] (код 2): шаг останавливается, отката нет, повторный `setup` перечитывает факты.
   */
  class FileActionHandler
  @Inject constructor(
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
  ) {

      fun perform(action: FileAction) {
          when (action) {
              is FileAction.WriteFile -> writeFile(action)
              is FileAction.LinkFile -> linkFile(action)
          }
      }

      private fun writeFile(action: FileAction.WriteFile) {
          val file = fileSystem.getPath(repository.root())
              .resolve(action.path)
          try {
              file.parent
                  .createDirectories()
              file.writeText(action.content)
          } catch (error: IOException) {
              throw createFailure(file, error)
          }
      }

      // Ссылка заменяет то, что стоит на её месте: обёртку прошлой версии от чужой программы отличило решение.
      private fun linkFile(action: FileAction.LinkFile) {
          val link = fileSystem.getPath(action.link)
          try {
              link.parent
                  .createDirectories()
              link.deleteIfExists()
              link.createSymbolicLinkPointingTo(fileSystem.getPath(action.target))
          } catch (error: IOException) {
              throw createFailure(link, error)
          }
      }

      // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
      private fun createFailure(file: Path, error: IOException): TaskError.Failure {
          return TaskError.Failure(message = "$file: не записан — проверьте права на ${file.parent}", cause = error)
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*FileActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Обработчик действий записи файла и ссылки»

### Задача 3: ветка `FileAction` в `AdapterActionExecutor`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:20` — ветка `FileAction`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt` — случай области файлов

- [x] 1. Падающий тест: действие области файлов уходит в `FileActionHandler`

  В `AdapterActionExecutorSpecData.kt` — импорт `io.github.nakulov.standards.action.FileAction` и функция в конец файла:
  ```kotlin
  fun makeExecutorWrite(): FileAction.WriteFile {
      return FileAction.WriteFile(
          path = ".editorconfig",
          content = "root = true\n",
          state = "нет",
      )
  }
  ```

  В `AdapterActionExecutorSpec.kt` — было:
  ```kotlin
      val gitHub = mockk<GitHubActionHandler>()
      val executor = AdapterActionExecutor(gitHub)
  ```
  стало:
  ```kotlin
      val gitHub = mockk<GitHubActionHandler>()
      val file = mockk<FileActionHandler>()
      val executor = AdapterActionExecutor(gitHub, file)
  ```
  и случай после `given(name = "действие области GitHub")`:
  ```kotlin
      given(name = "действие области файлов") {
          justRun { file.perform(makeExecutorWrite()) }
          `when` {
              executor.perform(makeExecutorWrite())
              then {
                  verifySequence { file.perform(makeExecutorWrite()) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*AdapterActionExecutorSpec*'` — падает: `Too many arguments for public constructor AdapterActionExecutor(gitHub: GitHubActionHandler)`
- [x] 3. Минимальный код: `AdapterActionExecutor.kt` — импорт `io.github.nakulov.standards.action.FileAction`; было:
  ```kotlin
  class AdapterActionExecutor
  @Inject constructor(
      private val gitHub: GitHubActionHandler,
  ) : ActionExecutor {

      // Action — не sealed (области в своих файлах, KT-NAME-3): тип без обработчика ловится здесь, а не компилятором.
      override fun perform(action: Action) {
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
  стало:
  ```kotlin
  class AdapterActionExecutor
  @Inject constructor(
      private val gitHub: GitHubActionHandler,
      private val file: FileActionHandler,
  ) : ActionExecutor {

      // Action — не sealed (области в своих файлах, KT-NAME-3): тип без обработчика ловится здесь, а не компилятором.
      override fun perform(action: Action) {
          when (action) {
              is GitHubAction -> gitHub.perform(action)

              is FileAction -> file.perform(action)

              else -> throw TaskError.Failure(
                  message = "нет обработчика действия «${action.describe()}» — область без обработчика в " +
                      "AdapterActionExecutor",
              )
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*AdapterActionExecutorSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` и `./gradlew :app:check` (граф Dagger собирает новый конструктор) — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Исполнитель передаёт действия файлов обработчику»

### Приёмка
- [x] Шаги setup пишут файлы действием: `FileAction` выполняется через `AdapterActionExecutor` — проверено спеками
- [x] Крайние случаи: папок нет, файл есть, обёртка на месте ссылки, запись под файлом-«родителем»
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: решения копий стандарта и блока `.gitignore` в ядре
**Объём:** `FileCopy`, `StandardFilesFacts`, `GitignoreFacts` + спеки и данные; ≈ 9 файлов

### Задача 4: `FileCopy` и общая сверка копий
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/FileCopy.kt` — копия стандарта и `toWrites()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/FileCopySpec.kt`, `FileCopySpecData.kt`

- [x] 1. Падающий тест: копии нет и копия отличается — записи; совпадает — нет записи

  `FileCopySpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  const val COPY_EDITORCONFIG = ".editorconfig"
  const val COPY_PYTEST = "pytest.ini"
  const val COPY_STANDARD = "root = true\n"
  const val COPY_CHANGED = "root = false\n"

  fun makeMixedCopies(): List<FileCopy> {
      return listOf(
          FileCopy(target = COPY_EDITORCONFIG, standard = COPY_STANDARD),
          FileCopy(
              target = COPY_PYTEST,
              standard = COPY_STANDARD,
              current = COPY_CHANGED,
          ),
          FileCopy(
              target = ".github/pull_request_template.md",
              standard = COPY_STANDARD,
              current = COPY_STANDARD,
          ),
      )
  }

  fun makeMixedWrites(): List<FileAction.WriteFile> {
      return listOf(
          FileAction.WriteFile(
              path = COPY_EDITORCONFIG,
              content = COPY_STANDARD,
              state = "нет",
          ),
          FileAction.WriteFile(
              path = COPY_PYTEST,
              content = COPY_STANDARD,
              state = "отличается от стандарта",
          ),
      )
  }
  ```

  `FileCopySpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  class FileCopySpec : BehaviorSpec({
      shouldReturnTest(makeMixedWrites(), options = TestOptions(name = "нет, отличается, совпадает — две записи")) {
          makeMixedCopies().toWrites()
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*FileCopySpec*'` — падает: `Unresolved reference: FileCopy` (красный прогон пропущен: файлы записаны вместе, до запуска)
- [x] 3. Минимальный код: `FileCopy.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  private const val MISSING = "нет"
  private const val DIFFERENT = "отличается от стандарта"

  /**
   * Копия файла стандарта в проекте: [target] — путь от корня репозитория, [standard] — текст эталона из папки
   * установки, [current] — текст в проекте, `null` — файла нет.
   */
  data class FileCopy(
      val target: String,
      val standard: String,
      val current: String? = null,
  )

  /** Записи копий, которые расходятся с эталоном: файла нет или текст другой. Копию проект не правит. */
  fun List<FileCopy>.toWrites(): List<FileAction.WriteFile> {
      return filter { copy -> copy.current != copy.standard }
          .map { copy ->
              FileAction.WriteFile(
                  path = copy.target,
                  content = copy.standard,
                  state = if (copy.current == null) MISSING else DIFFERENT,
              )
          }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*FileCopySpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Общая сверка копий стандарта»

### Задача 5: решение копий стандарта
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StandardFilesFacts.kt` — факты и `decideStandardFiles()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/StandardFilesFactsSpec.kt`, `StandardFilesFactsSpecData.kt`

- [x] 1. Падающий тест: копия расходится — запись, шаблоны вне стандарта — заметки по алфавиту; всё совпадает — пусто

  `StandardFilesFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  const val FILES_AREA = "файлы"
  const val FILES_TEMPLATE = ".github/ISSUE_TEMPLATE/bug.md"
  const val FILES_EDITORCONFIG = ".editorconfig"
  const val FILES_STANDARD = "root = true\n"

  fun makeFilesFacts(): StandardFilesFacts {
      return StandardFilesFacts(
          copies = listOf(
              FileCopy(
                  target = FILES_TEMPLATE,
                  standard = FILES_STANDARD,
                  current = FILES_STANDARD,
              ),
              FileCopy(target = FILES_EDITORCONFIG, standard = FILES_STANDARD),
          ),
          issueTemplates = listOf(
              ".github/ISSUE_TEMPLATE/question.md",
              FILES_TEMPLATE,
              ".github/ISSUE_TEMPLATE/custom.md",
          ),
      )
  }

  fun makeFilesResult(): StepResult {
      val write = FileAction.WriteFile(
          path = FILES_EDITORCONFIG,
          content = FILES_STANDARD,
          state = "нет",
      )
      return StepResult(
          area = FILES_AREA,
          actions = listOf(write),
          messages = listOf(
              StepMessage(kind = MessageKind.NOTE, text = "шаблон вне стандарта: .github/ISSUE_TEMPLATE/custom.md"),
              StepMessage(kind = MessageKind.NOTE, text = "шаблон вне стандарта: .github/ISSUE_TEMPLATE/question.md"),
          ),
      )
  }

  fun makeMatchingFilesFacts(): StandardFilesFacts {
      val copy = FileCopy(
          target = FILES_TEMPLATE,
          standard = FILES_STANDARD,
          current = FILES_STANDARD,
      )
      return StandardFilesFacts(copies = listOf(copy), issueTemplates = listOf(element = FILES_TEMPLATE))
  }

  fun makeEmptyFilesResult(): StepResult {
      return StepResult(
          area = FILES_AREA,
          actions = emptyList(),
          messages = emptyList(),
      )
  }
  ```

  `StandardFilesFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  class StandardFilesFactsSpec : BehaviorSpec({
      shouldReturnTest(makeFilesResult(), options = TestOptions(name = "копии нет, шаблоны вне стандарта")) {
          makeFilesFacts().decideStandardFiles()
      }

      shouldReturnTest(makeEmptyFilesResult(), options = TestOptions(name = "копии совпадают — пусто")) {
          makeMatchingFilesFacts().decideStandardFiles()
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*StandardFilesFactsSpec*'` — падает: `Unresolved reference: StandardFilesFacts` (красный прогон пропущен: файлы записаны вместе, до запуска)
- [x] 3. Минимальный код: `StandardFilesFacts.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  private const val AREA = "файлы"
  private const val FOREIGN = "шаблон вне стандарта:"

  /**
   * Факты копий стандарта: [copies] — шаблоны задач и PR в `.github/` (GitHub читает их только из репозитория),
   * `.editorconfig` (IDE читает его только из проекта); [issueTemplates] — пути файлов `.github/ISSUE_TEMPLATE/`
   * проекта.
   */
  data class StandardFilesFacts(
      val copies: List<FileCopy>,
      val issueTemplates: List<String>,
  )

  /**
   * Точные копии стандарта в проекте: расходятся — запись в рабочую копию, в проект она попадает через задачу и PR.
   * Шаблон задачи вне стандарта только называется.
   */
  fun StandardFilesFacts.decideStandardFiles(): StepResult {
      val targets = copies.map { copy -> copy.target }
      val notes = issueTemplates.filter { path -> path !in targets }
          .sorted()
          .map { path -> StepMessage(kind = MessageKind.NOTE, text = "$FOREIGN $path") }
      return StepResult(
          area = AREA,
          actions = copies.toWrites(),
          messages = notes,
      )
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*StandardFilesFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Решение копий стандарта в ядре»

### Задача 6: решение блока `.gitignore`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreFacts.kt` — факты и `decideGitignoreBlock()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/GitignoreFactsSpec.kt`, `GitignoreFactsSpecData.kt`

- [x] 1. Падающий тест: нет файла / блок отличается / блок не первый → запись блока со строками проекта после него; блок совпадает и первый → пусто; метка без пары и метки наоборот → отклонение

  `GitignoreFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  const val GITIGNORE_AREA = "файлы"
  const val GITIGNORE_FILE = ".gitignore"
  const val GITIGNORE_BLOCK = "build/\n.idea/\n"
  const val GITIGNORE_STANDARD = "# >>> engineering-standards\nbuild/\n.idea/\n# <<< engineering-standards\n"
  const val GITIGNORE_OLD = "# >>> engineering-standards\nbuild/\n# <<< engineering-standards\n\n*.log\n"
  const val GITIGNORE_WITH_PROJECT = "# >>> engineering-standards\nbuild/\n.idea/\n# <<< engineering-standards\n\n*.log\n"
  const val GITIGNORE_NOT_FIRST = "*.log\n\n# >>> engineering-standards\nbuild/\n.idea/\n# <<< engineering-standards\n"
  const val GITIGNORE_START_ONLY = "# >>> engineering-standards\nbuild/\n"
  const val GITIGNORE_REVERSED = "# <<< engineering-standards\nbuild/\n# >>> engineering-standards\n"
  const val GITIGNORE_UNPAIRED = ".gitignore: метки блока без пары — поправьте вручную: # >>> engineering-standards … " +
      "# <<< engineering-standards"

  fun makeGitignoreFacts(current: String?): GitignoreFacts {
      return GitignoreFacts(block = GITIGNORE_BLOCK, current = current)
  }

  fun makeMissingBlockResult(): StepResult {
      return makeBlockWriteResult(content = GITIGNORE_STANDARD, state = "нет общего блока")
  }

  fun makeDifferentBlockResult(): StepResult {
      return makeBlockWriteResult(content = GITIGNORE_WITH_PROJECT, state = "общий блок отличается от стандарта")
  }

  fun makeNotFirstBlockResult(): StepResult {
      return makeBlockWriteResult(content = GITIGNORE_WITH_PROJECT, state = "общий блок не в начале файла")
  }

  fun makeEmptyGitignoreResult(): StepResult {
      return StepResult(
          area = GITIGNORE_AREA,
          actions = emptyList(),
          messages = emptyList(),
      )
  }

  fun makeUnpairedResult(): StepResult {
      return StepResult(
          area = GITIGNORE_AREA,
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = GITIGNORE_UNPAIRED)),
      )
  }

  private fun makeBlockWriteResult(content: String, state: String): StepResult {
      val write = FileAction.WriteFile(
          path = GITIGNORE_FILE,
          content = content,
          state = state,
      )
      return StepResult(
          area = GITIGNORE_AREA,
          actions = listOf(write),
          messages = emptyList(),
      )
  }
  ```

  `GitignoreFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class GitignoreFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> ".gitignore: ${case.arg1}" },
          case(arg1 = "файла нет", arg2 = makeGitignoreFacts(current = null), arg3 = makeMissingBlockResult()),
          case(
              arg1 = "блок отличается",
              arg2 = makeGitignoreFacts(GITIGNORE_OLD),
              arg3 = makeDifferentBlockResult(),
          ),
          case(
              arg1 = "блок не первый",
              arg2 = makeGitignoreFacts(GITIGNORE_NOT_FIRST),
              arg3 = makeNotFirstBlockResult(),
          ),
          case(
              arg1 = "блок совпадает и первый",
              arg2 = makeGitignoreFacts(GITIGNORE_WITH_PROJECT),
              arg3 = makeEmptyGitignoreResult(),
          ),
          case(
              arg1 = "только начало блока",
              arg2 = makeGitignoreFacts(GITIGNORE_START_ONLY),
              arg3 = makeUnpairedResult(),
          ),
          case(
              arg1 = "метки наоборот",
              arg2 = makeGitignoreFacts(GITIGNORE_REVERSED),
              arg3 = makeUnpairedResult(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideGitignoreBlock()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitignoreFactsSpec*'` — падает: `Unresolved reference: GitignoreFacts` (красный прогон пропущен: файлы записаны вместе, до запуска)
- [x] 3. Минимальный код: `GitignoreFacts.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  private const val AREA = "файлы"
  private const val GITIGNORE = ".gitignore"
  private const val START = "# >>> engineering-standards"
  private const val END = "# <<< engineering-standards"
  private const val NOT_FOUND = -1
  private const val NEW_LINE = "\n"
  private const val SEPARATOR_LINE = ""
  private const val UNPAIRED = "$GITIGNORE: метки блока без пары — поправьте вручную: $START … $END"
  private const val MISSING = "нет общего блока"
  private const val DIFFERENT = "общий блок отличается от стандарта"
  private const val NOT_FIRST = "общий блок не в начале файла"

  /** Факты `.gitignore`: [block] — общий блок стандарта без меток, [current] — текст файла, `null` — файла нет. */
  data class GitignoreFacts(
      val block: String,
      val current: String? = null,
  )

  /**
   * Общий блок `.gitignore` — между метками, в начале файла: строки проекта идут после него и могут переопределить
   * общие через `!`. Блок не тот или не первый — запись блока и строк проекта без изменений; метки без пары —
   * отклонение: где кончается блок, решает человек.
   */
  fun GitignoreFacts.decideGitignoreBlock(): StepResult {
      val lines = current?.lines()
          .orEmpty()
      val start = lines.indexOf(element = START)
      val end = lines.indexOf(element = END)
      if ((start == NOT_FOUND) != (end == NOT_FOUND) || end < start) {
          val message = StepMessage(kind = MessageKind.DEVIATION, text = UNPAIRED)
          return StepResult(
              area = AREA,
              actions = emptyList(),
              messages = listOf(message),
          )
      }
      val blockLines = block.trimEnd()
          .lines()
      val expected = listOf(START) + blockLines + END
      val found = if (start == NOT_FOUND) emptyList() else lines.subList(fromIndex = start, toIndex = end + 1)
      val state = findState(start, isSame = found == expected)
      val actions = if (state == null) {
          emptyList()
      } else {
          val project = findProjectLines(
              lines,
              start,
              end,
          )
          listOf(
              makeWrite(
                  expected,
                  project,
                  state,
              ),
          )
      }
      return StepResult(
          area = AREA,
          actions = actions,
          messages = emptyList(),
      )
  }

  // Блок совпадает и первый — null: писать нечего.
  private fun findState(start: Int, isSame: Boolean): String? {
      return when {
          start == NOT_FOUND -> MISSING
          !isSame -> DIFFERENT
          start != 0 -> NOT_FIRST
          else -> null
      }
  }

  private fun findProjectLines(
      lines: List<String>,
      start: Int,
      end: Int,
  ): List<String> {
      val rest = if (start == NOT_FOUND) {
          lines
      } else {
          lines.subList(fromIndex = 0, toIndex = start) + lines.drop(n = end + 1)
      }
      return rest.dropWhile { line -> line.isBlank() }
          .dropLastWhile { line -> line.isBlank() }
  }

  private fun makeWrite(
      expected: List<String>,
      project: List<String>,
      state: String,
  ): FileAction.WriteFile {
      val tail = if (project.isEmpty()) emptyList() else listOf(SEPARATOR_LINE) + project
      return FileAction.WriteFile(
          path = GITIGNORE,
          content = (expected + tail).joinToString(separator = NEW_LINE, postfix = NEW_LINE),
          state = state,
      )
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitignoreFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Решение блока .gitignore в ядре»

### Приёмка
- [x] Решения копий стандарта и блока `.gitignore` — чистые функции ядра со спеками без моков
- [x] Крайние случаи: копия нет / отличается / совпадает; `.gitignore` — все шесть состояний
- [x] Полный набор тестов зелёный: `./gradlew build`; покрытие `:core` — 100

## PR 3: решения конфигов Python и ссылки `task` в ядре
**Объём:** `PythonConfigFacts`, `LinkState`, `TaskLinkFacts` + спеки и данные, `HasRuffSeedExtend`; ≈ 8 файлов

### Задача 7: решение конфигов Python
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PythonConfigFacts.kt` — факты, `EXTEND_LINE`, `decidePythonConfig()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/PythonConfigFactsSpec.kt`, `PythonConfigFactsSpecData.kt`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/HasRuffSeedExtend.kt:3` — константа из ядра

- [x] 1. Падающий тест: Python нет — пусто; всё по стандарту — пусто; копии и заготовка — записи, пять отклонений

  `PythonConfigFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  const val PYTHON_AREA = "python"
  const val PYTHON_RUFF_STANDARD = "ruff-standard.toml"
  const val PYTHON_PYTEST = "pytest.ini"
  const val PYTHON_RUFF_CONFIG = "ruff.toml"
  const val PYTHON_COVERAGE = ".coveragerc"
  const val PYTHON_STANDARD = "line-length = 120\n"
  const val PYTHON_CHANGED = "line-length = 80\n"
  const val PYTHON_RUFF_WITH_EXTEND = "  extend = \"ruff-standard.toml\"  \nline-length = 100\n"
  const val PYTHON_RUFF_WITHOUT_EXTEND = "line-length = 100\n"
  const val PYTHON_PYPROJECT = "[project]\nname = \"demo\"\n[tool.ruff]\n[tool.pytest.ini_options]\n[tool.coverage.run]\n"
  const val PYTHON_SEED_STATE = "нет, заготовка — дальше его ведёт проект"
  const val PYTHON_NO_EXTEND_TEXT = "ruff.toml: нет строки extend = \"ruff-standard.toml\" — стандарт не действует"
  const val PYTHON_DOTFILE_TEXT = ".ruff.toml: ruff читает его вместо ruff.toml — перенесите настройки в ruff.toml"
  const val PYTHON_TOOL_RUFF_TEXT = "pyproject.toml: [tool.ruff] не действует рядом с ruff.toml — перенесите " +
      "настройки в ruff.toml"
  const val PYTHON_TOOL_PYTEST_TEXT = "pyproject.toml: [tool.pytest] не действует рядом с pytest.ini — настройки " +
      "pytest задаёт стандарт, уберите раздел"
  const val PYTHON_TOOL_COVERAGE_TEXT = "pyproject.toml: [tool.coverage] не действует рядом с .coveragerc — " +
      "перенесите настройки в .coveragerc"

  fun makeNoPythonFacts(): PythonConfigFacts {
      return PythonConfigFacts(
          hasPythonFiles = false,
          copies = emptyList(),
          seeds = emptyList(),
          hasRuffDotfile = false,
      )
  }

  // Копии совпадают, заготовки есть, ruff.toml подключает стандарт строкой с отступами.
  fun makeCleanPythonFacts(): PythonConfigFacts {
      val copy = FileCopy(
          target = PYTHON_PYTEST,
          standard = PYTHON_STANDARD,
          current = PYTHON_STANDARD,
      )
      val seed = FileCopy(
          target = PYTHON_RUFF_CONFIG,
          standard = PYTHON_STANDARD,
          current = PYTHON_RUFF_WITH_EXTEND,
      )
      return PythonConfigFacts(
          hasPythonFiles = true,
          copies = listOf(copy),
          seeds = listOf(seed),
          hasRuffDotfile = false,
          ruffConfig = PYTHON_RUFF_WITH_EXTEND,
      )
  }

  // Копии нет и копия отличается, заготовки .coveragerc нет, ruff.toml без extend, рядом .ruff.toml и разделы
  // pyproject.toml.
  fun makeBrokenPythonFacts(): PythonConfigFacts {
      return PythonConfigFacts(
          hasPythonFiles = true,
          copies = listOf(
              FileCopy(target = PYTHON_RUFF_STANDARD, standard = PYTHON_STANDARD),
              FileCopy(
                  target = PYTHON_PYTEST,
                  standard = PYTHON_STANDARD,
                  current = PYTHON_CHANGED,
              ),
          ),
          seeds = listOf(
              FileCopy(
                  target = PYTHON_RUFF_CONFIG,
                  standard = PYTHON_STANDARD,
                  current = PYTHON_RUFF_WITHOUT_EXTEND,
              ),
              FileCopy(target = PYTHON_COVERAGE, standard = PYTHON_STANDARD),
          ),
          hasRuffDotfile = true,
          ruffConfig = PYTHON_RUFF_WITHOUT_EXTEND,
          pyproject = PYTHON_PYPROJECT,
      )
  }

  fun makeEmptyPythonResult(): StepResult {
      return StepResult(
          area = PYTHON_AREA,
          actions = emptyList(),
          messages = emptyList(),
      )
  }

  fun makeBrokenPythonResult(): StepResult {
      return StepResult(
          area = PYTHON_AREA,
          actions = listOf(
              FileAction.WriteFile(
                  path = PYTHON_RUFF_STANDARD,
                  content = PYTHON_STANDARD,
                  state = "нет",
              ),
              FileAction.WriteFile(
                  path = PYTHON_PYTEST,
                  content = PYTHON_STANDARD,
                  state = "отличается от стандарта",
              ),
              FileAction.WriteFile(
                  path = PYTHON_COVERAGE,
                  content = PYTHON_STANDARD,
                  state = PYTHON_SEED_STATE,
              ),
          ),
          messages = listOf(
              StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_NO_EXTEND_TEXT),
              StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_DOTFILE_TEXT),
              StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_TOOL_RUFF_TEXT),
              StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_TOOL_PYTEST_TEXT),
              StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_TOOL_COVERAGE_TEXT),
          ),
      )
  }
  ```

  `PythonConfigFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class PythonConfigFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "python: ${case.arg1}" },
          case(arg1 = "файлов *.py нет", arg2 = makeNoPythonFacts(), arg3 = makeEmptyPythonResult()),
          case(arg1 = "конфиги по стандарту", arg2 = makeCleanPythonFacts(), arg3 = makeEmptyPythonResult()),
          case(
              arg1 = "копии, заготовка, отклонения",
              arg2 = makeBrokenPythonFacts(),
              arg3 = makeBrokenPythonResult(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decidePythonConfig()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*PythonConfigFactsSpec*'` — падает: `Unresolved reference: PythonConfigFacts`
- [x] 3. Минимальный код: `PythonConfigFacts.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  private const val AREA = "python"
  private const val RUFF_CONFIG = "ruff.toml"
  private const val RUFF_DOTFILE = ".ruff.toml"
  private const val PYTEST_CONFIG = "pytest.ini"
  private const val COVERAGE_CONFIG = ".coveragerc"
  private const val PYPROJECT = "pyproject.toml"
  private const val TOOL_RUFF = "[tool.ruff"
  private const val TOOL_PYTEST = "[tool.pytest"
  private const val TOOL_COVERAGE = "[tool.coverage"
  private const val SEED_STATE = "нет, заготовка — дальше его ведёт проект"

  /**
   * Факты конфигов Python: [hasPythonFiles] — git отслеживает файлы `*.py`; [copies] — копии стандарта
   * (`ruff-standard.toml`, `pytest.ini`), [seeds] — заготовки проекта (`ruff.toml`, `.coveragerc`); [hasRuffDotfile] —
   * в проекте есть `.ruff.toml`; [ruffConfig] и [pyproject] — тексты файлов проекта, `null` — файла нет.
   */
  data class PythonConfigFacts(
      val hasPythonFiles: Boolean,
      val copies: List<FileCopy>,
      val seeds: List<FileCopy>,
      val hasRuffDotfile: Boolean,
      val ruffConfig: String? = null,
      val pyproject: String? = null,
  ) {

      companion object {

          /** Строка `ruff.toml` проекта, которая подключает стандарт. */
          const val EXTEND_LINE = "extend = \"ruff-standard.toml\""
      }
  }

  /**
   * Конфиги Python — только в проекте, где git отслеживает файлы `*.py`. Копии стандарта переписываются при
   * расхождении; заготовка пишется, только если её нет: в ней настройки и порог покрытия проекта. Настройки мимо
   * `ruff.toml` — отклонение с советом: ruff их не читает или читает вместо стандарта.
   */
  fun PythonConfigFacts.decidePythonConfig(): StepResult {
      if (!hasPythonFiles) {
          return StepResult(
              area = AREA,
              actions = emptyList(),
              messages = emptyList(),
          )
      }
      val seedWrites = seeds.filter { seed -> seed.current == null }
          .map { seed ->
              FileAction.WriteFile(
                  path = seed.target,
                  content = seed.standard,
                  state = SEED_STATE,
              )
          }
      val messages = findDeviations().map { text -> StepMessage(kind = MessageKind.DEVIATION, text = text) }
      return StepResult(
          area = AREA,
          actions = copies.toWrites() + seedWrites,
          messages = messages,
      )
  }

  // Ruff, pytest и coverage берут первый найденный конфиг: рядом с ruff.toml, pytest.ini и .coveragerc разделы
  // pyproject.toml молча не действуют.
  private fun PythonConfigFacts.findDeviations(): List<String> {
      val texts = mutableListOf<String>()
      if (ruffConfig != null && PythonConfigFacts.EXTEND_LINE !in toTrimmedLines(ruffConfig)) {
          texts += "$RUFF_CONFIG: нет строки ${PythonConfigFacts.EXTEND_LINE} — стандарт не действует"
      }
      if (hasRuffDotfile) {
          texts += "$RUFF_DOTFILE: ruff читает его вместо $RUFF_CONFIG — перенесите настройки в $RUFF_CONFIG"
      }
      val pyprojectLines = toTrimmedLines(pyproject)
      if (pyprojectLines.any { line -> line.startsWith(prefix = TOOL_RUFF) }) {
          texts += "$PYPROJECT: [tool.ruff] не действует рядом с $RUFF_CONFIG — перенесите настройки в $RUFF_CONFIG"
      }
      if (pyprojectLines.any { line -> line.startsWith(prefix = TOOL_PYTEST) }) {
          texts += "$PYPROJECT: [tool.pytest] не действует рядом с $PYTEST_CONFIG — " +
              "настройки pytest задаёт стандарт, уберите раздел"
      }
      if (pyprojectLines.any { line -> line.startsWith(prefix = TOOL_COVERAGE) }) {
          texts += "$PYPROJECT: [tool.coverage] не действует рядом с $COVERAGE_CONFIG — " +
              "перенесите настройки в $COVERAGE_CONFIG"
      }
      return texts
  }

  private fun toTrimmedLines(text: String?): List<String> {
      return text?.lines()
          .orEmpty()
          .map { line -> line.trim() }
  }
  ```

  `HasRuffSeedExtend.kt` — было:
  ```kotlin
  import io.github.nakulov.standards.setup.EXTEND_LINE
  import java.io.File

  private const val TEMPLATE = "templates/project/ruff.toml"

  // Исключение KT-TEST-6: читает настоящий шаблон — PythonConfigSpec работает с фальшивым корнем плагина и не видит,
  // что строка extend, по которой PythonConfig проверяет ruff.toml проекта, есть в заготовке.
  fun hasRuffSeedExtend(): Boolean {
      val lines = File(System.getProperty(/* key = */ "task.repoRoot"), TEMPLATE).readLines()
          .map { line -> line.trim() }
      return EXTEND_LINE in lines
  }
  ```
  стало:
  ```kotlin
  import io.github.nakulov.standards.setup.PythonConfigFacts
  import java.io.File

  private const val TEMPLATE = "templates/project/ruff.toml"

  // Исключение KT-TEST-6: читает настоящий шаблон — спека decidePythonConfig работает с текстами в данных и не видит,
  // что строка extend, по которой решение проверяет ruff.toml проекта, есть в заготовке.
  fun hasRuffSeedExtend(): Boolean {
      val lines = File(System.getProperty(/* key = */ "task.repoRoot"), TEMPLATE).readLines()
          .map { line -> line.trim() }
      return PythonConfigFacts.EXTEND_LINE in lines
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*PythonConfigFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` и `./gradlew :scripts:check` (`HasRuffSeedExtend`) — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Решение конфигов Python в ядре»

### Задача 8: решение ссылки `task`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LinkState.kt` — что на месте ссылки
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/TaskLinkFacts.kt` — факты и `decideTaskLink()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/TaskLinkFactsSpec.kt`, `TaskLinkFactsSpecData.kt`

- [x] 1. Падающий тест: 4 состояния ссылки × установлен / нет, `PATH` с папкой ссылки / без

  `TaskLinkFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  const val TASK_LINK_AREA = "машина"
  const val TASK_LINK_PATH = "/home/u/.local/bin/task"
  const val TASK_LINK_PROGRAM = "/home/u/.local/share/engineering-standards/task/bin/task"
  const val TASK_NOT_INSTALLED_TEXT = "/home/u/.local/bin/task: task не установлен — в клоне стандарта: " +
      "./gradlew :app:installDist"
  const val TASK_FOREIGN_TEXT = "/home/u/.local/bin/task: чужая программа, не трогаю — task из терминала: " +
      "/home/u/.local/share/engineering-standards/task/bin/task"
  const val TASK_NO_BIN_TEXT = "~/.local/bin нет в PATH — добавьте в ~/.zshrc: export PATH=\"\$HOME/.local/bin:\$PATH\""

  fun makeNotInstalledLinkFacts(isBinInPath: Boolean): TaskLinkFacts {
      return makeTaskLinkFacts(
          link = LinkState.MISSING,
          isInstalled = false,
          isBinInPath = isBinInPath,
      )
  }

  fun makeInstalledLinkFacts(link: LinkState): TaskLinkFacts {
      return makeTaskLinkFacts(
          link = link,
          isInstalled = true,
          isBinInPath = true,
      )
  }

  fun makeNoBinLinkFacts(): TaskLinkFacts {
      return makeTaskLinkFacts(
          link = LinkState.TO_PROGRAM,
          isInstalled = true,
          isBinInPath = false,
      )
  }

  fun makeNotInstalledLinkResult(): StepResult {
      return makeTaskLinkResult(actions = emptyList(), messages = listOf(makeTaskLinkNote(TASK_NOT_INSTALLED_TEXT)))
  }

  fun makeNotInstalledNoBinResult(): StepResult {
      return makeTaskLinkResult(
          actions = emptyList(),
          messages = listOf(makeTaskLinkNote(TASK_NOT_INSTALLED_TEXT), makeTaskLinkNote(TASK_NO_BIN_TEXT)),
      )
  }

  fun makeNewLinkResult(): StepResult {
      return makeTaskLinkResult(actions = listOf(makeTaskLinkAction(replacesWrapper = false)), messages = emptyList())
  }

  fun makeWrapperLinkResult(): StepResult {
      return makeTaskLinkResult(actions = listOf(makeTaskLinkAction(replacesWrapper = true)), messages = emptyList())
  }

  fun makeEmptyLinkResult(): StepResult {
      return makeTaskLinkResult(actions = emptyList(), messages = emptyList())
  }

  fun makeForeignLinkResult(): StepResult {
      return makeTaskLinkResult(actions = emptyList(), messages = listOf(makeTaskLinkNote(TASK_FOREIGN_TEXT)))
  }

  fun makeNoBinLinkResult(): StepResult {
      return makeTaskLinkResult(actions = emptyList(), messages = listOf(makeTaskLinkNote(TASK_NO_BIN_TEXT)))
  }

  private fun makeTaskLinkFacts(
      link: LinkState,
      isInstalled: Boolean,
      isBinInPath: Boolean,
  ): TaskLinkFacts {
      return TaskLinkFacts(
          linkPath = TASK_LINK_PATH,
          program = TASK_LINK_PROGRAM,
          link = link,
          isInstalled = isInstalled,
          isBinInPath = isBinInPath,
      )
  }

  private fun makeTaskLinkResult(actions: List<FileAction>, messages: List<StepMessage>): StepResult {
      return StepResult(
          area = TASK_LINK_AREA,
          actions = actions,
          messages = messages,
      )
  }

  private fun makeTaskLinkAction(replacesWrapper: Boolean): FileAction.LinkFile {
      return FileAction.LinkFile(
          link = TASK_LINK_PATH,
          target = TASK_LINK_PROGRAM,
          replacesWrapper = replacesWrapper,
      )
  }

  private fun makeTaskLinkNote(text: String): StepMessage {
      return StepMessage(kind = MessageKind.NOTE, text = text)
  }
  ```

  `TaskLinkFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class TaskLinkFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "ссылка: ${case.arg1}" },
          case(
              arg1 = "task не установлен",
              arg2 = makeNotInstalledLinkFacts(isBinInPath = true),
              arg3 = makeNotInstalledLinkResult(),
          ),
          case(
              arg1 = "task не установлен, папки ссылки нет в PATH",
              arg2 = makeNotInstalledLinkFacts(isBinInPath = false),
              arg3 = makeNotInstalledNoBinResult(),
          ),
          case(
              arg1 = "ссылки нет",
              arg2 = makeInstalledLinkFacts(LinkState.MISSING),
              arg3 = makeNewLinkResult(),
          ),
          case(
              arg1 = "обёртка прошлой версии",
              arg2 = makeInstalledLinkFacts(LinkState.OLD_WRAPPER),
              arg3 = makeWrapperLinkResult(),
          ),
          case(
              arg1 = "ссылка на установленный task",
              arg2 = makeInstalledLinkFacts(LinkState.TO_PROGRAM),
              arg3 = makeEmptyLinkResult(),
          ),
          case(
              arg1 = "чужая программа",
              arg2 = makeInstalledLinkFacts(LinkState.FOREIGN),
              arg3 = makeForeignLinkResult(),
          ),
          case(arg1 = "папки ссылки нет в PATH", arg2 = makeNoBinLinkFacts(), arg3 = makeNoBinLinkResult()),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideTaskLink()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*TaskLinkFactsSpec*'` — падает: `Unresolved reference: TaskLinkFacts`
- [x] 3. Минимальный код:

  `LinkState.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  /**
   * Что стоит на месте ссылки `~/.local/bin/task`: [MISSING] — ничего, [TO_PROGRAM] — ссылка на установленный task,
   * [OLD_WRAPPER] — обёртка bash прошлых версий `setup` (с меткой), [FOREIGN] — чужая программа или ссылка мимо
   * установки.
   */
  enum class LinkState {
      MISSING,
      TO_PROGRAM,
      OLD_WRAPPER,
      FOREIGN,
  }
  ```

  `TaskLinkFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  private const val AREA = "машина"
  private const val NOT_INSTALLED = "task не установлен — в клоне стандарта: ./gradlew :app:installDist"
  private const val FOREIGN = "чужая программа, не трогаю — task из терминала:"
  private const val NO_BIN_IN_PATH = "~/.local/bin нет в PATH — добавьте в ~/.zshrc: " +
      "export PATH=\"\$HOME/.local/bin:\$PATH\""

  /**
   * Факты ссылки `~/.local/bin/task` — одна на машину, единственная запись `setup` вне репозитория: [linkPath] и
   * [program] — абсолютные пути ссылки и установленного task, [link] — что на месте ссылки, [isInstalled] — task
   * установлен, [isBinInPath] — папка ссылки есть в `PATH`.
   */
  data class TaskLinkFacts(
      val linkPath: String,
      val program: String,
      val link: LinkState,
      val isInstalled: Boolean,
      val isBinInPath: Boolean,
  )

  /**
   * Ссылка на установленный task: ссылки нет или на её месте обёртка прошлой версии — поставить ссылку; чужой `task`
   * (например go-task) не трогается. Без ссылки `task` из терминала не найдётся — в `--check` это отклонение. Папки
   * ссылки нет в `PATH` — заметка: ссылка стоит, а терминал её не видит.
   */
  fun TaskLinkFacts.decideTaskLink(): StepResult {
      val pathNotes = if (isBinInPath) emptyList() else listOf(makeNote(NO_BIN_IN_PATH))
      if (!isInstalled) {
          val notInstalled = makeNote(text = "$linkPath: $NOT_INSTALLED")
          return StepResult(
              area = AREA,
              actions = emptyList(),
              messages = listOf(notInstalled) + pathNotes,
          )
      }
      return StepResult(
          area = AREA,
          actions = findLinkActions(),
          messages = findForeignNotes() + pathNotes,
      )
  }

  private fun TaskLinkFacts.findLinkActions(): List<FileAction.LinkFile> {
      return when (link) {
          LinkState.MISSING -> listOf(makeLink(replacesWrapper = false))
          LinkState.OLD_WRAPPER -> listOf(makeLink(replacesWrapper = true))
          LinkState.TO_PROGRAM, LinkState.FOREIGN -> emptyList()
      }
  }

  private fun TaskLinkFacts.makeLink(replacesWrapper: Boolean): FileAction.LinkFile {
      return FileAction.LinkFile(
          link = linkPath,
          target = program,
          replacesWrapper = replacesWrapper,
      )
  }

  private fun TaskLinkFacts.findForeignNotes(): List<StepMessage> {
      if (link != LinkState.FOREIGN) return emptyList()
      return listOf(makeNote(text = "$linkPath: $FOREIGN $program"))
  }

  private fun makeNote(text: String): StepMessage {
      return StepMessage(kind = MessageKind.NOTE, text = text)
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*TaskLinkFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Решение ссылки task в ядре»

### Приёмка
- [x] Решения конфигов Python и ссылки `task` — чистые функции ядра со спеками без моков
- [x] Крайние случаи: Python нет; заготовка есть и отличается — не трогается; строка `extend` с отступами; 4 состояния ссылки; `PATH` без папки ссылки
- [x] Полный набор тестов зелёный: `./gradlew build`; покрытие `:core` — 100

## PR 4: блок `.gitignore` по схеме ядра
**Объём:** `FileFactSource`, `FactSource`, `FileFacts` + спека и данные, `AdapterFactSource` + спека, `SetupModule`; ≈ 8 файлов

### Задача 9: порт и сборщик фактов `.gitignore`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FileFactSource.kt` — порт фактов файлов
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:8` — строка `FileFactSource`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt` — сборщик
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/FileFactsSpec.kt`, `FileFactsSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:10` — `FileFactSource by file`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование

- [x] 1. Падающий тест: файла нет — `null`; файл есть — текст; нет шаблона в установке — `Failure`; файл не читается — `Failure`; `AdapterFactSource` отдаёт факты файлов

  `FileFactsSpecData.kt` (`ROOT = "/repo"` — из `GitFactsSpecData.kt` того же пакета):
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import io.github.nakulov.standards.setup.GitignoreFacts
  import io.github.nakulov.standards.task.cli.Launch
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val FACTS_PLUGIN_ROOT = "/install"
  const val FACTS_HOME = "/home/u"
  const val FACTS_TEMP = "/tmp"
  const val FACTS_PATH = "/home/u/.local/bin:/usr/bin"
  const val FACTS_GITIGNORE_TEMPLATE = "/install/templates/project/gitignore"
  const val FACTS_PROJECT_GITIGNORE = "/repo/.gitignore"
  const val FACTS_BLOCK = "build/\n"
  const val FACTS_GITIGNORE = "*.log\n"
  const val NO_GITIGNORE_TEMPLATE_MESSAGE = "templates/project/gitignore: нет в установке task — переустановите"
  const val UNREADABLE_GITIGNORE_MESSAGE = "/repo/.gitignore: не прочитан — проверьте права"

  fun makeFactsFileSystem(): FileSystem {
      return Jimfs.newFileSystem(Configuration.unix())
  }

  fun makeFactsLaunch(fileSystem: FileSystem): Launch {
      return Launch(
          directory = fileSystem.getPath(ROOT),
          debug = false,
          home = fileSystem.getPath(FACTS_HOME),
          path = FACTS_PATH,
          tempDirectory = fileSystem.getPath(FACTS_TEMP),
          pluginRoot = fileSystem.getPath(FACTS_PLUGIN_ROOT),
      )
  }

  // Файл с текстом и папками над ним — в установке или в проекте.
  fun makeFactsFile(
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

  // Папка на месте файла: файл есть, но не читается.
  fun makeFactsFolder(fileSystem: FileSystem, path: String): Path {
      return fileSystem.getPath(path)
          .createDirectories()
  }

  fun makeMissingGitignoreFacts(): GitignoreFacts {
      return GitignoreFacts(block = FACTS_BLOCK)
  }

  fun makeProjectGitignoreFacts(): GitignoreFacts {
      return GitignoreFacts(block = FACTS_BLOCK, current = FACTS_GITIGNORE)
  }
  ```

  `FileFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class FileFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeFactsFileSystem()
      val repository = mockk<GitRepository> {
          every { root() } returns ROOT
      }
      val facts = FileFacts(
          repository,
          fileSystem,
          launch = makeFactsLaunch(fileSystem),
      )

      given(name = "в проекте нет .gitignore") {
          makeFactsFile(
              fileSystem,
              path = FACTS_GITIGNORE_TEMPLATE,
              text = FACTS_BLOCK,
          )
          shouldReturnTest(expected = makeMissingGitignoreFacts()) {
              facts.getGitignore()
          }
      }

      given(name = ".gitignore в проекте") {
          makeFactsFile(
              fileSystem,
              path = FACTS_GITIGNORE_TEMPLATE,
              text = FACTS_BLOCK,
          )
          makeFactsFile(
              fileSystem,
              path = FACTS_PROJECT_GITIGNORE,
              text = FACTS_GITIGNORE,
          )
          shouldReturnTest(expected = makeProjectGitignoreFacts()) {
              facts.getGitignore()
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = NO_GITIGNORE_TEMPLATE_MESSAGE) {
          facts.getGitignore()
      }

      given(name = ".gitignore — папка") {
          makeFactsFile(
              fileSystem,
              path = FACTS_GITIGNORE_TEMPLATE,
              text = FACTS_BLOCK,
          )
          makeFactsFolder(fileSystem, path = FACTS_PROJECT_GITIGNORE)
          shouldThrowWithMessageTest<TaskError.Failure>(message = UNREADABLE_GITIGNORE_MESSAGE) {
              facts.getGitignore()
          }
      }
  })
  ```

  `AdapterFactSourceSpec.kt` — было:
  ```kotlin
      val source = AdapterFactSource(git, gitHub)
  ```
  стало:
  ```kotlin
      val file = mockk<FileFacts> {
          every { getGitignore() } returns makeProjectGitignoreFacts()
      }
      val source = AdapterFactSource(
          git,
          gitHub,
          file,
      )
  ```
  и тест в конец спеки:
  ```kotlin
      shouldReturnTest(expected = makeProjectGitignoreFacts()) {
          source.getGitignore()
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference: FileFacts`
- [x] 3. Минимальный код:

  `FileFactSource.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  import io.github.nakulov.standards.setup.GitignoreFacts

  /**
   * Факты файлов для шагов `setup`: файлы проекта и эталоны папки установки — только чтение;
   * реализация — `:adapters`.
   */
  interface FileFactSource {

      /** `.gitignore` проекта и общий блок стандарта. */
      fun getGitignore(): GitignoreFacts
  }
  ```

  `FactSource.kt` — было:
  ```kotlin
  interface FactSource :
      GitFactSource,
      GitHubFactSource
  ```
  стало:
  ```kotlin
  interface FactSource :
      GitFactSource,
      GitHubFactSource,
      FileFactSource
  ```

  `FileFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.FileFactSource
  import io.github.nakulov.standards.setup.GitignoreFacts
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import jakarta.inject.Inject
  import java.io.IOException
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.notExists
  import kotlin.io.path.readText

  private const val NOT_INSTALLED = "нет в установке task — переустановите"
  private const val GITIGNORE = ".gitignore"
  private const val GITIGNORE_TEMPLATE = "templates/project/gitignore"

  /**
   * Факты файлов для шагов `setup`: файлы проекта — от корня репозитория папки `-C`, эталоны — шаблоны папки
   * установки. Нет файла проекта — `null`; нет шаблона в установке или файл не читается — сбой: решать по неполным
   * фактам нельзя. Эталон читается на каждом проходе шага: файлы маленькие, кеш — лишнее состояние.
   */
  class FileFacts
  @Inject constructor(
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
      private val launch: Launch,
  ) : FileFactSource {

      override fun getGitignore(): GitignoreFacts {
          val current = readOrNull(getRoot().resolve(GITIGNORE))
          return GitignoreFacts(block = readTemplate(GITIGNORE_TEMPLATE), current = current)
      }

      private fun getRoot(): Path {
          return fileSystem.getPath(repository.root())
      }

      private fun readTemplate(path: String): String {
          val file = launch.pluginRoot
              .resolve(path)
          return readOrNull(file) ?: throw TaskError.Failure(message = "$path: $NOT_INSTALLED")
      }

      private fun readOrNull(file: Path): String? {
          if (file.notExists()) return null
          return try {
              file.readText()
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$file: не прочитан — проверьте права", cause = error)
          }
      }
  }
  ```

  `AdapterFactSource.kt` — было:
  ```kotlin
  class AdapterFactSource
  @Inject constructor(
      git: GitFacts,
      gitHub: GitHubFacts,
  ) : FactSource,
      GitFactSource by git,
      GitHubFactSource by gitHub
  ```
  стало (импорт `io.github.nakulov.standards.fact.FileFactSource`):
  ```kotlin
  class AdapterFactSource
  @Inject constructor(
      git: GitFacts,
      gitHub: GitHubFacts,
      file: FileFacts,
  ) : FactSource,
      GitFactSource by git,
      GitHubFactSource by gitHub,
      FileFactSource by file
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Факты .gitignore из проекта и папки установки»

### Задача 10: шаг `.gitignore` в списке `setup`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:74` — `Legacy(GitignoreBlock)` → `Core`

- [x] 1. Тест: не применим — склейка графа без логики; порядок и состав списка спекой не проверяются (спеки `SetupModule` нет), поведение шага — спеки задач 6 и 9, сквозная проверка — ручная в приёмке
- [x] 2. Запуск — не применим (тест не пишется)
- [x] 3. Код: `SetupModule.kt`
  - убрать импорт `io.github.nakulov.standards.setup.GitignoreBlock` и константу `private const val GITIGNORE = "templates/project/gitignore"`;
  - добавить импорты `io.github.nakulov.standards.setup.decideGitignoreBlock`, `io.github.nakulov.standards.task.setup.SetupStep`;
  - было:
  ```kotlin
              SetupEntry.Legacy(GitignoreBlock(git, block = readTemplate(launch, path = GITIGNORE))),
  ```
  стало:
  ```kotlin
              SetupEntry.Core(
                  step = SetupStep { facts ->
                      facts.getGitignore()
                          .decideGitignoreBlock()
                  },
              ),
  ```
- [x] 4. Запустить `./gradlew :app:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит: «Шаг .gitignore в setup — по схеме ядра»

### Приёмка
- [x] Блок `.gitignore` по схеме ядра: `./gradlew :app:installDist`, в репозитории-песочнице без блока `.gitignore` — `task setup` печатает `[исправлено] файлы: .gitignore: нет общего блока — записан, закоммитьте через задачу`, повтор — без строки `.gitignore` — проверено вручную пользователем
- [x] Крайние случаи: нет шаблона в установке — сбой с кодом 2 (спека)
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 5: копии стандарта и конфиги Python по схеме ядра
**Объём:** `FileFactSource`, `FileFacts` + спека и данные, `AdapterFactSourceSpec`, `SetupModule`; ≈ 6 файлов

### Задача 11: факты копий стандарта
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FileFactSource.kt` — `getStandardFiles()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt` — `getStandardFiles()`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/FileFactsSpec.kt`, `FileFactsSpecData.kt`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt`

- [x] 1. Падающий тест: копии с текстом проекта, шаблоны задач проекта; в проекте нет `.github/ISSUE_TEMPLATE/`; в установке нет папки шаблонов — `Failure`

  В `FileFactsSpecData.kt` — импорты `io.github.nakulov.standards.setup.FileCopy`, `io.github.nakulov.standards.setup.StandardFilesFacts`, и в конец файла:
  ```kotlin
  const val FACTS_TEMPLATE = "# Баг\n"
  const val FACTS_PR_TEMPLATE = "## Что сделано\n"
  const val FACTS_EDITORCONFIG = "root = true\n"
  const val FACTS_OLD_EDITORCONFIG = "root = false\n"
  const val FACTS_ISSUE_TEMPLATE = ".github/ISSUE_TEMPLATE/bug.md"
  const val FACTS_FOREIGN_TEMPLATE = ".github/ISSUE_TEMPLATE/custom.md"
  const val FACTS_PULL_REQUEST_TEMPLATE = ".github/pull_request_template.md"
  const val FACTS_EDITORCONFIG_FILE = ".editorconfig"
  const val NO_ISSUE_TEMPLATES_MESSAGE = "templates/github/ISSUE_TEMPLATE: нет в установке task — переустановите"

  // Шаблоны копий стандарта в папке установки.
  fun makeStandardInstallation(fileSystem: FileSystem): Path {
      makeFactsFile(
          fileSystem,
          path = "/install/templates/github/ISSUE_TEMPLATE/bug.md",
          text = FACTS_TEMPLATE,
      )
      makeFactsFile(
          fileSystem,
          path = "/install/templates/github/pull_request_template.md",
          text = FACTS_PR_TEMPLATE,
      )
      return makeFactsFile(
          fileSystem,
          path = "/install/templates/project/editorconfig",
          text = FACTS_EDITORCONFIG,
      )
  }

  // Проект: шаблон задачи совпадает, свой шаблон задачи, .editorconfig отличается, шаблона PR нет.
  fun makeStandardProject(fileSystem: FileSystem): Path {
      makeFactsFile(
          fileSystem,
          path = "/repo/.github/ISSUE_TEMPLATE/bug.md",
          text = FACTS_TEMPLATE,
      )
      makeFactsFile(
          fileSystem,
          path = "/repo/.github/ISSUE_TEMPLATE/custom.md",
          text = FACTS_TEMPLATE,
      )
      return makeFactsFile(
          fileSystem,
          path = "/repo/.editorconfig",
          text = FACTS_OLD_EDITORCONFIG,
      )
  }

  fun makeProjectStandardFilesFacts(): StandardFilesFacts {
      return StandardFilesFacts(
          copies = listOf(
              FileCopy(
                  target = FACTS_ISSUE_TEMPLATE,
                  standard = FACTS_TEMPLATE,
                  current = FACTS_TEMPLATE,
              ),
              FileCopy(target = FACTS_PULL_REQUEST_TEMPLATE, standard = FACTS_PR_TEMPLATE),
              FileCopy(
                  target = FACTS_EDITORCONFIG_FILE,
                  standard = FACTS_EDITORCONFIG,
                  current = FACTS_OLD_EDITORCONFIG,
              ),
          ),
          issueTemplates = listOf(FACTS_ISSUE_TEMPLATE, FACTS_FOREIGN_TEMPLATE),
      )
  }

  fun makeBareStandardFilesFacts(): StandardFilesFacts {
      return StandardFilesFacts(
          copies = listOf(
              FileCopy(target = FACTS_ISSUE_TEMPLATE, standard = FACTS_TEMPLATE),
              FileCopy(target = FACTS_PULL_REQUEST_TEMPLATE, standard = FACTS_PR_TEMPLATE),
              FileCopy(target = FACTS_EDITORCONFIG_FILE, standard = FACTS_EDITORCONFIG),
          ),
          issueTemplates = emptyList(),
      )
  }
  ```

  В `FileFactsSpec.kt` — в конец спеки:
  ```kotlin
      given(name = "копии стандарта в проекте") {
          makeStandardInstallation(fileSystem)
          makeStandardProject(fileSystem)
          shouldReturnTest(expected = makeProjectStandardFilesFacts()) {
              facts.getStandardFiles()
          }
      }

      given(name = "в проекте нет копий") {
          makeStandardInstallation(fileSystem)
          shouldReturnTest(expected = makeBareStandardFilesFacts()) {
              facts.getStandardFiles()
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = NO_ISSUE_TEMPLATES_MESSAGE) {
          facts.getStandardFiles()
      }
  ```

  В `AdapterFactSourceSpec.kt` — в блок мока `file` строка `every { getStandardFiles() } returns makeBareStandardFilesFacts()` и тест:
  ```kotlin
      shouldReturnTest(expected = makeBareStandardFilesFacts()) {
          source.getStandardFiles()
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference: getStandardFiles`
- [x] 3. Минимальный код:

  `FileFactSource.kt` — импорт `io.github.nakulov.standards.setup.StandardFilesFacts`, функция после `getGitignore()`:
  ```kotlin
      /** Копии стандарта — шаблоны задач и PR, `.editorconfig` — и шаблоны задач проекта. */
      fun getStandardFiles(): StandardFilesFacts
  ```

  `FileFacts.kt` — импорты `io.github.nakulov.standards.setup.FileCopy`, `io.github.nakulov.standards.setup.StandardFilesFacts`, `kotlin.io.path.isDirectory`, `kotlin.io.path.isRegularFile`, `kotlin.io.path.listDirectoryEntries`, `kotlin.io.path.name`; константы над классом после `GITIGNORE_TEMPLATE`:
  ```kotlin
  private const val ISSUE_TEMPLATES = ".github/ISSUE_TEMPLATE"
  private const val ISSUE_TEMPLATES_SOURCE = "templates/github/ISSUE_TEMPLATE"

  // Пары «шаблон установки → файл проекта»: копии стандарта проект не правит.
  private val STANDARD_COPIES = listOf(
      "templates/github/pull_request_template.md" to ".github/pull_request_template.md",
      "templates/project/editorconfig" to ".editorconfig",
  )
  ```
  функция после `getGitignore()`:
  ```kotlin
      override fun getStandardFiles(): StandardFilesFacts {
          val root = getRoot()
          val templates = listTemplateNames(ISSUE_TEMPLATES_SOURCE)
              .map { name -> "$ISSUE_TEMPLATES_SOURCE/$name" to "$ISSUE_TEMPLATES/$name" }
          val issueTemplates = listFileNames(root.resolve(ISSUE_TEMPLATES))
              .map { name -> "$ISSUE_TEMPLATES/$name" }
          return StandardFilesFacts(
              copies = (templates + STANDARD_COPIES).map { pair -> makeCopy(root, pair) },
              issueTemplates = issueTemplates,
          )
      }
  ```
  приватные функции после `getRoot()`:
  ```kotlin
      private fun makeCopy(root: Path, pair: Pair<String, String>): FileCopy {
          val (source, target) = pair
          return FileCopy(
              target = target,
              standard = readTemplate(source),
              current = readOrNull(root.resolve(target)),
          )
      }

      // Папки шаблонов нет в установке — установка неполная: без сбоя копии шаблонов молча пропали бы.
      private fun listTemplateNames(path: String): List<String> {
          val folder = launch.pluginRoot
              .resolve(path)
          if (!folder.isDirectory()) throw TaskError.Failure(message = "$path: $NOT_INSTALLED")
          return listFileNames(folder)
      }

      private fun listFileNames(folder: Path): List<String> {
          if (!folder.isDirectory()) return emptyList()
          return folder.listDirectoryEntries()
              .filter { file -> file.isRegularFile() }
              .map { file -> file.name }
              .sorted()
      }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Факты копий стандарта»

### Задача 12: факты конфигов Python
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FileFactSource.kt` — `getPythonConfig()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt` — `getPythonConfig()`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/FileFactsSpec.kt`, `FileFactsSpecData.kt`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt`

- [x] 1. Падающий тест: файлов `*.py` нет — факты без чтения; есть — копии, заготовки, `.ruff.toml`, `ruff.toml`, `pyproject.toml`

  В `FileFactsSpecData.kt` — импорт `io.github.nakulov.standards.setup.PythonConfigFacts`, и в конец файла:
  ```kotlin
  const val FACTS_PYTHON_PATTERN = "*.py"
  const val FACTS_PYTHON_STANDARD = "line-length = 120\n"
  const val FACTS_RUFF_CONFIG = "extend = \"ruff-standard.toml\"\n"

  fun makePythonPaths(): List<String> {
      return listOf(element = "app/main.py")
  }

  // Шаблоны Python в папке установки.
  fun makePythonInstallation(fileSystem: FileSystem): Path {
      makeFactsFile(
          fileSystem,
          path = "/install/templates/project/ruff-standard.toml",
          text = FACTS_PYTHON_STANDARD,
      )
      makeFactsFile(
          fileSystem,
          path = "/install/templates/project/pytest.ini",
          text = FACTS_PYTHON_STANDARD,
      )
      makeFactsFile(
          fileSystem,
          path = "/install/templates/project/ruff.toml",
          text = FACTS_PYTHON_STANDARD,
      )
      return makeFactsFile(
          fileSystem,
          path = "/install/templates/project/coveragerc",
          text = FACTS_PYTHON_STANDARD,
      )
  }

  // Проект: свой ruff.toml и рядом .ruff.toml; копий, .coveragerc и pyproject.toml нет.
  fun makePythonProject(fileSystem: FileSystem): Path {
      makeFactsFile(
          fileSystem,
          path = "/repo/ruff.toml",
          text = FACTS_RUFF_CONFIG,
      )
      return makeFactsFile(
          fileSystem,
          path = "/repo/.ruff.toml",
          text = FACTS_RUFF_CONFIG,
      )
  }

  fun makeNoPythonConfigFacts(): PythonConfigFacts {
      return PythonConfigFacts(
          hasPythonFiles = false,
          copies = emptyList(),
          seeds = emptyList(),
          hasRuffDotfile = false,
      )
  }

  fun makeProjectPythonConfigFacts(): PythonConfigFacts {
      return PythonConfigFacts(
          hasPythonFiles = true,
          copies = listOf(
              FileCopy(target = "ruff-standard.toml", standard = FACTS_PYTHON_STANDARD),
              FileCopy(target = "pytest.ini", standard = FACTS_PYTHON_STANDARD),
          ),
          seeds = listOf(
              FileCopy(
                  target = "ruff.toml",
                  standard = FACTS_PYTHON_STANDARD,
                  current = FACTS_RUFF_CONFIG,
              ),
              FileCopy(target = ".coveragerc", standard = FACTS_PYTHON_STANDARD),
          ),
          hasRuffDotfile = true,
          ruffConfig = FACTS_RUFF_CONFIG,
      )
  }
  ```

  В `FileFactsSpec.kt` — в конец спеки:
  ```kotlin
      given(name = "файлов Python нет") {
          every { repository.trackedPaths(FACTS_PYTHON_PATTERN) } returns emptyList()
          shouldReturnTest(expected = makeNoPythonConfigFacts()) {
              facts.getPythonConfig()
          }
      }

      given(name = "проект на Python") {
          every { repository.trackedPaths(FACTS_PYTHON_PATTERN) } returns makePythonPaths()
          makePythonInstallation(fileSystem)
          makePythonProject(fileSystem)
          shouldReturnTest(expected = makeProjectPythonConfigFacts()) {
              facts.getPythonConfig()
          }
      }
  ```

  В `AdapterFactSourceSpec.kt` — в блок мока `file` строка `every { getPythonConfig() } returns makeNoPythonConfigFacts()` и тест:
  ```kotlin
      shouldReturnTest(expected = makeNoPythonConfigFacts()) {
          source.getPythonConfig()
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference: getPythonConfig`
- [x] 3. Минимальный код:

  `FileFactSource.kt` — импорт `io.github.nakulov.standards.setup.PythonConfigFacts`, функция после `getStandardFiles()`:
  ```kotlin
      /** Конфиги Python проекта и их эталоны; файлов `*.py` в git нет — остальное не читается. */
      fun getPythonConfig(): PythonConfigFacts
  ```

  `FileFacts.kt` — импорт `io.github.nakulov.standards.setup.PythonConfigFacts`; константы над классом после `STANDARD_COPIES`:
  ```kotlin
  private const val PYTHON_FILES = "*.py"
  private const val RUFF_CONFIG = "ruff.toml"
  private const val RUFF_DOTFILE = ".ruff.toml"
  private const val PYPROJECT = "pyproject.toml"

  // Копии стандарта Python — проект их не правит; заготовки — его: в них настройки и порог покрытия проекта.
  private val PYTHON_COPIES = listOf(
      "templates/project/ruff-standard.toml" to "ruff-standard.toml",
      "templates/project/pytest.ini" to "pytest.ini",
  )
  private val PYTHON_SEEDS = listOf(
      "templates/project/ruff.toml" to RUFF_CONFIG,
      "templates/project/coveragerc" to ".coveragerc",
  )
  ```
  функция после `getStandardFiles()`:
  ```kotlin
      // Python не в проекте — файлы не читаются: решение их не смотрит.
      override fun getPythonConfig(): PythonConfigFacts {
          if (repository.trackedPaths(PYTHON_FILES).isEmpty()) {
              return PythonConfigFacts(
                  hasPythonFiles = false,
                  copies = emptyList(),
                  seeds = emptyList(),
                  hasRuffDotfile = false,
              )
          }
          val root = getRoot()
          return PythonConfigFacts(
              hasPythonFiles = true,
              copies = PYTHON_COPIES.map { pair -> makeCopy(root, pair) },
              seeds = PYTHON_SEEDS.map { pair -> makeCopy(root, pair) },
              hasRuffDotfile = root.resolve(RUFF_DOTFILE)
                  .isRegularFile(),
              ruffConfig = readOrNull(root.resolve(RUFF_CONFIG)),
              pyproject = readOrNull(root.resolve(PYPROJECT)),
          )
      }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Факты конфигов Python»

### Задача 13: шаги копий и Python в списке `setup`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `Legacy(StandardFiles)`, `Legacy(PythonConfig)` → вызовы функций шагов ядра; шаг `.gitignore` — тоже в функцию: `provideEntries` держится в 40 строк (KT-FUN-7)

- [x] 1. Тест: не применим — склейка графа, как в задаче 10
- [x] 2. Запуск — не применим
- [x] 3. Код: `SetupModule.kt`
  - убрать импорты `io.github.nakulov.standards.setup.PythonConfig`, `io.github.nakulov.standards.setup.StandardFiles`;
  - добавить импорты `io.github.nakulov.standards.setup.decidePythonConfig`, `io.github.nakulov.standards.setup.decideStandardFiles`;
  - KDoc объекта, было:
  ```kotlin
   * Порядок списка — порядок шагов; перевод шага на схему ядра — замена `Legacy(…)` на `Core(…)` на том же месте.
  ```
  стало:
  ```kotlin
   * Порядок списка — порядок шагов.
   * Перевод шага на схему ядра — замена `Legacy(…)` на вызов `create…Entry()` на том же месте.
  ```
  - в списке `provideEntries`, было:
  ```kotlin
              SetupEntry.Legacy(StandardFiles(git, pluginRoot)),
              SetupEntry.Legacy(PythonConfig(git, pluginRoot)),
              SetupEntry.Core(
                  step = SetupStep { facts ->
                      facts.getGitignore()
                          .decideGitignoreBlock()
                  },
              ),
  ```
  стало:
  ```kotlin
              createStandardFilesEntry(),
              createPythonConfigEntry(),
              createGitignoreEntry(),
  ```
  - после `readTemplate` — функции в порядке списка:
  ```kotlin
      private fun createStandardFilesEntry(): SetupEntry {
          return SetupEntry.Core(
              step = SetupStep { facts ->
                  facts.getStandardFiles()
                      .decideStandardFiles()
              },
          )
      }

      private fun createPythonConfigEntry(): SetupEntry {
          return SetupEntry.Core(
              step = SetupStep { facts ->
                  facts.getPythonConfig()
                      .decidePythonConfig()
              },
          )
      }

      private fun createGitignoreEntry(): SetupEntry {
          return SetupEntry.Core(
              step = SetupStep { facts ->
                  facts.getGitignore()
                      .decideGitignoreBlock()
              },
          )
      }
  ```
  (`pluginRoot` остаётся: его берёт `PluginSettings`.)
- [x] 4. Запустить `./gradlew :app:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит: «Шаги копий стандарта и Python в setup — по схеме ядра»

### Приёмка
- [x] Копии стандарта и конфиги Python по схеме ядра (проверено вручную пользователем): `./gradlew :app:installDist`, в репозитории-песочнице с изменённым `.editorconfig` — `task setup` печатает `[исправлено] файлы: .editorconfig: отличается от стандарта — записан, закоммитьте через задачу`, повтор — `[ok] файлы`; без `*.py` — `[ok] python`
- [x] Крайние случаи: нет папки шаблонов задач в установке — сбой с кодом 2 (спека); Python нет — файлы не читаются
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 6: ссылка `task` по схеме ядра
**Объём:** `LinkFacts` + спека и данные, `TaskProgram`, `FileFactSource`, `FileFacts`, `FileFactsSpec`, `AdapterFactSourceSpec`, `SetupModule`; ≈ 9 файлов

### Задача 14: факты ссылки `LinkFacts`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/TaskProgram.kt` — квалификатор пути программы
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/LinkFacts.kt` — факты ссылки
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/LinkFactsSpec.kt`, `LinkFactsSpecData.kt` — на Jimfs

- [x] 1. Падающий тест: не установлен, ссылки нет, ссылка на программу, обёртка, чужой файл, чужая ссылка; `PATH` без папки ссылки и с `/` в конце

  `LinkFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.setup.LinkState
  import io.github.nakulov.standards.setup.TaskLinkFacts
  import io.github.nakulov.standards.task.cli.Launch
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.createSymbolicLinkPointingTo

  const val LINK_FACTS_LINK = "/home/u/.local/bin/task"
  const val LINK_FACTS_PROGRAM = "/home/u/.local/share/engineering-standards/task/bin/task"
  const val LINK_FACTS_FOREIGN_PROGRAM = "/opt/homebrew/bin/task"
  const val LINK_FACTS_PATH = "/home/u/.local/bin:/usr/bin"
  const val LINK_FACTS_SLASH_PATH = "/usr/bin:/home/u/.local/bin/"
  const val LINK_FACTS_NO_BIN_PATH = "/usr/bin"
  const val LINK_FACTS_OLD_WRAPPER = "#!/bin/bash\n# engineering-standards task-wrapper\nexec true\n"
  const val LINK_FACTS_FOREIGN_TASK = "#!/bin/sh\necho go-task\n"

  fun makeLinkLaunch(fileSystem: FileSystem, path: String): Launch {
      return Launch(
          directory = fileSystem.getPath(ROOT),
          debug = false,
          home = fileSystem.getPath(FACTS_HOME),
          path = path,
          tempDirectory = fileSystem.getPath(FACTS_TEMP),
          pluginRoot = fileSystem.getPath(FACTS_PLUGIN_ROOT),
      )
  }

  fun makeLinkProgramPath(fileSystem: FileSystem): Path {
      return fileSystem.getPath(LINK_FACTS_PROGRAM)
  }

  // Установленный task без ссылки.
  fun makeInstalledProgram(fileSystem: FileSystem): Path {
      return makeFactsFile(
          fileSystem,
          path = LINK_FACTS_PROGRAM,
          text = "#!/bin/sh\n",
      )
  }

  fun makeProgramLink(fileSystem: FileSystem): Path {
      makeInstalledProgram(fileSystem)
      return makeLinkFolder(fileSystem)
          .createSymbolicLinkPointingTo(fileSystem.getPath(LINK_FACTS_PROGRAM))
  }

  // Обёртка bash прошлых версий setup — с меткой.
  fun makeOldWrapper(fileSystem: FileSystem): Path {
      makeInstalledProgram(fileSystem)
      return makeFactsFile(
          fileSystem,
          path = LINK_FACTS_LINK,
          text = LINK_FACTS_OLD_WRAPPER,
      )
  }

  // Чужой task (например go-task) — файл без метки.
  fun makeForeignTask(fileSystem: FileSystem): Path {
      makeInstalledProgram(fileSystem)
      return makeFactsFile(
          fileSystem,
          path = LINK_FACTS_LINK,
          text = LINK_FACTS_FOREIGN_TASK,
      )
  }

  // Чужая ссылка — на программу вне установки.
  fun makeForeignLink(fileSystem: FileSystem): Path {
      makeInstalledProgram(fileSystem)
      return makeLinkFolder(fileSystem)
          .createSymbolicLinkPointingTo(fileSystem.getPath(LINK_FACTS_FOREIGN_PROGRAM))
  }

  fun makeNotInstalledTaskLinkFacts(): TaskLinkFacts {
      return makeAdapterLinkFacts(
          link = LinkState.MISSING,
          isInstalled = false,
          isBinInPath = true,
      )
  }

  fun makeInstalledTaskLinkFacts(link: LinkState): TaskLinkFacts {
      return makeAdapterLinkFacts(
          link = link,
          isInstalled = true,
          isBinInPath = true,
      )
  }

  fun makeNoBinTaskLinkFacts(): TaskLinkFacts {
      return makeAdapterLinkFacts(
          link = LinkState.MISSING,
          isInstalled = true,
          isBinInPath = false,
      )
  }

  private fun makeAdapterLinkFacts(
      link: LinkState,
      isInstalled: Boolean,
      isBinInPath: Boolean,
  ): TaskLinkFacts {
      return TaskLinkFacts(
          linkPath = LINK_FACTS_LINK,
          program = LINK_FACTS_PROGRAM,
          link = link,
          isInstalled = isInstalled,
          isBinInPath = isBinInPath,
      )
  }

  // Путь ссылки с созданной папкой ~/.local/bin.
  private fun makeLinkFolder(fileSystem: FileSystem): Path {
      val link = fileSystem.getPath(LINK_FACTS_LINK)
      link.parent
          .createDirectories()
      return link
  }
  ```
  (`ROOT`, `FACTS_HOME`, `FACTS_TEMP`, `FACTS_PLUGIN_ROOT`, `makeFactsFile`, `makeFactsFileSystem` — из `GitFactsSpecData.kt` и `FileFactsSpecData.kt` того же пакета.)

  `LinkFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.setup.LinkState
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec

  class LinkFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeFactsFileSystem()
      val links = LinkFacts(
          launch = makeLinkLaunch(fileSystem, path = LINK_FACTS_PATH),
          program = makeLinkProgramPath(fileSystem),
      )

      shouldReturnTest(expected = makeNotInstalledTaskLinkFacts()) {
          links.getTaskLink()
      }

      given(name = "task установлен, ссылки нет") {
          makeInstalledProgram(fileSystem)
          shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.MISSING)) {
              links.getTaskLink()
          }
      }

      given(name = "ссылка на установленный task") {
          makeProgramLink(fileSystem)
          shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.TO_PROGRAM)) {
              links.getTaskLink()
          }
      }

      given(name = "обёртка прошлой версии") {
          makeOldWrapper(fileSystem)
          shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.OLD_WRAPPER)) {
              links.getTaskLink()
          }
      }

      given(name = "чужой task — файл без метки") {
          makeForeignTask(fileSystem)
          shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.FOREIGN)) {
              links.getTaskLink()
          }
      }

      given(name = "чужая ссылка") {
          makeForeignLink(fileSystem)
          shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.FOREIGN)) {
              links.getTaskLink()
          }
      }

      withGivens(
          nameFn = { case -> "PATH: ${case.arg1}" },
          case(arg1 = LINK_FACTS_NO_BIN_PATH, arg2 = makeNoBinTaskLinkFacts()),
          case(arg1 = LINK_FACTS_SLASH_PATH, arg2 = makeInstalledTaskLinkFacts(LinkState.MISSING)),
      ) { path, expected ->
          makeInstalledProgram(fileSystem)
          val pathLinks = LinkFacts(
              launch = makeLinkLaunch(fileSystem, path),
              program = makeLinkProgramPath(fileSystem),
          )
          shouldReturnTest(expected) {
              pathLinks.getTaskLink()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*LinkFactsSpec*'` — падает: `Unresolved reference: LinkFacts`
- [x] 3. Минимальный код:

  `TaskProgram.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import jakarta.inject.Qualifier

  /**
   * Установленная программа `task` — цель ссылки `~/.local/bin/task`. В графе несколько `Path`; путь собирает `:app`:
   * папку установки знает только он.
   */
  @Qualifier
  @Retention(AnnotationRetention.RUNTIME)
  annotation class TaskProgram
  ```

  `LinkFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.setup.LinkState
  import io.github.nakulov.standards.setup.TaskLinkFacts
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.cli.TaskError
  import jakarta.inject.Inject
  import java.io.IOException
  import java.nio.file.LinkOption
  import java.nio.file.Path
  import kotlin.io.path.exists
  import kotlin.io.path.isRegularFile
  import kotlin.io.path.isSymbolicLink
  import kotlin.io.path.readSymbolicLink
  import kotlin.io.path.readText

  private const val LINK = ".local/bin/task"
  private const val BIN = ".local/bin"
  private const val OLD_WRAPPER_MARKER = "# engineering-standards task-wrapper"
  private const val PATH_SEPARATOR = ':'
  private const val FOLDER_END = '/'

  /**
   * Факты ссылки `~/.local/bin/task`: что на её месте и видит ли её терминал. Отдельно от [FileFacts]: ссылка — в
   * домашней папке, а не в репозитории.
   */
  class LinkFacts
  @Inject constructor(
      private val launch: Launch,
      @TaskProgram
      private val program: Path,
  ) {

      fun getTaskLink(): TaskLinkFacts {
          val link = launch.home
              .resolve(LINK)
          return TaskLinkFacts(
              linkPath = link.toString(),
              program = program.toString(),
              link = findLinkState(link),
              isInstalled = program.isRegularFile(),
              isBinInPath = hasBinInPath(),
          )
      }

      private fun findLinkState(link: Path): LinkState {
          return when {
              !link.exists(LinkOption.NOFOLLOW_LINKS) -> LinkState.MISSING
              link.isSymbolicLink() && link.readSymbolicLink() == program -> LinkState.TO_PROGRAM
              isOldWrapper(link) -> LinkState.OLD_WRAPPER
              else -> LinkState.FOREIGN
          }
      }

      // Обёртка bash прошлых версий — обычный файл с меткой; чужой task (например go-task) метки не несёт.
      private fun isOldWrapper(link: Path): Boolean {
          if (link.isSymbolicLink() || !link.isRegularFile()) return false
          return OLD_WRAPPER_MARKER in readLink(link)
      }

      // Файл есть, но не читается — сбой, как в FileFacts: IOException мимо TaskLauncher дала бы стектрейс. Jimfs права
      // не проверяет — случай без теста.
      private fun readLink(link: Path): String {
          return try {
              link.readText()
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$link: не прочитан — проверьте права", cause = error)
          }
      }

      private fun hasBinInPath(): Boolean {
          val bin = launch.home
              .resolve(BIN)
              .toString()
          return launch.path
              .split(PATH_SEPARATOR)
              .any { entry -> entry.trimEnd(FOLDER_END) == bin }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*LinkFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`; падение порога покрытия `:adapters` (99) из-за непокрытого `catch` в `readLink` — остановиться и спросить пользователя, порог не снижать
- [x] 6. Коммит — тест и код вместе: «Факты ссылки task на машине»

### Задача 15: ссылка в порте фактов файлов
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FileFactSource.kt` — `getTaskLink()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt` — `links: LinkFacts`, `getTaskLink()`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/FileFactsSpec.kt` — мок `LinkFacts`, делегирование
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `@Provides @TaskProgram`

- [x] 1. Падающий тест: `FileFacts` и `AdapterFactSource` отдают факты ссылки

  `FileFactsSpec.kt` — было:
  ```kotlin
      val facts = FileFacts(
          repository,
          fileSystem,
          launch = makeFactsLaunch(fileSystem),
      )
  ```
  стало:
  ```kotlin
      val links = mockk<LinkFacts> {
          every { getTaskLink() } returns makeInstalledTaskLinkFacts(LinkState.TO_PROGRAM)
      }
      val facts = FileFacts(
          repository = repository,
          fileSystem = fileSystem,
          launch = makeFactsLaunch(fileSystem),
          links = links,
      )
  ```
  (импорт `io.github.nakulov.standards.setup.LinkState`) и тест в конец спеки:
  ```kotlin
      shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.TO_PROGRAM)) {
          facts.getTaskLink()
      }
  ```

  `AdapterFactSourceSpec.kt` — в блок мока `file` строка `every { getTaskLink() } returns makeNoBinTaskLinkFacts()` и тест:
  ```kotlin
      shouldReturnTest(expected = makeNoBinTaskLinkFacts()) {
          source.getTaskLink()
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference: getTaskLink`
- [x] 3. Минимальный код:

  `FileFactSource.kt` — импорт `io.github.nakulov.standards.setup.TaskLinkFacts`; KDoc интерфейса — было:
  ```kotlin
  /**
   * Факты файлов для шагов `setup`: файлы проекта и эталоны папки установки — только чтение;
   * реализация — `:adapters`.
   */
  ```
  стало:
  ```kotlin
  /**
   * Факты файлов для шагов `setup`: файлы проекта, эталоны папки установки и ссылка `task` на машине — только чтение;
   * реализация — `:adapters`.
   */
  ```
  функция после `getPythonConfig()`:
  ```kotlin
      /** Ссылка `~/.local/bin/task` на установленный task и `PATH`. */
      fun getTaskLink(): TaskLinkFacts
  ```

  `FileFacts.kt` — импорт `io.github.nakulov.standards.setup.TaskLinkFacts`; конструктор — было:
  ```kotlin
  class FileFacts
  @Inject constructor(
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
      private val launch: Launch,
  ) : FileFactSource {
  ```
  стало:
  ```kotlin
  // Ссылку собирает LinkFacts: порт файлов один, а без неё в классе уже 10 функций — порог TooManyFunctions.
  class FileFacts
  @Inject constructor(
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
      private val launch: Launch,
      private val links: LinkFacts,
  ) : FileFactSource {
  ```
  функция после `getPythonConfig()`:
  ```kotlin
      override fun getTaskLink(): TaskLinkFacts {
          return links.getTaskLink()
      }
  ```
  `SetupModule.kt` — граф собирает `FileFacts` с `LinkFacts`, ему нужен путь программы: импорты `io.github.nakulov.standards.task.fact.TaskProgram`, `io.github.nakulov.standards.task.install.TaskInstallation`; константа над объектом `private const val PROGRAM = "bin/task"`; функция после `provideSetupRunner` (путь — как в `TaskLink.kt:46-47`):
  ```kotlin
      @Provides
      @TaskProgram
      fun provideTaskProgram(launch: Launch): Path {
          return launch.home
              .resolve(TaskInstallation.DIRECTORY)
              .resolve(PROGRAM)
      }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Ссылка task в фактах файлов»

### Задача 16: шаг ссылки в списке `setup`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — строка `Legacy(TaskLink…)` в списке `provideEntries` → вызов функции шага ядра, как в задаче 13

- [x] 1. Тест: не применим — склейка графа, как в задаче 10
- [x] 2. Запуск — не применим
- [x] 3. Код: `SetupModule.kt`
  - убрать импорт `io.github.nakulov.standards.setup.TaskLink`;
  - добавить импорт `io.github.nakulov.standards.setup.decideTaskLink`;
  - в списке `provideEntries`, было:
  ```kotlin
              SetupEntry.Legacy(TaskLink(home = launch.home, path = launch.path)),
  ```
  стало:
  ```kotlin
              createTaskLinkEntry(),
  ```
  - в конец объекта, после `createGitignoreEntry`:
  ```kotlin
      private fun createTaskLinkEntry(): SetupEntry {
          return SetupEntry.Core(
              step = SetupStep { facts ->
                  facts.getTaskLink()
                      .decideTaskLink()
              },
          )
      }
  ```
- [x] 4. Запустить `./gradlew :app:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит: «Шаг ссылки task в setup — по схеме ядра»

### Приёмка
- [x] Ссылка `task` по схеме ядра (✋ вручную: проверено пользователем): `./gradlew :app:installDist`, `task setup --check` без ссылки `~/.local/bin/task` — `[отклонение] машина: <home>/.local/bin/task: ссылки нет — поставлю ссылку`, код 1; `task setup` — `[исправлено] … ссылка поставлена — …`, повтор — `[ok] машина`
- [x] Крайние случаи: чужой `task` — заметка, не трогается (спеки `LinkFactsSpec`, `TaskLinkFactsSpec`)
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 7: старые шаги `.gitignore` и ссылки удалены
**Объём:** `GitignoreBlock`, `TaskLink` + спеки и данные, `SetupSpecData`, бейзлайны detekt; ≈ 9 файлов

### Задача 17: удалить `GitignoreBlock` и `TaskLink`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreBlock.kt`, `TaskLink.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/GitignoreBlockSpec.kt`, `GitignoreBlockSpecData.kt`, `TaskLinkSpec.kt`, `TaskLinkSpecData.kt`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt` — сюда переезжает `makeProjectRoot` из `GitignoreBlockSpecData.kt`: её берут `PluginSettingsSpec`, `plugin/FindRuffOutput.kt`, `plugin/FindPytestFailure.kt` и старые спеки Python до PR 8
- Изменить: `scripts/detekt-baseline-main.xml:79`, `scripts/detekt-baseline-test.xml` — записи удалённых файлов

- [x] 1. Тест: не применим — удаление кода, который `SetupModule` больше не зовёт (задачи 10, 16), и перенос функции данных без изменения поведения; проверка — сборка и `grep`
- [x] 2. Запустить `grep -rnwE 'GitignoreBlock|TaskLink' scripts/src/main scripts/app/src` — строки только в `scripts/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreBlock.kt` и `TaskLink.kt`: старые шаги больше никто не зовёт (`-w` не ловит `decideGitignoreBlock`, `getTaskLink`, `TaskLinkFacts`)
- [x] 3. Код:
  - удалить 6 файлов (`git rm`);
  - в `SetupSpecData.kt` — импорты `java.io.File`, `java.nio.file.Files`; комментарий — было:
  ```kotlin
  // Общие данные спек старых шагов setup: режимы и строку сбоя берут их спеки (PythonConfigSpec, StandardCopiesSpec и
  // другие); своей спеки у Setup больше нет.
  ```
  стало:
  ```kotlin
  // Общие данные спек старых шагов setup и проверок плагина: режимы, папку проекта и строку сбоя берут их спеки
  // (LabelsSpec, PluginSettingsSpec, FindRuffOutput и другие); своей спеки у Setup больше нет.
  ```
  и в конец файла — `makeProjectRoot` из `GitignoreBlockSpecData.kt`; литералы — с именами параметров Java (KT-FUN-4), цепочка — по строкам (KT-FMT-2), чтобы перенос не добавил находок вместо удалённых записей бейзлайна:
  ```kotlin
  /** Пустая папка проекта в `build/` модуля. */
  fun makeProjectRoot(): File {
      val base = File(System.getProperty(/* key = */ "task.cache"), /* child = */ "setup")
      base.mkdirs()
      return Files.createTempDirectory(/* dir = */ base.toPath(), /* prefix = */ "project")
          .toFile()
  }
  ```
  - из `scripts/detekt-baseline-main.xml` убрать строку
  ```xml
      <ID>NamedLiteralArgument:GitignoreBlock.kt:GitignoreBlock$""</ID>
  ```
  - из `scripts/detekt-baseline-test.xml` — строки
  ```xml
      <ID>FunctionOnlyReturningConstant:GitignoreBlockSpecData.kt:fun makeBlock: String</ID>
      <ID>FunctionOnlyReturningConstant:GitignoreBlockSpecData.kt:fun makeBlockOnly: String</ID>
      <ID>FunctionOnlyReturningConstant:GitignoreBlockSpecData.kt:fun makeProjectLines: String</ID>
      <ID>FunctionSignature:GitignoreBlockSpecData.kt:fun makeGitignoreFinding: Finding</ID>
      <ID>FunctionSignature:GitignoreBlockSpecData.kt:fun writeGitignore</ID>
      <ID>NamedLiteralArgument:GitignoreBlockSpecData.kt:".gitignore"</ID>
      <ID>NamedLiteralArgument:GitignoreBlockSpecData.kt:"setup"</ID>
      <ID>NamedLiteralArgument:GitignoreBlockSpecData.kt:"task.cache"</ID>
      <ID>SpecDataContent:GitignoreBlockSpecData.kt:fun readGitignore: String</ID>
      <ID>SpecDataContent:GitignoreBlockSpecData.kt:fun writeGitignore</ID>
      <ID>StubsInMockBlock:GitignoreBlockSpec.kt:GitignoreBlockSpec$every { git.root() }</ID>
  ```
- [x] 4. Запустить `./gradlew :scripts:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew build` — `BUILD SUCCESSFUL`; падение `SpecDataContent` или `NamedLiteralArgument` в `SetupSpecData.kt` — перенос добавил находку, исправить код функции, бейзлайн не пополнять
- [x] 6. Коммит: «Удалены старые шаги .gitignore и ссылки task»

### Приёмка
- [x] Старых шагов `.gitignore` и ссылки нет, бейзлайн уменьшился на 12 записей; `PluginSettingsSpec`, `FindRuffOutput`, `FindPytestFailure` собираются
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 8: старый шаг Python удалён
**Объём:** `PythonConfig` + спека и данные; ≈ 3 файла

### Задача 18: удалить `PythonConfig`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/PythonConfig.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/PythonConfigSpec.kt`, `PythonConfigSpecData.kt`

- [x] 1. Тест: не применим — удаление кода, который `SetupModule` больше не зовёт (задача 13); проверка — сборка и `grep`
- [x] 2. Запустить `grep -rnwE 'PythonConfig|EXTEND_LINE' scripts/src scripts/app/src` — строки только в удаляемых `PythonConfig.kt`, `PythonConfigSpec.kt`, `PythonConfigSpecData.kt` (`PythonConfigFacts.EXTEND_LINE` в `HasRuffSeedExtend.kt` `-w` не ловит: слово — `PythonConfigFacts`)
- [x] 3. Код: удалить 3 файла (`git rm`)
- [x] 4. Запустить `./gradlew :scripts:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew build` — `BUILD SUCCESSFUL`
- [x] 6. Коммит: «Удалён старый шаг конфигов Python»

### Приёмка
- [x] Старого шага Python нет
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 9: старый шаг копий стандарта удалён
**Объём:** `StandardFiles`, `StandardCopies` + спеки и данные, `WriteProjectFile`, бейзлайн detekt; ≈ 8 файлов

### Задача 19: удалить `StandardFiles` и `StandardCopies`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/StandardFiles.kt`, `StandardCopies.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/StandardFilesSpec.kt`, `StandardFilesSpecData.kt`, `StandardCopiesSpec.kt`, `StandardCopiesSpecData.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/WriteProjectFile.kt` — `writeProjectFile` из `StandardFilesSpecData.kt`: её берут `plugin/FindRuffOutput.kt` и `plugin/FindPytestFailure.kt`; пакет тот же — их импорты не меняются
- Изменить: `scripts/detekt-baseline-test.xml` — записи `StandardFilesSpec*`

- [x] 1. Тест: не применим — удаление кода, который `SetupModule` больше не зовёт (задача 13), и перенос помощника без изменения поведения; проверка — сборка и `grep`
- [x] 2. Запустить `grep -rnwE 'StandardFiles|StandardCopies|readProjectFiles|makePluginRoot' scripts/src scripts/app/src` — строки только в 6 удаляемых файлах
- [x] 3. Код:
  - удалить 6 файлов (`git rm`);
  - создать `WriteProjectFile.kt` — тело из `StandardFilesSpecData.kt`, цепочка — по строкам (KT-FMT-2):
  ```kotlin
  package io.github.nakulov.standards.setup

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
  - из `scripts/detekt-baseline-test.xml` убрать строки
  ```xml
      <ID>SpecDataContent:StandardFilesSpecData.kt:fun readProjectFiles: Map&lt;String, String&gt;</ID>
      <ID>SpecDataContent:StandardFilesSpecData.kt:fun writeProjectFile</ID>
      <ID>StubsInMockBlock:StandardFilesSpec.kt:StandardFilesSpec$every { git.root() }</ID>
  ```
- [x] 4. Запустить `./gradlew :scripts:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew build` — `BUILD SUCCESSFUL`
- [x] 6. Коммит: «Удалён старый шаг копий стандарта»

### Приёмка
- [x] Старых файловых шагов и `StandardCopies` нет; `FindRuffOutput`, `FindPytestFailure` собираются; `grep -rn 'Legacy(' scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — только `PluginSettings`, `InitialBranch`, `RepositorySettings`, `Rulesets`, `Labels`, `BoardSetup`
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Последний блок, критерии цели из «Обзора» — последний пункт (`task setup`) ✋ вручную: проверяет человек (раздел «После завершения»):
  - спеки `decide…` четырёх шагов зелёные, без моков — `FileCopySpec`, `StandardFilesFactsSpec`, `GitignoreFactsSpec`, `PythonConfigFactsSpec`, `TaskLinkFactsSpec`;
  - спека `FileActionHandler` на Jimfs зелёная;
  - старые файлы четырёх шагов и их спеки удалены;
  - `task setup` без блока `.gitignore` — `[исправлено]`, повтор — `[ok]` (раздел «После завершения»).

## Открыто
- Нет.
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка: `./gradlew :app:installDist`; в репозитории-песочнице, настроенном `task setup`, убрать блок `# >>> engineering-standards … # <<< engineering-standards` из `.gitignore` → `task setup` печатает `[исправлено] файлы: .gitignore: нет общего блока — записан, закоммитьте через задачу`, код 0 → повторный `task setup` — `[ok] файлы`, строки `.gitignore` нет; `task setup --check` в настроенном репозитории — тот же вывод, что до задачи, кроме подробностей `[ok]` (`[ok] файлы`, `[ok] python`).
