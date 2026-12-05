# task pr работает по схеме ядра

**Цель:** `task pr` и `task pr --ready` работают по схеме ядра: Clikt-разбор → `collectPrFacts` → `decidePr` → `runDecision`.
**Архитектура:** решение `pr` — чистая функция в `:core` над фактами (рабочая папка, PR ветки, база, текст PR, планы ветки, задача); побочные эффекты — действия областей `CheckAction` (новая), `GitAction`, `GitHubAction.PullRequestAction` (новая подобласть) с обработчиками в `:adapters`. Ссылку на новый PR знает только `gh` после выполнения: исполнитель отдаёт итог действия, `runDecision` печатает его после `report()`. Тело PR собирает `PrBody`, перенесённый в `:core`.
**Стек:** Kotlin, Clikt, Dagger 2, Kotest + KotestKit, MockK, Jimfs; модули `:core`, `:adapters`, `:app`, `:repo-checks`, `:scripts`.

---

## Ограничения
- Не трогать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/Publisher.kt`, `PullRequestDraft.kt`, `CheckRunner.kt`, `PlanArchive.kt`, `FinalCommand.kt` и их спеки — ими пользуется `task final`, переводит и удаляет их «Команда final по схеме ядра» (#209). Исключение: `Publisher.kt` после задачи 2 берёт `PrBody` из `:core` без правки файла — пакет тот же.
- Не трогать ресурс `scripts/src/test/resources/pr/body.md` — его читает `PullRequestDraftSpecData` (до #209).
- `:core` — без `File`, `Path`, процессов; порог покрытия `:core` — 100 (`scripts/ARCHITECTURE.md`).
- Тесты — только моки своих интерфейсов (`mockk`) и Jimfs: без `System.*`, файлов на диске и процессов (эпик #107). Исключение банка — `:repo-checks` (спеки содержимого репозитория, «Вне стандарта» с причиной, как `FindRepoArchitectureErrors.kt`).
- Без `@Suppress`.
- Бейзлайны detekt `:scripts` только уменьшаются.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: команда `pr` в `:app` по схеме ядра; запрос, факты и решение `pr` в `:core`; действия проверки, уборки плана и PR с обработчиками; исполнитель отдаёт итог действия (ссылку на PR); `PrBody` — в `:core`.
- Какую проблему решает, что даёт: решение `pr` проверяется данными в `:core`, а не моками `Git`, `Issues`, `PullRequests`, `CheckRunner`; отказ «PR уже слит» — до push; старая `PrCommand` и её записи бейзлайна уходят.
- Как встраивается: Clikt-команда `PrCommand` — в наборе `@IntoSet` вместо обёртки `LEGACY_USAGES["pr"]` и `FlowCommandModule.providePr`; обработчики — через `AdapterActionExecutor`; новый факт `getAddedPaths` — в `GitFactSource`.
- Критерии цели:
  - `task pr` разбирает аргументы Clikt-командой и вызывает `collectPrFacts` → `decidePr` → `runDecision`;
  - PR ветки уже слит — отказ до любых действий, ветка не отправляется;
  - проверка `--check` упала — отказ обработчика `RunCheck`, код 1;
  - после создания или обновления PR печатается ссылка на него;
  - тест набора команд против `task --help` (`TaskComponentSpec`) зелёный;
  - в бейзлайнах `:scripts` нет записей `PrCommand*` и `PrBody*`;
  - `./gradlew build` зелёный.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PrCommand.kt` — старая команда: разбор, `--ready`, вызов `Publisher`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/Publisher.kt` — проверки, уборка плана, push, создание или обновление PR (остаётся для `final`);
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/PrBody.kt` — тело PR из текста по шаблону;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/RunDecision.kt` — оболочка решения;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/FlowCommandModule.kt:21` — `providePr`; `LegacyCliModule.kt:17` — справка `"pr"`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/ActionExecutor.kt:12` — `perform(action)`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/PullRequests.kt:16` — `create`, `edit`, `ready`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitRepository.kt:54` — `addedPaths(base)`; `GitCommits.kt:82` — `removeAndCommit(paths, message)`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt` — `findNotTaskBranchRefusal`, `findUncommittedRefusal`, `findMissingPullRequestRefusal`, `findMergedPullRequestRefusal`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycle.kt:82` — `decideOnPullRequestReady`.
- Паттерны: образец — перевод `done` (#317): `core/.../task/done/DoneRequest.kt` (запрос + `collect…`), `DoneFacts.kt` (факты + `decide…`), `app/.../cli/DoneCommand.kt`, спеки `DoneRequestSpec` (`verifySequence`), `DoneFactsSpec` (`withGivens` + `shouldReturnTest`), `DoneCommandSpec`; подобласть действий со своим обработчиком — `GitHubAction.RepositorySetupAction` → `RepositorySetupActionHandler`; отказ из чистой функции → `Decision.Refused` — `PlanFacts.kt:83` (`decideMerge`).
- Зависимости: `TaskError.Refusal` (код 1) переводит в код выхода `TaskLauncher.kt:31`; `PullRequests` — класс, мокается `mockk`.

## Структура файлов
PR 1 — исполнитель отдаёт итог действия:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/ActionExecutor.kt:12` — `perform(action): String?`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:24` — возвращает `null`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/RunDecision.kt:24` — печатает итог после `report()`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/RunDecisionSpec.kt`, `RunDecisionSpecData.kt` — случай итога
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/DoneCommandSpec.kt:64`, `StartCommandSpec.kt:39`, `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpec.kt:28` — заглушка `perform` возвращает `null`

PR 2 — тело PR собирается в ядре:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/github/PrBody.kt` — тело PR из текста по шаблону (по банку)
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/github/PrBodySpec.kt`, `PrBodySpecData.kt` — случаи тела
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/PrBody.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/github/PrBodySpec.kt`, `PrBodySpecData.kt`, `scripts/src/test/resources/pr/composed.md`, `no-link.md`, `no-automatic.md`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/github/StageBodySpecData.kt` — сюда переезжает `makeResource` (им пользуется `StageBodySpec` — пакет и имя те же)
- Изменить: `scripts/build.gradle.kts:25` — убрать свойство `task.prTemplate`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи `PrBody*`
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/ComposeRepoTemplateBody.kt` — тело PR из настоящего шаблона репозитория
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/PullRequestTemplateSpec.kt` — шаблон PR и `task pr` согласованы
- Изменить: `scripts/repo-checks/build.gradle.kts` — `testImplementation(projects.core)`, вход — шаблон PR

PR 3 — PR создаётся, обновляется и уходит в ревью действиями:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt` — подобласть `PullRequestAction`: `CreatePullRequest`, `UpdatePullRequest`, `MarkPullRequestReady`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — строки действий PR
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/PullRequestActionHandler.kt` — действия PR через `gh`; итог — ссылка
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/PullRequestActionHandlerSpec.kt`, `PullRequestActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:20` — маршрут `PullRequestAction`, итог
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt` — маршрут
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt` — итог обработчика GitHub
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt` — итог

PR 4 — проверка перед PR — действие:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/CheckAction.kt` — область проверок: `RunCheck`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/CheckActionSpec.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/CheckActionHandler.kt` — `sh -c`, отказ при провале
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/CheckActionHandlerSpec.kt`, `CheckActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt` — область проверок
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt`

PR 5 — план уходит из ветки:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt` — `getAddedPaths(base)`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt` — реализация
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt`, `GitFactsSpecData.kt`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitAction.kt` — `ArchivePlans`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitActionSpec.kt`, `GitActionSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitActionHandler.kt` — копия в `plans/done`, удаление коммитом
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/ArchivePlansHandlerSpec.kt`, `ArchivePlansHandlerSpecData.kt` — отдельная спека: `GitActionHandlerSpec` упёрся в `LargeClass`

PR 6 — решение pr в ядре:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PlanFile.kt` — план ветки: путь, текст, заголовок
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/pr/PlanFileSpec.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PrRequest.kt` — запрос и `collectPrFacts`; вход: `PrRequest.collectPrFacts(source: FactSource): PrFacts`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PrFacts.kt` — факты и `decidePr`; вход: `PrFacts.decidePr(request: PrRequest): Decision`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/pr/PrRequestSpec.kt`, `PrFactsSpec.kt`, `PrFactsSpecData.kt`
- Изменить: `docs/commands/pr.md` — проверки и отказы по новому решению

PR 7 — команда pr в :app:
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/PrCommand.kt` — Clikt-разбор в `PrRequest`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/PrCommandSpec.kt`, `PrCommandSpecData.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `providePr` `@IntoSet`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/FlowCommandModule.kt` — без `providePr`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt` — без `"pr"`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — без `pr`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PrCommand.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PrCommandSpec.kt`, `PrCommandSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи `PrCommand*`

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга #164 — форма команды `<Команда>Request` / `<Команда>Facts` / `collect…` / `decide…` в `:core`, Clikt-команда в `:app` только разбирает и зовёт `runDecision`.
- Решения:
  - одно решение публикации: `ArchivePlans` (только PR в `dev` с `Closes` и есть планы) → `RunCheck` по порядку → `PushBranch` → `CreatePullRequest` или `UpdatePullRequest` по факту PR — порядок старого `Publisher`; `--ready` — `MarkPullRequestReady` + статус по `TaskLifecycle.decideOnPullRequestReady`;
  - отказ «PR уже слит» — в решении до push (поведение меняется, #208 п. 6);
  - `ActionExecutor.perform(action): String?` — итог действия, который знает только внешний мир (ссылка на новый PR); печатает его `runDecision` после `report()` — печать остаётся в оболочке (#165) — изменено при плане, решение пользователя;
  - действия PR — подобласть `GitHubAction.PullRequestAction` со своим обработчиком `PullRequestActionHandler`: только у неё есть итог, остальные обработчики остаются без результата;
  - `RunCheck` — новая область `CheckAction` (не git и не GitHub); провал — `TaskError.Refusal` обработчика (код 1);
  - `PrBody` переносится в `:core` тем же пакетом и именем: `Publisher` (`final`) берёт его оттуда без правки; переписан по банку, записи бейзлайна уходят; сверка с настоящим шаблоном PR — спекой `:repo-checks` — изменено при плане, решение пользователя;
  - `PrBody` без строки «**Автоматически:**» бросает `TaskError.Refusal` вместо `Failure`: решение `pr` переводит его в `Decision.Refused` (как `decideMerge` плана); у `task final` тот же текст — теперь код 1 вместо 2;
  - нет файла `--body-file` — отказ решения (код 1) вместо сбоя (код 2): файл читает факт `findFileText`, Clikt файлов не читает; путь — от папки `-C`, как у `plan --issue-parts`;
  - `--ready`: задача читается при открытом PR — и для `Part of` (раньше доска не читалась): таблице `pr --ready` нужен статус; задача не на доске — отказ адаптера доски (код 1) и для `Part of`;
  - «не ветка задачи» — текст `Rules.findNotTaskBranchRefusal` без «…» (#208 п. 7);
  - `Publisher`, `PullRequestDraft`, `CheckRunner`, `PlanArchive` остаются до #209 — ими пользуется `final` — изменено при плане, решение пользователя (объём «только файлы pr»): #208 п. 7 предполагал удаление здесь; критерий «в бейзлайнах нет записей файлов `pr`» сужен до `PrCommand*` и `PrBody*` — записи `Publisher`, `PullRequestDraft`, `CheckRunner`, `PlanArchive` уходят в #209.
- Как вписывается в систему: новые обработчики — `@Inject constructor`, Dagger собирает их без модулей; `AdapterActionExecutor` — новая ветка области `CheckAction`.
- Обратная совместимость: не нужна — внутренний контракт `ActionExecutor` меняется вместе со всеми вызывающими; поведение `task pr` для пользователя — по `docs/commands/pr.md`.
- Запасной: ссылка без итога исполнителя — `report()` без ссылки, ссылку берёт `gh pr view --json url` — переходим, если смена контракта `perform` ломает `setup` способом, который не чинится заглушкой в спеке.
- Отклонено:
  - ссылка без итога исполнителя — вывод беднее: человеку и скиллам нужен лишний шаг;
  - ссылка только при обновлении — ссылка пропадает как раз у первого запуска;
  - чистая копия `PrBody` в `:core` при старом в `:scripts` — дубль кода до #209, бейзлайн не уменьшается;
  - перенос `PrBody` без сверки с шаблоном — правка шаблона PR снова может молча сломать тело (#41);
  - `RunCheck` в области `GitAction` — проверка не git: область — по смыслу, не по удобству.

## Технические детали
- Структуры данных:
  - `PrRequest` — `sealed interface`: `Publish(title, bodyPath, checks, isPart)`, `data object Ready`;
  - `PrFacts(workspace, plans = emptyList(), pullRequest?, task?, base?, body?)`;
  - `PlanFile(path, text?)`: `isPlanPath(path)` — `.md` прямо в `plans/`; `findTitle()` — «# …» или имя файла;
  - `CheckAction.RunCheck(command)`; `GitAction.ArchivePlans(paths, doneFolder, message)`;
  - `GitHubAction.PullRequestAction`: `CreatePullRequest(base, head, title, body)`, `UpdatePullRequest(number, head, title, body)`, `MarkPullRequestReady(number, head)`.
- Параметры и форматы: связь — `Closes #<N>`, если нет `--part` и база `dev`; иначе `Part of #<N>`; база — `BranchFacts.base` ветки, нет — `dev`; планы — `getAddedPaths("origin/dev")` + `PlanFile.isPlanPath`; копия планов — `<mainRoot>/plans/done`; сообщение уборки — «Убрать план: <заголовки через «; »>».
- Поток обработки: `PrCommand.run` → `PrRequest` → `collectPrFacts` (рабочая папка; не ветка задачи или long — стоп; PR ветки; публикация — база, планы при `Closes`, текст PR; `--ready` — задача при открытом PR) → `decidePr` → `runDecision` (заметки, затем действия: `perform`, `report()`, итог).

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: исполнитель отдаёт итог действия
  - [x] Задача 1: `perform` возвращает итог, `runDecision` печатает его
  - [x] Приёмка
- PR 2: тело PR собирается в ядре
  - [x] Задача 2: `PrBody` в `:core`
  - [x] Задача 3: шаблон PR сверяется в `:repo-checks`
  - [x] Приёмка
- PR 3: PR создаётся, обновляется и уходит в ревью действиями
  - [x] Задача 4: действия PR в ядре
  - [x] Задача 5: обработчик действий PR и маршрут итога
  - [x] Приёмка
- PR 4: проверка перед PR — действие
  - [x] Задача 6: действие `RunCheck` в ядре
  - [x] Задача 7: обработчик проверок
  - [x] Приёмка
- PR 5: план уходит из ветки
  - [x] Задача 8: факт добавленных в ветке файлов
  - [x] Задача 9: действие `ArchivePlans` в ядре
  - [x] Задача 10: обработчик `ArchivePlans`
  - [x] Приёмка
- PR 6: решение pr в ядре
  - [x] Задача 11: план ветки `PlanFile`
  - [x] Задача 12: запрос и сбор фактов `pr`
  - [x] Задача 13: решение `decidePr`
  - [x] Задача 14: `docs/commands/pr.md` по решению
  - [x] Приёмка
- PR 7: команда pr в :app
  - [x] Задача 15: Clikt-команда `PrCommand`
  - [x] Задача 16: `pr` в наборе команд, старая команда удалена
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task pr` и `task pr --ready` на тестовой задаче;
- задача «Команда final по схеме ядра» (#209): удалить `Publisher`, `PullRequestDraft`, `CheckRunner`, `PlanArchive`, ресурс `pr/body.md`; `final` — на действия этого плана.

## PR 1: исполнитель отдаёт итог действия
**Объём:** `ActionExecutor`, `AdapterActionExecutor`, `RunDecision` и спеки, которые заглушают `perform`; ≈ 8 файлов

### Задача 1: `perform` возвращает итог, `runDecision` печатает его
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/ActionExecutor.kt:12` — `perform(action): String?`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:24` — `return null`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/RunDecision.kt` — печать итога
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/RunDecisionSpec.kt`, `RunDecisionSpecData.kt` — случай итога
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/DoneCommandSpec.kt:64`, `StartCommandSpec.kt:39`, `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpec.kt:28` — заглушки

- [x] 1. Падающий тест: действие с итогом — итог строкой после `report()`.
  В `RunDecisionSpecData.kt` после `MOVE_FAILURE_MESSAGE`:
  ```kotlin
  const val DECISION_RESULT = "https://github.com/owner/repo/pull/318"
  ```
  `RunDecisionSpec.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.ProgramResult
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.action.ActionExecutor
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.kotest.matchers.types.shouldBeSameInstanceAs
  import io.mockk.confirmVerified
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class RunDecisionSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val executor = mockk<ActionExecutor>()
      val console = mockk<Console>(relaxUnitFun = true)

      given(name = "отказ") {
          `when` {
              val result = shouldThrow<ProgramResult> {
                  runDecision(
                      makeRefused(),
                      executor,
                      console,
                  )
              }
              then {
                  result.statusCode shouldBe 1
                  verifySequence { console.error(REFUSED_TEXT) }
                  confirmVerified(executor)
              }
          }
      }

      given(name = "два действия с заметкой") {
          every { executor.perform(makeMove()) } returns null
          every { executor.perform(makeNextMove()) } returns null
          `when` {
              runDecision(
                  makeProceedWithNote(),
                  executor,
                  console,
              )
              then {
                  verifySequence {
                      console.line(NOTE)
                      executor.perform(makeMove())
                      console.line(MOVED_REPORT)
                      executor.perform(makeNextMove())
                      console.line(NEXT_MOVED_REPORT)
                  }
              }
          }
      }

      given(name = "действие с итогом: итог — строкой после report()") {
          every { executor.perform(makeMove()) } returns DECISION_RESULT
          every { executor.perform(makeNextMove()) } returns null
          `when` {
              runDecision(
                  makeProceed(),
                  executor,
                  console,
              )
              then {
                  verifySequence {
                      executor.perform(makeMove())
                      console.line(MOVED_REPORT)
                      console.line(DECISION_RESULT)
                      executor.perform(makeNextMove())
                      console.line(NEXT_MOVED_REPORT)
                  }
              }
          }
      }

      given(name = "второе действие упало") {
          val failure = makeMoveFailure()
          every { executor.perform(makeMove()) } returns null
          every { executor.perform(makeNextMove()) } throws failure
          `when` {
              val error = shouldThrow<TaskError.Failure> {
                  runDecision(
                      makeProceed(),
                      executor,
                      console,
                  )
              }
              then {
                  error shouldBeSameInstanceAs failure
                  verifySequence {
                      executor.perform(makeMove())
                      console.line(MOVED_REPORT)
                      executor.perform(makeNextMove())
                  }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*RunDecisionSpec*'` — падает: `Type mismatch` / `Argument type mismatch: actual type is 'String', but 'Unit' was expected` в `returns DECISION_RESULT` (у `perform` нет результата)
- [x] 3. Минимальный код: контракт порта, исполнитель, оболочка, заглушки спек.
  `ActionExecutor.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.action

  /**
   * Исполнитель действий решения — один на все команды; реализация — в `:adapters`. Не печатает: что напечатать и
   * выполнять ли действие, решает вызывающий.
   */
  interface ActionExecutor {

      /**
       * Выполняет [action] во внешнем мире. Итог — строка, которую внешний мир даёт только после выполнения (ссылка на
       * новый PR); нет — `null`.
       */
      fun perform(action: Action): String?
  }
  ```
  `AdapterActionExecutor.kt` — функция `perform`:
  ```kotlin
      // Action — не sealed (области в своих файлах, KT-NAME-3): тип без обработчика ловится здесь, а не компилятором.
      override fun perform(action: Action): String? {
          when (action) {
              is GitHubAction -> gitHub.perform(action)

              is GitAction -> git.perform(action)

              is BranchAction -> branch.perform(action)

              is FileAction -> file.perform(action)

              else -> throw TaskError.Failure(
                  message = "нет обработчика действия «${action.describe()}» — область без обработчика в " +
                      "AdapterActionExecutor",
              )
          }
          // У действий этих областей итога нет.
          return null
      }
  ```
  `RunDecision.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.ProgramResult
  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.action.Decision

  /**
   * Общая оболочка решения команды: отказ — строка в stderr и код 1 ([ProgramResult]); иначе — заметки, затем действия
   * по порядку: исполнитель выполняет, оболочка печатает `report()` и итог действия, если он есть. Сбой (код 2) бросают
   * адаптеры, его ловит [TaskLauncher]: выполнение останавливается на упавшем действии, отката нет — повтор команды
   * заново читает факты.
   */
  fun runDecision(
      decision: Decision,
      executor: ActionExecutor,
      console: Console,
  ) {
      when (decision) {
          is Decision.Refused -> {
              console.error(decision.text)
              throw ProgramResult(statusCode = 1)
          }

          is Decision.Proceed -> {
              decision.notes.forEach { note -> console.line(note) }
              decision.actions.forEach { action ->
                  performAction(
                      action,
                      executor,
                      console,
                  )
              }
          }
      }
  }

  // Итог — строкой после report(): ссылку на новый PR внешний мир даёт только после выполнения.
  private fun performAction(
      action: Action,
      executor: ActionExecutor,
      console: Console,
  ) {
      val result = executor.perform(action)
      console.line(action.report())
      result?.let { line -> console.line(line) }
  }
  ```
  `DoneCommandSpec.kt:64` — `justRun { executor.perform(any()) }` → `every { executor.perform(any()) } returns null`; импорт `io.mockk.justRun` — удалить (больше не используется).
  `StartCommandSpec.kt:39` — `val executor = mockk<ActionExecutor>(relaxUnitFun = true)` →
  ```kotlin
      val executor = mockk<ActionExecutor> {
          every { perform(any()) } returns null
      }
  ```
  `SetupRunnerSpec.kt:28` — `justRun { perform(any()) }` → `every { perform(any()) } returns null` (импорт `justRun` остаётся: им заглушена `console`).
- [x] 4. Запустить `./gradlew :app:test --tests '*RunDecisionSpec*' --tests '*DoneCommandSpec*' --tests '*StartCommandSpec*' --tests '*SetupRunnerSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: итог действия печатается строкой после `report()`, `null` — ничего
- [x] Крайние случаи обработаны: упавшее действие — итог не печатается, следующее не выполняется
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: тело PR собирается в ядре
**Объём:** `PrBody` в `:core` по банку, сверка шаблона в `:repo-checks`, записи бейзлайна; ≈ 10 файлов (удаления не считаются)

### Задача 2: `PrBody` в `:core`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/github/PrBody.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/github/PrBodySpec.kt`, `PrBodySpecData.kt`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/PrBody.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/github/PrBodySpec.kt`, `PrBodySpecData.kt`, `scripts/src/test/resources/pr/composed.md`, `scripts/src/test/resources/pr/no-link.md`, `scripts/src/test/resources/pr/no-automatic.md`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/github/StageBodySpecData.kt` — `makeResource`
- Изменить: `scripts/build.gradle.kts:25`, `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`

- [x] 1. Падающий тест: тело PR — связь, проверки, вырезанные подсказки, отказ без «**Автоматически:**».
  `PrBodySpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  const val PR_BODY_PART_OF_LINK = "Part of #13"
  const val PR_BODY_CLOSES_LINK = "Closes #13"
  const val PR_BODY_QUOTED_LINK = "Closes #41"
  const val PR_BODY_CHECK = "./gradlew :core:test"
  const val PR_BODY_TEXT = "<!-- Заголовок — что стало. -->\nCloses #\n<!-- Задача в одном PR — Closes #N. -->\n\n" +
      "## Что меняет PR\n\nКоманда `task pr`.\n\n## Проверки\n" +
      "**Автоматически:** <!-- заполняет task pr: команды и результат -->\n**Вручную:**\n- [ ] Черновик открыт.\n"
  const val PR_BODY_COMPOSED = "Part of #13\n\n## Что меняет PR\n\nКоманда `task pr`.\n\n## Проверки\n" +
      "**Автоматически:**\n- `./gradlew :core:test` — прошла\n**Вручную:**\n- [ ] Черновик открыт.\n"
  const val PR_BODY_NO_CHECKS = "Closes #13\n\n## Что меняет PR\n\nКоманда `task pr`.\n\n## Проверки\n" +
      "**Автоматически:** нет\n**Вручную:**\n- [ ] Черновик открыт.\n"

  // Подсказка между пустыми строками: одна пустая строка остаётся.
  const val PR_BODY_NO_LINK_TEXT = "## Что меняет PR\n\n<!-- подсказка -->\n\nБез заготовки связи.\n\n## Проверки\n" +
      "**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"
  const val PR_BODY_NO_LINK = "Closes #13\n## Что меняет PR\n\nБез заготовки связи.\n\n## Проверки\n" +
      "**Автоматически:** нет\n**Вручную:**\n- [ ] Нет.\n"

  // Остаются: комментарий внутри строки, в `коде`, в блоке ```, с текстом после -->, без -->; многострочный — вырезается.
  const val PR_BODY_QUOTED_TEXT = "Closes #\n<!-- подсказка\nна две строки -->\n\n## Что меняет PR\n\n" +
      "Заготовка `<!-- - что — почему -->` в шаблоне. <!-- не вся строка -->\n<!-- подсказка --> и текст после\n\n" +
      "```\n<!-- пример из шаблона -->\n```\n\n## Проверки\n**Автоматически:** <!-- заполняет task pr -->\n" +
      "**Вручную:**\n- [ ] Нет.\n<!-- без конца\n"
  const val PR_BODY_QUOTED = "Closes #41\n\n## Что меняет PR\n\n" +
      "Заготовка `<!-- - что — почему -->` в шаблоне. <!-- не вся строка -->\n<!-- подсказка --> и текст после\n\n" +
      "```\n<!-- пример из шаблона -->\n```\n\n## Проверки\n**Автоматически:** нет\n**Вручную:**\n- [ ] Нет.\n" +
      "<!-- без конца\n"
  const val PR_BODY_NO_AUTOMATIC_TEXT = "## Что меняет PR\n\nБез раздела проверок.\n"
  const val PR_BODY_NO_AUTOMATIC_MESSAGE = "в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR"

  fun makePrBodyChecks(): List<String> {
      return listOf(element = PR_BODY_CHECK)
  }
  ```
  `PrBodySpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.style.BehaviorSpec

  class PrBodySpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "тело PR: ${case.arg1}" },
          case(
              arg1 = "связь Part of и проверка, подсказки шаблона вырезаны",
              arg2 = PR_BODY_TEXT,
              arg3 = PR_BODY_PART_OF_LINK,
              arg4 = makePrBodyChecks(),
              arg5 = PR_BODY_COMPOSED,
          ),
          case(
              arg1 = "без проверок",
              arg2 = PR_BODY_TEXT,
              arg3 = PR_BODY_CLOSES_LINK,
              arg4 = emptyList<String>(),
              arg5 = PR_BODY_NO_CHECKS,
          ),
          case(
              arg1 = "без заготовки связи — связь первой строкой",
              arg2 = PR_BODY_NO_LINK_TEXT,
              arg3 = PR_BODY_CLOSES_LINK,
              arg4 = emptyList<String>(),
              arg5 = PR_BODY_NO_LINK,
          ),
          case(
              arg1 = "комментарии не на всю строку, в блоке кода и без конца остаются",
              arg2 = PR_BODY_QUOTED_TEXT,
              arg3 = PR_BODY_QUOTED_LINK,
              arg4 = emptyList<String>(),
              arg5 = PR_BODY_QUOTED,
          ),
      ) { name, text, link, checks, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              PrBody.compose(
                  text,
                  link,
                  checks,
              )
          }
      }

      shouldThrowWithMessageTest<TaskError.Refusal>(message = PR_BODY_NO_AUTOMATIC_MESSAGE) {
          PrBody.compose(
              text = PR_BODY_NO_AUTOMATIC_TEXT,
              link = PR_BODY_CLOSES_LINK,
              checks = emptyList(),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*PrBodySpec*'` — падает: `Unresolved reference: PrBody` (`:core` не видит `:scripts`)
- [x] 3. Минимальный код: `PrBody` в `:core` по банку; старый — удалён.
  `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/github/PrBody.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.standards.task.cli.TaskError

  private const val AUTOMATIC = "**Автоматически:**"
  private const val NO_CHECKS = "$AUTOMATIC нет"
  private const val OPEN = "<!--"
  private const val CLOSE = "-->"
  private const val FENCE = "```"
  private const val NEW_LINE = "\n"
  private const val NO_END = -1
  private val LINK = Regex(pattern = "^(Closes|Part of) #[0-9]*$")

  /**
   * Тело PR из текста по шаблону PR: связь с задачей (`Closes #N` или `Part of #N`) — на месте заготовки `Closes #`
   * шаблона, без неё — первой строкой; строка «**Автоматически:**» — пройденные проверки. Комментарии на всю строку вне
   * блоков кода вырезаются: это подсказки шаблона, а тело PR — тело squash-коммита. Остальное — как написано.
   */
  object PrBody {

      /** Нет строки «**Автоматически:**» — [TaskError.Refusal]: текст написан не по шаблону PR. */
      fun compose(
          text: String,
          link: String,
          checks: List<String>,
      ): String {
          val textLines = text.trim()
              .lines()
          val lines = createLinesWithLink(findLinesWithoutComments(textLines), link)
          val automatic = lines.indexOfFirst { line -> line.startsWith(AUTOMATIC) }
          if (automatic < 0) {
              throw TaskError.Refusal(message = "в тексте PR нет строки «$AUTOMATIC» — пишите тело по шаблону PR")
          }
          val passed = checks.map { check -> "- `$check` — прошла" }
          val results = if (checks.isEmpty()) listOf(NO_CHECKS) else listOf(AUTOMATIC) + passed
          val body = lines.take(automatic) + results + lines.drop(automatic + 1)
          return body.joinToString(separator = NEW_LINE) + NEW_LINE
      }

      private fun findLinesWithoutComments(lines: List<String>): List<String> {
          val result = mutableListOf<String>()
          var isInFence = false
          var index = 0
          while (index < lines.size) {
              val line = lines[index]
              if (hasMarker(line, FENCE)) {
                  isInFence = !isInFence
              }
              val end = if (isInFence) NO_END else findCommentEnd(lines, index)
              if (end == NO_END) {
                  result += line
                  index += 1
              } else {
                  index = findIndexAfterComment(
                      result,
                      lines,
                      end,
                  )
              }
          }
          return result
      }

      // Маркер — в начале строки после отступа.
      private fun hasMarker(line: String, marker: String): Boolean {
          return line.trimStart()
              .startsWith(marker)
      }

      // Комментарий шаблона — от <!-- в начале строки до --> в конце строки, можно через строки; текст после --> —
      // уже не подсказка, строка остаётся.
      private fun findCommentEnd(lines: List<String>, start: Int): Int {
          if (!hasMarker(lines[start], OPEN)) return NO_END
          val end = (start until lines.size).firstOrNull { index -> CLOSE in lines[index] } ?: return NO_END
          val line = lines[end].trimEnd()
          return if (line.indexOf(CLOSE) == line.length - CLOSE.length) end else NO_END
      }

      // Пустая строка после вырезанного комментария не удваивает пустую перед ним.
      private fun findIndexAfterComment(
          result: List<String>,
          lines: List<String>,
          end: Int,
      ): Int {
          val previous = result.lastOrNull()
          val next = lines.getOrNull(end + 1)
          val isBlankAround = previous.isNullOrBlank() && next?.isBlank() == true
          return if (isBlankAround) end + 2 else end + 1
      }

      private fun createLinesWithLink(lines: List<String>, link: String): List<String> {
          val index = lines.indexOfFirst { line -> LINK.matches(line) }
          if (index < 0) return listOf(link) + lines
          return lines.take(index) + link + lines.drop(index + 1)
      }
  }
  ```
  Удалить `scripts/src/main/kotlin/io/github/nakulov/standards/task/github/PrBody.kt`: `Publisher.kt:7` (`import io.github.nakulov.standards.task.github.PrBody`) теперь берёт класс из `:core` — пакет и сигнатура `compose(text, link, checks)` те же.
  Удалить `scripts/src/test/kotlin/io/github/nakulov/standards/task/github/PrBodySpec.kt`, `PrBodySpecData.kt`, `scripts/src/test/resources/pr/composed.md`, `no-link.md`, `no-automatic.md`.
  `StageBodySpecData.kt` — `makeResource` переезжает из удалённого `PrBodySpecData.kt` без изменений (его зовёт `StageBodySpec`):
  ```kotlin
  /** Текст образца из `src/test/resources`. */
  fun makeResource(path: String): String {
      return checkNotNull(Thread.currentThread().contextClassLoader.getResource(path)) { path }.readText()
  }
  ```
  `scripts/build.gradle.kts:25` — удалить строку `systemProperty("task.prTemplate", rootProject.file("templates/github/pull_request_template.md").absolutePath)`.
  `scripts/detekt-baseline-main.xml` — удалить:
  ```xml
      <ID>FunctionSignature:PrBody.kt:PrBody$private fun commentEnd: Int</ID>
      <ID>FunctionSignature:PrBody.kt:PrBody$private fun withLink: List&lt;String&gt;</ID>
      <ID>NamedLiteralArgument:PrBody.kt:PrBody$"$AUTOMATIC нет"</ID>
  ```
  `scripts/detekt-baseline-test.xml` — удалить:
  ```xml
      <ID>FunctionOnlyReturningConstant:PrBodySpecData.kt:fun makeNoAutomaticMessage: String</ID>
      <ID>NamedLiteralArgument:PrBodySpec.kt:PrBodySpec$"./gradlew :scripts:test"</ID>
      <ID>NamedLiteralArgument:PrBodySpec.kt:PrBodySpec$"Closes #13"</ID>
      <ID>NamedLiteralArgument:PrBodySpecData.kt:"./gradlew test"</ID>
      <ID>NamedLiteralArgument:PrBodySpecData.kt:"Closes #13"</ID>
      <ID>NamedLiteralArgument:PrBodySpecData.kt:"task.prTemplate"</ID>
      <ID>SpecDataContent:PrBodySpecData.kt:fun readTemplateChecks: List&lt;String&gt;</ID>
      <ID>SpecDataContent:PrBodySpecData.kt:fun readTemplateHead: List&lt;String&gt;</ID>
      <ID>SpecDataContent:PrBodySpecData.kt:fun readTemplateLinks: List&lt;String&gt;</ID>
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*PrBodySpec*'` и `./gradlew :scripts:test` — зелёный
- [x] 5. Запустить `./gradlew :core:check :scripts:check` — `BUILD SUCCESSFUL` (покрытие `:core` — 100)
- [x] 6. Коммит — тест и код вместе

### Задача 3: шаблон PR сверяется в `:repo-checks`
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/ComposeRepoTemplateBody.kt`
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/PullRequestTemplateSpec.kt`
- Изменить: `scripts/repo-checks/build.gradle.kts`

- [x] 1. Падающий тест: тело из настоящего шаблона PR — связь первой и одна, проверка на месте «**Автоматически:**», подсказок нет (замена трёх проверок удалённого `PrBodySpec`, случай #41).
  `PullRequestTemplateSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  class PullRequestTemplateSpec : BehaviorSpec({
      // Тело целиком: правка шаблона PR, которая ломает связь, проверки или оставляет подсказки, видна в диффе ожидания.
      shouldReturnTest(
          expected = "Closes #13\n\n## Что меняет PR\n\n## Изменения\n\n## На что обратить внимание\n\n" +
              "## Отклонения от задачи\n\n## Как проверить\n1. \n\n## Проверки\n**Автоматически:**\n" +
              "- `./gradlew test` — прошла\n**Вручную:**\n- [ ]\n",
          options = TestOptions(name = "тело PR из шаблона репозитория"),
      ) {
          composeRepoTemplateBody()
      }
  })
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*PullRequestTemplateSpec*'` — падает: `Unresolved reference: composeRepoTemplateBody`
- [x] 3. Минимальный код.
  `ComposeRepoTemplateBody.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.standards.task.github.PrBody
  import kotlin.io.path.readText

  private const val TEMPLATE = "templates/github/pull_request_template.md"
  private const val CHECK = "./gradlew test"

  // Вне стандарта: функция читает шаблон PR репозитория прямо в тесте, без интерфейса — проверяется файл, а не код.
  // Тело собирается, как его соберёт task pr: связь Closes #13, одна пройденная проверка.
  fun composeRepoTemplateBody(): String {
      val template = RepoRoot.path
          .resolve(TEMPLATE)
          .readText()
      return PrBody.compose(
          text = template,
          link = "Closes #13",
          checks = listOf(CHECK),
      )
  }
  ```
  `scripts/repo-checks/build.gradle.kts` — зависимость и вход:
  ```kotlin
  dependencies {
      // Спека шаблона PR собирает тело тем же PrBody, что и task pr.
      testImplementation(projects.core)
      testImplementation(libs.kotestkit)
  }
  ```
  в `inputs.files(…)` — первой строкой:
  ```kotlin
          rootProject.file(/* path = */ "templates/github/pull_request_template.md"),
  ```
  Таблица `scripts/ARCHITECTURE.md` не меняется: `testImplementation` не пишется (`FindArchitectureErrorsSpec`, случай «testImplementation не сверяется»).
- [x] 4. Запустить `./gradlew :repo-checks:test` — зелёный. Ожидание расходится с выводом — сверить с `templates/github/pull_request_template.md` (строка `1. ` — с пробелом в конце); шаблон не править.
- [x] 5. Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: `PrBody` — в `:core`, `Publisher` (`final`) собирается без правки
- [x] Крайние случаи обработаны: комментарий без `-->`, с текстом после `-->`, в блоке кода; подсказка между пустыми строками
- [x] `grep -c PrBody scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` → `0` и `0`
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 3: PR создаётся, обновляется и уходит в ревью действиями
**Объём:** подобласть `PullRequestAction`, её обработчик, маршрут итога; ≈ 10 файлов

### Задача 4: действия PR в ядре
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt` — `PullRequestAction`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt`

- [x] 1. Падающий тест: строки и признак удаления трёх действий PR.
  `GitHubActionSpecData.kt` — в конец:
  ```kotlin
  const val PULL_REQUEST_ACTION_HEAD = "task/208-pr-core"
  const val PULL_REQUEST_ACTION_TITLE = "task pr работает по схеме ядра"
  const val PULL_REQUEST_ACTION_BODY = "Closes #208\n"
  const val PULL_REQUEST_ACTION_NUMBER = 318
  const val PULL_REQUEST_ACTION_CREATE_DESCRIPTION = "открыть черновик PR из task/208-pr-core в dev"
  const val PULL_REQUEST_ACTION_CREATE_REPORT = "PR (черновик) из task/208-pr-core в dev открыт"
  const val PULL_REQUEST_ACTION_UPDATE_DESCRIPTION = "обновить заголовок и тело PR #318"
  const val PULL_REQUEST_ACTION_UPDATE_REPORT = "PR #318 обновлён"
  const val PULL_REQUEST_ACTION_READY_DESCRIPTION = "перевести PR #318 из черновика в ревью"
  const val PULL_REQUEST_ACTION_READY_REPORT = "PR #318 готов к ревью"

  fun makePrCoreCreate(): GitHubAction.PullRequestAction.CreatePullRequest {
      return GitHubAction.PullRequestAction.CreatePullRequest(
          base = "dev",
          head = PULL_REQUEST_ACTION_HEAD,
          title = PULL_REQUEST_ACTION_TITLE,
          body = PULL_REQUEST_ACTION_BODY,
      )
  }

  fun makePrCoreUpdate(): GitHubAction.PullRequestAction.UpdatePullRequest {
      return GitHubAction.PullRequestAction.UpdatePullRequest(
          number = PULL_REQUEST_ACTION_NUMBER,
          head = PULL_REQUEST_ACTION_HEAD,
          title = PULL_REQUEST_ACTION_TITLE,
          body = PULL_REQUEST_ACTION_BODY,
      )
  }

  fun makePrCoreReady(): GitHubAction.PullRequestAction.MarkPullRequestReady {
      return GitHubAction.PullRequestAction.MarkPullRequestReady(
          number = PULL_REQUEST_ACTION_NUMBER,
          head = PULL_REQUEST_ACTION_HEAD,
      )
  }
  ```
  `GitHubActionSpec.kt` — в конец каждого из трёх `withGivens`, после строки `makeIssueBodyEdit()`:
  ```kotlin
          // «строка вместо выполнения»
          case(arg1 = makePrCoreCreate(), arg2 = PULL_REQUEST_ACTION_CREATE_DESCRIPTION),
          case(arg1 = makePrCoreUpdate(), arg2 = PULL_REQUEST_ACTION_UPDATE_DESCRIPTION),
          case(arg1 = makePrCoreReady(), arg2 = PULL_REQUEST_ACTION_READY_DESCRIPTION),
  ```
  ```kotlin
          // «строка после выполнения»
          case(arg1 = makePrCoreCreate(), arg2 = PULL_REQUEST_ACTION_CREATE_REPORT),
          case(arg1 = makePrCoreUpdate(), arg2 = PULL_REQUEST_ACTION_UPDATE_REPORT),
          case(arg1 = makePrCoreReady(), arg2 = PULL_REQUEST_ACTION_READY_REPORT),
  ```
  ```kotlin
          // «удаляющее»
          case(arg1 = makePrCoreCreate(), arg2 = false),
          case(arg1 = makePrCoreUpdate(), arg2 = false),
          case(arg1 = makePrCoreReady(), arg2 = false),
  ```
  (строки-комментарии в скобках — только для ориентира в плане, в код не переносятся)
- [x] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Unresolved reference: PullRequestAction`
- [x] 3. Минимальный код: `GitHubAction.kt` — после `EditIssueBody`, перед `RepositorySetupAction`:
  ```kotlin
      /**
       * Действия над PR ветки — свой обработчик: только у них есть итог, ссылка на PR от `gh`; печатает его оболочка
       * решения после `report()`.
       */
      sealed interface PullRequestAction : GitHubAction {

          /** Открыть черновик PR из [head] в [base] с заголовком [title] и телом [body]. */
          data class CreatePullRequest(
              val base: String,
              val head: String,
              val title: String,
              val body: String,
          ) : PullRequestAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return "открыть черновик PR из $head в $base"
              }

              override fun report(): String {
                  return "PR (черновик) из $head в $base открыт"
              }
          }

          /** Заменить заголовок [title] и тело [body] открытого PR [number] ветки [head]: повтор `task pr` обновляет PR. */
          data class UpdatePullRequest(
              val number: Int,
              val head: String,
              val title: String,
              val body: String,
          ) : PullRequestAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return "обновить заголовок и тело PR #$number"
              }

              override fun report(): String {
                  return "PR #$number обновлён"
              }
          }

          /** Перевести черновик PR [number] ветки [head] в ревью. */
          data class MarkPullRequestReady(
              val number: Int,
              val head: String,
          ) : PullRequestAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return "перевести PR #$number из черновика в ревью"
              }

              override fun report(): String {
                  return "PR #$number готов к ревью"
              }
          }
      }
  ```
  `GitHubActionHandler.perform` перестаёт компилироваться (`when` неполный) — ветка добавляется в задаче 5; до неё — проверка только `:core`.
- [x] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе (`:adapters` собирается после задачи 5 — она в том же PR)

### Задача 5: обработчик действий PR и маршрут итога
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/PullRequestActionHandler.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/PullRequestActionHandlerSpec.kt`, `PullRequestActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt`, `GitHubActionHandlerSpec.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt`, `AdapterActionExecutorSpec.kt`

- [x] 1. Падающий тест: создание и обновление — итог ссылка из `gh`; перевод в ревью — без итога; маршрут GitHub и исполнитель передают итог.
  `PullRequestActionHandlerSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction

  const val PR_HANDLER_BASE = "dev"
  const val PR_HANDLER_HEAD = "task/208-pr-core"
  const val PR_HANDLER_TITLE = "task pr работает по схеме ядра"
  const val PR_HANDLER_BODY = "Closes #208\n"
  const val PR_HANDLER_NUMBER = 318
  const val PR_HANDLER_URL = "https://github.com/owner/repo/pull/318"

  fun makeHandlerCreate(): PullRequestAction.CreatePullRequest {
      return PullRequestAction.CreatePullRequest(
          base = PR_HANDLER_BASE,
          head = PR_HANDLER_HEAD,
          title = PR_HANDLER_TITLE,
          body = PR_HANDLER_BODY,
      )
  }

  fun makeHandlerUpdate(): PullRequestAction.UpdatePullRequest {
      return PullRequestAction.UpdatePullRequest(
          number = PR_HANDLER_NUMBER,
          head = PR_HANDLER_HEAD,
          title = PR_HANDLER_TITLE,
          body = PR_HANDLER_BODY,
      )
  }

  fun makeHandlerReady(): PullRequestAction.MarkPullRequestReady {
      return PullRequestAction.MarkPullRequestReady(number = PR_HANDLER_NUMBER, head = PR_HANDLER_HEAD)
  }
  ```
  `PullRequestActionHandlerSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.github.PullRequests
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class PullRequestActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val pullRequests = mockk<PullRequests>()
      val handler = PullRequestActionHandler(pullRequests)

      given(name = "открыть черновик PR: итог — ссылка из gh") {
          every {
              pullRequests.create(
                  base = PR_HANDLER_BASE,
                  head = PR_HANDLER_HEAD,
                  title = PR_HANDLER_TITLE,
                  body = PR_HANDLER_BODY,
                  draft = true,
              )
          } returns PR_HANDLER_URL
          `when` {
              val result = handler.perform(makeHandlerCreate())
              then {
                  result shouldBe PR_HANDLER_URL
                  verifySequence {
                      pullRequests.create(
                          base = PR_HANDLER_BASE,
                          head = PR_HANDLER_HEAD,
                          title = PR_HANDLER_TITLE,
                          body = PR_HANDLER_BODY,
                          draft = true,
                      )
                  }
              }
          }
      }

      given(name = "обновить PR: итог — ссылка из gh") {
          every {
              pullRequests.edit(
                  PR_HANDLER_HEAD,
                  PR_HANDLER_TITLE,
                  PR_HANDLER_BODY,
              )
          } returns PR_HANDLER_URL
          `when` {
              val result = handler.perform(makeHandlerUpdate())
              then {
                  result shouldBe PR_HANDLER_URL
                  verifySequence {
                      pullRequests.edit(
                          PR_HANDLER_HEAD,
                          PR_HANDLER_TITLE,
                          PR_HANDLER_BODY,
                      )
                  }
              }
          }
      }

      given(name = "перевод в ревью: итога нет") {
          justRun { pullRequests.ready(PR_HANDLER_HEAD) }
          `when` {
              val result = handler.perform(makeHandlerReady())
              then {
                  result shouldBe null
                  verifySequence { pullRequests.ready(PR_HANDLER_HEAD) }
              }
          }
      }
  })
  ```
  `GitHubActionHandlerSpec.kt`: после `val boardSetup = mockk<BoardActionHandler>()` — `val pullRequest = mockk<PullRequestActionHandler>()`; в конструктор `GitHubActionHandler(…)` последним — `pullRequest = pullRequest,`; новый случай в конец спеки (импорт `io.kotest.matchers.shouldBe`):
  ```kotlin
      given(name = "действие PR — итог обработчика PR") {
          every { pullRequest.perform(makeHandlerCreate()) } returns PR_HANDLER_URL
          `when` {
              val result = handler.perform(makeHandlerCreate())
              then {
                  result shouldBe PR_HANDLER_URL
                  verifySequence { pullRequest.perform(makeHandlerCreate()) }
              }
          }
      }
  ```
  `AdapterActionExecutorSpec.kt`: в случае «действие области GitHub» — `justRun { gitHub.perform(makeMove()) }` → `every { gitHub.perform(makeMove()) } returns null`; новый случай после него (импорт `io.kotest.matchers.shouldBe`):
  ```kotlin
      given(name = "итог обработчика GitHub — итог исполнителя") {
          every { gitHub.perform(makeMove()) } returns PR_HANDLER_URL
          `when` {
              val result = executor.perform(makeMove())
              then {
                  result shouldBe PR_HANDLER_URL
                  verifySequence { gitHub.perform(makeMove()) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*PullRequestActionHandlerSpec*'` — падает на компиляции `:adapters`: первой — `'when' expression must be exhaustive, add necessary 'is PullRequestAction' branch` в `GitHubActionHandler.kt` (после задачи 4), затем `Unresolved reference: PullRequestActionHandler`
- [x] 3. Минимальный код.
  `PullRequestActionHandler.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
  import io.github.nakulov.standards.task.github.PullRequests
  import jakarta.inject.Inject

  /**
   * Выполнение действий над PR через `gh`. Итог — ссылка на PR из вывода `gh`: номер нового PR до выполнения не
   * известен. Перевод в ревью итога не даёт — номер PR уже в `report()`.
   */
  class PullRequestActionHandler
  @Inject constructor(
      private val pullRequests: PullRequests,
  ) {

      fun perform(action: PullRequestAction): String? {
          return when (action) {
              is PullRequestAction.CreatePullRequest -> createPullRequest(action)
              is PullRequestAction.UpdatePullRequest -> updatePullRequest(action)
              is PullRequestAction.MarkPullRequestReady -> markReady(action)
          }
      }

      private fun createPullRequest(action: PullRequestAction.CreatePullRequest): String {
          return pullRequests.create(
              base = action.base,
              head = action.head,
              title = action.title,
              body = action.body,
              draft = true,
          )
      }

      private fun updatePullRequest(action: PullRequestAction.UpdatePullRequest): String {
          return pullRequests.edit(
              action.head,
              action.title,
              action.body,
          )
      }

      private fun markReady(action: PullRequestAction.MarkPullRequestReady): String? {
          pullRequests.ready(action.head)
          return null
      }
  }
  ```
  `GitHubActionHandler.kt` — KDoc, конструктор, `perform`:
  ```kotlin
  /**
   * Выполнение действий области GitHub и доски. Новый тип [GitHubAction] — ветка здесь и случай в спеке; действия шагов
   * над репозиторием — в [RepositorySetupActionHandler], шага «доска» — в [BoardActionHandler], над PR — в
   * [PullRequestActionHandler].
   */
  class GitHubActionHandler
  @Inject constructor(
      private val issues: Issues,
      private val board: Board,
      private val gitHub: GitHub,
      private val repositorySetup: RepositorySetupActionHandler,
      private val boardSetup: BoardActionHandler,
      private val pullRequest: PullRequestActionHandler,
  ) {

      /** Итог — только у действий над PR: ссылка на PR от `gh`; у остальных — `null`. */
      fun perform(action: GitHubAction): String? {
          when (action) {
              is GitHubAction.PullRequestAction -> return pullRequest.perform(action)
              is GitHubAction.MoveCard -> moveCard(action)
              is GitHubAction.CreateBranch -> createBranch(action)
              is GitHubAction.SetDefaultBranch -> setDefaultBranch(action)
              is GitHubAction.DeleteBranch -> deleteBranch(action)
              is GitHubAction.EditIssueBody -> issues.editBody(action.issue, action.body)
              is GitHubAction.RepositorySetupAction -> repositorySetup.perform(action)
              is GitHubAction.BoardAction -> boardSetup.perform(action)
          }
          return null
      }
  ```
  `AdapterActionExecutor.kt` — ветка GitHub в `perform`:
  ```kotlin
              is GitHubAction -> return gitHub.perform(action)
  ```
  и комментарий над `return null` — «У действий остальных областей итога нет.»
- [x] 4. Запустить `./gradlew :adapters:test --tests '*PullRequestActionHandlerSpec*' --tests '*GitHubActionHandlerSpec*' --tests '*AdapterActionExecutorSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (граф Dagger собирает `PullRequestActionHandler` по `@Inject`)
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: действия PR выполняются обработчиком, ссылка доходит до исполнителя
- [x] Крайние случаи обработаны: перевод в ревью — итог `null`
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 4: проверка перед PR — действие
**Объём:** область `CheckAction`, её обработчик, ветка исполнителя; ≈ 8 файлов

### Задача 6: действие `RunCheck` в ядре
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/CheckAction.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/CheckActionSpec.kt`

- [x] 1. Падающий тест: `CheckActionSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  class CheckActionSpec : BehaviorSpec({
      val check = CheckAction.RunCheck(command = "./gradlew build")

      shouldReturnTest(expected = "запустить проверку «./gradlew build»") {
          check.describe()
      }

      shouldReturnTest(expected = "проверка «./gradlew build» — прошла") {
          check.report()
      }

      shouldReturnTest(expected = false, options = TestOptions(name = "проверка не удаляет")) {
          check.isDestructive
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*CheckActionSpec*'` — падает: `Unresolved reference: CheckAction`
- [x] 3. Минимальный код: `CheckAction.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  /** Действия области проверок: команды проекта перед публикацией. Выполняет `CheckActionHandler` в `:adapters`. */
  sealed interface CheckAction : Action {

      /** Запустить [command] через `sh -c`; не прошла — отказ обработчика (код 1), следующие действия не выполняются. */
      data class RunCheck(
          val command: String,
      ) : CheckAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "запустить проверку «$command»"
          }

          override fun report(): String {
              return "проверка «$command» — прошла"
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*CheckActionSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 7: обработчик проверок
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/CheckActionHandler.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/CheckActionHandlerSpec.kt`, `CheckActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt`, `AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt`

- [x] 1. Падающий тест: проверка прошла — только запуск; не прошла — отказ с последней непустой строкой вывода; исполнитель ведёт `CheckAction` в обработчик.
  `CheckActionHandlerSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.task.shell.ShellResult

  const val CHECK_HANDLER_COMMAND = "./gradlew build"
  const val CHECK_HANDLER_FAILED_MESSAGE = "проверка «./gradlew build» не прошла — исправьте: BUILD FAILED in 3s"

  fun makeHandlerCheck(): CheckAction.RunCheck {
      return CheckAction.RunCheck(command = CHECK_HANDLER_COMMAND)
  }

  fun makeCheckShellCommand(): List<String> {
      return listOf(
          "sh",
          "-c",
          CHECK_HANDLER_COMMAND,
      )
  }

  fun makePassedCheckResult(): ShellResult {
      return ShellResult(
          code = 0,
          out = "BUILD SUCCESSFUL in 3s\n",
          err = "",
      )
  }

  // Хвост — последняя непустая строка out + err: пустые строки в конце пропускаются.
  fun makeFailedCheckResult(): ShellResult {
      return ShellResult(
          code = 1,
          out = "> Task :core:test FAILED\n",
          err = "BUILD FAILED in 3s\n\n",
      )
  }
  ```
  `CheckActionHandlerSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.shell.Shell
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class CheckActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val shell = mockk<Shell>()
      val handler = CheckActionHandler(shell)

      given(name = "проверка прошла") {
          every { shell.run(makeCheckShellCommand()) } returns makePassedCheckResult()
          `when` {
              handler.perform(makeHandlerCheck())
              then {
                  verifySequence { shell.run(makeCheckShellCommand()) }
              }
          }
      }

      given(name = "проверка не прошла: отказ с последней непустой строкой вывода") {
          every { shell.run(makeCheckShellCommand()) } returns makeFailedCheckResult()
          shouldThrowWithMessageTest<TaskError.Refusal>(message = CHECK_HANDLER_FAILED_MESSAGE) {
              handler.perform(makeHandlerCheck())
          }
      }
  })
  ```
  `AdapterActionExecutorSpecData.kt` — в конец (импорт `io.github.nakulov.standards.action.CheckAction`):
  ```kotlin
  fun makeExecutorCheck(): CheckAction.RunCheck {
      return CheckAction.RunCheck(command = "./gradlew build")
  }
  ```
  `AdapterActionExecutorSpec.kt`: после `val file = mockk<FileActionHandler>()` — `val check = mockk<CheckActionHandler>()`; в конструктор последним — `check = check,`; новый случай после «действие области файлов»:
  ```kotlin
      given(name = "действие области проверок") {
          justRun { check.perform(makeExecutorCheck()) }
          `when` {
              executor.perform(makeExecutorCheck())
              then {
                  verifySequence { check.perform(makeExecutorCheck()) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*CheckActionHandlerSpec*'` — падает: `Unresolved reference: CheckActionHandler` (прогон «красного» пропущен: тест и код записаны вместе)
- [x] 3. Минимальный код.
  `CheckActionHandler.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.shell.Shell
  import jakarta.inject.Inject

  private const val SHELL = "sh"
  private const val COMMAND_FLAG = "-c"

  /**
   * Выполнение действий области проверок. Проверка не прошла — [TaskError.Refusal] (код 1): процесс не пускает PR, это
   * не сбой программы; в тексте — последняя непустая строка вывода, полный вывод — запуском команды вручную.
   */
  class CheckActionHandler
  @Inject constructor(
      private val shell: Shell,
  ) {

      fun perform(action: CheckAction) {
          when (action) {
              is CheckAction.RunCheck -> runCheck(action)
          }
      }

      private fun runCheck(action: CheckAction.RunCheck) {
          val result = shell.run(
              listOf(
                  SHELL,
                  COMMAND_FLAG,
                  action.command,
              ),
          )
          if (result.code == 0) return
          val tail = (result.out + result.err).lines()
              .lastOrNull { line -> line.isNotBlank() }
              .orEmpty()
          throw TaskError.Refusal(message = "проверка «${action.command}» не прошла — исправьте: $tail")
      }
  }
  ```
  `AdapterActionExecutor.kt` — целиком после задач 5 и 7:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.action.BranchAction
  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.action.FileAction
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.task.cli.TaskError
  import jakarta.inject.Inject

  /**
   * Исполнитель действий решения: маршрутизатор по обработчикам областей. Ошибка обработчика идёт дальше без обёртки.
   * Новая область — свой sealed-интерфейс в `:core`, свой обработчик и ветка здесь.
   */
  class AdapterActionExecutor
  @Inject constructor(
      private val gitHub: GitHubActionHandler,
      private val git: GitActionHandler,
      private val branch: BranchActionHandler,
      private val file: FileActionHandler,
      private val check: CheckActionHandler,
  ) : ActionExecutor {

      // Action — не sealed (области в своих файлах, KT-NAME-3): тип без обработчика ловится здесь, а не компилятором.
      override fun perform(action: Action): String? {
          when (action) {
              is GitHubAction -> return gitHub.perform(action)

              is GitAction -> git.perform(action)

              is BranchAction -> branch.perform(action)

              is FileAction -> file.perform(action)

              is CheckAction -> check.perform(action)

              else -> throw TaskError.Failure(
                  message = "нет обработчика действия «${action.describe()}» — область без обработчика в " +
                      "AdapterActionExecutor",
              )
          }
          // У действий остальных областей итога нет.
          return null
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*CheckActionHandlerSpec*' --tests '*AdapterActionExecutorSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: `RunCheck` запускает `sh -c`, провал — отказ (код 1 через `TaskLauncher`)
- [x] Крайние случаи обработаны: пустые строки в конце вывода не попадают в хвост
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 5: план уходит из ветки
**Объём:** факт `getAddedPaths`, действие `ArchivePlans`, его обработчик; ≈ 10 файлов

### Задача 8: факт добавленных в ветке файлов
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt`, `GitFactsSpec.kt`, `GitFactsSpecData.kt`

- [x] 1. Падающий тест: `GitFactsSpecData.kt` — в конец:
  ```kotlin
  const val ADDED_BASE = "origin/dev"

  fun makeAddedPaths(): List<String> {
      return listOf("plans/pr-core.md", "scripts/core/src/main/kotlin/Pr.kt")
  }
  ```
  `GitFactsSpec.kt` — в конец спеки:
  ```kotlin
      shouldReturnTest(expected = makeAddedPaths()) {
          every { repository.addedPaths(ADDED_BASE) } returns makeAddedPaths()
          git.getAddedPaths(ADDED_BASE)
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — падает: `Unresolved reference: getAddedPaths`
- [x] 3. Минимальный код. `GitFactSource.kt` — после `getIncludedFiles()`:
  ```kotlin

      /** Файлы, добавленные в текущей ветке относительно общего предка с [base]: по ним `task pr` находит план ветки. */
      fun getAddedPaths(base: String): List<String>
  ```
  `GitFacts.kt` — после `getIncludedFiles()`:
  ```kotlin
      override fun getAddedPaths(base: String): List<String> {
          return repository.addedPaths(base)
      }
  ```
  `AdapterFactSource` делегирует `GitFactSource by git` — правки не нужно.
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 9: действие `ArchivePlans` в ядре
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitAction.kt`, `GitActionSpec.kt`, `GitActionSpecData.kt`

- [x] 1. Падающий тест: `GitActionSpecData.kt` — в конец:
  ```kotlin
  const val GIT_ACTION_ARCHIVE_DESCRIPTION = "убрать из ветки plans/pr-core.md, копия — /repo/plans/done"
  const val GIT_ACTION_ARCHIVE_REPORT = "план убран из ветки, копия — /repo/plans/done"

  fun makePrCoreArchive(): GitAction.ArchivePlans {
      return GitAction.ArchivePlans(
          paths = listOf(element = "plans/pr-core.md"),
          doneFolder = "/repo/plans/done",
          message = "Убрать план: task pr работает по схеме ядра",
      )
  }
  ```
  `GitActionSpec.kt` — после строки `makeGroomedPlanSave()` в каждом из трёх `withGivens`:
  ```kotlin
          case(arg1 = makePrCoreArchive(), arg2 = GIT_ACTION_ARCHIVE_DESCRIPTION),
  ```
  ```kotlin
          case(arg1 = makePrCoreArchive(), arg2 = GIT_ACTION_ARCHIVE_REPORT),
  ```
  ```kotlin
          case(arg1 = makePrCoreArchive(), arg2 = false),
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitActionSpec*'` — падает: `Unresolved reference: ArchivePlans`
- [x] 3. Минимальный код: `GitAction.kt` — KDoc интерфейса «Действия области локального git: коммит, отправка в `origin`, план в ветку задачи и из неё.»; после `SavePlan`:
  ```kotlin

      /**
       * Убрать планы [paths] — пути от корня репозитория — из ветки коммитом [message]: перед удалением каждый
       * копируется в [doneFolder] основной папки (`plans/done/` в `.gitignore` — копия остаётся у пользователя). Иначе
       * план попадёт в `dev`.
       */
      data class ArchivePlans(
          val paths: List<String>,
          val doneFolder: String,
          val message: String,
      ) : GitAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "убрать из ветки ${paths.joinToString()}, копия — $doneFolder"
          }

          override fun report(): String {
              return "план убран из ветки, копия — $doneFolder"
          }
      }
  ```
  `GitActionHandler.perform` перестаёт компилироваться (`when` неполный) — ветка в задаче 10 того же PR.
- [x] 4. Запустить `./gradlew :core:test --tests '*GitActionSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 10: обработчик `ArchivePlans`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitActionHandler.kt`
- Создать: `ArchivePlansHandlerSpec.kt`, `ArchivePlansHandlerSpecData.kt` (в `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/`)

- [x] 1. Падающий тест: план скопирован в `plans/done` основной папки и удалён коммитом; плана нет на диске — сбой до коммита.
  `ArchivePlansHandlerSpecData.kt` — новый файл, пакет `io.github.nakulov.standards.task.action`:
  ```kotlin
  const val ARCHIVE_HANDLER_PLAN = "plans/pr-core.md"
  const val ARCHIVE_HANDLER_SOURCE = "/repo/plans/pr-core.md"
  const val ARCHIVE_HANDLER_DONE = "/main/plans/done"
  const val ARCHIVE_HANDLER_COPY = "/main/plans/done/pr-core.md"
  const val ARCHIVE_HANDLER_TEXT = "# task pr работает по схеме ядра\n"
  const val ARCHIVE_HANDLER_MESSAGE = "Убрать план: task pr работает по схеме ядра"
  const val ARCHIVE_NOT_COPIED_MESSAGE = "/repo/plans/pr-core.md: не скопирован в /main/plans/done"

  fun makeArchiveHandlerPaths(): List<String> {
      return listOf(element = ARCHIVE_HANDLER_PLAN)
  }

  fun makeHandlerArchive(): GitAction.ArchivePlans {
      return GitAction.ArchivePlans(
          paths = makeArchiveHandlerPaths(),
          doneFolder = ARCHIVE_HANDLER_DONE,
          message = ARCHIVE_HANDLER_MESSAGE,
      )
  }
  ```
  `ArchivePlansHandlerSpec.kt` — новая спека: `class ArchivePlansHandlerSpec : BehaviorSpec({`, `InstancePerRoot`, `fileSystem = makeHandlerFileSystem()`, `commits` и `repository` (`root()` → `HANDLER_ROOT`) — моки, остальные зависимости `GitActionHandler` — пустые моки; случаи:
  ```kotlin
      given(name = "план убран: копия в plans/done основной папки, затем коммит удаления") {
          makeHandlerFile(
              fileSystem,
              path = ARCHIVE_HANDLER_SOURCE,
              text = ARCHIVE_HANDLER_TEXT,
          )
          justRun { commits.removeAndCommit(makeArchiveHandlerPaths(), ARCHIVE_HANDLER_MESSAGE) }
          `when` {
              handler.perform(makeHandlerArchive())
              then {
                  makeHandlerPath(fileSystem, path = ARCHIVE_HANDLER_COPY).readText() shouldBe ARCHIVE_HANDLER_TEXT
                  verifySequence {
                      repository.root()
                      commits.removeAndCommit(makeArchiveHandlerPaths(), ARCHIVE_HANDLER_MESSAGE)
                  }
              }
          }
      }

      // Коммита нет: заглушки removeAndCommit нет — вызов упал бы другим сообщением.
      shouldThrowWithMessageTest<TaskError.Failure>(message = ARCHIVE_NOT_COPIED_MESSAGE) {
          handler.perform(makeHandlerArchive())
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*ArchivePlansHandlerSpec*'` — падает: компиляция `:adapters` — `'when' expression must be exhaustive, add necessary 'is ArchivePlans' branch` в `GitActionHandler.kt`
- [x] 3. Минимальный код: `GitActionHandler.kt` — импорты `java.nio.file.Path`, `kotlin.io.path.name`; ветка в `perform`:
  ```kotlin
              is GitAction.ArchivePlans -> archivePlans(action)
  ```
  функции — в конец класса:
  ```kotlin
      // Копия — до коммита: сбой копирования оставляет план в ветке, повтор task pr копирует заново.
      private fun archivePlans(action: GitAction.ArchivePlans) {
          val root = fileSystem.getPath(repository.root())
          val done = fileSystem.getPath(action.doneFolder)
          action.paths.forEach { path -> copyToDone(root.resolve(path), done) }
          commits.removeAndCommit(action.paths, action.message)
      }

      // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
      private fun copyToDone(source: Path, done: Path) {
          try {
              done.createDirectories()
              source.copyTo(done.resolve(source.name), overwrite = true)
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$source: не скопирован в $done", cause = error)
          }
      }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*ArchivePlansHandlerSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: план копируется в `plans/done` основной папки и удаляется из ветки одним коммитом
- [x] Крайние случаи обработаны: копия не удалась — коммита нет
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 6: решение pr в ядре
**Объём:** `PlanFile`, `PrRequest` + `collectPrFacts`, `PrFacts` + `decidePr`, `docs/commands/pr.md`; ≈ 8 файлов

### Задача 11: план ветки `PlanFile`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PlanFile.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/pr/PlanFileSpec.kt`

- [x] 1. Падающий тест: `PlanFileSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class PlanFileSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "план ветки: ${case.arg1}" },
          case(arg1 = "plans/pr-core.md", arg2 = true),
          case(arg1 = "plans/done/pr-core.md", arg2 = false),
          case(arg1 = "plans/journal/groom-208.md", arg2 = false),
          case(arg1 = "plans/notes.txt", arg2 = false),
          case(arg1 = "docs/plans.md", arg2 = false),
      ) { path, expected ->
          shouldReturnTest(expected) {
              PlanFile.isPlanPath(path)
          }
      }

      withGivens(
          nameFn = { case -> "заголовок плана: ${case.arg1}" },
          case(
              arg1 = PlanFile(path = "plans/pr-core.md", text = "# task pr работает по схеме ядра \n\n**Цель:** …\n"),
              arg2 = "task pr работает по схеме ядра",
          ),
          case(arg1 = PlanFile(path = "plans/notes.md", text = "Заметки без заголовка\n"), arg2 = "notes"),
          case(arg1 = PlanFile(path = "plans/notes.md"), arg2 = "notes"),
      ) { plan, expected ->
          shouldReturnTest(expected) {
              plan.findTitle()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*PlanFileSpec*'` — падает: `Unresolved reference: PlanFile`
- [x] 3. Минимальный код: `PlanFile.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  private const val PLANS = "plans/"
  private const val EXTENSION = ".md"
  private const val TITLE_PREFIX = "# "
  private const val SEPARATOR = '/'

  /** План ветки: [path] — путь от корня репозитория, [text] — текст файла; файла нет — `null`. */
  data class PlanFile(
      val path: String,
      val text: String? = null,
  ) {

      companion object {

          /** План — файл `.md` прямо в `plans/`: `plans/done/` и `plans/journal/` — архив и журналы, не план ветки. */
          fun isPlanPath(path: String): Boolean {
              val isInPlans = path.startsWith(PLANS) && path.count { char -> char == SEPARATOR } == 1
              return isInPlans && path.endsWith(EXTENSION)
          }
      }

      /** Заголовок «# …» плана; нет — имя файла без `.md`: коммит уборки всё равно называет план. */
      fun findTitle(): String {
          return text?.lines()
              ?.firstOrNull { line -> line.startsWith(TITLE_PREFIX) }
              ?.removePrefix(TITLE_PREFIX)
              ?.trim()
              ?: path.substringAfterLast(SEPARATOR)
                  .removeSuffix(EXTENSION)
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*PlanFileSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 12: запрос и сбор фактов `pr`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PrRequest.kt`, `PrFacts.kt` (только класс фактов; решение — задача 13)
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/pr/PrRequestSpec.kt`, `PrFactsSpecData.kt`

- [x] 1. Падающий тест: что читается при каждом запросе.
  `PrFactsSpecData.kt` — общая для `PrRequestSpec` и `PrFactsSpec` (как `DoneFactsSpecData`); целиком, вместе с данными задачи 13:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction
  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.lifecycle.Status

  const val PR_ISSUE = 208
  const val PR_NUMBER = 318
  const val PR_ROOT = "/repo/.worktrees/pr-core"
  const val PR_MAIN_ROOT = "/repo"
  const val PR_COMMON_DIR = "/repo/.git"
  const val PR_DEV = "dev"
  const val PR_BRANCH = "task/208-pr-core"
  const val PR_LONG_BRANCH = "long/208-pr-core"
  const val PR_BLOCK_BRANCH = "task/208-pr-core-pr1"
  const val PR_ADDED_BASE = "origin/dev"
  const val PR_BODY_PATH = "/work/pr.md"
  const val PR_TITLE = "task pr работает по схеме ядра"
  const val PR_CHECK = "./gradlew build"
  const val PR_CHANGED_FILE = "README.md"
  const val PR_PLAN_PATH = "plans/pr-core.md"
  const val PR_PLAN_TEXT = "# task pr работает по схеме ядра\n\n**Цель:** решение pr в ядре\n"
  const val PR_UNTITLED_PLAN_PATH = "plans/notes.md"
  const val PR_UNTITLED_PLAN_TEXT = "Заметки без заголовка\n"
  const val PR_DONE_FOLDER = "/repo/plans/done"
  const val PR_ARCHIVE_MESSAGE = "Убрать план: task pr работает по схеме ядра; notes"
  const val PR_TEXT = "Closes #\n\n## Что меняет PR\nКоманда `task pr`.\n\n## Проверки\n**Автоматически:**\n" +
      "**Вручную:**\n- [ ] Нет.\n"
  const val PR_CLOSES_BODY = "Closes #208\n\n## Что меняет PR\nКоманда `task pr`.\n\n## Проверки\n" +
      "**Автоматически:**\n- `./gradlew build` — прошла\n**Вручную:**\n- [ ] Нет.\n"
  const val PR_PART_OF_BODY = "Part of #208\n\n## Что меняет PR\nКоманда `task pr`.\n\n## Проверки\n" +
      "**Автоматически:** нет\n**Вручную:**\n- [ ] Нет.\n"
  const val PR_BLOCK_BODY = "Part of #208\n\n## Что меняет PR\nКоманда `task pr`.\n\n## Проверки\n" +
      "**Автоматически:**\n- `./gradlew build` — прошла\n**Вручную:**\n- [ ] Нет.\n"
  const val PR_NO_AUTOMATIC_TEXT = "## Что меняет PR\nКоманда `task pr`.\n"
  const val PR_NOT_TASK_TEXT = "dev — не ветка задачи: task pr запускается из task/<N>-…"
  const val PR_LONG_TEXT = "из long-ветки PR в dev открывает task final 208"
  const val PR_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
  const val PR_NO_BODY_TEXT = "нет файла /work/pr.md — сначала запишите текст PR по шаблону"
  const val PR_MERGED_TEXT = "PR #318 уже слит — task done"
  const val PR_NO_AUTOMATIC_REFUSAL = "в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR"
  const val PR_NO_PULL_REQUEST_TEXT = "у ветки task/208-pr-core нет PR — сначала task pr --title … --body-file …"
  const val PR_NOT_LAST_NOTE = "#208 — PR не последний (Part of), статус остаётся"

  fun makeDevPrWorkspace(): Workspace {
      return makeBranchPrWorkspace(
          branch = PR_DEV,
          isClean = true,
          changes = emptyList(),
      )
  }

  fun makeLongPrWorkspace(): Workspace {
      return makeBranchPrWorkspace(
          branch = PR_LONG_BRANCH,
          isClean = true,
          changes = emptyList(),
      )
  }

  fun makeTaskPrWorkspace(): Workspace {
      return makeBranchPrWorkspace(
          branch = PR_BRANCH,
          isClean = true,
          changes = emptyList(),
      )
  }

  fun makeDirtyPrWorkspace(): Workspace {
      return makeBranchPrWorkspace(
          branch = PR_BRANCH,
          isClean = false,
          changes = listOf(element = PR_CHANGED_FILE),
      )
  }

  fun makeBlockPrWorkspace(): Workspace {
      return makeBranchPrWorkspace(
          branch = PR_BLOCK_BRANCH,
          isClean = true,
          changes = emptyList(),
      )
  }

  fun makeNoBasePrBranch(): BranchFacts {
      return BranchFacts(
          name = PR_BRANCH,
          hasLocal = true,
          hasRemote = false,
      )
  }

  fun makeBlockPrBranch(): BranchFacts {
      return BranchFacts(
          name = PR_BLOCK_BRANCH,
          hasLocal = true,
          hasRemote = true,
          base = PR_LONG_BRANCH,
      )
  }

  // Планы ветки — только файлы прямо в plans/: архив и код не читаются.
  fun makeAddedPrPaths(): List<String> {
      return listOf(
          PR_PLAN_PATH,
          "plans/done/old.md",
          PR_UNTITLED_PLAN_PATH,
          "scripts/core/src/main/kotlin/Pr.kt",
      )
  }

  fun makeOpenPrPullRequest(): PullRequestFacts {
      return makePrPullRequest(isMerged = false, isClosingIssue = true)
  }

  fun makePartOfPrPullRequest(): PullRequestFacts {
      return makePrPullRequest(isMerged = false, isClosingIssue = false)
  }

  fun makeMergedPrPullRequest(): PullRequestFacts {
      return makePrPullRequest(isMerged = true, isClosingIssue = true)
  }

  fun makePrTask(): TaskFacts {
      return TaskFacts(
          number = PR_ISSUE,
          isOpen = true,
          isEpic = false,
          isResearch = false,
          openBlockers = emptyList(),
          status = Status.IN_PROGRESS,
      )
  }

  fun makePrPublishRequest(): PrRequest {
      return PrRequest.Publish(
          title = PR_TITLE,
          bodyPath = PR_BODY_PATH,
          checks = listOf(element = PR_CHECK),
          isPart = false,
      )
  }

  fun makePartPrRequest(): PrRequest {
      return PrRequest.Publish(
          title = PR_TITLE,
          bodyPath = PR_BODY_PATH,
          checks = emptyList(),
          isPart = true,
      )
  }

  fun makeReadyPrRequest(): PrRequest {
      return PrRequest.Ready
  }

  fun makeDevPrFacts(): PrFacts {
      return PrFacts(workspace = makeDevPrWorkspace())
  }

  fun makeLongPrFacts(): PrFacts {
      return PrFacts(workspace = makeLongPrWorkspace())
  }

  fun makeFirstPrFacts(): PrFacts {
      return PrFacts(
          workspace = makeTaskPrWorkspace(),
          plans = makePrPlans(),
          base = PR_DEV,
          body = PR_TEXT,
      )
  }

  fun makePartPrFacts(): PrFacts {
      return PrFacts(
          workspace = makeTaskPrWorkspace(),
          pullRequest = makeOpenPrPullRequest(),
          base = PR_DEV,
          body = PR_TEXT,
      )
  }

  fun makeBlockPrFacts(): PrFacts {
      return PrFacts(
          workspace = makeBlockPrWorkspace(),
          base = PR_LONG_BRANCH,
          body = PR_TEXT,
      )
  }

  fun makeDirtyPrFacts(): PrFacts {
      return PrFacts(
          workspace = makeDirtyPrWorkspace(),
          base = PR_DEV,
          body = PR_TEXT,
      )
  }

  fun makeNoBodyPrFacts(): PrFacts {
      return PrFacts(workspace = makeTaskPrWorkspace(), base = PR_DEV)
  }

  fun makeMergedPrFacts(): PrFacts {
      return PrFacts(
          workspace = makeTaskPrWorkspace(),
          pullRequest = makeMergedPrPullRequest(),
          base = PR_DEV,
          body = PR_TEXT,
      )
  }

  fun makeDirtyMergedPrFacts(): PrFacts {
      return PrFacts(
          workspace = makeDirtyPrWorkspace(),
          pullRequest = makeMergedPrPullRequest(),
          base = PR_DEV,
          body = PR_TEXT,
      )
  }

  fun makeNoAutomaticPrFacts(): PrFacts {
      return PrFacts(
          workspace = makeTaskPrWorkspace(),
          base = PR_DEV,
          body = PR_NO_AUTOMATIC_TEXT,
      )
  }

  fun makeReadyNoPullRequestFacts(): PrFacts {
      return PrFacts(workspace = makeTaskPrWorkspace())
  }

  fun makeReadyMergedFacts(): PrFacts {
      return PrFacts(
          workspace = makeTaskPrWorkspace(),
          pullRequest = makeMergedPrPullRequest(),
          task = makePrTask(),
      )
  }

  fun makeReadyClosingFacts(): PrFacts {
      return PrFacts(
          workspace = makeTaskPrWorkspace(),
          pullRequest = makeOpenPrPullRequest(),
          task = makePrTask(),
      )
  }

  fun makeReadyPartOfFacts(): PrFacts {
      return PrFacts(
          workspace = makeTaskPrWorkspace(),
          pullRequest = makePartOfPrPullRequest(),
          task = makePrTask(),
      )
  }

  fun makeReadyDirtyFacts(): PrFacts {
      return PrFacts(
          workspace = makeDirtyPrWorkspace(),
          pullRequest = makeOpenPrPullRequest(),
          task = makePrTask(),
      )
  }

  fun makePrRefusal(text: String): Decision {
      return Decision.Refused(text = text)
  }

  // Первый PR в dev с Closes: план убран, проверка, отправка, новый черновик.
  fun makeFirstPrDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              GitAction.ArchivePlans(
                  paths = listOf(PR_PLAN_PATH, PR_UNTITLED_PLAN_PATH),
                  doneFolder = PR_DONE_FOLDER,
                  message = PR_ARCHIVE_MESSAGE,
              ),
              CheckAction.RunCheck(command = PR_CHECK),
              GitAction.PushBranch(branch = PR_BRANCH),
              PullRequestAction.CreatePullRequest(
                  base = PR_DEV,
                  head = PR_BRANCH,
                  title = PR_TITLE,
                  body = PR_CLOSES_BODY,
              ),
          ),
      )
  }

  // Повтор с --part без проверок: план не трогается, открытый PR обновляется.
  fun makePartPrDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              GitAction.PushBranch(branch = PR_BRANCH),
              PullRequestAction.UpdatePullRequest(
                  number = PR_NUMBER,
                  head = PR_BRANCH,
                  title = PR_TITLE,
                  body = PR_PART_OF_BODY,
              ),
          ),
      )
  }

  // Ветка от long-ветки: PR в неё, Part of, план не трогается.
  fun makeBlockPrDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(
              CheckAction.RunCheck(command = PR_CHECK),
              GitAction.PushBranch(branch = PR_BLOCK_BRANCH),
              PullRequestAction.CreatePullRequest(
                  base = PR_LONG_BRANCH,
                  head = PR_BLOCK_BRANCH,
                  title = PR_TITLE,
                  body = PR_BLOCK_BODY,
              ),
          ),
      )
  }

  fun makeReadyClosingDecision(): Decision {
      return Decision.Proceed(
          actions = listOf<Action>(
              PullRequestAction.MarkPullRequestReady(number = PR_NUMBER, head = PR_BRANCH),
              GitHubAction.MoveCard(issue = PR_ISSUE, status = Status.IN_REVIEW),
          ),
      )
  }

  fun makeReadyPartOfDecision(): Decision {
      return Decision.Proceed(
          actions = listOf(element = PullRequestAction.MarkPullRequestReady(number = PR_NUMBER, head = PR_BRANCH)),
          notes = listOf(element = PR_NOT_LAST_NOTE),
      )
  }

  fun makePrPlans(): List<PlanFile> {
      return listOf(
          PlanFile(path = PR_PLAN_PATH, text = PR_PLAN_TEXT),
          PlanFile(path = PR_UNTITLED_PLAN_PATH, text = PR_UNTITLED_PLAN_TEXT),
      )
  }

  private fun makeBranchPrWorkspace(
      branch: String,
      isClean: Boolean,
      changes: List<String>,
  ): Workspace {
      return Workspace(
          root = PR_ROOT,
          mainRoot = PR_MAIN_ROOT,
          commonDir = PR_COMMON_DIR,
          isWorktree = true,
          isClean = isClean,
          changes = changes,
          currentBranch = branch,
          worktrees = listOf(PR_MAIN_ROOT, PR_ROOT),
      )
  }

  private fun makePrPullRequest(isMerged: Boolean, isClosingIssue: Boolean): PullRequestFacts {
      return PullRequestFacts(
          number = PR_NUMBER,
          isMerged = isMerged,
          isClosingIssue = isClosingIssue,
      )
  }
  ```
  `PrRequestSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class PrRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { getWorkspace() } returns makeTaskPrWorkspace()
          every { findPullRequest(PR_BRANCH) } returns null
          every { getBranch(PR_BRANCH) } returns makeNoBasePrBranch()
          every { getAddedPaths(PR_ADDED_BASE) } returns makeAddedPrPaths()
          every { findFileText(PR_PLAN_PATH) } returns PR_PLAN_TEXT
          every { findFileText(PR_UNTITLED_PLAN_PATH) } returns PR_UNTITLED_PLAN_TEXT
          every { findFileText(PR_BODY_PATH) } returns PR_TEXT
          every { getTask(PR_ISSUE) } returns makePrTask()
      }

      given(name = "не ветка задачи: только рабочая папка") {
          every { source.getWorkspace() } returns makeDevPrWorkspace()
          `when` {
              val facts = makePrPublishRequest().collectPrFacts(source)
              then {
                  facts shouldBe makeDevPrFacts()
                  verifySequence { source.getWorkspace() }
              }
          }
      }

      given(name = "long-ветка: только рабочая папка") {
          every { source.getWorkspace() } returns makeLongPrWorkspace()
          `when` {
              val facts = makePrPublishRequest().collectPrFacts(source)
              then {
                  facts shouldBe makeLongPrFacts()
                  verifySequence { source.getWorkspace() }
              }
          }
      }

      given(name = "первый PR в dev: планы ветки и текст PR") {
          `when` {
              val facts = makePrPublishRequest().collectPrFacts(source)
              then {
                  facts shouldBe makeFirstPrFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findPullRequest(PR_BRANCH)
                      source.getBranch(PR_BRANCH)
                      source.getAddedPaths(PR_ADDED_BASE)
                      source.findFileText(PR_PLAN_PATH)
                      source.findFileText(PR_UNTITLED_PLAN_PATH)
                      source.findFileText(PR_BODY_PATH)
                  }
              }
          }
      }

      given(name = "--part: планы не читаются") {
          every { source.findPullRequest(PR_BRANCH) } returns makeOpenPrPullRequest()
          `when` {
              val facts = makePartPrRequest().collectPrFacts(source)
              then {
                  facts shouldBe makePartPrFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findPullRequest(PR_BRANCH)
                      source.getBranch(PR_BRANCH)
                      source.findFileText(PR_BODY_PATH)
                  }
              }
          }
      }

      given(name = "ветка от long-ветки: база — long-ветка, планы не читаются") {
          every { source.getWorkspace() } returns makeBlockPrWorkspace()
          every { source.findPullRequest(PR_BLOCK_BRANCH) } returns null
          every { source.getBranch(PR_BLOCK_BRANCH) } returns makeBlockPrBranch()
          `when` {
              val facts = makePrPublishRequest().collectPrFacts(source)
              then {
                  facts shouldBe makeBlockPrFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findPullRequest(PR_BLOCK_BRANCH)
                      source.getBranch(PR_BLOCK_BRANCH)
                      source.findFileText(PR_BODY_PATH)
                  }
              }
          }
      }

      given(name = "--ready без PR: задача не читается") {
          `when` {
              val facts = makeReadyPrRequest().collectPrFacts(source)
              then {
                  facts shouldBe makeReadyNoPullRequestFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findPullRequest(PR_BRANCH)
                  }
              }
          }
      }

      given(name = "--ready с открытым PR: задача читается") {
          every { source.findPullRequest(PR_BRANCH) } returns makeOpenPrPullRequest()
          `when` {
              val facts = makeReadyPrRequest().collectPrFacts(source)
              then {
                  facts shouldBe makeReadyClosingFacts()
                  verifySequence {
                      source.getWorkspace()
                      source.findPullRequest(PR_BRANCH)
                      source.getTask(PR_ISSUE)
                  }
              }
          }
      }
  })
  ```
  Данные решения (`makeDirtyPrFacts` и ниже) в этой задаче не вызываются — их проверяет задача 13; файл данных пишется целиком сразу, чтобы задача 13 не правила его.
- [x] 2. Запустить `./gradlew :core:test --tests '*PrRequestSpec*'` — падает: `Unresolved reference: PrRequest`
- [x] 3. Минимальный код.
  `PrRequest.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.task.git.BranchName

  private const val DEV = "dev"
  private const val ORIGIN_DEV = "origin/dev"

  /** Аргументы `task pr`: [Publish] — открыть или обновить черновик PR, [Ready] — перевести черновик в ревью. */
  sealed interface PrRequest {

      /**
       * [title] — заголовок PR, [bodyPath] — файл текста PR, абсолютный путь; [checks] — команды проверок по порядку;
       * [isPart] — `Part of` вместо `Closes`.
       */
      data class Publish(
          val title: String,
          val bodyPath: String,
          val checks: List<String>,
          val isPart: Boolean,
      ) : PrRequest

      data object Ready : PrRequest
  }

  /**
   * Факты решения [decidePr]. Не ветка задачи или long-ветка — только рабочая папка: решение откажет. С `--ready`
   * задача читается только при открытом PR; публикация читает планы ветки только для PR в `dev` с `Closes`.
   */
  fun PrRequest.collectPrFacts(source: FactSource): PrFacts {
      val workspace = source.getWorkspace()
      val branch = BranchName.parse(workspace.currentBranch)
      if (branch == null || branch.long) return PrFacts(workspace = workspace)
      val pullRequest = source.findPullRequest(workspace.currentBranch)
      return when (this) {
          is PrRequest.Publish -> collectPublishFacts(
              source,
              workspace,
              pullRequest,
          )

          PrRequest.Ready -> PrFacts(
              workspace = workspace,
              pullRequest = pullRequest,
              task = if (pullRequest != null) source.getTask(branch.issue) else null,
          )
      }
  }

  /** PR закрывает задачу (`Closes`): база — `dev`, без `--part`. */
  internal fun PrRequest.Publish.isClosingIssue(base: String): Boolean {
      return !isPart && base == DEV
  }

  // База — ветка, от которой начата ветка задачи (task start --from); нет — dev.
  private fun PrRequest.Publish.collectPublishFacts(
      source: FactSource,
      workspace: Workspace,
      pullRequest: PullRequestFacts?,
  ): PrFacts {
      val base = source.getBranch(workspace.currentBranch)
          .base ?: DEV
      val plans = if (isClosingIssue(base)) collectPlans(source) else emptyList()
      return PrFacts(
          workspace = workspace,
          plans = plans,
          pullRequest = pullRequest,
          base = base,
          body = source.findFileText(bodyPath),
      )
  }

  private fun collectPlans(source: FactSource): List<PlanFile> {
      return source.getAddedPaths(ORIGIN_DEV)
          .filter { path -> PlanFile.isPlanPath(path) }
          .map { path -> PlanFile(path = path, text = source.findFileText(path)) }
  }
  ```
  `PrFacts.kt` (в задаче 12 — только класс):
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace

  /**
   * Факты `task pr`: [workspace] — рабочая папка; не ветка задачи или long-ветка — других фактов нет. [plans] — планы
   * ветки, только для PR в `dev` с `Closes`; [pullRequest] — PR текущей ветки; [task] — задача, только с `--ready` при
   * открытом PR; [base] — база PR; [body] — текст файла PR, `null` — файла нет.
   */
  data class PrFacts(
      val workspace: Workspace,
      val plans: List<PlanFile> = emptyList(),
      val pullRequest: PullRequestFacts? = null,
      val task: TaskFacts? = null,
      val base: String? = null,
      val body: String? = null,
  )
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*PrRequestSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`; покрытие `isClosingIssue` при `--part` и long-базе — сборкой `collectPublishFacts` в этих случаях
- [x] 6. Коммит — тест и код вместе

### Задача 13: решение `decidePr`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PrFacts.kt` — `decidePr`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/pr/PrFactsSpec.kt`

- [x] 1. Падающий тест: `PrFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class PrFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "pr: ${case.arg1}" },
          case(
              arg1 = "не ветка задачи",
              arg2 = makeDevPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makePrRefusal(PR_NOT_TASK_TEXT),
          ),
          case(
              arg1 = "long-ветка",
              arg2 = makeLongPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makePrRefusal(PR_LONG_TEXT),
          ),
          case(
              arg1 = "правки в рабочей папке",
              arg2 = makeDirtyPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makePrRefusal(PR_DIRTY_TEXT),
          ),
          case(
              arg1 = "нет файла PR",
              arg2 = makeNoBodyPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makePrRefusal(PR_NO_BODY_TEXT),
          ),
          case(
              arg1 = "PR ветки уже слит: отказ до отправки",
              arg2 = makeMergedPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makePrRefusal(PR_MERGED_TEXT),
          ),
          case(
              arg1 = "правки и PR слит: первым отказ о правках",
              arg2 = makeDirtyMergedPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makePrRefusal(PR_DIRTY_TEXT),
          ),
          case(
              arg1 = "текст PR без строки «Автоматически»",
              arg2 = makeNoAutomaticPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makePrRefusal(PR_NO_AUTOMATIC_REFUSAL),
          ),
          case(
              arg1 = "первый PR в dev: план убран, проверка, отправка, черновик",
              arg2 = makeFirstPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makeFirstPrDecision(),
          ),
          case(
              arg1 = "повтор с --part: PR обновлён",
              arg2 = makePartPrFacts(),
              arg3 = makePartPrRequest(),
              arg4 = makePartPrDecision(),
          ),
          case(
              arg1 = "ветка от long-ветки: PR в неё с Part of",
              arg2 = makeBlockPrFacts(),
              arg3 = makePrPublishRequest(),
              arg4 = makeBlockPrDecision(),
          ),
          case(
              arg1 = "--ready без PR",
              arg2 = makeReadyNoPullRequestFacts(),
              arg3 = makeReadyPrRequest(),
              arg4 = makePrRefusal(PR_NO_PULL_REQUEST_TEXT),
          ),
          case(
              arg1 = "--ready, PR слит",
              arg2 = makeReadyMergedFacts(),
              arg3 = makeReadyPrRequest(),
              arg4 = makePrRefusal(PR_MERGED_TEXT),
          ),
          case(
              arg1 = "--ready, PR закрывает задачу: в ревью и In review",
              arg2 = makeReadyClosingFacts(),
              arg3 = makeReadyPrRequest(),
              arg4 = makeReadyClosingDecision(),
          ),
          case(
              arg1 = "--ready, PR Part of: статус остаётся",
              arg2 = makeReadyPartOfFacts(),
              arg3 = makeReadyPrRequest(),
              arg4 = makeReadyPartOfDecision(),
          ),
          case(
              arg1 = "--ready с правками в папке: правки не мешают",
              arg2 = makeReadyDirtyFacts(),
              arg3 = makeReadyPrRequest(),
              arg4 = makeReadyClosingDecision(),
          ),
      ) { name, facts, request, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decidePr(request)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*PrFactsSpec*'` — падает: `Unresolved reference: decidePr`
- [x] 3. Минимальный код: `PrFacts.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.pr

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
  import io.github.nakulov.standards.fact.PullRequestFacts
  import io.github.nakulov.standards.fact.TaskFacts
  import io.github.nakulov.standards.fact.Workspace
  import io.github.nakulov.standards.lifecycle.TaskLifecycle
  import io.github.nakulov.standards.rules.Rules
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.BranchName
  import io.github.nakulov.standards.task.github.PrBody

  private const val BRANCH_HINT = "task pr запускается из task/<N>-…"
  private const val PULL_REQUEST_HINT = "сначала task pr --title … --body-file …"
  private const val DONE_FOLDER = "plans/done"
  private const val TITLE_SEPARATOR = "; "

  /**
   * Факты `task pr`: [workspace] — рабочая папка; не ветка задачи или long-ветка — других фактов нет. [plans] — планы
   * ветки, только для PR в `dev` с `Closes`; [pullRequest] — PR текущей ветки; [task] — задача, только с `--ready` при
   * открытом PR; [base] — база PR; [body] — текст файла PR, `null` — файла нет.
   */
  data class PrFacts(
      val workspace: Workspace,
      val plans: List<PlanFile> = emptyList(),
      val pullRequest: PullRequestFacts? = null,
      val task: TaskFacts? = null,
      val base: String? = null,
      val body: String? = null,
  )

  /**
   * Решение `task pr`. Публикация: план — из ветки при PR в `dev` с `Closes`, проверки по порядку, отправка ветки, PR —
   * новый черновик или обновление открытого. `--ready`: черновик — в ревью, статус — по таблице `pr --ready`. Отказ:
   * не ветка задачи, long-ветка; публикация — правки в рабочей папке, нет файла PR, PR ветки уже слит, текст не по
   * шаблону; `--ready` — нет PR, PR слит.
   */
  fun PrFacts.decidePr(request: PrRequest): Decision {
      val refusal = Rules.findFirstRefusal(
          { Rules.findNotTaskBranchRefusal(workspace, hint = BRANCH_HINT) },
          { findLongBranchRefusal() },
      )
      if (refusal != null) return refusal
      return when (request) {
          is PrRequest.Publish -> decidePublish(request)
          PrRequest.Ready -> decideReady()
      }
  }

  private fun PrFacts.findLongBranchRefusal(): Decision.Refused? {
      val branch = parseBranch()
      if (!branch.long) return null
      return Decision.Refused(text = "из long-ветки PR в dev открывает task final ${branch.issue}")
  }

  // Вызывается после отказа «не ветка задачи»: имя ветки разбирается всегда.
  private fun PrFacts.parseBranch(): BranchName {
      return checkNotNull(BranchName.parse(workspace.currentBranch))
  }

  // «PR уже слит» — до отправки ветки: факт PR известен до действий.
  private fun PrFacts.decidePublish(request: PrRequest.Publish): Decision {
      val refusal = Rules.findFirstRefusal(
          { Rules.findUncommittedRefusal(workspace) },
          { findMissingBodyRefusal(request) },
          { Rules.findMergedPullRequestRefusal(pullRequest) },
      )
      if (refusal != null) return refusal
      // Отказ «нет файла PR» вернулся выше; базу сбор фактов ставит всегда у ветки задачи.
      return decideBody(
          request,
          checkNotNull(body),
          checkNotNull(base),
      )
  }

  private fun PrFacts.findMissingBodyRefusal(request: PrRequest.Publish): Decision.Refused? {
      if (body != null) return null
      return Decision.Refused(text = "нет файла ${request.bodyPath} — сначала запишите текст PR по шаблону")
  }

  // Текст не по шаблону — отказ PrBody: строка «что не так — что делать» уже в нём.
  private fun PrFacts.decideBody(
      request: PrRequest.Publish,
      text: String,
      prBase: String,
  ): Decision {
      val issue = parseBranch().issue
      val link = if (request.isClosingIssue(prBase)) "Closes #$issue" else "Part of #$issue"
      val composed = try {
          PrBody.compose(
              text = text,
              link = link,
              checks = request.checks,
          )
      } catch (error: TaskError.Refusal) {
          return Decision.Refused(text = error.message.orEmpty())
      }
      val checks = request.checks.map { command -> CheckAction.RunCheck(command = command) }
      val publish = createPublish(
          request,
          prBase,
          composed,
      )
      val push = GitAction.PushBranch(branch = workspace.currentBranch)
      val actions = listOfNotNull<Action>(createArchive()) + checks + listOf(push, publish)
      return Decision.Proceed(actions = actions)
  }

  // Планы читались только для PR в dev с Closes: другие PR план не трогают.
  private fun PrFacts.createArchive(): GitAction.ArchivePlans? {
      if (plans.isEmpty()) return null
      val titles = plans.joinToString(separator = TITLE_SEPARATOR) { plan -> plan.findTitle() }
      return GitAction.ArchivePlans(
          paths = plans.map { plan -> plan.path },
          doneFolder = "${workspace.mainRoot}/$DONE_FOLDER",
          message = "Убрать план: $titles",
      )
  }

  private fun PrFacts.createPublish(
      request: PrRequest.Publish,
      prBase: String,
      composed: String,
  ): PullRequestAction {
      val head = workspace.currentBranch
      val existing = pullRequest ?: return PullRequestAction.CreatePullRequest(
          base = prBase,
          head = head,
          title = request.title,
          body = composed,
      )
      return PullRequestAction.UpdatePullRequest(
          number = existing.number,
          head = head,
          title = request.title,
          body = composed,
      )
  }

  // Таблица pr --ready не отказывает: перевод в In review или заметка «PR не последний».
  private fun PrFacts.decideReady(): Decision {
      val refusal = Rules.findFirstRefusal(
          {
              Rules.findMissingPullRequestRefusal(
                  workspace.currentBranch,
                  pullRequest,
                  hint = PULL_REQUEST_HINT,
              )
          },
          { Rules.findMergedPullRequestRefusal(pullRequest) },
      )
      if (refusal != null) return refusal
      // Нет PR — отказ выше; при открытом PR сбор фактов читает задачу.
      val readyPullRequest = checkNotNull(pullRequest)
      val readyTask = checkNotNull(task)
      val status = TaskLifecycle.decideOnPullRequestReady(
          readyTask.number,
          readyTask.status,
          isLastPart = readyPullRequest.isClosingIssue,
      ) as Decision.Proceed
      val ready = PullRequestAction.MarkPullRequestReady(
          number = readyPullRequest.number,
          head = workspace.currentBranch,
      )
      return Decision.Proceed(actions = listOf<Action>(ready) + status.actions, notes = status.notes)
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*PrFactsSpec*' --tests '*PrRequestSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (покрытие `:core` — 100)
- [x] 6. Коммит — тест и код вместе

### Задача 14: `docs/commands/pr.md` по решению
- Изменить: `docs/commands/pr.md`

- [x] 1. Тест: не применим — документ без проверки формата; сверка — по пунктам ниже с `PrFacts.kt` и `PrRequest.kt`.
- [x] 2. Правка — `docs/commands/pr.md` после «Когда звать» и до конца:
  - «Когда звать», первый абзац — дописать: «После строки о PR команда печатает ссылку на него.»
  - `--body-file` — «файл с текстом PR по шаблону; путь — от папки `-C`. Нет файла — отказ (код 1).»
  - «Что проверяет» — целиком:
    ```markdown
    ## Что проверяет
    1. Текущая ветка — `task/<N>-<slug>`, не `long/…`.
    2. Аргументы: без `--ready` — обязательны `--title` и `--body-file`, можно `--check` и `--part`; `--ready` — без других опций; иначе сбой (код 2) со строкой использования.
    3. Без `--ready`: рабочая папка чистая.
    4. Без `--ready`: файл PR есть, PR ветки ещё не слит — до любых действий: ветка не отправляется.
    5. Без `--ready`: в тексте PR есть строка «**Автоматически:**».
    6. Без `--ready`: PR в `dev` с `Closes` — план убирается из ветки (см. выше).
    7. Без `--ready`: каждая `--check` проходит, по порядку.
    8. Без `--ready`: ветка отправляется в `origin`, PR создаётся черновиком или обновляется.
    9. С `--ready`: у ветки есть PR, он не слит, задача ровно на одной доске.
    ```
  - «Отказы»: подстановки — «`<N>`, `<ветка>`, `<файл>`, `<команда>`»; строки таблицы:
    ```markdown
    | `<ветка> — не ветка задачи: task pr запускается из task/<N>-…` | текущая ветка не `task/<N>-<slug>`; на отсоединённом HEAD вместо ветки — `HEAD отсоединён` | `task start <N> <slug>` или переключиться на ветку задачи |
    | `из long-ветки PR в dev открывает task final <N>` | текущая ветка — `long/<N>-…` | — |
    | `у ветки <ветка> нет PR — сначала task pr --title … --body-file …` | `--ready` без открытого PR | — |
    | `PR #<P> уже слит — task done` | PR ветки уже слит: при `--ready` и при публикации — до отправки ветки | — |
    | `в рабочей папке незакоммиченные изменения — закоммитьте или уберите их` | `git status` не пуст | — |
    | `нет файла <файл> — сначала запишите текст PR по шаблону` | файла `--body-file` нет | записать текст PR по шаблону |
    | `в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR` | текст PR не по шаблону | взять раздел «Проверки» из шаблона PR |
    | `проверка «<команда>» не прошла — исправьте: <хвост вывода>` | команда `--check` вернула не 0 | запустить команду вручную — полный вывод |
    | `#<N> не на доске — добавьте её на доску проекта` | `--ready`: задачи нет на доске | — |
    | `#<N> на нескольких досках` | `--ready`: задача на двух и более досках | убрать со всех досок, кроме доски репозитория |
    ```
- [x] 3. Проверить: каждый текст отказа таблицы есть в `PrFacts.kt`, `Rules.kt`, `PrBody.kt`, `CheckActionHandler.kt` или адаптере доски — `grep -rn "уже слит — task done\|нет файла\|не прошла — исправьте" scripts/core scripts/adapters` — все находятся
- [x] 4. Проверки языка: не применимы — Markdown
- [x] 5. Коммит

### Приёмка
- [x] Что даёт этот PR — проверено: `decidePr` даёт действия и отказы по `docs/commands/pr.md`
- [x] Крайние случаи обработаны: пересекающиеся отказы (правки + слит), `--ready` с правками, план без заголовка, ветка от long-ветки
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Документация: `docs/commands/pr.md` — по решению

## PR 7: команда pr в :app
**Объём:** Clikt-команда `PrCommand`, набор команд, удаление старой команды и её записей бейзлайна; ≈ 10 файлов (удаления не считаются)

### Задача 15: Clikt-команда `PrCommand`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/PrCommand.kt`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/PrCommandSpec.kt`, `PrCommandSpecData.kt`

- [x] 1. Падающий тест: аргументы → запрос (по чтениям фактов и действиям), неверные аргументы → `UsageError`.
  `PrCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.action.Action
  import io.github.nakulov.standards.action.CheckAction
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
  import io.github.nakulov.standards.fact.BranchFacts
  import io.github.nakulov.standards.fact.Workspace

  const val PR_COMMAND_BRANCH = "task/208-pr-core"
  const val PR_COMMAND_ADDED_BASE = "origin/dev"
  const val PR_COMMAND_BODY_PATH = "/work/pr.md"
  const val PR_COMMAND_RELATIVE_BODY = "pr.md"
  const val PR_COMMAND_TITLE = "task pr работает по схеме ядра"
  const val PR_COMMAND_CHECK = "./gradlew build"
  const val PR_COMMAND_TEXT = "Closes #\n\n## Проверки\n**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"
  const val PR_COMMAND_BODY = "Closes #208\n\n## Проверки\n**Автоматически:**\n- `./gradlew build` — прошла\n" +
      "**Вручную:**\n- [ ] Нет.\n"
  const val PR_COMMAND_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
  const val PR_COMMAND_NO_PULL_REQUEST_TEXT = "у ветки task/208-pr-core нет PR — сначала task pr --title … " +
      "--body-file …"
  const val PR_COMMAND_CHECK_REPORT = "проверка «./gradlew build» — прошла"
  const val PR_COMMAND_PUSH_REPORT = "task/208-pr-core отправлена в origin"
  const val PR_COMMAND_CREATE_REPORT = "PR (черновик) из task/208-pr-core в dev открыт"
  const val PR_COMMAND_URL = "https://github.com/owner/repo/pull/318"

  fun makeDirtyPrCommandWorkspace(): Workspace {
      return makePrCommandWorkspace(isClean = false, changes = listOf(element = "README.md"))
  }

  fun makeCleanPrCommandWorkspace(): Workspace {
      return makePrCommandWorkspace(isClean = true, changes = emptyList())
  }

  fun makePrCommandBranch(): BranchFacts {
      return BranchFacts(
          name = PR_COMMAND_BRANCH,
          hasLocal = true,
          hasRemote = false,
      )
  }

  fun makePrCommandArgs(): List<String> {
      return listOf(
          "--title",
          PR_COMMAND_TITLE,
          "--body-file",
          PR_COMMAND_BODY_PATH,
          "--check",
          PR_COMMAND_CHECK,
      )
  }

  // Файл PR от папки -C (COMMAND_DIRECTORY): тот же /work/pr.md.
  fun makeRelativePrCommandArgs(): List<String> {
      return listOf(
          "--title",
          PR_COMMAND_TITLE,
          "--body-file",
          PR_COMMAND_RELATIVE_BODY,
          "--check",
          PR_COMMAND_CHECK,
      )
  }

  fun makePartPrCommandArgs(): List<String> {
      return listOf(
          "--title",
          PR_COMMAND_TITLE,
          "--body-file",
          PR_COMMAND_BODY_PATH,
          "--part",
      )
  }

  fun makeReadyPrCommandArgs(): List<String> {
      return listOf(element = "--ready")
  }

  fun makeNoPrCommandArgs(): List<String> {
      return emptyList()
  }

  fun makeNoBodyPrCommandArgs(): List<String> {
      return listOf("--title", PR_COMMAND_TITLE)
  }

  fun makeBlankTitlePrCommandArgs(): List<String> {
      return listOf(
          "--title",
          " ",
          "--body-file",
          PR_COMMAND_BODY_PATH,
      )
  }

  fun makeReadyWithPartPrCommandArgs(): List<String> {
      return listOf("--ready", "--part")
  }

  fun makeReadyWithTitlePrCommandArgs(): List<String> {
      return listOf(
          "--ready",
          "--title",
          PR_COMMAND_TITLE,
      )
  }

  fun makeExtraPrCommandArgs(): List<String> {
      return listOf(
          "--title",
          PR_COMMAND_TITLE,
          "--body-file",
          PR_COMMAND_BODY_PATH,
          "extra",
      )
  }

  fun makePrCommandCheck(): Action {
      return CheckAction.RunCheck(command = PR_COMMAND_CHECK)
  }

  fun makePrCommandPush(): Action {
      return GitAction.PushBranch(branch = PR_COMMAND_BRANCH)
  }

  fun makePrCommandCreate(): Action {
      return PullRequestAction.CreatePullRequest(
          base = "dev",
          head = PR_COMMAND_BRANCH,
          title = PR_COMMAND_TITLE,
          body = PR_COMMAND_BODY,
      )
  }

  private fun makePrCommandWorkspace(isClean: Boolean, changes: List<String>): Workspace {
      return Workspace(
          root = COMMAND_DIRECTORY,
          mainRoot = COMMAND_DIRECTORY,
          commonDir = "/work/.git",
          isWorktree = false,
          isClean = isClean,
          changes = changes,
          currentBranch = PR_COMMAND_BRANCH,
          worktrees = listOf(element = COMMAND_DIRECTORY),
      )
  }
  ```
  `PrCommandSpec.kt`:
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

  class PrCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      // Правки в папке — решение отказывает после сбора фактов: по чтениям видно, какой запрос собран.
      val source = mockk<FactSource> {
          every { getWorkspace() } returns makeDirtyPrCommandWorkspace()
          every { findPullRequest(PR_COMMAND_BRANCH) } returns null
          every { getBranch(PR_COMMAND_BRANCH) } returns makePrCommandBranch()
          every { getAddedPaths(PR_COMMAND_ADDED_BASE) } returns emptyList()
          every { findFileText(PR_COMMAND_BODY_PATH) } returns PR_COMMAND_TEXT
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
      val command = PrCommand(component, console)
      command.context { obj = directory }

      // Путь файла PR — абсолютный и от папки -C: в факты идёт один и тот же /work/pr.md.
      withGivens(
          nameFn = { case -> "публикация в dev, правки в папке: ${case.arg1}" },
          case(arg1 = makePrCommandArgs()),
          case(arg1 = makeRelativePrCommandArgs()),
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
                      source.findPullRequest(PR_COMMAND_BRANCH)
                      source.getBranch(PR_COMMAND_BRANCH)
                      source.getAddedPaths(PR_COMMAND_ADDED_BASE)
                      source.findFileText(PR_COMMAND_BODY_PATH)
                      workspace.getActionExecutor()
                      console.error(PR_COMMAND_DIRTY_TEXT)
                  }
              }
          }
      }

      given(name = "--part: планы ветки не читаются") {
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(makePartPrCommandArgs())
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.findPullRequest(PR_COMMAND_BRANCH)
                      source.getBranch(PR_COMMAND_BRANCH)
                      source.findFileText(PR_COMMAND_BODY_PATH)
                      workspace.getActionExecutor()
                      console.error(PR_COMMAND_DIRTY_TEXT)
                  }
              }
          }
      }

      given(name = "чистая папка: проверка, отправка, черновик и ссылка на него") {
          every { source.getWorkspace() } returns makeCleanPrCommandWorkspace()
          every { executor.perform(makePrCommandCheck()) } returns null
          every { executor.perform(makePrCommandPush()) } returns null
          every { executor.perform(makePrCommandCreate()) } returns PR_COMMAND_URL
          `when` {
              command.parse(makePrCommandArgs())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.findPullRequest(PR_COMMAND_BRANCH)
                      source.getBranch(PR_COMMAND_BRANCH)
                      source.getAddedPaths(PR_COMMAND_ADDED_BASE)
                      source.findFileText(PR_COMMAND_BODY_PATH)
                      workspace.getActionExecutor()
                      executor.perform(makePrCommandCheck())
                      console.line(PR_COMMAND_CHECK_REPORT)
                      executor.perform(makePrCommandPush())
                      console.line(PR_COMMAND_PUSH_REPORT)
                      executor.perform(makePrCommandCreate())
                      console.line(PR_COMMAND_CREATE_REPORT)
                      console.line(PR_COMMAND_URL)
                  }
              }
          }
      }

      given(name = "--ready без PR: задача не читается, правки не мешают") {
          `when` {
              shouldThrow<ProgramResult> {
                  command.parse(makeReadyPrCommandArgs())
              }
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getWorkspace()
                      source.findPullRequest(PR_COMMAND_BRANCH)
                      workspace.getActionExecutor()
                      console.error(PR_COMMAND_NO_PULL_REQUEST_TEXT)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы pr: ${case.arg1}" },
          case(arg1 = makeNoPrCommandArgs()),
          case(arg1 = makeNoBodyPrCommandArgs()),
          case(arg1 = makeBlankTitlePrCommandArgs()),
          case(arg1 = makeReadyWithPartPrCommandArgs()),
          case(arg1 = makeReadyWithTitlePrCommandArgs()),
          case(arg1 = makeExtraPrCommandArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :app:test --tests '*cli.PrCommandSpec*'` — падает: `Unresolved reference: PrCommand` в пакете `task.cli` (старая `PrCommand` — в `task.command`, её спека в `:scripts`)
- [x] 3. Минимальный код: `PrCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.options.flag
  import com.github.ajalt.clikt.parameters.options.multiple
  import com.github.ajalt.clikt.parameters.options.option
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.pr.PrRequest
  import io.github.nakulov.standards.task.pr.collectPrFacts
  import io.github.nakulov.standards.task.pr.decidePr
  import java.nio.file.Path

  private const val PR_HELP = "--title «…» --body-file <файл> [--check «команда»]… [--part] | --ready — черновик PR " +
      "по шаблону; --ready — к ревью"
  private const val PUBLISH_REQUIRED = "нужны --title «…» и --body-file <файл>"
  private const val READY_ALONE = "--ready — без других опций"

  /**
   * `pr --title «…» --body-file <файл> [--check «команда»]… [--part] | --ready`: черновик PR по шаблону или перевод в
   * ревью. Файл PR — от папки `-C`. Неверные аргументы — ошибка Clikt (код 2); решение — в ядре, выполнение —
   * [runDecision].
   */
  class PrCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "pr") {

      private val directory: Path by requireObject()
      private val title: String? by option(
          "--title",
          metavar = "«…»",
          help = "заголовок PR",
      )
      private val bodyFile: String? by option(
          "--body-file",
          metavar = "<файл>",
          help = "текст PR по шаблону",
      )
      private val checks: List<String> by option(
          "--check",
          metavar = "«команда»",
          help = "проверка до публикации, sh -c; по порядку",
      ).multiple()
      private val isPart: Boolean by option("--part", help = "Part of вместо Closes").flag()
      private val isReady: Boolean by option("--ready", help = "черновик — в ревью").flag()

      override fun help(context: Context): String {
          return PR_HELP
      }

      override fun run() {
          val request = createRequest()
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = request.collectPrFacts(workspace.getFactSource())
              .decidePr(request)
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }

      // Режимы взаимоисключающие: --ready без других опций, без --ready нужны заголовок и файл PR.
      private fun createRequest(): PrRequest {
          if (isReady) return createReadyRequest()
          val prTitle = title
          val prBody = bodyFile
          if (prTitle.isNullOrBlank() || prBody == null) throw UsageError(message = PUBLISH_REQUIRED)
          return PrRequest.Publish(
              title = prTitle,
              bodyPath = directory.resolve(prBody)
                  .toString(),
              checks = checks,
              isPart = isPart,
          )
      }

      private fun createReadyRequest(): PrRequest {
          val hasPublishOptions = title != null || bodyFile != null || checks.isNotEmpty() || isPart
          if (hasPublishOptions) throw UsageError(message = READY_ALONE)
          return PrRequest.Ready
      }
  }
  ```
- [x] 4. Запустить `./gradlew :app:test --tests '*cli.PrCommandSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 16: `pr` в наборе команд, старая команда удалена
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt`, `FlowCommandModule.kt`, `LegacyCliModule.kt`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PrCommand.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PrCommandSpec.kt`, `PrCommandSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`

- [x] 1. Падающий тест: в рабочем графе прежних команд нет `pr`.
  `WorkspaceComponentSpecData.kt` — удалить `const val PR_COMMAND = "pr"` и строку `PR_COMMAND,` в `makeLegacyCommandNames()`.
  `WorkspaceComponentSpec.kt` — удалить строку `case(arg1 = PR_COMMAND),`.
- [x] 2. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*'` — падает: ожидаемый набор без `pr`, в графе `pr` есть (`FlowCommandModule.providePr`)
- [x] 3. Минимальный код.
  `CliModule.kt` — импорт `io.github.nakulov.standards.task.cli.PrCommand`; после `providePlan`:
  ```kotlin
      @Provides
      @IntoSet
      fun providePr(component: TaskComponent, console: Console): CoreCliktCommand {
          return PrCommand(component, console)
      }
  ```
  `FlowCommandModule.kt` — удалить функцию `providePr` целиком и импорт `io.github.nakulov.standards.task.command.PrCommand`; KDoc — `/** Прежние команды цикла задачи — final — по имени в рабочем графе. */` (`provideFinal`, `providePublisher` не трогаются).
  `LegacyCliModule.kt` — удалить из `LEGACY_USAGES` элемент:
  ```kotlin
      "pr" to "--title «…» --body-file <файл> [--check «команда»]… [--part] | --ready — черновик PR по шаблону; " +
          "--ready — к ревью",
  ```
  Удалить `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PrCommand.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PrCommandSpec.kt`, `PrCommandSpecData.kt`.
  `scripts/detekt-baseline-main.xml` — удалить:
  ```xml
      <ID>FunctionSignature:PrCommand.kt:PrCommand$override fun run</ID>
  ```
  `scripts/detekt-baseline-test.xml` — удалить все строки с `PrCommandSpec.kt` и `PrCommandSpecData.kt`:
  ```xml
      <ID>FunctionOnlyReturningConstant:PrCommandSpecData.kt:fun makeNoPrMessage: String</ID>
      <ID>NamedLiteralArgument:PrCommandSpec.kt:PrCommandSpec$"--ready у PR с Part of"</ID>
      <ID>NamedLiteralArgument:PrCommandSpec.kt:PrCommandSpec$"--ready у последнего PR задачи"</ID>
      <ID>NamedLiteralArgument:PrCommandSpec.kt:PrCommandSpec$"--ready"</ID>
      <ID>NamedLiteralArgument:PrCommandSpec.kt:PrCommandSpec$"PR в dev с --part"</ID>
      <ID>NamedLiteralArgument:PrCommandSpec.kt:PrCommandSpec$"PR в dev"</ID>
      <ID>NamedLiteralArgument:PrCommandSpec.kt:PrCommandSpec$"«dev» — не ветка задачи: task pr запускается из task/&lt;N&gt;-…"</ID>
      <ID>NamedLiteralArgument:PrCommandSpec.kt:PrCommandSpec$"ветку начали от long-ветки"</ID>
      <ID>NamedLiteralArgument:PrCommandSpec.kt:PrCommandSpec$"из long-ветки PR в dev открывает task final 13"</ID>
      <ID>StubsInMockBlock:PrCommandSpec.kt:PrCommandSpec$every { git.currentBranch() }</ID>
      <ID>StubsInMockBlock:PrCommandSpec.kt:PrCommandSpec$every { issues.nodeId(number = 13) }</ID>
      <ID>StubsInMockBlock:PrCommandSpec.kt:PrCommandSpec$justRun { board.move(item = any(), status = any()) }</ID>
      <ID>StubsInMockBlock:PrCommandSpec.kt:PrCommandSpec$justRun { console.line(text = any()) }</ID>
      <ID>StubsInMockBlock:PrCommandSpec.kt:PrCommandSpec$justRun { publisher.publish(draft = any(), console = console) }</ID>
      <ID>StubsInMockBlock:PrCommandSpec.kt:PrCommandSpec$justRun { pullRequests.ready(head = any()) }</ID>
  ```
  Справка `task --help` не меняется: `PR_HELP` совпадает с удалённой строкой `LEGACY_USAGES` — `TaskComponentSpecData.TASK_HELP` не правится.
- [x] 4. Запустить `./gradlew :app:test --tests '*WorkspaceComponentSpec*' --tests '*TaskComponentSpec*'` — зелёный
- [x] 5. Запустить `./gradlew build` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: `task pr` — Clikt-команда в наборе `@IntoSet`, обёртки и `providePr` нет
- [x] Крайние случаи обработаны: `--ready` с другими опциями, пустой заголовок, лишний аргумент — код 2
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Последний блок: критерии цели из «Обзора» — по пунктам:
  - [x] разбор Clikt → `collectPrFacts` → `decidePr` → `runDecision` — `PrCommand.kt`;
  - [x] PR слит — отказ до действий — случай `PrFactsSpec` «PR ветки уже слит: отказ до отправки»;
  - [x] провал `--check` — отказ обработчика, код 1 — `CheckActionHandlerSpec`;
  - [x] ссылка на PR после строки действия — `PrCommandSpec` «чистая папка…», `RunDecisionSpec`;
  - [x] `TaskComponentSpec` зелёный;
  - [x] `grep -c "PrCommand\|PrBody" scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` → `0` и `0`;
  - [x] `./gradlew build` зелёный.

## Открыто
- Нет

## После завершения
- Ручная проверка на тестовой задаче:
  1. `task pr --title «…» --body-file pr.md --check "./gradlew build"` из `task/<N>-<slug>` → черновик PR, последняя строка — ссылка; план из `plans/` — в `plans/done/` основной папки, в ветке — коммит «Убрать план: …».
  2. Повтор той же команды → «PR #<P> обновлён» и ссылка.
  3. `--check "false"` → `проверка «false» не прошла — исправьте: …`, код 1, PR не тронут.
  4. `--part` → в теле `Part of #<N>`, план в ветке остаётся.
  5. `task pr --ready` → «PR #<P> готов к ревью», задача в In review; у `Part of` — заметка «статус остаётся».
  6. После слияния PR — `task pr …` → `PR #<P> уже слит — task done`, ветка не отправляется.
