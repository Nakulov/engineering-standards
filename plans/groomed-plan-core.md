# Команды groomed и plan по схеме ядра

**Цель:** перевести `task groomed` и `task plan` с ручного разбора и моков `Issues`/`Board`/`Git` на схему ядра: Clikt-разбор → `collect…Facts` → `decide…` → `runDecision`.
**Архитектура:** решение и сбор фактов — в `:core/task/<команда>/` (функции-расширения запроса и фактов, как `decide…` шагов `setup`), Clikt-команда в `:app` только разбирает аргументы в запрос и вызывает `runDecision`. Нужные факты — методы портов своих областей, новые действия — типы sealed-интерфейсов своих областей с ветками в обработчиках. Старые команды, `Grooming` и их спеки удаляются, записи уходят из бейзлайнов `:scripts`.
**Стек:** Kotlin, Clikt 5 (`clikt-core`), Dagger 2, Kotest + KotestKit 2.2.0, MockK, Jimfs, detekt, Kover.

---

## Ограничения
- Не трогать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PlanArchive.kt` — архив плана относится к `task pr`.
- Не трогать: команду `pr` и `LegacyCommand` — удаление обёртки и старого разбора — подзадача «Команды stage и update по схеме ядра» (тело #205, «Не входит в задачу»).
- Бейзлайны detekt (`scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`) только уменьшаются; порог покрытия `:core` — 100, не снижается.
- `@Suppress` — нет: согласия на подавление нет; находку detekt исправлять в коде, не получается — остановиться и спросить.
- PR — не больше 10 файлов; удалённые файлы и правки, которые только убирают строки (бейзлайны, регистрация старой команды), не считаются.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: `task groomed <N>` и `task plan <N> <slug> [--long] --issue-parts <файл>` — Clikt-команды над решениями ядра `decideGroomed`/`decidePlan`; для `plan` — факты «тело задачи» и «текст файла», действия `GitAction.SavePlan`, `GitHubAction.EditIssueBody`, `FileAction.DeleteFile`; `IssueParts` — в `:core`.
- Какую проблему решает, что даёт: логика обеих команд проверяется в ядре без моков `Issues`/`Board`/`Git`, разбор аргументов — Clikt (код 2), файлы команд уходят из бейзлайнов `:scripts`.
- Как встраивается: Clikt-команды заменяют обёртки `LegacyCommand` в наборе `@IntoSet` (`CliModule`); строки `groomed` и `plan` уходят из `LEGACY_USAGES`; рабочий граф — `TaskComponent.createWorkspace(WorkspaceModule(directory))`, как у `SetupCommand`.
- Критерии цели:
  - тест набора команд против `task --help` (`TaskComponentSpec`) зелёный: `./gradlew :app:test --tests '*TaskComponentSpec*'`;
  - в бейзлайнах `:scripts` нет записей файлов `groomed` и `plan`: `grep -c -E 'GroomedCommand|PlanCommand|Grooming|IssueParts' scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `0` у обоих;
  - `GroomedCommand.kt`, `PlanCommand.kt`, `Grooming.kt` в `:scripts` и их спеки удалены;
  - `./gradlew check` зелёный;
  - вручную: `task groomed` и `task plan` на тестовой задаче: переход Backlog → Groomed, план в ветке задачи.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/GroomedCommand.kt`, `PlanCommand.kt`, `Grooming.kt` — нынешние команды и общее правило статуса;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/IssueParts.kt` — части плана в теле задачи, нужна только `PlanCommand`;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/SetupCommand.kt`, `RunDecision.kt` — образец Clikt-команды и общая оболочка решения;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt`, `LegacyCliModule.kt`, `FlowCommandModule.kt` — регистрация команд;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycle.kt:63` — `decideOnGroomed`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/` — `FactSource`, `TaskFacts`, `BranchFacts`, `Sync`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/` — обработчики областей;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/` — `GitWorktrees.addWorktree/removeWorktree/head`, `GitCommits.hasChanges/commitAll`, `GitRemote.pushHead`, `GitBranches.moveBranch`;
  - `docs/commands/groomed.md`, `docs/commands/plan.md` — описание команд для пользователя.
- Паттерны:
  - решение — расширение фактов в файле фактов: `GitignoreFacts.decideGitignoreBlock()` (`scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreFacts.kt`), спека — `withGivens` + `shouldReturnTest`;
  - Clikt-команда: `SetupCommand` — `requireObject()` папки, `component.createWorkspace(WorkspaceModule(directory))`; спека — `command.context { obj = … }`, `command.parse(args)`, моки `TaskComponent`/`WorkspaceComponent`;
  - новый тип действия: `GitAction.PushBranch` + ветка в `GitActionHandler` + случаи в `GitActionSpec` и `GitActionHandlerSpec`.
- Зависимости: новых библиотек и модулей нет — `ARCHITECTURE.md` не меняется.

## Структура файлов
Отвечает за решение `groomed`:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/groomed/GroomedFacts.kt` — факты и решение; вход: `GroomedFacts.decideGroomed(): Decision`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/groomed/GroomedRequest.kt` — запрос и сбор фактов; вход: `GroomedRequest.collectGroomedFacts(source: FactSource): GroomedFacts`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/groomed/GroomedFactsSpec.kt`, `GroomedFactsSpecData.kt`, `GroomedRequestSpec.kt` — решение и сбор

Отвечает за команду `groomed`:
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/GroomedCommand.kt` — разбор `<N>` и вызов `runDecision`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/GroomedCommandSpec.kt`, `GroomedCommandSpecData.kt` — разбор
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt:24` — `provideGroomed` в `@IntoSet`
- Изменить: `scripts/app/build.gradle.kts:84` — `testImplementation(libs.jimfs)`: папка `-C` в спеках команд — путь Jimfs, не временная папка на диске (KT-TEST-6)
- Изменить (только удаление): `LegacyCliModule.kt:18` — строка `groomed`; `FlowCommandModule.kt:30-35` — `provideGroomed`; `WorkspaceComponentSpec.kt:39`, `WorkspaceComponentSpecData.kt:11,40` — `GROOMED_COMMAND`; бейзлайны
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/GroomedCommand.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/GroomedCommandSpec.kt`

Отвечает за тело задачи с частями плана:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/plan/IssueParts.kt` — перенос из `:scripts`, по банку; вход: `IssueParts.merge(body, parts, planLine): String`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/plan/IssuePartsSpec.kt`, `IssuePartsSpecData.kt` — перенос, данные — константы
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/IssueParts.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/github/IssuePartsSpec.kt`, `IssuePartsSpecData.kt`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PlanCommand.kt:9`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PlanCommandSpec.kt:11` — импорт `IssueParts` из ядра

Отвечает за факт тела задачи:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitHubFactSource.kt:8` — `getIssueBody(number: Int): String` после `getTask`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:44` — реализация через `Issues.body` после `getTask`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitHubFactsSpec.kt`, `GitHubFactsSpecData.kt`, `AdapterFactSourceSpec.kt` — случаи

Отвечает за факт текста файла:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FileFactSource.kt:24` — `findFileText(path: String): String?` после `getTaskLink`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt:102` — реализация на готовом `readOrNull`; комментарий о пороге `TooManyFunctions` (строка 54)
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/SettingsFacts.kt:28` — KDoc: в `FileFacts` теперь 11 функций
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/FileFactsSpec.kt`, `FileFactsSpecData.kt`, `AdapterFactSourceSpec.kt` — случаи

Отвечает за действие «тело задачи»:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt` — `EditIssueBody`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:31` — ветка
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt`; `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt`

Отвечает за действие «план в ветку»:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitAction.kt` — `SavePlan`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitActionHandler.kt` — ветка и сохранение через временную копию
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitActionSpec.kt`, `GitActionSpecData.kt`; `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt`

Отвечает за действие «удалить файл»:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt` — `DeleteFile`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt:31` — ветка
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpec.kt`, `FileActionSpecData.kt`; `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpec.kt`, `FileActionHandlerSpecData.kt`

Отвечает за решение и команду `plan`:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/plan/PlanFacts.kt` — факты и решение; вход: `PlanFacts.decidePlan(request: PlanRequest): Decision`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/plan/PlanRequest.kt` — запрос и сбор; вход: `PlanRequest.collectPlanFacts(source: FactSource): PlanFacts`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/plan/PlanFactsSpec.kt`, `PlanFactsSpecData.kt`, `PlanRequestSpec.kt`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/PlanCommand.kt`; `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/PlanCommandSpec.kt`, `PlanCommandSpecData.kt`
- Изменить: `CliModule.kt` — `providePlan`; только удаление: `LegacyCliModule.kt`, `FlowCommandModule.kt`, `WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt`, бейзлайны
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PlanCommand.kt`, `Grooming.kt`; `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PlanCommandSpec.kt`, `PlanCommandSpecData.kt`, `GroomingSpec.kt`

Отвечает за описание команд и порог покрытия `:app`:
- Изменить: `docs/commands/groomed.md:11` — ошибка разбора аргументов
- Изменить: `docs/commands/plan.md` — вывод, порядок проверок, отказы, коды
- Изменить: `scripts/app/build.gradle.kts:98` — `coverageMinBound` по замеру после перевода команд
- Изменить: `scripts/ARCHITECTURE.md:36` — порог `:app` в правилах

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга (#205, решения 1–6; #164, пп. 3, 5) — форма А: ядро в `:core/task/<команда>/`, Clikt-команда в `:app` заменяет обёртку `LegacyCommand` в `@IntoSet`. Подходы: из груминга — форма А.
- Решения:
  - `collect…`/`decide…` — расширения запроса и фактов в их файлах (`request.collectGroomedFacts(source)`, `facts.decideGroomed()`), а не `collectGroomedFacts(source, request)` и `decideGroomed(request, facts)` — **изменено при плане**: так устроены решения `setup` (`GitignoreFacts.decideGitignoreBlock()`), KT-NAME-3 разрешает расширения класса в его файле, и блок `groomed` укладывается в 10 файлов; строка «изменено при плане» — в разделе «Решение» задачи #205 через файл частей;
  - `decideGroomed()` без запроса: номер задачи — в фактах;
  - `PlanRequest.collectPlanFacts` читает все факты без ветвлений — порядок отказов решает `decidePlan`; цена — при отсутствии плана всё равно идут два вызова `gh` (задача, тело) и `git fetch` в `getBranch`;
  - `Sync.AHEAD` — отказ «локальная <ветка> впереди origin/<ветка> — отправьте её: git push» (решение пользователя на плане): перевод локальной ветки на коммит плана стёр бы её коммиты;
  - `IssueParts` переезжает в `:core/task/plan` с отказом через `TaskError.Refusal`; `decidePlan` переводит его в `Decision.Refused` — логика разбора частей не переписывается;
  - факт текста файла — метод `findFileText` порта `FileFactSource` в `FileFacts` на готовом `readOrNull` (решение пользователя на плане): без дублирования чтения; отдельный адаптер дал бы `AdapterFactSource` седьмой параметр, а порог detekt `LongParameterList` для конструктора — 6 (`allowedConstructorParameters` конфига по умолчанию detekt 2.0.0-alpha.6). В `FileFacts` станет 11 функций при `allowedFunctionsPerClass: 11`; комментарий `FileFacts.kt:54` называл порогом 10 — задача 6 запускает detekt до тестов;
  - `SavePlan.report()` — одна строка «plans/<slug>.md → <ветка>»: исполнитель не печатает (#228), «план не изменился — коммита нет» не выводится — **изменено при плане**;
  - `FileAction.DeleteFile` — не удаляющее (`isDestructive = false`): копия плана уже в ветке задачи; флаг нужен только режимам `setup`;
  - временная копия не удалилась — сбой с подсказкой «удалите: git worktree remove --force <копия>», следующие действия не выполняются: повтор `task plan` на месте копии упал бы непонятно; после сбоя коммита или push сбой удаления не прячет причину — уходит в `suppressed` исходного сбоя;
  - порог покрытия `:app` (45) поднимается по замеру после перевода обеих команд — блоком документов (KT-TEST-7, `ARCHITECTURE.md:35-36`): одной правкой, а не после каждой команды.
- Как вписывается в систему: `TaskCommand` получает команды из `Set<CoreCliktCommand>`; `runDecision` печатает отказ (код 1), заметки, затем `report()` каждого выполненного действия; сбой адаптера — код 2 через `TaskLauncher`.
- Обратная совместимость: нужна для пользователя команд — имена, аргументы и справка те же (`TASK_HELP` не меняется); меняются коды и тексты:
  - неверные аргументы — ошибка Clikt (код 2) вместо «использование: …» (тело #205, «Пример»);
  - `plan`: нет плана, заголовка или файла частей — отказ (код 1) вместо сбоя (код 2);
  - `plan`: заметка «#N уже в «<статус>»» печатается до действий; сбой правки тела или статуса — текст адаптера без «план сохранён, …»; «не на доске» — до сохранения плана;
  - `plan`: порядок проверок — файлы, задача, ветка, затем части в теле (прежде части — до `git fetch` и веток); `git fetch` и `gh` идут и тогда, когда плана нет;
  - `plan`: временная копия не удалилась — сбой (код 2) вместо строки-предупреждения, тело, локальный план и карточка не меняются до повтора.
- Запасной: нет — подход утверждён на груминге.
- Отклонено:
  - «план не изменился» через факт содержимого ветки (`git show origin/<ветка>:plans/<slug>.md`) — ещё порт и ≈ 4 файла ради одной строки вывода;
  - `IssueParts` с результатом вместо исключения — переписывание проверенной логики без пользы для поведения;
  - отдельный адаптер текста файла `TextFileFacts` — седьмой параметр `AdapterFactSource`, порог `LongParameterList`;
  - чтение текста в `SettingsFacts` — класс настроек плагина читал бы любые файлы, чтение повторяло бы `FileFacts.readOrNull`;
  - тихий пропуск сбоя удаления копии — detekt `SwallowedException`, а повтор `task plan` упал бы на месте копии;
  - обобщённый `TaskCommand<R, F>`, сбор фактов в Clikt-команде, сквозная спека через подменённый граф — груминг #164, «Отклонено».

## Технические детали
- Структуры данных и изменения:
  - `GroomedRequest(issue: Int)`, `GroomedFacts(task: TaskFacts)`;
  - `PlanRequest(branch: BranchName, partsPath: String)` + свойство `planPath = "plans/<slug>.md"`; `PlanFacts(task, body, branch, plan: String? = null, parts: String? = null)`;
  - `GitHubFactSource.getIssueBody(number: Int): String`; `FileFactSource.findFileText(path: String): String?` — относительный путь от корня репозитория, абсолютный — как есть;
  - `GitAction.SavePlan(branch, slug, base, message, isMovingLocal)`, `GitHubAction.EditIssueBody(issue, body)`, `FileAction.DeleteFile(path)`.
- Параметры и форматы: `--issue-parts` — от папки `-C` (`directory.resolve(parts)`); база копии — `origin/<ветка>`, если ветка в `origin`, иначе `origin/dev`; копия — `<commonDir>/task-plan/<slug>`; сообщение коммита — «Добавить план: <название>» / «Обновить план: <название>».
- Поток обработки `plan`: Clikt → `PlanRequest` → `collectPlanFacts` (план, части, задача, тело, ветка) → `decidePlan`: отказы файлов → задачи → ветки → частей; иначе `SavePlan`, `EditIssueBody`, `DeleteFile` + действия и заметки `TaskLifecycle.decideOnGroomed` → `runDecision`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: команда groomed работает по схеме ядра
  - [x] Задача 1: решение `groomed` в ядре
  - [ ] Задача 2: сбор фактов `groomed`
  - [ ] Задача 3: Clikt-команда `groomed` вместо обёртки
  - [ ] Приёмка
- PR 2: ядро собирает тело задачи с частями плана
  - [ ] Задача 4: `IssueParts` в ядре
  - [ ] Задача 5: факт тела задачи
  - [ ] Приёмка
- PR 3: решение читает текст файла как факт
  - [ ] Задача 6: факт текста файла
  - [ ] Приёмка
- PR 4: исполнитель записывает тело задачи
  - [ ] Задача 7: действие `EditIssueBody`
  - [ ] Приёмка
- PR 5: исполнитель сохраняет план в ветку задачи
  - [ ] Задача 8: действие `SavePlan`
  - [ ] Приёмка
- PR 6: исполнитель удаляет файл репозитория
  - [ ] Задача 9: действие `DeleteFile`
  - [ ] Приёмка
- PR 7: команда plan работает по схеме ядра
  - [ ] Задача 10: решение `plan` в ядре
  - [ ] Задача 11: сбор фактов `plan`
  - [ ] Задача 12: Clikt-команда `plan` вместо обёртки, `Grooming` удалён
  - [ ] Приёмка
- PR 8: документы описывают команды после перевода
  - [ ] Задача 13: документы `groomed` и `plan`
  - [ ] Задача 14: порог покрытия `:app` по замеру
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task groomed` и `task plan` на тестовой задаче (раздел «После завершения»);
- тело задачи #205 — критерии готовности отмечены.

## PR 1: команда groomed работает по схеме ядра
**Объём:** `scripts/core/.../task/groomed/` — решение и сбор; `scripts/app/.../cli/GroomedCommand*` — разбор; `CliModule.kt`; `scripts/app/build.gradle.kts` — Jimfs в тестах; 10 файлов (удаления не считаются; документ — в PR 8)

### Задача 1: решение `groomed` в ядре
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/groomed/GroomedFacts.kt` — факты и решение
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/groomed/GroomedFactsSpec.kt` — отказы и переход
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/groomed/GroomedFactsSpecData.kt` — данные

- [x] 1. Падающий тест: закрыта, эпик, Backlog → Groomed, уже в Groomed
  ```kotlin
  // GroomedFactsSpecData.kt
  package io.github.nakulov.standards.task.groomed

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.lifecycle.Status

  const val GROOMED_ISSUE = 205
  const val GROOMED_CLOSED_TEXT = "#205 закрыта"
  const val GROOMED_EPIC_TEXT = "#205 — эпик: в Groomed переводятся его подзадачи"
  const val GROOMED_ALREADY_TEXT = "#205 уже в «Groomed»"

  fun makeBacklogGroomedTask(): TaskFacts {
      return makeGroomedTask(
          isOpen = true,
          isEpic = false,
          status = Status.BACKLOG,
      )
  }

  fun makeBacklogGroomedFacts(): GroomedFacts {
      return GroomedFacts(task = makeBacklogGroomedTask())
  }

  fun makeAlreadyGroomedFacts(): GroomedFacts {
      val task = makeGroomedTask(
          isOpen = true,
          isEpic = false,
          status = Status.GROOMED,
      )
      return GroomedFacts(task = task)
  }

  fun makeClosedGroomedFacts(): GroomedFacts {
      val task = makeGroomedTask(
          isOpen = false,
          isEpic = false,
          status = Status.BACKLOG,
      )
      return GroomedFacts(task = task)
  }

  fun makeEpicGroomedFacts(): GroomedFacts {
      val task = makeGroomedTask(
          isOpen = true,
          isEpic = true,
          status = Status.BACKLOG,
      )
      return GroomedFacts(task = task)
  }

  fun makeGroomedRefusal(text: String): Decision {
      return Decision.Refused(text = text)
  }

  fun makeGroomedMove(): Decision {
      val move = GitHubAction.MoveCard(issue = GROOMED_ISSUE, status = Status.GROOMED)
      return Decision.Proceed(actions = listOf(element = move))
  }

  fun makeAlreadyGroomedNote(): Decision {
      return Decision.Proceed(actions = emptyList(), notes = listOf(element = GROOMED_ALREADY_TEXT))
  }

  private fun makeGroomedTask(
      isOpen: Boolean,
      isEpic: Boolean,
      status: Status,
  ): TaskFacts {
      return TaskFacts(
          number = GROOMED_ISSUE,
          isOpen = isOpen,
          isEpic = isEpic,
          openBlockers = emptyList(),
          status = status,
      )
  }
  ```
  ```kotlin
  // GroomedFactsSpec.kt
  package io.github.nakulov.standards.task.groomed

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class GroomedFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "задача: ${case.arg1}" },
          case(
              arg1 = "закрыта",
              arg2 = makeClosedGroomedFacts(),
              arg3 = makeGroomedRefusal(GROOMED_CLOSED_TEXT),
          ),
          case(
              arg1 = "эпик",
              arg2 = makeEpicGroomedFacts(),
              arg3 = makeGroomedRefusal(GROOMED_EPIC_TEXT),
          ),
          case(
              arg1 = "в Backlog",
              arg2 = makeBacklogGroomedFacts(),
              arg3 = makeGroomedMove(),
          ),
          case(
              arg1 = "уже в Groomed",
              arg2 = makeAlreadyGroomedFacts(),
              arg3 = makeAlreadyGroomedNote(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideGroomed()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GroomedFactsSpec*'` — падает: `Unresolved reference: GroomedFacts`
- [x] 3. Минимальный код: факты и решение
  ```kotlin
  // GroomedFacts.kt
  package io.github.nakulov.standards.task.groomed

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.lifecycle.TaskLifecycle

  /** Факты `task groomed`: [task] — задача и её статус на доске. */
  data class GroomedFacts(
      val task: TaskFacts,
  )

  /**
   * Груминг закончен: закрытая задача и эпик — отказ; иначе переход по таблице [TaskLifecycle] — из Backlog в Groomed,
   * другой статус остаётся с заметкой.
   */
  fun GroomedFacts.decideGroomed(): Decision {
      if (!task.isOpen) return Decision.Refused(text = "#${task.number} закрыта")
      if (task.isEpic) return Decision.Refused(text = "#${task.number} — эпик: в Groomed переводятся его подзадачи")
      return TaskLifecycle.decideOnGroomed(task.number, task.status)
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*GroomedFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 2: сбор фактов `groomed`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/groomed/GroomedRequest.kt` — запрос и сбор
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/groomed/GroomedRequestSpec.kt` — порядок чтения; данные — из `GroomedFactsSpecData.kt` (тот же пакет, как `AdapterFactSourceSpec` берёт данные соседних спек)

- [ ] 1. Падающий тест: сбор читает задачу
  ```kotlin
  // GroomedRequestSpec.kt
  package io.github.nakulov.standards.task.groomed

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GroomedRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { getTask(GROOMED_ISSUE) } returns makeBacklogGroomedTask()
      }

      given(name = "задача #205") {
          `when` {
              val facts = GroomedRequest(issue = GROOMED_ISSUE).collectGroomedFacts(source)
              then {
                  facts shouldBe makeBacklogGroomedFacts()
                  verifySequence { source.getTask(GROOMED_ISSUE) }
              }
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*GroomedRequestSpec*'` — падает: `Unresolved reference: GroomedRequest`
- [ ] 3. Минимальный код:
  ```kotlin
  // GroomedRequest.kt
  package io.github.nakulov.standards.task.groomed

  import io.github.nakulov.standards.fact.FactSource

  /** Аргументы `task groomed <N>`: задача [issue]. */
  data class GroomedRequest(
      val issue: Int,
  )

  /** Факты решения [decideGroomed]: задача со статусом на доске. */
  fun GroomedRequest.collectGroomedFacts(source: FactSource): GroomedFacts {
      return GroomedFacts(task = source.getTask(issue))
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*GroomedRequestSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог покрытия 100)
- [ ] 6. Коммит — тест и код вместе

### Задача 3: Clikt-команда `groomed` вместо обёртки
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/GroomedCommand.kt` — разбор `<N>`, `runDecision`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/GroomedCommandSpec.kt`, `GroomedCommandSpecData.kt` — разбор: номер → запрос, неверный → `UsageError` (код 2)
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt:24` — `provideGroomed`
- Изменить: `scripts/app/build.gradle.kts` — `testImplementation(libs.jimfs)` после `testImplementation(libs.kotestkit)`: папка `-C` спеки — путь Jimfs; `makeWorkDirectory()` (`LegacyCommandSpecData.kt`) создаёт настоящую временную папку — образец нарушает KT-TEST-6, пишем по банку
- Изменить (удаление): `LegacyCliModule.kt:18`, `FlowCommandModule.kt:12,30-35`, `WorkspaceComponentSpec.kt:39`, `WorkspaceComponentSpecData.kt:11,40`, `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/GroomedCommand.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/GroomedCommandSpec.kt`

- [ ] 1. Падающий тест: номер задачи доходит до факта задачи; без номера, не число, лишний аргумент — `UsageError`
  ```kotlin
  // GroomedCommandSpecData.kt
  package io.github.nakulov.standards.task.cli

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.lifecycle.Status
  import java.nio.file.Path

  const val COMMAND_DIRECTORY = "/work"
  const val GROOMED_COMMAND_ISSUE = 205
  const val GROOMED_COMMAND_NOTE = "#205 уже в «Groomed»"

  // Папка -C команд groomed и plan: путь Jimfs — команда только передаёт его в граф и разрешает от него пути.
  fun makeCommandDirectory(): Path {
      return Jimfs.newFileSystem(Configuration.unix())
          .getPath(COMMAND_DIRECTORY)
  }

  fun makeGroomedArgs(): List<String> {
      return listOf(element = "205")
  }

  fun makeNoGroomedArgs(): List<String> {
      return emptyList()
  }

  fun makeWordGroomedArgs(): List<String> {
      return listOf(element = "abc")
  }

  fun makeExtraGroomedArgs(): List<String> {
      return listOf("205", "206")
  }

  // Задача уже в Groomed: решение — заметка без действий, исполнитель не нужен.
  fun makeGroomedCommandTask(): TaskFacts {
      return TaskFacts(
          number = GROOMED_COMMAND_ISSUE,
          isOpen = true,
          isEpic = false,
          openBlockers = emptyList(),
          status = Status.GROOMED,
      )
  }
  ```
  ```kotlin
  // GroomedCommandSpec.kt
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
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GroomedCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      val source = mockk<FactSource> {
          every { getTask(GROOMED_COMMAND_ISSUE) } returns makeGroomedCommandTask()
      }
      val executor = mockk<ActionExecutor>()
      val console = mockk<Console> {
          justRun { line(GROOMED_COMMAND_NOTE) }
      }
      val workspace = mockk<WorkspaceComponent> {
          every { getFactSource() } returns source
          every { getActionExecutor() } returns executor
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val command = GroomedCommand(component, console)
      command.context { obj = directory }

      given(name = "номер задачи") {
          `when` {
              command.parse(makeGroomedArgs())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getTask(GROOMED_COMMAND_ISSUE)
                      workspace.getActionExecutor()
                      console.line(GROOMED_COMMAND_NOTE)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы groomed: ${case.arg1}" },
          case(arg1 = makeNoGroomedArgs()),
          case(arg1 = makeWordGroomedArgs()),
          case(arg1 = makeExtraGroomedArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :app:test --tests '*GroomedCommandSpec*'` — падает: `Unresolved reference: GroomedCommand`
- [ ] 3. Минимальный код: команда, регистрация, удаление обёртки и старой команды
  ```kotlin
  // GroomedCommand.kt
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.arguments.argument
  import com.github.ajalt.clikt.parameters.types.int
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.groomed.GroomedRequest
  import io.github.nakulov.standards.task.groomed.collectGroomedFacts
  import io.github.nakulov.standards.task.groomed.decideGroomed
  import java.nio.file.Path

  private const val GROOMED_HELP = "<N> — задача из Backlog в Groomed: груминг закончен"

  /**
   * `groomed <N>`: груминг закончен — задача из Backlog в Groomed. Аргумент — в [GroomedRequest], решение — в ядре,
   * выполнение — [runDecision]; не число или лишний аргумент — ошибка Clikt (код 2).
   */
  class GroomedCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "groomed") {

      private val directory: Path by requireObject()
      private val issue: Int by argument(name = "<N>").int()

      override fun help(context: Context): String {
          return GROOMED_HELP
      }

      override fun run() {
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = GroomedRequest(issue = issue).collectGroomedFacts(workspace.getFactSource())
              .decideGroomed()
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }
  }
  ```
  `scripts/app/build.gradle.kts` — после `testImplementation(libs.kotestkit)`:
  ```kotlin
      testImplementation(libs.jimfs)
  ```
  `CliModule.kt` — после `provideSetup`; импорт `io.github.nakulov.standards.task.cli.GroomedCommand` — по алфавиту, между `…task.cli.Console` и `…task.cli.Launch`:
  ```kotlin
      @Provides
      @IntoSet
      fun provideGroomed(component: TaskComponent, console: Console): CoreCliktCommand {
          return GroomedCommand(component, console)
      }
  ```
  Удаления:
  - `LegacyCliModule.kt:18` — строка `"groomed" to "<N> — задача из Backlog в Groomed: груминг закончен",`;
  - `FlowCommandModule.kt` — импорт `io.github.nakulov.standards.task.command.GroomedCommand` и функция `provideGroomed` с аннотациями (строки 30–35);
  - `WorkspaceComponentSpec.kt:39` — `case(arg1 = GROOMED_COMMAND),`; `WorkspaceComponentSpecData.kt:11,40` — `const val GROOMED_COMMAND = "groomed"` и `GROOMED_COMMAND,` в `makeLegacyCommandNames()`;
  - файлы `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/GroomedCommand.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/GroomedCommandSpec.kt`;
  - `scripts/detekt-baseline-main.xml` — `<ID>FunctionSignature:GroomedCommand.kt:GroomedCommand$override fun run</ID>`, `<ID>ThrowsCount:GroomedCommand.kt:GroomedCommand$override fun run</ID>`;
  - `scripts/detekt-baseline-test.xml` — все восемь строк `<ID>` с `GroomedCommandSpec.kt` (4 `NamedLiteralArgument`, 4 `StubsInMockBlock`).
- [ ] 4. Запустить `./gradlew :app:test --tests '*GroomedCommandSpec*' --tests '*TaskComponentSpec*' --tests '*WorkspaceComponentSpec*'` — `BUILD SUCCESSFUL` (справка `TASK_HELP` не меняется: строка `groomed` та же)
- [ ] 5. Запустить `./gradlew :app:check :scripts:check` и `grep -c GroomedCommand scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `BUILD SUCCESSFUL`, `0` у обоих. Упал `koverVerify` модуля `:scripts` (порог 97) после удаления старой команды — ⚠️ остановиться и спросить: порог не снижается без согласия
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Команда groomed работает по схеме ядра — проверено спеками `GroomedFactsSpec`, `GroomedRequestSpec`, `GroomedCommandSpec`
- [ ] Крайние случаи обработаны: закрыта, эпик, уже в Groomed, без номера, не число, лишний аргумент
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`
- [ ] Документация: `docs/commands/groomed.md` — в PR 8 (лимит файлов); до него документ описывает прежний текст ошибки разбора

## PR 2: ядро собирает тело задачи с частями плана
**Объём:** `IssueParts` в `:core` со спекой и данными; импорт в старой `PlanCommand` и её спеке; факт `getIssueBody` — порт, адаптер, спеки; ≈ 10 файлов

### Задача 4: `IssueParts` в ядре
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/plan/IssueParts.kt` — перенос по банку: константы — на верхний уровень (KT-CLASS-1), цепочки — по звену (KT-FMT-2), аргументы от трёх — столбцом (KT-FMT-11), функции с результатом — `find…`/`make…` (KT-NAME-9), `listOf(element = "")` (бейзлайн `NamedLiteralArgument`)
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/plan/IssuePartsSpec.kt`, `IssuePartsSpecData.kt` — перенос: случаи — `withGivens` (KT-KIT-7), данные — константы (бейзлайн `FunctionOnlyReturningConstant`, KT-TEST-5, KT-TEST-6), новые случаи «последний раздел» и «тело без заголовков» — обе строки `?: lines.size` под порог 100
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PlanCommand.kt:9`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PlanCommandSpec.kt:11` — импорт `io.github.nakulov.standards.task.plan.IssueParts`, по алфавиту — после `…task.github.Issues`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/IssueParts.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/github/IssuePartsSpec.kt`, `IssuePartsSpecData.kt`; строки бейзлайнов

- [ ] 1. Падающий тест: спека и данные в ядре
  ```kotlin
  // IssuePartsSpecData.kt
  package io.github.nakulov.standards.task.plan

  const val ISSUE_PARTS_PLAN_LINE = "План: ветка `long/53-commit-commands`, `plans/commit-commands.md`"
  const val ISSUE_PARTS_BODY = "<!-- подсказка шаблона -->\n\n## Проблема\nТекст.\n\n## Результаты обсуждения\n\n" +
      "**Отклонено:**\n- груминг — причина\n\n## Критерии готовности\n**Автоматически:**\n- [ ] старое\n" +
      "**Вручную:**\n- [ ] руками\n"
  const val ISSUE_PARTS_PARTS = "## Отклонено\n- план — причина\n\n## Автоматически\n- [ ] `./gradlew :scripts:test`\n"
  const val ISSUE_PARTS_NEW_PARTS = "## Отклонено\n- другой — причина\n\n## Автоматически\n" +
      "- [ ] `./gradlew :scripts:test`\n"
  const val ISSUE_PARTS_LAST_PARTS = "## Вручную\n- [ ] на устройстве\n"
  const val ISSUE_PARTS_UNKNOWN_PARTS = "## Решено\n- x\n"
  const val ISSUE_PARTS_MERGED = "<!-- подсказка шаблона -->\n\n<!-- план -->\n$ISSUE_PARTS_PLAN_LINE\n" +
      "<!-- /план -->\n\n## Проблема\nТекст.\n\n## Результаты обсуждения\n\n**Отклонено:**\n- груминг — причина\n\n" +
      "<!-- план -->\n- план — причина\n<!-- /план -->\n\n## Критерии готовности\n**Автоматически:**\n- [ ] старое\n\n" +
      "<!-- план -->\n- [ ] `./gradlew :scripts:test`\n<!-- /план -->\n**Вручную:**\n- [ ] руками\n"

  // Повтор: в «Отклонено» строка плана заменена, строка груминга на месте.
  const val ISSUE_PARTS_REMERGED = "<!-- подсказка шаблона -->\n\n<!-- план -->\n$ISSUE_PARTS_PLAN_LINE\n" +
      "<!-- /план -->\n\n## Проблема\nТекст.\n\n## Результаты обсуждения\n\n**Отклонено:**\n- груминг — причина\n\n" +
      "<!-- план -->\n- другой — причина\n<!-- /план -->\n\n## Критерии готовности\n**Автоматически:**\n" +
      "- [ ] старое\n\n<!-- план -->\n- [ ] `./gradlew :scripts:test`\n<!-- /план -->\n**Вручную:**\n- [ ] руками\n"

  // ISSUE_PARTS_MERGED из веб-интерфейса GitHub — переводы строк \r\n.
  const val ISSUE_PARTS_CRLF_MERGED = "<!-- подсказка шаблона -->\r\n\r\n<!-- план -->\r\n$ISSUE_PARTS_PLAN_LINE\r\n" +
      "<!-- /план -->\r\n\r\n## Проблема\r\nТекст.\r\n\r\n## Результаты обсуждения\r\n\r\n**Отклонено:**\r\n" +
      "- груминг — причина\r\n\r\n<!-- план -->\r\n- план — причина\r\n<!-- /план -->\r\n\r\n## Критерии готовности\r\n" +
      "**Автоматически:**\r\n- [ ] старое\r\n\r\n<!-- план -->\r\n- [ ] `./gradlew :scripts:test`\r\n" +
      "<!-- /план -->\r\n**Вручную:**\r\n- [ ] руками\r\n"

  // Раздел «Вручную» — последний в теле: блок встаёт после его строк, до конца тела.
  const val ISSUE_PARTS_LAST_MERGED = "<!-- подсказка шаблона -->\n\n<!-- план -->\n$ISSUE_PARTS_PLAN_LINE\n" +
      "<!-- /план -->\n\n## Проблема\nТекст.\n\n## Результаты обсуждения\n\n**Отклонено:**\n- груминг — причина\n\n" +
      "## Критерии готовности\n**Автоматически:**\n- [ ] старое\n**Вручную:**\n- [ ] руками\n\n<!-- план -->\n" +
      "- [ ] на устройстве\n<!-- /план -->\n"

  // В теле нет ни одного заголовка «## »: строка плана — после всего текста.
  const val ISSUE_PARTS_PLAIN_BODY = "Текст.\n"
  const val ISSUE_PARTS_PLAIN_MERGED = "Текст.\n\n<!-- план -->\n$ISSUE_PARTS_PLAN_LINE\n<!-- /план -->\n"

  // В «Отклонено» метка открыта, закрывающей нет.
  const val ISSUE_PARTS_BROKEN = "<!-- подсказка шаблона -->\n\n<!-- план -->\n$ISSUE_PARTS_PLAN_LINE\n" +
      "<!-- /план -->\n\n## Проблема\nТекст.\n\n## Результаты обсуждения\n\n**Отклонено:**\n- груминг — причина\n\n" +
      "<!-- план -->\n- план — причина\n\n## Критерии готовности\n**Автоматически:**\n- [ ] старое\n\n" +
      "<!-- план -->\n- [ ] `./gradlew :scripts:test`\n<!-- /план -->\n**Вручную:**\n- [ ] руками\n"
  const val ISSUE_PARTS_UNKNOWN_MESSAGE = "в задаче нет раздела «Решено» — исправьте заголовок в файле частей"
  const val ISSUE_PARTS_UNPAIRED_MESSAGE = "в разделе «Отклонено» метка <!-- план --> без пары — поправьте тело задачи"
  ```
  ```kotlin
  // IssuePartsSpec.kt
  package io.github.nakulov.standards.task.plan

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.style.BehaviorSpec

  class IssuePartsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "части в тело: ${case.arg1}" },
          case(
              arg1 = "дописать метки",
              arg2 = ISSUE_PARTS_BODY,
              arg3 = ISSUE_PARTS_PARTS,
              arg4 = ISSUE_PARTS_MERGED,
          ),
          case(
              arg1 = "повтор заменяет содержимое меток",
              arg2 = ISSUE_PARTS_MERGED,
              arg3 = ISSUE_PARTS_NEW_PARTS,
              arg4 = ISSUE_PARTS_REMERGED,
          ),
          case(
              arg1 = "повтор без изменений",
              arg2 = ISSUE_PARTS_MERGED,
              arg3 = ISSUE_PARTS_PARTS,
              arg4 = ISSUE_PARTS_MERGED,
          ),
          case(
              arg1 = "повтор на теле с \\r\\n",
              arg2 = ISSUE_PARTS_CRLF_MERGED,
              arg3 = ISSUE_PARTS_NEW_PARTS,
              arg4 = ISSUE_PARTS_REMERGED,
          ),
          case(
              arg1 = "последний раздел тела",
              arg2 = ISSUE_PARTS_BODY,
              arg3 = ISSUE_PARTS_LAST_PARTS,
              arg4 = ISSUE_PARTS_LAST_MERGED,
          ),
          case(
              arg1 = "тело без заголовков, частей нет",
              arg2 = ISSUE_PARTS_PLAIN_BODY,
              arg3 = "",
              arg4 = ISSUE_PARTS_PLAIN_MERGED,
          ),
      ) { name, body, parts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              IssueParts.merge(
                  body = body,
                  parts = parts,
                  planLine = ISSUE_PARTS_PLAN_LINE,
              )
          }
      }

      withGivens(
          nameFn = { case -> "отказ: ${case.arg1}" },
          case(
              arg1 = ISSUE_PARTS_UNKNOWN_MESSAGE,
              arg2 = ISSUE_PARTS_BODY,
              arg3 = ISSUE_PARTS_UNKNOWN_PARTS,
          ),
          case(
              arg1 = ISSUE_PARTS_UNPAIRED_MESSAGE,
              arg2 = ISSUE_PARTS_BROKEN,
              arg3 = ISSUE_PARTS_PARTS,
          ),
      ) { message, body, parts ->
          shouldThrowWithMessageTest<TaskError.Refusal>(message) {
              IssueParts.merge(
                  body = body,
                  parts = parts,
                  planLine = ISSUE_PARTS_PLAN_LINE,
              )
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*IssuePartsSpec*'` — падает: `Unresolved reference: IssueParts`
- [ ] 3. Минимальный код: перенос
  ```kotlin
  // IssueParts.kt
  package io.github.nakulov.standards.task.plan

  import io.github.nakulov.standards.task.cli.TaskError

  private const val OPEN = "<!-- план -->"
  private const val CLOSE = "<!-- /план -->"
  private const val HEADING = "## "
  private const val BODY_START = "начало тела"
  private const val NEW_LINE = "\n"
  private const val WINDOWS_NEW_LINE = "\r\n"
  private val BOLD = Regex(pattern = "^\\*\\*[^*]+:\\*\\*$")

  /**
   * Части плана в теле задачи: каждая — между метками `<!-- план -->` … `<!-- /план -->` в своём разделе. Повтор
   * заменяет содержимое меток; строки вне меток (груминг, ручные правки) не трогаются. Тело из веб-интерфейса GitHub
   * приходит с `\r\n` — переводы строк приводятся к `\n`, иначе метки не найдутся и блок задвоится. Раздела нет или
   * метка без пары — отказ [TaskError.Refusal].
   */
  object IssueParts {

      fun merge(
          body: String,
          parts: String,
          planLine: String,
      ): String {
          var lines = body.replace(oldValue = WINDOWS_NEW_LINE, newValue = NEW_LINE)
              .lines()
          val first = lines.indexOfFirst { line -> line.startsWith(prefix = HEADING) }
              .takeIf { index -> index >= 0 } ?: lines.size
          lines = makePlacedLines(
              lines = lines,
              start = 0,
              end = first,
              content = listOf(element = planLine),
              name = BODY_START,
          )
          findSections(text = parts).forEach { (name, content) ->
              val heading = lines.indexOfFirst { line -> line.trim() == "$HEADING$name" || line.trim() == "**$name:**" }
              if (heading < 0) {
                  throw TaskError.Refusal(message = "в задаче нет раздела «$name» — исправьте заголовок в файле частей")
              }
              val end = (heading + 1 until lines.size).firstOrNull { index -> isHeading(line = lines[index]) }
                  ?: lines.size
              lines = makePlacedLines(
                  lines = lines,
                  start = heading + 1,
                  end = end,
                  content = content,
                  name = name,
              )
          }
          return lines.joinToString(separator = NEW_LINE)
      }

      private fun makePlacedLines(
          lines: List<String>,
          start: Int,
          end: Int,
          content: List<String>,
          name: String,
      ): List<String> {
          val span = lines.subList(fromIndex = start, toIndex = end)
          val opens = span.count { line -> line == OPEN }
          val closes = span.count { line -> line == CLOSE }
          val open = span.indexOf(element = OPEN)
          val close = span.indexOf(element = CLOSE)
          if (opens != closes || opens > 1 || close < open) {
              throw TaskError.Refusal(message = "в разделе «$name» метка $OPEN без пары — поправьте тело задачи")
          }
          val block = listOf(element = OPEN) + content + CLOSE
          if (opens == 1) {
              return lines.take(n = start + open) + block + lines.drop(n = start + close + 1)
          }
          val last = span.indexOfLast { line -> line.isNotBlank() }
          val at = start + last + 1
          val gap = if (last >= 0) listOf(element = "") else emptyList()
          return lines.take(n = at) + gap + block + lines.drop(n = at)
      }

      private fun isHeading(line: String): Boolean {
          return line.startsWith(prefix = HEADING) || BOLD.matches(input = line.trim())
      }

      // Раздел файла частей — «## <название>» и строки до следующего, без пустых по краям.
      private fun findSections(text: String): List<Pair<String, List<String>>> {
          val result = mutableListOf<Pair<String, MutableList<String>>>()
          text.lines()
              .forEach { line ->
                  if (line.startsWith(prefix = HEADING)) {
                      result += line.removePrefix(prefix = HEADING)
                          .trim() to mutableListOf()
                  } else {
                      result.lastOrNull()
                          ?.second
                          ?.add(line)
                  }
              }
          return result.map { (name, content) ->
              name to content.dropWhile { line -> line.isBlank() }
                  .dropLastWhile { line -> line.isBlank() }
          }
      }
  }
  ```
  Импорт в `PlanCommand.kt` и `PlanCommandSpec.kt`: строку `import io.github.nakulov.standards.task.github.IssueParts` удалить, `import io.github.nakulov.standards.task.plan.IssueParts` поставить сразу после `import io.github.nakulov.standards.task.github.Issues` (ktlint: импорты по алфавиту, `task.plan` — после `task.github`).
  Удалить файлы `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/IssueParts.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/github/IssuePartsSpec.kt`, `IssuePartsSpecData.kt`; из `scripts/detekt-baseline-main.xml` — `<ID>NamedLiteralArgument:IssueParts.kt:IssueParts$""</ID>`; из `scripts/detekt-baseline-test.xml` — две строки `FunctionOnlyReturningConstant:IssuePartsSpecData.kt` и две `NamedLiteralArgument:IssuePartsSpec.kt`.
- [ ] 4. Запустить `./gradlew :core:test --tests '*IssuePartsSpec*'` и `./gradlew :scripts:test --tests '*PlanCommandSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :scripts:check` и `grep -c IssueParts scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `BUILD SUCCESSFUL`, `0` у обоих
- [ ] 6. Коммит — тест и код вместе

### Задача 5: факт тела задачи
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitHubFactSource.kt:8` — `getIssueBody` после `getTask`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:44` — реализация после `getTask`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitHubFactsSpec.kt`, `GitHubFactsSpecData.kt`, `AdapterFactSourceSpec.kt` — случаи

- [ ] 1. Падающий тест: тело задачи из `Issues.body`, делегирование в `AdapterFactSource`
  `GitHubFactsSpecData.kt` — после `PART_OF_LINK`:
  ```kotlin
  const val GITHUB_FACTS_BODY = "## Проблема\nТекст.\n"
  ```
  `GitHubFactsSpec.kt` — после случая `getTask` «gh упал при чтении задачи»:
  ```kotlin
      shouldReturnTest(expected = GITHUB_FACTS_BODY, input = ISSUE) { number ->
          every { issues.body(number) } returns GITHUB_FACTS_BODY
          facts.getIssueBody(number)
      }
  ```
  `AdapterFactSourceSpec.kt` — в блок `mockk<GitHubFacts>` строка `every { getIssueBody(ISSUE) } returns GITHUB_FACTS_BODY`, после случая `getTask`:
  ```kotlin
      shouldReturnTest(expected = GITHUB_FACTS_BODY, input = ISSUE) { number ->
          source.getIssueBody(number)
      }
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*GitHubFactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference: getIssueBody`
- [ ] 3. Минимальный код:
  `GitHubFactSource.kt` — после `getTask`:
  ```kotlin
      /** Тело задачи [number] — для частей плана. */
      fun getIssueBody(number: Int): String
  ```
  `GitHubFacts.kt` — после `getTask`:
  ```kotlin
      override fun getIssueBody(number: Int): String {
          return issues.body(number)
      }
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*GitHubFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Ядро собирает тело задачи с частями плана — `IssuePartsSpec` в `:core` зелёный, старая `PlanCommand` работает с `IssueParts` ядра (`PlanCommandSpec` зелёный)
- [ ] Крайние случаи обработаны: повтор, `\r\n`, последний раздел, тело без заголовков, раздела нет, метка без пары
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`

## PR 3: решение читает текст файла как факт
**Объём:** метод `findFileText` порта `FileFactSource` и `FileFacts`, комментарии о пороге `TooManyFunctions`, спеки; 6 файлов

### Задача 6: факт текста файла
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FileFactSource.kt:24` — метод порта после `getTaskLink`; KDoc интерфейса
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt:102` — реализация после `getTaskLink`, на готовом `readOrNull`; KDoc и комментарий строки 54
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/SettingsFacts.kt:28` — KDoc: в `FileFacts` 11 функций
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/FileFactsSpec.kt`, `FileFactsSpecData.kt` — случаи
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование (`FileFactSource by file` — без правки `AdapterFactSource`)

- [ ] 1. Падающий тест: файла нет — `null`; относительный путь — от корня; абсолютный — как есть; не читается — сбой
  `FileFactsSpecData.kt` — в конец (`ROOT` — из `GitFactsSpecData.kt`, `makeFactsFile`, `makeFactsFolder` — этого файла):
  ```kotlin
  const val TEXT_FILE_PLAN = "plans/groomed-plan-core.md"
  const val TEXT_FILE_PLAN_PATH = "/repo/plans/groomed-plan-core.md"
  const val TEXT_FILE_PLAN_TEXT = "# Команды groomed и plan по схеме ядра\n"
  const val TEXT_FILE_PARTS_PATH = "/tmp/parts.md"
  const val TEXT_FILE_PARTS_TEXT = "## Отклонено\n- вариант — причина\n"
  const val TEXT_FILE_UNREADABLE_MESSAGE = "/repo/plans/groomed-plan-core.md: не прочитан — проверьте права"
  ```
  `FileFactsSpec.kt` — импорты `io.github.nakulov.kotestkit.TestOptions`, `io.github.nakulov.kotestkit.case`, `io.github.nakulov.kotestkit.withGivens` по алфавиту; в конец спеки:
  ```kotlin
      shouldReturnTest(expected = null, options = TestOptions(name = "текста файла нет")) {
          facts.findFileText(TEXT_FILE_PLAN)
      }

      // Путь чтения и путь, где лежит файл: относительный — от корня репозитория, абсолютный — как есть.
      withGivens(
          nameFn = { case -> "текст файла: ${case.arg1}" },
          case(
              arg1 = TEXT_FILE_PLAN,
              arg2 = TEXT_FILE_PLAN_PATH,
              arg3 = TEXT_FILE_PLAN_TEXT,
          ),
          case(
              arg1 = TEXT_FILE_PARTS_PATH,
              arg2 = TEXT_FILE_PARTS_PATH,
              arg3 = TEXT_FILE_PARTS_TEXT,
          ),
      ) { path, location, text ->
          makeFactsFile(
              fileSystem,
              path = location,
              text = text,
          )
          shouldReturnTest(expected = text) {
              facts.findFileText(path)
          }
      }

      given(name = "на месте плана папка") {
          makeFactsFolder(fileSystem, path = TEXT_FILE_PLAN_PATH)
          shouldThrowWithMessageTest<TaskError.Failure>(message = TEXT_FILE_UNREADABLE_MESSAGE) {
              facts.findFileText(TEXT_FILE_PLAN)
          }
      }
  ```
  `AdapterFactSourceSpec.kt` — в блок `mockk<FileFacts>` строка `every { findFileText(TEXT_FILE_PLAN) } returns TEXT_FILE_PLAN_TEXT`; в конец спеки:
  ```kotlin
      shouldReturnTest(expected = TEXT_FILE_PLAN_TEXT, input = TEXT_FILE_PLAN) { path ->
          source.findFileText(path)
      }
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference: findFileText`
- [ ] 3. Минимальный код:
  `FileFactSource.kt` — KDoc интерфейса: было «Факты файлов для шагов `setup`: файлы проекта, эталоны папки установки и ссылка `task` на машине — только чтение;», стало «Факты файлов: для шагов `setup` — файлы проекта, эталоны папки установки и ссылка `task` на машине, для решений команд — текст файла; только чтение;»; после `getTaskLink`:
  ```kotlin

      /** Текст файла [path]: относительный — от корня репозитория папки `-C`, абсолютный — как есть; нет — `null`. */
      fun findFileText(path: String): String?
  ```
  `FileFacts.kt` — после `getTaskLink`:
  ```kotlin

      // resolve оставляет абсолютный путь как есть: файл частей — от папки -C, его путь уже абсолютный.
      override fun findFileText(path: String): String? {
          return readOrNull(file = getRoot().resolve(path))
      }
  ```
  `FileFacts.kt:50` — KDoc класса: было «Факты файлов для шагов `setup`: файлы проекта — от корня репозитория папки `-C`», стало «Факты файлов для шагов `setup` и текст файла для решений команд: файлы проекта — от корня репозитория папки `-C`»;
  `FileFacts.kt:54` — было `// Ссылку собирает LinkFacts: порт файлов один, а без неё в классе уже 10 функций — порог TooManyFunctions.`, стало `// Ссылку собирает LinkFacts: порт файлов один, а в классе 11 функций — порог TooManyFunctions (allowedFunctionsPerClass).`;
  `SettingsFacts.kt:28-29` — было «Отдельно от [FileFacts]: там 10 функций — порог `TooManyFunctions`.», стало «Отдельно от [FileFacts]: там 11 функций — порог `TooManyFunctions`.».
- [ ] 4. Сначала `./gradlew :adapters:detekt` — `BUILD SUCCESSFUL`; находка `TooManyFunctions` у `FileFacts` — ⚠️ остановиться и спросить (порог detekt не меняется, `@Suppress` нет). Затем `./gradlew :adapters:test --tests '*FileFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Решение читает текст файла как факт — `FileFactsSpec`, `AdapterFactSourceSpec` зелёные
- [ ] Крайние случаи обработаны: файла нет, абсолютный путь, файл не читается
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`

## PR 4: исполнитель записывает тело задачи
**Объём:** `GitHubAction.EditIssueBody` со спекой, ветка в `GitHubActionHandler` со спекой; ≈ 6 файлов

### Задача 7: действие `EditIssueBody`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt` — тип после `DeleteBranch`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — строки действия
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:31` — ветка
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt` — выполнение

- [ ] 1. Падающий тест: строки действия и вызов `Issues.editBody`
  `GitHubActionSpecData.kt` — в конец:
  ```kotlin
  const val ISSUE_BODY_ACTION_TEXT = "## Проблема\nТекст.\n"
  const val ISSUE_BODY_ACTION_DESCRIPTION = "обновить тело #205: части плана"
  const val ISSUE_BODY_ACTION_REPORT = "#205: тело задачи обновлено"

  fun makeIssueBodyEdit(): GitHubAction.EditIssueBody {
      return GitHubAction.EditIssueBody(issue = 205, body = ISSUE_BODY_ACTION_TEXT)
  }
  ```
  `GitHubActionSpec.kt` — строки в три существующие таблицы `withGivens` (KT-KIT-7), последними перед `) { action, expected ->`:
  - «строка вместо выполнения»: `case(arg1 = makeIssueBodyEdit(), arg2 = ISSUE_BODY_ACTION_DESCRIPTION),`
  - «строка после выполнения»: `case(arg1 = makeIssueBodyEdit(), arg2 = ISSUE_BODY_ACTION_REPORT),`
  - «удаляющее»: `case(arg1 = makeIssueBodyEdit(), arg2 = false),`
  `GitHubActionHandlerSpecData.kt` — после `makeItem()`:
  ```kotlin
  const val BODY_HANDLER_TEXT = "## Проблема\nТекст.\n"

  fun makeHandlerBodyEdit(): GitHubAction.EditIssueBody {
      return GitHubAction.EditIssueBody(issue = ISSUE, body = BODY_HANDLER_TEXT)
  }
  ```
  `GitHubActionHandlerSpec.kt` — после случая «перевод карточки»:
  ```kotlin
      given(name = "правка тела задачи") {
          justRun { issues.editBody(ISSUE, BODY_HANDLER_TEXT) }
          `when` {
              handler.perform(makeHandlerBodyEdit())
              then {
                  verifySequence { issues.editBody(ISSUE, BODY_HANDLER_TEXT) }
              }
          }
      }
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` и `./gradlew :adapters:test --tests '*GitHubActionHandlerSpec*'` — оба падают: `Unresolved reference: EditIssueBody`
- [ ] 3. Минимальный код:
  `GitHubAction.kt` — после `DeleteBranch`:
  ```kotlin
      /** Записать тело задачи [issue] целиком: [body] — тело с частями плана между метками. */
      data class EditIssueBody(
          val issue: Int,
          val body: String,
      ) : GitHubAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "обновить тело #$issue: части плана"
          }

          override fun report(): String {
              return "#$issue: тело задачи обновлено"
          }
      }
  ```
  `GitHubActionHandler.kt:31` — в `when` после `DeleteBranch`:
  ```kotlin
              is GitHubAction.EditIssueBody -> issues.editBody(action.issue, action.body)
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` и `./gradlew :adapters:test --tests '*GitHubActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Исполнитель записывает тело задачи — `GitHubActionHandlerSpec` зелёный
- [ ] Крайние случаи обработаны: сбой `gh` идёт из `Issues.editBody` без обёртки (как у остальных действий области)
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`

## PR 5: исполнитель сохраняет план в ветку задачи
**Объём:** `GitAction.SavePlan` со спекой, ветка и сохранение в `GitActionHandler` со спекой; ≈ 6 файлов

### Задача 8: действие `SavePlan`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitAction.kt` — тип после `PushBranch`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitActionSpec.kt`, `GitActionSpecData.kt` — строки действия
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitActionHandler.kt` — зависимости и сохранение
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt` — сохранение

- [ ] 1. Падающий тест: строки действия; добавить, обновить, не изменился, сбой push, сбой копирования
  `GitActionSpecData.kt` — в конец:
  ```kotlin
  const val GIT_ACTION_PLAN_DESCRIPTION = "сохранить plans/groomed-plan-core.md в long/205-groomed-plan-core"
  const val GIT_ACTION_PLAN_REPORT = "plans/groomed-plan-core.md → long/205-groomed-plan-core"

  fun makeGroomedPlanSave(): GitAction.SavePlan {
      return GitAction.SavePlan(
          branch = "long/205-groomed-plan-core",
          slug = "groomed-plan-core",
          base = "origin/dev",
          message = "Добавить план: Команды groomed и plan по схеме ядра",
          isMovingLocal = false,
      )
  }
  ```
  `GitActionSpec.kt` — в каждый из трёх `withGivens` строкой после `makeDevPush()`:
  ```kotlin
          case(arg1 = makeGroomedPlanSave(), arg2 = GIT_ACTION_PLAN_DESCRIPTION),
  ```
  ```kotlin
          case(arg1 = makeGroomedPlanSave(), arg2 = GIT_ACTION_PLAN_REPORT),
  ```
  ```kotlin
          case(arg1 = makeGroomedPlanSave(), arg2 = false),
  ```
  `GitActionHandlerSpecData.kt` — в конец (`makeHandlerFileSystem`, `makeHandlerFile`, `makeHandlerPath`, `HANDLER_ROOT` — из `FileActionHandlerSpecData.kt` того же пакета):
  ```kotlin
  const val PLAN_HANDLER_COMMON_DIR = "/repo/.git"
  const val PLAN_HANDLER_SLUG = "groomed-plan-core"
  const val PLAN_HANDLER_BRANCH = "long/205-groomed-plan-core"
  const val PLAN_HANDLER_REMOTE = "origin/long/205-groomed-plan-core"
  const val PLAN_HANDLER_DEV = "origin/dev"
  const val PLAN_HANDLER_TEMP = "/repo/.git/task-plan/groomed-plan-core"
  const val PLAN_HANDLER_SOURCE = "/repo/plans/groomed-plan-core.md"
  const val PLAN_HANDLER_COPY = "/repo/.git/task-plan/groomed-plan-core/plans/groomed-plan-core.md"
  const val PLAN_HANDLER_TEXT = "# Команды groomed и plan по схеме ядра\n"
  const val PLAN_HANDLER_ADD_MESSAGE = "Добавить план: Команды groomed и plan по схеме ядра"
  const val PLAN_HANDLER_UPDATE_MESSAGE = "Обновить план: Команды groomed и plan по схеме ядра"
  const val PLAN_HANDLER_HEAD = "3f1c2a9d0b7e4c5a8f6e2d1b0a9c8e7f6d5c4b3a"
  const val PLAN_HANDLER_PUSH_FAILURE = "git push: сбой"
  const val PLAN_HANDLER_REMOVE_FAILURE = "git worktree remove: сбой"
  const val PLAN_COPY_LEFT_MESSAGE = "копия /repo/.git/task-plan/groomed-plan-core не удалена — удалите: " +
      "git worktree remove --force /repo/.git/task-plan/groomed-plan-core"
  const val PLAN_NOT_COPIED_MESSAGE = "/repo/plans/groomed-plan-core.md: не скопирован в " +
      "/repo/.git/task-plan/groomed-plan-core"

  // Ветки в origin нет: копия от origin/dev, локальной нет.
  fun makeNewPlanSave(): GitAction.SavePlan {
      return GitAction.SavePlan(
          branch = PLAN_HANDLER_BRANCH,
          slug = PLAN_HANDLER_SLUG,
          base = PLAN_HANDLER_DEV,
          message = PLAN_HANDLER_ADD_MESSAGE,
          isMovingLocal = false,
      )
  }

  // Ветка в origin, локальная отстала: копия от origin/<ветка>, локальная переводится.
  fun makeBehindPlanSave(): GitAction.SavePlan {
      return GitAction.SavePlan(
          branch = PLAN_HANDLER_BRANCH,
          slug = PLAN_HANDLER_SLUG,
          base = PLAN_HANDLER_REMOTE,
          message = PLAN_HANDLER_UPDATE_MESSAGE,
          isMovingLocal = true,
      )
  }
  ```
  `GitActionHandlerSpec.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitBranches
  import io.github.nakulov.standards.task.git.GitCommits
  import io.github.nakulov.standards.task.git.GitRemote
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.git.GitWorktrees
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence
  import kotlin.io.path.readText

  class GitActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeHandlerFileSystem()
      val commits = mockk<GitCommits>()
      val remote = mockk<GitRemote>()
      val repository = mockk<GitRepository> {
          every { root() } returns HANDLER_ROOT
          every { commonDir() } returns PLAN_HANDLER_COMMON_DIR
      }
      val worktrees = mockk<GitWorktrees> {
          justRun { addWorktree(PLAN_HANDLER_TEMP, any()) }
          justRun { removeWorktree(PLAN_HANDLER_TEMP) }
      }
      val branches = mockk<GitBranches>()
      val handler = GitActionHandler(
          commits = commits,
          remote = remote,
          repository = repository,
          worktrees = worktrees,
          branches = branches,
          fileSystem = fileSystem,
      )

      given(name = "первый коммит") {
          justRun {
              commits.firstCommit(
                  GIT_HANDLER_BRANCH,
                  GIT_HANDLER_MESSAGE,
                  makeGitHandlerPaths(),
              )
          }
          `when` {
              handler.perform(makeGitHandlerFirstCommit())
              then {
                  verifySequence {
                      commits.firstCommit(
                          GIT_HANDLER_BRANCH,
                          GIT_HANDLER_MESSAGE,
                          makeGitHandlerPaths(),
                      )
                  }
              }
          }
      }

      given(name = "отправка ветки") {
          justRun { remote.push(GIT_HANDLER_BRANCH) }
          `when` {
              handler.perform(makeGitHandlerPush())
              then {
                  verifySequence { remote.push(GIT_HANDLER_BRANCH) }
              }
          }
      }

      given(name = "ветки в origin нет — план добавлен") {
          makeHandlerFile(
              fileSystem,
              path = PLAN_HANDLER_SOURCE,
              text = PLAN_HANDLER_TEXT,
          )
          every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
          justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE) }
          justRun { remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH) }
          every { worktrees.head(PLAN_HANDLER_TEMP) } returns PLAN_HANDLER_HEAD
          `when` {
              handler.perform(makeNewPlanSave())
              then {
                  makeHandlerPath(fileSystem, path = PLAN_HANDLER_COPY).readText() shouldBe PLAN_HANDLER_TEXT
                  verifySequence {
                      repository.commonDir()
                      worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_DEV)
                      repository.root()
                      commits.hasChanges(PLAN_HANDLER_TEMP)
                      commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE)
                      remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
                      worktrees.head(PLAN_HANDLER_TEMP)
                      worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                  }
              }
          }
      }

      given(name = "локальная отстала — план обновлён, локальная переведена") {
          makeHandlerFile(
              fileSystem,
              path = PLAN_HANDLER_SOURCE,
              text = PLAN_HANDLER_TEXT,
          )
          every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
          justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_UPDATE_MESSAGE) }
          justRun { remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH) }
          every { worktrees.head(PLAN_HANDLER_TEMP) } returns PLAN_HANDLER_HEAD
          justRun { branches.moveBranch(PLAN_HANDLER_BRANCH, PLAN_HANDLER_HEAD) }
          `when` {
              handler.perform(makeBehindPlanSave())
              then {
                  verifySequence {
                      repository.commonDir()
                      worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_REMOTE)
                      repository.root()
                      commits.hasChanges(PLAN_HANDLER_TEMP)
                      commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_UPDATE_MESSAGE)
                      remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
                      worktrees.head(PLAN_HANDLER_TEMP)
                      worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                      branches.moveBranch(PLAN_HANDLER_BRANCH, PLAN_HANDLER_HEAD)
                  }
              }
          }
      }

      given(name = "план не изменился — коммита нет, локальная догоняет origin") {
          makeHandlerFile(
              fileSystem,
              path = PLAN_HANDLER_SOURCE,
              text = PLAN_HANDLER_TEXT,
          )
          every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns false
          justRun { branches.moveBranch(PLAN_HANDLER_BRANCH, PLAN_HANDLER_REMOTE) }
          `when` {
              handler.perform(makeBehindPlanSave())
              then {
                  verifySequence {
                      repository.commonDir()
                      worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_REMOTE)
                      repository.root()
                      commits.hasChanges(PLAN_HANDLER_TEMP)
                      worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                      branches.moveBranch(PLAN_HANDLER_BRANCH, PLAN_HANDLER_REMOTE)
                  }
              }
          }
      }

      given(name = "push упал — копия удалена") {
          makeHandlerFile(
              fileSystem,
              path = PLAN_HANDLER_SOURCE,
              text = PLAN_HANDLER_TEXT,
          )
          every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
          justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE) }
          every {
              remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
          } throws TaskError.Failure(message = PLAN_HANDLER_PUSH_FAILURE)
          `when` {
              shouldThrow<TaskError.Failure> {
                  handler.perform(makeNewPlanSave())
              }
              then {
                  verifySequence {
                      repository.commonDir()
                      worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_DEV)
                      repository.root()
                      commits.hasChanges(PLAN_HANDLER_TEMP)
                      commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE)
                      remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
                      worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                  }
              }
          }
      }

      given(name = "план сохранён, копия не удалилась — сбой с подсказкой, локальная не переводится") {
          makeHandlerFile(
              fileSystem,
              path = PLAN_HANDLER_SOURCE,
              text = PLAN_HANDLER_TEXT,
          )
          every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
          justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_UPDATE_MESSAGE) }
          justRun { remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH) }
          every { worktrees.head(PLAN_HANDLER_TEMP) } returns PLAN_HANDLER_HEAD
          every {
              worktrees.removeWorktree(PLAN_HANDLER_TEMP)
          } throws TaskError.Failure(message = PLAN_HANDLER_REMOVE_FAILURE)
          shouldThrowWithMessageTest<TaskError.Failure>(message = PLAN_COPY_LEFT_MESSAGE) {
              handler.perform(makeBehindPlanSave())
          }
      }

      // Причина — сбой push: сбой удаления копии не подменяет её.
      given(name = "push и удаление копии упали") {
          makeHandlerFile(
              fileSystem,
              path = PLAN_HANDLER_SOURCE,
              text = PLAN_HANDLER_TEXT,
          )
          every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
          justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE) }
          every {
              remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
          } throws TaskError.Failure(message = PLAN_HANDLER_PUSH_FAILURE)
          every {
              worktrees.removeWorktree(PLAN_HANDLER_TEMP)
          } throws TaskError.Failure(message = PLAN_HANDLER_REMOVE_FAILURE)
          shouldThrowWithMessageTest<TaskError.Failure>(message = PLAN_HANDLER_PUSH_FAILURE) {
              handler.perform(makeNewPlanSave())
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = PLAN_NOT_COPIED_MESSAGE) {
          handler.perform(makeNewPlanSave())
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*GitActionSpec*'` и `./gradlew :adapters:test --tests '*GitActionHandlerSpec*'` — оба падают: `Unresolved reference: SavePlan`
- [ ] 3. Минимальный код:
  `GitAction.kt` — после `PushBranch`; KDoc интерфейса: было «коммит и отправка в `origin`», стало «коммит, отправка в `origin` и план в ветку задачи»:
  ```kotlin
      /**
       * Сохранить `plans/[slug].md` в ветку [branch] в `origin` коммитом [message] во временной копии от [base]: рабочая
       * папка и ветка пользователя не трогаются. План не изменился — коммита нет. [isMovingLocal] — локальная ветка
       * есть и переводится на результат.
       */
      data class SavePlan(
          val branch: String,
          val slug: String,
          val base: String,
          val message: String,
          val isMovingLocal: Boolean,
      ) : GitAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "сохранить plans/$slug.md в $branch"
          }

          override fun report(): String {
              return "plans/$slug.md → $branch"
          }
      }
  ```
  `GitActionHandler.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitBranches
  import io.github.nakulov.standards.task.git.GitCommits
  import io.github.nakulov.standards.task.git.GitRemote
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.git.GitWorktrees
  import jakarta.inject.Inject
  import java.io.IOException
  import java.nio.file.FileSystem
  import kotlin.io.path.copyTo
  import kotlin.io.path.createDirectories

  private const val TEMP_FOLDER = "task-plan"
  private const val PLANS = "plans"
  private const val PLAN_EXTENSION = ".md"

  /** Выполнение действий области локального git. Новый тип [GitAction] — ветка здесь и случай в спеке. */
  class GitActionHandler
  @Inject constructor(
      private val commits: GitCommits,
      private val remote: GitRemote,
      private val repository: GitRepository,
      private val worktrees: GitWorktrees,
      private val branches: GitBranches,
      private val fileSystem: FileSystem,
  ) {

      fun perform(action: GitAction) {
          when (action) {
              is GitAction.CommitFirst -> commits.firstCommit(
                  action.branch,
                  action.message,
                  action.paths,
              )

              is GitAction.PushBranch -> remote.push(action.branch)

              is GitAction.SavePlan -> savePlan(action)
          }
      }

      // Копия удаляется и после сбоя коммита или push: повтор команды создаёт её заново на том же месте.
      private fun savePlan(action: GitAction.SavePlan) {
          val temp = "${repository.commonDir()}/$TEMP_FOLDER/${action.slug}"
          worktrees.addWorktree(temp, action.base)
          val commit = try {
              commitPlan(action, temp)
          } catch (error: TaskError.Failure) {
              removeAfterFailure(temp, error)
              throw error
          }
          removeCopy(temp)
          if (action.isMovingLocal) {
              branches.moveBranch(action.branch, commit)
          }
      }

      // Копия осталась — повтор task plan упал бы на addWorktree: сбой с командой удаления.
      private fun removeCopy(temp: String) {
          try {
              worktrees.removeWorktree(temp)
          } catch (error: TaskError.Failure) {
              throw TaskError.Failure(
                  message = "копия $temp не удалена — удалите: git worktree remove --force $temp",
                  cause = error,
              )
          }
      }

      // Причина — исходный сбой: сбой удаления копии уходит в его suppressed, а не подменяет его.
      private fun removeAfterFailure(temp: String, failure: TaskError.Failure) {
          try {
              removeCopy(temp)
          } catch (error: TaskError.Failure) {
              failure.addSuppressed(error)
          }
      }

      // План не изменился — коммита нет: локальная ветка догоняет базу копии.
      private fun commitPlan(action: GitAction.SavePlan, temp: String): String {
          copyPlan(action.slug, temp)
          if (!commits.hasChanges(temp)) return action.base
          commits.commitAll(temp, action.message)
          remote.pushHead(temp, action.branch)
          return worktrees.head(temp)
      }

      // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
      private fun copyPlan(slug: String, temp: String) {
          val name = "$slug$PLAN_EXTENSION"
          val source = fileSystem.getPath(
              repository.root(),
              PLANS,
              name,
          )
          val target = fileSystem.getPath(
              temp,
              PLANS,
              name,
          )
          try {
              target.parent
                  .createDirectories()
              source.copyTo(target, overwrite = true)
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$source: не скопирован в $temp", cause = error)
          }
      }
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*GitActionSpec*'` и `./gradlew :adapters:test --tests '*GitActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (`FileSystem` в графе уже есть: его берёт `FileActionHandler`)
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Исполнитель сохраняет план в ветку задачи — `GitActionHandlerSpec` зелёный
- [ ] Крайние случаи обработаны: план не изменился, локальная отстала, сбой push (копия удалена), копия не удалилась, сбой push и удаления (причина — push), плана нет на диске
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`

## PR 6: исполнитель удаляет файл репозитория
**Объём:** `FileAction.DeleteFile` со спекой, ветка в `FileActionHandler` со спекой; ≈ 6 файлов

### Задача 9: действие `DeleteFile`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt` — тип после `AddAllow`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpec.kt`, `FileActionSpecData.kt` — строки действия
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt:31` — ветка и удаление
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpec.kt`, `FileActionHandlerSpecData.kt` — удаление

- [ ] 1. Падающий тест: строки действия; файл удалён; не удалить — сбой
  `FileActionSpecData.kt` — в конец:
  ```kotlin
  const val FILE_DELETE_PATH = "plans/groomed-plan-core.md"
  const val FILE_DELETE_DESCRIPTION = "plans/groomed-plan-core.md: удалить локальную копию"
  const val FILE_DELETE_REPORT = "plans/groomed-plan-core.md: локальная копия удалена"

  fun makePlanDelete(): FileAction.DeleteFile {
      return FileAction.DeleteFile(path = FILE_DELETE_PATH)
  }
  ```
  `FileActionSpec.kt` — строки в три существующие таблицы `withGivens` (KT-KIT-7), последними перед `) { action, expected ->`:
  - «строка вместо выполнения»: `case(arg1 = makePlanDelete(), arg2 = FILE_DELETE_DESCRIPTION),`
  - «строка после выполнения»: `case(arg1 = makePlanDelete(), arg2 = FILE_DELETE_REPORT),`
  - «удаляющее»: `case(arg1 = makePlanDelete(), arg2 = false),`
  `FileActionHandlerSpecData.kt` — в конец:
  ```kotlin
  const val HANDLER_PLAN = "plans/groomed-plan-core.md"
  const val HANDLER_PLAN_PATH = "/repo/plans/groomed-plan-core.md"
  const val HANDLER_PLAN_INNER_PATH = "/repo/plans/groomed-plan-core.md/inner.md"
  const val PLAN_NOT_DELETED_MESSAGE = "/repo/plans/groomed-plan-core.md: не удалён — проверьте права на /repo/plans"

  fun makeHandlerPlanDelete(): FileAction.DeleteFile {
      return FileAction.DeleteFile(path = HANDLER_PLAN)
  }
  ```
  `FileActionHandlerSpec.kt` — импорт `kotlin.io.path.exists`; в конец спеки:
  ```kotlin
      given(name = "локальный план есть") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_PLAN_PATH,
              text = HANDLER_CONTENT,
          )
          `when` {
              handler.perform(makeHandlerPlanDelete())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_PLAN_PATH).exists() shouldBe false
              }
          }
      }

      given(name = "на месте плана папка с файлом: не удалить") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_PLAN_INNER_PATH,
              text = HANDLER_CONTENT,
          )
          shouldThrowWithMessageTest<TaskError.Failure>(message = PLAN_NOT_DELETED_MESSAGE) {
              handler.perform(makeHandlerPlanDelete())
          }
      }
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` и `./gradlew :adapters:test --tests '*FileActionHandlerSpec*'` — оба падают: `Unresolved reference: DeleteFile`
- [ ] 3. Минимальный код:
  `FileAction.kt` — после `AddAllow`:
  ```kotlin
      /**
       * Удалить файл [path] от корня репозитория — локальный план после сохранения в ветку задачи. Не удаляющее: копия
       * уже в ветке; признак нужен только режимам `setup`.
       */
      data class DeleteFile(
          val path: String,
      ) : FileAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "$path: удалить локальную копию"
          }

          override fun report(): String {
              return "$path: локальная копия удалена"
          }
      }
  ```
  `FileActionHandler.kt:31` — в `when` после `AddAllow`:
  ```kotlin
              is FileAction.DeleteFile -> deleteFile(action)
  ```
  после `addAllow` (KDoc класса: было «запись от корня репозитория», стало «запись и удаление от корня репозитория»):
  ```kotlin
      private fun deleteFile(action: FileAction.DeleteFile) {
          val file = fileSystem.getPath(repository.root())
              .resolve(action.path)
          try {
              file.deleteIfExists()
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$file: не удалён — проверьте права на ${file.parent}", cause = error)
          }
      }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` и `./gradlew :adapters:test --tests '*FileActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Исполнитель удаляет файл репозитория — `FileActionHandlerSpec` зелёный
- [ ] Крайние случаи обработаны: файл не удалить — сбой с путём
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`

## PR 7: команда plan работает по схеме ядра
**Объём:** `scripts/core/.../task/plan/Plan*` — решение и сбор; `scripts/app/.../cli/PlanCommand*` — разбор; `CliModule.kt`; 9 файлов (удаления не считаются; документ — в PR 8)

### Задача 10: решение `plan` в ядре
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/plan/PlanRequest.kt` — запрос (сбор — задача 11)
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/plan/PlanFacts.kt` — факты и решение
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/plan/PlanFactsSpec.kt`, `PlanFactsSpecData.kt` — отказы и действия; тело и части — из `IssuePartsSpecData.kt` того же пакета

- [ ] 1. Падающий тест: отказы по файлам, задаче, ветке, частям; ветки нет; локальная отстала
  ```kotlin
  // PlanFactsSpecData.kt
  package io.github.nakulov.standards.task.plan

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.FileAction
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.Sync
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.git.BranchName

  const val PLAN_ISSUE = 53
  const val PLAN_SLUG = "commit-commands"
  const val PLAN_BRANCH = "long/53-commit-commands"
  const val PLAN_REMOTE_BRANCH = "origin/long/53-commit-commands"
  const val PLAN_DEV = "origin/dev"
  const val PLAN_PATH = "plans/commit-commands.md"
  const val PLAN_PARTS_PATH = "/work/parts.md"
  const val PLAN_WORKTREE = "/work/wt"
  const val PLAN_TEXT = "# Команды коммита\n\n## Обзор\n"
  const val PLAN_UNTITLED_TEXT = "## Обзор\n"
  const val PLAN_ADD_MESSAGE = "Добавить план: Команды коммита"
  const val PLAN_UPDATE_MESSAGE = "Обновить план: Команды коммита"
  const val PLAN_ALREADY_GROOMED = "#53 уже в «Groomed»"
  const val PLAN_NO_PLAN_TEXT = "нет plans/commit-commands.md — сначала напишите план"
  const val PLAN_NO_TITLE_TEXT = "в plans/commit-commands.md нет строки «# название»"
  const val PLAN_NO_PARTS_TEXT = "нет файла частей /work/parts.md"
  const val PLAN_CLOSED_TEXT = "#53 закрыта"
  const val PLAN_EPIC_TEXT = "#53 — эпик: план — на подзадачу"
  const val PLAN_OPENED_TEXT = "ветка long/53-commit-commands открыта в /work/wt — выполнение начато, план правит " +
      "исполнитель"
  const val PLAN_NOT_PUSHED_TEXT = "локальная long/53-commit-commands не отправлена в origin — отправьте её или удалите"
  const val PLAN_AHEAD_TEXT = "локальная long/53-commit-commands впереди origin/long/53-commit-commands — " +
      "отправьте её: git push"
  const val PLAN_DIVERGED_TEXT = "локальная long/53-commit-commands расходится с origin/long/53-commit-commands — " +
      "сведите вручную"

  fun makePlanRequest(): PlanRequest {
      return PlanRequest(
          branch = BranchName(
              issue = PLAN_ISSUE,
              slug = PLAN_SLUG,
              long = true,
          ),
          partsPath = PLAN_PARTS_PATH,
      )
  }

  fun makeBacklogPlanTask(): TaskFacts {
      return makePlanTask(
          isOpen = true,
          isEpic = false,
          status = Status.BACKLOG,
      )
  }

  fun makeNewPlanBranch(): BranchFacts {
      return BranchFacts(
          name = PLAN_BRANCH,
          hasLocal = false,
          hasRemote = false,
      )
  }

  // Ветки нет, задача в Backlog: всё на месте.
  fun makeNewPlanFacts(): PlanFacts {
      return makePlanFacts(
          task = makeBacklogPlanTask(),
          branch = makeNewPlanBranch(),
          plan = PLAN_TEXT,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  fun makeNoPlanFacts(): PlanFacts {
      return makePlanFacts(
          task = makeBacklogPlanTask(),
          branch = makeNewPlanBranch(),
          plan = null,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  fun makeUntitledPlanFacts(): PlanFacts {
      return makePlanFacts(
          task = makeBacklogPlanTask(),
          branch = makeNewPlanBranch(),
          plan = PLAN_UNTITLED_TEXT,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  fun makeNoPartsFacts(): PlanFacts {
      return makePlanFacts(
          task = makeBacklogPlanTask(),
          branch = makeNewPlanBranch(),
          plan = PLAN_TEXT,
          parts = null,
      )
  }

  fun makeUnknownSectionPlanFacts(): PlanFacts {
      return makePlanFacts(
          task = makeBacklogPlanTask(),
          branch = makeNewPlanBranch(),
          plan = PLAN_TEXT,
          parts = ISSUE_PARTS_UNKNOWN_PARTS,
      )
  }

  fun makeClosedPlanFacts(): PlanFacts {
      val task = makePlanTask(
          isOpen = false,
          isEpic = false,
          status = Status.BACKLOG,
      )
      return makePlanFacts(
          task = task,
          branch = makeNewPlanBranch(),
          plan = PLAN_TEXT,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  fun makeEpicPlanFacts(): PlanFacts {
      val task = makePlanTask(
          isOpen = true,
          isEpic = true,
          status = Status.BACKLOG,
      )
      return makePlanFacts(
          task = task,
          branch = makeNewPlanBranch(),
          plan = PLAN_TEXT,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  // Ветка открыта в копии: выполнение начато.
  fun makeOpenedPlanFacts(): PlanFacts {
      val branch = BranchFacts(
          name = PLAN_BRANCH,
          hasLocal = true,
          hasRemote = true,
          sync = Sync.SAME,
          openedAt = PLAN_WORKTREE,
      )
      return makePlanFacts(
          task = makeBacklogPlanTask(),
          branch = branch,
          plan = PLAN_TEXT,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  fun makeNotPushedPlanFacts(): PlanFacts {
      val branch = BranchFacts(
          name = PLAN_BRANCH,
          hasLocal = true,
          hasRemote = false,
      )
      return makePlanFacts(
          task = makeBacklogPlanTask(),
          branch = branch,
          plan = PLAN_TEXT,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  fun makeSyncPlanFacts(sync: Sync): PlanFacts {
      return makePlanFacts(
          task = makeBacklogPlanTask(),
          branch = makeSyncPlanBranch(sync),
          plan = PLAN_TEXT,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  // Ветка в origin, локальная отстала, задача уже в Groomed — повтор плана.
  fun makeBehindGroomedPlanFacts(): PlanFacts {
      val task = makePlanTask(
          isOpen = true,
          isEpic = false,
          status = Status.GROOMED,
      )
      return makePlanFacts(
          task = task,
          branch = makeSyncPlanBranch(Sync.BEHIND),
          plan = PLAN_TEXT,
          parts = ISSUE_PARTS_PARTS,
      )
  }

  fun makePlanRefusal(text: String): Decision {
      return Decision.Refused(text = text)
  }

  fun makeNewPlanDecision(): Decision {
      val save = GitAction.SavePlan(
          branch = PLAN_BRANCH,
          slug = PLAN_SLUG,
          base = PLAN_DEV,
          message = PLAN_ADD_MESSAGE,
          isMovingLocal = false,
      )
      val move = GitHubAction.MoveCard(issue = PLAN_ISSUE, status = Status.GROOMED)
      return Decision.Proceed(
          actions = listOf(
              save,
              makePlanBodyEdit(),
              makePlanFileDelete(),
              move,
          ),
      )
  }

  fun makeUpdatedPlanDecision(): Decision {
      val save = GitAction.SavePlan(
          branch = PLAN_BRANCH,
          slug = PLAN_SLUG,
          base = PLAN_REMOTE_BRANCH,
          message = PLAN_UPDATE_MESSAGE,
          isMovingLocal = true,
      )
      return Decision.Proceed(
          actions = listOf(
              save,
              makePlanBodyEdit(),
              makePlanFileDelete(),
          ),
          notes = listOf(element = PLAN_ALREADY_GROOMED),
      )
  }

  private fun makePlanBodyEdit(): GitHubAction.EditIssueBody {
      return GitHubAction.EditIssueBody(issue = PLAN_ISSUE, body = ISSUE_PARTS_MERGED)
  }

  private fun makePlanFileDelete(): FileAction.DeleteFile {
      return FileAction.DeleteFile(path = PLAN_PATH)
  }

  private fun makeSyncPlanBranch(sync: Sync): BranchFacts {
      return BranchFacts(
          name = PLAN_BRANCH,
          hasLocal = true,
          hasRemote = true,
          sync = sync,
      )
  }

  private fun makePlanTask(
      isOpen: Boolean,
      isEpic: Boolean,
      status: Status,
  ): TaskFacts {
      return TaskFacts(
          number = PLAN_ISSUE,
          isOpen = isOpen,
          isEpic = isEpic,
          openBlockers = emptyList(),
          status = status,
      )
  }

  private fun makePlanFacts(
      task: TaskFacts,
      branch: BranchFacts,
      plan: String?,
      parts: String?,
  ): PlanFacts {
      return PlanFacts(
          task = task,
          body = ISSUE_PARTS_BODY,
          branch = branch,
          plan = plan,
          parts = parts,
      )
  }
  ```
  ```kotlin
  // PlanFactsSpec.kt
  package io.github.nakulov.standards.task.plan

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.fact.Sync
  import io.kotest.core.spec.style.BehaviorSpec

  class PlanFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "план: ${case.arg1}" },
          case(
              arg1 = "плана нет",
              arg2 = makeNoPlanFacts(),
              arg3 = makePlanRefusal(PLAN_NO_PLAN_TEXT),
          ),
          case(
              arg1 = "без заголовка",
              arg2 = makeUntitledPlanFacts(),
              arg3 = makePlanRefusal(PLAN_NO_TITLE_TEXT),
          ),
          case(
              arg1 = "нет файла частей",
              arg2 = makeNoPartsFacts(),
              arg3 = makePlanRefusal(PLAN_NO_PARTS_TEXT),
          ),
          case(
              arg1 = "задача закрыта",
              arg2 = makeClosedPlanFacts(),
              arg3 = makePlanRefusal(PLAN_CLOSED_TEXT),
          ),
          case(
              arg1 = "эпик",
              arg2 = makeEpicPlanFacts(),
              arg3 = makePlanRefusal(PLAN_EPIC_TEXT),
          ),
          case(
              arg1 = "ветка открыта в копии",
              arg2 = makeOpenedPlanFacts(),
              arg3 = makePlanRefusal(PLAN_OPENED_TEXT),
          ),
          case(
              arg1 = "локальная не отправлена",
              arg2 = makeNotPushedPlanFacts(),
              arg3 = makePlanRefusal(PLAN_NOT_PUSHED_TEXT),
          ),
          case(
              arg1 = "локальная впереди",
              arg2 = makeSyncPlanFacts(Sync.AHEAD),
              arg3 = makePlanRefusal(PLAN_AHEAD_TEXT),
          ),
          case(
              arg1 = "локальная разошлась",
              arg2 = makeSyncPlanFacts(Sync.DIVERGED),
              arg3 = makePlanRefusal(PLAN_DIVERGED_TEXT),
          ),
          case(
              arg1 = "раздела нет в теле",
              arg2 = makeUnknownSectionPlanFacts(),
              arg3 = makePlanRefusal(ISSUE_PARTS_UNKNOWN_MESSAGE),
          ),
          case(
              arg1 = "ветки нет, задача в Backlog",
              arg2 = makeNewPlanFacts(),
              arg3 = makeNewPlanDecision(),
          ),
          case(
              arg1 = "локальная отстала, задача в Groomed",
              arg2 = makeBehindGroomedPlanFacts(),
              arg3 = makeUpdatedPlanDecision(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decidePlan(makePlanRequest())
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*PlanFactsSpec*'` — падает: `Unresolved reference: PlanRequest`
- [ ] 3. Минимальный код:
  ```kotlin
  // PlanRequest.kt
  package io.github.nakulov.standards.task.plan

  import io.github.nakulov.standards.task.git.BranchName

  /** Аргументы `task plan`: ветка плана [branch] и файл частей задачи [partsPath] — абсолютный путь. */
  data class PlanRequest(
      val branch: BranchName,
      val partsPath: String,
  ) {

      val planPath: String
          get() = "plans/${branch.slug}.md"
  }
  ```
  ```kotlin
  // PlanFacts.kt
  package io.github.nakulov.standards.task.plan

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.FileAction
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.Sync
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.lifecycle.TaskLifecycle
  import io.github.nakulov.standards.task.cli.TaskError

  private const val TITLE_PREFIX = "# "
  private const val ORIGIN = "origin/"
  private const val BASE = "origin/dev"
  private const val ADD = "Добавить"
  private const val UPDATE = "Обновить"

  /**
   * Факты `task plan`: [task] — задача, [body] — её тело, [branch] — ветка плана после `git fetch`; [plan] — текст
   * плана, [parts] — файл частей, `null` — файла нет.
   */
  data class PlanFacts(
      val task: TaskFacts,
      val body: String,
      val branch: BranchFacts,
      val plan: String? = null,
      val parts: String? = null,
  )

  /**
   * Утверждённый план — в ветку задачи в `origin`, части — в тело задачи, локальный план удаляется, задача из Backlog —
   * в Groomed. Отказ: нет плана, заголовка или частей; задача закрыта или эпик; ветка открыта в копии или локальная не
   * сведена с `origin`; части не ложатся в тело.
   */
  fun PlanFacts.decidePlan(request: PlanRequest): Decision {
      val refusal = findFileRefusal(request) ?: findTaskRefusal() ?: findBranchRefusal()
      return if (refusal != null) Decision.Refused(text = refusal) else decideMerge(request)
  }

  private fun PlanFacts.findFileRefusal(request: PlanRequest): String? {

      return when {
          plan == null -> "нет ${request.planPath} — сначала напишите план"
          findTitle() == null -> "в ${request.planPath} нет строки «# название»"
          parts == null -> "нет файла частей ${request.partsPath}"
          else -> null
      }
  }

  private fun PlanFacts.findTaskRefusal(): String? {
      return when {
          !task.isOpen -> "#${task.number} закрыта"
          task.isEpic -> "#${task.number} — эпик: план — на подзадачу"
          else -> null
      }
  }

  // Локальная впереди или разошлась — перевод на коммит плана стёр бы её коммиты.
  private fun PlanFacts.findBranchRefusal(): String? {
      val name = branch.name
      return when {
          branch.openedAt != null -> "ветка $name открыта в ${branch.openedAt} — выполнение начато, " +
              "план правит исполнитель"
          branch.hasLocal && !branch.hasRemote -> "локальная $name не отправлена в origin — отправьте её или удалите"
          branch.sync == Sync.AHEAD -> "локальная $name впереди $ORIGIN$name — отправьте её: git push"
          branch.sync == Sync.DIVERGED -> "локальная $name расходится с $ORIGIN$name — сведите вручную"
          else -> null
      }
  }

  private fun PlanFacts.findTitle(): String? {
      return plan?.lines()
          ?.firstOrNull { line -> line.startsWith(prefix = TITLE_PREFIX) }
          ?.removePrefix(prefix = TITLE_PREFIX)
          ?.trim()
  }

  // Части не ложатся в тело — отказ IssueParts; иначе план, тело, локальная копия и переход по таблице groomed.
  private fun PlanFacts.decideMerge(request: PlanRequest): Decision {
      val merged = try {
          mergeBody(request)
      } catch (error: TaskError.Refusal) {
          return Decision.Refused(text = error.message.orEmpty())
      }
      // Таблица groomed не отказывает: из Backlog — перевод, из другого статуса — заметка.
      val status = TaskLifecycle.decideOnGroomed(task.number, task.status) as Decision.Proceed
      val actions = listOf(
          createSavePlan(request),
          GitHubAction.EditIssueBody(issue = task.number, body = merged),
          FileAction.DeleteFile(path = request.planPath),
      )
      return Decision.Proceed(actions = actions + status.actions, notes = status.notes)
  }

  private fun PlanFacts.mergeBody(request: PlanRequest): String {
      return IssueParts.merge(
          body = body,
          parts = parts.orEmpty(),
          planLine = "План: ветка `${branch.name}`, `${request.planPath}`",
      )
  }

  // Ветка уже в origin — план поверх неё; нет — от origin/dev. Локальная есть — переводится на результат.
  private fun PlanFacts.createSavePlan(request: PlanRequest): GitAction.SavePlan {
      val name = branch.name
      val verb = if (branch.hasRemote) UPDATE else ADD
      return GitAction.SavePlan(
          branch = name,
          slug = request.branch.slug,
          base = if (branch.hasRemote) "$ORIGIN$name" else BASE,
          message = "$verb план: ${findTitle().orEmpty()}",
          isMovingLocal = branch.hasLocal,
      )
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*PlanFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог покрытия 100)
- [ ] 6. Коммит — тест и код вместе

### Задача 11: сбор фактов `plan`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/plan/PlanRequest.kt` — `collectPlanFacts`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/plan/PlanRequestSpec.kt` — порядок чтения; данные — `PlanFactsSpecData.kt`

- [ ] 1. Падающий тест: задача, тело, ветка, план, части — по порядку
  ```kotlin
  // PlanRequestSpec.kt
  package io.github.nakulov.standards.task.plan

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class PlanRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { findFileText(PLAN_PATH) } returns PLAN_TEXT
          every { findFileText(PLAN_PARTS_PATH) } returns ISSUE_PARTS_PARTS
          every { getTask(PLAN_ISSUE) } returns makeBacklogPlanTask()
          every { getIssueBody(PLAN_ISSUE) } returns ISSUE_PARTS_BODY
          every { getBranch(PLAN_BRANCH) } returns makeNewPlanBranch()
      }

      given(name = "план задачи #53") {
          `when` {
              val facts = makePlanRequest().collectPlanFacts(source)
              then {
                  facts shouldBe makeNewPlanFacts()
                  verifySequence {
                      source.getTask(PLAN_ISSUE)
                      source.getIssueBody(PLAN_ISSUE)
                      source.getBranch(PLAN_BRANCH)
                      source.findFileText(PLAN_PATH)
                      source.findFileText(PLAN_PARTS_PATH)
                  }
              }
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*PlanRequestSpec*'` — падает: `Unresolved reference: collectPlanFacts`
- [ ] 3. Минимальный код — `PlanRequest.kt` после класса (импорт `io.github.nakulov.standards.fact.FactSource`):
  ```kotlin
  /** Факты решения [decidePlan] — все, без ветвлений: порядок отказов решает [decidePlan]. */
  fun PlanRequest.collectPlanFacts(source: FactSource): PlanFacts {
      return PlanFacts(
          task = source.getTask(branch.issue),
          body = source.getIssueBody(branch.issue),
          branch = source.getBranch(branch.toString()),
          plan = source.findFileText(planPath),
          parts = source.findFileText(partsPath),
      )
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*PlanRequestSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 12: Clikt-команда `plan` вместо обёртки, `Grooming` удалён
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/PlanCommand.kt` — разбор, `runDecision`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/PlanCommandSpec.kt`, `PlanCommandSpecData.kt` — разбор
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `providePlan`
- Изменить (удаление): `LegacyCliModule.kt` (строки `"plan" to …`), `FlowCommandModule.kt` (`providePlan`, импорты `PlanCommand`, `TaskDirectory`, `java.nio.file.Path`), `WorkspaceComponentSpec.kt` (`case(arg1 = PLAN_COMMAND),`), `WorkspaceComponentSpecData.kt` (`PLAN_COMMAND` и `, PlanCommand` в комментарии к `makeWorkDirectory`), бейзлайны
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PlanCommand.kt`, `Grooming.kt`; `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PlanCommandSpec.kt`, `PlanCommandSpecData.kt`, `GroomingSpec.kt`

- [ ] 1. Падающий тест: аргументы доходят до фактов (ветка long, путь частей, путь плана); неверные — `UsageError`; неверный slug — сбой
  ```kotlin
  // PlanCommandSpecData.kt
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.lifecycle.Status

  const val PLAN_COMMAND_ISSUE = 53
  const val PLAN_COMMAND_BRANCH = "long/53-commit-commands"
  const val PLAN_COMMAND_PLAN = "plans/commit-commands.md"
  const val PLAN_COMMAND_PARTS = "/work/parts.md"
  const val PLAN_COMMAND_RELATIVE_PARTS = "parts.md"
  const val PLAN_COMMAND_PARTS_TEXT = "## Отклонено\n- вариант — причина\n"
  const val PLAN_COMMAND_BODY = "## Проблема\nТекст.\n"
  const val PLAN_COMMAND_NO_PLAN_TEXT = "нет plans/commit-commands.md — сначала напишите план"

  fun makePlanArgs(): List<String> {
      return listOf(
          "53",
          "commit-commands",
          "--long",
          "--issue-parts",
          PLAN_COMMAND_PARTS,
      )
  }

  // Файл частей от папки -C (COMMAND_DIRECTORY): тот же /work/parts.md.
  fun makeRelativePlanArgs(): List<String> {
      return listOf(
          "53",
          "commit-commands",
          "--long",
          "--issue-parts",
          PLAN_COMMAND_RELATIVE_PARTS,
      )
  }

  fun makeNoPlanArgs(): List<String> {
      return emptyList()
  }

  fun makeWordIssuePlanArgs(): List<String> {
      return listOf(
          "abc",
          "commit-commands",
          "--issue-parts",
          PLAN_COMMAND_PARTS,
      )
  }

  fun makeNoPartsPlanArgs(): List<String> {
      return listOf("53", "commit-commands")
  }

  fun makeExtraPlanArgs(): List<String> {
      return listOf(
          "53",
          "commit-commands",
          "extra",
          "--issue-parts",
          PLAN_COMMAND_PARTS,
      )
  }

  fun makeBadSlugPlanArgs(): List<String> {
      return listOf(
          "53",
          "Bad_Slug",
          "--issue-parts",
          PLAN_COMMAND_PARTS,
      )
  }

  fun makePlanCommandTask(): TaskFacts {
      return TaskFacts(
          number = PLAN_COMMAND_ISSUE,
          isOpen = true,
          isEpic = false,
          openBlockers = emptyList(),
          status = Status.BACKLOG,
      )
  }

  fun makePlanCommandBranch(): BranchFacts {
      return BranchFacts(
          name = PLAN_COMMAND_BRANCH,
          hasLocal = false,
          hasRemote = false,
      )
  }
  ```
  ```kotlin
  // PlanCommandSpec.kt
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
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class PlanCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      // Плана нет — решение отказывает: проверяется разбор, а не решение.
      val source = mockk<FactSource> {
          every { getTask(PLAN_COMMAND_ISSUE) } returns makePlanCommandTask()
          every { getIssueBody(PLAN_COMMAND_ISSUE) } returns PLAN_COMMAND_BODY
          every { getBranch(PLAN_COMMAND_BRANCH) } returns makePlanCommandBranch()
          every { findFileText(PLAN_COMMAND_PLAN) } returns null
          every { findFileText(PLAN_COMMAND_PARTS) } returns PLAN_COMMAND_PARTS_TEXT
      }
      val executor = mockk<ActionExecutor>()
      val console = mockk<Console> {
          justRun { error(PLAN_COMMAND_NO_PLAN_TEXT) }
      }
      val workspace = mockk<WorkspaceComponent> {
          every { getFactSource() } returns source
          every { getActionExecutor() } returns executor
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val command = PlanCommand(component, console)
      command.context { obj = directory }

      // Путь частей — абсолютный и от папки -C: в факты идёт один и тот же /work/parts.md.
      withGivens(
          nameFn = { case -> "план long-ветки, плана в папке нет: ${case.arg1}" },
          case(arg1 = makePlanArgs()),
          case(arg1 = makeRelativePlanArgs()),
      ) { args ->
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(args)
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getTask(PLAN_COMMAND_ISSUE)
                      source.getIssueBody(PLAN_COMMAND_ISSUE)
                      source.getBranch(PLAN_COMMAND_BRANCH)
                      source.findFileText(PLAN_COMMAND_PLAN)
                      source.findFileText(PLAN_COMMAND_PARTS)
                      workspace.getActionExecutor()
                      console.error(PLAN_COMMAND_NO_PLAN_TEXT)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы plan: ${case.arg1}" },
          case(arg1 = makeNoPlanArgs()),
          case(arg1 = makeWordIssuePlanArgs()),
          case(arg1 = makeNoPartsPlanArgs()),
          case(arg1 = makeExtraPlanArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }

      // Slug не по правилам веток — сбой BranchName (код 2).
      shouldThrowExactlyTest<TaskError.Failure> {
          command.parse(makeBadSlugPlanArgs())
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :app:test --tests '*PlanCommandSpec*'` — падает: `Unresolved reference: PlanCommand` (старая `PlanCommand` — в другом пакете, `task.command`)
- [ ] 3. Минимальный код: команда, регистрация, удаления
  ```kotlin
  // PlanCommand.kt
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.arguments.argument
  import com.github.ajalt.clikt.parameters.options.flag
  import com.github.ajalt.clikt.parameters.options.option
  import com.github.ajalt.clikt.parameters.options.required
  import com.github.ajalt.clikt.parameters.types.int
  import io.github.nakulov.standards.task.git.BranchName
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.plan.PlanRequest
  import io.github.nakulov.standards.task.plan.collectPlanFacts
  import io.github.nakulov.standards.task.plan.decidePlan
  import java.nio.file.Path

  private const val PLAN_HELP = "<N> <slug> [--long] --issue-parts <файл> — план plans/<slug>.md в ветку задачи; " +
      "задача из Backlog — в Groomed"

  /**
   * `plan <N> <slug> [--long] --issue-parts <файл>`: утверждённый план — в ветку задачи, части — в тело задачи. Файл
   * частей — от папки `-C`. Неверные аргументы — ошибка Clikt (код 2), slug не по правилам веток — сбой [BranchName]
   * (код 2).
   */
  class PlanCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "plan") {

      private val directory: Path by requireObject()
      private val issue: Int by argument(name = "<N>").int()
      private val slug: String by argument(name = "<slug>")
      private val isLong: Boolean by option("--long", help = "ветка long/<N>-<slug>").flag()
      private val parts: String by option(
          "--issue-parts",
          metavar = "<файл>",
          help = "части плана для тела задачи",
      ).required()

      override fun help(context: Context): String {
          return PLAN_HELP
      }

      override fun run() {
          val branch = BranchName.of(
              issue = issue,
              slug = slug,
              long = isLong,
          )
          val request = PlanRequest(
              branch = branch,
              partsPath = directory.resolve(parts)
                  .toString(),
          )
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = request.collectPlanFacts(workspace.getFactSource())
              .decidePlan(request)
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }
  }
  ```
  `CliModule.kt` — после `provideGroomed`; импорт `io.github.nakulov.standards.task.cli.PlanCommand` — по алфавиту, между `…task.cli.Launch` и `…task.cli.SetupCommand`:
  ```kotlin
      @Provides
      @IntoSet
      fun providePlan(component: TaskComponent, console: Console): CoreCliktCommand {
          return PlanCommand(component, console)
      }
  ```
  Удаления:
  - `LegacyCliModule.kt` — две строки `"plan" to "<N> <slug> [--long] --issue-parts <файл> — …" + "в Groomed",`;
  - `FlowCommandModule.kt` — функция `providePlan` с аннотациями, импорты `io.github.nakulov.standards.task.command.PlanCommand`, `io.github.nakulov.standards.task.shell.TaskDirectory`, `java.nio.file.Path` (их использовала только `providePlan`); KDoc модуля: было «от groomed до final», стало «от start до final»;
  - `WorkspaceComponentSpec.kt` — `case(arg1 = PLAN_COMMAND),`; `WorkspaceComponentSpecData.kt` — `const val PLAN_COMMAND = "plan"`, `PLAN_COMMAND,` в `makeLegacyCommandNames()`, в комментарии к `makeWorkDirectory` было `(StageCommand, CommitCommand, PlanCommand)`, стало `(StageCommand, CommitCommand)`;
  - файлы `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PlanCommand.kt`, `Grooming.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PlanCommandSpec.kt`, `PlanCommandSpecData.kt`, `GroomingSpec.kt`;
  - `scripts/detekt-baseline-main.xml` — все строки `<ID>` с `PlanCommand.kt` (8 строк);
  - `scripts/detekt-baseline-test.xml` — все строки `<ID>` с `PlanCommandSpec.kt`, `PlanCommandSpecData.kt`, `GroomingSpec.kt`.
- [ ] 4. Запустить `./gradlew :app:test --tests '*PlanCommandSpec*' --tests '*TaskComponentSpec*' --tests '*WorkspaceComponentSpec*'` — `BUILD SUCCESSFUL` (справка `TASK_HELP` не меняется)
- [ ] 5. Запустить `./gradlew :app:check :scripts:check` и `grep -c -E 'GroomedCommand|PlanCommand|Grooming|IssueParts' scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `BUILD SUCCESSFUL`, `0` у обоих
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Команда plan работает по схеме ядра — `PlanFactsSpec`, `PlanRequestSpec`, `PlanCommandSpec` зелёные
- [ ] Крайние случаи обработаны: нет плана, заголовка, частей; закрыта, эпик; ветка открыта, не отправлена, впереди, разошлась; раздела нет; повтор плана; путь частей абсолютный и от папки `-C`; неверные аргументы и slug
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`; упал `koverVerify` модуля `:scripts` — ⚠️ остановиться и спросить
- [ ] Критерии цели из «Обзора» — по пунктам: `TaskComponentSpec` зелёный; `grep -c` по бейзлайнам — `0`; старые файлы удалены (`git ls-files scripts/src | grep -E 'GroomedCommand|PlanCommand|Grooming'` — пусто); `./gradlew check` зелёный
- [ ] Документация: `docs/commands/plan.md` — в PR 8

## PR 8: документы описывают команды после перевода
**Объём:** `docs/commands/groomed.md`, `docs/commands/plan.md` — поведение команд; `scripts/app/build.gradle.kts`, `scripts/ARCHITECTURE.md` — порог покрытия `:app` по замеру; 4 файла

### Задача 13: документы `groomed` и `plan`
- Изменить: `docs/commands/groomed.md:11` — ошибка разбора аргументов
- Изменить: `docs/commands/plan.md` — вывод, порядок проверок, отказы, коды

- [ ] 1. Тест: не применим — текст документа
- [ ] 2. —
- [ ] 3. Правки:
  `docs/commands/groomed.md:11`: было `1. Задан ровно один номер задачи. Иначе сбой (код 2) со строкой использования.`, стало `1. Задан ровно один номер задачи. Иначе ошибка разбора аргументов (код 2) — одной строкой, справка — \`task groomed --help\`.`

  `docs/commands/plan.md`:
  - строка 11: было `` - `--issue-parts <файл>` — части плана для тела задачи: каждая … `` — в конец строки дописать «Путь — от папки `-C`.»
  - строка 14: было `- план — коммит «Добавить план: <название>» в ветку; повтор — «Обновить план: <название>»; план не изменился — «план не изменился — коммита нет»;`, стало `- план — коммит «Добавить план: <название>» в ветку; повтор — «Обновить план: <название>»; план не изменился — коммита нет; печатается «plans/<slug>.md → <ветка>»;`
  - строки 19–29 «Что проверяет» — целиком, порядок по `decidePlan`:
    ```markdown
    ## Что проверяет
    1. Заданы `<N>`, `<slug>` и `--issue-parts <файл>`. Иначе ошибка разбора аргументов (код 2) — одной строкой, справка — `task plan --help`; slug не по правилам веток — сбой (код 2).
    2. Задача есть ровно на одной доске.
    3. Есть `plans/<slug>.md` с заголовком «# название» и файл частей.
    4. Задача открыта.
    5. Тип задачи не эпик.
    6. Ветка не открыта в рабочей папке (выполнение не начато).
    7. Локальная ветка плана, если есть, отправлена в `origin`, не впереди и не расходится с ним.
    8. Заголовки из файла частей есть в теле задачи, метки `<!-- план -->` парные.

    Задача, её тело и ветка (`git fetch`) читаются до проверок 3–8 — и тогда, когда плана нет.

    Сбой действия (код 2) останавливает команду на нём: план уже в ветке — повторить `task plan` (план не изменился — коммита нет); статус не сменился — `task groomed <N>`. Временная копия не удалилась — сбой с командой `git worktree remove --force <копия>`: удалить копию, затем повторить `task plan`.
    ```
  - строка 32: было ``Текст — как печатает `task`, с подстановками `<N>`, `<ветка>`, `<папка>`.``, стало ``Текст — как печатает `task`, с подстановками `<N>`, `<ветка>`, `<папка>`, `<slug>`, `<файл>`.``
  - таблица отказов: перед строкой `#<N> закрыта`:
    ```
    | `нет plans/<slug>.md — сначала напишите план` | плана нет в рабочей папке | написать план |
    | `в plans/<slug>.md нет строки «# название»` | у плана нет заголовка | добавить заголовок |
    | `нет файла частей <файл>` | нет файла из `--issue-parts` | проверить путь |
    ```
    после строки «не отправлена в origin»:
    ```
    | `локальная <ветка> впереди origin/<ветка> — отправьте её: git push` | у локальной ветки свои коммиты | `git push` ветки, затем `task plan` |
    ```
    строки «не на доске» и «на нескольких досках» — перед строкой «нет plans/<slug>.md» (порядок проверок)
- [ ] 4. —
- [ ] 5. Проверки языка не применимы — Markdown
- [ ] 6. Коммит

### Задача 14: порог покрытия `:app` по замеру
- Изменить: `scripts/app/build.gradle.kts:98` — `coverageMinBound`
- Изменить: `scripts/ARCHITECTURE.md:36` — порог `:app`

- [ ] 1. Тест: порог — сам проверка `koverVerify`; новый случай не нужен
- [ ] 2. Запустить `./gradlew :app:koverLog` — строка покрытия строк `:app` после перевода (замер `X`, процент)
- [ ] 3. Порог — замер с округлением вниз (KT-TEST-7): `scripts/app/build.gradle.kts:98` было `coverageMinBound = 45`, стало `coverageMinBound = <⌊X⌋>`; `scripts/ARCHITECTURE.md:36` было «`:app` — 45, замер после корня Clikt; поднимается переводом команд;», стало «`:app` — <⌊X⌋>, замер после перевода `groomed` и `plan`; поднимается переводом команд;». Замер ниже 45 — ⚠️ остановиться и спросить: порог не снижается
- [ ] 4. Запустить `./gradlew :app:koverVerify` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :app:check :repo-checks:test` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит

### Приёмка
- [ ] Документы описывают команды после перевода — `docs/commands/groomed.md`, `docs/commands/plan.md` совпадают со справкой и отказами (`PlanFacts.kt`)
- [ ] Порог `:app` — по замеру, `ARCHITECTURE.md` с ним согласован
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`

## Открыто
- нет

## После завершения
- Ручная проверка на тестовой задаче в Backlog (`<N>` — её номер, `<slug>` — английский slug):
  1. `task groomed <N>` — печатает `#<N> → Groomed`; повтор — `#<N> уже в «Groomed»`; `task groomed abc` — одна строка ошибки, код 2.
  2. Вернуть задачу в Backlog на доске; `plans/<slug>.md` с заголовком и файл частей; `task plan <N> <slug> --issue-parts <файл>` — печатает `plans/<slug>.md → task/<N>-<slug>`, `#<N>: тело задачи обновлено`, `plans/<slug>.md: локальная копия удалена`, `#<N> → Groomed`; ветка `task/<N>-<slug>` в `origin` с коммитом «Добавить план: …»; в теле задачи — строка «План: ветка …» и части между метками.
  3. Повтор `task plan` с тем же планом — коммита нет, задача остаётся в Groomed с заметкой.
